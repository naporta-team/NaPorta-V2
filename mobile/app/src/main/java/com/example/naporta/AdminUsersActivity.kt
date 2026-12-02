package com.example.naporta

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.naporta.network.CreateRoomRequest
import com.example.naporta.network.CreateUserRequest
import com.example.naporta.network.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class AdminUsersActivity : BaseAdminActivity() {

    private lateinit var txtUsersCount: TextView
    private lateinit var layoutPageButtons: LinearLayout
    private lateinit var chipTodos: TextView
    private lateinit var chipAtivos: TextView
    private lateinit var chipInativos: TextView
    private var currentPage = 1
    private var currentQuery: String? = null
    private var currentActive: String? = null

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

        txtUsersCount = findViewById(R.id.txtUsersCount)
        layoutPageButtons = findViewById(R.id.layoutPageButtons)
        chipTodos = findViewById(R.id.chipTodos)
        chipAtivos = findViewById(R.id.chipAtivos)
        chipInativos = findViewById(R.id.chipInativos)

        chipTodos.setOnClickListener { selectActive(null) }
        chipAtivos.setOnClickListener { selectActive("true") }
        chipInativos.setOnClickListener { selectActive("false") }

        findViewById<EditText>(R.id.etSearchUsers).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                currentQuery = s?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                currentPage = 1
                loadUsers(1)
            }
        })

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
        loadUsers(currentPage)
    }

    private fun selectActive(active: String?) {
        if (currentActive == active) return
        currentActive = active
        currentPage = 1
        val chips = listOf(chipTodos to null, chipAtivos to "true", chipInativos to "false")
        for ((chip, value) in chips) {
            val selected = currentActive == value
            chip.setBackgroundResource(if (selected) R.drawable.bg_chip_active_light else R.drawable.bg_chip_inactive)
            chip.setTextColor(Color.parseColor(if (selected) "#2F6BFF" else "#172033"))
        }
        loadUsers(1)
    }

    private fun loadUsers(page: Int = currentPage) {
        currentPage = page
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.getUsers(
                    SessionManager.adminBearer(this@AdminUsersActivity),
                    page,
                    currentQuery,
                    currentActive
                )
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    adapter.submitList(body.data)
                    val start = if (body.total == 0) 0 else (body.page - 1) * body.perPage + 1
                    val end = ((body.page - 1) * body.perPage + body.data.size).coerceAtMost(body.total)
                    txtUsersCount.text = if (body.total == 0) {
                        "0 usuários"
                    } else {
                        "$start–$end de ${body.total} usuários"
                    }
                    PaginationBar(layoutPageButtons).render(body.page, body.totalPages) { nextPage ->
                        loadUsers(nextPage)
                    }
                } else {
                    handleAdminFailure(response.code())
                }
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
                    loadUsers(currentPage)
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