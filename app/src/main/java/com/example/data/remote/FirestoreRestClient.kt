package com.example.data.remote

import android.util.Log
import com.example.domain.model.AccessRole
import com.example.domain.model.ActivationStatus
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.UserActivation
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class FirestoreRestException(
    val httpCode: Int,
    val status: String,
    override val message: String
) : IOException(message)

/**
 * Official Google Cloud Firestore v1 HTTPS REST fallback client.
 * Guarantees reliable connectivity even on mobile/Wi-Fi networks or ISPs where
 * Firestore SDK's persistent gRPC HTTP/2 channel fails with UNAVAILABLE.
 */
class FirestoreRestClient(
    private val projectId: String,
    private val databaseId: String,
    private val apiKey: String
) {
    private val normalizedDatabaseId: String
        get() = databaseId.trim().ifBlank { "(default)" }

    private val documentPathPrefix: String
        get() = "projects/$projectId/databases/$normalizedDatabaseId/documents"

    private val baseDocumentsUrl: String
        get() = "https://firestore.googleapis.com/v1/$documentPathPrefix"

    private val commitUrl: String
        get() = "https://firestore.googleapis.com/v1/$documentPathPrefix:commit"

    private val runQueryUrl: String
        get() = "https://firestore.googleapis.com/v1/$documentPathPrefix:runQuery"

    val isConfigured: Boolean
        get() = projectId.isNotBlank()

    suspend fun getActivation(docId: String): UserActivation? = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext null
        val encodedId = URLEncoder.encode(docId, "UTF-8")
        val url = appendApiKey("$baseDocumentsUrl/activations/$encodedId")
        val token = fetchIdTokenOrNull()
        val response = executeRequest(method = "GET", urlString = url, idToken = token, allowNotFound = true)
            ?: return@withContext null
        parseDocumentJson(JSONObject(response))
    }

    suspend fun listActivations(pageSize: Int = 300): List<UserActivation> = withContext(Dispatchers.IO) {
        if (!isConfigured) throw FirestoreRestException(0, "UNCONFIGURED", "معرف مشروع Firebase غير متوفر.")
        val result = mutableListOf<UserActivation>()
        var pageToken: String? = null
        val token = fetchIdTokenOrNull()

        do {
            val base = "$baseDocumentsUrl/activations?pageSize=$pageSize" +
                (if (!pageToken.isNullOrBlank()) "&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}" else "")
            val response = executeRequest(
                method = "GET",
                urlString = appendApiKey(base),
                idToken = token
            ) ?: break

            val json = JSONObject(response)
            val docs = json.optJSONArray("documents")
            if (docs != null) {
                for (i in 0 until docs.length()) {
                    val doc = docs.optJSONObject(i) ?: continue
                    parseDocumentJson(doc)?.let { result.add(it) }
                }
            }
            pageToken = json.optString("nextPageToken").takeIf { it.isNotBlank() }
        } while (pageToken != null)

        result.sortedByDescending { it.updatedAtMillis ?: it.createdAtMillis ?: 0L }
    }

    suspend fun queryActivationByEmail(email: String): UserActivation? = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (!isConfigured || cleanEmail.isBlank()) return@withContext null
        val token = fetchIdTokenOrNull()

        val body = JSONObject().apply {
            put(
                "structuredQuery",
                JSONObject().apply {
                    put("from", JSONArray().put(JSONObject().put("collectionId", "activations")))
                    put(
                        "where",
                        JSONObject().apply {
                            put(
                                "fieldFilter",
                                JSONObject().apply {
                                    put("field", JSONObject().put("fieldPath", "email"))
                                    put("op", "EQUAL")
                                    put("value", JSONObject().put("stringValue", cleanEmail))
                                }
                            )
                        }
                    )
                    put("limit", 1)
                }
            )
        }

        val response = executeRequest(
            method = "POST",
            urlString = appendApiKey(runQueryUrl),
            idToken = token,
            bodyJson = body.toString()
        ) ?: return@withContext null

        val array = JSONArray(response)
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val doc = item.optJSONObject("document") ?: continue
            parseDocumentJson(doc)?.let { return@withContext it }
        }
        null
    }

    suspend fun isDelegatedAdmin(uid: String): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured || uid.isBlank()) return@withContext false
        val token = fetchIdTokenOrNull()
        val encodedUid = URLEncoder.encode(uid, "UTF-8")
        val response = executeRequest(
            method = "GET",
            urlString = appendApiKey("$baseDocumentsUrl/admins/$encodedUid"),
            idToken = token,
            allowNotFound = true
        )
        response != null
    }

    suspend fun getRawDocument(relativeDocPath: String): Map<String, Any?>? = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext null
        val encodedPath = encodeRelativePath(relativeDocPath)
        val token = fetchIdTokenOrNull()
        val response = executeRequest(
            method = "GET",
            urlString = appendApiKey("$baseDocumentsUrl/$encodedPath"),
            idToken = token,
            allowNotFound = true
        ) ?: return@withContext null
        parseRawDocumentJson(JSONObject(response))?.second
    }

    suspend fun listRawDocuments(
        relativeCollectionPath: String,
        pageSize: Int = 300
    ): List<Pair<String, Map<String, Any?>>> = withContext(Dispatchers.IO) {
        if (!isConfigured) throw FirestoreRestException(0, "UNCONFIGURED", "معرف مشروع Firebase غير متوفر.")
        val encodedPath = encodeRelativePath(relativeCollectionPath)
        val result = mutableListOf<Pair<String, Map<String, Any?>>>()
        var pageToken: String? = null
        val token = fetchIdTokenOrNull()

        do {
            val base = "$baseDocumentsUrl/$encodedPath?pageSize=$pageSize" +
                (if (!pageToken.isNullOrBlank()) "&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}" else "")
            val response = executeRequest(
                method = "GET",
                urlString = appendApiKey(base),
                idToken = token,
                allowNotFound = true
            ) ?: break

            val json = JSONObject(response)
            val docs = json.optJSONArray("documents")
            if (docs != null) {
                for (i in 0 until docs.length()) {
                    val doc = docs.optJSONObject(i) ?: continue
                    parseRawDocumentJson(doc)?.let { result.add(it) }
                }
            }
            pageToken = json.optString("nextPageToken").takeIf { it.isNotBlank() }
        } while (pageToken != null)

        result
    }

    suspend fun commitSetRawDocument(
        relativeDocPath: String,
        fields: Map<String, Any>,
        requireNotExists: Boolean = false
    ) = withContext(Dispatchers.IO) {
        if (!isConfigured) throw FirestoreRestException(0, "UNCONFIGURED", "معرف مشروع Firebase غير متوفر.")
        val cleanPath = relativeDocPath.trim('/')
        val token = fetchIdTokenOrNull()

        val restFields = JSONObject()
        val transforms = JSONArray()

        for ((key, value) in fields) {
            if (isServerTimestamp(value)) {
                transforms.put(
                    JSONObject().apply {
                        put("fieldPath", key)
                        put("setToServerValue", "REQUEST_TIME")
                    }
                )
            } else {
                toFirestoreValue(value)?.let { restFields.put(key, it) }
            }
        }

        val writeObj = JSONObject().apply {
            put(
                "update",
                JSONObject().apply {
                    put("name", "$documentPathPrefix/$cleanPath")
                    put("fields", restFields)
                }
            )
            if (requireNotExists) {
                put("currentDocument", JSONObject().put("exists", false))
            }
            if (transforms.length() > 0) {
                put("updateTransforms", transforms)
            }
        }

        val payload = JSONObject().put("writes", JSONArray().put(writeObj))
        executeRequest(
            method = "POST",
            urlString = appendApiKey(commitUrl),
            idToken = token,
            bodyJson = payload.toString()
        )
    }

    suspend fun commitUpdateRawDocument(
        relativeDocPath: String,
        updates: Map<String, Any>
    ) = withContext(Dispatchers.IO) {
        if (!isConfigured) throw FirestoreRestException(0, "UNCONFIGURED", "معرف مشروع Firebase غير متوفر.")
        val cleanPath = relativeDocPath.trim('/')
        val token = fetchIdTokenOrNull()

        val restFields = JSONObject()
        val maskPaths = JSONArray()
        val transforms = JSONArray()

        for ((key, value) in updates) {
            when {
                isServerTimestamp(value) -> {
                    transforms.put(
                        JSONObject().apply {
                            put("fieldPath", key)
                            put("setToServerValue", "REQUEST_TIME")
                        }
                    )
                }
                isFieldDelete(value) -> {
                    maskPaths.put(key)
                }
                else -> {
                    toFirestoreValue(value)?.let {
                        restFields.put(key, it)
                        maskPaths.put(key)
                    }
                }
            }
        }

        val writeObj = JSONObject().apply {
            put(
                "update",
                JSONObject().apply {
                    put("name", "$documentPathPrefix/$cleanPath")
                    put("fields", restFields)
                }
            )
            put("updateMask", JSONObject().put("fieldPaths", maskPaths))
            put("currentDocument", JSONObject().put("exists", true))
            if (transforms.length() > 0) {
                put("updateTransforms", transforms)
            }
        }

        val payload = JSONObject().put("writes", JSONArray().put(writeObj))
        executeRequest(
            method = "POST",
            urlString = appendApiKey(commitUrl),
            idToken = token,
            bodyJson = payload.toString()
        )
    }

    suspend fun deleteRawDocument(relativeDocPath: String) = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext
        val token = fetchIdTokenOrNull()
        val encodedPath = encodeRelativePath(relativeDocPath)
        executeRequest(
            method = "DELETE",
            urlString = appendApiKey("$baseDocumentsUrl/$encodedPath"),
            idToken = token,
            allowNotFound = true
        )
    }

    suspend fun commitSetDocument(
        collection: String,
        docId: String,
        fields: Map<String, Any>,
        requireNotExists: Boolean = false
    ) {
        commitSetRawDocument("$collection/$docId", fields, requireNotExists)
    }

    suspend fun commitUpdateDocument(
        collection: String,
        docId: String,
        updates: Map<String, Any>
    ) {
        commitUpdateRawDocument("$collection/$docId", updates)
    }

    suspend fun deleteDocument(collection: String, docId: String) {
        deleteRawDocument("$collection/$docId")
    }

    private fun encodeRelativePath(relativePath: String): String =
        relativePath.trim('/')
            .split('/')
            .filter { it.isNotBlank() }
            .joinToString("/") { segment ->
                URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
            }

    private suspend fun fetchIdTokenOrNull(): String? {
        return try {
            Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    private fun appendApiKey(url: String): String {
        if (apiKey.isBlank()) return url
        val sep = if (url.contains('?')) '&' else '?'
        return "$url${sep}key=${URLEncoder.encode(apiKey, "UTF-8")}"
    }

    private fun executeRequest(
        method: String,
        urlString: String,
        idToken: String?,
        bodyJson: String? = null,
        allowNotFound: Boolean = false
    ): String? {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 15_000
            useCaches = false
            setRequestProperty("Accept", "application/json")
            if (!idToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $idToken")
            }
            if (bodyJson != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
        }

        return try {
            if (bodyJson != null) {
                connection.outputStream.use { os ->
                    os.write(bodyJson.toByteArray(Charsets.UTF_8))
                }
            }

            val code = connection.responseCode
            if (code in 200..299) {
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                val errBody = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val isMissingDatabase = code == HttpURLConnection.HTTP_NOT_FOUND &&
                    errBody.contains("database", ignoreCase = true) &&
                    errBody.contains("does not exist", ignoreCase = true)
                if (code == HttpURLConnection.HTTP_NOT_FOUND && allowNotFound && !isMissingDatabase) {
                    return null
                }
                val parsed = parseErrorPayload(code, errBody)
                val safeUrl = urlString.replace(Regex("([?&]key=)[^&]+"), "$1REDACTED")
                Log.w("FirestoreRestClient", "HTTP $code [$method $safeUrl]: $errBody")
                throw parsed
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun parseErrorPayload(httpCode: Int, errBody: String): FirestoreRestException {
        return try {
            val json = JSONObject(errBody)
            val errObj = json.optJSONObject("error") ?: json
            val status = errObj.optString("status").ifBlank { "HTTP_$httpCode" }
            val msg = errObj.optString("message").ifBlank { errBody.take(220) }
            FirestoreRestException(httpCode = httpCode, status = status, message = msg)
        } catch (_: Exception) {
            FirestoreRestException(
                httpCode = httpCode,
                status = "HTTP_$httpCode",
                message = errBody.ifBlank { "فشل الاتصال بالخادم (HTTP $httpCode)" }
            )
        }
    }

    private fun isServerTimestamp(value: Any): Boolean {
        val sentinel = FieldValue.serverTimestamp()
        return value == sentinel || value.javaClass.name.contains("ServerTimestampFieldValue")
    }

    private fun isFieldDelete(value: Any): Boolean {
        val sentinel = FieldValue.delete()
        return value == sentinel || value.javaClass.name.contains("DeleteFieldValue")
    }

    internal fun toFirestoreValue(value: Any?): JSONObject? {
        return when (value) {
            null -> JSONObject().put("nullValue", JSONObject.NULL)
            is String -> JSONObject().put("stringValue", value)
            is Boolean -> JSONObject().put("booleanValue", value)
            is Byte, is Short, is Int, is Long -> JSONObject().put("integerValue", (value as Number).toLong().toString())
            is Double, is Float -> JSONObject().put("doubleValue", (value as Number).toDouble())
            is Date -> JSONObject().put("timestampValue", formatIsoTimestamp(value))
            is Timestamp -> JSONObject().put("timestampValue", formatIsoTimestamp(value.toDate()))
            is Map<*, *> -> {
                val mapFields = JSONObject()
                for ((k, v) in value) {
                    val key = k as? String ?: continue
                    toFirestoreValue(v)?.let { mapFields.put(key, it) }
                }
                JSONObject().put("mapValue", JSONObject().put("fields", mapFields))
            }
            is Iterable<*> -> {
                val arr = JSONArray()
                for (item in value) {
                    toFirestoreValue(item)?.let { arr.put(it) }
                }
                JSONObject().put("arrayValue", JSONObject().put("values", arr))
            }
            is Array<*> -> {
                val arr = JSONArray()
                for (item in value) {
                    toFirestoreValue(item)?.let { arr.put(it) }
                }
                JSONObject().put("arrayValue", JSONObject().put("values", arr))
            }
            else -> JSONObject().put("stringValue", value.toString())
        }
    }

    internal fun fromFirestoreValue(valueObj: JSONObject): Any? {
        return when {
            valueObj.has("nullValue") -> null
            valueObj.has("stringValue") -> valueObj.optString("stringValue")
            valueObj.has("booleanValue") -> valueObj.optBoolean("booleanValue")
            valueObj.has("integerValue") -> valueObj.optString("integerValue").toLongOrNull() ?: 0L
            valueObj.has("doubleValue") -> valueObj.optDouble("doubleValue")
            valueObj.has("timestampValue") -> {
                val ts = valueObj.optString("timestampValue")
                parseIsoTimestamp(ts)?.let { Timestamp(Date(it)) }
            }
            valueObj.has("mapValue") -> {
                val fieldsObj = valueObj.optJSONObject("mapValue")?.optJSONObject("fields")
                    ?: return emptyMap<String, Any?>()
                parseFieldsObject(fieldsObj)
            }
            valueObj.has("arrayValue") -> {
                val arr = valueObj.optJSONObject("arrayValue")?.optJSONArray("values")
                    ?: return emptyList<Any?>()
                buildList {
                    for (i in 0 until arr.length()) {
                        val itemObj = arr.optJSONObject(i) ?: continue
                        add(fromFirestoreValue(itemObj))
                    }
                }
            }
            else -> null
        }
    }

    private fun parseFieldsObject(fields: JSONObject): Map<String, Any?> {
        val result = linkedMapOf<String, Any?>()
        val keys = fields.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val valueObj = fields.optJSONObject(key) ?: continue
            result[key] = fromFirestoreValue(valueObj)
        }
        return result
    }

    private fun parseRawDocumentJson(doc: JSONObject): Pair<String, Map<String, Any?>>? {
        val fullName = doc.optString("name")
        val docId = fullName.substringAfterLast('/')
        if (docId.isBlank()) return null
        val fields = doc.optJSONObject("fields") ?: JSONObject()
        return docId to parseFieldsObject(fields)
    }

    internal fun parseRawDocumentJsonString(docJson: String): Pair<String, Map<String, Any?>>? =
        parseRawDocumentJson(JSONObject(docJson))

    private fun parseDocumentJson(doc: JSONObject): UserActivation? {
        val fullName = doc.optString("name")
        val docId = fullName.substringAfterLast('/')
        if (docId.isBlank()) return null

        val fields = doc.optJSONObject("fields") ?: return null

        fun str(key: String): String =
            fields.optJSONObject(key)?.optString("stringValue").orEmpty()

        fun lng(key: String, default: Long = 0L): Long {
            val obj = fields.optJSONObject(key) ?: return default
            val intStr = obj.optString("integerValue")
            return intStr.toLongOrNull() ?: default
        }

        fun bool(key: String, default: Boolean = false): Boolean {
            val obj = fields.optJSONObject(key) ?: return default
            return if (obj.has("booleanValue")) obj.optBoolean("booleanValue", default) else default
        }

        fun tsMillis(key: String): Long? {
            val ts = fields.optJSONObject(key)?.optString("timestampValue")?.takeIf { it.isNotBlank() }
                ?: return null
            return parseIsoTimestamp(ts)
        }

        val resolvedPlan = SubscriptionPlan.fromCode(str("requestedPlan"))
        val resolvedUid = str("userId").ifBlank { docId }

        return UserActivation(
            userId = resolvedUid,
            displayName = str("displayName"),
            email = str("email"),
            organizationName = str("organizationName"),
            note = str("note"),
            requestedRole = AccessRole.fromCode(str("requestedRole")),
            approvedRole = AccessRole.fromCode(str("approvedRole")),
            requestedPlan = resolvedPlan,
            requestedDays = lng("requestedDays", 30L).toInt().coerceIn(1, 36500),
            approvedDays = lng("approvedDays", 0L).toInt().coerceIn(0, 36500),
            status = ActivationStatus.fromCode(str("status")),
            rejectionReason = str("rejectionReason"),
            usedTrial = bool("usedTrial") || resolvedPlan.isTrial,
            deviceSignatureKey = str("deviceSignatureKey"),
            boundDeviceKey = str("boundDeviceKey"),
            deviceModel = str("deviceModel"),
            createdAtMillis = tsMillis("createdAt"),
            updatedAtMillis = tsMillis("updatedAt"),
            activatedAtMillis = tsMillis("activatedAt"),
            expiresAtMillis = tsMillis("expiresAt")
        )
    }

    internal fun parseActivationDocumentJson(docJson: String): UserActivation? =
        parseDocumentJson(JSONObject(docJson))

    companion object {
        fun fromFirebaseApp(app: FirebaseApp, databaseId: String): FirestoreRestClient {
            return FirestoreRestClient(
                projectId = app.options.projectId.orEmpty(),
                databaseId = databaseId,
                apiKey = app.options.apiKey
            )
        }

        private fun formatIsoTimestamp(date: Date): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf.format(date)
        }

        internal fun parseIsoTimestamp(iso: String): Long? {
            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSSSSSSSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'"
            )
            val normalized = if (iso.contains('.')) {
                val dotIdx = iso.indexOf('.')
                val zIdx = iso.indexOf('Z', dotIdx)
                if (zIdx > dotIdx) {
                    val frac = iso.substring(dotIdx + 1, zIdx).take(3).padEnd(3, '0')
                    iso.substring(0, dotIdx + 1) + frac + "Z"
                } else iso
            } else iso

            for (pattern in patterns) {
                try {
                    val sdf = SimpleDateFormat(pattern, Locale.US)
                    sdf.timeZone = TimeZone.getTimeZone("UTC")
                    return sdf.parse(normalized)?.time
                } catch (_: Exception) {
                    // try next
                }
            }
            return null
        }
    }
}
