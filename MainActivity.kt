package id.migbattle.android

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import android.text.InputType

class MainActivity : Activity() {
    private val accounts = mutableListOf<String>()
    private lateinit var accountList: LinearLayout
    private lateinit var roomInput: EditText
    private lateinit var targetInput: EditText
    private lateinit var logView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(22, 18, 43)
        window.navigationBarColor = Color.rgb(22, 18, 43)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(Color.rgb(15, 13, 30))
        }
        val title = TextView(this).apply {
            text = "MIGBATTLE"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        page.addView(title)
        page.addView(label("Mig33 Reborn • Multi ID (maks. 10 akun)"))
        roomInput = edit("Nama room")
        targetInput = edit("Username target")
        page.addView(roomInput)
        page.addView(targetInput)

        val addButton = button("Tambah akun")
        addButton.setOnClickListener {
            if (accounts.size >= 10) log("Batas maksimal 10 akun.")
            else {
                val field = edit("Nama akun")
                val dialog = android.app.AlertDialog.Builder(this)
                    .setTitle("Tambah akun")
                    .setView(field)
                    .setPositiveButton("Simpan") { _, _ ->
                        val name = field.text.toString().trim()
                        if (name.isNotEmpty()) { accounts.add(name); refreshAccounts(); log("Akun $name ditambahkan.") }
                    }
                    .setNegativeButton("Batal", null).create()
                dialog.show()
            }
        }
        page.addView(addButton)
        page.addView(label("Daftar akun"))
        accountList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(accountList)

        val join = button("Hubungkan ke server")
        join.setOnClickListener { log("Kerangka aplikasi siap. Endpoint dan protokol API resmi harus diverifikasi sebelum koneksi server diaktifkan.") }
        page.addView(join)
        val participants = button("Muat peserta room")
        participants.setOnClickListener { log("Fitur peserta memerlukan API server yang sah dan terverifikasi.") }
        page.addView(participants)
        val kick = button("Kirim vote-kick")
        kick.setOnClickListener {
            android.app.AlertDialog.Builder(this)
                .setTitle("Konfirmasi vote-kick")
                .setMessage("Aksi ini hanya boleh dilakukan jika akun memiliki izin resmi dari server.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Mengerti") { _, _ -> log("Belum dikirim: integrasi endpoint dan izin server belum dikonfirmasi.") }
                .show()
        }
        page.addView(kick)
        page.addView(label("Aktivitas"))
        logView = TextView(this).apply { setTextColor(Color.LTGRAY); textSize = 13f; text = "MigBattle siap dijalankan." }
        page.addView(logView)
        val scroll = ScrollView(this); scroll.addView(page); setContentView(scroll)
    }

    private fun label(s: String) = TextView(this).apply {
        text = s; setTextColor(Color.LTGRAY); textSize = 14f; setPadding(0, 18, 0, 8)
    }
    private fun edit(hintText: String) = EditText(this).apply {
        hint = hintText; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
        inputType = InputType.TYPE_CLASS_TEXT
        setSingleLine(true)
    }
    private fun button(s: String) = Button(this).apply { text = s }
    private fun log(s: String) { logView.append("\n• $s") }
    private fun refreshAccounts() {
        accountList.removeAllViews()
        accounts.forEachIndexed { i, name ->
            val row = TextView(this).apply {
                text = "${i + 1}. $name"; setTextColor(Color.WHITE); textSize = 15f
                setPadding(12, 10, 12, 10)
            }
            accountList.addView(row)
        }
    }
}
