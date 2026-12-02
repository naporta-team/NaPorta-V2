package com.example.naporta

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.naporta.network.CreateRoomRequest
import com.example.naporta.network.CreateUserRequest
import com.example.naporta.network.RetrofitClient
import com.example.naporta.network.fetchAllPages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class AdminUsersActivity : BaseAdminActivity() {

    private val adapter = UsersAdapter { user ->
        startActivity(
            Intent(this, AdminUserDetailActivity::class.java).apply {
                putExtra(AdminUserDetailActivity.EXTRA_USER_ID, user.id)
                putExtra(AdminUserDetailActivity.EXTRA_USER_NAME, user.name)
                putExtra(AdminUserDetailActivity.EXTRA_USER_EMAIL, user.email)
                putExtra(AdminUserDetailActivity.EXTRA_USER_ROLE, user.role)
                putExtra(AdminUserDetailActivity.EXTRA_USER_ACTIVE, user.active)
            }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_users)

        val recycler = findViewById<RecyclerView>(R.id.recyclerUsers)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        findViewById<View>(R.id.btnNovoUsuario).setOnClickListener {
            showCreateUserDialog()
        }

        findViewById<View>(R.id.btnNovoQuarto)?.setOnClickListener {
            showCreateRoomDialog()
        }

        findViewById<View>(R.id.btnNovoHospede)?.setOnClickListener {
            startActivity(Intent(this, CreateGuestActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        loadUsers()
    }

    private fun loadUsers() {
        lifecycleScope.launch {
            try {
                val users = fetchAllPages { page ->
                    RetrofitClient.api.getUsers(
                        SessionManager.adminBearer(this@AdminUsersActivity),
                        page,
                        null // aqui entraria o texto da busca, se houver campo
                    )
                }
                adapter.submitList(users)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleAdminException(e)
            }
        }
    }

    // ---------- Usuários ----------

    private fun showCreateUserDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_create_user, null)
        AlertDialog.Builder(this)
            .setTitle("Novo usuário")
            .setView(view)
            .setPositiveButton("Cadastrar") { _, _ ->
                val name = view.findViewById<EditText>(R.id.etDialogName).text.toString().trim()
                val email = view.findViewById<EditText>(R.id.etDialogEmail).text.toString().trim()
                val password = view.findViewById<EditText>(R.id.etDialogPassword).text.toString()

                if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {
                    toast("Preencha todos os campos.")
                    return@setPositiveButton
                }
                createUser(name, email, password)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun createUser(name: String, email: String, password: String) {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.createUser(
                    SessionManager.adminBearer(this@AdminUsersActivity),
                    CreateUserRequest(name, email, password)
                )
                if (response.isSuccessful) {
                    toast("Usuário criado!")
                    loadUsers()
                } else {
                    handleAdminFailure(
                        response.code(),
                        if (response.code() == 409) "E-mail já cadastrado." else null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleAdminException(e)
            }
        }
    }

    // ---------- Quartos ----------

    private fun showCreateRoomDialog() {
        val et = EditText(this).apply {
            hint = "Número do quarto (ex: 101)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setPadding(48, 32, 48, 32)
        }
        AlertDialog.Builder(this)
            .setTitle("Novo quarto")
            .setView(et)
            .setPositiveButton("Cadastrar") { _, _ ->
                val number = et.text.toString().trim()
                if (number.isEmpty()) return@setPositiveButton
                createRoom(number)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun createRoom(number: String) {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.createRoom(
                    SessionManager.adminBearer(this@AdminUsersActivity),
                    CreateRoomRequest(number)
                )
                if (response.isSuccessful) {
                    toast("Quarto ${response.body()?.number ?: number} criado!")
                } else {
                    handleAdminFailure(
                        response.code(),
                        if (response.code() == 409) "Quarto já cadastrado." else null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleAdminException(e)
            }
        }
    }
}