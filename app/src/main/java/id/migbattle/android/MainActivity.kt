package id.migbattle.android
import android.content.Intent
import android.net.Uri
import android.app.Activity
import android.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import java.math.BigDecimal
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

class MainActivity : AppCompatActivity() {
    // MigPy REST login is based on the login contract found in the supplied MigPy Kick APK.
    // Room/gateway transport is separate and is not treated as connected by REST login alone.
    
private fun startBattleTimer(requireThreshold: Boolean = true) {
    if (battleTimerRunnable != null) {
        toast("Timer sedang berjalan.")
        return
    }

    val threshold = kickThresholdInput.text
        .toString()
        .trim()
        .toIntOrNull()

    if (requireThreshold &&
        (threshold == null || threshold !in 1..59)
    ) {
        toast("Isi pemicu kick antara 1 sampai 59 detik.")
        return
    }

    if (battleTimerSeconds <= 0) {
        battleTimerSeconds = 60
    }

    autoKickTriggered = false
    updateBattleTimer()

    val tick = object : Runnable {
        override fun run() {
            if (isFinishing || isDestroyed) {
                battleTimerRunnable = null
                return
            }

            battleTimerSeconds =
                (battleTimerSeconds - 1).coerceAtLeast(0)

            updateBattleTimer()

            // Jalankan kick ketika sisa waktu sama dengan angka pemicu.
            if (
                !autoKickTriggered &&
                threshold != null &&
                battleTimerSeconds == threshold
            ) {
                autoKickTriggered = true

                log(
                    "AUTO KICK TERPICU: sisa waktu $threshold detik."
                )

                log("TIMER SELESAI: periksa target lalu tekan EXECUTE KICK secara manual.")
                toast("Timer selesai. Kick memerlukan tindakan manual.")
            }

            if (battleTimerSeconds == 0) {
                battleTimerRunnable = null
                log("BATTLE TIMER SELESAI.")
                toast("Battle timer selesai.")
            } else {
                ui.postDelayed(this, 1000L)
            }
        }
    }

    battleTimerRunnable = tick
    ui.postDelayed(tick, 1000L)

    toast(
        if (threshold != null) {
            "Timer aktif. Pemicu $threshold detik."
        } else {
            "Timer server dimulai."
        }
    )
}

private fun startBattleTimerFromServer(
    account: Account,
    room: String
) {
    if (room !in account.joinedRooms ||
        battleTimerRunnable != null
    ) {
        return
    }

    battleTimerSeconds = 60
    autoKickTriggered = false
    updateBattleTimer()

    log(
        "${account.username}: HAS BEEN STARTED terdeteksi di room $room."
    )

    startBattleTimer(requireThreshold = false)
}

private fun updateBattleTimer() {
    if (::timerStatus.isInitialized) {
        timerStatus.text = String.format(
            "%02d:%02d",
            battleTimerSeconds / 60,
            battleTimerSeconds % 60
        )
    }
}

private fun resetBattleTimer() {
    battleTimerRunnable?.let {
        ui.removeCallbacks(it)
    }

    battleTimerRunnable = null
    battleTimerSeconds = 60
    autoKickTriggered = false

    updateBattleTimer()
    toast("Timer di-reset ke 60 detik.")
}

    private fun saveAllAccountsToTxt() {
    if (accounts.isEmpty()) {
        toast("Belum ada akun untuk disimpan.")
        return
    }

    val array = JSONArray()

    accounts.forEach { account ->
        array.put(
            JSONObject()
                .put("username", account.username)
                .put("password", account.password)
        )
    }

    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = "text/plain"
        putExtra(
            Intent.EXTRA_TITLE,
            "Infinity_MigPy_Accounts.txt"
        )
    }

    pendingAccountExport = array.toString()
    startActivityForResult(intent, REQUEST_SAVE_ACCOUNTS)
}

private var pendingAccountExport: String? = null

private fun loadAllAccountsFromTxt() {
    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = "text/plain"
    }

    startActivityForResult(intent, REQUEST_LOAD_ACCOUNTS)
}
private val REQUEST_SAVE_ACCOUNTS = 7101
private val REQUEST_LOAD_ACCOUNTS = 7102
    private lateinit var timerStatus: TextView

private var battleTimerSeconds = 60
private var battleTimerRunnable: Runnable? = null
    private lateinit var kickThresholdInput: EditText
private var autoKickTriggered = false

// Satu sesi login per akun, dengan 10 putaran pemeriksaan status.
private var diagnosticRunnable: Runnable? = null
private var diagnosticRound = 0
private var diagnosticSuccessChecks = 0
private var diagnosticFailureChecks = 0
private var diagnosticActive = false


    private val prefs by lazy {
        getSharedPreferences("infinity_vault", MODE_PRIVATE)
    }

    private val ui = Handler(Looper.getMainLooper())
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    // REST client khusus autentikasi MigPy (batas waktu normal, bukan WebSocket).
    private val authClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val accounts = mutableListOf<Account>()
    private val keyAlias = "INFINITY_AES_KEY"

    private lateinit var roomInput: EditText
    private lateinit var targetList: LinearLayout
private lateinit var targetCountLabel: TextView

private val selectedKickTargets =
    linkedMapOf<String, String>()
    // Penunjuk target dan akun untuk tindakan manual satu per satu.
    private var nextKickTargetIndex = 0
    private var nextKickAccountIndex = 0
    private lateinit var accountList: LinearLayout
    private lateinit var diagnosticStatus: TextView
    private lateinit var activityLog: TextView
    private lateinit var activityLogScroll: ScrollView
    private lateinit var accountCount: TextView
    private lateinit var connectionCount: TextView
    private lateinit var participantList: LinearLayout
private lateinit var participantCountLabel: TextView

private val roomParticipants = linkedMapOf<String, String>()
private var participantRoom: String = ""

    private val bg = Color.rgb(4, 6, 14)
    private val white = Color.rgb(245, 249, 255)
    private val gray = Color.rgb(177, 193, 218)
    private val green = Color.rgb(69, 235, 170)
    private val orange = Color.rgb(255, 177, 86)
    private val cyan = Color.rgb(0, 174, 255)
    private val purple = Color.rgb(72, 104, 255)
    private val muted = Color.rgb(112, 139, 174)
    private val panelColor = Color.rgb(10, 17, 34)

    private class Account(
        val username: String,
        var password: String
    ) {
        var socket: WebSocket? = null
        var connected = false
        var manualClose = false
        var loginInProgress = false
        var apiAuthenticated = false
        var apiToken: String? = null
        var refreshToken: String? = null
        var migpyUserId: String? = null
        var retryCount = 0

        var canRead = false
        var canJoin = false
        var canLeave = false
        var canKick = false

        val joinedRooms = mutableSetOf<String>()

        var pendingJoinRoom: String? = null
        var pendingLeaveRoom: String? = null

        var statusView: TextView? = null
        var pingView: TextView? = null
        var lastPingSentAt: Long = 0L
        var pingMs: Long? = null
        var creditText: String = "--"
        var pingTask: Runnable? = null
        var pingCall: Call? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(3, 5, 12)
        window.navigationBarColor = Color.rgb(3, 5, 12)
        window.decorView.systemUiVisibility = 0

        if (prefs.contains("master_hash")) {
            showUnlock()
        } else {
            showCreateMaster()
        }
    }

    private fun showCreateMaster() {
        val page = basePage()
        page.gravity = Gravity.CENTER

        page.addView(label("INFINITY", 30, cyan, true, Gravity.CENTER))
        page.addView(label("CYBER CONTROL SYSTEM", 13, muted, true, Gravity.CENTER))
        page.addView(label("Buat password utama aplikasi", 16, gray, false, Gravity.CENTER))

        val first = edit("Password utama (minimal 8 karakter)", true)
        val second = edit("Ulangi password utama", true)

        page.addView(first)
        page.addView(second)

        page.addView(accentButton("BUAT PASSWORD & MASUK") {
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

        page.addView(label("INFINITY", 30, cyan, true, Gravity.CENTER))
        page.addView(label("CYBER CONTROL SYSTEM", 13, muted, true, Gravity.CENTER))
        page.addView(label("Masukkan password utama", 16, gray, false, Gravity.CENTER))

        val input = edit("Password utama", true)
        page.addView(input)

        page.addView(accentButton("BUKA INFINITY") {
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
                    addAccount(username, password, false, false)
                }
            }

            log("${accounts.size} akun dipulihkan. Tekan LOGIN ALL untuk menghubungkan semuanya.")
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

    // =============== CYBER PREMIUM DASHBOARD ===============

    
private fun renderMain() {
    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(Color.rgb(13, 18, 27))
    }

    val header = panel()
    val brandRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val brandText = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    brandText.addView(label("INFINITY MIGPY", 20, white, true))
    brandText.addView(label("MigBattle Beta", 12, gray))
    brandRow.addView(
        brandText,
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    )
    val closeButton = TextView(this).apply {
        text = "脳"
        textSize = 26f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setPadding(dp(12), 0, dp(12), 0)
        contentDescription = "Close application"
        setOnClickListener {
            AlertDialog.Builder(this@MainActivity)
                .setTitle("Tutup MigBattle Beta?")
                .setMessage("Aplikasi akan ditutup. Koneksi akun aktif akan diputus.")
                .setNegativeButton("BATAL", null)
                .setPositiveButton("TUTUP") { _, _ ->
                    accounts.forEach { account ->
                        account.manualClose = true
                        stopAccountPing(account)
                        account.socket?.close(1000, "app closed")
                        account.socket = null
                        account.connected = false
                        account.apiAuthenticated = false
                    }
                    finish()
                }
                .show()
        }
    }
    brandRow.addView(closeButton, LinearLayout.LayoutParams(dp(42), dp(42)))
    header.addView(brandRow)
    root.addView(header)

    // ACCOUNT STATUS
    val stats = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
    }

    val accountStat = panel()
    accountCount = label("0 / 10", 15, cyan, true)
    accountStat.addView(label("TROOPS", 10, muted, true))
    accountStat.addView(accountCount)

    val onlineStat = panel()
    connectionCount = label("ONLINE: 0", 14, green, true)
    onlineStat.addView(label("CONNECTION", 10, muted, true))
    onlineStat.addView(connectionCount)

    stats.addView(
        accountStat,
        LinearLayout.LayoutParams(0, -2, 1f)
    )
    stats.addView(
        onlineStat,
        LinearLayout.LayoutParams(0, -2, 1f)
    )
    root.addView(stats)


    // NAVIGATION - compact tabs inspired by MigPy Kick
    val navScroll = HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false
        setFillViewport(false)
    }
    val nav = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(4), dp(2), dp(4), dp(2))
    }
    navScroll.addView(nav)
    root.addView(navScroll, LinearLayout.LayoutParams(-1, dp(48)))

    val accountPage = basePage()
    val roomPage = basePage()
    val battlePage = basePage()
    val targetPage = basePage()
    val logPage = basePage()
    val pages = listOf(accountPage, roomPage, battlePage, targetPage, logPage)
    val tabButtons = mutableListOf<TextView>()

    fun selectTab(selected: LinearLayout) {
        pages.forEach { it.visibility = if (it === selected) View.VISIBLE else View.GONE }
        val selectedIndex = pages.indexOf(selected)
        tabButtons.forEachIndexed { index, tab ->
            val active = index == selectedIndex
            tab.setTextColor(if (active) Color.WHITE else Color.rgb(158, 170, 188))
            tab.background = GradientDrawable().apply {
                cornerRadius = dp(7).toFloat()
                setColor(if (active) Color.rgb(35, 91, 151) else Color.rgb(24, 31, 43))
                if (active) setStroke(dp(1), Color.rgb(68, 145, 220))
            }
        }
    }

    fun addNavTab(title: String, page: LinearLayout) {
        val tab = TextView(this).apply {
            text = title
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(158, 170, 188))
            setPadding(dp(14), 0, dp(14), 0)
            background = GradientDrawable().apply {
                cornerRadius = dp(7).toFloat()
                setColor(Color.rgb(24, 31, 43))
            }
            setOnClickListener { selectTab(page) }
        }
        tabButtons.add(tab)
        nav.addView(tab, LinearLayout.LayoutParams(-2, dp(36)).apply {
            setMargins(dp(3), 0, dp(3), 0)
        })
    }

    addNavTab("TROOPS", accountPage)
    addNavTab("MIGBATTLE BETA", roomPage)
    addNavTab("BATTLE", battlePage)
    addNavTab("TARGET", targetPage)
    addNavTab("LOGS", logPage)

    // =================================
    // MULTI ID
    // =================================

    val accountsCard = panel()

    accountsCard.addView(
        sectionTitle("TROOPS")
    )

    fun compactActionRow(left: View, right: View) {
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        listOf(left, right).forEach { action ->
            (action as? Button)?.apply {
                minimumHeight = dp(34)
                minHeight = dp(34)
                textSize = 10f
                setPadding(dp(3), 0, dp(3), 0)
            }
            actionRow.addView(action, LinearLayout.LayoutParams(0, dp(34), 1f).apply {
                setMargins(dp(2), dp(1), dp(2), dp(1))
            })
        }
        accountsCard.addView(actionRow)
    }

    compactActionRow(
        accentButton("+ ADD ID") { showAddAccount() },
        secondaryButton("SAVE TXT") { saveAllAccountsToTxt() }
    )
    compactActionRow(
        secondaryButton("LOAD FILE") { loadAllAccountsFromTxt() },
        accentButton("LOGIN ALL") { connectAll() }
    )

    accountList = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }
    accountsCard.addView(accountList)

    compactActionRow(
        secondaryButton("DISCONNECT") { disconnectAll() },
        secondaryButton("DELETE ALL") { deleteAllAccounts() }
    )

    diagnosticStatus = label(
        "DIAGNOSIS BELUM DIMULAI\nTotal akun: 0\nOnline: 0\nMenghubungkan: 0\nOffline: 0",
        13,
        white
    )
    accountsCard.addView(diagnosticStatus)

    accountPage.addView(accountsCard)

    // =================================
    // INFINITY
    // =================================

    val roomCard = panel()

    roomCard.addView(
        sectionTitle("MIGBATTLE BETA")
    )

    roomInput = edit("Enter room name", false)

    roomCard.addView(roomInput)

    val roomActions = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
    }

    roomActions.addView(
        accentButton("ENTER ROOM") {
            enterRoom()
        },
        LinearLayout.LayoutParams(0, dp(34), 1f)
    )

    roomActions.addView(
        secondaryButton("LEAVE ROOM") {
            leaveRoom()
        },
        LinearLayout.LayoutParams(0, dp(48), 1f)
    )

    roomCard.addView(roomActions)

    val roomTestActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    roomTestActions.addView(secondaryButton("TEST ENTER ROOM") { testEnterRoom() }, LinearLayout.LayoutParams(0, dp(34), 1f))
    roomTestActions.addView(secondaryButton("TEST LEAVE ROOM") { testLeaveRoom() }, LinearLayout.LayoutParams(0, dp(34), 1f))
    roomCard.addView(roomTestActions)

    roomCard.addView(
        secondaryButton("GET TARGET") {
            loadParticipants()
        }
    )

    roomPage.addView(roomCard)

    // BATTLE TIMER

    val timerCard = panel()

    timerCard.addView(
        sectionTitle("BATTLE TIMER")
    )

    timerStatus = label(
        "01:00",
        30,
        cyan,
        true,
        Gravity.CENTER
    )

    timerCard.addView(timerStatus)
    
kickThresholdInput = edit("Sisa detik untuk kick otomatis (1-59)", false).apply {
    setSingleLine(true)
    inputType = android.text.InputType.TYPE_CLASS_NUMBER
}

timerCard.addView(
    label("AUTO KICK TRIGGER  DETIK TERSISA", 12, cyan, true)
)
timerCard.addView(kickThresholdInput)
    timerCard.addView(
        accentButton("START 60 SECONDS") {
            startBattleTimer()
        }
    )

    timerCard.addView(
        secondaryButton("RESET TIMER") {
            resetBattleTimer()
        }
    )

    battlePage.addView(timerCard)

    // TWO SIDE-BY-SIDE LIST BOXES: PARTICIPANTS & TARGETS
    val listsRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.TOP
    }

    val participantsCard = panel()
    participantsCard.addView(sectionTitle("PARTICIPANTS"))
    participantCountLabel = label("0 USER", 11, muted, true)
    participantsCard.addView(participantCountLabel)
    participantList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val participantScroll = ScrollView(this).apply {
        isFillViewport = false
        isVerticalScrollBarEnabled = true
        addView(participantList)
    }
    participantsCard.addView(participantScroll, LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))
    listsRow.addView(participantsCard, LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
    ).apply { setMargins(0, 0, dp(4), 0) })

    val kickCard = panel()
    kickCard.addView(sectionTitle("TARGETS"))
    targetCountLabel = label("0 TARGET", 11, cyan, true)
    kickCard.addView(targetCountLabel)
    targetList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val targetScroll = ScrollView(this).apply {
        isFillViewport = false
        isVerticalScrollBarEnabled = true
        addView(targetList)
    }
    kickCard.addView(targetScroll, LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))
    kickCard.addView(secondaryButton("CLEAR TARGETS") {
        selectedKickTargets.clear()
        renderKickTargets()
        toast("Target dibersihkan.")
    })
    kickCard.addView(accentButton("EXECUTE KICK") {
        kickAllSelectedTargets()
    })
    listsRow.addView(kickCard, LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
    ).apply { setMargins(dp(4), 0, 0, 0) })
    targetPage.addView(listsRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

    // =================================
    // SYSTEM
    // =================================

    val logCard = panel()

    logCard.addView(
        sectionTitle("LIVE CONSOLE")
    )

    activityLog = label(
        "INFINITY MIGPY UI READY // SERVER API PENDING.",
        12,
        gray
    )

    activityLog.setBackgroundColor(
        Color.rgb(9, 15, 29)
    )

    activityLog.setPadding(dp(6), dp(4), dp(6), dp(4))
    activityLog.setTextIsSelectable(true)

    // Live Console memiliki area scroll sendiri agar log panjang tidak
    // mendorong seluruh halaman dan pesan terbaru tetap dapat diikuti.
    activityLogScroll = ScrollView(this).apply {
        isFillViewport = false
        isVerticalScrollBarEnabled = true
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        addView(activityLog)
    }
    logCard.addView(activityLogScroll, LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        dp(230)
    ))

    logPage.addView(logCard)

    val securityCard = panel().apply { setPadding(dp(6), dp(3), dp(6), dp(3)) }

    securityCard.addView(
        sectionTitle("SECURITY")
    )

    securityCard.addView(
        secondaryButton("SECURE LOCK") {
            lockApp()
        }
    )

    logPage.addView(securityCard)

    // ADD PAGES
    pages.forEach { page ->
        root.addView(page, LinearLayout.LayoutParams(-1, 0, 1f))
    }
    selectTab(accountPage)

    setContentView(root)
}

        private fun showAddAccount() {
    if (accounts.size >= 10) {
        toast("Maksimal 10 akun sudah tercapai.")
        return
    }

    val form = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(8), dp(16), dp(8))
    }

    val usernameInputs = mutableListOf<EditText>()

    for (i in 1..10) {
        val input = EditText(this).apply {
            hint = "USERNAME $i"
            setSingleLine(true)
            setTextColor(0xFF000000.toInt())
setHintTextColor(0xFF000000.toInt())
        }

        usernameInputs.add(input)

        form.addView(label("AKUN $i", 12, cyan, true))
        form.addView(input)
    }

    val passwordInput = EditText(this).apply {
        hint = "PASSWORD BERSAMA"
        setSingleLine(true)
        setTextColor(0xFFFF0000.toInt())
        setHintTextColor(0xFFFF0000.toInt())
        inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_VARIATION_PASSWORD
    }

    form.addView(label("PASSWORD UNTUK SEMUA AKUN", 12, cyan, true))
    form.addView(passwordInput)

    AlertDialog.Builder(this)
        .setTitle("TROOPS")
        .setView(ScrollView(this).apply {
            addView(form)
        })
        .setNegativeButton("BATAL", null)
        .setPositiveButton("SIMPAN AKUN") { _, _ ->

            val password = passwordInput.text.toString()

            val usernames = usernameInputs
                .map { it.text.toString().trim() }
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }

            if (usernames.isEmpty()) {
                toast("Isi minimal satu username.")
                return@setPositiveButton
            }

            if (password.isBlank()) {
                toast("Password bersama wajib diisi.")
                return@setPositiveButton
            }

            if (accounts.size + usernames.size > 10) {
                toast("Jumlah akun melebihi batas 10.")
                return@setPositiveButton
            }

            val existing = accounts.map { it.username.lowercase() }.toSet()
            val newNames = usernames.filter { it.lowercase() !in existing }

            if (newNames.isEmpty()) {
                toast("Semua username sudah terdaftar.")
                return@setPositiveButton
            }

            newNames.forEach { username ->
                addAccount(username, password, false, false)
            }

            try {
                saveAccounts()
                toast("${newNames.size} akun berhasil disimpan.")
            } catch (_: Exception) {
                toast("Gagal menyimpan akun.")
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

        if (connect) loginToMigPy(account)
    }

    private fun renderAccountRows() {
        if (!::accountList.isInitialized) return

        accountList.removeAllViews()

        accounts.forEachIndexed { index, account ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(7), dp(1), dp(7), dp(1))
                minimumHeight = dp(23)
                setBackgroundColor(if (index % 2 == 0) Color.rgb(13, 25, 46) else Color.rgb(18, 29, 51))
            }
            row.addView(
                label("${index + 1}. ${account.username}", 11, white, true).apply {
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setPadding(0, 0, dp(3), 0)
                },
                LinearLayout.LayoutParams(0, dp(23), 1f)
            )
            val credit = label("MP: ${account.creditText}", 9, orange, true).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dp(2), 0, dp(2), 0)
            }
            row.addView(credit, LinearLayout.LayoutParams(dp(62), dp(23)))
            val statusText = when {
                account.loginInProgress -> "LOGIN..."
                account.apiAuthenticated -> "LOGIN OK"
                account.connected -> "ONLINE"
                else -> "OFFLINE"
            }
            val statusColor = when {
                account.loginInProgress -> orange
                account.apiAuthenticated || account.connected -> green
                else -> muted
            }
            val status = label(
                statusText,
                9,
                statusColor,
                true
            ).apply {
                gravity = Gravity.CENTER
                setPadding(dp(2), 0, dp(2), 0)
                maxLines = 1
            }
            account.statusView = status
            row.addView(status, LinearLayout.LayoutParams(dp(76), dp(23)))
            val ping = label(
                account.pingMs?.let { "${it} ms" } ?: "-- ms",
                9,
                if (account.apiAuthenticated || account.connected) cyan else muted,
                true
            ).apply {
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
                setPadding(dp(2), 0, 0, 0)
                maxLines = 1
            }
            account.pingView = ping
            row.addView(ping, LinearLayout.LayoutParams(dp(52), dp(23)))
            accountList.addView(row)
        }
    }

    private fun removeAccount(account: Account) {
        AlertDialog.Builder(this)
            .setTitle("Hapus ${account.username}?")
            .setMessage("Akun akan dihapus dari penyimpanan INFINITY.")
            .setNegativeButton("BATAL", null)
            .setPositiveButton("HAPUS") { _, _ ->
                account.manualClose = true
                stopAccountPing(account)
                account.socket?.close(1000, "account removed")
                account.apiToken = null
                account.refreshToken = null
                account.apiAuthenticated = false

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
            toast("Tambahkan akun MigPy terlebih dahulu.")
            return
        }

        val pending = accounts.filter {
            !it.apiAuthenticated && !it.loginInProgress
        }

        if (pending.isEmpty()) {
            toast("Semua akun sudah login atau sedang diproses.")
            return
        }

        pending.forEach { account ->
            loginToMigPy(account)
        }

        log("LOGIN ALL: mengirim autentikasi resmi MigPy untuk ${pending.size} akun.")
    }

    /**
     * Login REST MigPy. Kontrak yang ditemukan pada APK MigPy Kick:
     * POST https://api.migpy.com/v1/login dengan LoginRequest(username, password).
     * Token hanya dianggap sah bila server mengembalikan field token.
     */
    private fun loginToMigPy(account: Account) {
        if (account.loginInProgress || account.apiAuthenticated) return

        account.loginInProgress = true
        setStatus(account, "LOGIN...", orange)
        renderAccountRows()
        refreshCounts()

        val payload = JSONObject()
            .put("username", account.username)
            .put("password", account.password)
val mediaType = "application/json; charset=utf-8".toMediaType()
val body = payload.toString().toRequestBody(mediaType)
        val request = Request.Builder()
            .url("https://api.migpy.com/v1/login")
            .post(body)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .build()

        authClient.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {
                ui.post {
                    account.loginInProgress = false
                    account.apiAuthenticated = false
                    stopAccountPing(account)
                    account.apiToken = null
                    setStatus(account, "LOGIN GAGAL", orange)
                    renderAccountRows()
                    refreshCounts()
                    log("${account.username}: koneksi login MigPy gagal: ${e.message ?: "network error"}")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseText = try {
                    response.body?.string().orEmpty()
                } catch (_: Exception) {
                    ""
                }
                val statusCode = response.code
                response.close()

                ui.post {
                    account.loginInProgress = false

                    if (statusCode !in 200..299) {
                        account.apiAuthenticated = false
                        stopAccountPing(account)
                        account.apiToken = null
                        val serverMessage = extractApiError(responseText)
                        setStatus(account, "LOGIN GAGAL", orange)
                        log("${account.username}: MigPy menolak login (HTTP $statusCode)" +
                            if (serverMessage.isNotBlank()) ": $serverMessage" else ".")
                        renderAccountRows()
                        refreshCounts()
                        return@post
                    }

                    val json = try {
                        JSONObject(responseText)
                    } catch (_: Exception) {
                        null
                    }

                    val token = json?.let {
                        findApiString(it, setOf("token", "accessToken", "access_token"))
                    }.orEmpty()

                    if (token.isBlank()) {
                        account.apiAuthenticated = false
                        stopAccountPing(account)
                        account.apiToken = null
                        setStatus(account, "TOKEN KOSONG", orange)
                        log("${account.username}: HTTP $statusCode diterima, tetapi token sesi tidak ditemukan. Login belum dianggap berhasil.")
                        renderAccountRows()
                        refreshCounts()
                        return@post
                    }

                    account.apiToken = token
                    account.refreshToken = json?.let {
                        findApiString(it, setOf("refreshToken", "refresh_token"))
                    }
                    account.migpyUserId = json?.let {
                        findApiString(it, setOf("userId", "user_id", "id"))
                    }
                    account.creditText = json?.let { findApiCredit(it) } ?: "--"
                    account.apiAuthenticated = true

                    setStatus(account, "LOGIN OK", green)
                    renderAccountRows()
                    refreshCounts()
                    startAccountPing(account)
                    log("${account.username}: LOGIN MIGPY BERHASIL. Token sesi diterima dan disimpan sementara di memori aplikasi.")
                }
            }
        })
    }

    private fun findApiCredit(root: JSONObject, depth: Int = 0): String {
        if (depth > 7) return "--"
        val creditKeys = setOf(
            "credit", "credits", "balance", "coin", "coins",
            "point", "points", "wallet_credit", "wallet_balance"
        )
        val keys = root.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val normalized = key.lowercase().replace("-", "_")
            val value = root.opt(key)
            if (normalized in creditKeys) {
                when (value) {
                    is Number -> return BigDecimal(value.toString()).stripTrailingZeros().toPlainString()
                    is String -> if (value.isNotBlank() && value != "null") return value
                    is JSONObject -> {
                        val nested = findApiCredit(value, depth + 1)
                        if (nested != "--") return nested
                    }
                }
            }
            if (value is JSONObject) {
                val nested = findApiCredit(value, depth + 1)
                if (nested != "--") return nested
            }
        }
        return "--"
    }

    private fun findApiString(
        root: JSONObject,
        keys: Set<String>,
        depth: Int = 0
    ): String? {
        if (depth > 5) return null

        for (key in keys) {
            val value = root.opt(key)
            if (value is String && value.isNotBlank() && value != "null") return value
            if (value is Number) return value.toString()
        }

        val nestedKeys = arrayOf("data", "session", "result", "user", "auth")
        for (key in nestedKeys) {
            val nested = root.optJSONObject(key) ?: continue
            val found = findApiString(nested, keys, depth + 1)
            if (!found.isNullOrBlank()) return found
        }
        return null
    }

    private fun extractApiError(raw: String): String {
        if (raw.isBlank()) return "respons kosong"
        return try {
            val json = JSONObject(raw)
            findApiString(json, setOf("message", "error", "detail", "description"))
                ?.take(180) ?: "respons server tidak menjelaskan penyebab"
        } catch (_: Exception) {
            raw.replace(Regex("[\\r\\n]+"), " ").take(180)
        }
    }

    // Diagnosis 10 putaran untuk seluruh akun. Ini bukan 10 sesi login.
    private fun startTenRoundDiagnostics() {
        diagnosticRunnable?.let { ui.removeCallbacks(it) }
        diagnosticRunnable = null
        diagnosticRound = 0
        diagnosticSuccessChecks = 0
        diagnosticFailureChecks = 0
        diagnosticActive = true

        val targets = accounts.toList()
        val totalChecks = targets.size * 10

        val check = object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed) {
                    diagnosticActive = false
                    diagnosticRunnable = null
                    return
                }

                diagnosticRound++
                val onlineNow = targets.count {
                    it.connected && it.socket != null
                }
                val failedNow = targets.size - onlineNow

                diagnosticSuccessChecks += onlineNow
                diagnosticFailureChecks += failedNow

                val loginSuccessNow = targets.count { it.apiAuthenticated }
                val gatewayOnlineNow = targets.count { it.connected && it.socket != null }
                val loginPendingOrFailed = (targets.size - loginSuccessNow).coerceAtLeast(0)

                if (::diagnosticStatus.isInitialized) {
                    diagnosticStatus.text =
                        "LOGIN ALL + DIAGNOSIS SELURUH AKUN\n" +
                        "Jumlah akun: ${targets.size}\n" +
                        "LOGIN API MIGPY BERHASIL: $loginSuccessNow\n" +
                        "LOGIN API BELUM BERHASIL: $loginPendingOrFailed\n" +
                        "GATEWAY ROOM AKTIF: $gatewayOnlineNow\n" +
                        "PUTARAN DIAGNOSIS: $diagnosticRound / 10\n" +
                        "PEMERIKSAAN GATEWAY AKTIF: $diagnosticSuccessChecks / $totalChecks\n" +
                        "PEMERIKSAAN GATEWAY GAGAL: $diagnosticFailureChecks / $totalChecks"
                }

                if (diagnosticRound < 10) {
                    diagnosticRunnable = this
                    ui.postDelayed(this, 1000L)
                } else {
                    diagnosticActive = false
                    diagnosticRunnable = null
                    log(
                        "DIAGNOSIS SELESAI: sukses $diagnosticSuccessChecks, " +
                            "gagal $diagnosticFailureChecks dari $totalChecks pemeriksaan akun."
                    )
                }
            }
        }

        diagnosticRunnable = check
        check.run()
    }

    private fun stopTenRoundDiagnostics() {
        diagnosticRunnable?.let { ui.removeCallbacks(it) }
        diagnosticRunnable = null
        diagnosticActive = false
    }

    private fun diagnoseAllAccounts() {
        if (!::diagnosticStatus.isInitialized) return

        val total = accounts.size
        val loginOk = accounts.count { it.apiAuthenticated }
        val loggingIn = accounts.count { it.loginInProgress }
        val online = accounts.count { it.connected && it.socket != null }
        val offline = total - loginOk - loggingIn

        diagnosticStatus.text =
            "STATUS LOGIN MIGPY\n" +
            "Total akun: $total\n" +
            "LOGIN API BERHASIL: $loginOk\n" +
            "Sedang login: $loggingIn\n" +
            "Belum login / gagal: ${offline.coerceAtLeast(0)}\n" +
            "Gateway aktif: $online" +
            if (diagnosticActive) {
                "\nPUTARAN DIAGNOSIS: $diagnosticRound / 10" +
                    "\nDIAGNOSIS SUKSES: $diagnosticSuccessChecks" +
                    "\nDIAGNOSIS GAGAL: $diagnosticFailureChecks"
            } else ""
    }

    private fun disconnectAll() {
        stopTenRoundDiagnostics()
        if (accounts.isEmpty()) {
            toast("Tidak ada akun untuk diputus.")
            return
        }

        accounts.forEach { account ->
            account.manualClose = true
            stopAccountPing(account)
            account.socket?.close(1000, "disconnect all")
            account.socket = null
            account.connected = false
            account.loginInProgress = false
            account.apiAuthenticated = false
            account.apiToken = null
            account.refreshToken = null
            account.migpyUserId = null
            account.pendingJoinRoom = null
            account.pendingLeaveRoom = null
            setStatus(account, "DIPUTUS", orange)
        }

        refreshCounts()
        diagnoseAllAccounts()
        log("DISCONNECT ALL: ${accounts.size} akun diputus.")
        toast("Semua akun berhasil diperintahkan untuk putus.")
    }

    private fun deleteAllAccounts() {
        stopTenRoundDiagnostics()
        if (accounts.isEmpty()) {
            toast("Tidak ada akun untuk dihapus.")
            return
        }

        AlertDialog.Builder(this)
            .setTitle("HAPUS SEMUA AKUN?")
            .setMessage("Semua akun akan diputus dan dihapus dari INFINITY. Tindakan ini tidak dapat dibatalkan.")
            .setNegativeButton("BATAL", null)
            .setPositiveButton("HAPUS SEMUA") { _, _ ->
                val removed = accounts.size
                accounts.forEach { account ->
                    account.manualClose = true
                    stopAccountPing(account)
                    account.socket?.close(1000, "delete all accounts")
                    account.socket = null
                    account.connected = false
                    account.loginInProgress = false
                    account.apiAuthenticated = false
                    account.apiToken = null
                    account.refreshToken = null
                    account.migpyUserId = null
                }
                accounts.clear()

                try {
                    saveAccounts()
                } catch (_: Exception) {
                    toast("Akun dihapus dari sesi, tetapi penyimpanan gagal diperbarui.")
                }

                renderAccountRows()
                refreshCounts()
                diagnoseAllAccounts()
                log("DELETE ALL: $removed akun dihapus.")
                toast("$removed akun berhasil dihapus.")
            }
            .show()
    }

    private fun openSocket(account: Account) {
        // Login REST MigPy sudah ditangani oleh loginToMigPy().
        // Gateway room memakai protokol UDP/handshake terpisah; jangan mengirim
        // kredensial MigPy ke endpoint WebSocket MIG33 lama atau URL tebakan.
        log("${account.username}: login API terpisah dari koneksi gateway room MigPy.")
    }

    private fun handleServerMessage(
        account: Account,
        ws: WebSocket,
        raw: String
    ) {
        
if (raw.contains("has been started", ignoreCase = true)) {
    val activeRoom = account.joinedRooms.firstOrNull()

    if (activeRoom != null) {
        startBattleTimerFromServer(account, activeRoom)
    }
}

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

                // Ping per akun memakai startAccountPing() setelah autentikasi REST MigPy.
            }

            "pong" -> {
                if (account.lastPingSentAt > 0L) {
                    account.pingMs = (android.os.SystemClock.elapsedRealtime() - account.lastPingSentAt).coerceAtLeast(0L)
                    account.pingView?.text = "${account.pingMs} ms"
                    account.pingView?.setTextColor(cyan)
                }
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
    val data = message.optJSONObject("data")

    val responseRoom = message.optString("room")
        .ifBlank { data?.optString("room").orEmpty() }

    if (
        participantRoom.isNotBlank() &&
        (
            responseRoom.isBlank() ||
            responseRoom.equals(participantRoom, true)
        )
    ) {
        val names = extractParticipantNames(message)

        names.forEach { name ->
            addParticipant(name)
        }

        log(
            "${account.username}: hasil peserta diterima, " +
                "${names.size} username terbaca."
        )
    }
}

            "room.kick.queued" -> {
                val data = message.optJSONObject("data") ?: JSONObject()
                val status = data.optString("status").ifBlank { "queued" }
                val detail = data.optString("message")
                log("${account.username}: SERVER MENERIMA PERMINTAAN KICK. Status: $status" +
                    if (detail.isNotBlank()) " - $detail" else "")
            }

            "room.kick.result" -> {
                val data = message.optJSONObject("data") ?: JSONObject()
                val status = data.optString("status").ifBlank { "respons diterima" }
                val detail = data.optString("message")
                log("${account.username}: HASIL KICK SERVER: $status" +
                    if (detail.isNotBlank()) " - $detail" else "")
            }

            "error" -> {
                val data = message.optJSONObject("data")
                val error = data?.optString("error") ?: "unknown_error"
                val description = data?.optString("message")
                    ?: message.toString()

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
    val data = message.optJSONObject("data")
    val participants = data?.optJSONArray("participants")

    if (participants != null) {
        val names = extractParticipantNames(message)

        if (participantRoom.isNotBlank()) {
            names.forEach { name ->
                addParticipant(name)
            }
        }

        log(
            "${account.username}: daftar peserta ditemukan, " +
                "${names.size} username terbaca."
        )
    } else {
        log(
            "${account.username}: SERVER MESSAGE: " +
                message.toString().take(300)
        )
    }
}
        }
    }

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

    private fun testEnterRoom() {
        val room = roomInput.text.toString().trim()
        if (room.isBlank()) {
            toast("Masukkan nama room untuk pengujian.")
            return
        }

        // LOGIN OK pada label akun hanya membuktikan autentikasi REST MigPy.
        // Pengujian room membutuhkan sesi gateway aktif dan izin rooms.join.
        val account = accounts.firstOrNull {
            it.connected &&
                it.socket != null &&
                it.canJoin &&
                room !in it.joinedRooms &&
                it.pendingJoinRoom == null
        }

        if (account == null) {
            val apiLoggedIn = accounts.count { it.apiAuthenticated }
            val gatewayOnline = accounts.count { it.connected && it.socket != null }
            val joinAllowed = accounts.count {
                it.connected && it.socket != null && it.canJoin
            }
            val alreadyInRoom = accounts.count { room in it.joinedRooms }
            val waitingJoin = accounts.count { it.pendingJoinRoom != null }

            log(
                "TEST ENTER DIAGNOSTIK: LOGIN API OK=$apiLoggedIn, " +
                    "gateway aktif=$gatewayOnline, izin rooms.join=$joinAllowed, " +
                    "sudah di room=$alreadyInRoom, menunggu JOIN=$waitingJoin."
            )

            when {
                apiLoggedIn > 0 && gatewayOnline == 0 -> {
                    log(
                        "PENYEBAB: LOGIN OK adalah login REST MigPy. " +
                            "Koneksi gateway room belum tersedia; openSocket() " +
                            "di source saat ini belum membuka sesi gateway."
                    )
                    toast("Login API OK, tetapi gateway room belum tersambung.")
                }
                gatewayOnline > 0 && joinAllowed == 0 -> {
                    log("PENYEBAB: gateway online, tetapi izin rooms.join belum diterima.")
                    toast("Akun online belum memiliki izin rooms.join.")
                }
                alreadyInRoom == accounts.size && accounts.isNotEmpty() -> {
                    toast("Semua akun sudah berada di room ini.")
                }
                waitingJoin > 0 -> {
                    toast("Masih ada permintaan ENTER yang menunggu respons.")
                }
                else -> {
                    toast("Belum ada sesi gateway dengan izin ENTER ROOM.")
                }
            }
            return
        }

        log("TEST ENTER: menguji room $room memakai akun ${account.username}.")
        if (requestJoin(account, room)) {
            toast("Permintaan test ENTER dikirim.")
        } else {
            log("TEST ENTER: permintaan tidak terkirim.")
        }
    }

    private fun testLeaveRoom() {
        val room = roomInput.text.toString().trim()
        if (room.isBlank()) { toast("Masukkan nama room untuk pengujian."); return }
        val account = accounts.firstOrNull { it.connected && it.socket != null && it.canLeave && room in it.joinedRooms && it.pendingLeaveRoom == null }
        if (account == null) { toast("Tidak ada akun di room yang siap menguji LEAVE ROOM."); log("TEST LEAVE: tidak ada akun yang memenuhi syarat."); return }
        val request = JSONObject().put("type", "room.leave").put("room", room)
        if (account.socket?.send(request.toString()) == true) {
            account.pendingLeaveRoom = room
            log("TEST LEAVE: permintaan leave " + room + " dikirim memakai akun " + account.username)
            toast("Permintaan test LEAVE dikirim.")
        } else { log("TEST LEAVE: gagal mengirim permintaan."); toast("Test LEAVE gagal dikirim.") }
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
    
private fun addParticipant(name: String) {
    val clean = name.trim().removePrefix("@")

    if (clean.isBlank()) return
    if (clean.length > 48) return
    if (clean.any { it.isISOControl() }) return

    val key = clean.lowercase()

    ui.post {
        if (!::participantList.isInitialized) return@post
        if (roomParticipants.containsKey(key)) return@post

        roomParticipants[key] = clean

        val row = TextView(this).apply {
            text = "  >  $clean"
            textSize = 14f
            setTextColor(cyan)

            setPadding(
                dp(10), dp(12),
                dp(10), dp(12)
            )

            isClickable = true
            isFocusable = true

            background = GradientDrawable().apply {
                setColor(Color.rgb(9, 20, 36))
                cornerRadius = dp(8).toFloat()
                setStroke(dp(1), Color.rgb(35, 75, 105))
            }

            setOnClickListener {
                addKickTarget(clean)
            }
        }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        params.topMargin = dp(5)
        participantList.addView(row, params)

        participantCountLabel.text =
            "${roomParticipants.size} USER TERDETEKSI"
    }
}

private fun addKickTarget(username: String) {
    val clean = username.trim().removePrefix("@")
    if (clean.isBlank()) return

    val key = clean.lowercase()

    if (selectedKickTargets.containsKey(key)) {
        toast("$clean sudah ada di daftar target.")
        return
    }

    selectedKickTargets[key] = clean
    renderKickTargets()
    toast("Target ditambahkan: $clean")
}

private fun removeKickTarget(username: String) {
    selectedKickTargets.remove(username.lowercase())
    renderKickTargets()
}

private fun renderKickTargets() {
    if (!::targetList.isInitialized) return

    targetList.removeAllViews()

    selectedKickTargets.values.forEachIndexed { index, username ->
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(5), dp(8), dp(5))

            background = GradientDrawable().apply {
                setColor(Color.rgb(9, 20, 36))
                cornerRadius = dp(8).toFloat()
                setStroke(dp(1), Color.rgb(35, 75, 105))
            }
        }

        row.addView(
            label("${index + 1}. $username", 13, cyan, true),
            LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        row.addView(
            smallButton("HAPUS") {
                removeKickTarget(username)
            }
        )

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        params.topMargin = dp(5)
        targetList.addView(row, params)
    }

    if (::targetCountLabel.isInitialized) {
        targetCountLabel.text =
            "${selectedKickTargets.size} TARGET DIPILIH"
    }
}


private fun clearParticipants(room: String) {

    participantRoom = room

    roomParticipants.clear()

    if (::participantList.isInitialized) {
        participantList.removeAllViews()
    }

    if (::participantCountLabel.isInitialized) {
        participantCountLabel.text =
            "MEMUAT USER ROOM: $room"
    }
}


private fun extractParticipantNames(
    root: JSONObject
): Set<String> {

    val found = linkedSetOf<String>()

    val nameKeys = setOf(
        "username",
        "user_name",
        "nickname",
        "nick_name",
        "display_name",
        "displayname",
        "user"
    )

    val collectionKeys = setOf(
        "participants",
        "members",
        "users",
        "user_list"
    )

    fun walk(
        value: Any?,
        parentKey: String = "",
        depth: Int = 0
    ) {

        if (value == null || depth > 7) return

        when (value) {

            is JSONObject -> {

                val keys = value.keys()

                while (keys.hasNext()) {

                    val key = keys.next()
                    val child = value.opt(key)

                    val normalized =
                        key.lowercase().replace("-", "_")

                    if (
                        normalized in nameKeys &&
                        child is String
                    ) {

                        val candidate = child.trim()

                        if (
                            candidate.isNotBlank() &&
                            candidate.length <= 48 &&
                            !candidate.equals("null", true)
                        ) {
                            found.add(candidate)
                        }

                    } else {

                        walk(
                            child,
                            normalized,
                            depth + 1
                        )
                    }
                }
            }

            is JSONArray -> {

                for (i in 0 until value.length()) {

                    val child = value.opt(i)

                    if (
                        child is String &&
                        parentKey in collectionKeys &&
                        child.isNotBlank() &&
                        child.length <= 48
                    ) {

                        found.add(child.trim())

                    } else {

                        walk(
                            child,
                            parentKey,
                            depth + 1
                        )
                    }
                }
            }
        }
    }

    walk(root)

    return found
}

    private fun loadParticipants() {

    val room = roomInput.text.toString().trim()

    if (room.isBlank()) {
        toast("Masukkan nama room.")
        return
    }

    clearParticipants(room)

    val ready = accounts.filter {
        it.connected && it.canRead
    }

    if (ready.isEmpty()) {

        participantCountLabel.text =
            "TIDAK ADA AKUN DENGAN IZIN rooms.read"

        toast(
            "Tidak ada akun online dengan izin rooms.read."
        )

        return
    }

    ready.forEach { account ->

        if (room in account.joinedRooms) {

            sendParticipants(account, room)

        } else if (account.canJoin) {

            requestJoin(account, room)

        } else {

            log(
                "${account.username}: perlu izin rooms.join."
            )
        }
    }
}
    

private fun kickAllSelectedTargets() {
    val room = roomInput.text.toString().trim()
    if (room.isBlank()) {
        toast("Isi nama room terlebih dahulu.")
        return
    }
    val targets = selectedKickTargets.values
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }
    if (targets.isEmpty()) {
        toast("Pilih target dari ROOM USER LIST.")
        return
    }

    // Satu tindakan manual mengirim satu permintaan kick. Hasil voting/antrean
    // sepenuhnya diproses server sesuai izin dan kebijakan room.
    val targetIndex = nextKickTargetIndex % targets.size
    val target = targets[targetIndex]
    val account = accounts.firstOrNull {
        it.connected && it.socket != null &&
            it.canKick && room in it.joinedRooms
    }
    if (account == null) {
        toast("Tidak ada akun online dengan izin rooms.kick di room ini.")
        log("KICK TIDAK DIKIRIM: tidak ada akun yang memenuhi syarat.")
        return
    }
    if (target.equals(account.username, true)) {
        toast("Akun sendiri tidak dapat dipilih sebagai target.")
        return
    }
    val sent = send(
        account,
        JSONObject()
            .put("type", "room.kick")
            .put("room", room)
            .put("target_username", target)
    )
    if (sent) {
        nextKickTargetIndex = (targetIndex + 1) % targets.size
        log("Permintaan kick untuk $target dikirim oleh ${account.username}. Menunggu keputusan server.")
        toast("Permintaan kick dikirim. Status akhir mengikuti respons server.")
    } else {
        log("Permintaan kick untuk $target gagal dikirim.")
        toast("Pengiriman gagal. Periksa koneksi akun.")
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

    

    private fun send(account: Account, data: JSONObject): Boolean {
        if (!account.connected || account.socket == null) {
            toast("${account.username} belum online.")
            return false
        }

        when (data.optString("type")) {
            "room.join" -> if (!account.canJoin) {
                toast("Izin rooms.join tidak tersedia.")
                return false
            }

            "room.leave" -> if (!account.canLeave) {
                toast("Izin rooms.leave tidak tersedia.")
                return false
            }

            "room.participants" -> if (!account.canRead) {
                toast("Izin rooms.read tidak tersedia.")
                return false
            }

            "room.kick" -> if (!account.canKick) {
                toast("Izin rooms.kick tidak tersedia.")
                return false
            }
        }

        val sent = account.socket?.send(data.toString()) ?: false

        if (sent) {
            log("${account.username}: mengirim ${data.optString("type")}.")
        } else {
            log("${account.username}: pesan gagal dikirim.")
        }
        return sent
    }

    // Mengukur round-trip HTTP ke endpoint login MigPy untuk tiap akun.
    // Ini adalah API latency, bukan ping sesi room/game.
    private fun startAccountPing(account: Account) {
        stopAccountPing(account)
        if (!account.apiAuthenticated || account.manualClose) return

        val task = object : Runnable {
            override fun run() {
                if (!account.apiAuthenticated || account.manualClose || isFinishing || isDestroyed) return
                val currentTask = this
                val startedAt = android.os.SystemClock.elapsedRealtime()
                val request = Request.Builder()
                    .url("https://api.migpy.com/v1/login")
                    .head()
                    .header("Accept", "application/json")
                    .build()

                val call = authClient.newCall(request)
                account.pingCall = call
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: java.io.IOException) {
                        ui.post {
                            if (account.pingCall !== call) return@post
                            account.pingMs = null
                            account.pingView?.text = "-- ms"
                            account.pingView?.setTextColor(muted)
                            scheduleNextAccountPing(account, currentTask)
                        }
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.close()
                        val elapsed = (android.os.SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
                        ui.post {
                            if (account.pingCall !== call) return@post
                            if (account.apiAuthenticated && !account.manualClose) {
                                account.pingMs = elapsed
                                account.pingView?.text = "${elapsed} ms"
                                account.pingView?.setTextColor(cyan)
                            }
                            scheduleNextAccountPing(account, currentTask)
                        }
                    }
                })
            }
        }
        account.pingTask = task
        ui.post(task)
    }

    private fun scheduleNextAccountPing(account: Account, task: Runnable) {
        if (account.apiAuthenticated && !account.manualClose && account.pingTask === task) {
            ui.postDelayed(task, 30000L)
        }
    }

    private fun stopAccountPing(account: Account) {
        account.pingTask?.let { ui.removeCallbacks(it) }
        account.pingTask = null
        account.pingCall?.cancel()
        account.pingCall = null
        account.pingMs = null
        account.pingView?.text = "-- ms"
        account.pingView?.setTextColor(muted)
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
        val display = when {
            account.loginInProgress -> "LOGIN..."
            account.apiAuthenticated -> "LOGIN OK"
            account.connected && value.equals("ONLINE", true) -> "ONLINE"
            value.equals("LOGIN GAGAL", true) -> "GAGAL"
            value.equals("TOKEN KOSONG", true) -> "NO TOKEN"
            else -> "OFFLINE"
        }
        val displayColor = when (display) {
            "LOGIN OK", "ONLINE" -> green
            "LOGIN..." -> orange
            else -> muted
        }
        account.statusView?.text = display
        account.statusView?.setTextColor(displayColor)
        if (display != "ONLINE") {
            account.pingMs = null
            account.lastPingSentAt = 0L
            account.pingView?.text = "-- ms"
            account.pingView?.setTextColor(muted)
        }
    }

    private fun refreshCounts() {
        if (::accountCount.isInitialized) {
            accountCount.text = "${accounts.size} / 10 akun"
        }

        if (::connectionCount.isInitialized) {
            connectionCount.text =
                "Login MigPy: ${accounts.count { it.apiAuthenticated }}"
        }

        if (::diagnosticStatus.isInitialized) {
            diagnoseAllAccounts()
        }
    }

    private fun log(message: String) {
        if (!::activityLog.isInitialized) return

        activityLog.text = (
            activityLog.text.toString() + "\n- " + message
        ).takeLast(12000)
        if (::activityLogScroll.isInitialized) {
            activityLogScroll.post {
                activityLogScroll.fullScroll(View.FOCUS_DOWN)
            }
        }
    }

private fun panel(): LinearLayout {
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(7), dp(4), dp(7), dp(4))
        background = GradientDrawable().apply {
            cornerRadius = dp(9).toFloat()
            setColor(Color.rgb(25, 33, 45))
            setStroke(dp(1), Color.rgb(54, 68, 86))
        }
        elevation = dp(1).toFloat()
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.setMargins(0, dp(3), 0, dp(3))
        layoutParams = params
    }
}

private fun sectionTitle(value: String): TextView {
    return TextView(this).apply {
        text = value
        textSize = 13f
        setTextColor(cyan)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(0, 0, 0, dp(2))
    }
}

private fun accentButton(
    value: String,
    action: () -> Unit
): Button {
    return Button(this).apply {
        text = value
        isAllCaps = false
        textSize = 13f
        setTextColor(Color.WHITE)
        typeface = Typeface.DEFAULT_BOLD
        minHeight = dp(30)
        minimumHeight = dp(30)
        setPadding(dp(4), 0, dp(4), 0)
        elevation = dp(1).toFloat()
        background = GradientDrawable().apply {
            cornerRadius = dp(7).toFloat()
            setColor(Color.rgb(35, 105, 170))
        }
        setOnClickListener { action() }
    }
}

private fun secondaryButton(
    value: String,
    action: () -> Unit
): Button {
    return Button(this).apply {
        text = value
        isAllCaps = false
        textSize = 13f
        setTextColor(white)
        minHeight = dp(30)
        minimumHeight = dp(30)
        setPadding(dp(4), 0, dp(4), 0)
        elevation = 0f
        background = GradientDrawable().apply {
            cornerRadius = dp(7).toFloat()
            setColor(Color.rgb(47, 58, 73))
            setStroke(dp(1), Color.rgb(75, 91, 111))
        }
        setOnClickListener { action() }
    }
}

    private fun basePage() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(7), dp(5), dp(7), dp(5))
        setBackgroundColor(Color.TRANSPARENT)
    }

    private fun wrap(view: View) = ScrollView(this).apply {
        setBackgroundColor(Color.TRANSPARENT)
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
            textSize = 13f
            minHeight = dp(34)
            minimumHeight = dp(34)
            setTextColor(white)
            setHintTextColor(Color.rgb(112, 139, 174))
            setSingleLine(true)
            background = GradientDrawable().apply {
                setColor(Color.rgb(12, 12, 32))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.rgb(112, 75, 220))
            }

            if (secret) {
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
            }

            setPadding(dp(6), dp(3), dp(6), dp(3))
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
override fun onActivityResult(
    requestCode: Int,
    resultCode: Int,
    data: Intent?
) {
    super.onActivityResult(requestCode, resultCode, data)

    if (resultCode != Activity.RESULT_OK) return

    val uri: Uri = data?.data ?: return

    when (requestCode) {

        REQUEST_SAVE_ACCOUNTS -> {
            try {
                val content = pendingAccountExport ?: return

                contentResolver.openOutputStream(uri)?.use {
                    it.write(content.toByteArray(Charsets.UTF_8))
                } ?: throw Exception("File tidak dapat dibuka")

                pendingAccountExport = null

                toast("SAVE ALL berhasil.")
                log("Semua akun diekspor ke file TXT.")

            } catch (e: Exception) {
                toast("Gagal menyimpan file: ${e.message}")
            }
        }

        REQUEST_LOAD_ACCOUNTS -> {
            try {
                val content = contentResolver
                    .openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: throw Exception("File tidak dapat dibaca")

                val array = JSONArray(content)

                var added = 0
                var skipped = 0

                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)

                    val username = item
                        .optString("username")
                        .trim()

                    val password = item
                        .optString("password")

                    if (
                        username.isBlank() ||
                        password.isBlank()
                    ) {
                        skipped++
                        continue
                    }

                    val exists = accounts.any {
                        it.username.equals(username, true)
                    }

                    if (exists || accounts.size >= 10) {
                        skipped++
                        continue
                    }

                    addAccount(
                        username,
                        password,
                        false,
                        false
                    )

                    added++
                }

                saveAccounts()

                toast(
                    "LOAD selesai: $added akun ditambahkan, $skipped dilewati."
                )

                log("LOAD TXT selesai. Akun ditambahkan: $added")

            } catch (e: Exception) {
                toast("Gagal membaca file: ${e.message}")
            }
        }
    }
}

    override fun onDestroy() {
        accounts.forEach {
            it.manualClose = true
            stopAccountPing(it)
            it.socket?.close(1000, "app closed")
        }

        super.onDestroy()
    }
}
