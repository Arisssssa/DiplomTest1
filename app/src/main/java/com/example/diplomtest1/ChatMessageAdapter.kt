package com.example.diplomtest1

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.*

class ChatMessageAdapter(
    private val messages: List<ChatMessage>,
    private val currentUserId: Int
) : RecyclerView.Adapter<ChatMessageAdapter.ViewHolder>() {

    private val dateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvSender: TextView = itemView.findViewById(R.id.tvSender)
        val tvMessage: TextView = itemView.findViewById(R.id.tvMessage)
        val tvTime: TextView = itemView.findViewById(R.id.tvTime)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_message, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val message = messages[position]

        // Отображаем имя отправителя только если это не наше сообщение
        if (message.userId != currentUserId) {
            holder.tvSender.visibility = View.VISIBLE
            holder.tvSender.text = message.userName ?: "Неизвестный"
        } else {
            holder.tvSender.visibility = View.GONE
        }

        holder.tvMessage.text = message.message
        holder.tvTime.text = dateFormat.format(message.createdAt)

        // Разный цвет для своих/чужих сообщений
        if (message.userId == currentUserId) {
            holder.tvMessage.setBackgroundColor(0xFFE3F2FD.toInt())
            holder.tvMessage.layoutParams = (holder.tvMessage.layoutParams as? ViewGroup.MarginLayoutParams)?.apply {
                marginStart = 50
                marginEnd = 0
            }
        } else {
            holder.tvMessage.setBackgroundColor(0xFFF3E5F5.toInt())
            holder.tvMessage.layoutParams = (holder.tvMessage.layoutParams as? ViewGroup.MarginLayoutParams)?.apply {
                marginStart = 0
                marginEnd = 50
            }
        }
    }

    override fun getItemCount() = messages.size
}