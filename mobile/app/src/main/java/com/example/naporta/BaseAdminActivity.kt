package com.example.naporta

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.widget.ImageViewCompat
import androidx.drawerlayout.widget.DrawerLayout

open class BaseAdminActivity : AppCompatActivity() {

    private var drawerLayout: DrawerLayout? = null

    override fun setContentView(layoutResID: Int) {
        val baseView = LayoutInflater.from(this).inflate(R.layout.activity_base_admin, null)
        val container = baseView.findViewById<FrameLayout>(R.id.adminContentContainer)
        LayoutInflater.from(this).inflate(layoutResID, container, true)
        super.setContentView(baseView)
        drawerLayout = baseView.findViewById(R.id.drawerLayout)
    }

    override fun onStart() {
        super.onStart()
        setupAdminHeader()
        setupSidebar()
    }

    protected fun handleAdminFailure() {
        SessionManager.clearAdmin(this)
        startActivity(
            Intent(this, AdminLoginActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finishAffinity()
    }

    private fun resolveAdminInfo(): Triple<String, String, String> {
        var name = SessionManager.getAdminName(this).orEmpty().trim()
        var role = SessionManager.getAdminRole(this).orEmpty().trim()

        if (name.isEmpty() || role.isEmpty()) {
            val jwt = SessionManager.getAdminJwt(this)
            if (jwt != null) {
                try {
                    val payload = jwt.split(".")[1]
                    val decoded = String(android.util.Base64.decode(payload, android.util.Base64.URL_SAFE))
                    val json = org.json.JSONObject(decoded)
                    if (name.isEmpty()) name = json.optString("name", "")
                    if (role.isEmpty()) role = json.optString("role", "")
                } catch (_: Exception) {
                }
            }
        }

        val displayName = name.ifEmpty { "Equipe" }
        val displayRole = when (role) {
            "admin" -> "Administrador"
            "employee" -> "Funcionário"
            else -> role.replaceFirstChar { it.uppercase() }.ifEmpty { "Equipe" }
        }
        val initials = displayName.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifEmpty { "?" }

        return Triple(displayName, displayRole, initials)
    }

    private fun setupAdminHeader() {
        val container = findViewById<View>(R.id.adminContentContainer) ?: return
        val header = container.findViewById<View>(R.id.includeHeader) ?: return
        val (displayName, _, _) = resolveAdminInfo()

        header.findViewById<TextView>(R.id.tvAdminName)?.text = displayName

        header.findViewById<View>(R.id.headerLogo)?.setOnClickListener {
            if (this !is AdminDashboardActivity) {
                startActivity(
                    Intent(this, AdminDashboardActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
            }
        }

        header.findViewById<View>(R.id.btnHamburger)?.setOnClickListener {
            drawerLayout?.openDrawer(GravityCompat.START)
        }
    }

    private fun setupSidebar() {
        val drawer = drawerLayout ?: return
        val (displayName, displayRole, initials) = resolveAdminInfo()

        drawer.findViewById<TextView>(R.id.txtSidebarInitials)?.text = initials
        drawer.findViewById<TextView>(R.id.txtSidebarAdminName)?.text = displayName
        drawer.findViewById<TextView>(R.id.txtSidebarAdminRole)?.text = displayRole
        drawer.findViewById<View>(R.id.btnSidebarLogout)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
            handleAdminFailure()
        }

        drawer.findViewById<LinearLayout>(R.id.itemDashboard)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
            if (this !is AdminDashboardActivity) {
                startActivity(Intent(this, AdminDashboardActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
            }
        }
        drawer.findViewById<LinearLayout>(R.id.itemPedidos)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
            if (this !is AdminOrdersActivity) {
                startActivity(Intent(this, AdminOrdersActivity::class.java))
            }
        }
        drawer.findViewById<LinearLayout>(R.id.itemUsuarios)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
            if (this !is AdminUsersActivity) {
                startActivity(Intent(this, AdminUsersActivity::class.java))
            }
        }
        drawer.findViewById<LinearLayout>(R.id.itemHospedes)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
            if (this !is AdminGuestsActivity) {
                startActivity(Intent(this, AdminGuestsActivity::class.java))
            }
        }
        drawer.findViewById<LinearLayout>(R.id.itemCardapio)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
            if (this !is AdminMenuActivity) {
                startActivity(Intent(this, AdminMenuActivity::class.java))
            }
        }
        drawer.findViewById<LinearLayout>(R.id.itemCategorias)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
            if (this !is AdminCategoriesActivity) {
                startActivity(Intent(this, AdminCategoriesActivity::class.java))
            }
        }

        val activeItem = when (this) {
            is AdminDashboardActivity -> R.id.itemDashboard
            is AdminOrdersActivity -> R.id.itemPedidos
            is AdminUsersActivity -> R.id.itemUsuarios
            is AdminGuestsActivity -> R.id.itemHospedes
            is AdminMenuActivity -> R.id.itemCardapio
            is AdminCategoriesActivity -> R.id.itemCategorias
            else -> null
        }
        activeItem?.let { activateSidebarItem(drawer, it) }
    }

    private fun activateSidebarItem(drawer: DrawerLayout, activeId: Int) {
        val blue = Color.parseColor("#2F6BFF")
        val gray = Color.parseColor("#7C8492")
        val textDark = Color.parseColor("#172033")

        val items = listOf(R.id.itemDashboard, R.id.itemPedidos, R.id.itemUsuarios, R.id.itemHospedes, R.id.itemCardapio, R.id.itemCategorias)
        for (id in items) {
            val item = drawer.findViewById<LinearLayout>(id) ?: continue
            val isActive = id == activeId
            val color = if (isActive) blue else gray

            item.setBackgroundResource(if (isActive) R.drawable.bg_menu_item_active else android.R.color.transparent)

            val icon = item.getChildAt(0) as? ImageView
            val label = item.getChildAt(1) as? TextView
            val arrow = item.getChildAt(2) as? ImageView

            icon?.let { ImageViewCompat.setImageTintList(it, ColorStateList.valueOf(color)) }
            label?.apply {
                setTextColor(if (isActive) blue else textDark)
                setTypeface(null, if (isActive) Typeface.BOLD else Typeface.NORMAL)
            }
            arrow?.let { ImageViewCompat.setImageTintList(it, ColorStateList.valueOf(color)) }
        }
    }
}
