package com.example.network

import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

enum class WsConnectionStatus(val label: String) {
    DISCONNECTED("Offline"),
    CONNECTING("Connecting"),
    CONNECTED("Live WS"),
    ERROR("WS Error")
}

class LocalServerClient {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val wsEventAdapter = moshi.adapter(WsMonitorEvent::class.java)

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    private var cachedBaseUrl: String? = null
    private var cachedApi: CbtApiService? = null
    private var activeWebSocket: WebSocket? = null

    private val _wsStatus = MutableStateFlow(WsConnectionStatus.DISCONNECTED)
    val wsStatus: StateFlow<WsConnectionStatus> = _wsStatus.asStateFlow()

    private val _wsEvents = MutableSharedFlow<WsMonitorEvent>(extraBufferCapacity = 32)
    val wsEvents: SharedFlow<WsMonitorEvent> = _wsEvents.asSharedFlow()

    fun normalizeBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return DEFAULT_LOCAL_URL
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }

    fun getApi(baseUrl: String): CbtApiService {
        val normalized = normalizeBaseUrl(baseUrl)
        val existing = cachedApi
        if (existing != null && cachedBaseUrl == normalized) return existing

        val retrofit = Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
        val service = retrofit.create(CbtApiService::class.java)
        cachedBaseUrl = normalized
        cachedApi = service
        return service
    }

    suspend fun pingServer(baseUrl: String): Result<HealthResponse> = try {
        val resp = getApi(baseUrl).healthCheck()
        Result.success(resp)
    } catch (e: Exception) {
        Log.w(TAG, "Health check failed for $baseUrl: ${e.message}")
        Result.failure(e)
    }

    fun connectMonitorWebSocket(baseUrl: String, role: String = "HOST") {
        disconnectWebSocket()
        val normalized = normalizeBaseUrl(baseUrl)
        val wsBase = when {
            normalized.startsWith("https://") -> "wss://" + normalized.removePrefix("https://")
            normalized.startsWith("http://") -> "ws://" + normalized.removePrefix("http://")
            else -> "ws://$normalized"
        }
        val wsUrl = "${wsBase}ws?role=$role"
        _wsStatus.value = WsConnectionStatus.CONNECTING

        val request = Request.Builder().url(wsUrl).build()
        activeWebSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _wsStatus.value = WsConnectionStatus.CONNECTED
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val event = wsEventAdapter.fromJson(text)
                    if (event != null) {
                        _wsEvents.tryEmit(event)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to parse WS message: ${e.message}")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "WebSocket failure: ${t.message}")
                _wsStatus.value = WsConnectionStatus.ERROR
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _wsStatus.value = WsConnectionStatus.DISCONNECTED
            }
        })
    }

    fun sendWsEvent(event: WsMonitorEvent) {
        val ws = activeWebSocket ?: return
        try {
            ws.send(wsEventAdapter.toJson(event))
        } catch (e: Exception) {
            Log.w(TAG, "Failed to send WS event: ${e.message}")
        }
    }

    fun disconnectWebSocket() {
        activeWebSocket?.close(1000, "Client closed")
        activeWebSocket = null
        _wsStatus.value = WsConnectionStatus.DISCONNECTED
    }

    companion object {
        private const val TAG = "LocalServerClient"
        const val DEFAULT_LOCAL_URL = "http://10.0.2.2:3000"
    }
}
