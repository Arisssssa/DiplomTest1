package com.example.diplomtest1
//ДОЛЖНО БЫТЬ РЕГИСТРАЦИЕЙ



import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class RegisterActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        findViewById<android.widget.Button>(R.id.btnRegister).setOnClickListener {
            val login = findViewById<android.widget.EditText>(R.id.etRegLogin).text.toString().trim()
            val password = findViewById<android.widget.EditText>(R.id.etRegPassword).text.toString().trim()
            val email = findViewById<android.widget.EditText>(R.id.etRegEmail).text.toString().trim()
            val phone = findViewById<android.widget.EditText>(R.id.etRegPhone).text.toString().trim()
            val firstName = findViewById<android.widget.EditText>(R.id.etRegFirstName).text.toString().trim()
            val lastName = findViewById<android.widget.EditText>(R.id.etRegLastName).text.toString().trim()
            val middleName = findViewById<android.widget.EditText>(R.id.etRegMiddleName).text.toString().trim()

            if (login.isEmpty() || password.isEmpty() || email.isEmpty() || phone.isEmpty() || firstName.isEmpty() || lastName.isEmpty()) {
                Toast.makeText(this, "Заполните все обязательные поля", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Сохраняем пароль в ОТКРЫТОМ виде (ТОЛЬКО для учебы!)
            // В реальном проекте — хешируй через PHP/Node.js
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val conn = DriverManager.getConnection(
                        DatabaseConfig.URL,
                        DatabaseConfig.USER,
                        DatabaseConfig.PASS
                    )

                    val stmt = conn.prepareStatement(
                        "INSERT INTO users (login, password_hash, email, phone, first_name, last_name, middle_name, role_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
                    )
                    stmt.setString(1, login)
                    stmt.setString(2, password) // ⚠️ НЕБЕЗОПАСНО, но для учебы ок
                    stmt.setString(3, email)
                    stmt.setString(4, phone)
                    stmt.setString(5, firstName)
                    stmt.setString(6, lastName)
                    stmt.setString(7, middleName)
                    stmt.setInt(8, 3) // по умолчанию — охранник

                    val rows = stmt.executeUpdate()
                    stmt.close()
                    conn.close()

                    withContext(Dispatchers.Main) {
                        if (rows > 0) {
                            Toast.makeText(this@RegisterActivity, "Регистрация успешна!", Toast.LENGTH_SHORT).show()
                            startActivity(Intent(this@RegisterActivity, MainActivity::class.java))
                            finish()
                        } else {
                            Toast.makeText(this@RegisterActivity, "Ошибка регистрации", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@RegisterActivity, "Ошибка БД: ${e.message}", Toast.LENGTH_LONG).show()
                        e.printStackTrace()
                    }
                }
            }
        }

        // Кнопка "Уже есть аккаунт?"
        findViewById<android.widget.TextView>(R.id.tvGoToLogin).setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }
}