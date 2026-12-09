
package id.migbattle.android

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.text.InputType
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.widget.*
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

class MainActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences("migbattle_vault", MODE_PRIVATE)
    }

    private val ui = Handler(Looper.getMainLooper())
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val accounts = mutableListOf<Account>()
    private val keyAlias = "MIGBATTLE_AES_KEY"

    private lateinit var roomInput: EditText
    private lateinit var targetInput: EditText
    private lateinit var accountList: LinearLayout
    private lateinit var activityLog: TextView
    private lateinit var accountCount: TextView
    private lateinit var connectionCount: TextView

    private val bg = Color.rgb(15, 13, 30)
    private val white = Color.WHITE
    private val gray = Color.LTGRAY
    private val green = Color.rgb(70, 205, 130)
    private val orange = Color.rgb(255, 165, 65)

    private class Account(
        val username: String,
        var password: String
    ) {
        var socket: WebSocket? = null
        var connected = false
        var manualClose = false
        var retryCount = 0

        var canRead = false
        var canJoin = false
        var canLeave = false
        var canKick = false

        val joinedRooms = mutableSetOf<String>()

        // Mencegah JOIN berulang sebelum respons server diterima.
        var pendingJoinRoom: String? = null
        var pendingLeaveRoom: String? = null

        var statusView: TextView? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = bg
        window.navigationBarColor = bg

        if (prefs.contains("master_hash")) {
            showUnlock()
        } else {
            showCreateMaster()
        }
    }

    private fun showCreateMaster() {
        val page = basePage()
        page.gravity = Gravity.CENTER

        page.addView(label("MIGBATTLE", 30, white, true, Gravity.CENTER))
        page.addView(label("Buat password utama aplikasi", 16, gray, false, Gravity.CENTER))

        val first = edit("Password utama (minimal 8 karakter)", true)
        val second = edit("Ulangi password utama", true)

        page.addView(first)
        page.addView(second)

        page.addView(button("BUAT PASSWORD & MASUK") {
            val a = first.text.toString()
            val b = second.text.toString()

            when {
                a.length < 8 ->
                    toast("Password utama minimal 8 karakter.")

                a != b ->
                    toast("Kedua password tidak sama.")

                else -> {
                    val salt = ByteArray(16).also {
                        SecureRandom().nextBytes(it)
                    }

                    val hash = masterHash(a, salt)

                    prefs.edit()
                        .putString("master_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                        .putString("master_hash", Base64.encodeToString(hash, Base64.NO_WRAP))
                        .apply()

                    showDashboard(false)
                }
            }
        })

        setContentView(wrap(page))
    }

    private fun showUnlock() {
        val page = basePage()
        page.gravity = Gravity.CENTER

        page.addView(label("MIGBATTLE", 30, white, true, Gravity.CENTER))
        page.addView(label("Masukkan password utama", 16, gray, false, Gravity.CENTER))

        val input = edit("Password utama", true)
        page.addView(input)

        page.addView(button("BUKA MIGBATTLE") {
            try {
                val salt = Base64.decode(
                    prefs.getString("master_salt", ""),
                    Base64.NO_WRAP
                )

                val saved = Base64.decode(
                    prefs.getString("master_hash", ""),
                    Base64.NO_WRAP
                )

                val entered = masterHash(input.text.toString(), salt)

                if (MessageDigest.isEqual(saved, entered)) {
                    showDashboard(true)
                } else {
                    toast("Password utama salah.")
                }
            } catch (_: Exception) {
                toast("Tidak dapat memeriksa password utama.")
            }
        })

        setContentView(wrap(page))
    }

    private fun masterHash(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, 150000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            .generateSecret(spec).encoded
    }

    private fun vaultKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore")
        store.load(null)

        (store.getKey(keyAlias, null) as? SecretKey)?.let {
            return it
        }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )

        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )

        return generator.generateKey()
    }

    private fun encryptVault(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, vaultKey())

        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))

        return Base64.encodeToString(
            cipher.iv + encrypted,
            Base64.NO_WRAP
        )
    }

    private fun decryptVault(value: String): String {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        require(bytes.size > 12)

        val iv = bytes.copyOfRange(0, 12)
        val encrypted = bytes.copyOfRange(12, bytes.size)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            vaultKey(),
            GCMParameterSpec(128, iv)
        )

        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun saveAccounts() {
        val array = JSONArray()

        accounts.forEach {
            array.put(
                JSONObject()
                    .put("username", it.username)
                    .put("password", it.password)
            )
        }

        prefs.edit()
            .putString("accounts_encrypted", encryptVault(array.toString()))
            .apply()
    }

    private fun showDashboard(restore: Boolean) {
        accounts.clear()
        renderMain()

        if (restore) restoreAccounts()

        refreshCounts()
    }

    private fun restoreAccounts() {
        val encrypted = prefs.getString("accounts_encrypted", null) ?: return

        try {
            val array = JSONArray(decryptVault(encrypted))

            for (i in 0 until minOf(array.length(), 10)) {
                val item = array.getJSONObject(i)

                val username = item.optString("username").trim()
                val password = item.optString("password")

                if (username.isNotEmpty() && password.isNotEmpty()) {
                    addAccount(username, password, false, true)
                }
            }

            log("${accounts.size} akun dipulihkan. Login otomatis dimulai.")
        } catch (_: Exception) {
            toast("Penyimpanan akun tidak dapat dibuka.")
        }
    }

    private fun lockApp() {
        try {
            saveAccounts()
        } catch (_: Exception) {
            toast("Gagal menyimpan akun terenkripsi.")
        }

        accounts.forEach {
            it.manualClose = true
            it.socket?.close(1000, "app locked")
            it.password = ""
        }

        accounts.clear()
        showUnlock()
    }

    private fun renderMain() {
        val page = basePage()
        page.gravity = Gravity.TOP

        page.addView(label("MIGBATTLE", 28, white, false, Gravity.CENTER))
        page.addView(
            label("Mig33 Reborn - Multi ID (maks. 10 akun)", 15, gray, false, Gravity.CENTER)
        )

        roomInput = edit("Nama room", false)
        targetInput = edit("Username target", false)

        page.addView(roomInput)
        page.addView(targetInput)

        page.addView(button("TAMBAH AKUN") { showAddAccount() })
        page.addView(button("ENTER ROOM") { enterRoom() })
        page.addView(button("LEAVE ROOM") { leaveRoom() })

        page.addView(label("Daftar akun", 15, gray))

        accountCount = label("0 / 10 akun", 12, gray)
        page.addView(accountCount)

        accountList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        page.addView(accountList)

        page.addView(button("HUBUNGKAN KE SERVER") { connectAll() })
        page.addView(button("MUAT PESERTA ROOM") { loadParticipants() })
        page.addView(button("KIRIM VOTE-KICK") { chooseKickAccount() })

        page.addView(label("Aktivitas", 15, gray))

        activityLog = label("MigBattle siap dijalankan.", 13, gray)
        page.addView(activityLog)

        page.addView(button("KUNCI MIGBATTLE") { lockApp() })

        connectionCount = label("Terhubung: 0", 12, gray)
        page.addView(connectionCount)

        setContentView(wrap(page))
    }

    private fun showAddAccount() {
        if (accounts.size >= 10) {
            toast("Batas maksimal 10 akun.")
            return
        }

        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
        }

        val username = EditText(this).apply {
            hint = "Username MigReborn"
            setSingleLine(true)
        }

        val password = EditText(this).apply {
            hint = "Password akun MigReborn"
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        form.addView(username)
        form.addView(password)

        AlertDialog.Builder(this)
            .setTitle("Tambah akun ${accounts.size + 1}/10")
            .setView(form)
            .setNegativeButton("BATAL", null)
            .setPositiveButton("SIMPAN & LOGIN") { _, _ ->
                val u = username.text.toString().trim()
                val p = password.text.toString()

                if (u.isBlank() || p.isBlank()) {
                    toast("Username dan password wajib diisi.")
                } else if (accounts.any { it.username.equals(u, true) }) {
                    toast("Akun sudah terdaftar.")
                } else {
                    addAccount(u, p, true, true)
                }
            }
            .show()
    }

    private fun addAccount(
        username: String,
        password: String,
        persist: Boolean,
        connect: Boolean
    ) {
        if (accounts.size >= 10) return

        val account = Account(username, password)

        accounts.add(account)
        renderAccountRows()
        refreshCounts()

        log("Akun $username ditambahkan.")

        if (persist) {
            try {
                saveAccounts()
            } catch (_: Exception) {
                toast("Gagal menyimpan akun secara terenkripsi.")
            }
        }

        if (connect) openSocket(account)
    }

    private fun renderAccountRows() {
        if (!::accountList.isInitialized) return

        accountList.removeAllViews()

        accounts.forEachIndexed { index, account ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
                setBackgroundColor(Color.rgb(29, 25, 48))
            }

            row.addView(
                label("ID ${index + 1} - ${account.username}", 14, white, true)
            )

            val status = label(
                if (account.connected) "ONLINE" else "BELUM TERHUBUNG",
                12,
                if (account.connected) green else orange
            )

            account.statusView = status
            row.addView(status)

            val actions = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            actions.addView(
                smallButton("HUBUNGKAN") {
                    account.manualClose = false
                    account.retryCount = 0
                    openSocket(account)
                },
                LinearLayout.LayoutParams(0, dp(42), 1f)
            )

            actions.addView(
                smallButton("PUTUS") {
                    account.manualClose = true
                    account.socket?.close(1000, "manual disconnect")
                    account.socket = null
                    account.connected = false
                    account.pendingJoinRoom = null
                    account.pendingLeaveRoom = null
                    setStatus(account, "DIPUTUS", orange)
                    refreshCounts()
                },
                LinearLayout.LayoutParams(0, dp(42), 1f)
            )

            actions.addView(
                smallButton("HAPUS") { removeAccount(account) },
                LinearLayout.LayoutParams(0, dp(42), 1f)
            )

            row.addView(actions)
            accountList.addView(row)
            accountList.addView(space(7))
        }
    }

    private fun removeAccount(account: Account) {
        AlertDialog.Builder(this)
            .setTitle("Hapus ${account.username}?")
            .setMessage("Akun akan dihapus dari penyimpanan MIGBATTLE.")
            .setNegativeButton("BATAL", null)
            .setPositiveButton("HAPUS") { _, _ ->
                account.manualClose = true
                account.socket?.close(1000, "account removed")

                accounts.remove(account)

                try {
                    saveAccounts()
                } catch (_: Exception) {
                    toast("Gagal memperbarui penyimpanan.")
                }

                renderAccountRows()
                refreshCounts()
                log("Akun ${account.username} dihapus.")
            }
            .show()
    }

    private fun connectAll() {
        if (accounts.isEmpty()) {
            toast("Tambahkan akun terlebih dahulu.")
            return
        }

        accounts.forEach {
            if (!it.connected && it.socket == null) {
                it.manualClose = false
                it.retryCount = 0
                openSocket(it)
            }
        }

        log("Perintah koneksi dikirim untuk ${accounts.size} akun.")
    }

    private fun openSocket(account: Account) {
        if (account.socket != null) return

        account.manualClose = false
        setStatus(account, "MENGHUBUNGKAN...", orange)

        val request = Request.Builder()
            .url("wss://developer.mig33.id/developer/ws")
            .build()

        val newSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {

                override fun onOpen(webSocket: WebSocket, response: Response) {
                    ui.post {
                        if (account.socket !== webSocket) return@post
                        setStatus(account, "SOCKET TERBUKA - MENUNGGU LOGIN", orange)
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    ui.post {
                        if (account.socket !== webSocket) return@post
                        handleServerMessage(account, webSocket, text)
                    }
                }

                override fun onFailure(
                    webSocket: WebSocket,
                    t: Throwable,
                    response: Response?
                ) {
                    ui.post {
                        if (account.socket !== webSocket) return@post

                        account.connected = false
                        account.socket = null
                        account.pendingJoinRoom = null
                        account.pendingLeaveRoom = null

                        setStatus(account, "GAGAL: ${t.message ?: "koneksi"}", orange)
                        refreshCounts()

                        log("${account.username}: koneksi gagal: ${t.message}")

                        if (!account.manualClose) {
                            scheduleReconnect(account)
                        }
                    }
                }

                override fun onClosed(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String
                ) {
                    ui.post {
                        if (account.socket !== webSocket) return@post

                        account.connected = false
                        account.socket = null
                        account.pendingJoinRoom = null
                        account.pendingLeaveRoom = null

                        setStatus(account, "TERPUTUS", orange)
                        refreshCounts()

                        log("${account.username}: WebSocket ditutup: $code $reason")

                        if (!account.manualClose) {
                            scheduleReconnect(account)
                        }
                    }
                }
            }
        )

        account.socket = newSocket
    }

    private fun handleServerMessage(
        account: Account,
        ws: WebSocket,
        raw: String
    ) {
        val message = try {
            JSONObject(raw)
        } catch (_: Exception) {
            log("${account.username}: ${raw.take(180)}")
            return
        }

        when (message.optString("type")) {

            "auth.required" -> {
                val login = JSONObject()
                    .put("type", "developer.login")
                    .put("username", account.username)
                    .put("password", account.password)

                if (ws.send(login.toString())) {
                    setStatus(account, "AUTENTIKASI...", orange)
                    log("${account.username}: mengirim login.")
                } else {
                    log("${account.username}: gagal mengirim login.")
                }
            }

            "session.ready" -> {
                if (account.socket !== ws) return

                account.connected = true
                account.retryCount = 0

                val developer = message
                    .optJSONObject("data")
                    ?.optJSONObject("developer")

                val permissions = developer
                    ?.optJSONArray("permissions") ?: JSONArray()

                log("DEBUG PERMISSION: $permissions")
                log("DEBUG DEVELOPER: ${developer ?: "DATA DEVELOPER TIDAK ADA"}")

                val permissionSet = (0 until permissions.length())
                    .map { permissions.optString(it) }
                    .toSet()

                account.canRead = "rooms.read" in permissionSet
                account.canJoin = "rooms.join" in permissionSet
                account.canLeave = "rooms.leave" in permissionSet
                account.canKick = "rooms.kick" in permissionSet

                setStatus(account, "ONLINE", green)
                refreshCounts()

                log(
                    "${account.username}: login berhasil. Izin: " +
                        permissionSet.joinToString().ifBlank { "tidak ada" }
                )

                pingLoop(account, ws)
            }

            "session.replaced" -> {
                account.connected = false
                account.manualClose = true

                setStatus(account, "SESI DIGANTI DI PERANGKAT LAIN", orange)
                refreshCounts()

                log("${account.username}: sesi diganti oleh koneksi lain.")
            }

            "room.join.result" -> {
                val data = message.optJSONObject("data")

                val responseRoom = data?.optString("room")
                    ?.takeIf { it.isNotBlank() }

                val room = responseRoom ?: account.pendingJoinRoom

                account.pendingJoinRoom = null

                if (room != null) {
                    account.joinedRooms.add(room)

                    log("${account.username}: BERHASIL ENTER ROOM $room")

                    sendParticipants(account, room)
                } else {
                    log("${account.username}: respons JOIN tanpa nama room.")
                }
            }

            "room.leave.result" -> {
                val data = message.optJSONObject("data")

                val responseRoom = data?.optString("room")
                    ?.takeIf { it.isNotBlank() }

                val room = responseRoom ?: account.pendingLeaveRoom

                account.pendingLeaveRoom = null

                if (room != null) {
                    account.joinedRooms.remove(room)
                    log("${account.username}: BERHASIL LEAVE ROOM $room")
                } else {
                    log("${account.username}: respons LEAVE tanpa nama room.")
                }
            }

            "room.participants.result" -> {
                log(
                    "${account.username}: HASIL PESERTA: " +
                        message.toString().take(900)
                )
            }

            "room.kick.queued" -> {
                log(
                    "${account.username}: VOTE-KICK MASUK ANTREAN. " +
                        message.toString().take(250)
                )
            }

            "error" -> {
                val data = message.optJSONObject("data")
                val error = data?.optString("error") ?: "unknown_error"
                val description = data?.optString("message") ?: message.toString()

                val pendingRoom = account.pendingJoinRoom

                if (pendingRoom != null) {
                    account.pendingJoinRoom = null

                    log(
                        "${account.username}: JOIN ROOM '$pendingRoom' DITOLAK SERVER. " +
                            "Kode: $error - $description"
                    )
                } else {
                    log(
                        "${account.username}: SERVER ERROR: $error - $description"
                    )
                }

                val pendingLeave = account.pendingLeaveRoom

                if (pendingLeave != null) {
                    account.pendingLeaveRoom = null
                    log("${account.username}: LEAVE '$pendingLeave' ditolak server.")
                }
            }

            else -> {
                log(
                    "${account.username}: SERVER MESSAGE: " +
                        message.toString().take(300)
                )
            }
        }
    }

    // Satu akun hanya boleh memiliki satu JOIN yang sedang menunggu respons.
    private fun requestJoin(account: Account, room: String): Boolean {
        if (!account.connected || account.socket == null) {
            log("${account.username}: koneksi tidak aktif.")
            return false
        }

        if (!account.canJoin) {
            log("${account.username}: izin rooms.join tidak tersedia.")
            return false
        }

        if (room in account.joinedRooms) {
            log("${account.username}: sudah berada di room '$room'.")
            return false
        }

        if (account.pendingJoinRoom != null) {
            log(
                "${account.username}: JOIN '${account.pendingJoinRoom}' " +
                    "masih menunggu respons server."
            )
            return false
        }

        val ws = account.socket ?: return false

        val request = JSONObject()
            .put("type", "room.join")
            .put("room", room)

        if (!ws.send(request.toString())) {
            log("${account.username}: pengiriman JOIN '$room' gagal.")
            return false
        }

        account.pendingJoinRoom = room

        log("${account.username}: JOIN '$room' dikirim. Menunggu respons server.")

        ui.postDelayed({
            if (account.pendingJoinRoom == room) {
                account.pendingJoinRoom = null

                log(
                    "${account.username}: tidak ada respons JOIN '$room' " +
                        "selama 15 detik. Silakan coba lagi."
                )
            }
        }, 15000)

        return true
    }

    private fun enterRoom() {
        val room = roomInput.text.toString().trim()

        if (room.isBlank()) {
            toast("Masukkan nama room.")
            return
        }

        if (accounts.isEmpty()) {
            toast("Belum ada akun.")
            return
        }

        var sent = 0

        accounts.forEach { account ->
            if (requestJoin(account, room)) {
                sent++
            }
        }

        log("Total permintaan JOIN terkirim: $sent")
    }

    private fun leaveRoom() {
        val room = roomInput.text.toString().trim()

        if (room.isBlank()) {
            toast("Masukkan nama room.")
            return
        }

        val ready = accounts.filter {
            it.connected &&
                it.canLeave &&
                room in it.joinedRooms &&
                it.pendingLeaveRoom == null
        }

        if (ready.isEmpty()) {
            toast("Tidak ada akun yang berada di room dan memiliki izin rooms.leave.")
            return
        }

        ready.forEach { account ->
            val ws = account.socket ?: return@forEach

            val request = JSONObject()
                .put("type", "room.leave")
                .put("room", room)

            if (ws.send(request.toString())) {
                account.pendingLeaveRoom = room
                log("${account.username}: permintaan LEAVE '$room' dikirim.")
            } else {
                log("${account.username}: pengiriman LEAVE gagal.")
            }
        }
    }

    private fun loadParticipants() {
        val room = roomInput.text.toString().trim()

        if (room.isBlank()) {
            toast("Masukkan nama room.")
            return
        }

        val ready = accounts.filter { it.connected && it.canRead }

        if (ready.isEmpty()) {
            toast("Tidak ada akun online dengan izin rooms.read.")
            return
        }

        ready.forEach { account ->
            if (room in account.joinedRooms) {
                sendParticipants(account, room)
            } else if (account.canJoin) {
                requestJoin(account, room)
            } else {
                log(
                    "${account.username}: perlu izin rooms.join " +
                        "untuk masuk room terlebih dahulu."
                )
            }
        }
    }

    private fun sendParticipants(account: Account, room: String) {
        send(
            account,
            JSONObject()
                .put("type", "room.participants")
                .put("room", room)
        )
    }

    private fun chooseKickAccount() {
        val room = roomInput.text.toString().trim()
        val target = targetInput.text.toString().trim()

        if (room.isBlank() || target.isBlank()) {
            toast("Isi nama room dan username target.")
            return
        }

        val eligible = accounts.filter {
            it.connected && it.canKick
        }

        if (eligible.isEmpty()) {
            toast("Tidak ada akun online dengan izin rooms.kick.")
            return
        }

        val names = eligible.map { it.username }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Pilih akun moderator")
            .setItems(names) { _, which ->
                val selected = eligible[which]

                AlertDialog.Builder(this)
                    .setTitle("Konfirmasi vote-kick")
                    .setMessage(
                        "Kirim satu vote-kick untuk @$target di room $room " +
                            "menggunakan ${selected.username}?"
                    )
                    .setNegativeButton("BATAL", null)
                    .setPositiveButton("KIRIM VOTE") { _, _ ->
                        send(
                            selected,
                            JSONObject()
                                .put("type", "room.kick")
                                .put("room", room)
                                .put("target_username", target)
                        )
                    }
                    .show()
            }
            .setNegativeButton("BATAL", null)
            .show()
    }

    private fun send(account: Account, data: JSONObject) {
        if (!account.connected || account.socket == null) {
            toast("${account.username} belum online.")
            return
        }

        when (data.optString("type")) {
            "room.join" -> if (!account.canJoin) {
                toast("Izin rooms.join tidak tersedia.")
                return
            }

            "room.leave" -> if (!account.canLeave) {
                toast("Izin rooms.leave tidak tersedia.")
                return
            }

            "room.participants" -> if (!account.canRead) {
                toast("Izin rooms.read tidak tersedia.")
                return
            }

            "room.kick" -> if (!account.canKick) {
                toast("Izin rooms.kick tidak tersedia.")
                return
            }
        }

        val sent = account.socket?.send(data.toString()) ?: false

        if (sent) {
            log("${account.username}: mengirim ${data.optString("type")}.")
        } else {
            log("${account.username}: pesan gagal dikirim.")
        }
    }

    private fun pingLoop(account: Account, ws: WebSocket) {
        ui.postDelayed({
            if (
                account.manualClose ||
                !account.connected ||
                account.socket !== ws
            ) {
                return@postDelayed
            }

            val success = ws.send(
                JSONObject().put("type", "ping").toString()
            )

            if (success) {
                pingLoop(account, ws)
            } else {
                log("${account.username}: pengiriman PING gagal.")
                ws.close(1001, "ping failed")
            }
        }, 40000)
    }

    private fun scheduleReconnect(account: Account) {
        if (account.manualClose || account.retryCount >= 5) return

        val delay = (5L shl account.retryCount.coerceAtMost(4)) * 1000L
        account.retryCount++

        setStatus(account, "COBA ULANG ${delay / 1000}s", orange)

        ui.postDelayed({
            if (!account.manualClose && !account.connected) {
                openSocket(account)
            }
        }, delay)
    }

    private fun setStatus(account: Account, value: String, color: Int) {
        account.statusView?.text = value
        account.statusView?.setTextColor(color)
    }

    private fun refreshCounts() {
        if (::accountCount.isInitialized) {
            accountCount.text = "${accounts.size} / 10 akun"
        }

        if (::connectionCount.isInitialized) {
            connectionCount.text =
                "Terhubung: ${accounts.count { it.connected }}"
        }
    }

    private fun log(message: String) {
        if (!::activityLog.isInitialized) return

        activityLog.text = (
            activityLog.text.toString() + "\n- " + message
        ).takeLast(2500)
    }

    private fun basePage() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(24), dp(24), dp(24))
        setBackgroundColor(bg)
    }

    private fun wrap(view: View) = ScrollView(this).apply {
        setBackgroundColor(bg)
        addView(view)
    }

    private fun label(
        value: String,
        size: Int,
        color: Int,
        bold: Boolean = false,
        gravityValue: Int = Gravity.START
    ) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        gravity = gravityValue

        if (bold) {
            typeface = Typeface.DEFAULT_BOLD
        }

        setPadding(0, dp(8), 0, dp(8))
    }

    private fun edit(hintValue: String, secret: Boolean) =
        EditText(this).apply {
            hint = hintValue
            textSize = 16f
            setTextColor(white)
            setHintTextColor(Color.GRAY)
            setSingleLine(true)

            if (secret) {
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
            }

            setPadding(dp(6), dp(8), dp(6), dp(8))
        }

    private fun button(value: String, action: () -> Unit) =
        Button(this).apply {
            text = value
            isAllCaps = false
            textSize = 14f
            setOnClickListener { action() }
        }

    private fun smallButton(value: String, action: () -> Unit) =
        Button(this).apply {
            text = value
            isAllCaps = false
            textSize = 10f
            setOnClickListener { action() }
        }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        accounts.forEach {
            it.manualClose = true
            it.socket?.close(1000, "app closed")
        }

        super.onDestroy()
    }
}
