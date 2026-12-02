package com.example.naporta

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.naporta.network.RetrofitClient
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.launch

class ScanTokenActivity : AppCompatActivity() {

    private val qrScannerLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents ?: return@registerForActivityResult
        if (contents.startsWith("naporta://guest/")) {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(contents))
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
            finish()
        } else {
            Toast.makeText(this, "QR code inválido.", Toast.LENGTH_SHORT).show()
        }
    }

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchQrScanner()
        } else {
            Toast.makeText(this, "Permissão de câmera necessária para ler o QR code.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_scan_token)

        findViewById<View>(R.id.headerLogo)?.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }

        findViewById<View>(R.id.btnScanQrCamera).setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                launchQrScanner()
            } else {
                requestCameraPermission.launch(Manifest.permission.CAMERA)
            }
        }

        val etToken = findViewById<EditText>(R.id.etToken)
        val btnConfirm = findViewById<android.view.View>(R.id.btnConfirmToken)
        val btnCancel = findViewById<android.view.View>(R.id.btnCancel)

        btnCancel.setOnClickListener { finish() }

        btnConfirm.setOnClickListener {
            val token = etToken.text.toString().trim()
            if (token.isEmpty()) {
                Toast.makeText(this, "Cole o token do QRCode.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            btnConfirm.isEnabled = false
            lifecycleScope.launch {
                try {
                    val response = RetrofitClient.api.getGuestByToken(token)
                    if (response.isSuccessful) {
                        val guest = response.body()!!
                        SessionManager.saveGuest(this@ScanTokenActivity, guest.token, guest.id, guest.name, guest.room.number, guest.checked_in.orEmpty())
                        startActivity(
                            Intent(this@ScanTokenActivity, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        )
                        finish()
                    } else {
                        Toast.makeText(this@ScanTokenActivity, "Token inválido ou expirado.", Toast.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@ScanTokenActivity, "Sem conexão com o servidor.", Toast.LENGTH_LONG).show()
                } finally {
                    btnConfirm.isEnabled = true
                }
            }
        }
    }

    private fun launchQrScanner() {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setBeepEnabled(false)
            setPrompt("Aponte para o QR code do quarto")
        }
        qrScannerLauncher.launch(options)
    }
}
