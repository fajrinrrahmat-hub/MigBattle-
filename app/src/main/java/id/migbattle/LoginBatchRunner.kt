
package id.migbattle.android

import android.os.Handler
import android.os.Looper
import okhttp3.*
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class LoginBatchRunner(
    private val onProgress: (Int, Int, Int, Boolean) -> Unit,
    private val onFinished: (Int, Int, Int, Boolean) -> Unit
) {
    private val maxAttempts = 100
    private val delayBetweenAttempts = 5000L
    private val timeoutMs = 15000L

    private val handler = Handler(Looper.getMainLooper())
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var username = ""
    private var password = ""
    private var socket: WebSocket? = null

    private var attempts = 0
    private var success = 0
    private var failed = 0
    private var running = false
    private var handled = false
    private var stoppedByServer = false

    fun start(user: String, pass: String) {
        if (running || user.isBlank() || pass.isBlank()) return

        username = user
        password = pass
        attempts = 0
        success = 0
        failed = 0
        stoppedByServer = false
        running = true

        nextAttempt()
    }

    fun stop() {
        if (!running) return

        running = false
        handler.removeCallbacksAndMessages(null)
        socket?.close(1000, "test stopped")
        socket = null

        onFinished(attempts, success, failed, stoppedByServer)
    }

    private fun nextAttempt() {
        if (!running) return

        if (attempts >= maxAttempts) {
            finish()
            return
        }

        attempts++
        handled = false
        update()

        val ws = client.newWebSocket(
            Request.Builder()
                .url("wss://developer.mig33.id/developer/ws")
                .build(),
            object : WebSocketListener() {

                override fun onMessage(
                    webSocket: WebSocket,
                    text: String
                ) {
                    if (!running || handled) return

                    val msg = try {
                        JSONObject(text)
                    } catch (_: Exception) {
                        return
                    }

                    when (msg.optString("type")) {
                        "auth.required" -> {
                            val login = JSONObject()
                                .put("type", "developer.login")
                                .put("username", username)
                                .put("password", password)

                            if (!webSocket.send(login.toString())) {
                                complete(false)
                            }
                        }

                        "session.ready" -> {
                            complete(true)
                        }

                        "error", "auth.failed", "login.failed" -> {
                            val detail = msg.toString().lowercase()

                            val stop = listOf(
                                "rate",
                                "too_many",
                                "too many",
                                "limit",
                                "locked",
                                "lockout",
                                "blocked",
                                "invalid_password",
                                "invalid credentials",
                                "unauthorized"
                            ).any { detail.contains(it) }

                            complete(false, stop)
                        }
                    }
                }

                override fun onFailure(
                    webSocket: WebSocket,
                    t: Throwable,
                    response: Response?
                ) {
                    if (!handled) complete(false)
                }

                override fun onClosed(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String
                ) {
                    if (!handled) complete(false)
                }
            }
        )

        socket = ws

        handler.postDelayed({
            if (running && !handled) {
                complete(false)
            }
        }, timeoutMs)
    }

    private fun complete(
        isSuccess: Boolean,
        stopByServer: Boolean = false
    ) {
        if (!running || handled) return

        handled = true
        handler.removeCallbacksAndMessages(null)

        if (isSuccess) success++ else failed++

        if (stopByServer) {
            stoppedByServer = true
            running = false
        }

        socket?.close(1000, "attempt completed")
        socket = null

        update()

        if (running) {
            handler.postDelayed({
                nextAttempt()
            }, delayBetweenAttempts)
        } else {
            finish()
        }
    }

    private fun update() {
        onProgress(attempts, success, failed, running)
    }

    private fun finish() {
        running = false
        socket?.close(1000, "test finished")
        socket = null

        update()
        onFinished(
            attempts,
            success,
            failed,
            stoppedByServer
        )
    }
}
