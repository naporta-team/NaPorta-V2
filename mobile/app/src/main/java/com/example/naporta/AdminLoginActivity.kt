package com.example.naporta

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.example.naporta.network.LoginRequest
import com.example.naporta.network.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

class AdminLoginActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_login);

        // componentes
        val etEmail = findViewById<EditText>(R.id.etEmail);
        val etPassword = findViewById<EditText>(R.id.etPassword);
        val btnEntrar = findViewById<View>(R.id.btnEntrar);

        // adiciona ação ao botão quando é clicado
        btnEntrar.setOnClickListener {
            val email = etEmail.text.toString().trim(); // remove espaço no começo/final e transoforma em string
            val password = etPassword.text.toString(); // transforma em string

            // verifica se não está vazio (email/password)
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
                        if (response.code() == 403) {
                            val raw = response.errorBody()?.string().orEmpty()
                            val msg = runCatching { org.json.JSONObject(raw).optString("error") }
                                .getOrNull()
                                ?.takeIf { it.isNotBlank() }
                                ?: "Usuário desativado."
                            showToast(msg)
                        } else {
                            showToast("E-mail ou senha inválidos.")
                        }
                    } else if (body.user.role == "member") {
                        // Hóspede comum não entra na área da equipe
                        showToast("Acesso restrito à equipe.")
                    } else {
                        SessionManager.saveAdmin(
                            this@AdminLoginActivity,
                            body.token,
                            body.user.role,
                            body.user.name
                        )
                        showToast("Login realizado com sucesso!")
                        startActivity(
                            Intent(this@AdminLoginActivity, AdminDashboardActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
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

    override fun onStart() {
        super.onStart() // configura footer (btnMenu, btnOrders, btnCarrinho) e header padrão
        // Sobrescreve headerLogo: com sessão admin → Dashboard; sem sessão → MainActivity
        val header = findViewById<android.view.View>(R.id.includeHeader)
        header?.findViewById<android.view.View>(R.id.headerLogo)?.setOnClickListener {
            if (!SessionManager.getAdminJwt(this).isNullOrBlank()) {
                startActivity(
                    Intent(this, AdminDashboardActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
            } else {
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
            }
        }
    }

    // exibe mensagem ao usuário (acionado caso conexão não seja possível com a API)
    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}