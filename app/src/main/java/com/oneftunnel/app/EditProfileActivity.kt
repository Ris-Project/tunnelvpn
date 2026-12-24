package com.oneftunnel.app

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

/** Form tambah/edit profil (programatik). Protokol menentukan field penting. */
class EditProfileActivity : Activity() {

    private lateinit var name: EditText
    private lateinit var host: EditText
    private lateinit var port: EditText
    private lateinit var username: EditText
    private lateinit var password: EditText
    private lateinit var uuid: EditText
    private lateinit var sni: EditText
    private lateinit var payload: EditText
    private lateinit var wsPath: EditText
    private lateinit var protocol: Spinner
    private lateinit var tls: CheckBox

    private var editing: TunnelProfile? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildForm())

        val id = intent.getStringExtra("id")
        if (id != null) {
            editing = ProfileStore.find(this, id)
            editing?.let { fill(it) }
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun label(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 12f
        setTypeface(typeface, Typeface.BOLD)
    }

    private fun field(hint: String, inputType: Int = -1): EditText = EditText(this).apply {
        this.hint = hint
        textSize = 14f
        if (inputType >= 0) this.inputType = inputType
    }

    private fun buildForm(): View {
        val root = ScrollView(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(16))
        }

        box.addView(TextView(this).apply {
            text = "Profil Tunnel"
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
        })

        box.addView(label("Protokol").apply { setPadding(0, dp(12), 0, dp(4)) })
        protocol = Spinner(this).apply {
            adapter = ArrayAdapter(this@EditProfileActivity,
                android.R.layout.simple_spinner_item,
                Protocol.values().map { it.name }).also {
                it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
        }
        box.addView(protocol)

        box.addView(label("Nama profil").apply { setPadding(0, dp(8), 0, dp(4)) })
        name = field("mis. SSH server 1")
        box.addView(name)

        box.addView(label("Host / alamat server").apply { setPadding(0, dp(8), 0, dp(4)) })
        host = field("mis. id1.example.com atau 1.2.3.4")
        box.addView(host)

        box.addView(label("Port").apply { setPadding(0, dp(8), 0, dp(4)) })
        port = field("22", android.text.InputType.TYPE_CLASS_NUMBER)
        box.addView(port)

        box.addView(label("Username (SSH)").apply { setPadding(0, dp(8), 0, dp(4)) })
        username = field("")
        box.addView(username)

        box.addView(label("Password (SSH / Trojan)").apply { setPadding(0, dp(8), 0, dp(4)) })
        password = field("", android.text.InputType.TYPE_CLASS_TEXT or
            android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD)
        box.addView(password)

        box.addView(label("UUID (VMess / VLESS)").apply { setPadding(0, dp(8), 0, dp(4)) })
        uuid = field("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx")
        box.addView(uuid)

        box.addView(label("SNI / Host header (opsional)").apply { setPadding(0, dp(8), 0, dp(4)) })
        sni = field("mis. cdn.example.com")
        box.addView(sni)

        box.addView(label("Payload (opsional)").apply { setPadding(0, dp(8), 0, dp(4)) })
        payload = field("GET / HTTP/1.1 ...")
        box.addView(payload)

        box.addView(label("WebSocket path (kosongkan jika bukan WS)").apply { setPadding(0, dp(8), 0, dp(4)) })
        wsPath = field("mis. /ws")
        box.addView(wsPath)

        tls = CheckBox(this).apply { text = "TLS" }
        box.addView(tls, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })

        val save = Button(this).apply {
            text = "Simpan"
            setOnClickListener { save() }
        }
        box.addView(save, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(12)
        })

        val delete = Button(this).apply {
            text = "Hapus profil"
            setOnClickListener { delete() }
        }
        box.addView(delete, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root.addView(box)
        return root
    }

    private fun fill(p: TunnelProfile) {
        protocol.setSelection(Protocol.values().indexOf(p.protocol).coerceAtLeast(0))
        name.setText(p.name)
        host.setText(p.host)
        port.setText(p.port.toString())
        username.setText(p.username ?: "")
        password.setText(p.password ?: "")
        uuid.setText(p.uuid ?: "")
        sni.setText(p.sni ?: "")
        payload.setText(p.payload ?: "")
        wsPath.setText(p.wsPath ?: "")
        tls.isChecked = p.tls
    }

    private fun save() {
        val n = name.text.toString().trim()
        val h = host.text.toString().trim()
        val pt = port.text.toString().toIntOrNull() ?: 0
        if (n.isEmpty() || h.isEmpty() || pt !in 1..65535) {
            Toast.makeText(this, "Nama, host, dan port (1-65535) wajib diisi", Toast.LENGTH_SHORT).show()
            return
        }
        val proto = Protocol.values()[protocol.selectedItemPosition]
        val p = TunnelProfile(
            id = editing?.id ?: ProfileStore.newId(),
            name = n,
            protocol = proto,
            host = h,
            port = pt,
            username = username.text.toString().trim().ifEmpty { null },
            password = password.text.toString().trim().ifEmpty { null },
            uuid = uuid.text.toString().trim().ifEmpty { null },
            sni = sni.text.toString().trim().ifEmpty { null },
            payload = payload.text.toString().trim().ifEmpty { null },
            wsPath = wsPath.text.toString().trim().ifEmpty { null },
            tls = tls.isChecked
        )
        val list = ProfileStore.load(this)
        val idx = list.indexOfFirst { it.id == p.id }
        if (idx >= 0) list[idx] = p else list.add(p)
        ProfileStore.save(this, list)
        Toast.makeText(this, "Profil tersimpan", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun delete() {
        val e = editing ?: run { finish(); return }
        val list = ProfileStore.load(this).filter { it.id != e.id }.toMutableList()
        ProfileStore.save(this, list)
        Toast.makeText(this, "Profil dihapus", Toast.LENGTH_SHORT).show()
        finish()
    }
}
