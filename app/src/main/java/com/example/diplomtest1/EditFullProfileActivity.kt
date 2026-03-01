package com.example.diplomtest1
//РАСШИРЕННО ОТРЕДАКТИРОВАТЬ ПРОФИЛЬ
import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.diplomtest1.databinding.ActivityEditFullProfileBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.*

class EditFullProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditFullProfileBinding
    private var employeeId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditFullProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        employeeId = intent.getIntExtra("employee_id", -1)
        if (employeeId == -1) {
            Toast.makeText(this, "Ошибка: сотрудник не выбран", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // ЗАПОЛНИТЬ ПОЛЯ
        binding.etLastName.setText(intent.getStringExtra("last_name"))
        binding.etFirstName.setText(intent.getStringExtra("first_name"))
        binding.etMiddleName.setText(intent.getStringExtra("middle_name"))
        binding.etBirthDate.setText(intent.getStringExtra("birth_date"))
        binding.etPassportSeries.setText(intent.getStringExtra("passport_series"))
        binding.etAddress.setText(intent.getStringExtra("address"))
        binding.etPhone.setText(intent.getStringExtra("phone"))
        binding.etSnils.setText(intent.getStringExtra("snils"))
        binding.etInn.setText(intent.getStringExtra("inn"))
        binding.etStatus.setText(intent.getStringExtra("status"))

        // ДАТАПИКЕР ПО ДАТЕ КЛИК
        binding.etBirthDate.setOnClickListener {
            showDatePicker()
        }

        binding.btnSave.setOnClickListener {
            saveEmployeeData()
        }
    }

    private fun showDatePicker() {
        val calendar = Calendar.getInstance()
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)

        val datePicker = DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
            val selectedDate = Calendar.getInstance().apply {
                set(Calendar.YEAR, selectedYear)
                set(Calendar.MONTH, selectedMonth)
                set(Calendar.DAY_OF_MONTH, selectedDay)
            }.time

            val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
            binding.etBirthDate.setText(dateFormat.format(selectedDate))
        }, year, month, day)

        datePicker.show()
    }

    private fun saveEmployeeData() {
        val lastName = binding.etLastName.text.toString().trim()
        val firstName = binding.etFirstName.text.toString().trim()
        val middleName = binding.etMiddleName.text.toString().trim()
        val birthDateStr = binding.etBirthDate.text.toString().trim()
        val passportSeries = binding.etPassportSeries.text.toString().trim()
        val address = binding.etAddress.text.toString().trim()
        val phone = binding.etPhone.text.toString().trim()
        val snils = binding.etSnils.text.toString().trim()
        val inn = binding.etInn.text.toString().trim()
        val status = binding.etStatus.text.toString().trim()

        if (lastName.isEmpty() || firstName.isEmpty()) {
            Toast.makeText(this, "Фамилия и имя обязательны", Toast.LENGTH_SHORT).show()
            return
        }

        // ДАТА В СКЛ ФОРМАТ ПРЕОБР
        var birthDateSql: String? = null
        if (birthDateStr.isNotEmpty()) {
            try {
                val inputFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
                val date = inputFormat.parse(birthDateStr)
                val outputFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                birthDateSql = outputFormat.format(date)
            } catch (e: Exception) {
                Toast.makeText(this, "Неверный формат даты", Toast.LENGTH_SHORT).show()
                return
            }
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val stmt = conn.prepareStatement("""
                    UPDATE employees SET 
                        last_name = ?, first_name = ?, middle_name = ?, 
                        birth_date = ?, passport_series = ?, address = ?, 
                        phone = ?, snils = ?, inn = ?, status = ?
                    WHERE id = ?
                """.trimIndent())

                stmt.setString(1, lastName)
                stmt.setString(2, firstName)
                stmt.setString(3, middleName)
                stmt.setString(4, birthDateSql) // может быть null
                stmt.setString(5, passportSeries)
                stmt.setString(6, address)
                stmt.setString(7, phone)
                stmt.setString(8, snils)
                stmt.setString(9, inn)
                stmt.setString(10, status)
                stmt.setInt(11, employeeId)

                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@EditFullProfileActivity, "Данные успешно обновлены!", Toast.LENGTH_SHORT).show()
                    setResult(RESULT_OK)
                    finish()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@EditFullProfileActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                    e.printStackTrace()
                }
            }
        }
    }
}