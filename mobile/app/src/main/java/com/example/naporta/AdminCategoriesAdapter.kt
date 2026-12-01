package com.example.naporta

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.naporta.network.CategoryResponse

class AdminCategoriesAdapter(
    private val isAdmin: Boolean,
    private val onToggleActive: (CategoryResponse) -> Unit,
    private val onEdit: (CategoryResponse) -> Unit,
    private val onDelete: (CategoryResponse) -> Unit
) : RecyclerView.Adapter<AdminCategoriesAdapter.VH>() {

    private var items: List<CategoryResponse> = emptyList()
    private var startIndex: Int = 1

    fun submitList(list: List<CategoryResponse>, page: Int, perPage: Int) {
        items = list
        startIndex = ((page - 1) * perPage) + 1
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_admin_category, parent, false)
    )

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(items[position], startIndex + position, isAdmin, onToggleActive, onEdit, onDelete)
    }

    override fun getItemCount() = items.size

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        private val txtNumber = view.findViewById<TextView>(R.id.txtCategoryNumber)
        private val txtName = view.findViewById<TextView>(R.id.txtCategoryName)
        private val txtItemCount = view.findViewById<TextView>(R.id.txtCategoryItemCount)
        private val txtBadge = view.findViewById<TextView>(R.id.txtCategoryBadge)
        private val btnEdit = view.findViewById<ImageView>(R.id.btnEditCategory)
        private val btnDelete = view.findViewById<ImageView>(R.id.btnDeleteCategory)

        fun bind(
            item: CategoryResponse,
            displayNumber: Int,
            isAdmin: Boolean,
            onToggleActive: (CategoryResponse) -> Unit,
            onEdit: (CategoryResponse) -> Unit,
            onDelete: (CategoryResponse) -> Unit
        ) {
            txtNumber.text = String.format("#%05d", displayNumber)
            txtName.text = item.name.replaceFirstChar { it.uppercase() }
            txtItemCount.text = if (item.item_count == 1) "1 item" else "${item.item_count} itens"

            if (item.active) {
                txtBadge.text = "Ativa"
                txtBadge.setTextColor(Color.parseColor("#00A859"))
                txtBadge.setBackgroundResource(R.drawable.bg_status_delivered)
            } else {
                txtBadge.text = "Inativa"
                txtBadge.setTextColor(Color.parseColor("#7C8492"))
                txtBadge.setBackgroundResource(R.drawable.bg_chip_inactive)
            }

            txtBadge.setOnClickListener { onToggleActive(item) }
            btnEdit.setOnClickListener { onEdit(item) }

            if (isAdmin) {
                btnDelete.visibility = View.VISIBLE
                btnDelete.setOnClickListener { onDelete(item) }
            } else {
                btnDelete.visibility = View.GONE
            }
        }
    }
}
