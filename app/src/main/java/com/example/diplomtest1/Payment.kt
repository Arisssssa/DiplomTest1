package com.example.diplomtest1

data class Payment(
    val id: Int,
    val employeeId: Int,
    val employeeFio: String, // ← ФИО сотрудника (слово)
    val paymentTypeId: Int,
    val paymentTypeName: String, // ← Название типа платежа (слово)
    val amount: Double,
    val paymentDate: String, // "dd.MM.yyyy"
    val description: String?,
    val createdAt: String? // "dd.MM.yyyy HH:mm"
)