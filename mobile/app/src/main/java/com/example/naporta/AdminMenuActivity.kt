package com.example.naporta

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.naporta.network.CategoryResponse
import com.example.naporta.network.MenuItemRequest
import com.example.naporta.network.MenuItemResponse
import com.example.naporta.network.RetrofitClient
import com.example.naporta.network.fetchAllPages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class AdminMenuActivity : BaseAdminActivity() {

    private lateinit var adapter: MenuItemsAdapter
    private lateinit var txtMenuCount: TextView
    private lateinit var layoutPageButtons: LinearLayout

    private var currentPage = 1
    private var activeCategories: List<CategoryResponse> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_menu)

        txtMenuCount = findViewById(R.id.txtMenuCount)
        layoutPageButtons = findViewById(R.id.layoutPageButtons)

        adapter = MenuItemsAdapter(
            onEdit = { item -> showMenuItemDialog(item) },
            onDelete = { item -> confirmDeleteMenuItem(item) }
        )

        val recycler = findViewById<RecyclerView>(R.id.recyclerMenuItems)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        findViewById<View>(R.id.btnNewItem).setOnClickListener {
            showMenuItemDialog(null)
        }

        loadCategories()
        loadMenuItems(1)
    }

    private fun loadCategories() {
        lifecycleScope.launch {
            try {
                val all = fetchAllPages { page ->
                    RetrofitClient.api.getCategories(
                        SessionManager.adminBearer(this@AdminMenuActivity),
                        page
                    )
                }
                activeCategories = all.filter { it.active }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleAdminException(e)
            }
        }
    }

    private fun loadMenuItems(page: Int) {
        currentPage = page
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.getMenuItems(
                    SessionManager.adminBearer(this@AdminMenuActivity),
                    page
                )
                if (response.isSuccessful) {
                    val body = response.body() ?: return@launch
                    adapter.submitList(body.data)
                    val start = if (body.total == 0) 0 else (body.page - 1) * body.perPage + 1
                    val end = ((body.page - 1) * body.perPage + body.data.size).coerceAtMost(body.total)
                    txtMenuCount.text = if (body.total == 0) "0 itens" else "$start–$end de ${body.total} itens"
                    PaginationBar(layoutPageButtons).render(body.page, body.totalPages) { nextPage ->
                        loadMenuItems(nextPage)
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

    private fun showMenuItemDialog(existing: MenuItemResponse?) {
        if (activeCategories.isEmpty()) {
            toast("Nenhuma categoria ativa encontrada. Cadastre ou ative uma categoria primeiro.")
            loadCategories()
            return
        }

        val view = LayoutInflater.from(this).inflate(R.layout.dialog_create_menu_item, null)
        val etName = view.findViewById<EditText>(R.id.etMenuName)
        val etDesc = view.findViewById<EditText>(R.id.etMenuDesc)
        val etPrice = view.findViewById<EditText>(R.id.etMenuPrice)
        val etImageUrl = view.findViewById<EditText>(R.id.etMenuImageUrl)
        val spinnerCategory = view.findViewById<Spinner>(R.id.spinnerMenuCategory)
        val switchAvailable = view.findViewById<SwitchCompat>(R.id.switchMenuAvailable)

        val categoryLabels = activeCategories.map { it.name.replaceFirstChar { c -> c.uppercase() } }
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, categoryLabels)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerCategory.adapter = spinnerAdapter

        if (existing != null) {
            etName.setText(existing.name)
            etDesc.setText(existing.description.orEmpty())
            etPrice.setText(existing.price)
            etImageUrl.setText(existing.image_url.orEmpty())
            switchAvailable.isChecked = existing.available

            val idx = activeCategories.indexOfFirst {
                (existing.category_id != null && it.id == existing.category_id) ||
                    it.name.equals(existing.category, ignoreCase = true)
            }
            if (idx >= 0) spinnerCategory.setSelection(idx)
        } else {
            switchAvailable.isChecked = true
        }

        val title = if (existing == null) "Novo item" else "Editar item"
        val positiveLabel = if (existing == null) "Cadastrar" else "Salvar"

        val dialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(view)
            .setPositiveButton(positiveLabel, null)
            .setNegativeButton("Cancelar", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = etName.text.toString().trim()
                val desc = etDesc.text.toString().trim()
                val price = etPrice.text.toString().replace(",", ".").toDoubleOrNull()
                val imageUrl = etImageUrl.text.toString().trim()
                val selectedPos = spinnerCategory.selectedItemPosition
                val available = switchAvailable.isChecked

                if (name.isEmpty()) {
                    toast("Informe o nome do item.")
                    return@setOnClickListener
                }
                if (price == null || price <= 0.0) {
                    toast("Informe um preço maior que zero.")
                    return@setOnClickListener
                }
                if (selectedPos < 0 || selectedPos >= activeCategories.size) {
                    toast("Selecione uma categoria.")
                    return@setOnClickListener
                }

                val categoryId = activeCategories[selectedPos].id
                val request = MenuItemRequest(
                    name = name,
                    description = desc,
                    price = price,
                    image_url = imageUrl,
                    category_id = categoryId,
                    available = available
                )

                dialog.dismiss()
                if (existing == null) {
                    createMenuItem(request)
                } else {
                    updateMenuItem(existing.id, request)
                }
            }
        }

        dialog.show()
    }

    private fun createMenuItem(request: MenuItemRequest) {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.createMenuItem(
                    SessionManager.adminBearer(this@AdminMenuActivity),
                    request
                )
                if (response.isSuccessful) {
                    toast("Item criado com sucesso!")
                    loadMenuItems(1)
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

    private fun updateMenuItem(id: String, request: MenuItemRequest) {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.updateMenuItem(
                    id,
                    SessionManager.adminBearer(this@AdminMenuActivity),
                    request
                )
                if (response.isSuccessful) {
                    toast("Item atualizado com sucesso!")
                    loadMenuItems(currentPage)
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

    private fun confirmDeleteMenuItem(item: MenuItemResponse) {
        AlertDialog.Builder(this)
            .setTitle("Excluir item")
            .setMessage("Deseja excluir este item?")
            .setPositiveButton("Excluir") { _, _ ->
                deleteMenuItem(item.id)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun deleteMenuItem(id: String) {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.deleteMenuItem(
                    id,
                    SessionManager.adminBearer(this@AdminMenuActivity)
                )
                when {
                    response.isSuccessful -> {
                        toast("Item excluído.")
                        loadMenuItems(currentPage)
                    }
                    response.code() == 409 -> {
                        val apiMessage = try {
                            val raw = response.errorBody()?.string().orEmpty()
                            org.json.JSONObject(raw).optString("error", "")
                        } catch (_: Exception) {
                            ""
                        }.ifBlank {
                            "Este item já foi pedido e não pode ser excluído. Desative-o em vez de excluir."
                        }
                        AlertDialog.Builder(this@AdminMenuActivity)
                            .setTitle("Não é possível excluir")
                            .setMessage(apiMessage)
                            .setPositiveButton("Entendi", null)
                            .show()
                    }
                    response.code() == 404 -> {
                        toast("Item não encontrado.")
                        loadMenuItems(currentPage)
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
