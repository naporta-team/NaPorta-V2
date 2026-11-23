package com.example.naporta

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.example.naporta.network.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

class MainActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        setupCards()

        val deepLinkToken = intent?.data?.lastPathSegment
        if (!deepLinkToken.isNullOrBlank()) {
            fetchAndSaveGuest(deepLinkToken)
        } else {
            refreshGuestUi()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshGuestUi()
    }

    private fun setupCards() {
        findViewById<View>(R.id.cardMenu)?.setOnClickListener {
            startActivity(Intent(this, MenuActivity::class.java))
        }

        setupCard(R.id.cardOrders, "Meus pedidos", "Acompanhe seu histórico", R.drawable.ic_receipt) {
            startActivity(Intent(this, MyOrdersActivity::class.java))
        }
        setupCard(R.id.cardAdmin, "Área admin", "Acesso restrito", R.drawable.ic_shield) {
            startActivity(Intent(this, AdminLoginActivity::class.java))
        }
        setupCard(R.id.cardProfile, "Meu perfil", "Informações pessoais", R.drawable.ic_profile) {
            startActivity(Intent(this, GuestProfileActivity::class.java))
        }
        setupCard(R.id.cardSupport, "Suporte", "Fale com a recepção", R.drawable.ic_support) { }

        findViewById<View>(R.id.btnScanQrCode)?.setOnClickListener {
            startActivity(Intent(this, ScanTokenActivity::class.java))
        }
    }

    private fun setupCard(includeId: Int, title: String, subtitle: String, iconRes: Int, onClick: () -> Unit) {
        val card = findViewById<View>(includeId) ?: run {
            Log.w(TAG, "Card não encontrado: id $includeId")
            return
        }
        card.findViewById<TextView>(R.id.cardTitle)?.text = title
        card.findViewById<TextView>(R.id.cardSubtitle)?.text = subtitle
        card.findViewById<ImageView>(R.id.cardIcon)?.setImageResource(iconRes)
        card.setOnClickListener { onClick() }
    }

    private fun refreshGuestUi() {
        val token = SessionManager.getGuestToken(this)
        if (token != null) {
            applyGuestToUi(
                name = SessionManager.getGuestName(this) ?: "",
                room = SessionManager.getRoomNumber(this) ?: ""
            )
        } else {
            applyGuestToUi(name = "", room = "")
        }
    }

    private fun fetchAndSaveGuest(token: String) {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.getGuestByToken(token)
                val guest = response.body()

                if (response.isSuccessful && guest != null) {
                    SessionManager.saveGuest(
                        this@MainActivity,
                        guest.token,
                        guest.id,
                        guest.name,
                        guest.room.number
                    )
                    applyGuestToUi(guest.name, guest.room.number)
                } else {
                    // Hóspede inativo ou QR inválido: descarta sessão antiga
                    // SessionManager.clear(this@MainActivity) // crie se não existir
                    refreshGuestUi()
                    showToast("QRCode inválido ou expirado.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Log.e(TAG, "Falha de rede ao buscar hóspede", e)
                showToast("Sem conexão com o servidor.")
            } catch (e: Exception) {
                Log.e(TAG, "Erro inesperado ao buscar hóspede", e)
                showToast("Erro inesperado. Tente novamente.")
            }
        }
    }

    private fun applyGuestToUi(name: String, room: String) {
        findViewById<TextView>(R.id.txtGuestName)?.text = name
        findViewById<TextView>(R.id.txtRoomNumber)?.text =
            if (room.isNotEmpty()) "Quarto $room" else ""
        findViewById<View>(R.id.includeHeader)
            ?.findViewById<TextView>(R.id.tvHeaderRoomNumber)
            ?.text = room
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        private const val TAG = "MainActivity"
    }
}