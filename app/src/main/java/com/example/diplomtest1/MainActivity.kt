package com.example.diplomtest1
// ГЛАВНАЯ ТУТ АВТОРИЗАЦИЯ ПЕРВОЕ ОКНО
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import com.example.diplomtest1.model.User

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

            // Запускаем подключение в фоне
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val connection = DriverManager.getConnection(
                        DatabaseConfig.URL,
                        DatabaseConfig.USER,
                        DatabaseConfig.PASS
                    )

                    val stmt = connection.prepareStatement(
                        "SELECT id, login, email, phone, first_name, last_name, middle_name, role_id, password_hash FROM users WHERE login = ?"
                    )
                    stmt.setString(1, login)
                    val rs = stmt.executeQuery()

                    if (rs.next()) {
                        val storedHash = rs.getString("password_hash")
                        // Проверяем пароль (простой сравнение — НЕБЕЗОПАСНО!)
                        // В реальности нужно использовать BCrypt или password_verify
                        if (password == storedHash) {
                            // УСПЕХ
                            withContext(Dispatchers.Main) {
                                val user = User(
                                    id = rs.getInt("id"),
                                    login = rs.getString("login"),
                                    email = rs.getString("email"),
                                    phone = rs.getString("phone"),
                                    firstName = rs.getString("first_name"),
                                    lastName = rs.getString("last_name"),
                                    middleName = rs.getString("middle_name"),
                                    roleId = rs.getInt("role_id")
                                )
                                startProfile(user)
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

    private fun startProfile(user: User) {
        val intent = Intent(this, ProfileActivity::class.java).apply {
            putExtra("user_id", user.id)
            putExtra("login", user.login)
            putExtra("email", user.email)
            putExtra("phone", user.phone)
            putExtra("first_name", user.firstName)
            putExtra("last_name", user.lastName)
            putExtra("middle_name", user.middleName)
            putExtra("role_id", user.roleId)
        }
        startActivity(intent)
        finish()
    }
}