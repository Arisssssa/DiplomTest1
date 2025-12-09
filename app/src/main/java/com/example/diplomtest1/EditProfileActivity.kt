package com.example.diplomtest1
// РЕДАКТИРОВАНИЕ МОЕГО ПРОФИЛЯ БАЗОВО

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class EditProfileActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_profile)

        // Получаем данные из ProfileActivity
        val userId = intent.getIntExtra("user_id", 0)
        val employeeId = intent.getIntExtra("employee_id", 0) // ← НОВОЕ!
        val currentLogin = intent.getStringExtra("login") ?: ""
        val currentEmail = intent.getStringExtra("email") ?: ""
        val currentPhone = intent.getStringExtra("phone") ?: ""
        val currentFirstName = intent.getStringExtra("first_name") ?: ""
        val currentLastName = intent.getStringExtra("last_name") ?: ""
        val currentMiddleName = intent.getStringExtra("middle_name") ?: ""

        // Проверка корректности
        if (userId <= 0 || employeeId <= 0) {
            Toast.makeText(this, "Ошибка: не указан сотрудник", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Заполняем поля
        findViewById<android.widget.EditText>(R.id.etEditLogin).setText(currentLogin)
        findViewById<android.widget.EditText>(R.id.etEditEmail).setText(currentEmail)
        findViewById<android.widget.EditText>(R.id.etEditPhone).setText(currentPhone)
        findViewById<android.widget.EditText>(R.id.etEditFirstName).setText(currentFirstName)
        findViewById<android.widget.EditText>(R.id.etEditLastName).setText(currentLastName)
        findViewById<android.widget.EditText>(R.id.etEditMiddleName).setText(currentMiddleName)

        findViewById<android.widget.Button>(R.id.btnSaveChanges).setOnClickListener {
            val newLogin = findViewById<android.widget.EditText>(R.id.etEditLogin).text.toString().trim()
            val newEmail = findViewById<android.widget.EditText>(R.id.etEditEmail).text.toString().trim()
            val newPhone = findViewById<android.widget.EditText>(R.id.etEditPhone).text.toString().trim()
            val newFirstName = findViewById<android.widget.EditText>(R.id.etEditFirstName).text.toString().trim()
            val newLastName = findViewById<android.widget.EditText>(R.id.etEditLastName).text.toString().trim()
            val newMiddleName = findViewById<android.widget.EditText>(R.id.etEditMiddleName).text.toString().trim()

            // Проверка обязательных полей
            if (newLogin.isEmpty() || newEmail.isEmpty() || newPhone.isEmpty() ||
                newFirstName.isEmpty() || newLastName.isEmpty()) {
                Toast.makeText(this, "Заполните все обязательные поля", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Обновление в БД
            CoroutineScope(Dispatchers.IO).launch {
                var userUpdated = false
                var empUpdated = false
                var error: String? = null

                try {
                    val conn = DriverManager.getConnection(
                        DatabaseConfig.URL,
                        DatabaseConfig.USER,
                        DatabaseConfig.PASS
                    )

                    // 1. Обновляем users (учётные данные)
                    val userStmt = conn.prepareStatement(
                        "UPDATE users SET login = ?, email = ?, phone = ? WHERE id = ?"
                    )
                    userStmt.setString(1, newLogin)
                    userStmt.setString(2, newEmail)
                    userStmt.setString(3, newPhone)
                    userStmt.setInt(4, userId)
                    userUpdated = userStmt.executeUpdate() > 0
                    userStmt.close()

                    // 2. Обновляем employees (ФИО)
                    val empStmt = conn.prepareStatement(
                        "UPDATE employees SET first_name = ?, last_name = ?, middle_name = ? WHERE id = ?"
                    )
                    empStmt.setString(1, newFirstName)
                    empStmt.setString(2, newLastName)
                    empStmt.setString(3, newMiddleName)
                    empStmt.setInt(4, employeeId)
                    empUpdated = empStmt.executeUpdate() > 0
                    empStmt.close()

                    conn.close()

                    withContext(Dispatchers.Main) {
                        if (userUpdated && empUpdated) {
                            Toast.makeText(this@EditProfileActivity, "Данные успешно обновлены!", Toast.LENGTH_SHORT).show()

                            // Возвращаем ТОЛЬКО учётные данные (ФИО будет перезагружено из БД в ProfileActivity)
                            val resultIntent = Intent().apply {
                                putExtra("updated_login", newLogin)
                                putExtra("updated_email", newEmail)
                                putExtra("updated_phone", newPhone)
                                // ФИО не возвращаем — ProfileActivity сам загрузит актуальные из employees!
                            }
                            setResult(RESULT_OK, resultIntent)
                            finish()
                        } else {
                            Toast.makeText(this@EditProfileActivity, "Часть данных не обновлена", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    error = e.message
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@EditProfileActivity, "Ошибка БД: ${e.message}", Toast.LENGTH_LONG).show()
                        e.printStackTrace()
                    }
                }
            }
        }
    }
}