package com.example.naporta

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.naporta.network.CategoryResponse
import com.example.naporta.network.CreateCategoryRequest
import com.example.naporta.network.RetrofitClient
import com.example.naporta.network.UpdateCategoryRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class AdminCategoriesActivity : BaseAdminActivity() {

    private lateinit var adapter: AdminCategoriesAdapter
    private lateinit var txtCategoriesCount: TextView
    private lateinit var layoutPageButtons: LinearLayout

    private var currentPage = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_categories)

        txtCategoriesCount = findViewById(R.id.txtCategoriesCount)
        layoutPageButtons = findViewById(R.id.layoutPageButtons)

        val isAdmin = SessionManager.getAdminRole(this) == "admin"

        adapter = AdminCategoriesAdapter(
            isAdmin = isAdmin,
            onToggleActive = { category -> toggleCategoryActive(category) },
            onEdit = { category -> showCategoryDialog(category) },
            onDelete = { category -> confirmDeleteCategory(category) }
        )

        val recycler = findViewById<RecyclerView>(R.id.recyclerCategories)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        findViewById<View>(R.id.btnNovaCategoria).setOnClickListener {
            showCategoryDialog(null)
        }

        loadCategories(1)
    }

    private fun loadCategories(page: Int) {
        currentPage = page
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.getCategories(
                    SessionManager.adminBearer(this@AdminCategoriesActivity),
                    page
                )
                if (response.isSuccessful) {
                    val body = response.body() ?: return@launch
                    adapter.submitList(body.data, body.page, body.perPage)
                    val start = if (body.total == 0) 0 else (body.page - 1) * body.perPage + 1
                    val end = ((body.page - 1) * body.perPage + body.data.size).coerceAtMost(body.total)
                    txtCategoriesCount.text = if (body.total == 0) "0 categorias" else "$start–$end de ${body.total} categorias"
                    PaginationBar(layoutPageButtons).render(body.page, body.totalPages) { nextPage ->
                        loadCategories(nextPage)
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

    private fun showCategoryDialog(existing: CategoryResponse?) {
        val input = EditText(this).apply {
            hint = "Nome da categoria"
            setText(existing?.name?.replaceFirstChar { it.uppercase() }.orEmpty())
            setPadding(48, 32, 48, 16)
        }

        val title = if (existing == null) "Nova categoria" else "Editar categoria"
        val positiveLabel = if (existing == null) "Cadastrar" else "Salvar"

        val dialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(input)
            .setPositiveButton(positiveLabel, null)
            .setNegativeButton("Cancelar", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = input.text.toString().trim()
                if (name.isEmpty()) {
                    toast("Informe o nome da categoria.")
                    return@setOnClickListener
                }
                dialog.dismiss()
                if (existing == null) {
                    createCategory(name)
                } else {
                    updateCategoryName(existing.id, name)
                }
            }
        }

        dialog.show()
    }

    private fun createCategory(name: String) {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.createCategory(
                    SessionManager.adminBearer(this@AdminCategoriesActivity),
                    CreateCategoryRequest(name)
                )
                when {
                    response.isSuccessful -> {
                        toast("Categoria criada com sucesso!")
                        loadCategories(1)
                    }
                    response.code() == 409 -> toast("Categoria já cadastrada.")
                    else -> handleAdminFailure(response.code())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleAdminException(e)
            }
        }
    }

    private fun updateCategoryName(id: String, name: String) {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.updateCategory(
                    id,
                    SessionManager.adminBearer(this@AdminCategoriesActivity),
                    UpdateCategoryRequest(name = name)
                )
                when {
                    response.isSuccessful -> {
                        toast("Categoria atualizada!")
                        loadCategories(currentPage)
                    }
                    response.code() == 409 -> toast("Categoria já cadastrada.")
                    else -> handleAdminFailure(response.code())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleAdminException(e)
            }
        }
    }

    private fun toggleCategoryActive(category: CategoryResponse) {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.updateCategory(
                    category.id,
                    SessionManager.adminBearer(this@AdminCategoriesActivity),
                    UpdateCategoryRequest(active = !category.active)
                )
                if (response.isSuccessful) {
                    val statusMsg = if (!category.active) "Categoria ativada!" else "Categoria desativada!"
                    toast(statusMsg)
                    loadCategories(currentPage)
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

    private fun confirmDeleteCategory(category: CategoryResponse) {
        AlertDialog.Builder(this)
            .setTitle("Excluir categoria")
            .setMessage("Deseja excluir a categoria \"${category.name.replaceFirstChar { it.uppercase() }}\"?")
            .setPositiveButton("Excluir") { _, _ ->
                deleteCategory(category.id)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun deleteCategory(id: String) {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.deleteCategory(
                    id,
                    SessionManager.adminBearer(this@AdminCategoriesActivity)
                )
                when {
                    response.isSuccessful -> {
                        toast("Categoria excluída com sucesso!")
                        loadCategories(currentPage)
                    }
                    response.code() == 409 -> {
                        toast("Categoria possui itens vinculados. Desative-a em vez de excluir.")
                    }
                    else -> handleAdminFailure(response.code())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleAdminException(e)
            }
        }
    }
}
