package com.example.naporta

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.naporta.network.MenuItemResponse
import com.example.naporta.network.RetrofitClient
import com.example.naporta.network.TopMenuItemResponse
import com.example.naporta.network.fetchAllPages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

class MenuActivity : BaseActivity() {

    private enum class Status { CONTENT, LOADING, EMPTY, NO_RESULTS, ERROR }

    private val PAGE_SIZE = 15
    private val ALL = "all"

    // Rótulos em português para as categorias da API
    private val categoryLabels = linkedMapOf(
        "pratos" to "Pratos",
        "bebidas" to "Bebidas",
        "sobremesas" to "Sobremesas"
    )

    private var allItems: List<MenuItemResponse> = emptyList()
    private var filteredItems: List<MenuItemResponse> = emptyList()
    private var topItems: List<TopMenuItemResponse> = emptyList()
    private var currentPage = 1
    private var selectedCategory = ALL
    private var searchQuery = ""
    private var loading = false

    private lateinit var adapter: MenuGuestAdapter
    private lateinit var topAdapter: TopItemsAdapter
    private lateinit var scrollContent: NestedScrollView
    private lateinit var recycler: RecyclerView
    private lateinit var recyclerTop: RecyclerView
    private lateinit var layoutTopSection: View
    private lateinit var layoutSectionHeader: View
    private lateinit var txtSectionTitle: TextView
    private lateinit var pagination: PaginationBar
    private lateinit var txtGreeting: TextView
    private lateinit var txtItemCount: TextView
    private lateinit var txtPageInfo: TextView
    private lateinit var chipGroup: LinearLayout
    private lateinit var scrollChips: View
    private lateinit var layoutPagination: View
    private lateinit var layoutStatus: View
    private lateinit var txtStatus: TextView
    private lateinit var btnRetry: TextView
    private lateinit var btnClearSearch: View

    override fun onResume() {
        super.onResume()
        loadTopMenu()
        loadMenu()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_menu)

        scrollContent = findViewById(R.id.scrollContent)
        layoutTopSection = findViewById(R.id.layoutTopSection)
        layoutSectionHeader = findViewById(R.id.layoutSectionHeader)
        txtSectionTitle = findViewById(R.id.txtSectionTitle)
        txtGreeting = findViewById(R.id.txtGreeting)
        txtItemCount = findViewById(R.id.txtItemCount)
        txtPageInfo = findViewById(R.id.txtPageInfo)
        chipGroup = findViewById(R.id.chipGroup)
        scrollChips = findViewById(R.id.scrollChips)
        layoutPagination = findViewById(R.id.layoutPagination)
        layoutStatus = findViewById(R.id.layoutStatus)
        txtStatus = findViewById(R.id.txtStatus)
        btnRetry = findViewById(R.id.btnRetry)
        btnClearSearch = findViewById(R.id.btnClearSearch)
        pagination = PaginationBar(findViewById(R.id.layoutPageButtons))

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        btnRetry.setOnClickListener {
            loadTopMenu()
            loadMenu()
        }
        txtGreeting.text = greetingText()

        topAdapter = TopItemsAdapter { item ->
            openDishDetails(
                id = item.id,
                name = item.name,
                price = item.price,
                description = item.description ?: "",
                imageUrl = item.image_url ?: "",
                category = item.category
            )
        }
        recyclerTop = findViewById(R.id.recyclerTop)
        recyclerTop.layoutManager = GridLayoutManager(this, 2)
        recyclerTop.adapter = topAdapter

        adapter = MenuGuestAdapter(
            onAdd = { item ->
                CartStore.add(
                    CartItem(
                        productId = item.id.hashCode().toLong(),
                        menuItemId = item.id,
                        name = item.name,
                        price = item.price.toDoubleOrNull() ?: 0.0,
                        imageUrl = item.image_url ?: ""
                    )
                )
                toast("${item.name} adicionado ao carrinho.")
            },
            onDetails = { item ->
                openDishDetails(
                    id = item.id,
                    name = item.name,
                    price = item.price,
                    description = item.description ?: "",
                    imageUrl = item.image_url ?: "",
                    category = item.category
                )
            }
        )

        recycler = findViewById(R.id.recyclerMenu)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        val etSearch = findViewById<EditText>(R.id.etSearch)
        btnClearSearch.setOnClickListener { etSearch.setText("") }
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val raw = s?.toString() ?: ""
                btnClearSearch.setVisible(raw.isNotEmpty())
                searchQuery = raw.trim()
                currentPage = 1
                applyFilters()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        loadTopMenu()
        loadMenu()
    }

    private fun openDishDetails(
        id: String,
        name: String,
        price: String,
        description: String,
        imageUrl: String,
        category: String
    ) {
        val intent = Intent(this, DishDetailsActivity::class.java).apply {
            putExtra("item_id", id)
            putExtra("item_name", name)
            putExtra("item_price", price)
            putExtra("item_description", description)
            putExtra("item_image_url", imageUrl)
            putExtra("item_category", category)
        }
        startActivity(intent)
    }

    // Busca separada do Top Mais Pedidos: se falhar ou vier vazio, oculta a seção sem erro ao hóspede.
    private fun loadTopMenu() {
        lifecycleScope.launch {
            topItems = try {
                val response = RetrofitClient.api.getTopMenu(limit = 2)
                if (response.isSuccessful) response.body()?.take(2) ?: emptyList()
                else emptyList()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            topAdapter.submitList(topItems)
            updateTopSectionVisibility()
        }
    }

    // Cardápio do hóspede é público. fetchAllPages busca todas as páginas da API;
    // a paginação de 15 por tela é local.
    private fun loadMenu() {
        loading = true
        showStatus(Status.LOADING)

        lifecycleScope.launch {
            val errorMessage: String? = try {
                allItems = fetchAllPages { page ->
                    RetrofitClient.api.getMenuGuest(page, null)
                }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                "Não foi possível conectar ao serviço para obter as refeições."
            } catch (e: HttpException) {
                "O serviço respondeu com erro (${e.code()}). Tente novamente."
            } catch (e: Exception) {
                "Encontramos um problema ao carregar as refeições."
            }

            loading = false
            buildCategoryChips()

            if (errorMessage != null) {
                showStatus(Status.ERROR, errorMessage)
            } else {
                applyFilters()
            }
        }
    }

    private fun greetingText(): String {
        val firstName = SessionManager.getGuestName(this)
            ?.trim()
            ?.split(" ")
            ?.firstOrNull()
            .orEmpty()
        return if (firstName.isEmpty()) "" else "Olá, $firstName!"
    }

    private fun buildCategoryChips() {
        val present = allItems.map { it.category }.toSet()
        val known = categoryLabels.keys.filter { it in present }
        val unknown = present.filter { it !in categoryLabels }.sorted()

        chipGroup.removeAllViews()
        (listOf(ALL) + known + unknown).forEach { key ->
            chipGroup.addView(makeChip(key))
        }
    }

    private fun makeChip(key: String): TextView {
        val label = if (key == ALL) "Tudo" else categoryLabels[key] ?: key

        return TextView(this).apply {
            text = label
            tag = key
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(8), dp(16), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(8) }
            setOnClickListener {
                selectedCategory = key
                currentPage = 1
                applyFilters()
            }
        }
    }

    private fun updateChipStyles() {
        for (i in 0 until chipGroup.childCount) {
            val chip = chipGroup.getChildAt(i) as TextView
            val isActive = chip.tag == selectedCategory
            chip.setBackgroundResource(
                if (isActive) R.drawable.bg_menu_chip_active else R.drawable.bg_menu_chip_inactive
            )
            chip.setTextColor(if (isActive) 0xFFFFFFFF.toInt() else 0xFF172033.toInt())
        }
    }

    private fun applyFilters() {
        // Enquanto a API responde, a busca não deve mostrar "nenhum resultado"
        if (loading) return

        if (allItems.isEmpty()) {
            showStatus(Status.EMPTY)
            return
        }

        filteredItems = allItems.filter { item ->
            val matchesCategory = selectedCategory == ALL || item.category == selectedCategory
            val matchesSearch = searchQuery.isEmpty() || item.name.contains(searchQuery, ignoreCase = true)
            matchesCategory && matchesSearch
        }

        updateChipStyles()
        updateSectionTitle()
        txtItemCount.text = "${filteredItems.size} itens"

        if (filteredItems.isEmpty()) {
            showStatus(Status.NO_RESULTS)
            return
        }

        showStatus(Status.CONTENT)
        renderPage()
    }

    private fun updateSectionTitle() {
        if (searchQuery.isNotEmpty()) {
            txtSectionTitle.text = "Resultados para \"$searchQuery\""
            txtSectionTitle.textSize = 13f
            txtSectionTitle.setTypeface(null, Typeface.NORMAL)
            txtSectionTitle.setTextColor(0xFF7C8492.toInt())
        } else {
            txtSectionTitle.text = if (selectedCategory == ALL) {
                "Cardápio"
            } else {
                categoryLabels[selectedCategory] ?: selectedCategory
            }
            txtSectionTitle.textSize = 17f
            txtSectionTitle.setTypeface(null, Typeface.BOLD)
            txtSectionTitle.setTextColor(0xFF172033.toInt())
        }
    }

    private fun updateTopSectionVisibility() {
            val visible = !loading &&
            allItems.isNotEmpty() &&
            topItems.size >= 2 &&
            searchQuery.isEmpty() &&
            selectedCategory == ALL
        layoutTopSection.setVisible(visible)
    }

    private fun renderPage() {
        val total = filteredItems.size
        val pages = totalPages()
        val from = (currentPage - 1) * PAGE_SIZE
        val to = minOf(from + PAGE_SIZE, total)
        val pageItems = if (from < total) filteredItems.subList(from, to) else emptyList()

        adapter.submitList(pageItems)
        recycler.scrollToPosition(0)

        txtPageInfo.text = "${from + 1}–$to de $total itens"

        pagination.render(currentPage, pages) { page ->
            currentPage = page
            renderPage()
            scrollContent.post { scrollContent.smoothScrollTo(0, layoutSectionHeader.top) }
        }
    }

    // Controla o que aparece na tela: lista, mensagem ou botão de tentar de novo
    private fun showStatus(status: Status, message: String = "") {
        val hasItems = status == Status.CONTENT
        val showChips = status == Status.CONTENT || status == Status.NO_RESULTS

        scrollChips.setVisible(showChips)
        layoutSectionHeader.setVisible(showChips)
        recycler.setVisible(hasItems)
        layoutPagination.setVisible(hasItems)
        layoutStatus.setVisible(!hasItems)
        btnRetry.setVisible(status == Status.ERROR)
        updateTopSectionVisibility()

        txtStatus.text = when (status) {
            Status.LOADING -> "Carregando refeições..."
            Status.EMPTY -> "Nenhuma refeição disponível no momento."
            Status.NO_RESULTS -> "Nenhuma refeição encontrada para sua busca."
            Status.ERROR -> message
            Status.CONTENT -> ""
        }
    }

    private fun View.setVisible(visible: Boolean) {
        visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun totalPages(): Int =
        maxOf(1, Math.ceil(filteredItems.size.toDouble() / PAGE_SIZE).toInt())

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
