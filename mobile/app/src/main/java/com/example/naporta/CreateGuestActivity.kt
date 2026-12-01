package com.example.naporta

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.naporta.network.CreateGuestRequest
import com.example.naporta.network.RetrofitClient
import com.example.naporta.network.RoomResponse
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

class CreateGuestActivity : AppCompatActivity() {

    private val rooms = mutableListOf<RoomResponse>()

    private lateinit var scrollView: ScrollView
    private lateinit var etName: EditText
    private lateinit var spRoom: Spinner
    private lateinit var btnCadastrar: View
    private lateinit var txtBtnCadastrar: TextView
    private lateinit var layoutResult: LinearLayout
    private lateinit var ivQrCode: ImageView
    private lateinit var txtLink: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Sem sessão da equipe, não há o que fazer aqui
        if (SessionManager.getAdminJwt(this) == null) {
            goToLogin()
            return
        }

        setContentView(R.layout.activity_create_guest)

        scrollView = findViewById<ScrollView>(R.id.scrollView)
        etName = findViewById<EditText>(R.id.etGuestName)
        spRoom = findViewById<Spinner>(R.id.spRoom)
        btnCadastrar = findViewById<View>(R.id.btnCadastrarGuest)
        txtBtnCadastrar = findViewById<TextView>(R.id.txtBtnCadastrar)
        layoutResult = findViewById<LinearLayout>(R.id.layoutTokenResult)
        ivQrCode = findViewById<ImageView>(R.id.ivQrCode)
        txtLink = findViewById<TextView>(R.id.txtGuestLink)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        btnCadastrar.setOnClickListener { createGuest() }

        findViewById<View>(R.id.btnCopiarLink).setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("link_hospede", txtLink.text))
            showToast("Link copiado!")
        }

        loadRooms()
    }

    // ---------- Quartos ----------

    private fun loadRooms() {
        btnCadastrar.isEnabled = false
        lifecycleScope.launch {
            try {
                val all = mutableListOf<RoomResponse>()
                var page = 1
                var totalPages = 1

                // Percorre todas as páginas (a API devolve 15 por página)
                do {
                    val response = RetrofitClient.api.getRooms(
                        SessionManager.adminBearer(this@CreateGuestActivity),
                        page
                    )
                    if (response.code() == 401) {
                        handleAuthError()
                        return@launch
                    }
                    val body = response.body()
                    if (!response.isSuccessful || body == null) {
                        showToast("Não foi possível carregar os quartos.")
                        return@launch
                    }
                    all += body.data
                    totalPages = body.totalPages
                    page++
                } while (page <= totalPages)

                rooms.clear()
                rooms += all.sortedBy { it.number }

                val adapter = ArrayAdapter(
                    this@CreateGuestActivity,
                    android.R.layout.simple_spinner_item,
                    rooms.map { "Quarto ${it.number}" }
                )
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                spRoom.adapter = adapter

                btnCadastrar.isEnabled = rooms.isNotEmpty()
                if (rooms.isEmpty()) {
                    showToast("Cadastre um quarto antes de criar hóspedes.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                showToast("Sem conexão com o servidor.")
            }
        }
    }

    // ---------- Cadastro ----------

    private fun createGuest() {
        val name = etName.text.toString().trim()
        val room = rooms.getOrNull(spRoom.selectedItemPosition)

        if (name.isEmpty() || room == null) {
            showToast("Preencha o nome e escolha o quarto.")
            return
        }

        layoutResult.visibility = View.GONE
        setLoading(true)

        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.createGuest(
                    SessionManager.adminBearer(this@CreateGuestActivity),
                    CreateGuestRequest(name, room.id)
                )
                val body = response.body()

                when {
                    response.code() == 401 -> handleAuthError()
                    response.code() == 403 -> showToast("Você não tem permissão para cadastrar hóspedes.")
                    response.isSuccessful && body != null -> showAccess(body.token)
                    else -> showToast("Erro ao cadastrar hóspede.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                showToast("Sem conexão com o servidor.")
            } finally {
                setLoading(false)
            }
        }
    }

    private fun showAccess(token: String) {
        val link = "naporta://guest/$token"
        txtLink.text = link

        runCatching { generateQrCode(link, QR_SIZE) }
            .onSuccess { ivQrCode.setImageBitmap(it) }
            .onFailure { showToast("Não foi possível gerar o QR code.") }

        etName.text.clear()
        layoutResult.visibility = View.VISIBLE
        scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
    }

    private fun setLoading(loading: Boolean) {
        btnCadastrar.isEnabled = !loading && rooms.isNotEmpty()
        btnCadastrar.alpha = if (loading) 0.6f else 1f
        txtBtnCadastrar.text = if (loading) "Aguarde..." else "Cadastrar hóspede"
    }

    // ---------- QR code ----------

    private fun generateQrCode(content: String, size: Int): Bitmap {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    // ---------- Sessão e utilitários ----------

    private fun handleAuthError() {
        SessionManager.clearAdmin(this)
        showToast("Sessão expirada. Faça login novamente.")
        goToLogin()
    }

    private fun goToLogin() {
        startActivity(Intent(this, AdminLoginActivity::class.java))
        finish()
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val QR_SIZE = 640
    }
}