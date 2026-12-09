
package id.migbattle.android

import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class LoginBatchRunner(
    private val onProgress: (Int, Int, Int, Boolean) -> Unit,
    private val onFinished: (Int, Int, Int, Boolean) -> Unit
) {
    companion object {
        private const val MAX_ATTEMPTS = 5
        private const val DELAY_MS = 5000L
        private const val TIMEOUT_MS = 15000L
    }

    private val handler = Handler(Looper.getMainLooper())
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var username = ""
    private var password = ""
    private var socket: WebSocket? = null
    private var timeoutTask: Runnable? = null
    private var nextTask: Runnable? = null

    private var attempts = 0
    private var success = 0
    private var failed = 0
    private var running = false
    private var handled = false
    private var stoppedByServer = false
    private var finished = false
    private var attemptId = 0

    fun start(user: String, pass: String) {
        handler.post {
            if (running || user.isBlank() || pass.isBlank()) return@post

            username = user
            password = pass
            attempts = 0
            success = 0
            failed = 0
            stoppedByServer = false
            finished = false
            running = true

            nextAttempt()
        }
    }

    fun stop() {
        handler.post {
            if (!running) return@post

            running = false
            cancelTasks()
            socket?.close(1000, "test stopped")
            socket = null
            finish()
        }
    }

    private fun nextAttempt() {
        if (!running) return

        if (attempts >= MAX_ATTEMPTS) {
            finish()
            return
        }

        attempts++
        attemptId++

        val currentId = attemptId
        handled = false
        var authSent = false

        update()

        val listener = object : WebSocketListener() {

            override fun onMessage(webSocket: WebSocket, text: String) {
                handler.post {
                    if (!isCurrent(webSocket, currentId) || handled) {
                        return@post
                    }

                    val message = try {
                        JSONObject(text)
                    } catch (_: Exception) {
                        return@post
                    }

                    when (message.optString("type")) {
                        "auth.required" -> {
                            if (authSent) return@post
                            authSent = true

                            val login = JSONObject()
                                .put("type", "developer.login")
                                .put("username", username)
                                .put("password", password)

                            if (!webSocket.send(login.toString())) {
                                complete(webSocket, currentId, false)
                            }
                        }

                        "session.ready" -> {
                            complete(webSocket, currentId, true)
                        }

                        "error", "auth.failed", "login.failed" -> {
                            val detail = message.toString().lowercase()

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

                            complete(webSocket, currentId, false, stop)
                        }
                    }
                }
            }

            override fun onFailure(
                webSocket: WebSocket,
                t: Throwable,
                response: Response?
            ) {
                handler.post {
                    if (isCurrent(webSocket, currentId) && !handled) {
                        complete(webSocket, currentId, false)
                    }
                }
            }

            override fun onClosed(
                webSocket: WebSocket,
                code: Int,
                reason: String
            ) {
                handler.post {
                    if (isCurrent(webSocket, currentId) && !handled) {
                        complete(webSocket, currentId, false)
                    }
                }
            }
        }

        val newSocket = client.newWebSocket(
            Request.Builder()
                .url("wss://developer.mig33.id/developer/ws")
                .build(),
            listener
        )

        socket = newSocket

        val timeout = Runnable {
            if (running && currentId == attemptId && !handled) {
                complete(newSocket, currentId, false)
            }
        }

        timeoutTask = timeout
        handler.postDelayed(timeout, TIMEOUT_MS)
    }

    private fun isCurrent(webSocket: WebSocket, id: Int): Boolean {
        return running &&
            id == attemptId &&
            socket === webSocket
    }

    private fun complete(
        webSocket: WebSocket,
        id: Int,
        isSuccess: Boolean,
        stopByServer: Boolean = false
    ) {
        if (!isCurrent(webSocket, id) || handled) return

        handled = true

        timeoutTask?.let(handler::removeCallbacks)
        timeoutTask = null

        if (isSuccess) {
            success++
        } else {
            failed++
        }

        if (stopByServer) {
            stoppedByServer = true
            running = false
        }

        webSocket.close(1000, "attempt completed")

        if (socket === webSocket) {
            socket = null
        }

        update()

        if (running) {
            val task = Runnable {
                nextTask = null
                nextAttempt()
            }

            nextTask = task
            handler.postDelayed(task, DELAY_MS)
        } else {
            finish()
        }
    }

    private fun cancelTasks() {
        timeoutTask?.let(handler::removeCallbacks)
        nextTask?.let(handler::removeCallbacks)

        timeoutTask = null
        nextTask = null
    }

    private fun update() {
        onProgress(attempts, success, failed, running)
    }

    private fun finish() {
        if (finished) return

        finished = true
        running = false

        cancelTasks()

        socket?.close(1000, "test finished")
        socket = null

        update()

        onFinished(
            attempts,
            success,
            failed,
            stoppedByServer
        )

        username = ""
        password = ""
    }
}
