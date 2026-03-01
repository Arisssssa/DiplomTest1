package com.example.diplomtest1.model
data class Users(
    val id: Int,
    val login: String,
    val email: String,
    val phone: String?,
    val roleId: Int,
    val employeeId: Int?,        // ID из БД
    val employeeFio: String?,    // НОВОЕ
    val createdAt: String?
)