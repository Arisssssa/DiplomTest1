package com.example.diplomtest1.model
// com.example.diplomtest1.model.Users
data class Users(
    val id: Int,
    val login: String,
    val email: String,
    val phone: String?,
    val roleId: Int,
    val employeeId: Int?,        // ID из БД
    val employeeFio: String?,    // ← НОВОЕ: "Иванов И.И." или null
    val createdAt: String?
)