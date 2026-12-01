package com.example.naporta

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.naporta.network.TopMenuItemResponse
import java.text.NumberFormat
import java.util.Locale

class TopItemsAdapter(
    private val onDetails: (TopMenuItemResponse) -> Unit
) : RecyclerView.Adapter<TopItemsAdapter.VH>() {

    private var items: List<TopMenuItemResponse> = emptyList()

    fun submitList(list: List<TopMenuItemResponse>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_menu_top, parent, false)
    )

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        private val img = view.findViewById<ImageView>(R.id.imgTopDish)
        private val txtName = view.findViewById<TextView>(R.id.txtTopDishName)
        private val txtDesc = view.findViewById<TextView>(R.id.txtTopDishDesc)
        private val txtPrice = view.findViewById<TextView>(R.id.txtTopDishPrice)

        fun bind(item: TopMenuItemResponse) {
            txtName.text = item.name
            txtDesc.text = item.description ?: ""
            txtPrice.text = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))
                .format(item.price.toDoubleOrNull() ?: 0.0)

            Glide.with(itemView.context)
                .load(item.image_url)
                .placeholder(R.drawable.img_hamburguer)
                .error(R.drawable.img_hamburguer)
                .centerCrop()
                .into(img)

            itemView.setOnClickListener { onDetails(item) }
        }
    }
}
