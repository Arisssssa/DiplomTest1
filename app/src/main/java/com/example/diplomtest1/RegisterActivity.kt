package com.example.diplomtest1
//РЕГИСТРАЦИЯ



import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class RegisterActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "RegisterActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        findViewById<android.widget.TextView>(R.id.tvGoToLogin).setOnClickListener {
            finish()
        }

        findViewById<android.widget.Button>(R.id.btnRegister).setOnClickListener {
            val lastName = findViewById<android.widget.EditText>(R.id.etRegLastName).text.toString().trim()
            val firstName = findViewById<android.widget.EditText>(R.id.etRegFirstName).text.toString().trim()
            val middleName = findViewById<android.widget.EditText>(R.id.etRegMiddleName).text.toString().trim()
            val login = findViewById<android.widget.EditText>(R.id.etRegLogin).text.toString().trim()
            val email = findViewById<android.widget.EditText>(R.id.etRegEmail).text.toString().trim()
            val phoneRaw = findViewById<android.widget.EditText>(R.id.etRegPhone).text.toString().trim()
            val password = findViewById<android.widget.EditText>(R.id.etRegPassword).text.toString().trim()
            val passwordConfirm = findViewById<android.widget.EditText>(R.id.etRegPasswordConfirm).text.toString().trim()

            // === ВАЛИДАЦИЯ ФИО ===
            if (lastName.isEmpty() || firstName.isEmpty()) {
                Toast.makeText(this, "Фамилия и имя обязательны", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!isValidName(lastName) || !isValidName(firstName) || (middleName.isNotEmpty() && !isValidName(middleName))) {
                Toast.makeText(this, "ФИО должно содержать только буквы, пробелы и дефисы", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // === ВАЛИДАЦИЯ ЛОГИНА ===
            if (login.isEmpty() || !isValidLogin(login)) {
                Toast.makeText(this, "Логин: 3–20 символов, латиница, цифры, '_', '-'", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // === ВАЛИДАЦИЯ EMAIL ===
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(this, "Неверный формат email", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // === ВАЛИДАЦИЯ ТЕЛЕФОНА ===
            val cleanPhone = phoneRaw.replace(Regex("[^0-9+]"), "")

            Log.d(TAG, "Phone validation:")
            Log.d(TAG, "  Raw phone: '$phoneRaw'")
            Log.d(TAG, "  Clean phone: '$cleanPhone', length: ${cleanPhone.length}")

            if (cleanPhone.isEmpty()) {
                Toast.makeText(this, "Телефон обязателен", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val finalPhone = if (cleanPhone.startsWith("+")) cleanPhone.substring(1) else cleanPhone

            if (finalPhone.length !in 10..15) {
                Toast.makeText(this, "Телефон: 10–15 цифр (например, 79991234567)", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!finalPhone.matches(Regex("\\d+"))) {
                Toast.makeText(this, "Телефон должен содержать только цифры", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // === ВАЛИДАЦИЯ ПАРОЛЯ ===
            if (password.length < 6) {
                Toast.makeText(this, "Пароль должен быть не менее 6 символов", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password != passwordConfirm) {
                Toast.makeText(this, "Пароли не совпадают", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            checkCredentialsUniqueness(login, email, finalPhone, password, lastName, firstName, middleName)
        }
    }

    private fun isValidName(name: String): Boolean {
        return name.matches(Regex("[а-яА-ЯёЁa-zA-Z\\- ]+"))
    }

    private fun isValidLogin(login: String): Boolean {
        return login.length in 3..20 && login.matches(Regex("[a-zA-Z0-9_\\-]+"))
    }

    private fun checkCredentialsUniqueness(
        login: String,
        email: String,
        phone: String,
        password: String,
        lastName: String,
        firstName: String,
        middleName: String
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            var conn: java.sql.Connection? = null
            var checkStmt: java.sql.PreparedStatement? = null
            var empStmt: java.sql.PreparedStatement? = null
            var userStmt: java.sql.PreparedStatement? = null

            try {
                Log.d(TAG, "=== STARTING REGISTRATION ===")
                Log.d(TAG, "Phone to insert: '$phone' (${phone.length} digits)")

                // Подключаемся к базе данных
                conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )
                Log.d(TAG, "Database connection established")

                // Проверка уникальности
                checkStmt = conn.prepareStatement(
                    "SELECT id FROM users WHERE login = ? OR email = ? OR phone = ?"
                )
                checkStmt.setString(1, login)
                checkStmt.setString(2, email)
                checkStmt.setString(3, phone)

                val rs = checkStmt.executeQuery()

                if (rs.next()) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@RegisterActivity, "Логин, email или телефон уже используются", Toast.LENGTH_SHORT).show()
                    }
                    rs.close()
                    return@launch
                }
                rs.close()
                Log.d(TAG, "Uniqueness check passed")

                // ВСТАВКА В EMPLOYEES С ТЕЛЕФОНОМ
                Log.d(TAG, "Inserting into employees table with phone...")

                // Вариант 1: Если в employees есть поле phone
                empStmt = conn.prepareStatement(
                    "INSERT INTO employees (first_name, last_name, middle_name, phone) VALUES (?, ?, ?, ?)",
                    java.sql.Statement.RETURN_GENERATED_KEYS
                )
                empStmt.setString(1, firstName)
                empStmt.setString(2, lastName)
                empStmt.setString(3, if (middleName.isEmpty()) null else middleName)
                empStmt.setString(4, phone) // Добавляем телефон в employees

                Log.d(TAG, "Employees insert values: firstName='$firstName', lastName='$lastName', middleName='$middleName', phone='$phone'")

                try {
                    val empRows = empStmt.executeUpdate()
                    Log.d(TAG, "Employees inserted, rows affected: $empRows")
                } catch (e: Exception) {
                    Log.e(TAG, "ERROR inserting into employees:", e)
                    Log.e(TAG, "Check employees table structure - maybe phone field doesn't exist or has different name")
                    throw e
                }

                val empRs = empStmt.generatedKeys
                val employeeId = if (empRs.next()) empRs.getInt(1) else -1
                empRs.close()

                Log.d(TAG, "Generated employee_id: $employeeId")

                if (employeeId == -1) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@RegisterActivity, "Ошибка создания профиля", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                // ВСТАВКА В USERS С ТЕЛЕФОНОМ
                Log.d(TAG, "Inserting into users table...")
                Log.d(TAG, "Values: login='$login', email='$email', phone='$phone', role_id=3, employee_id=$employeeId")

                userStmt = conn.prepareStatement(
                    "INSERT INTO users (login, email, phone, password_hash, role_id, employee_id) " +
                            "VALUES (?, ?, ?, ?, ?, ?)"
                )

                userStmt.setString(1, login)
                userStmt.setString(2, email)
                userStmt.setString(3, phone)
                userStmt.setString(4, password)
                userStmt.setInt(5, 3) // охранник
                userStmt.setInt(6, employeeId)

                try {
                    val userRows = userStmt.executeUpdate()
                    Log.d(TAG, "Users inserted successfully, rows affected: $userRows")

                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@RegisterActivity, "Регистрация успешна!", Toast.LENGTH_SHORT).show()
                        startActivity(Intent(this@RegisterActivity, MainActivity::class.java))
                        finish()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "ERROR inserting into users:", e)
                    throw e
                }

            } catch (e: Exception) {
                Log.e(TAG, "DATABASE ERROR:", e)
                Log.e(TAG, "Error type: ${e.javaClass.name}")
                Log.e(TAG, "Error message: ${e.message}")

                withContext(Dispatchers.Main) {
                    val errorMsg = when {
                        e.message?.contains("phone", ignoreCase = true) == true ->
                            "Ошибка с телефоном: ${e.message}"
                        e.message?.contains("duplicate", ignoreCase = true) == true ->
                            "Пользователь с такими данными уже существует"
                        e.message?.contains("employees", ignoreCase = true) == true ->
                            "Ошибка в таблице employees. Проверьте структуру таблицы."
                        e.message?.contains("Unknown column", ignoreCase = true) == true ->
                            "Ошибка структуры таблицы: ${e.message}"
                        else -> "Ошибка базы данных: ${e.message}"
                    }
                    Toast.makeText(this@RegisterActivity, errorMsg, Toast.LENGTH_LONG).show()
                }
            } finally {
                // Закрываем ресурсы
                try {
                    userStmt?.close()
                    empStmt?.close()
                    checkStmt?.close()
                    conn?.close()
                    Log.d(TAG, "Database resources closed")
                } catch (e: Exception) {
                    Log.e(TAG, "Error closing resources", e)
                }
            }
        }
    }
}