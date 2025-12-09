package com.example.diplomtest1
// ЭТО ЛИЧНАЯ СТРАНИЦА ПОСЛЕ ВХОДА

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.diplomtest1.databinding.ActivityProfileBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

data class ProfileData(
    val userId: Int,
    val employeeId: Int,
    val login: String,
    val email: String,
    val phone: String,
    val firstName: String,
    val lastName: String,
    val middleName: String,
    val roleId: Int
)

class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding
    private var currentProfileData: ProfileData? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val userId = intent.getIntExtra("user_id", 0)
        val login = intent.getStringExtra("login") ?: ""
        val email = intent.getStringExtra("email") ?: ""
        val phone = intent.getStringExtra("phone") ?: ""
        val roleId = intent.getIntExtra("role_id", 0)

        if (userId <= 0) {
            Toast.makeText(this, "Ошибка: неверный пользователь", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadEmployeeData(userId, login, email, phone, roleId)
    }

    private fun loadEmployeeData(userId: Int, login: String, email: String, phone: String, roleId: Int) {
        binding.progressBar.visibility = View.VISIBLE // Добавь ProgressBar в layout, если нет

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                // Получаем employee_id из users
                val userStmt = conn.prepareStatement("SELECT employee_id FROM users WHERE id = ?")
                userStmt.setInt(1, userId)
                val userRs = userStmt.executeQuery()

                var employeeId = -1
                if (userRs.next()) {
                    employeeId = userRs.getInt("employee_id")
                }
                userRs.close()
                userStmt.close()

                if (employeeId == -1) {
                    withContext(Dispatchers.Main) {
                        binding.progressBar.visibility = View.GONE
                        Toast.makeText(this@ProfileActivity, "Сотрудник не привязан", Toast.LENGTH_SHORT).show()
                    }
                    conn.close()
                    return@launch
                }

                // Получаем ФИО из employees
                val empStmt = conn.prepareStatement("SELECT first_name, last_name, middle_name FROM employees WHERE id = ?")
                empStmt.setInt(1, employeeId)
                val empRs = empStmt.executeQuery()

                if (empRs.next()) {
                    val firstName = empRs.getString("first_name")
                    val lastName = empRs.getString("last_name")
                    val middleName = empRs.getString("middle_name")

                    withContext(Dispatchers.Main) {
                        currentProfileData = ProfileData(
                            userId = userId,
                            employeeId = employeeId,
                            login = login,
                            email = email,
                            phone = phone,
                            firstName = firstName,
                            lastName = lastName,
                            middleName = middleName,
                            roleId = roleId
                        )

                        updateProfileUI()
                        setupButtons()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@ProfileActivity, "Данные сотрудника не найдены", Toast.LENGTH_SHORT).show()
                    }
                }

                empRs.close()
                empStmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@ProfileActivity, "Ошибка загрузки: ${e.message}", Toast.LENGTH_LONG).show()
                    e.printStackTrace()
                }
            }
        }
    }

    private fun updateProfileUI() {
        val data = currentProfileData ?: return

        binding.tvFullName.text = "${data.lastName} ${data.firstName} ${data.middleName.trim()}"
        binding.tvLogin.text = "Логин: ${data.login}"
        binding.tvEmail.text = "Email: ${data.email}"
        binding.tvPhone.text = "Телефон: ${data.phone}"

        val roleText = when (data.roleId) {
            1 -> "Роль: Администратор"
            2 -> "Роль: Менеджер"
            3 -> "Роль: Охранник"
            else -> "Роль: Неизвестна"
        }
        binding.tvRole.text = roleText
    }

    private fun setupButtons() {
        val data = currentProfileData ?: return

        // Кнопка редактирования
        binding.btnEditProfile.setOnClickListener {
            val intent = Intent(this, EditProfileActivity::class.java).apply {
                putExtra("user_id", data.userId)
                putExtra("employee_id", data.employeeId)
                putExtra("login", data.login)
                putExtra("email", data.email)
                putExtra("phone", data.phone)
                putExtra("first_name", data.firstName)
                putExtra("last_name", data.lastName)
                putExtra("middle_name", data.middleName)
            }
            startActivityForResult(intent, 1001)
        }

        // Кнопка выхода
        binding.btnLogout.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }

        // Кнопки по ролям
        when (data.roleId) {
            3 -> {
                binding.btnMyShifts.visibility = View.VISIBLE
                binding.btnMyShifts.setOnClickListener {
                    startActivity(Intent(this, MyShiftsActivity::class.java).apply {
                        putExtra("user_id", data.userId)
                    })
                }
            }
            2 -> {
                binding.btnEmployees.visibility = View.VISIBLE
                binding.btnObjects.visibility = View.VISIBLE
                binding.btnShifts.visibility = View.VISIBLE

                binding.btnEmployees.setOnClickListener { startActivity(Intent(this, EmployeesListActivity::class.java)) }
                binding.btnObjects.setOnClickListener { startActivity(Intent(this, ObjectsListActivity::class.java)) }
                binding.btnShifts.setOnClickListener { startActivity(Intent(this, ShiftsListActivity::class.java)) }
            }
            1 -> {
                binding.btnUsers.visibility = View.VISIBLE
                binding.btnPaymentTypes.visibility = View.VISIBLE
                binding.btnEmployees.visibility = View.VISIBLE
                binding.btnObjects.visibility = View.VISIBLE
                binding.btnShifts.visibility = View.VISIBLE

                binding.btnUsers.setOnClickListener { startActivity(Intent(this, UsersListActivity::class.java)) }
                binding.btnPaymentTypes.setOnClickListener { startActivity(Intent(this, PaymentTypesActivity::class.java)) }
                binding.btnEmployees.setOnClickListener { startActivity(Intent(this, EmployeesListActivity::class.java)) }
                binding.btnObjects.setOnClickListener { startActivity(Intent(this, ObjectsListActivity::class.java)) }
                binding.btnShifts.setOnClickListener { startActivity(Intent(this, ShiftsListActivity::class.java)) }
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1001 && resultCode == RESULT_OK) {
            // Перезагружаем данные из базы (надёжнее, чем доверять интенту)
            val originalData = currentProfileData ?: return
            loadEmployeeData(
                userId = originalData.userId,
                login = originalData.login,
                email = originalData.email,
                phone = originalData.phone,
                roleId = originalData.roleId
            )
        }
    }
}