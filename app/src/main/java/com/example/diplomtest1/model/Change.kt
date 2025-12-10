// Change.kt
package com.example.diplomtest1

data class Change(
    val id: Int,
    val employeeId: Int,          // нужно для редактирования
    val objectId: Int,            // нужно для редактирования
    val employeeFullName: String,
    val objectName: String,
    val startDatetime: String,
    val endDatetime: String,
    val status: String,
    val notes: String?,
    val createdAt: String
)