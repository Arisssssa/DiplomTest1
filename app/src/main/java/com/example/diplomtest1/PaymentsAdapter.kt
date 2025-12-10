package com.example.diplomtest1

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.diplomtest1.databinding.ItemPaymentBinding
import com.example.diplomtest1.Payment

class PaymentsAdapter(
    private val payments: MutableList<Payment>,
    private val userRoleId: Int,
    private val onItemClick: (Payment) -> Unit
) : RecyclerView.Adapter<PaymentsAdapter.PaymentViewHolder>() {

    inner class PaymentViewHolder(private val binding: ItemPaymentBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(payment: Payment) {
            binding.tvEmployeeFio.text = payment.employeeFio
            binding.tvPaymentType.text = payment.paymentTypeName
            binding.tvAmount.text = "Сумма: ${payment.amount}"
            binding.tvPaymentDate.text = "Дата: ${payment.paymentDate}"
            binding.tvDescription.text = "Описание: ${payment.description ?: "—"}"

            itemView.setOnClickListener {
                onItemClick(payment)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PaymentViewHolder {
        val binding = ItemPaymentBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return PaymentViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PaymentViewHolder, position: Int) {
        holder.bind(payments[position])
    }

    override fun getItemCount() = payments.size
}