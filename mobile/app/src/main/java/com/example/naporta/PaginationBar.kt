package com.example.naporta

import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

// Barra de paginação no padrão do Figma: « ‹ 1 2 3 4 5 › »
// Reutilizável: qualquer lista paginada pode usar.
class PaginationBar(private val container: LinearLayout) {

    private val density = container.resources.displayMetrics.density
    private val windowSize = 5

    fun render(currentPage: Int, totalPages: Int, onPageSelected: (Int) -> Unit) {
        container.removeAllViews()
        container.visibility = if (totalPages > 1) View.VISIBLE else View.GONE
        if (totalPages <= 1) return

        val canGoBack = currentPage > 1
        val canGoForward = currentPage < totalPages

        container.addView(button("«", enabled = canGoBack) { onPageSelected(1) })
        container.addView(button("‹", enabled = canGoBack) { onPageSelected(currentPage - 1) })

        // Janela de até 5 números centralizada na página atual
        val start = maxOf(1, minOf(currentPage - windowSize / 2, totalPages - windowSize + 1))
        val end = minOf(totalPages, start + windowSize - 1)
        for (page in start..end) {
            val isActive = page == currentPage
            container.addView(
                button(page.toString(), enabled = true, active = isActive) {
                    onPageSelected(page)
                }
            )
        }

        container.addView(button("›", enabled = canGoForward) { onPageSelected(currentPage + 1) })
        container.addView(button("»", enabled = canGoForward) { onPageSelected(totalPages) })
    }

    private fun button(
        label: String,
        enabled: Boolean,
        active: Boolean = false,
        onClick: () -> Unit
    ): TextView =
        TextView(container.context).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = 14f
            setTextColor(if (active) TEXT_ACTIVE else TEXT_NORMAL)
            setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
            setBackgroundResource(
                if (active) R.drawable.bg_page_button_active else R.drawable.bg_page_button
            )
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply {
                setMargins(dp(4), 0, dp(4), 0)
            }
            alpha = if (enabled || active) 1f else 0.35f
            isClickable = enabled && !active
            if (enabled && !active) setOnClickListener { onClick() }
        }

    private fun dp(value: Int): Int = (value * density).toInt()

    companion object {
        private const val TEXT_NORMAL = 0xFF172033.toInt()
        private const val TEXT_ACTIVE = 0xFF2F6BFF.toInt()
    }
}