package com.example.naporta

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.naporta.network.GuestOrderResponse
import com.google.android.material.card.MaterialCardView

class GuestOrdersAdapter(
    private val onClick: (GuestOrderResponse) -> Unit
) : RecyclerView.Adapter<GuestOrdersAdapter.VH>() {

    private var items: List<GuestOrderResponse> = emptyList()

    fun submitList(list: List<GuestOrderResponse>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_guest_order, parent, false)
    )

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        private val txtNumber = view.findViewById<TextView>(R.id.txtOrderNumber)
        private val txtDate = view.findViewById<TextView>(R.id.txtOrderDate)
        private val txtTotal = view.findViewById<TextView>(R.id.txtOrderTotal)
        private val cardStatus = view.findViewById<MaterialCardView>(R.id.cardOrderStatus)
        private val txtStatus = view.findViewById<TextView>(R.id.txtOrderStatus)

        fun bind(order: GuestOrderResponse) {
            txtNumber.text = OrderFormatters.formatOrderNumber(order.id)
            txtDate.text = OrderFormatters.formatOrderDate(order.created_at)
            txtTotal.text = OrderFormatters.formatMoney(OrderFormatters.calculateOrderTotal(order))
            txtStatus.text = OrderFormatters.statusLabel(order.status)

            applyStatusBadgeStyle(order.status)
            itemView.setOnClickListener { onClick(order) }
        }

        private fun applyStatusBadgeStyle(status: String) {
            val density = itemView.resources.displayMetrics.density
            val stroke1dp = (1 * density).toInt()

            when (status) {
                "pending" -> {
                    cardStatus.setCardBackgroundColor(Color.parseColor("#FFFFFF"))
                    cardStatus.strokeColor = Color.parseColor("#22C55E")
                    cardStatus.strokeWidth = stroke1dp
                    txtStatus.setTextColor(Color.parseColor("#16A34A"))
                }
                "preparing" -> {
                    cardStatus.setCardBackgroundColor(Color.parseColor("#58C987"))
                    cardStatus.strokeWidth = 0
                    txtStatus.setTextColor(Color.parseColor("#FFFFFF"))
                }
                "delivered" -> {
                    cardStatus.setCardBackgroundColor(Color.parseColor("#087A3E"))
                    cardStatus.strokeWidth = 0
                    txtStatus.setTextColor(Color.parseColor("#FFFFFF"))
                }
                "cancelled" -> {
                    cardStatus.setCardBackgroundColor(Color.parseColor("#FEE2E2"))
                    cardStatus.strokeColor = Color.parseColor("#EF4444")
                    cardStatus.strokeWidth = stroke1dp
                    txtStatus.setTextColor(Color.parseColor("#DC2626"))
                }
                else -> {
                    cardStatus.setCardBackgroundColor(Color.parseColor("#F3F4F6"))
                    cardStatus.strokeWidth = 0
                    txtStatus.setTextColor(Color.parseColor("#7C8492"))
                }
            }
        }
    }
}
