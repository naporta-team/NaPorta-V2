package com.example.naporta

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.naporta.network.RetrofitClient
import com.example.naporta.network.fetchAllPages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

class MyOrdersActivity : BaseActivity() {

    private enum class Status { CONTENT, LOADING, MESSAGE, RETRY_ERROR }

    private lateinit var adapter: GuestOrdersAdapter
    private lateinit var recycler: RecyclerView
    private lateinit var txtHistoryLabel: View
    private lateinit var layoutStatus: View
    private lateinit var txtStatus: TextView
    private lateinit var btnRetry: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_my_orders)

        txtHistoryLabel = findViewById(R.id.txtHistoryLabel)
        layoutStatus = findViewById(R.id.layoutStatus)
        txtStatus = findViewById(R.id.txtStatus)
        btnRetry = findViewById(R.id.btnRetry)
        recycler = findViewById(R.id.recyclerOrders)

        adapter = GuestOrdersAdapter { order ->
            startActivity(
                Intent(this, OrderDetailActivity::class.java)
                    .putExtra("order_id", order.id)
            )
        }
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        btnRetry.setOnClickListener { loadOrders() }
        findViewById<View>(R.id.btnVoltarCardapio).setOnClickListener {
            startActivity(Intent(this, MenuActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        loadOrders()
    }

    private fun loadOrders() {
        val guestToken = SessionManager.getGuestToken(this)
        val guestId = SessionManager.getGuestId(this)

        if (guestToken.isNullOrBlank() || guestId.isNullOrBlank()) {
            showStatus(
                Status.MESSAGE,
                "Escaneie o QR code do seu quarto para ver seus pedidos."
            )
            return
        }

        showStatus(Status.LOADING, "Carregando pedidos...")

        lifecycleScope.launch {
            try {
                val orders = fetchAllPages { page ->
                    RetrofitClient.api.getGuestOrders(guestId, guestToken, page)
                }
                if (orders.isEmpty()) {
                    showStatus(Status.MESSAGE, "Você ainda não fez pedidos.")
                } else {
                    adapter.submitList(orders)
                    showStatus(Status.CONTENT)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                showStatus(
                    Status.RETRY_ERROR,
                    "Não foi possível conectar ao serviço para obter os pedidos."
                )
            } catch (e: HttpException) {
                if (e.code() == 401 || e.code() == 403) {
                    SessionManager.clearGuest(this@MyOrdersActivity)
                    showStatus(
                        Status.MESSAGE,
                        "Sessão do hóspede inválida. Leia o QR code novamente."
                    )
                } else {
                    showStatus(Status.RETRY_ERROR, apiErrorMessage(e.code()))
                }
            } catch (e: Exception) {
                showStatus(Status.RETRY_ERROR, exceptionMessage(e))
            }
        }
    }

    private fun showStatus(status: Status, message: String = "") {
        val hasContent = status == Status.CONTENT
        txtHistoryLabel.visibility = if (hasContent) View.VISIBLE else View.GONE
        recycler.visibility = if (hasContent) View.VISIBLE else View.GONE
        layoutStatus.visibility = if (hasContent) View.GONE else View.VISIBLE
        btnRetry.visibility = if (status == Status.RETRY_ERROR) View.VISIBLE else View.GONE
        txtStatus.text = message
    }
}
