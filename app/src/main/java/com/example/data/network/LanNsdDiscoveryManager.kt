package com.example.data.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.domain.model.LocalBroadcastCodeCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

data class DiscoveredLanRoom(
    val serviceName: String,
    val competitionName: String,
    val hostIp: String,
    val port: Int,
    val useHttps: Boolean,
    val tlsFingerprint: String? = null,
    val lastSeenAtMs: Long = System.currentTimeMillis()
) {
    val baseUrl: String
        get() = "${if (useHttps) "https" else "http"}://$hostIp:$port"

    val localBroadcastCode: String?
        get() = LocalBroadcastCodeCodec.encode(hostIp, port, useHttps = useHttps)

    val connectTargetUrl: String
        get() = if (useHttps && !tlsFingerprint.isNullOrBlank()) "$baseUrl?fp=$tlsFingerprint" else baseUrl
}

/**
 * Manages mDNS / DNS-SD local network advertisement and discovery via Android NsdManager.
 * Service type: _ramadanquiz._tcp.
 */
class LanNsdDiscoveryManager(
    context: Context?
) {
    private val appContext: Context? = context?.applicationContext
    private val nsdManager: NsdManager? = runCatching {
        appContext?.getSystemService(Context.NSD_SERVICE) as? NsdManager
    }.getOrNull()
    private val wifiManager: WifiManager? = runCatching {
        appContext?.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    }.getOrNull()

    private val lock = Any()
    private var multicastLock: WifiManager.MulticastLock? = null

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var registeredSignature: String? = null

    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var discoveryRefCount = 0
    private var resolveExecutor: ExecutorService? = null
    private val activeServiceCallbacks = ConcurrentHashMap<String, Any>()
    private val resolveQueue = java.util.ArrayDeque<NsdServiceInfo>()
    private var isResolvingLegacy = false

    private val _isRegistered = MutableStateFlow(false)
    val isRegistered: StateFlow<Boolean> = _isRegistered.asStateFlow()

    private val _registeredServiceName = MutableStateFlow<String?>(null)
    val registeredServiceName: StateFlow<String?> = _registeredServiceName.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _discoveredRooms = MutableStateFlow<List<DiscoveredLanRoom>>(emptyList())
    val discoveredRooms: StateFlow<List<DiscoveredLanRoom>> = _discoveredRooms.asStateFlow()

    fun registerHostService(
        competitionName: String,
        port: Int,
        useHttps: Boolean,
        tlsFingerprint: String?
    ) {
        val manager = nsdManager ?: return
        val signature = "$competitionName|$port|$useHttps|${tlsFingerprint.orEmpty()}"
        synchronized(lock) {
            if (registrationListener != null && registeredSignature == signature) {
                return
            }
            unregisterHostServiceLocked(manager)
            acquireMulticastLockLocked()

            val displayComp = competitionName.trim().ifBlank { "المسابقة الرمضانية" }
            val safeServiceName = buildSafeServiceName(displayComp)
            val serviceInfo = NsdServiceInfo().apply {
                serviceName = safeServiceName
                serviceType = SERVICE_TYPE
                setPort(port)
                runCatching {
                    setAttribute("name", trimUtf8(displayComp, 80))
                    setAttribute("proto", if (useHttps) "https" else "http")
                    setAttribute("port", port.toString())
                    if (useHttps && !tlsFingerprint.isNullOrBlank()) {
                        setAttribute("fp", tlsFingerprint)
                    }
                }
            }

            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(info: NsdServiceInfo) {
                    _isRegistered.value = true
                    _registeredServiceName.value = info.serviceName
                }

                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    _isRegistered.value = false
                }

                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                    _isRegistered.value = false
                    _registeredServiceName.value = null
                }

                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    _isRegistered.value = false
                }
            }
            registrationListener = listener
            registeredSignature = signature
            runCatching {
                manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
            }.onFailure {
                registrationListener = null
                registeredSignature = null
                _isRegistered.value = false
                releaseMulticastLockIfIdleLocked()
            }
        }
    }

    fun unregisterHostService() {
        val manager = nsdManager ?: return
        synchronized(lock) {
            unregisterHostServiceLocked(manager)
            releaseMulticastLockIfIdleLocked()
        }
    }

    private fun unregisterHostServiceLocked(manager: NsdManager) {
        registrationListener?.let { listener ->
            runCatching { manager.unregisterService(listener) }
        }
        registrationListener = null
        registeredSignature = null
        _isRegistered.value = false
        _registeredServiceName.value = null
    }

    fun startDiscovery() {
        val manager = nsdManager ?: return
        synchronized(lock) {
            discoveryRefCount++
            if (discoveryListener != null) return
            startDiscoveryInternalLocked(manager)
        }
    }

    fun stopDiscovery() {
        val manager = nsdManager ?: return
        synchronized(lock) {
            if (discoveryRefCount > 0) discoveryRefCount--
            if (discoveryRefCount == 0) {
                stopDiscoveryInternalLocked(manager)
                releaseMulticastLockIfIdleLocked()
            }
        }
    }

    fun refreshDiscovery() {
        val manager = nsdManager ?: return
        synchronized(lock) {
            if (discoveryRefCount <= 0) {
                discoveryRefCount = 1
            }
            stopDiscoveryInternalLocked(manager)
            _discoveredRooms.value = emptyList()
            startDiscoveryInternalLocked(manager)
        }
    }

    private fun startDiscoveryInternalLocked(manager: NsdManager) {
        acquireMulticastLockLocked()
        if (resolveExecutor == null || resolveExecutor?.isShutdown == true) {
            resolveExecutor = Executors.newSingleThreadExecutor()
        }
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _isDiscovering.value = true
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (!service.serviceType.contains("_ramadanquiz")) return
                if (service.serviceName == _registeredServiceName.value) {
                    // Still allow discovery on same-subnet tests unless strictly unwanted,
                    // or resolve normally so organizer can preview if desired.
                }
                enqueueResolve(service)
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                activeServiceCallbacks.remove(service.serviceName)?.let { cb ->
                    unregisterModernCallback(manager, cb)
                }
                _discoveredRooms.update { list ->
                    list.filterNot { it.serviceName == service.serviceName }
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _isDiscovering.value = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isDiscovering.value = false
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isDiscovering.value = false
            }
        }
        discoveryListener = listener
        runCatching {
            manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            discoveryListener = null
            _isDiscovering.value = false
        }
    }

    private fun stopDiscoveryInternalLocked(manager: NsdManager) {
        discoveryListener?.let { listener ->
            runCatching { manager.stopServiceDiscovery(listener) }
        }
        discoveryListener = null
        activeServiceCallbacks.values.forEach { cb -> unregisterModernCallback(manager, cb) }
        activeServiceCallbacks.clear()
        resolveQueue.clear()
        isResolvingLegacy = false
        _isDiscovering.value = false
    }

    private fun enqueueResolve(service: NsdServiceInfo) {
        val manager = nsdManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val exec = resolveExecutor ?: return
            val callback = object : NsdManager.ServiceInfoCallback {
                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                    activeServiceCallbacks.remove(service.serviceName)
                }

                override fun onServiceUpdated(serviceInfo: NsdServiceInfo) {
                    val hostIp = extractHostIpv4Api34(serviceInfo)
                    handleResolvedInfo(serviceInfo, hostIp)
                }

                override fun onServiceLost() {
                    activeServiceCallbacks.remove(service.serviceName)
                    _discoveredRooms.update { list ->
                        list.filterNot { it.serviceName == service.serviceName }
                    }
                }

                override fun onServiceInfoCallbackUnregistered() {
                    activeServiceCallbacks.remove(service.serviceName)
                }
            }
            activeServiceCallbacks.put(service.serviceName, callback)?.let { old ->
                unregisterModernCallback(manager, old)
            }
            runCatching {
                manager.registerServiceInfoCallback(service, exec, callback)
            }.onFailure {
                activeServiceCallbacks.remove(service.serviceName)
            }
        } else {
            synchronized(lock) {
                if (resolveQueue.none { it.serviceName == service.serviceName }) {
                    resolveQueue.addLast(service)
                }
                if (!isResolvingLegacy) {
                    isResolvingLegacy = true
                    pumpLegacyResolveLocked(manager)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun pumpLegacyResolveLocked(manager: NsdManager) {
        val next = resolveQueue.pollFirst()
        if (next == null) {
            isResolvingLegacy = false
            return
        }
        val resolveListener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                synchronized(lock) {
                    if (discoveryListener != null) pumpLegacyResolveLocked(manager)
                    else isResolvingLegacy = false
                }
            }

            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                val hostIp = extractHostIpv4Legacy(serviceInfo)
                handleResolvedInfo(serviceInfo, hostIp)
                synchronized(lock) {
                    if (discoveryListener != null) pumpLegacyResolveLocked(manager)
                    else isResolvingLegacy = false
                }
            }
        }
        runCatching {
            manager.resolveService(next, resolveListener)
        }.onFailure {
            synchronized(lock) {
                isResolvingLegacy = false
            }
        }
    }

    private fun handleResolvedInfo(serviceInfo: NsdServiceInfo, hostIp: String?) {
        if (hostIp.isNullOrBlank()) return
        val attrs = serviceInfo.attributes
        val parsed = parseServiceRecord(
            serviceName = serviceInfo.serviceName.orEmpty(),
            hostIp = hostIp,
            fallbackPort = serviceInfo.port,
            attributes = attrs
        ) ?: return

        if (parsed.useHttps && !parsed.tlsFingerprint.isNullOrBlank()) {
            LocalTlsTrustRegistry.rememberHostFingerprint(
                host = parsed.hostIp,
                port = parsed.port,
                fingerprintHex = parsed.tlsFingerprint
            )
        }

        _discoveredRooms.update { existing ->
            val filtered = existing.filterNot {
                it.hostIp == parsed.hostIp && it.port == parsed.port
            }
            (filtered + parsed).sortedByDescending { it.lastSeenAtMs }
        }
    }

    private fun extractHostIpv4Api34(info: NsdServiceInfo): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        val addrs: List<InetAddress> = info.hostAddresses
        return addrs.filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress }
            ?.hostAddress
            ?: addrs.firstOrNull()?.hostAddress
    }

    @Suppress("DEPRECATION")
    private fun extractHostIpv4Legacy(info: NsdServiceInfo): String? =
        info.host?.hostAddress

    private fun unregisterModernCallback(manager: NsdManager, cb: Any) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            cb is NsdManager.ServiceInfoCallback
        ) {
            runCatching { manager.unregisterServiceInfoCallback(cb) }
        }
    }

    private fun acquireMulticastLockLocked() {
        val wm = wifiManager ?: return
        if (multicastLock == null) {
            multicastLock = runCatching {
                wm.createMulticastLock("ramadanquiz_nsd_lock").apply {
                    setReferenceCounted(false)
                }
            }.getOrNull()
        }
        runCatching {
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        }
    }

    private fun releaseMulticastLockIfIdleLocked() {
        if (registrationListener == null && discoveryListener == null) {
            runCatching {
                if (multicastLock?.isHeld == true) {
                    multicastLock?.release()
                }
            }
        }
    }

    fun shutdown() {
        unregisterHostService()
        synchronized(lock) {
            discoveryRefCount = 0
            nsdManager?.let { stopDiscoveryInternalLocked(it) }
            releaseMulticastLockIfIdleLocked()
            resolveExecutor?.shutdownNow()
            resolveExecutor = null
        }
    }

    companion object {
        const val SERVICE_TYPE = "_ramadanquiz._tcp."

        fun parseServiceRecord(
            serviceName: String,
            hostIp: String,
            fallbackPort: Int,
            attributes: Map<String, ByteArray?>?
        ): DiscoveredLanRoom? {
            val cleanIp = hostIp.trim()
            if (cleanIp.isBlank()) return null

            val txtName = attributes?.get("name")?.toString(Charsets.UTF_8)?.trim().orEmpty()
            val proto = attributes?.get("proto")?.toString(Charsets.UTF_8)?.trim()?.lowercase().orEmpty()
            val txtPort = attributes?.get("port")?.toString(Charsets.UTF_8)?.trim()?.toIntOrNull()
            val fpRaw = attributes?.get("fp")?.toString(Charsets.UTF_8)?.trim().orEmpty()

            val effectivePort = (txtPort ?: fallbackPort).takeIf { it in 1..65535 } ?: return null
            val useHttps = proto == "https"
            val fp = if (useHttps) LocalTlsTrustRegistry.normalizeFingerprint(fpRaw) else null

            val resolvedTitle = txtName
                .ifBlank { serviceName.removePrefix("RamadanQuiz-").trim() }
                .ifBlank { "المسابقة الرمضانية" }

            return DiscoveredLanRoom(
                serviceName = serviceName,
                competitionName = resolvedTitle,
                hostIp = cleanIp,
                port = effectivePort,
                useHttps = useHttps,
                tlsFingerprint = fp
            )
        }

        private fun buildSafeServiceName(competitionName: String): String {
            val clean = competitionName.replace(Regex("[\\r\\n]+"), " ").trim()
            val base = if (clean.isBlank()) "المسابقة الرمضانية" else clean
            return trimUtf8(base, 54)
        }

        private fun trimUtf8(input: String, maxBytes: Int): String {
            val sb = StringBuilder()
            var used = 0
            for (ch in input) {
                val len = ch.toString().toByteArray(Charsets.UTF_8).size
                if (used + len > maxBytes) break
                sb.append(ch)
                used += len
            }
            return sb.toString().ifBlank { "RamadanQuiz" }
        }
    }
}
