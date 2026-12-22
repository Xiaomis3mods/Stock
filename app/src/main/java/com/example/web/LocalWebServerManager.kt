package com.example.web

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import com.example.data.UserRole
import com.example.util.ProductPhotoManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class WebServerUiState(
    val enabled: Boolean = false,
    val isRunning: Boolean = false,
    val port: Int = 8080,
    val localIp: String = "",
    val alternateIps: List<String> = emptyList(),
    val url: String = "",
    val activeSessions: Int = 0,
    val lastError: String = ""
)

data class WebSession(
    val token: String,
    val userId: Long,
    val username: String,
    val displayName: String,
    val role: UserRole,
    val expiresAt: Long
)

data class HttpRequest(
    val method: String,
    val path: String,
    val queryParams: Map<String, String>,
    val headers: Map<String, String>,
    val body: ByteArray
) {
    fun header(name: String): String = headers[name.lowercase(Locale.US)].orEmpty()
    fun bodyText(): String = body.toString(Charsets.UTF_8)
    fun cookie(name: String): String {
        val raw = header("cookie")
        if (raw.isBlank()) return ""
        return raw.split(';')
            .map { it.trim() }
            .firstOrNull { it.startsWith("$name=") }
            ?.substringAfter('=')
            .orEmpty()
    }
}

data class HttpResponse(
    val statusCode: Int,
    val statusText: String,
    val contentType: String,
    val body: ByteArray,
    val extraHeaders: Map<String, String> = emptyMap()
) {
    companion object {
        fun json(statusCode: Int, json: JSONObject, extraHeaders: Map<String, String> = emptyMap()): HttpResponse {
            return HttpResponse(
                statusCode = statusCode,
                statusText = statusTextFor(statusCode),
                contentType = "application/json; charset=utf-8",
                body = json.toString().toByteArray(Charsets.UTF_8),
                extraHeaders = extraHeaders
            )
        }

        fun jsonError(statusCode: Int, message: String): HttpResponse {
            return json(statusCode, JSONObject().put("error", message))
        }

        fun bytes(statusCode: Int, contentType: String, data: ByteArray, extraHeaders: Map<String, String> = emptyMap()): HttpResponse {
            return HttpResponse(statusCode, statusTextFor(statusCode), contentType, data, extraHeaders)
        }

        private fun statusTextFor(code: Int): String = when (code) {
            200 -> "OK"
            201 -> "Created"
            204 -> "No Content"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            413 -> "Payload Too Large"
            500 -> "Internal Server Error"
            else -> "OK"
        }
    }
}

class LocalWebServerManager(
    private val context: Context,
    private val apiHandler: LocalWebApiHandler,
    private val onEventMessage: (String, Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val random = SecureRandom()
    private val dataVersion = AtomicLong(1L)
    private val sessions = ConcurrentHashMap<String, WebSession>()

    @Volatile
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var ipWatcherJob: Job? = null
    private var wifiLock: WifiManager.WifiLock? = null

    private val _state = MutableStateFlow(
        WebServerUiState(
            enabled = false,
            isRunning = false,
            port = DEFAULT_PORT
        )
    )
    val state: StateFlow<WebServerUiState> = _state.asStateFlow()

    init {
        refreshLocalIp()
        val wasEnabled = prefs.getBoolean(KEY_ENABLED, false)
        if (wasEnabled) {
            startServer(announce = false)
        }
    }

    fun currentDataVersion(): Long = dataVersion.get()

    fun bumpDataVersion() {
        dataVersion.incrementAndGet()
    }

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) {
            startServer(announce = true)
        } else {
            stopServer(announce = true)
        }
    }

    fun refreshLocalIp() {
        val ips = collectLocalLanIpv4Addresses()
        val primary = ips.firstOrNull().orEmpty()
        val alt = if (ips.size > 1) ips.drop(1) else emptyList()
        val port = _state.value.port
        val running = _state.value.isRunning
        _state.value = _state.value.copy(
            localIp = primary,
            alternateIps = alt,
            url = if (running && primary.isNotBlank() && port > 0) "http://$primary:$port" else ""
        )
    }

    fun createSession(userId: Long, username: String, displayName: String, role: UserRole): WebSession {
        cleanupExpiredSessions()
        val tokenBytes = ByteArray(32)
        random.nextBytes(tokenBytes)
        val token = tokenBytes.joinToString("") { "%02x".format(it) }
        val session = WebSession(
            token = token,
            userId = userId,
            username = username,
            displayName = displayName,
            role = role,
            expiresAt = System.currentTimeMillis() + SESSION_TTL_MS
        )
        sessions[token] = session
        updateSessionCount()
        return session
    }

    fun findSession(token: String?): WebSession? {
        if (token.isNullOrBlank()) return null
        val session = sessions[token] ?: return null
        if (session.expiresAt < System.currentTimeMillis()) {
            sessions.remove(token)
            updateSessionCount()
            return null
        }
        return session
    }

    fun invalidateSession(token: String?) {
        if (token.isNullOrBlank()) return
        sessions.remove(token)
        updateSessionCount()
    }

    fun invalidateAllSessions() {
        sessions.clear()
        updateSessionCount()
    }

    fun shutdown() {
        stopServer(announce = false)
        scope.cancel()
    }

    @Synchronized
    private fun startServer(announce: Boolean) {
        if (_state.value.isRunning && serverSocket != null && serverSocket?.isClosed == false) {
            refreshLocalIp()
            return
        }
        stopServerInternal()
        acquireWifiLock()

        var bound: ServerSocket? = null
        var boundPort = DEFAULT_PORT
        var bindError = ""
        for (candidate in CANDIDATE_PORTS) {
            try {
                bound = ServerSocket(candidate, 50, InetAddress.getByName("0.0.0.0")).apply {
                    reuseAddress = true
                }
                boundPort = bound.localPort
                break
            } catch (e: Exception) {
                bindError = e.localizedMessage ?: "puerto ocupado"
            }
        }
        if (bound == null) {
            releaseWifiLock()
            _state.value = _state.value.copy(
                enabled = true,
                isRunning = false,
                url = "",
                lastError = "No se pudo iniciar el servidor web ($bindError)."
            )
            if (announce) {
                onEventMessage("No se pudo iniciar la versión web local.", true)
            }
            return
        }

        serverSocket = bound
        val ips = collectLocalLanIpv4Addresses()
        val primaryIp = ips.firstOrNull().orEmpty()
        val altIps = if (ips.size > 1) ips.drop(1) else emptyList()
        val url = if (primaryIp.isNotBlank()) "http://$primaryIp:$boundPort" else ""
        _state.value = WebServerUiState(
            enabled = true,
            isRunning = true,
            port = boundPort,
            localIp = primaryIp,
            alternateIps = altIps,
            url = url,
            activeSessions = sessions.size,
            lastError = ""
        )

        acceptJob = scope.launch {
            while (isActive) {
                val client = try {
                    bound.accept()
                } catch (_: Exception) {
                    break
                }
                launch {
                    handleClient(client)
                }
            }
        }

        ipWatcherJob = scope.launch {
            while (isActive) {
                delay(4_000L)
                cleanupExpiredSessions()
                refreshLocalIp()
            }
        }

        if (announce) {
            if (url.isNotBlank()) {
                onEventMessage("Versión web activa en $url", false)
            } else {
                onEventMessage("Servidor web iniciado. Conecta el dispositivo al WiFi local.", false)
            }
        }
    }

    @Synchronized
    private fun stopServer(announce: Boolean) {
        stopServerInternal()
        sessions.clear()
        releaseWifiLock()
        val ips = collectLocalLanIpv4Addresses()
        _state.value = WebServerUiState(
            enabled = false,
            isRunning = false,
            port = _state.value.port,
            localIp = ips.firstOrNull().orEmpty(),
            alternateIps = if (ips.size > 1) ips.drop(1) else emptyList(),
            url = "",
            activeSessions = 0,
            lastError = ""
        )
        if (announce) {
            onEventMessage("Versión web local detenida.", false)
        }
    }

    private fun stopServerInternal() {
        acceptJob?.cancel()
        acceptJob = null
        ipWatcherJob?.cancel()
        ipWatcherJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private suspend fun handleClient(socket: Socket) {
        socket.use { sock ->
            try {
                sock.soTimeout = CLIENT_TIMEOUT_MS
                val input = BufferedInputStream(sock.getInputStream())
                val req = readHttpRequest(input) ?: return
                val response = routeRequest(req)
                writeHttpResponse(sock.getOutputStream(), response)
            } catch (_: PayloadTooLargeException) {
                runCatching {
                    writeHttpResponse(
                        sock.getOutputStream(),
                        HttpResponse.jsonError(413, "La solicitud es demasiado grande (máx. 6 MB).")
                    )
                }
            } catch (_: Exception) {
                runCatching {
                    writeHttpResponse(
                        sock.getOutputStream(),
                        HttpResponse.jsonError(500, "Error interno en el servidor local.")
                    )
                }
            }
        }
    }

    private suspend fun routeRequest(req: HttpRequest): HttpResponse {
        val path = req.path
        return when {
            path == "/" || path == "/index.html" -> serveAsset("web/index.html", "text/html; charset=utf-8")
            path == "/styles.css" -> serveAsset("web/styles.css", "text/css; charset=utf-8")
            path == "/app.js" -> serveAsset("web/app.js", "application/javascript; charset=utf-8")
            path == "/manifest.webmanifest" || path == "/manifest.json" ->
                serveAsset("web/manifest.webmanifest", "application/manifest+json; charset=utf-8", cacheSeconds = 300)
            path == "/favicon.ico" || path == "/favicon.png" ->
                serveAsset("web/favicon.png", "image/png", cacheSeconds = 86400)
            path == "/apple-touch-icon.png" || path == "/apple-touch-icon-precomposed.png" ->
                serveAsset("web/apple-touch-icon.png", "image/png", cacheSeconds = 86400)
            path == "/icon-192.png" ->
                serveAsset("web/icon-192.png", "image/png", cacheSeconds = 86400)
            path == "/icon-512.png" ->
                serveAsset("web/icon-512.png", "image/png", cacheSeconds = 86400)
            path == "/banner.jpg" ->
                serveAsset("web/banner.jpg", "image/jpeg", cacheSeconds = 86400)
            path == "/empty-crate.jpg" ->
                serveAsset("web/empty-crate.jpg", "image/jpeg", cacheSeconds = 86400)
            path.startsWith("/api/photos/") && req.method == "GET" -> servePhoto(req)
            path.startsWith("/api/") -> apiHandler.handle(req, this)
            else -> HttpResponse.jsonError(404, "Ruta no encontrada.")
        }
    }

    private fun serveAsset(assetPath: String, contentType: String, cacheSeconds: Int = 0): HttpResponse {
        return try {
            val bytes = appContext.assets.open(assetPath).use { it.readBytes() }
            val headers = if (cacheSeconds > 0) {
                mapOf("Cache-Control" to "public, max-age=$cacheSeconds")
            } else {
                emptyMap()
            }
            HttpResponse.bytes(200, contentType, bytes, headers)
        } catch (_: Exception) {
            HttpResponse.jsonError(404, "Recurso web no disponible.")
        }
    }

    private fun servePhoto(req: HttpRequest): HttpResponse {
        // Photos require either Bearer auth header or the HttpOnly photo session cookie
        val bearer = extractBearerToken(req)
        val cookieToken = req.cookie(PHOTO_COOKIE_NAME)
        val session = findSession(bearer) ?: findSession(cookieToken)
            ?: return HttpResponse.jsonError(401, "Sesión requerida.")
        // Session verified
        if (session.userId < 0L) return HttpResponse.jsonError(401, "Sesión inválida.")

        val rawName = runCatching {
            URLDecoder.decode(req.path.removePrefix("/api/photos/"), "UTF-8")
        }.getOrDefault("")
        val cleanName = ProductPhotoManager.sanitizeFileName(rawName)
            ?: return HttpResponse.jsonError(400, "Nombre de imagen no válido.")
        val baseDir = ProductPhotoManager.photosDir(appContext).canonicalFile
        val targetFile = File(baseDir, cleanName).canonicalFile
        if (!targetFile.path.startsWith(baseDir.path + File.separator)) {
            return HttpResponse.jsonError(403, "Acceso denegado.")
        }
        if (!targetFile.exists() || !targetFile.isFile) {
            return HttpResponse.jsonError(404, "Imagen no encontrada.")
        }
        val mime = when {
            cleanName.endsWith(".png", ignoreCase = true) -> "image/png"
            else -> "image/jpeg"
        }
        val data = targetFile.readBytes()
        return HttpResponse.bytes(
            statusCode = 200,
            contentType = mime,
            data = data,
            extraHeaders = mapOf("Cache-Control" to "private, max-age=300")
        )
    }

    private fun readHttpRequest(input: BufferedInputStream): HttpRequest? {
        val headerBytes = ByteArrayOutputStream()
        var state = 0
        while (true) {
            val b = input.read()
            if (b == -1) return null
            headerBytes.write(b)
            if (headerBytes.size() > MAX_HEADER_BYTES) {
                throw PayloadTooLargeException()
            }
            state = when (state) {
                0 -> if (b == '\r'.code) 1 else if (b == '\n'.code) 4 else 0
                1 -> if (b == '\n'.code) 2 else 0
                2 -> if (b == '\r'.code) 3 else if (b == '\n'.code) 4 else 0
                3 -> if (b == '\n'.code) 4 else 0
                else -> 4
            }
            if (state == 4) break
        }
        val headerText = headerBytes.toString("ISO-8859-1")
        val lines = headerText.split("\r\n", "\n").filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null
        val reqParts = lines[0].split(' ')
        if (reqParts.size < 2) return null
        val method = reqParts[0].trim().uppercase(Locale.US)
        val rawTarget = reqParts[1].trim()
        val qIdx = rawTarget.indexOf('?')
        val rawPath = if (qIdx >= 0) rawTarget.substring(0, qIdx) else rawTarget
        val queryString = if (qIdx >= 0) rawTarget.substring(qIdx + 1) else ""
        val queryParams = parseQueryParams(queryString)

        val headers = LinkedHashMap<String, String>()
        for (i in 1 until lines.size) {
            val colon = lines[i].indexOf(':')
            if (colon > 0) {
                val key = lines[i].substring(0, colon).trim().lowercase(Locale.US)
                val value = lines[i].substring(colon + 1).trim()
                headers[key] = value
            }
        }

        val contentLength = headers["content-length"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        if (contentLength > MAX_BODY_BYTES) {
            throw PayloadTooLargeException()
        }
        val body = if (contentLength > 0) {
            val buf = ByteArray(contentLength)
            var totalRead = 0
            while (totalRead < contentLength) {
                val read = input.read(buf, totalRead, contentLength - totalRead)
                if (read == -1) break
                totalRead += read
            }
            if (totalRead == contentLength) buf else buf.copyOf(totalRead)
        } else {
            ByteArray(0)
        }
        return HttpRequest(method, rawPath, queryParams, headers, body)
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        query.split('&').forEach { pair ->
            if (pair.isBlank()) return@forEach
            val eq = pair.indexOf('=')
            val key = if (eq >= 0) pair.substring(0, eq) else pair
            val value = if (eq >= 0) pair.substring(eq + 1) else ""
            val decodedKey = runCatching { URLDecoder.decode(key, "UTF-8") }.getOrDefault(key)
            val decodedVal = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
            map[decodedKey] = decodedVal
        }
        return map
    }

    private fun writeHttpResponse(out: OutputStream, response: HttpResponse) {
        val headers = StringBuilder()
        headers.append("HTTP/1.1 ").append(response.statusCode).append(' ').append(response.statusText).append("\r\n")
        headers.append("Content-Type: ").append(response.contentType).append("\r\n")
        headers.append("Content-Length: ").append(response.body.size).append("\r\n")
        headers.append("Connection: close\r\n")
        headers.append("X-Content-Type-Options: nosniff\r\n")
        headers.append("Referrer-Policy: no-referrer\r\n")
        if (!response.extraHeaders.containsKey("Cache-Control")) {
            headers.append("Cache-Control: no-store\r\n")
        }
        response.extraHeaders.forEach { (k, v) ->
            headers.append(k).append(": ").append(v).append("\r\n")
        }
        headers.append("\r\n")
        out.write(headers.toString().toByteArray(Charsets.ISO_8859_1))
        if (response.body.isNotEmpty()) {
            out.write(response.body)
        }
        out.flush()
    }

    private fun cleanupExpiredSessions() {
        val now = System.currentTimeMillis()
        var removed = false
        sessions.entries.removeIf {
            val expired = it.value.expiresAt < now
            if (expired) removed = true
            expired
        }
        if (removed) updateSessionCount()
    }

    private fun updateSessionCount() {
        _state.value = _state.value.copy(activeSessions = sessions.size)
    }

    @Suppress("DEPRECATION")
    private fun acquireWifiLock() {
        runCatching {
            if (wifiLock == null) {
                val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val lockMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wifiManager?.createWifiLock(lockMode, "Mercadito:WebServer")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        }
    }

    private fun releaseWifiLock() {
        runCatching {
            if (wifiLock?.isHeld == true) {
                wifiLock?.release()
            }
        }
    }

    private fun collectLocalLanIpv4Addresses(): List<String> {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching emptyList()
            val prioritized = mutableListOf<String>()
            val others = mutableListOf<String>()
            val blockedPrefixes = listOf("rmnet", "ccmni", "pdp", "wwan", "tun", "ppp", "dummy", "lo", "clat", "v4-rmnet")
            val preferredKeywords = listOf("wlan", "p2p", "swlan", "softap", "ap", "wifi", "rndis", "eth", "usb")

            for (nif in Collections.list(interfaces)) {
                if (nif.isLoopback || !nif.isUp) continue
                val name = nif.name.orEmpty().lowercase(Locale.US)
                if (blockedPrefixes.any { name.startsWith(it) || name.contains("rmnet") }) continue
                for (addr in Collections.list(nif.inetAddresses)) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (ip.isBlank()) continue
                        if (preferredKeywords.any { name.contains(it) }) {
                            prioritized.add(ip)
                        } else {
                            others.add(ip)
                        }
                    }
                }
            }
            (prioritized + others).distinct()
        }.getOrDefault(emptyList())
    }

    private class PayloadTooLargeException : RuntimeException()

    companion object {
        const val DEFAULT_PORT = 8080
        const val PHOTO_COOKIE_NAME = "mercadito_photo"
        private const val PREFS_NAME = "mercadito_web_server"
        private const val KEY_ENABLED = "web_server_enabled"
        private const val SESSION_TTL_MS = 24L * 60L * 60L * 1000L
        private const val CLIENT_TIMEOUT_MS = 15_000
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val MAX_BODY_BYTES = 6 * 1024 * 1024
        private val CANDIDATE_PORTS = listOf(8080, 8081, 8082, 8083, 8088, 0)

        fun extractBearerToken(req: HttpRequest): String? {
            val auth = req.header("authorization")
            if (auth.startsWith("Bearer ", ignoreCase = true)) {
                return auth.substring(7).trim().takeIf { it.isNotEmpty() }
            }
            return null
        }
    }
}
