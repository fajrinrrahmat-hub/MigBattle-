
package id.migbattle.android

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import android.text.InputType
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.SecureRandom
import java.security.MessageDigest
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

    private val alias = "MIGBATTLE_AES_KEY"

    data class Account(
        var username: String = "",
        var password: String = ""
    )

    private val accounts = MutableList(10) { Account() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(22, 18, 43)
        window.navigationBarColor = Color.rgb(22, 18, 43)

        if (prefs.contains("master_hash")) {
            showUnlock()
        } else {
            showSetup()
        }
    }

    private fun derive(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(
            password.toCharArray(), salt, 120000, 256
        )
        return SecretKeyFactory
            .getInstance("PBKDF2WithHmacSHA1")
            .generateSecret(spec).encoded
    }

    private fun showSetup() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(30, 40, 30, 30)
            setBackgroundColor(Color.rgb(15, 13, 30))
        }

        box.addView(label("MIGBATTLE"))
        box.addView(label("Buat password utama"))
        val p1 = edit("Password utama", true)
        val p2 = edit("Ulangi password utama", true)
        box.addView(p1)
        box.addView(p2)

        box.addView(button("BUAT PASSWORD") {
            val a = p1.text.toString()
            val b = p2.text.toString()

            if (a.length < 8) {
                toast("Minimal 8 karakter.")
            } else if (a != b) {
                toast("Password tidak sama.")
            } else {
                val salt = ByteArray(16)
                SecureRandom().nextBytes(salt)
                val hash = derive(a, salt)

                prefs.edit()
                    .putString("master_salt",
                        Base64.encodeToString(salt, Base64.NO_WRAP))
                    .putString("master_hash",
                        Base64.encodeToString(hash, Base64.NO_WRAP))
                    .apply()

                showHome()
            }
        })

        setContentView(box)
    }

    private fun showUnlock() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(30, 40, 30, 30)
            setBackgroundColor(Color.rgb(15, 13, 30))
        }

        box.addView(label("MIGBATTLE"))
        box.addView(label("Masukkan password utama"))

        val input = edit("Password utama", true)
        box.addView(input)

        box.addView(button("BUKA MIGBATTLE") {
            try {
                val salt = Base64.decode(
                    prefs.getString("master_salt", ""),
                    Base64.NO_WRAP
                )
                val saved = Base64.decode(
                    prefs.getString("master_hash", ""),
                    Base64.NO_WRAP
                )
                val entered = derive(input.text.toString(), salt)

                if (MessageDigest.isEqual(saved, entered)) {
                    loadAccounts()
                    showHome()
                } else {
                    toast("Password utama salah.")
                }
            } catch (e: Exception) {
                toast("Gagal membuka penyimpanan.")
            }
        })

        setContentView(box)
    }

    private fun getKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore")
        ks.load(null)

        val existing = ks.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )

        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(
                    KeyProperties.ENCRYPTION_PADDING_NONE
                )
                .setRandomizedEncryptionRequired(true)
                .build()
        )

        return generator.generateKey()
    }

    private fun encrypt(data: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getKey())

        val encrypted = cipher.doFinal(data.toByteArray(Charsets.UTF_8))
        val combined = cipher.iv + encrypted

        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(data: String): String {
        val combined = Base64.decode(data, Base64.NO_WRAP)
        val iv = combined.copyOfRange(0, 12)
        val encrypted = combined.copyOfRange(12, combined.size)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            getKey(),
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
            .putString("accounts", encrypt(array.toString()))
            .apply()
    }

    private fun loadAccounts() {
        try {
            val encrypted = prefs.getString("accounts", null) ?: return
            val array = JSONArray(decrypt(encrypted))

            for (i in 0 until minOf(array.length(), 10)) {
                val item = array.getJSONObject(i)
                accounts[i] = Account(
                    item.optString("username"),
                    item.optString("password")
                )
            }
        } catch (e: Exception) {
            toast("Penyimpanan akun tidak dapat dibaca.")
        }
    }

    private fun showHome() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 25, 22, 25)
            setBackgroundColor(Color.rgb(15, 13, 30))
        }

        page.addView(label("MIGBATTLE"))
        page.addView(label("Multi ID • Maksimal 10 akun"))
        page.addView(label("Penyimpanan akun terenkripsi"))

        for (i in 0 until 10) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(8, 10, 8, 10)
            }

            row.addView(label("ID ${i + 1}"))

            val name = accounts[i].username.ifEmpty {
                "Belum diisi"
            }

            row.addView(label(name))
            row.addView(label("Kredensial lokal • Belum login server"))

            row.addView(button("ATUR AKUN ${i + 1}") {
                editAccount(i)
            })

            page.addView(row)
        }

        page.addView(button("KUNCI MIGBATTLE") {
            accounts.forEach {
                it.password = ""
            }
            showUnlock()
        })

        val scroll = ScrollView(this)
        scroll.addView(page)
        setContentView(scroll)
    }

    private fun editAccount(index: Int) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 10, 20, 5)
        }

        val username = edit("Username Mig33", false)
        val password = edit(
            "Password Mig33 (kosongkan untuk tetap memakai yang lama)",
            true
        )

        username.setText(accounts[index].username)

        box.addView(username)
        box.addView(password)

        AlertDialog.Builder(this)
            .setTitle("Pengaturan ID ${index + 1}")
            .setView(box)
            .setPositiveButton("SIMPAN") { _, _ ->
                val user = username.text.toString().trim()
                val pass = password.text.toString()

                if (user.isEmpty()) {
                    accounts[index] = Account()
                } else if (pass.isNotEmpty()) {
                    accounts[index] = Account(user, pass)
                } else if (accounts[index].password.isEmpty()) {
                    toast("Masukkan password akun.")
                    return@setPositiveButton
                } else {
                    accounts[index].username = user
                }

                try {
                    saveAccounts()
                    showHome()
                    toast("Akun tersimpan secara terenkripsi.")
                } catch (e: Exception) {
                    toast("Gagal menyimpan akun.")
                }
            }
            .setNegativeButton("BATAL", null)
            .show()
    }

    private fun label(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(10, 12, 10, 12)
        }
    }

    private fun edit(hintText: String, secret: Boolean): EditText {
        return EditText(this).apply {
            hint = hintText
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setSingleLine(true)
            if (secret) {
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
        }
    }

    private fun button(
        value: String,
        action: () -> Unit
    ): Button {
        return Button(this).apply {
            text = value
            setOnClickListener { action() }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
