package com.example.naporta

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.example.naporta.network.RetrofitClient
import com.example.naporta.network.WeeklyVolumeResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AdminDashboardActivity : BaseAdminActivity() {

    private lateinit var txtGreeting: TextView
    private lateinit var txtPendingOrders: TextView
    private lateinit var txtPreparingOrders: TextView
    private lateinit var txtDeliveredToday: TextView
    private lateinit var txtAvailableMenuItems: TextView
    private lateinit var txtVolumePeriod: TextView
    private lateinit var layoutBarChart: LinearLayout
    private lateinit var layoutStatus: View
    private lateinit var txtStatus: TextView
    private lateinit var btnRetry: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_dashboard)

        txtGreeting           = findViewById(R.id.txtGreeting)
        txtPendingOrders      = findViewById(R.id.txtPendingOrders)
        txtPreparingOrders    = findViewById(R.id.txtPreparingOrders)
        txtDeliveredToday     = findViewById(R.id.txtDeliveredToday)
        txtAvailableMenuItems = findViewById(R.id.txtAvailableMenuItems)
        txtVolumePeriod       = findViewById(R.id.txtVolumePeriod)
        layoutBarChart        = findViewById(R.id.layoutBarChart)
        layoutStatus          = findViewById(R.id.layoutStatus)
        txtStatus             = findViewById(R.id.txtStatus)
        btnRetry              = findViewById(R.id.btnRetry)

        setupGreeting()

        btnRetry.setOnClickListener { loadDashboard() }

        findViewById<View>(R.id.cardPendingOrders).setOnClickListener {
            openOrdersWithFilter("pending")
        }
        findViewById<View>(R.id.cardPreparingOrders).setOnClickListener {
            openOrdersWithFilter("preparing")
        }
        findViewById<View>(R.id.cardDeliveredToday).setOnClickListener {
            openOrdersWithFilter("delivered")
        }
        findViewById<View>(R.id.cardAvailableMenuItems).setOnClickListener {
            startActivity(Intent(this, AdminMenuActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        loadDashboard()
    }

    private fun openOrdersWithFilter(status: String) {
        startActivity(
            Intent(this, AdminOrdersActivity::class.java)
                .putExtra("status", status)
        )
    }

    private fun setupGreeting() {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val saudacao = when {
            hour < 12 -> "Bom dia"
            hour < 18 -> "Boa tarde"
            else      -> "Boa noite"
        }
        txtGreeting.text = "$saudacao — aqui está o resumo da operação."
    }

    private fun showLoading() {
        layoutStatus.visibility = View.VISIBLE
        txtStatus.text = "Carregando..."
        btnRetry.visibility = View.GONE
    }

    private fun showError(message: String, allowRetry: Boolean) {
        layoutStatus.visibility = View.VISIBLE
        txtStatus.text = message
        btnRetry.visibility = if (allowRetry) View.VISIBLE else View.GONE
    }

    private fun loadDashboard() {
        val bearer = SessionManager.adminBearer(this)
        showLoading()
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.api.getDashboard(bearer)
                when {
                    response.isSuccessful -> {
                        val data = response.body() ?: return@launch
                        layoutStatus.visibility = View.GONE
                        txtPendingOrders.text      = data.pendingOrders.toString()
                        txtPreparingOrders.text    = data.preparingOrders.toString()
                        txtDeliveredToday.text     = data.deliveredToday.toString()
                        txtAvailableMenuItems.text = data.availableMenuItems.toString()
                        buildBarChart(data.weeklyVolume)
                    }
                    response.code() == 401 -> handleAdminFailure()
                    response.code() == 403 -> showError("Você não tem permissão para acessar o dashboard.", allowRetry = false)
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

    /**
     * Builds the weekly volume bar chart programmatically inside [layoutBarChart].
     * Chart container height is 160dp; label + marginTop takes ~30dp → max bar height ~120dp.
     * Active day (today) uses #2F6BFF; other days use #A8C1FF.
     * Bars have a minimum height of 4dp.
     */
    private fun buildBarChart(weeklyVolume: List<WeeklyVolumeResponse>) {
        layoutBarChart.removeAllViews()
        updateVolumePeriod(weeklyVolume)
        if (weeklyVolume.isEmpty()) return

        val density = resources.displayMetrics.density
        val maxBarHeightDp = 120
        val minBarHeightDp = 4
        val barWidthDp = 22
        val labelMarginTopDp = 8

        val maxOrders = weeklyVolume.maxOf { it.orders }.coerceAtLeast(1)

        // Determine today's date string (yyyy-MM-dd)
        val cal = Calendar.getInstance()
        val todayStr = "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )

        for (day in weeklyVolume) {
            val isToday = day.date == todayStr
            val barColor = if (isToday) Color.parseColor("#2F6BFF") else Color.parseColor("#A8C1FF")

            val barHeightDp = if (day.orders == 0) minBarHeightDp
            else (maxBarHeightDp * day.orders.toFloat() / maxOrders).toInt()
                .coerceAtLeast(minBarHeightDp)

            // Column wrapper (weight=1)
            val column = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
                )
            }

            // Bar view
            val bar = android.view.View(this).apply {
                val drawable = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadii = floatArrayOf(4f * density, 4f * density, 4f * density, 4f * density, 0f, 0f, 0f, 0f)
                    setColor(barColor)
                }
                background = drawable
                layoutParams = LinearLayout.LayoutParams(
                    (barWidthDp * density).toInt(),
                    (barHeightDp * density).toInt()
                )
            }

            // Day label
            val label = TextView(this).apply {
                text = day.label
                textSize = 11f
                setTextColor(Color.parseColor("#7C8492"))
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                params.topMargin = (labelMarginTopDp * density).toInt()
                layoutParams = params
            }

            column.addView(bar)
            column.addView(label)
            layoutBarChart.addView(column)
        }
    }

    private fun updateVolumePeriod(weeklyVolume: List<WeeklyVolumeResponse>) {
        if (weeklyVolume.size != 7) {
            txtVolumePeriod.visibility = View.GONE
            return
        }
        val inputFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outputFormat = SimpleDateFormat("dd/MM", Locale("pt", "BR"))
        val startDate = runCatching { inputFormat.parse(weeklyVolume[0].date) }.getOrNull()
        val endDate = runCatching { inputFormat.parse(weeklyVolume[6].date) }.getOrNull()
        if (startDate != null && endDate != null) {
            txtVolumePeriod.text = "${outputFormat.format(startDate)} – ${outputFormat.format(endDate)}"
            txtVolumePeriod.visibility = View.VISIBLE
        } else {
            txtVolumePeriod.visibility = View.GONE
        }
    }
}

