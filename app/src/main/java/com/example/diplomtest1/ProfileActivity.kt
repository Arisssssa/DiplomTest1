package com.example.diplomtest1

import android.annotation.SuppressLint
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
import java.text.SimpleDateFormat
import java.util.*

data class ProfileData(
    val userId: Int,
    val employeeId: Int,
    val login: String,
    val email: String,
    val phone: String,
    val firstName: String,
    val lastName: String,
    val middleName: String,
    val roleId: Int,
    val birthDate: String?, // DATE
    val passportSeries: String?,
    val address: String?,
    val snils: String?,
    val inn: String?,
    val status: String?
)

class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding
    private var currentProfileData: ProfileData? = null
    private var currentFullProfileDialog: android.app.AlertDialog? = null // Сохраняем ссылку на диалог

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

        // ШЕСТЕРЁНКА — НАСТРОЙКИ ПРОФИЛЯ
        binding.ivSettings.setOnClickListener {
            showFullProfileDialog()
        }
    }

    private fun loadEmployeeData(userId: Int, login: String, email: String, phone: String, roleId: Int) {
        binding.progressBar.visibility = View.VISIBLE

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

                // Получаем ВСЕ данные из employees
                val empStmt = conn.prepareStatement("""
                    SELECT first_name, last_name, middle_name, 
                           birth_date, passport_series, address, 
                           phone, snils, inn, status
                    FROM employees WHERE id = ?
                """.trimIndent())
                empStmt.setInt(1, employeeId)
                val empRs = empStmt.executeQuery()

                if (empRs.next()) {
                    val firstName = empRs.getString("first_name")
                    val lastName = empRs.getString("last_name")
                    val middleName = empRs.getString("middle_name")

                    val birthDate = empRs.getDate("birth_date")?.let { date ->
                        SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(date)
                    }
                    val passportSeries = empRs.getString("passport_series")
                    val address = empRs.getString("address")
                    val phoneFromEmp = empRs.getString("phone") // ← из employees (может отличаться от users.phone)
                    val snils = empRs.getString("snils")
                    val inn = empRs.getString("inn")
                    val status = empRs.getString("status")

                    withContext(Dispatchers.Main) {
                        currentProfileData = ProfileData(
                            userId = userId,
                            employeeId = employeeId,
                            login = login,
                            email = email,
                            phone = phoneFromEmp.takeIf { it.isNotEmpty() } ?: phone, // если пусто — берём из users
                            firstName = firstName,
                            lastName = lastName,
                            middleName = middleName,
                            roleId = roleId,
                            birthDate = birthDate,
                            passportSeries = passportSeries,
                            address = address,
                            snils = snils,
                            inn = inn,
                            status = status
                        )

                        updateProfileUI()
                        setupButtons()

                        // ОБНОВЛЯЕМ ДИАЛОГ, ЕСЛИ ОН ОТКРЫТ
                        updateFullProfileDialog()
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

        // Кнопка редактирования профиля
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

        // Показываем карточки в зависимости от роли
        when (data.roleId) {
            3 -> { // ОХРАННИК
                binding.cardGuard.visibility = View.VISIBLE
                binding.cardManager.visibility = View.GONE
                binding.cardAdmin.visibility = View.GONE

                binding.btnMyShifts.setOnClickListener {
                    startActivity(Intent(this, MyShiftsActivity::class.java).apply {
                        putExtra("user_id", data.userId)
                    })
                }
            }
            2 -> { // МЕНЕДЖЕР
                binding.cardGuard.visibility = View.GONE
                binding.cardManager.visibility = View.VISIBLE
                binding.cardAdmin.visibility = View.GONE

                binding.btnEmployees.setOnClickListener {
                    val intent = Intent(this, EmployeesListActivity::class.java).apply {
                        putExtra("role_id", data.roleId)
                    }
                    startActivity(intent)
                }
                binding.btnObjects.setOnClickListener {
                    val intent = Intent(this, ObjectsListActivity::class.java)
                    intent.putExtra("role_id", data.roleId)
                    startActivity(intent)
                }
                binding.btnShifts.setOnClickListener {
                    startActivity(Intent(this, ChangesListActivity::class.java).apply {
                        putExtra("role_id", data.roleId)
                    })
                }
            }
            1 -> { // АДМИНИСТРАТОР
                binding.cardGuard.visibility = View.GONE
                binding.cardManager.visibility = View.GONE
                binding.cardAdmin.visibility = View.VISIBLE

                binding.btnUsers.setOnClickListener {
                    val intent = Intent(this, UsersListActivity::class.java).apply {
                        putExtra("role_id", data.roleId)
                    }
                    startActivity(intent)
                }

                // КНОПКА ДАШБОАРДА - ДОБАВЬ ЗДЕСЬ
                binding.btnDashboard.setOnClickListener {
                    val intent = Intent(this, DashboardActivity::class.java).apply {
                        putExtra("user_id", data.userId)
                        putExtra("role_id", data.roleId)
                    }
                    startActivity(intent)
                }

                binding.btnPaymentTypes.setOnClickListener {
                    startActivity(Intent(this, PaymentsListActivity::class.java).apply {
                        putExtra("role_id", data.roleId)
                    })
                }

                binding.btnEmployeesAdmin.setOnClickListener {
                    val intent = Intent(this, EmployeesListActivity::class.java).apply {
                        putExtra("role_id", data.roleId)
                    }
                    startActivity(intent)
                }
                binding.btnObjectsAdmin.setOnClickListener {
                    val intent = Intent(this, ObjectsListActivity::class.java)
                    intent.putExtra("role_id", data.roleId)
                    startActivity(intent)
                }
                binding.btnShiftsAdmin.setOnClickListener {
                    startActivity(Intent(this, ChangesListActivity::class.java).apply {
                        putExtra("role_id", data.roleId)
                    })
                }

                // В секции админа/менеджера добавь:
                binding.btnChats.setOnClickListener {
                    val intent = Intent(this, ChatListActivity::class.java).apply {
                        putExtra("user_id", data.userId)
                    }
                    startActivity(intent)
                }
            }
        }
    }

    @SuppressLint("MissingInflatedId")
    private fun showFullProfileDialog() {
        val data = currentProfileData ?: return

        // Закрываем предыдущий диалог, если он открыт
        currentFullProfileDialog?.dismiss()

        val dialogView = layoutInflater.inflate(R.layout.dialog_full_profile, null)

        // Заполняем диалог
        updateDialogViews(dialogView, data)

        // Кнопка редактирования — только для админа
        val btnEdit = dialogView.findViewById<android.widget.Button>(R.id.btnEditFullProfile)
        if (data.roleId != 1) { // Только админ может редактировать полную информацию
            btnEdit.isEnabled = false
            btnEdit.alpha = 0.5f
            btnEdit.text = "Только администратор"
        } else {
            btnEdit.setOnClickListener {
                val intent = Intent(this, EditFullProfileActivity::class.java).apply {
                    putExtra("employee_id", data.employeeId)
                    putExtra("first_name", data.firstName)
                    putExtra("last_name", data.lastName)
                    putExtra("middle_name", data.middleName)
                    putExtra("birth_date", data.birthDate)
                    putExtra("passport_series", data.passportSeries)
                    putExtra("address", data.address)
                    putExtra("phone", data.phone)
                    putExtra("snils", data.snils)
                    putExtra("inn", data.inn)
                    putExtra("status", data.status)
                }
                startActivityForResult(intent, 1002)
            }
        }

        // Создаём и показываем диалог
        val builder = android.app.AlertDialog.Builder(this)
            .setTitle("Подробная информация")
            .setView(dialogView)
            .setPositiveButton("Закрыть") { dialog, _ ->
                dialog.dismiss()
                currentFullProfileDialog = null // Очищаем ссылку при закрытии
            }
            .setOnDismissListener {
                currentFullProfileDialog = null // Очищаем ссылку при закрытии
            }

        currentFullProfileDialog = builder.create()
        currentFullProfileDialog?.show()
    }

    /**
     * Обновляет данные в диалоге полной информации
     */
    private fun updateDialogViews(dialogView: View, data: ProfileData) {
        dialogView.findViewById<android.widget.TextView>(R.id.tvFullNameDialog).text =
            "${data.lastName} ${data.firstName} ${data.middleName}"
        dialogView.findViewById<android.widget.TextView>(R.id.tvLoginDialog).text =
            "Логин: ${data.login}"
        dialogView.findViewById<android.widget.TextView>(R.id.tvEmailDialog).text =
            "Email: ${data.email}"
        dialogView.findViewById<android.widget.TextView>(R.id.tvPhoneDialog).text =
            "Телефон: ${data.phone}"
        dialogView.findViewById<android.widget.TextView>(R.id.tvBirthDate).text =
            "Дата рождения: ${data.birthDate ?: "Не указана"}"
        dialogView.findViewById<android.widget.TextView>(R.id.tvPassport).text =
            "Паспорт: ${data.passportSeries ?: "Не указан"}"
        dialogView.findViewById<android.widget.TextView>(R.id.tvAddress).text =
            "Адрес: ${data.address ?: "Не указан"}"
        dialogView.findViewById<android.widget.TextView>(R.id.tvSnils).text =
            "СНИЛС: ${data.snils ?: "Не указан"}"
        dialogView.findViewById<android.widget.TextView>(R.id.tvInn).text =
            "ИНН: ${data.inn ?: "Не указан"}"
        dialogView.findViewById<android.widget.TextView>(R.id.tvStatus).text =
            "Статус: ${data.status ?: "Не указан"}"
    }

    /**
     * Обновляет открытый диалог новыми данными
     */
    private fun updateFullProfileDialog() {
        val data = currentProfileData ?: return
        val dialog = currentFullProfileDialog ?: return

        // Обновляем View внутри диалога
        val dialogView = dialog.findViewById<View>(android.R.id.custom)
        if (dialogView != null) {
            updateDialogViews(dialogView, data)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if ((requestCode == 1001 || requestCode == 1002) && resultCode == RESULT_OK) {
            // Перезагружаем данные после редактирования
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

    override fun onDestroy() {
        super.onDestroy()
        // Закрываем диалог при уничтожении активити
        currentFullProfileDialog?.dismiss()
        currentFullProfileDialog = null
    }
}