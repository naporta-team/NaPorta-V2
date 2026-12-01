package com.example.naporta

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.example.naporta.network.GuestOrderResponse
import com.example.naporta.network.RetrofitClient
import com.example.naporta.network.fetchAllPages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

class OrderDetailActivity : BaseActivity() {

    private var orderId: String = ""
    private var currentOrder: GuestOrderResponse? = null

    private lateinit var txtOrderNumber: TextView
    private lateinit var txtOrderDate: TextView
    private lateinit var layoutStatus: View
    private lateinit var txtStatus: TextView
    private lateinit var btnRetry: TextView
    private lateinit var layoutDetailContent: View
    private lateinit var layoutCancelledBanner: View
    private lateinit var layoutTimeline: View
    private lateinit var layoutOrderItems: LinearLayout
    private lateinit var txtTotalPedido: TextView
    private lateinit var btnCancelarPedido: TextView

    private lateinit var step1Dot: View
    private lateinit var step1LineBottom: View
    private lateinit var step1Title: TextView
    private lateinit var step2LineTop: View
    private lateinit var step2Dot: View
    private lateinit var step2LineBottom: View
    private lateinit var step2Title: TextView
    private lateinit var step3LineTop: View
    private lateinit var step3Dot: View
    private lateinit var step3Title: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_order_detail)

        orderId = intent.getStringExtra("order_id").orEmpty()

        txtOrderNumber = findViewById(R.id.txtOrderNumber)
        txtOrderDate = findViewById(R.id.txtOrderDate)
        layoutStatus = findViewById(R.id.layoutStatus)
        txtStatus = findViewById(R.id.txtStatus)
        btnRetry = findViewById(R.id.btnRetry)
        layoutDetailContent = findViewById(R.id.layoutDetailContent)
        layoutCancelledBanner = findViewById(R.id.layoutCancelledBanner)
        layoutTimeline = findViewById(R.id.layoutTimeline)
        layoutOrderItems = findViewById(R.id.layoutOrderItems)
        txtTotalPedido = findViewById(R.id.txtTotalPedido)
        btnCancelarPedido = findViewById(R.id.btnCancelarPedido)

        step1Dot = findViewById(R.id.step1Dot)
        step1LineBottom = findViewById(R.id.step1LineBottom)
        step1Title = findViewById(R.id.step1Title)
        step2LineTop = findViewById(R.id.step2LineTop)
        step2Dot = findViewById(R.id.step2Dot)
        step2LineBottom = findViewById(R.id.step2LineBottom)
        step2Title = findViewById(R.id.step2Title)
        step3LineTop = findViewById(R.id.step3LineTop)
        step3Dot = findViewById(R.id.step3Dot)
        step3Title = findViewById(R.id.step3Title)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        btnRetry.setOnClickListener { loadOrder() }
        btnCancelarPedido.setOnClickListener { confirmCancel() }

        if (orderId.isNotBlank()) {
            txtOrderNumber.text = OrderFormatters.formatOrderNumber(orderId)
        }

        loadOrder()
    }

    private fun loadOrder() {
        val guestToken = SessionManager.getGuestToken(this)
        val guestId = SessionManager.getGuestId(this)

        if (orderId.isBlank()) {
            showMessage("Pedido não encontrado.", canRetry = false)
            return
        }
        if (guestToken.isNullOrBlank() || guestId.isNullOrBlank()) {
            showMessage("Sessão do hóspede inválida. Leia o QR code novamente.", canRetry = false)
            return
        }

        showMessage("Carregando pedido...", canRetry = false)

        lifecycleScope.launch {
            try {
                val orders = fetchAllPages { page ->
                    RetrofitClient.api.getGuestOrders(guestId, guestToken, page)
                }
                val order = orders.firstOrNull { it.id == orderId }
                if (order == null) {
                    showMessage("Pedido não encontrado.", canRetry = false)
                } else {
                    currentOrder = order
                    bindOrder(order)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                showMessage(
                    "Não foi possível conectar ao serviço para obter o pedido.",
                    canRetry = true
                )
            } catch (e: HttpException) {
                if (e.code() == 401 || e.code() == 403) {
                    SessionManager.clearGuest(this@OrderDetailActivity)
                    showMessage(
                        "Sessão do hóspede inválida. Leia o QR code novamente.",
                        canRetry = false
                    )
                } else {
                    showMessage(apiErrorMessage(e.code()), canRetry = true)
                }
            } catch (e: Exception) {
                showMessage(exceptionMessage(e), canRetry = true)
            }
        }
    }

    private fun bindOrder(order: GuestOrderResponse) {
        layoutStatus.visibility = View.GONE
        layoutDetailContent.visibility = View.VISIBLE

        txtOrderNumber.text = OrderFormatters.formatOrderNumber(order.id)
        txtOrderDate.text = OrderFormatters.formatOrderDate(order.created_at)

        bindTimeline(order.status)
        bindSummary(order)

        btnCancelarPedido.visibility = if (order.status == "pending") View.VISIBLE else View.GONE
    }

    private fun bindTimeline(status: String) {
        if (status == "cancelled") {
            layoutTimeline.visibility = View.GONE
            layoutCancelledBanner.visibility = View.VISIBLE
            return
        }

        layoutCancelledBanner.visibility = View.GONE
        layoutTimeline.visibility = View.VISIBLE

        val step1Active = status == "pending" || status == "preparing" || status == "delivered"
        val step2Active = status == "preparing" || status == "delivered"
        val step3Active = status == "delivered"

        styleStep(step1Dot, step1Title, step1Active)
        styleStep(step2Dot, step2Title, step2Active)
        styleStep(step3Dot, step3Title, step3Active)

        val activeLineColor = Color.parseColor("#22C55E")
        val inactiveLineColor = Color.parseColor("#E6E8EC")

        step1LineBottom.setBackgroundColor(if (step2Active) activeLineColor else inactiveLineColor)
        step2LineTop.setBackgroundColor(if (step2Active) activeLineColor else inactiveLineColor)
        step2LineBottom.setBackgroundColor(if (step3Active) activeLineColor else inactiveLineColor)
        step3LineTop.setBackgroundColor(if (step3Active) activeLineColor else inactiveLineColor)
    }

    private fun styleStep(dot: View, title: TextView, active: Boolean) {
        val color = if (active) Color.parseColor("#22C55E") else Color.parseColor("#D0D5DD")
        dot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
        title.setTextColor(if (active) Color.parseColor("#172033") else Color.parseColor("#737C8C"))
        title.setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun bindSummary(order: GuestOrderResponse) {
        layoutOrderItems.removeAllViews()
        val density = resources.displayMetrics.density

        order.items.forEachIndexed { index, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index > 0) topMargin = (10 * density).toInt()
                }
            }

            val txtItemName = TextView(this).apply {
                text = "${item.quantity}× ${item.menu_item.name}"
                setTextColor(Color.parseColor("#737C8C"))
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
            }

            val lineTotal = (item.price.toDoubleOrNull() ?: 0.0) * item.quantity
            val txtItemPrice = TextView(this).apply {
                text = OrderFormatters.formatMoney(lineTotal)
                setTextColor(Color.parseColor("#172033"))
                textSize = 13f
            }

            row.addView(txtItemName)
            row.addView(txtItemPrice)
            layoutOrderItems.addView(row)
        }

        txtTotalPedido.text = OrderFormatters.formatMoney(OrderFormatters.calculateOrderTotal(order))
    }

    private fun confirmCancel() {
        val order = currentOrder ?: return
        AlertDialog.Builder(this)
            .setMessage("Deseja cancelar este pedido?")
            .setPositiveButton("Sim, cancelar") { _, _ -> performCancel(order) }
            .setNegativeButton("Voltar", null)
            .show()
    }

    private fun performCancel(order: GuestOrderResponse) {
        val guestToken = SessionManager.getGuestToken(this)
        if (guestToken.isNullOrBlank()) {
            SessionManager.clearGuest(this)
            toast("Sessão do hóspede inválida. Leia o QR code novamente.")
            finish()
            return
        }

        btnCancelarPedido.isEnabled = false
        btnCancelarPedido.alpha = 0.6f

        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.cancelOrder(order.id, guestToken)
                when {
                    response.isSuccessful -> {
                        toast("Pedido cancelado.")
                        bindOrder(order.copy(status = "cancelled"))
                        finish()
                    }
                    response.code() == 409 -> {
                        toast("Este pedido não pode mais ser cancelado.")
                        loadOrder()
                    }
                    response.code() == 401 || response.code() == 403 -> {
                        SessionManager.clearGuest(this@OrderDetailActivity)
                        toast("Sessão do hóspede inválida. Leia o QR code novamente.")
                        finish()
                    }
                    else -> toast(apiErrorMessage(response.code()))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(exceptionMessage(e))
            } finally {
                btnCancelarPedido.isEnabled = true
                btnCancelarPedido.alpha = 1f
            }
        }
    }

    private fun showMessage(message: String, canRetry: Boolean) {
        layoutDetailContent.visibility = View.GONE
        layoutStatus.visibility = View.VISIBLE
        txtStatus.text = message
        btnRetry.visibility = if (canRetry) View.VISIBLE else View.GONE
    }
}
