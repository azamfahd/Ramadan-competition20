package com.example.data.network

import android.content.Context
import android.util.Base64
import java.io.ByteArrayInputStream
import java.net.URLDecoder
import java.io.File
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URL
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLServerSocketFactory
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

data class LocalTlsIdentity(
    val hostIp: String,
    val certificate: X509Certificate,
    val fingerprintHex: String,
    val serverSocketFactory: SSLServerSocketFactory,
    val pemCertificate: String
) {
    val shortFingerprint: String
        get() = fingerprintHex
            .take(16)
            .uppercase()
            .chunked(4)
            .joinToString(":")
}

/**
 * Generates and caches an in-memory X.509 v3 self-signed certificate (RSA-2048 + SHA256withRSA)
 * with SAN entries for the active LAN IP, 127.0.0.1, localhost, and ramadanquiz.local.
 * Works purely with standard JCA APIs (no external libraries, compatible with Android API 24+ and JVM tests).
 */
class LocalTlsCertificateManager(
    private val context: Context? = null
) {
    private val lock = Any()
    private var cachedKeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private var cachedIdentity: LocalTlsIdentity? = null

    fun getOrCreateIdentity(hostIp: String): LocalTlsIdentity = synchronized(lock) {
        val cleanIp = hostIp.trim().ifBlank { "127.0.0.1" }
        val existing = cachedIdentity
        if (existing != null && existing.hostIp == cleanIp) {
            return existing
        }

        val cert = generateSelfSignedX509(cleanIp)
        val fingerprintHex = sha256Hex(cert.encoded)
        val pem = buildPem(cert.encoded)

        val ksPassword = "rmdnqz_lan_tls".toCharArray()
        val keyStore = KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setKeyEntry("ramadanquiz_lan", cachedKeyPair.private, ksPassword, arrayOf(cert))
        }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(keyStore, ksPassword)
        }
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(kmf.keyManagers, null, SecureRandom())
        }

        val identity = LocalTlsIdentity(
            hostIp = cleanIp,
            certificate = cert,
            fingerprintHex = fingerprintHex,
            serverSocketFactory = sslContext.serverSocketFactory,
            pemCertificate = pem
        )
        cachedIdentity = identity
        identity
    }

    fun exportCertificateFile(hostIp: String): File? {
        val appCtx = context ?: return null
        val identity = getOrCreateIdentity(hostIp)
        val dir = File(appCtx.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "ramadanquiz_local_cert.crt")
        file.writeText(identity.pemCertificate, Charsets.UTF_8)
        return file
    }

    private fun generateSelfSignedX509(hostIp: String): X509Certificate {
        val now = System.currentTimeMillis()
        val notBefore = Date(now - 24L * 60L * 60L * 1000L)
        val notAfter = Date(now + 365L * 24L * 60L * 60L * 1000L)
        val serial = BigInteger(63, SecureRandom()).max(BigInteger.ONE)

        val sha256WithRsaAlg = derSequence(
            derOid(intArrayOf(1, 2, 840, 113549, 1, 1, 11)),
            byteArrayOf(0x05, 0x00)
        )

        val name = derSequence(
            derSet(derSequence(derOid(intArrayOf(2, 5, 4, 3)), derUtf8String("RamadanQuiz LAN"))),
            derSet(derSequence(derOid(intArrayOf(2, 5, 4, 10)), derUtf8String("RamadanQuiz")))
        )

        val sanItems = mutableListOf<ByteArray>()
        sanItems += tlv(0x82, "ramadanquiz.local".toByteArray(Charsets.US_ASCII))
        sanItems += tlv(0x82, "localhost".toByteArray(Charsets.US_ASCII))
        sanItems += tlv(0x87, byteArrayOf(127, 0, 0, 1))
        parseIpv4BytesOrNull(hostIp)?.let { ipBytes ->
            if (!ipBytes.contentEquals(byteArrayOf(127, 0, 0, 1))) {
                sanItems += tlv(0x87, ipBytes)
            }
        }

        val basicConstraintsExt = derSequence(
            derOid(intArrayOf(2, 5, 29, 19)),
            byteArrayOf(0x01, 0x01, 0xFF.toByte()), // critical = true
            tlv(0x04, derSequence()) // CA = false
        )
        val keyUsageExt = derSequence(
            derOid(intArrayOf(2, 5, 29, 15)),
            byteArrayOf(0x01, 0x01, 0xFF.toByte()), // critical = true
            tlv(0x04, derBitString(byteArrayOf(0xA0.toByte()), unusedBits = 5))
        )
        val extKeyUsageExt = derSequence(
            derOid(intArrayOf(2, 5, 29, 37)),
            tlv(0x04, derSequence(derOid(intArrayOf(1, 3, 6, 1, 5, 5, 7, 3, 1))))
        )
        val sanExt = derSequence(
            derOid(intArrayOf(2, 5, 29, 17)),
            tlv(0x04, derSequence(*sanItems.toTypedArray()))
        )

        val tbsCert = derSequence(
            tlv(0xA0, derInteger(BigInteger.valueOf(2))), // v3
            derInteger(serial),
            sha256WithRsaAlg,
            name,
            derSequence(derUtcTime(notBefore), derUtcTime(notAfter)),
            name,
            cachedKeyPair.public.encoded,
            tlv(0xA3, derSequence(basicConstraintsExt, keyUsageExt, extKeyUsageExt, sanExt))
        )

        val sig = Signature.getInstance("SHA256withRSA").apply {
            initSign(cachedKeyPair.private)
            update(tbsCert)
        }.sign()

        val fullCertDer = derSequence(
            tbsCert,
            sha256WithRsaAlg,
            derBitString(sig, unusedBits = 0)
        )
        return CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(fullCertDer)) as X509Certificate
    }

    private fun parseIpv4BytesOrNull(ip: String): ByteArray? {
        val parts = ip.trim().split('.')
        if (parts.size != 4) return null
        val bytes = ByteArray(4)
        for (i in 0..3) {
            val n = parts[i].toIntOrNull() ?: return null
            if (n !in 0..255) return null
            bytes[i] = n.toByte()
        }
        return runCatching { InetAddress.getByAddress(bytes) as? Inet4Address }.getOrNull()?.address
    }

    private fun buildPem(der: ByteArray): String {
        val b64 = encodeBase64(der).chunked(64).joinToString("\n")
        return "-----BEGIN CERTIFICATE-----\n$b64\n-----END CERTIFICATE-----\n"
    }

    private fun tlv(tag: Int, content: ByteArray): ByteArray {
        val len = encodeDerLength(content.size)
        return byteArrayOf(tag.toByte()) + len + content
    }

    private fun encodeDerLength(length: Int): ByteArray {
        if (length < 128) return byteArrayOf(length.toByte())
        val bytes = mutableListOf<Byte>()
        var v = length
        while (v > 0) {
            bytes.add(0, (v and 0xFF).toByte())
            v = v ushr 8
        }
        return byteArrayOf((0x80 or bytes.size).toByte()) + bytes.toByteArray()
    }

    private fun derSequence(vararg items: ByteArray): ByteArray {
        val total = items.sumOf { it.size }
        val buf = ByteArray(total)
        var pos = 0
        for (item in items) {
            System.arraycopy(item, 0, buf, pos, item.size)
            pos += item.size
        }
        return tlv(0x30, buf)
    }

    private fun derSet(vararg items: ByteArray): ByteArray {
        val total = items.sumOf { it.size }
        val buf = ByteArray(total)
        var pos = 0
        for (item in items) {
            System.arraycopy(item, 0, buf, pos, item.size)
            pos += item.size
        }
        return tlv(0x31, buf)
    }

    private fun derInteger(value: BigInteger): ByteArray = tlv(0x02, value.toByteArray())

    private fun derBitString(bytes: ByteArray, unusedBits: Int): ByteArray =
        tlv(0x03, byteArrayOf(unusedBits.toByte()) + bytes)

    private fun derUtf8String(text: String): ByteArray =
        tlv(0x0C, text.toByteArray(Charsets.UTF_8))

    private fun derUtcTime(date: Date): ByteArray {
        val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return tlv(0x17, fmt.format(date).toByteArray(Charsets.US_ASCII))
    }

    private fun derOid(components: IntArray): ByteArray {
        val out = mutableListOf<Byte>()
        out += (components[0] * 40 + components[1]).toByte()
        for (i in 2 until components.size) {
            var v = components[i]
            val enc = mutableListOf<Byte>()
            enc += (v and 0x7F).toByte()
            v = v ushr 7
            while (v > 0) {
                enc.add(0, ((v and 0x7F) or 0x80).toByte())
                v = v ushr 7
            }
            out += enc
        }
        return tlv(0x06, out.toByteArray())
    }

    companion object {
        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        }

        fun encodeBase64(data: ByteArray): String {
            return runCatching {
                Base64.encodeToString(data, Base64.NO_WRAP)
            }.getOrElse {
                encodeBase64Pure(data)
            }
        }

        internal fun encodeBase64Pure(data: ByteArray): String {
            val table = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
            val sb = StringBuilder(((data.size + 2) / 3) * 4)
            var i = 0
            while (i < data.size) {
                val b0 = data[i].toInt() and 0xFF
                val hasB1 = i + 1 < data.size
                val hasB2 = i + 2 < data.size
                val b1 = if (hasB1) data[i + 1].toInt() and 0xFF else 0
                val b2 = if (hasB2) data[i + 2].toInt() and 0xFF else 0
                val triplet = (b0 shl 16) or (b1 shl 8) or b2
                sb.append(table[(triplet ushr 18) and 0x3F])
                sb.append(table[(triplet ushr 12) and 0x3F])
                sb.append(if (hasB1) table[(triplet ushr 6) and 0x3F] else '=')
                sb.append(if (hasB2) table[triplet and 0x3F] else '=')
                i += 3
            }
            return sb.toString()
        }
    }
}

/**
 * Scoped certificate-fingerprint registry for local Wi-Fi HTTPS servers only.
 * Never alters TLS verification for public domains; applies exclusively to RFC-1918 private IPs and localhost.
 */
object LocalTlsTrustRegistry {
    private val pinnedFingerprints = ConcurrentHashMap<String, String>()

    fun rememberHostFingerprint(host: String, port: Int, fingerprintHex: String) {
        val cleanHost = host.trim().lowercase()
        val cleanFp = normalizeFingerprint(fingerprintHex) ?: return
        if (!isPrivateLanHost(cleanHost)) return
        pinnedFingerprints["$cleanHost:$port"] = cleanFp
    }

    fun rememberFromRawLink(rawUrlOrLink: String, fallbackFingerprint: String? = null) {
        val parsedUrl = runCatching { URL(rawUrlOrLink.substringBefore('?').substringBefore('#')) }.getOrNull()
        val queryFp = extractFpQueryParam(rawUrlOrLink)
        val effectiveFp = normalizeFingerprint(fallbackFingerprint ?: queryFp) ?: return
        if (parsedUrl != null && parsedUrl.protocol.equals("https", true)) {
            val port = if (parsedUrl.port > 0) parsedUrl.port else 8080
            rememberHostFingerprint(parsedUrl.host, port, effectiveFp)
        }
    }

    fun resolvePinnedFingerprint(host: String, port: Int): String? =
        pinnedFingerprints["${host.trim().lowercase()}:$port"]

    fun clearAllForTesting() {
        pinnedFingerprints.clear()
    }

    fun configureConnectionIfHttps(
        conn: HttpURLConnection,
        rawUrl: String,
        explicitFingerprint: String? = null
    ) {
        if (conn !is HttpsURLConnection) return
        val url = runCatching { URL(rawUrl) }.getOrNull() ?: return
        val host = url.host.orEmpty().lowercase()
        if (!isPrivateLanHost(host)) return

        val port = if (url.port > 0) url.port else 8080
        val fpFromQuery = extractFpQueryParam(rawUrl)
        val initialExpected = normalizeFingerprint(explicitFingerprint ?: fpFromQuery)
        if (initialExpected != null) {
            pinnedFingerprints["$host:$port"] = initialExpected
        }

        val (sslFactory, hostnameVerifier) = createScopedLanTlsConfig(host, port, initialExpected)
        conn.sslSocketFactory = sslFactory
        conn.hostnameVerifier = hostnameVerifier
    }

    fun createScopedLanTlsConfig(
        host: String,
        port: Int,
        expectedFingerprint: String? = null
    ): Pair<SSLSocketFactory, HostnameVerifier> {
        val cleanHost = host.trim().lowercase()
        require(isPrivateLanHost(cleanHost)) { "يُسمح بتثبيت الشهادة المحلية لعناوين الشبكة الداخلية فقط" }

        val defaultTmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply {
            init(null as KeyStore?)
        }
        val systemTrust = defaultTmf.trustManagers.filterIsInstance<X509TrustManager>().firstOrNull()

        val pinnedTrustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                systemTrust?.checkClientTrusted(chain, authType)
            }

            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                val leaf = chain?.firstOrNull()
                    ?: throw CertificateException("لم يتم استلام شهادة من الخادم المحلي")
                val leafFp = LocalTlsCertificateManager.sha256Hex(leaf.encoded)
                val pinned = normalizeFingerprint(expectedFingerprint)
                    ?: pinnedFingerprints["$cleanHost:$port"]

                if (pinned != null) {
                    if (!leafFp.equals(pinned, ignoreCase = true)) {
                        throw CertificateException("بصمة شهادة الخادم المحلي لا تطابق الجلسة الموثوقة")
                    }
                    return
                }

                // Try system CA trust first; if self-signed LAN server cert on private IP, pin on first use (TOFU)
                val systemTrusted = runCatching {
                    systemTrust?.checkServerTrusted(chain, authType)
                    true
                }.getOrDefault(false)
                if (systemTrusted) return

                val isSelfSigned = leaf.subjectX500Principal == leaf.issuerX500Principal
                if (isSelfSigned && chain.size == 1) {
                    val prev = pinnedFingerprints.putIfAbsent("$cleanHost:$port", leafFp)
                    if (prev != null && !prev.equals(leafFp, ignoreCase = true)) {
                        throw CertificateException("تغيّرت بصمة شهادة الخادم المحلي بشكل غير متوقع")
                    }
                    return
                }
                throw CertificateException("تعذر التحقق من شهادة الخادم المحلي")
            }

            override fun getAcceptedIssuers(): Array<X509Certificate> =
                systemTrust?.acceptedIssuers ?: emptyArray()
        }

        val sslCtx = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(pinnedTrustManager), SecureRandom())
        }
        val verifier = HostnameVerifier { hostname, session ->
            val h = hostname.lowercase()
            if (!isPrivateLanHost(h) || h != cleanHost) return@HostnameVerifier false
            val peerLeaf = runCatching { session.peerCertificates.firstOrNull() as? X509Certificate }.getOrNull()
                ?: return@HostnameVerifier false
            val leafFp = LocalTlsCertificateManager.sha256Hex(peerLeaf.encoded)
            val pinned = normalizeFingerprint(expectedFingerprint) ?: pinnedFingerprints["$cleanHost:$port"]
            if (pinned != null) {
                leafFp.equals(pinned, ignoreCase = true)
            } else {
                throw SSLPeerUnverifiedException("لم يتم العثور على بصمة شهادة محلية موثوقة")
            }
        }
        return sslCtx.socketFactory to verifier
    }

    fun extractFpQueryParam(raw: String): String? {
        val clean = raw.trim()
        val queryStart = clean.indexOf('?')
        if (queryStart < 0) return null
        val query = clean.substring(queryStart + 1).substringBefore('#')
        for (pair in query.split('&')) {
            val eq = pair.indexOf('=')
            if (eq > 0 && pair.substring(0, eq).equals("fp", ignoreCase = true)) {
                val decoded = runCatching { URLDecoder.decode(pair.substring(eq + 1), "UTF-8") }
                    .getOrDefault(pair.substring(eq + 1))
                return normalizeFingerprint(decoded)
            }
        }
        return null
    }

    fun normalizeFingerprint(raw: String?): String? {
        val hex = raw.orEmpty().trim().replace(":", "").lowercase()
        return hex.takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
    }

    fun isPrivateLanHost(host: String): Boolean {
        val h = host.trim().lowercase()
        if (h.isBlank()) return false
        return h == "localhost" ||
            h == "127.0.0.1" ||
            h.startsWith("192.168.") ||
            h.startsWith("10.") ||
            h.matches(Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*"))
    }
}
