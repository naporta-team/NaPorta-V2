package com.example.naporta

import com.example.naporta.network.GuestOrderResponse
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object OrderFormatters {

    private val ptBr = Locale("pt", "BR")

    fun formatOrderNumber(id: String): String =
        "Pedido #${id.takeLast(5).uppercase(Locale.US)}"

    fun formatMoney(value: Double): String =
        NumberFormat.getCurrencyInstance(ptBr).format(value)

    fun calculateOrderTotal(order: GuestOrderResponse): Double =
        order.items.sumOf { (it.price.toDoubleOrNull() ?: 0.0) * it.quantity }

    fun statusLabel(status: String): String = when (status) {
        "pending" -> "Pedido aceito"
        "preparing" -> "Em preparo"
        "delivered" -> "Entregue"
        "cancelled" -> "Cancelado"
        else -> status
    }

    fun formatOrderDate(createdAt: String): String {
        val date = parseUtcIsoDate(createdAt) ?: return createdAt

        val orderCal = Calendar.getInstance().apply { time = date }
        val today = Calendar.getInstance()
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }

        val timeFmt = SimpleDateFormat("HH:mm", ptBr)
        val fullFmt = SimpleDateFormat("dd/MM, HH:mm", ptBr)

        return when {
            isSameDay(orderCal, today) -> "Hoje, ${timeFmt.format(date)}"
            isSameDay(orderCal, yesterday) -> "Ontem, ${timeFmt.format(date)}"
            else -> fullFmt.format(date)
        }
    }

    fun formatDateTime(iso: String): String {
        val date = parseUtcIsoDate(iso) ?: return ""
        return SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", ptBr).format(date)
    }

    private fun parseUtcIsoDate(value: String): Date? {
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = fmt.parse(value)
                if (parsed != null) return parsed
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}
