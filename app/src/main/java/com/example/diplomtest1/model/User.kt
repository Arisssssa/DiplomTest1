package com.example.diplomtest1.model
//класс нужен сильно
data class User(
    val id: Int,
    val login: String,
    val email: String,
    val phone: String,
   // val firstName: String,
  //  val lastName: String,
  //  val middleName: String,
    val roleId: Int
)