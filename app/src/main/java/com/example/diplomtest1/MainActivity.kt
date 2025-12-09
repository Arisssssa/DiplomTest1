package com.example.diplomtest1
// ГЛАВНАЯ — АВТОРИЗАЦИЯ (ПЕРВОЕ ОКНО)

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<TextView>(R.id.tvGoToRegister).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        findViewById<android.widget.Button>(R.id.btnLogin).setOnClickListener {
            val login = findViewById<android.widget.EditText>(R.id.etLogin).text.toString().trim()
            val password = findViewById<android.widget.EditText>(R.id.etPassword).text.toString().trim()

            if (login.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Заполните все поля", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val connection = DriverManager.getConnection(
                        DatabaseConfig.URL,
                        DatabaseConfig.USER,
                        DatabaseConfig.PASS
                    )

                    // Запрос БЕЗ ФИО — их нет в users!
                    val stmt = connection.prepareStatement(
                        "SELECT id, login, email, phone, role_id, password_hash FROM users WHERE login = ?"
                    )
                    stmt.setString(1, login)
                    val rs = stmt.executeQuery()

                    if (rs.next()) {
                        val storedHash = rs.getString("password_hash")
                        if (password == storedHash) {
                            withContext(Dispatchers.Main) {
                                val userId = rs.getInt("id")
                                val userLogin = rs.getString("login")
                                val userEmail = rs.getString("email")
                                val userPhone = rs.getString("phone")
                                val userRoleId = rs.getInt("role_id")

                                startProfile(userId, userLogin, userEmail, userPhone, userRoleId)
                            }
                        } else {
                            withContext(Dispatchers.Main) {
                                Toast.makeText(this@MainActivity, "Неверный пароль", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } else {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@MainActivity, "Пользователь не найден", Toast.LENGTH_SHORT).show()
                        }
                    }

                    rs.close()
                    stmt.close()
                    connection.close()
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MainActivity, "Ошибка БД: ${e.message}", Toast.LENGTH_LONG).show()
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    // Добавьте эту функцию для тестирования соединения
    private fun testDatabaseConnection() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                // Проверить структуру таблицы
                val stmt = conn.createStatement()
                val rs = stmt.executeQuery("DESCRIBE users")

                Log.d("DB_TEST", "=== USERS TABLE STRUCTURE ===")
                while (rs.next()) {
                    val field = rs.getString("Field")
                    val type = rs.getString("Type")
                    val nullAllowed = rs.getString("Null")
                    val key = rs.getString("Key")
                    val defaultValue = rs.getString("Default")
                    Log.d("DB_TEST", "$field | $type | $nullAllowed | $key | $defaultValue")
                }
                rs.close()
                stmt.close()
                conn.close()

            } catch (e: Exception) {
                Log.e("DB_TEST", "Error testing database", e)
            }
        }
    }

    private fun startProfile(userId: Int, login: String, email: String, phone: String, roleId: Int) {
        val intent = Intent(this, ProfileActivity::class.java).apply {
            putExtra("user_id", userId)
            putExtra("login", login)
            putExtra("email", email)
            putExtra("phone", phone)
            putExtra("role_id", roleId)
            // ФИО НЕ передаём — ProfileActivity сам загрузит из employees!
        }
        startActivity(intent)
        finish()
    }
}