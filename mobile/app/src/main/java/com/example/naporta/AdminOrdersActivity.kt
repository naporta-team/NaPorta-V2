package com.example.naporta

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.naporta.network.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

class AdminOrdersActivity : BaseAdminActivity() {

    private var selectedStatus: String? = null
    private var currentPage = 1

    private lateinit var adapter: AdminOrdersAdapter
    private lateinit var pagination: PaginationBar
    private lateinit var recyclerOrders: RecyclerView
    private lateinit var txtCount: TextView
    private lateinit var layoutStatus: View
    private lateinit var txtStatus: TextView
    private lateinit var btnRetry: View

    private lateinit var chips: Map<String?, TextView>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_orders)

        selectedStatus = intent.getStringExtra("status")

        recyclerOrders = findViewById(R.id.recyclerOrders)
        txtCount = findViewById(R.id.txtCount)
        layoutStatus = findViewById(R.id.layoutStatus)
        txtStatus = findViewById(R.id.txtStatus)
        btnRetry = findViewById(R.id.btnRetry)
        pagination = PaginationBar(findViewById(R.id.layoutPageButtons))

        adapter = AdminOrdersAdapter { order ->
            startActivity(
                Intent(this, AdminOrderDetailActivity::class.java)
                    .putExtra("order_id", order.id)
            )
        }
        recyclerOrders.layoutManager = LinearLayoutManager(this)
        recyclerOrders.adapter = adapter

        chips = linkedMapOf(
            null to findViewById(R.id.chipAll),
            "pending" to findViewById(R.id.chipPending),
            "preparing" to findViewById(R.id.chipPreparing),
            "delivered" to findViewById(R.id.chipDelivered),
            "cancelled" to findViewById(R.id.chipCancelled)
        )

        for ((status, chip) in chips) {
            chip.setOnClickListener {
                if (selectedStatus != status) {
                    selectedStatus = status
                    currentPage = 1
                    updateChipStyles()
                    loadOrders()
                }
            }
        }

        btnRetry.setOnClickListener { loadOrders() }
        updateChipStyles()
    }

    override fun onResume() {
        super.onResume()
        loadOrders()
    }

    private fun updateChipStyles() {
        for ((status, chip) in chips) {
            val active = status == selectedStatus
            chip.setBackgroundResource(if (active) R.drawable.bg_chip_active else R.drawable.bg_chip_inactive)
            chip.setTextColor(Color.parseColor(if (active) "#FFFFFF" else "#172033"))
        }
    }

    private fun showLoading() {
        recyclerOrders.visibility = View.GONE
        txtCount.visibility = View.GONE
        layoutStatus.visibility = View.VISIBLE
        txtStatus.text = "Carregando..."
        btnRetry.visibility = View.GONE
        pagination.render(1, 1) {}
    }

    private fun showError(message: String, allowRetry: Boolean) {
        recyclerOrders.visibility = View.GONE
        txtCount.visibility = View.GONE
        layoutStatus.visibility = View.VISIBLE
        txtStatus.text = message
        btnRetry.visibility = if (allowRetry) View.VISIBLE else View.GONE
        pagination.render(1, 1) {}
    }

    private fun loadOrders() {
        val bearer = SessionManager.adminBearer(this)
        showLoading()
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.getAdminOrders(bearer, currentPage, selectedStatus)
                when {
                    response.isSuccessful -> {
                        val body = response.body() ?: return@launch
                        if (body.data.isEmpty()) {
                            showError("Nenhum pedido encontrado.", allowRetry = false)
                            return@launch
                        }

                        layoutStatus.visibility = View.GONE
                        recyclerOrders.visibility = View.VISIBLE
                        txtCount.visibility = View.VISIBLE

                        val start = (body.page - 1) * body.perPage + 1
                        val end = start + body.data.size - 1
                        txtCount.text = "$start–$end de ${body.total} pedidos"

                        adapter.submitList(body.data)
                        pagination.render(body.page, body.totalPages) { page ->
                            currentPage = page
                            loadOrders()
                        }
                    }
                    response.code() == 401 -> handleAdminFailure()
                    else -> showError("Não foi possível conectar ao serviço.", allowRetry = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                showError("Não foi possível conectar ao serviço.", allowRetry = true)
            } catch (_: Exception) {
                showError("Não foi possível conectar ao serviço.", allowRetry = true)
            }
        }
    }
}
