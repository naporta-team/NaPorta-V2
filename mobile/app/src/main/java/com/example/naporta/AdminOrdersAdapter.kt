package com.example.naporta

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.naporta.network.AdminOrderResponse
import com.google.android.material.card.MaterialCardView
import java.util.Locale

class AdminOrdersAdapter(
    private val onClick: (AdminOrderResponse) -> Unit
) : RecyclerView.Adapter<AdminOrdersAdapter.VH>() {

    private var items: List<AdminOrderResponse> = emptyList()

    fun submitList(list: List<AdminOrderResponse>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_admin_order, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val order = items[position]
        holder.txtOrderNumber.text = "#${order.id.takeLast(5).uppercase(Locale.US)}"

        val dateFormatted = OrderFormatters.formatOrderDate(order.created_at)
        holder.txtOrderMeta.text = "$dateFormatted · quarto ${order.guest.room.number}"

        val total = order.items.sumOf { (it.price.toDoubleOrNull() ?: 0.0) * it.quantity }
        holder.txtOrderTotal.text = OrderFormatters.formatMoney(total)

        val (label, bgColor, textColor) = when (order.status) {
            "pending" -> Triple("Pendente", "#FFF4E5", "#B25E00")
            "preparing" -> Triple("Em preparo", "#EBF2FF", "#2F6BFF")
            "delivered" -> Triple("Entregue", "#E6F7EE", "#00A859")
            "cancelled" -> Triple("Cancelado", "#FFECEB", "#D92D20")
            else -> Triple(order.status, "#F2F4F7", "#475467")
        }
        holder.txtOrderStatus.text = label
        holder.txtOrderStatus.setTextColor(Color.parseColor(textColor))
        holder.cardOrderStatus.setCardBackgroundColor(Color.parseColor(bgColor))

        holder.itemView.setOnClickListener { onClick(order) }
    }

    override fun getItemCount(): Int = items.size

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val txtOrderNumber: TextView = v.findViewById(R.id.txtOrderNumber)
        val txtOrderMeta: TextView = v.findViewById(R.id.txtOrderMeta)
        val txtOrderTotal: TextView = v.findViewById(R.id.txtOrderTotal)
        val cardOrderStatus: MaterialCardView = v.findViewById(R.id.cardOrderStatus)
        val txtOrderStatus: TextView = v.findViewById(R.id.txtOrderStatus)
    }
}
