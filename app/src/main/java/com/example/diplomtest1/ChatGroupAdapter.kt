package com.example.diplomtest1
//ЭТО ЧАТЫ
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.*

class ChatGroupAdapter(
    private val chatGroups: List<ChatGroup>,
    private val onItemClick: (ChatGroup) -> Unit
) : RecyclerView.Adapter<ChatGroupAdapter.ViewHolder>() {

    private val dateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    inner class ViewHolder(
        itemView: View,
        private val onItemClick: (ChatGroup) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val tvGroupName: TextView = itemView.findViewById(R.id.tvGroupName)
        private val tvLastMessage: TextView = itemView.findViewById(R.id.tvLastMessage)
        private val tvInfo: TextView = itemView.findViewById(R.id.tvInfo)

        init {
            itemView.setOnClickListener {
                val position = bindingAdapterPosition // ИСПОЛЬЗУЙТЕ bindingAdapterPosition вместо adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onItemClick(chatGroups[position])
                }
            }
        }

        fun bind(chatGroup: ChatGroup) {
            tvGroupName.text = chatGroup.name
            tvLastMessage.text = chatGroup.lastMessage?.message ?: "Нет сообщений"

            val membersText = "${chatGroup.memberCount} участников"
            val timeText = chatGroup.lastMessage?.createdAt?.let {
                " • ${dateFormat.format(it)}"
            } ?: ""

            tvInfo.text = membersText + timeText
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_chat_group, parent, false)
        return ViewHolder(view, onItemClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(chatGroups[position])
    }

    override fun getItemCount() = chatGroups.size
}