package com.example.naporta

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.naporta.network.CreateOrderRequest
import com.example.naporta.network.OrderItemRequest
import com.example.naporta.network.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class CartActivity : BaseActivity() {

    private lateinit var recyclerCart: RecyclerView
    private lateinit var txtSubtotal: TextView
    private lateinit var txtTotal: TextView
    private lateinit var btnCheckout: TextView

    private val adapter = CartAdapter(
        onIncrease = { CartStore.increase(it.productId) },
        onDecrease = { CartStore.decrease(it.productId) },
        onRemove = { CartStore.remove(it.productId) }
    )
    private val cartObserver: (List<CartItem>) -> Unit = { items -> render(items) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cart)

        recyclerCart = findViewById(R.id.recyclerCart)
        txtSubtotal = findViewById(R.id.txtSubtotal)
        txtTotal = findViewById(R.id.txtTotal)
        btnCheckout = findViewById(R.id.btnCheckout)

        recyclerCart.layoutManager = LinearLayoutManager(this)
        recyclerCart.adapter = adapter

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnContinueShopping).setOnClickListener { finish() }

        btnCheckout.setOnClickListener { submitOrder() }
    }

    override fun onStart() {
        super.onStart()
        CartStore.observe(cartObserver)
    }

    override fun onStop() {
        CartStore.removeObserver(cartObserver)
        super.onStop()
    }

    private fun render(items: List<CartItem>) {
        adapter.submitList(items)
        val subtotal = items.sumOf(CartItem::lineTotal)
        txtSubtotal.text = CartAdapter.money(subtotal)
        txtTotal.text = CartAdapter.money(subtotal)
        btnCheckout.isEnabled = items.isNotEmpty()
        btnCheckout.alpha = if (items.isNotEmpty()) 1f else .5f
    }

    private fun submitOrder() {
        val guestId = SessionManager.getGuestId(this)
        val guestToken = SessionManager.getGuestToken(this)

        if (guestId == null || guestToken == null) {
            toast("Identifique-se primeiro. Escaneie o QRCode do seu quarto.")
            startActivity(Intent(this, ScanTokenActivity::class.java))
            return
        }

        val items = CartStore.items
        if (items.isEmpty()) {
            toast("Seu carrinho está vazio.")
            return
        }

        val orderItems = items.map { OrderItemRequest(it.menuItemId, it.quantity) }
        btnCheckout.isEnabled = false

        lifecycleScope.launch {
            try {
                // O token do QR vai no header; a API confere se ele pertence ao guest_id enviado
                val response = RetrofitClient.api.createOrder(
                    guestToken,
                    CreateOrderRequest(guestId, orderItems)
                )

                if (response.isSuccessful) {
                    CartStore.clear()
                    toast("Pedido realizado com sucesso!")
                    finish()
                } else {
                    when (response.code()) {
                        401, 403 -> {
                            // Token inválido ou hóspede já fez checkout
                            SessionManager.clearGuest(this@CartActivity)
                            toast("Seu acesso não está mais ativo. Procure a recepção.")
                        }
                        409 -> toast("Você já tem um pedido em andamento.")
                        else -> toast("Erro ao enviar pedido (${response.code()}).")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(exceptionMessage(e))
            } finally {
                btnCheckout.isEnabled = true
            }
        }
    }
}