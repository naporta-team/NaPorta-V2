package com.example.naporta

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.naporta.network.LoginRequest
import com.example.naporta.network.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

class AdminLoginActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_login)

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnEntrar = findViewById<View>(R.id.btnEntrar)

        btnEntrar.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString()

            if (email.isEmpty() || password.isEmpty()) {
                showToast("Preencha e-mail e senha.")
                return@setOnClickListener
            }

            btnEntrar.isEnabled = false
            lifecycleScope.launch {
                try {
                    val response = RetrofitClient.api.login(LoginRequest(email, password))
                    val body = response.body()

                    if (!response.isSuccessful || body == null) {
                        showToast("E-mail ou senha inválidos.")
                    } else if (body.user.role == "member") {
                        // Hóspede comum não entra na área da equipe
                        showToast("Acesso restrito à equipe.")
                    } else {
                        SessionManager.saveAdmin(
                            this@AdminLoginActivity,
                            body.token,
                            body.user.role
                        )
                        showToast("Login realizado com sucesso!")
                        startActivity(
                            Intent(this@AdminLoginActivity, AdminDashboardActivity::class.java)
                        )
                        finish()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    showToast("Sem conexão com o servidor.")
                } finally {
                    btnEntrar.isEnabled = true
                }
            }
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}