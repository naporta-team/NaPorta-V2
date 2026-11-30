package com.example.naporta

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.naporta.network.AdminOrderResponse
import com.example.naporta.network.RetrofitClient
import com.example.naporta.network.UpdateOrderStatusRequest
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale

class AdminOrderDetailActivity : BaseAdminActivity() {

    private val statusOptions = listOf(
        "pending" to "Pendente",
        "preparing" to "Em preparo",
        "delivered" to "Entregue",
        "cancelled" to "Cancelado"
    )

    private var orderId: String = ""
    private var currentStatus: String = ""
    private var updating = false

    private lateinit var txtHeaderOrderNumber: TextView
    private lateinit var txtHeaderOrderDate: TextView
    private lateinit var scrollContent: View
    private lateinit var layoutStatus: View
    private lateinit var txtStatus: TextView
    private lateinit var btnRetry: View
    private lateinit var txtGuestName: TextView
    private lateinit var txtRoomNumber: TextView
    private lateinit var cardOrderStatus: MaterialCardView
    private lateinit var txtOrderStatus: TextView
    private lateinit var layoutItems: LinearLayout
    private lateinit var txtOrderTotal: TextView
    private lateinit var spinnerStatus: Spinner
    private lateinit var btnUpdateStatus: TextView
    private lateinit var btnCancelOrder: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_order_detail)

        orderId = intent.getStringExtra("order_id").orEmpty()
        if (orderId.isEmpty()) {
            finish()
            return
        }

        txtHeaderOrderNumber = findViewById(R.id.txtHeaderOrderNumber)
        txtHeaderOrderDate = findViewById(R.id.txtHeaderOrderDate)
        scrollContent = findViewById(R.id.scrollContent)
        layoutStatus = findViewById(R.id.layoutStatus)
        txtStatus = findViewById(R.id.txtStatus)
        btnRetry = findViewById(R.id.btnRetry)
        txtGuestName = findViewById(R.id.txtGuestName)
        txtRoomNumber = findViewById(R.id.txtRoomNumber)
        cardOrderStatus = findViewById(R.id.cardOrderStatus)
        txtOrderStatus = findViewById(R.id.txtOrderStatus)
        layoutItems = findViewById(R.id.layoutItems)
        txtOrderTotal = findViewById(R.id.txtOrderTotal)
        spinnerStatus = findViewById(R.id.spinnerStatus)
        btnUpdateStatus = findViewById(R.id.btnUpdateStatus)
        btnCancelOrder = findViewById(R.id.btnCancelOrder)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        btnRetry.setOnClickListener { loadOrder() }

        val labels = statusOptions.map { it.second }
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerStatus.adapter = spinnerAdapter
        spinnerStatus.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                updateButtonState()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        btnUpdateStatus.setOnClickListener {
            val chosen = statusOptions.getOrNull(spinnerStatus.selectedItemPosition)?.first ?: return@setOnClickListener
            if (chosen == currentStatus || updating) return@setOnClickListener
            sendStatusUpdate(chosen)
        }

        btnCancelOrder.setOnClickListener {
            if (updating) return@setOnClickListener
            AlertDialog.Builder(this)
                .setTitle("Cancelar pedido")
                .setMessage("Deseja cancelar este pedido?")
                .setNegativeButton("Não", null)
                .setPositiveButton("Sim, cancelar") { _, _ ->
                    sendStatusUpdate("cancelled")
                }
                .show()
        }

        loadOrder()
    }

    private fun updateButtonState() {
        val chosen = statusOptions.getOrNull(spinnerStatus.selectedItemPosition)?.first
        val enabled = !updating && chosen != null && chosen != currentStatus
        btnUpdateStatus.isEnabled = enabled
        btnUpdateStatus.alpha = if (enabled) 1f else 0.45f
    }

    private fun showLoading() {
        scrollContent.visibility = View.GONE
        layoutStatus.visibility = View.VISIBLE
        txtStatus.text = "Carregando..."
        btnRetry.visibility = View.GONE
    }

    private fun showError(message: String, allowRetry: Boolean) {
        scrollContent.visibility = View.GONE
        layoutStatus.visibility = View.VISIBLE
        txtStatus.text = message
        btnRetry.visibility = if (allowRetry) View.VISIBLE else View.GONE
    }

    private fun loadOrder() {
        val bearer = SessionManager.adminBearer(this)
        showLoading()
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.getAdminOrderDetail(orderId, bearer)
                when {
                    response.isSuccessful -> {
                        val order = response.body() ?: return@launch
                        bindOrder(order)
                    }
                    response.code() == 401 -> handleAdminFailure()
                    response.code() == 404 -> showError("Pedido não encontrado.", allowRetry = false)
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

    private fun bindOrder(order: AdminOrderResponse) {
        layoutStatus.visibility = View.GONE
        scrollContent.visibility = View.VISIBLE

        txtHeaderOrderNumber.text = "Pedido #${order.id.takeLast(5).uppercase(Locale.US)}"
        txtHeaderOrderDate.text = OrderFormatters.formatOrderDate(order.created_at)

        txtGuestName.text = order.guest.name
        txtRoomNumber.text = order.guest.room.number

        currentStatus = order.status
        val (label, bgColor, textColor) = when (order.status) {
            "pending" -> Triple("Pendente", "#FFF4E5", "#B25E00")
            "preparing" -> Triple("Em preparo", "#EBF2FF", "#2F6BFF")
            "delivered" -> Triple("Entregue", "#E6F7EE", "#00A859")
            "cancelled" -> Triple("Cancelado", "#FFECEB", "#D92D20")
            else -> Triple(order.status, "#F2F4F7", "#475467")
        }
        txtOrderStatus.text = label
        txtOrderStatus.setTextColor(Color.parseColor(textColor))
        cardOrderStatus.setCardBackgroundColor(Color.parseColor(bgColor))

        val idx = statusOptions.indexOfFirst { it.first == order.status }.coerceAtLeast(0)
        spinnerStatus.setSelection(idx)
        btnCancelOrder.visibility = if (order.status == "cancelled") View.GONE else View.VISIBLE
        updateButtonState()

        layoutItems.removeAllViews()
        var total = 0.0
        val inflater = LayoutInflater.from(this)
        for (item in order.items) {
            val row = inflater.inflate(R.layout.item_admin_order_detail, layoutItems, false)
            val img = row.findViewById<ImageView>(R.id.imgItem)
            val name = row.findViewById<TextView>(R.id.txtItemName)
            val cat = row.findViewById<TextView>(R.id.txtItemCategory)
            val qty = row.findViewById<TextView>(R.id.txtItemQty)
            val lineTotalTv = row.findViewById<TextView>(R.id.txtItemTotal)

            val url = item.menu_item.image_url
            if (!url.isNullOrBlank()) {
                Glide.with(this)
                    .load(url)
                    .placeholder(R.drawable.ic_cutlery)
                    .error(R.drawable.ic_cutlery)
                    .into(img)
            } else {
                img.setImageResource(R.drawable.ic_cutlery)
            }

            name.text = item.menu_item.name
            cat.text = item.menu_item.category.replaceFirstChar { it.uppercase() }
            qty.text = "${item.quantity}x"

            val lineTotal = (item.price.toDoubleOrNull() ?: 0.0) * item.quantity
            total += lineTotal
            lineTotalTv.text = OrderFormatters.formatMoney(lineTotal)

            layoutItems.addView(row)
        }
        txtOrderTotal.text = OrderFormatters.formatMoney(total)
    }

    private fun sendStatusUpdate(newStatus: String) {
        val bearer = SessionManager.adminBearer(this)
        updating = true
        updateButtonState()
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.updateOrderStatus(
                    orderId,
                    bearer,
                    UpdateOrderStatusRequest(newStatus)
                )
                when {
                    response.isSuccessful -> {
                        Toast.makeText(this@AdminOrderDetailActivity, "Status atualizado.", Toast.LENGTH_SHORT).show()
                        loadOrder()
                    }
                    response.code() == 401 -> handleAdminFailure()
                    else -> {
                        Toast.makeText(this@AdminOrderDetailActivity, "Erro ao atualizar status.", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                Toast.makeText(this@AdminOrderDetailActivity, "Não foi possível conectar ao serviço.", Toast.LENGTH_SHORT).show()
            } finally {
                updating = false
                updateButtonState()
            }
        }
    }
}
