package com.example.naporta

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.TextView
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

        findViewById<View>(R.id.btnScanQrCode)?.setOnClickListener {
            startActivity(Intent(this, ScanTokenActivity::class.java))
        }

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
            val target = if (!SessionManager.getAdminJwt(this).isNullOrBlank())
                AdminDashboardActivity::class.java
            else
                AdminLoginActivity::class.java
            startActivity(Intent(this, target))
        }
        setupCard(R.id.cardProfile, "Meu perfil", "Informações pessoais", R.drawable.ic_profile) {
            startActivity(Intent(this, GuestProfileActivity::class.java))
        }
        setupCard(R.id.cardSupport, "Dúvidas", "Como usar o app", R.drawable.ic_support) {
            startActivity(Intent(this, HelpActivity::class.java))
        }
    }

    private fun setupCard(
        includeId: Int,
        title: String,
        subtitle: String,
        iconRes: Int,
        onClick: () -> Unit
    ) {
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

                when {
                    response.isSuccessful && guest != null -> {
                        SessionManager.saveGuest(
                            this@MainActivity,
                            guest.token,
                            guest.id,
                            guest.name,
                            guest.room.number,
                            guest.checked_in.orEmpty()
                        )
                        refreshGuestUi()
                    }
                    response.code() == 404 -> {
                        // Checkout feito ou QR inválido: descarta a sessão anterior
                        SessionManager.clearGuest(this@MainActivity)
                        refreshGuestUi()
                        toast("QRCode inválido ou acesso encerrado.")
                    }
                    else -> toast("Erro no servidor (${response.code()}).")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Log.e(TAG, "Falha de rede ao buscar hóspede", e)
                toast("Sem conexão com o servidor.")
            } catch (e: Exception) {
                Log.e(TAG, "Erro inesperado ao buscar hóspede", e)
                toast("Erro inesperado. Tente novamente.")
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

    companion object {
        private const val TAG = "MainActivity"
    }
}