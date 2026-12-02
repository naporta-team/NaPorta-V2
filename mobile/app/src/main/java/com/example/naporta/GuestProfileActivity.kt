package com.example.naporta

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.example.naporta.network.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.IOException

class GuestProfileActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_guest_profile)

        findViewById<View>(R.id.btnScanQrProfile).setOnClickListener {
            startActivity(Intent(this, ScanTokenActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        renderProfile()
    }

    private fun renderProfile() {
        val token = SessionManager.getGuestToken(this)
        val guestId = SessionManager.getGuestId(this)
        val cardNoGuest = findViewById<View>(R.id.cardNoGuest)
        val cardGuestProfile = findViewById<View>(R.id.cardGuestProfile)
        val btnSelfCheckout = findViewById<Button>(R.id.btnSelfCheckout)

        if (token.isNullOrBlank() || guestId.isNullOrBlank()) {
            cardNoGuest.visibility = View.VISIBLE
            cardGuestProfile.visibility = View.GONE
            btnSelfCheckout.visibility = View.GONE
            return
        }

        cardNoGuest.visibility = View.GONE
        cardGuestProfile.visibility = View.VISIBLE
        btnSelfCheckout.visibility = View.VISIBLE

        findViewById<TextView>(R.id.txtProfileName).text = SessionManager.getGuestName(this).orEmpty()
        val room = SessionManager.getRoomNumber(this).orEmpty()
        findViewById<TextView>(R.id.txtProfileRoom).text = if (room.isNotBlank()) "Quarto $room" else ""

        val txtCheckIn = findViewById<TextView>(R.id.txtProfileCheckIn)
        val checkedIn = SessionManager.getGuestCheckedIn(this).orEmpty()
        val formatted = if (checkedIn.isNotBlank()) OrderFormatters.formatDateTime(checkedIn) else ""
        if (formatted.isNotBlank()) {
            txtCheckIn.text = "Check-in em $formatted"
            txtCheckIn.visibility = View.VISIBLE
        } else {
            txtCheckIn.visibility = View.GONE
        }

        btnSelfCheckout.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Realizar check-out")
                .setMessage("Deseja realizar o check-out? Você deixará de ter acesso ao cardápio e aos pedidos deste quarto.")
                .setPositiveButton("Confirmar") { _, _ -> performSelfCheckout(token, guestId, btnSelfCheckout) }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }

    private fun performSelfCheckout(token: String, guestId: String, btnSelfCheckout: Button) {
        btnSelfCheckout.isEnabled = false
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.guestSelfCheckout(token, guestId)
                when {
                    response.isSuccessful -> {
                        SessionManager.clearGuest(this@GuestProfileActivity)
                        Toast.makeText(
                            this@GuestProfileActivity,
                            "Check-out realizado. Obrigado pela estadia!",
                            Toast.LENGTH_LONG
                        ).show()
                        goToMainClearingTask()
                    }
                    response.code() in listOf(401, 403, 404) -> {
                        val raw = response.errorBody()?.string().orEmpty()
                        val msg = runCatching { JSONObject(raw).optString("error") }
                            .getOrNull()
                            ?.takeIf { it.isNotBlank() }
                            ?: "Sessão inválida."
                        SessionManager.clearGuest(this@GuestProfileActivity)
                        Toast.makeText(this@GuestProfileActivity, msg, Toast.LENGTH_SHORT).show()
                        goToMainClearingTask()
                    }
                    else -> {
                        Toast.makeText(this@GuestProfileActivity, "Erro ao realizar check-out.", Toast.LENGTH_SHORT).show()
                        btnSelfCheckout.isEnabled = true
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                Toast.makeText(this@GuestProfileActivity, "Sem conexão com o servidor.", Toast.LENGTH_SHORT).show()
                btnSelfCheckout.isEnabled = true
            } catch (_: Exception) {
                Toast.makeText(this@GuestProfileActivity, "Erro ao realizar check-out.", Toast.LENGTH_SHORT).show()
                btnSelfCheckout.isEnabled = true
            }
        }
    }

    private fun goToMainClearingTask() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finishAffinity()
    }
}
