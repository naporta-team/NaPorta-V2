package com.example.naporta

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.naporta.network.UserResponse

class UsersAdapter(
    private val onClick: (UserResponse) -> Unit = {}
) : RecyclerView.Adapter<UsersAdapter.VH>() {

    private var items: List<UserResponse> = emptyList()

    fun submitList(list: List<UserResponse>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_user, parent, false)
    )

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position], onClick)
    override fun getItemCount() = items.size

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        private val txtName = view.findViewById<TextView>(R.id.txtItemUserName)
        private val txtEmail = view.findViewById<TextView>(R.id.txtItemUserEmail)
        private val txtRole = view.findViewById<TextView>(R.id.txtItemUserRole)
        private val txtStatus = view.findViewById<TextView>(R.id.txtItemUserStatus)

        fun bind(user: UserResponse, onClick: (UserResponse) -> Unit) {
            txtName.text = user.name
            txtEmail.text = user.email
            txtRole.text = user.role.replaceFirstChar { it.uppercase() }
            if (user.active) {
                txtStatus.text = "Ativo"
                txtStatus.setTextColor(Color.parseColor("#16A34A"))
                txtStatus.setBackgroundColor(Color.parseColor("#DCFCE7"))
            } else {
                txtStatus.text = "Inativo"
                txtStatus.setTextColor(Color.parseColor("#6B7280"))
                txtStatus.setBackgroundColor(Color.parseColor("#F3F4F6"))
            }
            itemView.setOnClickListener { onClick(user) }
        }
    }
}
