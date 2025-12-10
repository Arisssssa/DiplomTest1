package com.example.diplomtest1

import android.annotation.SuppressLint
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.diplomtest1.databinding.ActivityEmployeesListBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.*
import java.util.regex.Pattern

data class Employee(
    val id: Int,
    val firstName: String,
    val lastName: String,
    val middleName: String?,
    val birthDate: String?,
    val passportSeries: String?,
    val address: String?,
    val phone: String?,
    val snils: String?,
    val inn: String?,
    val status: String?
)

class EmployeesListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEmployeesListBinding
    private lateinit var employeesAdapter: EmployeesAdapter
    private val employeesList = mutableListOf<Employee>()
    private var userRoleId = 0 // 1-админ, 2-менеджер, 3-охранник

    // 🔍 Сортировка и фильтрация
    private var currentSortOrder = SortOrder.BY_NAME_ASC
    private var currentFilter: FilterOption = FilterOption.ALL
    private var fullEmployeeList = mutableListOf<Employee>()

    // Статусы из ENUM в базе данных
    private val statusOptions = listOf("работает", "уволен", "в отпуске")

    enum class SortOrder {
        BY_NAME_ASC,
        BY_NAME_DESC,
        BY_STATUS_ASC
    }

    enum class FilterOption {
        ALL,
        EMPLOYED,   // "работает"
        FIRED,      // "уволен"
        VACATION    // "в отпуске"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEmployeesListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        userRoleId = intent.getIntExtra("role_id", 0)
        Log.d("EmployeesListActivity", "User role ID: $userRoleId")

        setupRecyclerView()
        setupAddButton()
        setupSearchAndFilters()
        loadEmployees()

        binding.toolbar.setNavigationOnClickListener {
            onBackPressed()
        }
    }

    private fun setupRecyclerView() {
        employeesAdapter = EmployeesAdapter(
            employees = employeesList,
            userRoleId = userRoleId
        ) { employeeItem ->
            if (userRoleId == 1 || userRoleId == 2) {
                showEmployeeActionsDialog(employeeItem)
            }
        }

        binding.recyclerViewEmployees.apply {
            layoutManager = LinearLayoutManager(this@EmployeesListActivity)
            adapter = employeesAdapter
        }
    }

    private fun setupAddButton() {
        if (userRoleId == 1 || userRoleId == 2) {
            binding.btnAddEmployee.visibility = View.VISIBLE
            binding.btnAddEmployee.setOnClickListener {
                showAddEmployeeDialog()
            }
        } else {
            binding.btnAddEmployee.visibility = View.GONE
        }
    }

    private fun setupSearchAndFilters() {
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                applyFiltersAndSort()
            }
        })

        binding.btnSort.setOnClickListener {
            val options = arrayOf("По ФИО ↑", "По ФИО ↓", "По статусу")
            AlertDialog.Builder(this)
                .setTitle("Сортировка")
                .setItems(options) { _, which ->
                    currentSortOrder = when (which) {
                        0 -> SortOrder.BY_NAME_ASC
                        1 -> SortOrder.BY_NAME_DESC
                        2 -> SortOrder.BY_STATUS_ASC
                        else -> SortOrder.BY_NAME_ASC
                    }
                    applyFiltersAndSort()
                }
                .show()
        }

        binding.btnFilter.setOnClickListener {
            val options = arrayOf("Все сотрудники", "Работают", "Уволены", "В отпуске")
            val currentIndex = when (currentFilter) {
                FilterOption.ALL -> 0
                FilterOption.EMPLOYED -> 1
                FilterOption.FIRED -> 2
                FilterOption.VACATION -> 3
            }

            AlertDialog.Builder(this)
                .setTitle("Фильтр по статусу")
                .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                    currentFilter = when (which) {
                        0 -> FilterOption.ALL
                        1 -> FilterOption.EMPLOYED
                        2 -> FilterOption.FIRED
                        3 -> FilterOption.VACATION
                        else -> FilterOption.ALL
                    }
                    applyFiltersAndSort()
                    dialog.dismiss()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
    }

    private fun loadEmployees() {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val stmt = conn.createStatement()
                val rs = stmt.executeQuery("""
                    SELECT id, first_name, last_name, middle_name, 
                           birth_date, passport_series, address, phone, 
                           snils, inn, status, created_at 
                    FROM employees 
                    ORDER BY last_name, first_name
                """.trimIndent())

                fullEmployeeList.clear()
                while (rs.next()) {
                    val birthDate = rs.getDate("birth_date")?.let { date ->
                        SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(date)
                    }

                    fullEmployeeList.add(Employee(
                        id = rs.getInt("id"),
                        firstName = rs.getString("first_name"),
                        lastName = rs.getString("last_name"),
                        middleName = rs.getString("middle_name"),
                        birthDate = birthDate,
                        passportSeries = rs.getString("passport_series"),
                        address = rs.getString("address"),
                        phone = rs.getString("phone"),
                        snils = rs.getString("snils"),
                        inn = rs.getString("inn"),
                        status = rs.getString("status")
                    ))
                }

                rs.close()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    applyFiltersAndSort()
                    binding.progressBar.visibility = View.GONE
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@EmployeesListActivity, "Ошибка загрузки: ${e.message}", Toast.LENGTH_LONG).show()
                    e.printStackTrace()
                }
            }
        }
    }

    private fun applyFiltersAndSort() {
        var filtered = fullEmployeeList.toMutableList()

        // 🔍 Поиск по всем полям
        val query = binding.etSearch.text.toString().lowercase().trim()
        if (query.isNotEmpty()) {
            filtered = filtered.filter { emp ->
                listOfNotNull(
                    emp.firstName,
                    emp.lastName,
                    emp.middleName,
                    emp.address,
                    emp.phone,
                    emp.passportSeries,
                    emp.snils,
                    emp.inn,
                    emp.status
                ).any { it.lowercase().contains(query) }
            }.toMutableList()
        }

        // 🗂 Фильтр по статусу
        filtered = when (currentFilter) {
            FilterOption.ALL -> filtered
            FilterOption.EMPLOYED -> filtered.filter { emp ->
                emp.status?.lowercase() == "работает"
            }.toMutableList()
            FilterOption.FIRED -> filtered.filter { emp ->
                emp.status?.lowercase() == "уволен"
            }.toMutableList()
            FilterOption.VACATION -> filtered.filter { emp ->
                emp.status?.lowercase() == "в отпуске"
            }.toMutableList()
        }

        // 🔀 Сортировка
        filtered.sortWith(
            when (currentSortOrder) {
                SortOrder.BY_NAME_ASC -> compareBy(
                    { it.lastName.lowercase() },
                    { it.firstName.lowercase() },
                    { it.middleName?.lowercase() ?: "" }
                )
                SortOrder.BY_NAME_DESC -> compareByDescending(
                    { it.lastName.lowercase() },

                )
                SortOrder.BY_STATUS_ASC -> compareBy(
                    { it.status?.lowercase() ?: "" }
                )
            }
        )

        // 🖥 Обновление адаптера
        employeesList.clear()
        employeesList.addAll(filtered)
        employeesAdapter.notifyDataSetChanged()
        updateEmptyState()
    }

    private fun updateEmptyState() {
        if (employeesList.isEmpty()) {
            binding.emptyState.visibility = View.VISIBLE
            binding.recyclerViewEmployees.visibility = View.GONE
        } else {
            binding.emptyState.visibility = View.GONE
            binding.recyclerViewEmployees.visibility = View.VISIBLE
        }
    }

    // =============== ВАЛИДАЦИЯ ===============

    private fun validateFirstName(firstName: String): Boolean {
        return firstName.isNotBlank() && firstName.matches(Regex("[А-Яа-яЁё\\s-]+")) && firstName.length in 2..50
    }

    private fun validateLastName(lastName: String): Boolean {
        return lastName.isNotBlank() && lastName.matches(Regex("[А-Яа-яЁё\\s-]+")) && lastName.length in 2..50
    }

    private fun validateMiddleName(middleName: String?): Boolean {
        return middleName.isNullOrBlank() || (middleName.matches(Regex("[А-Яа-яЁё\\s-]+")) && middleName.length <= 50)
    }

    private fun validateBirthDate(birthDate: String?): Boolean {
        if (birthDate.isNullOrBlank()) return true

        return try {
            val sdf = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
            sdf.isLenient = false
            val date = sdf.parse(birthDate)

            // Проверка что дата не в будущем
            val now = Calendar.getInstance()
            val birth = Calendar.getInstance()
            birth.time = date

            // Проверка что возраст от 18 до 100 лет
            val age = now.get(Calendar.YEAR) - birth.get(Calendar.YEAR)
            age in 18..100 && date.before(now.time)
        } catch (e: ParseException) {
            false
        }
    }



    private fun validatePhone(phone: String?): Boolean {
        if (phone.isNullOrBlank()) return true
        // Российские номера: +7XXX..., 8XXX...
        return phone.matches(Regex("^[+]?[78]\\d{10}$"))
    }

    private fun validateSNILS(snils: String?): Boolean {
        if (snils.isNullOrBlank()) return true
        // СНИЛС: XXX-XXX-XXX YY
        return snils.matches(Regex("\\d{3}-\\d{3}-\\d{3}\\s\\d{2}"))
    }

    private fun validateINN(inn: String?): Boolean {
        if (inn.isNullOrBlank()) return true
        // ИНН физлица: 12 цифр
        return inn.matches(Regex("\\d{12}"))
    }

    private fun validateAddress(address: String?): Boolean {
        return address.isNullOrBlank() || address.length <= 200
    }

    private fun validateStatus(status: String): Boolean {
        return status in statusOptions
    }

    // =============== Dialogs ===============

    @SuppressLint("MissingInflatedId")
    private fun showAddEmployeeDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_employee, null)

        val etFirstName = dialogView.findViewById<EditText>(R.id.etFirstName)
        val etLastName = dialogView.findViewById<EditText>(R.id.etLastName)
        val etMiddleName = dialogView.findViewById<EditText>(R.id.etMiddleName)
        val etBirthDate = dialogView.findViewById<EditText>(R.id.etBirthDate)
        val etPassportSeries = dialogView.findViewById<EditText>(R.id.etPassportSeries)
        val etAddress = dialogView.findViewById<EditText>(R.id.etAddress)
        val etPhone = dialogView.findViewById<EditText>(R.id.etPhone)
        val etSnils = dialogView.findViewById<EditText>(R.id.etSnils)
        val etInn = dialogView.findViewById<EditText>(R.id.etInn)
        val spStatus = dialogView.findViewById<Spinner>(R.id.spStatus) // Важно!

        // Настройка выпадающего списка для статуса
        val statusAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, statusOptions)
        statusAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spStatus.adapter = statusAdapter
        spStatus.setSelection(0) // "работает" по умолчанию

        val dialog = AlertDialog.Builder(this)
            .setTitle("Добавить сотрудника")
            .setView(dialogView)
            .setPositiveButton("Добавить") { dialog, _ ->
                val firstName = etFirstName.text.toString().trim()
                val lastName = etLastName.text.toString().trim()
                val middleName = etMiddleName.text.toString().trim()
                val birthDate = etBirthDate.text.toString().trim()
                val passportSeries = etPassportSeries.text.toString().trim()
                val address = etAddress.text.toString().trim()
                val phone = etPhone.text.toString().trim()
                val snils = etSnils.text.toString().trim()
                val inn = etInn.text.toString().trim()
                val status = spStatus.selectedItem.toString() // Получаем статус из Spinner

                // ... валидация ...

                addEmployee(
                    firstName, lastName,
                    if (middleName.isNotBlank()) middleName else null,
                    if (birthDate.isNotBlank()) birthDate else null,
                    if (passportSeries.isNotBlank()) passportSeries else null,
                    if (address.isNotBlank()) address else null,
                    if (phone.isNotBlank()) phone else null,
                    if (snils.isNotBlank()) snils else null,
                    if (inn.isNotBlank()) inn else null,
                    status // Используем статус из Spinner
                )
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .create()

        dialog.show()
    }

    @SuppressLint("MissingInflatedId")
    private fun showEditEmployeeDialog(employeeItem: Employee) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_employee, null)

        val etFirstName = dialogView.findViewById<EditText>(R.id.etFirstName)
        val etLastName = dialogView.findViewById<EditText>(R.id.etLastName)
        val etMiddleName = dialogView.findViewById<EditText>(R.id.etMiddleName)
        val etBirthDate = dialogView.findViewById<EditText>(R.id.etBirthDate)
        val etPassportSeries = dialogView.findViewById<EditText>(R.id.etPassportSeries)
        val etAddress = dialogView.findViewById<EditText>(R.id.etAddress)
        val etPhone = dialogView.findViewById<EditText>(R.id.etPhone)
        val etSnils = dialogView.findViewById<EditText>(R.id.etSnils)
        val etInn = dialogView.findViewById<EditText>(R.id.etInn)
        val spStatus = dialogView.findViewById<Spinner>(R.id.spStatus) // Важно: используйте Spinner!

        // Настройка выпадающего списка для статуса
        val statusAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, statusOptions)
        statusAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spStatus.adapter = statusAdapter

        // Заполнение полей данными сотрудника
        etFirstName.setText(employeeItem.firstName)
        etLastName.setText(employeeItem.lastName)
        etMiddleName.setText(employeeItem.middleName ?: "")
        etBirthDate.setText(employeeItem.birthDate ?: "")
        etPassportSeries.setText(employeeItem.passportSeries ?: "")
        etAddress.setText(employeeItem.address ?: "")
        etPhone.setText(employeeItem.phone ?: "")
        etSnils.setText(employeeItem.snils ?: "")
        etInn.setText(employeeItem.inn ?: "")

        // Установка текущего статуса в спиннере - исправленная версия
        val currentStatus = employeeItem.status ?: "работает"
        val position = statusOptions.indexOfFirst { it.equals(currentStatus, ignoreCase = true) }
        spStatus.setSelection(if (position >= 0) position else 0)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Редактировать сотрудника")
            .setView(dialogView)
            .setPositiveButton("Сохранить") { dialog, _ ->
                val firstName = etFirstName.text.toString().trim()
                val lastName = etLastName.text.toString().trim()
                val middleName = etMiddleName.text.toString().trim()
                val birthDate = etBirthDate.text.toString().trim()
                val passportSeries = etPassportSeries.text.toString().trim()
                val address = etAddress.text.toString().trim()
                val phone = etPhone.text.toString().trim()
                val snils = etSnils.text.toString().trim()
                val inn = etInn.text.toString().trim()
                val status = spStatus.selectedItem.toString() // Получаем выбранный статус из Spinner

                // ВАЛИДАЦИЯ
                val errors = mutableListOf<String>()

                if (!validateFirstName(firstName)) {
                    errors.add("Имя должно содержать только русские буквы (2-50 символов)")
                }

                if (!validateLastName(lastName)) {
                    errors.add("Фамилия должна содержать только русские буквы (2-50 символов)")
                }

                // ... остальная валидация ...

                if (errors.isNotEmpty()) {
                    val errorMessage = errors.joinToString("\n")
                    AlertDialog.Builder(this@EmployeesListActivity)
                        .setTitle("Ошибки в данных")
                        .setMessage(errorMessage)
                        .setPositiveButton("ОК", null)
                        .show()
                    return@setPositiveButton
                }

                updateEmployee(
                    employeeItem.id,
                    firstName, lastName,
                    if (middleName.isNotBlank()) middleName else null,
                    if (birthDate.isNotBlank()) birthDate else null,
                    if (passportSeries.isNotBlank()) passportSeries else null,
                    if (address.isNotBlank()) address else null,
                    if (phone.isNotBlank()) phone else null,
                    if (snils.isNotBlank()) snils else null,
                    if (inn.isNotBlank()) inn else null,
                    status // Используем статус из Spinner
                )
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .create()

        dialog.show()
    }

    private fun showEmployeeActionsDialog(employeeItem: Employee) {
        val options = arrayOf("Редактировать", "Удалить")
        AlertDialog.Builder(this)
            .setTitle("${employeeItem.firstName} ${employeeItem.lastName}")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showEditEmployeeDialog(employeeItem)
                    1 -> showDeleteConfirmationDialog(employeeItem)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showDeleteConfirmationDialog(employeeItem: Employee) {
        AlertDialog.Builder(this)
            .setTitle("Подтверждение удаления")
            .setMessage("Вы уверены, что хотите удалить сотрудника \"${employeeItem.firstName} ${employeeItem.lastName}\"?")
            .setPositiveButton("Удалить") { dialog, _ ->
                deleteEmployee(employeeItem.id)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    // =============== CRUD ===============

    private fun addEmployee(
        firstName: String,
        lastName: String,
        middleName: String?,
        birthDate: String?,
        passportSeries: String?,
        address: String?,
        phone: String?,
        snils: String?,
        inn: String?,
        status: String
    ) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val stmt = conn.prepareStatement("""
                    INSERT INTO employees (
                        first_name, last_name, middle_name, 
                        birth_date, passport_series, address, phone, 
                        snils, inn, status
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent())

                stmt.setString(1, firstName)
                stmt.setString(2, lastName)
                stmt.setString(3, middleName)
                stmt.setString(4, birthDate)
                stmt.setString(5, passportSeries)
                stmt.setString(6, address)
                stmt.setString(7, phone)
                stmt.setString(8, snils)
                stmt.setString(9, inn)
                stmt.setString(10, status)

                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@EmployeesListActivity, "Сотрудник добавлен", Toast.LENGTH_SHORT).show()
                    loadEmployees()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@EmployeesListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun updateEmployee(
        id: Int,
        firstName: String,
        lastName: String,
        middleName: String?,
        birthDate: String?,
        passportSeries: String?,
        address: String?,
        phone: String?,
        snils: String?,
        inn: String?,
        status: String
    ) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val stmt = conn.prepareStatement("""
                    UPDATE employees SET 
                        first_name = ?, last_name = ?, middle_name = ?, 
                        birth_date = ?, passport_series = ?, address = ?, phone = ?, 
                        snils = ?, inn = ?, status = ?
                    WHERE id = ?
                """.trimIndent())

                stmt.setString(1, firstName)
                stmt.setString(2, lastName)
                stmt.setString(3, middleName)
                stmt.setString(4, birthDate)
                stmt.setString(5, passportSeries)
                stmt.setString(6, address)
                stmt.setString(7, phone)
                stmt.setString(8, snils)
                stmt.setString(9, inn)
                stmt.setString(10, status)
                stmt.setInt(11, id)

                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@EmployeesListActivity, "Сотрудник обновлен", Toast.LENGTH_SHORT).show()
                    loadEmployees()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@EmployeesListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun deleteEmployee(id: Int) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val stmt = conn.prepareStatement("DELETE FROM employees WHERE id = ?")
                stmt.setInt(1, id)
                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@EmployeesListActivity, "Сотрудник удален", Toast.LENGTH_SHORT).show()
                    loadEmployees()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@EmployeesListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadEmployees()
    }
}