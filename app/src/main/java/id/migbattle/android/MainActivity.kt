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
            "MigBattle_Accounts.txt"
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
    private lateinit var accountCount: TextView
    private lateinit var connectionCount: TextView
    private lateinit var participantList: LinearLayout
private lateinit var participantCountLabel: TextView

private val roomParticipants = linkedMapOf<String, String>()
    private var liveChatSocket: WebSocket? = null
    private var liveChatConnected = false
    private var liveChatCanSend = false
    private var liveChatUsername = ""
    private lateinit var liveChatStatus: TextView
    private lateinit var liveChatMessages: LinearLayout
    private lateinit var liveChatScroll: ScrollView
    private lateinit var liveChatUser: EditText
    private lateinit var liveChatPass: EditText
    private lateinit var liveChatRoom: EditText
    private lateinit var liveChatInput: EditText
    private lateinit var liveChatContacts: LinearLayout
    private lateinit var liveChatCredit: TextView
    private var liveChatCanLeave = false
    private var liveChatCanTransfer = false
    private var liveChatCurrentRoom = ""
    private var liveChatActiveRoom = ""
    private val liveChatJoinedRooms = linkedSetOf<String>()
    private val liveChatRoomHistory = linkedMapOf<String, MutableList<String>>()
    private lateinit var liveChatRoomTabs: LinearLayout
    private var liveChatCreditValue = ""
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

        disconnectLiveChat()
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
        background = object : android.graphics.drawable.Drawable() {
            private val glowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            override fun draw(canvas: android.graphics.Canvas) {
                val b = bounds
                val save = canvas.save()
                canvas.drawColor(bg)
                fun glow(x: Float, y: Float, radius: Float, color: Int, strength: Int) {
                    glowPaint.shader = android.graphics.RadialGradient(
                        x, y, radius,
                        intArrayOf(Color.argb(strength, Color.red(color), Color.green(color), Color.blue(color)),
                            Color.argb(strength / 3, Color.red(color), Color.green(color), Color.blue(color)), Color.TRANSPARENT),
                        floatArrayOf(0f, 0.48f, 1f), android.graphics.Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(b, glowPaint)
                    glowPaint.shader = null
                }
                val w = b.width().toFloat()
                val h = b.height().toFloat()
                glow(w * 0.18f, h * 0.12f, w * 0.92f, Color.rgb(0, 102, 255), 175)
                glow(w * 0.84f, h * 0.28f, w * 0.78f, Color.rgb(0, 83, 255), 145)
                glow(w * 0.50f, h * 0.62f, w * 0.88f, Color.rgb(0, 75, 220), 125)
                glow(w * 0.16f, h * 0.88f, w * 0.72f, Color.rgb(0, 112, 255), 105)
                canvas.restoreToCount(save)
            }
            override fun setAlpha(alpha: Int) { glowPaint.alpha = alpha }
            override fun setColorFilter(filter: android.graphics.ColorFilter?) { glowPaint.colorFilter = filter }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
        }
    }

    val header = panel().apply {
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.rgb(0, 145, 255), Color.rgb(0, 78, 190), Color.rgb(4, 22, 62))
        ).apply {
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.rgb(75, 205, 255))
        }
        elevation = dp(9).toFloat()
        setShadowLayer(dp(7).toFloat(), 0f, 0f, Color.rgb(0, 135, 255))
        setPadding(dp(8), dp(2), dp(8), dp(2))
    }
    val brandRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val brandLogo = android.widget.ImageView(this).apply {
        setImageResource(R.drawable.infinity_hand_logo)
        contentDescription = "INFINITY logo"
        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        adjustViewBounds = true
        alpha = 0.96f
        (drawable as? android.graphics.drawable.BitmapDrawable)?.isFilterBitmap = true
    }
    brandRow.addView(brandLogo, LinearLayout.LayoutParams(dp(29), dp(29)).apply {
        setMargins(0, 0, dp(7), 0)
    })
    val brandText = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    brandText.addView(label("INFINITY  |  MIGBATTLE / FINAL REBORN", 14, Color.rgb(255, 239, 190), true).apply {
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        isSingleLine = true
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
        letterSpacing = 0.01f
        setShadowLayer(dp(4).toFloat(), 0f, 0f, Color.rgb(0, 125, 255))
        setPadding(0, 0, 0, 0)
    })
    brandText.addView(label("Created by Gojo", 10, white).apply {
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        alpha = 0.72f
        letterSpacing = 0.015f
        setPadding(0, 0, 0, 0)
    })
    brandRow.addView(brandText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    header.addView(brandRow)
    root.addView(header, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(45)))

    // ACCOUNT STATUS
    val stats = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
    }

    val accountStat = panel()
    accountCount = label("0 / 10", 15, cyan, true)
    accountStat.addView(label("IDENTITIES", 10, muted, true))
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


    // TAB NAVIGATION
val nav = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER
}

root.addView(
    nav,
    LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        dp(34)
    )
)

val commandPage = basePage()
val multiPage = basePage()
val warPage = basePage()
val systemPage = basePage()
val liveChatPage = basePage()

val pages = listOf(
    commandPage,
    multiPage,
    warPage,
    systemPage,
    liveChatPage
)

fun selectTab(selected: LinearLayout) {
    pages.forEach {
        it.visibility =
            if (it === selected) View.VISIBLE
            else View.GONE
    }
}

fun addNavButton(
    title: String,
    action: () -> Unit
) {
    val button = accentButton(title, action).apply {
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.rgb(0, 105, 210), Color.rgb(0, 73, 190), Color.rgb(0, 174, 255))
        ).apply {
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.rgb(75, 190, 255))
        }
        setShadowLayer(dp(8).toFloat(), 0f, 0f, Color.rgb(0, 132, 255))
        textSize = 9f
        minWidth = 0
        minimumWidth = 0
        isAllCaps = false
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        maxLines = 2
        setPadding(dp(1), 0, dp(1), 0)
    }

    nav.addView(
        button,
        LinearLayout.LayoutParams(
            0,
            dp(30),
            1f
        ).apply {
            setMargins(dp(2), dp(2), dp(2), dp(2))
        }
    )
}

addNavButton("COMMAND") {
    selectTab(commandPage)
}

addNavButton("MULTI ID") {
    selectTab(multiPage)
}

addNavButton("INFINITY") {
    selectTab(warPage)
}

addNavButton("SYSTEM") {
    selectTab(systemPage)
}
addNavButton("LIVE CHAT") { selectTab(liveChatPage) }
    // =================================
    // COMMAND CENTER
    // =================================

    val commandCard = panel()

    commandCard.addView(
        sectionTitle("COMMAND CENTER")
    )

    commandCard.addView(
        label(
            "WELCOME TO INFINITY",
            19,
            cyan,
            true
        )
    )

    commandCard.addView(
        label(
            "Cyber Battle Management System",
            13,
            gray
        )
    )

    commandCard.addView(
        accentButton("OPEN INFINITY") {
            selectTab(warPage)
        }
    )

    commandPage.addView(commandCard)

    val commandLogoBottom = android.widget.ImageView(this).apply {
        setImageResource(R.drawable.infinity_hand_logo)
        contentDescription = "INFINITY large command logo"
        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        adjustViewBounds = true
        setPadding(dp(8), dp(8), dp(8), dp(8))
    }
    commandPage.addView(
        commandLogoBottom,
        LinearLayout.LayoutParams(dp(230), dp(230)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(22)
            bottomMargin = dp(18)
        }
    )

    // =================================
    // MULTI ID
    // =================================

    val accountsCard = panel().apply {
        setPadding(dp(7), dp(5), dp(7), dp(5))
    }
    accountsCard.addView(sectionTitle("IDENTITY MANAGEMENT").apply {
        textSize = 11f
        setPadding(0, 0, 0, dp(3))
    })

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
                setMargins(dp(4), dp(3), dp(4), dp(3))
            })
        }
        accountsCard.addView(actionRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(40)
        ))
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
        setPadding(dp(2), dp(2), dp(2), dp(2))
    }
    val accountScroll = ScrollView(this).apply {
        isFillViewport = true
        isVerticalScrollBarEnabled = true
        addView(accountList)
    }
    accountsCard.addView(accountScroll, LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))

    compactActionRow(
        secondaryButton("DISCONNECT") { disconnectAll() },
        secondaryButton("DELETE ALL") { deleteAllAccounts() }
    )

    diagnosticStatus = label(
        "DIAGNOSIS BELUM DIMULAI\nTotal akun: 0\nOnline: 0\nMenghubungkan: 0\nOffline: 0",
        11,
        white
    ).apply {
        setPadding(dp(7), dp(4), dp(7), dp(4))
        background = GradientDrawable().apply {
            setColor(Color.rgb(8, 27, 54))
            cornerRadius = dp(9).toFloat()
            setStroke(dp(1), Color.rgb(0, 115, 210))
        }
    }
    accountsCard.addView(diagnosticStatus, LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, dp(75)
    ))

    multiPage.addView(accountsCard, LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    ))

    // =================================
    // INFINITY - COMPACT TIMER, ROOM CONTROLS, LARGE LISTS
    // =================================

    val timerCard = panel().apply {
        setPadding(dp(6), dp(2), dp(6), dp(2))
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.rgb(12, 43, 86), Color.rgb(7, 18, 40))
        ).apply {
            cornerRadius = dp(10).toFloat()
            setStroke(dp(1), Color.rgb(0, 132, 245))
        }
    }
    val timerRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    timerRow.addView(sectionTitle("BATTLE TIMER").apply {
        textSize = 9f
        setPadding(0, 0, 0, 0)
    }, LinearLayout.LayoutParams(0, dp(23), 1f))
    timerStatus = label("01:00", 17, cyan, true, Gravity.CENTER).apply {
        setPadding(0, 0, 0, 0)
    }
    timerRow.addView(timerStatus, LinearLayout.LayoutParams(dp(65), dp(23)))
    timerCard.addView(timerRow)
    val timerControls = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    kickThresholdInput = edit("Auto kick sisa detik (1-59)", false).apply {
        setSingleLine(true)
        inputType = android.text.InputType.TYPE_CLASS_NUMBER
        textSize = 10f
        minHeight = dp(26)
        minimumHeight = dp(26)
    }
    timerControls.addView(kickThresholdInput, LinearLayout.LayoutParams(0, dp(26), 1.35f).apply {
        setMargins(0, 0, dp(3), 0)
    })
    timerControls.addView(accentButton("START 60S") { startBattleTimer() },
        LinearLayout.LayoutParams(0, dp(26), 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
    timerControls.addView(secondaryButton("RESET") { resetBattleTimer() },
        LinearLayout.LayoutParams(0, dp(26), 0.75f).apply { setMargins(dp(2), 0, 0, 0) })
    timerCard.addView(timerControls)
    warPage.addView(timerCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)))

    val roomCard = panel().apply { setPadding(dp(6), dp(2), dp(6), dp(2)) }
    roomCard.addView(sectionTitle("INFINITY // ROOM CONTROL").apply {
        textSize = 9f
        setPadding(0, 0, 0, 0)
    })
    roomInput = edit("Enter room name", false).apply {
        textSize = 12f
        minHeight = dp(28)
        minimumHeight = dp(28)
    }
    roomCard.addView(roomInput, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(28)))
    val roomActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    roomActions.addView(accentButton("ENTER ROOM") { enterRoom() },
        LinearLayout.LayoutParams(0, dp(28), 1f).apply { setMargins(0, 0, dp(3), 0) })
    roomActions.addView(secondaryButton("LEAVE ROOM") { leaveRoom() },
        LinearLayout.LayoutParams(0, dp(28), 1f).apply { setMargins(dp(3), 0, 0, 0) })
    roomCard.addView(roomActions)
    roomCard.addView(secondaryButton("LOAD PARTICIPANTS") { loadParticipants() },
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(28)))
    warPage.addView(roomCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(116)))

    // LISTS START IMMEDIATELY BELOW LOAD PARTICIPANTS AND FILL REMAINING SCREEN SPACE.
    val listsRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.TOP
    }
    val participantsCard = panel().apply { setPadding(dp(5), dp(3), dp(5), dp(3)) }
    participantsCard.addView(sectionTitle("PARTICIPANTS").apply { textSize = 10f; setPadding(0, 0, 0, 0) })
    participantCountLabel = label("0 USER", 10, muted, true).apply { setPadding(0, 0, 0, dp(2)) }
    participantsCard.addView(participantCountLabel)
    participantList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val participantScroll = ScrollView(this).apply {
        isFillViewport = false
        isVerticalScrollBarEnabled = true
        addView(participantList)
    }
    participantsCard.addView(participantScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    listsRow.addView(participantsCard, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
        setMargins(0, 0, dp(3), 0)
    })

    val kickCard = panel().apply { setPadding(dp(5), dp(3), dp(5), dp(3)) }
    kickCard.addView(sectionTitle("TARGETS").apply { textSize = 10f; setPadding(0, 0, 0, 0) })
    targetCountLabel = label("0 TARGET", 10, cyan, true).apply { setPadding(0, 0, 0, dp(2)) }
    kickCard.addView(targetCountLabel)
    targetList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val targetScroll = ScrollView(this).apply {
        isFillViewport = false
        isVerticalScrollBarEnabled = true
        addView(targetList)
    }
    kickCard.addView(targetScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    kickCard.addView(secondaryButton("CLEAR TARGETS") {
        selectedKickTargets.clear()
        renderKickTargets()
        toast("Target dibersihkan.")
    }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(26)))
    kickCard.addView(accentButton("EXECUTE KICK") { kickAllSelectedTargets() },
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(28)))
    listsRow.addView(kickCard, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
        setMargins(dp(3), 0, 0, 0)
    })
    warPage.addView(listsRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

    // MIG33-STYLE LIVE CHAT ROOM
    val chatCard = panel()
    chatCard.addView(sectionTitle("INFINITY // LIVE CHAT ROOM"))

    val roomHeader = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = GradientDrawable().apply {
            setColor(Color.rgb(12, 35, 52))
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), Color.rgb(37, 112, 139))
        }
    }
    roomHeader.addView(label("ROOM CHAT", 17, cyan, true))
    roomHeader.addView(label("Masuk ke room untuk mulai melihat percakapan", 11, gray))
    liveChatStatus = label("OFFLINE | BELUM LOGIN", 12, orange, true)
    roomHeader.addView(liveChatStatus)
    chatCard.addView(roomHeader)

    val loginTitle = label("AKUN LIVE CHAT", 12, cyan, true)
    chatCard.addView(loginTitle)
    chatCard.addView(label("Terpisah dari 10 akun Multi ID.", 11, gray))
    liveChatUser = edit("Username Live Chat", false)
    liveChatPass = edit("Password Live Chat", true)
    chatCard.addView(liveChatUser)
    chatCard.addView(liveChatPass)
    val loginActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    loginActions.addView(accentButton("LOGIN") { connectLiveChat() }, LinearLayout.LayoutParams(0, dp(48), 1f))
    loginActions.addView(secondaryButton("LOGOUT") { disconnectLiveChat() }, LinearLayout.LayoutParams(0, dp(48), 1f))
    chatCard.addView(loginActions)

    // Room input, tombol JOIN, dan tab room aktif berada dalam satu bagian.
    chatCard.addView(label("ROOM / ROOM AKTIF", 9, cyan, true).apply { setPadding(0, 0, 0, 0) })
    val liveChatRoomActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    liveChatRoom = edit("Masukkan nama room", false)
    liveChatRoomActions.addView(liveChatRoom, LinearLayout.LayoutParams(0, dp(34), 1f))
    liveChatRoomActions.addView(
        accentButton("JOIN ROOM") { joinLiveChatRoom() },
        LinearLayout.LayoutParams(dp(116), dp(52))
    )
    chatCard.addView(liveChatRoomActions)

    liveChatRoomTabs = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, 0, 0, 0)
    }
    chatCard.addView(liveChatRoomTabs)
    val liveChatWalletActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    liveChatWalletActions.addView(secondaryButton("LEAVE ROOM") { leaveLiveChatRoom() }, LinearLayout.LayoutParams(0, dp(48), 1f))
    liveChatWalletActions.addView(accentButton("TRANSFER CR") { showLiveChatTransferDialog() }, LinearLayout.LayoutParams(0, dp(48), 1f))
    chatCard.addView(liveChatWalletActions)
    liveChatCredit = label("CREDIT (CR): belum tersedia", 12, orange, true)
    chatCard.addView(liveChatCredit)
    chatCard.addView(label("KONTAK / USER ROOM", 9, cyan, true).apply { setPadding(0, 0, 0, 0) })
    liveChatContacts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    chatCard.addView(liveChatContacts)
    renderLiveChatContacts()

    chatCard.addView(label("PERCAKAPAN ROOM", 9, cyan, true).apply { setPadding(0, 0, 0, 0) })
    liveChatScroll = ScrollView(this).apply {
        setBackgroundColor(Color.rgb(5, 14, 25))
        isFillViewport = true
        isVerticalScrollBarEnabled = true
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(420)).apply {
            setMargins(0, dp(4), 0, dp(8))
        }
    }
    liveChatMessages = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(10), dp(10), dp(10), dp(10))
    }
    liveChatScroll.addView(liveChatMessages)
    chatCard.addView(liveChatScroll)
    chatCard.addView(label("KIRIM PESAN", 9, cyan, true).apply { setPadding(0, 0, 0, 0) })
    val composer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    liveChatInput = edit("Tulis pesan di sini...", false).apply { maxLines = 3 }
    composer.addView(liveChatInput, LinearLayout.LayoutParams(0, dp(54), 1f))
    // Tombol emoji dihapus sementara sesuai permintaan.
    composer.addView(accentButton("SEND") { sendLiveChatMessage() }, LinearLayout.LayoutParams(dp(88), dp(52)))
    chatCard.addView(composer)
    liveChatPage.addView(chatCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT))

    // =================================
    // SYSTEM
    // =================================

    val logCard = panel()

    logCard.addView(
        sectionTitle("LIVE CONSOLE")
    )

    activityLog = label(
        "INFINITY SYSTEM READY.",
        12,
        gray
    )

    activityLog.setBackgroundColor(
        Color.rgb(9, 15, 29)
    )

    activityLog.setPadding(dp(6), dp(4), dp(6), dp(4))

    logCard.addView(activityLog)

    systemPage.addView(logCard)

    val securityCard = panel().apply { setPadding(dp(6), dp(3), dp(6), dp(3)) }

    securityCard.addView(
        sectionTitle("SECURITY")
    )

    securityCard.addView(
        secondaryButton("SECURE LOCK") {
            lockApp()
        }
    )

    systemPage.addView(securityCard)

    // ADD PAGES

    root.addView(commandPage, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    root.addView(multiPage, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    root.addView(warPage, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    root.addView(systemPage, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    root.addView(liveChatPage, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

    selectTab(commandPage)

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
        .setTitle("MULTI IDENTITY")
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

        if (connect) openSocket(account)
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
            val status = label(
                if (account.connected) "ONLINE" else "OFFLINE",
                9,
                if (account.connected) green else orange,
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
                if (account.connected) cyan else muted,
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

        if (diagnosticActive) {
            toast("LOGIN ALL dan diagnosis sedang berjalan.")
            return
        }

        accounts.forEach { account ->
            if (!account.connected && account.socket == null) {
                account.manualClose = false
                account.retryCount = 0
                openSocket(account)
            }
        }

        log("LOGIN ALL: satu sesi login dimulai untuk ${accounts.size} akun.")
        startTenRoundDiagnostics()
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

                val loginSuccessNow = accounts.count {
                    it.connected && it.socket != null
                }
                val loginPendingOrFailed = (accounts.size - loginSuccessNow).coerceAtLeast(0)

                if (::diagnosticStatus.isInitialized) {
                    diagnosticStatus.text =
                        "LOGIN ALL + DIAGNOSIS SELURUH AKUN\n" +
                        "Jumlah akun: ${accounts.size}\n" +
                        "LOGIN SUKSES: $loginSuccessNow\n" +
                        "BELUM LOGIN / GAGAL: $loginPendingOrFailed\n" +
                        "PUTARAN DIAGNOSIS: $diagnosticRound / 10\n" +
                        "DIAGNOSIS SUKSES: $diagnosticSuccessChecks / $totalChecks\n" +
                        "DIAGNOSIS GAGAL: $diagnosticFailureChecks / $totalChecks"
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
        val online = accounts.count { it.connected && it.socket != null }
        val connecting = accounts.count { !it.connected && it.socket != null }
        val offline = total - online - connecting

        diagnosticStatus.text =
            "STATUS KONEKSI SELURUH AKUN\n" +
            "Total akun: $total\n" +
            "LOGIN SUKSES / ONLINE: $online\n" +
            "Menghubungkan: $connecting\n" +
            "Offline: $offline" +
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
            account.socket?.close(1000, "disconnect all")
            account.socket = null
            account.connected = false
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
                    account.socket?.close(1000, "delete all accounts")
                    account.socket = null
                    account.connected = false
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

                pingLoop(account, ws)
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

    private fun pingLoop(account: Account, ws: WebSocket) {
        ui.postDelayed({
            if (
                account.manualClose ||
                !account.connected ||
                account.socket !== ws
            ) {
                return@postDelayed
            }

            account.lastPingSentAt = android.os.SystemClock.elapsedRealtime()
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
        val online = account.connected && value.equals("ONLINE", true)
        account.statusView?.text = if (online) "ONLINE" else "OFFLINE"
        account.statusView?.setTextColor(if (online) green else orange)
        if (!online) {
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
                "Terhubung: ${accounts.count { it.connected }}"
        }

        if (::diagnosticStatus.isInitialized) {
            diagnoseAllAccounts()
        }
    }

    private fun log(message: String) {
        if (!::activityLog.isInitialized) return

        activityLog.text = (
            activityLog.text.toString() + "\n- " + message
        ).takeLast(2500)
    }

private fun panel(): LinearLayout {
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(7), dp(4), dp(7), dp(4))
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.rgb(8, 30, 72), panelColor, Color.rgb(8, 13, 27))
        ).apply {
            cornerRadius = dp(13).toFloat()
            setStroke(dp(1), Color.rgb(0, 130, 255))
        }
        elevation = dp(4).toFloat()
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
        elevation = dp(5).toFloat()
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.rgb(0, 190, 255), Color.rgb(0, 105, 220), Color.rgb(91, 53, 210))
        ).apply {
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.rgb(83, 190, 255))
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
        elevation = dp(2).toFloat()
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.rgb(16, 31, 57), Color.rgb(8, 16, 32))
        ).apply {
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.rgb(0, 119, 210))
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

    private fun chatLog(s: String, room: String = liveChatActiveRoom) {
        if (!::liveChatMessages.isInitialized) return
        if (s.startsWith("[SERVER]") || s.trimStart().startsWith("{")) return
        runOnUiThread {
            val key = room.trim().ifBlank { "__system" }.lowercase()
            val history = liveChatRoomHistory.getOrPut(key) { mutableListOf() }
            history.add(s)
            while (history.size > 500) history.removeAt(0)
            if (key == liveChatActiveRoom.lowercase() || (key == "__system" && liveChatActiveRoom.isBlank())) appendLiveChatLine(s)
        }
    }

    private fun appendLiveChatLine(s: String) {
        val isMine = s.startsWith("[ME]")
        val isSystem = s.startsWith("[SYSTEM]") || s.startsWith("[ERROR]")
        val display = when {
            isMine -> s.removePrefix("[ME]").trim()
            isSystem -> s.removePrefix("[SYSTEM]").removePrefix("[ERROR]").trim()
            else -> s
        }
        val bubble = TextView(this).apply {
            text = display
            textSize = if (isSystem) 11f else 13f
            setTextColor(if (isSystem) muted else white)
            setPadding(dp(11), dp(8), dp(11), dp(8))
            maxWidth = (resources.displayMetrics.widthPixels * 0.78f).toInt()
            background = GradientDrawable().apply {
                setColor(when {
                    isMine -> Color.rgb(16, 78, 91)
                    isSystem -> Color.rgb(24, 35, 48)
                    else -> Color.rgb(31, 45, 64)
                })
                cornerRadius = dp(12).toFloat()
            }
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = when { isMine -> Gravity.END; isSystem -> Gravity.CENTER; else -> Gravity.START }
            setPadding(0, dp(3), 0, dp(3))
            addView(bubble)
        }
        liveChatMessages.addView(row)
        while (liveChatMessages.childCount > 500) liveChatMessages.removeViewAt(0)
        liveChatScroll.post { liveChatScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun renderLiveChatRoomTabs() {
        if (!::liveChatRoomTabs.isInitialized) return
        liveChatRoomTabs.removeAllViews()
        if (liveChatJoinedRooms.isEmpty()) {
            liveChatRoomTabs.addView(label("Belum ada room aktif.", 9, muted).apply { setPadding(0, 0, 0, 0) })
            return
        }
        liveChatJoinedRooms.toList().forEach { room ->
            val active = room.equals(liveChatActiveRoom, true)
            val tab = secondaryButton(room) { selectLiveChatRoom(room) }.apply {
                textSize = 11f
                setTextColor(if (active) cyan else white)
                minWidth = dp(72)
            }
            liveChatRoomTabs.addView(tab, LinearLayout.LayoutParams(-2, dp(26)).apply {
                setMargins(dp(2), 0, dp(2), 0)
            })
        }
    }

    private fun selectLiveChatRoom(room: String) {
        liveChatActiveRoom = room
        liveChatCurrentRoom = room
        if (::liveChatRoom.isInitialized) liveChatRoom.setText(room)
        if (::liveChatMessages.isInitialized) {
            liveChatMessages.removeAllViews()
            liveChatRoomHistory[room.lowercase()]?.forEach { appendLiveChatLine(it) }
        }
        renderLiveChatRoomTabs()
    }

    private fun connectLiveChat() {
        val user = liveChatUser.text.toString().trim()
        val pass = liveChatPass.text.toString()
        if (user.isBlank() || pass.isBlank()) { toast("Isi username dan password."); return }
        if (liveChatSocket != null) { toast("Logout dari sesi lama terlebih dahulu."); return }
        liveChatUsername = user
        liveChatStatus.text = "CONNECTING | MENGHUBUNGKAN"
        val req = Request.Builder().url("wss://developer.mig33.id/developer/ws").build()
        liveChatSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onMessage(ws: WebSocket, text: String) {
                if (liveChatSocket !== ws) return
                val m = try { JSONObject(text) } catch (_: Exception) { chatLog(text); return }
                when (m.optString("type")) {
                    "auth.required" -> ws.send(JSONObject().put("type","developer.login").put("username",user).put("password",pass).toString())
                    "session.ready" -> {
                        val data = m.optJSONObject("data")
                        val developer = data?.optJSONObject("developer")
                        val p = developer?.optJSONArray("permissions") ?: JSONArray()
                        liveChatCanSend = (0 until p.length()).any { p.optString(it) == "messaging.send" }
                        liveChatCanLeave = (0 until p.length()).any { p.optString(it) == "rooms.leave" }
                        liveChatCanTransfer = (0 until p.length()).any { p.optString(it) == "wallet.transfer" }
                        val canReadWallet = (0 until p.length()).any { p.optString(it) == "wallet.read" }
                        liveChatConnected = true
                        liveChatStatus.text = if (liveChatCanSend) "ONLINE | SIAP CHAT" else "ONLINE | TANPA IZIN KIRIM"
                        updateLiveChatCredit(m)
                        updateLiveChatContacts(m)
                        if (canReadWallet) {
                            ws.send(JSONObject().put("type", "wallet.balance").toString())
                        } else {
                            chatLog("[SYSTEM] Izin wallet.read tidak tersedia.")
                        }
                        chatLog("[SYSTEM] Login berhasil sebagai $user")
                    }
                    "session.replaced" -> { liveChatConnected=false; liveChatCanSend=false; liveChatStatus.text="SESSION REPLACED" }
                    "wallet.balance.result" -> updateLiveChatCredit(m)
                    "wallet.transfer.result" -> {
                        val data = m.optJSONObject("data") ?: JSONObject()
                        val status = data.optString("status")
                        updateLiveChatCredit(m)
                        if (status.equals("transferred", true)) {
                            chatLog("[SYSTEM] Transfer CR berhasil.")
                            toast("Transfer CR berhasil.")
                        } else {
                            val detail = data.optString("message").ifBlank { status.ifBlank { "Status transfer tidak diketahui." } }
                            chatLog("[ERROR] Transfer gagal: $detail")
                            toast("Transfer gagal: $detail")
                        }
                    }
                    "error" -> {
                        // Tampilkan respons asli server agar penyebab login ditolak terlihat.
                        chatLog("[ERROR] Respons server: $text")
                        liveChatStatus.text = "LOGIN DITOLAK SERVER"
                    }
                    "pong" -> Unit
                    else -> {
                        val data = m.optJSONObject("data") ?: m
                        updateLiveChatCredit(m)
                        updateLiveChatContacts(m)
                        val body = data.optString("message", data.optString("text", ""))
                        val sender = data.optString("username", data.optString("sender", data.optString("from", "")))
                        if (body.isNotBlank()) {
                            val room = data.optString("room", m.optString("room", liveChatActiveRoom))
                            chatLog(if (sender.isNotBlank()) "$sender: $body" else body, room)
                        } else if (m.optString("type").endsWith(".result")) {
                            val status = data.optString("status")
                            if (status.isNotBlank()) chatLog("[SYSTEM] Aksi selesai: " + status)
                        }
                    }
                }
            }
            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (liveChatSocket === ws) { liveChatSocket=null; liveChatConnected=false; liveChatStatus.text="CONNECTION FAILED"; chatLog("[ERROR] "+t.message) }
            }
            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (liveChatSocket === ws) { liveChatSocket=null; liveChatConnected=false; liveChatStatus.text="OFFLINE | LOGOUT" }
            }
        })
    }
    private fun joinLiveChatRoom() {
        val room = liveChatRoom.text.toString().trim()
        if (!liveChatConnected || liveChatSocket == null) { toast("Login Live Chat terlebih dahulu."); return }
        if (room.isBlank()) { toast("Isi nama room."); return }
        if (liveChatSocket?.send(JSONObject().put("type", "room.join").put("room", room).toString()) == true) {
            liveChatJoinedRooms.add(room)
            liveChatRoomHistory.getOrPut(room.lowercase()) { mutableListOf() }
            selectLiveChatRoom(room)
            chatLog("[SYSTEM] Permintaan masuk room $room dikirim.", room)
        } else toast("Gagal mengirim permintaan Join Room.")
    }
    private fun leaveLiveChatRoom() {
        val room = liveChatRoom.text.toString().trim().ifBlank { liveChatActiveRoom }
        if (!liveChatConnected || liveChatSocket == null) { toast("Login Live Chat terlebih dahulu."); return }
        if (room.isBlank()) { toast("Belum ada room untuk ditinggalkan."); return }
        if (!liveChatCanLeave) { toast("Izin rooms.leave tidak tersedia pada sesi ini."); return }
        val packet = JSONObject().put("type", "room.leave").put("room", room)
        if (liveChatSocket?.send(packet.toString()) == true) {
            chatLog("[SYSTEM] Permintaan keluar dari room $room dikirim.", room)
            liveChatJoinedRooms.removeAll { it.equals(room, true) }
            val nextRoom = liveChatJoinedRooms.lastOrNull().orEmpty()
            liveChatActiveRoom = nextRoom
            liveChatCurrentRoom = nextRoom
            if (::liveChatRoom.isInitialized) liveChatRoom.setText(nextRoom)
            if (::liveChatMessages.isInitialized) {
                liveChatMessages.removeAllViews()
                if (nextRoom.isNotBlank()) liveChatRoomHistory[nextRoom.lowercase()]?.forEach { appendLiveChatLine(it) }
            }
            renderLiveChatRoomTabs()
        } else toast("Gagal mengirim permintaan Leave Room.")
    }

    private fun updateLiveChatCredit(message: JSONObject) {
        val data = message.optJSONObject("data") ?: message
        val developer = data.optJSONObject("developer")
        val wallet = data.optJSONObject("wallet") ?: developer?.optJSONObject("wallet")
            ?: data.optJSONObject("result")?.optJSONObject("wallet")
        if (wallet != null) {
            val balanceCr = wallet.optString("balance_cr")
            val labelValue = wallet.optString("label")
            val milli = wallet.optString("balance_milli_cr")
            liveChatCreditValue = when {
                balanceCr.isNotBlank() -> "$balanceCr CR"
                labelValue.isNotBlank() -> labelValue
                milli.isNotBlank() -> milli
                else -> liveChatCreditValue
            }
        }
        if (::liveChatCredit.isInitialized) {
            liveChatCredit.text = if (liveChatCreditValue.isNotBlank())
                "CREDIT (CR): $liveChatCreditValue" else "CREDIT (CR): menunggu data server"
            liveChatCredit.setTextColor(if (liveChatCreditValue.isNotBlank()) green else orange)
        }
    }

    private fun updateLiveChatContacts(message: JSONObject) {
        val data = message.optJSONObject("data") ?: message
        val keys = arrayOf("contacts", "contact_list", "users", "participants", "members")
        for (key in keys) {
            val list = data.optJSONArray(key) ?: continue
            val names = mutableListOf<String>()
            for (i in 0 until list.length()) {
                val item = list.opt(i)
                val name = if (item is JSONObject) item.optString("username", item.optString("nickname", item.optString("name", ""))) else item?.toString().orEmpty()
                if (name.isNotBlank()) names.add(name.trim())
            }
            if (names.isNotEmpty()) runOnUiThread {
                if (::liveChatContacts.isInitialized) {
                    liveChatContacts.removeAllViews()
                    names.distinctBy { it.lowercase() }.take(100).forEach { name ->
                        liveChatContacts.addView(label(name, 12, white))
                    }
                }
            }
            return
        }
    }

    private fun renderLiveChatContacts() {
        if (!::liveChatContacts.isInitialized) return
        liveChatContacts.removeAllViews()
        liveChatContacts.addView(label("Kontak/user akan tampil jika server mengirim datanya.", 11, muted))
    }

    private fun sendLiveChatMessage() {
        val room = liveChatRoom.text.toString().trim().ifBlank { liveChatActiveRoom }
        val msg = liveChatInput.text.toString().trim()
        if (!liveChatConnected || liveChatSocket == null) { toast("Login terlebih dahulu."); return }
        if (!liveChatCanSend) { toast("Izin messaging.send tidak tersedia."); return }
        if (room.isBlank() || msg.isBlank()) { toast("Pilih atau masukkan room terlebih dahulu."); return }
        val packet = JSONObject().put("type", "room.send_message").put("room", room).put("message", msg)
        if (liveChatSocket?.send(packet.toString()) == true) {
            if (liveChatJoinedRooms.none { it.equals(room, true) }) liveChatJoinedRooms.add(room)
            selectLiveChatRoom(room)
            chatLog("[ME] $msg", room)
            liveChatInput.setText("")
        } else toast("Gagal mengirim pesan.")
    }
    private fun showLiveChatTransferDialog() {
        if (!liveChatConnected || liveChatSocket == null) { toast("Login Live Chat terlebih dahulu."); return }
        if (!liveChatCanTransfer) { toast("Izin wallet.transfer tidak tersedia."); return }
        val form = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(4)) }
        val recipientInput = EditText(this).apply { hint = "Username penerima"; setSingleLine(true); setTextColor(Color.BLACK); setHintTextColor(Color.DKGRAY) }
        val amountInput = EditText(this).apply { hint = "Jumlah CR"; setSingleLine(true); setTextColor(Color.BLACK); setHintTextColor(Color.DKGRAY); inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL }
        val pinInput = EditText(this).apply { hint = "PIN wallet"; setSingleLine(true); setTextColor(Color.BLACK); setHintTextColor(Color.DKGRAY); inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD }
        form.addView(label("PENERIMA", 12, cyan, true)); form.addView(recipientInput)
        form.addView(label("JUMLAH CR", 12, cyan, true)); form.addView(amountInput)
        form.addView(label("PIN", 12, cyan, true)); form.addView(pinInput)
        val dialog = AlertDialog.Builder(this).setTitle("TRANSFER CREDIT").setView(form).setNegativeButton("BATAL", null).setPositiveButton("SEND", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val recipient = recipientInput.text.toString().trim()
                val pin = pinInput.text.toString()
                val amountText = amountInput.text.toString().trim().replace(',', '.')
                val milliCr = try { BigDecimal(amountText).movePointRight(3).longValueExact() } catch (_: Exception) { 0L }
                when {
                    recipient.isBlank() -> toast("Isi username penerima.")
                    recipient.equals(liveChatUsername, true) -> toast("Penerima tidak boleh sama dengan pengirim.")
                    milliCr <= 0L -> toast("Jumlah CR tidak valid. Maksimal 3 angka desimal.")
                    pin.isBlank() -> toast("Isi PIN wallet.")
                    liveChatSocket == null || !liveChatConnected -> toast("Koneksi terputus.")
                    else -> {
                        val packet = JSONObject().put("type", "wallet.transfer").put("to_username", recipient).put("amount_milli_cr", milliCr).put("pin", pin).put("idempotency_key", java.util.UUID.randomUUID().toString())
                        if (liveChatSocket?.send(packet.toString()) == true) {
                            chatLog("[SYSTEM] Permintaan transfer dikirim ke " + recipient + ".")
                            dialog.dismiss()
                        } else toast("Permintaan transfer gagal dikirim.")
                    }
                }
            }
        }
        dialog.show()
    }

    private fun disconnectLiveChat() {
        val ws=liveChatSocket; liveChatSocket=null; liveChatConnected=false; liveChatCanSend=false; liveChatCanLeave=false; liveChatCanTransfer=false; liveChatCurrentRoom=""; liveChatActiveRoom=""; liveChatJoinedRooms.clear(); liveChatUsername=""
        if (::liveChatRoomTabs.isInitialized) renderLiveChatRoomTabs()
        ws?.close(1000,"logout")
        if (::liveChatStatus.isInitialized) liveChatStatus.text="OFFLINE | LOGOUT"
        chatLog("[SYSTEM] Logout.")
    }

    override fun onDestroy() {
        accounts.forEach {
            it.manualClose = true
            it.socket?.close(1000, "app closed")
        }

        super.onDestroy()
    }
}
