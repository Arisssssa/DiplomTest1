package com.example.diplomtest1

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.diplomtest1.databinding.ActivityPaymentsListBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.*



enum class SortOrder {
    BY_DATE_ASC,
    BY_DATE_DESC,
    BY_AMOUNT_ASC,
    BY_AMOUNT_DESC
}

enum class FilterOption {
    ALL,
    BY_EMPLOYEE,
    BY_TYPE,
    BY_DATE
}

class PaymentsListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPaymentsListBinding
    private lateinit var paymentsAdapter: PaymentsAdapter
    private val paymentsList = mutableListOf<Payment>()
    private var userRoleId = 0

    // 🔍 Фильтр и поиск
    private var currentSortOrder = SortOrder.BY_DATE_DESC
    private var currentFilter: FilterOption = FilterOption.ALL
    private val fullPaymentList = mutableListOf<Payment>()

    // Для фильтров
    private var selectedEmployeeFilter: String? = null
    private var selectedPaymentTypeFilter: String? = null
    private var selectedDateFilter: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPaymentsListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        userRoleId = intent.getIntExtra("role_id", 0)
        Log.d("PaymentsListActivity", "User role ID: $userRoleId")

        setupRecyclerView()
        setupAddButton()
        setupSearchAndFilters()
        loadPayments()

        binding.toolbar.setNavigationOnClickListener {
            onBackPressed()
        }
    }

    private fun setupRecyclerView() {
        paymentsAdapter = PaymentsAdapter(
            payments = paymentsList,
            userRoleId = userRoleId
        ) { paymentItem ->
            if (userRoleId == 1 || userRoleId == 2) {
                showPaymentActionsDialog(paymentItem)
            }
        }

        binding.recyclerViewPayments.apply {
            layoutManager = LinearLayoutManager(this@PaymentsListActivity)
            adapter = paymentsAdapter
        }
    }

    private fun setupAddButton() {
        if (userRoleId == 1 || userRoleId == 2) {
            binding.btnAddPayment.visibility = View.VISIBLE
            binding.btnAddPayment.setOnClickListener {
                showAddPaymentDialog()
            }
        } else {
            binding.btnAddPayment.visibility = View.GONE
        }
    }

    private fun setupSearchAndFilters() {
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                applyFilters()
            }
        })

        binding.btnSort.setOnClickListener {
            val options = arrayOf("По дате ↑", "По дате ↓", "По сумме ↑", "По сумме ↓")
            AlertDialog.Builder(this)
                .setTitle("Сортировка")
                .setItems(options) { _, which ->
                    currentSortOrder = when (which) {
                        0 -> SortOrder.BY_DATE_ASC
                        1 -> SortOrder.BY_DATE_DESC
                        2 -> SortOrder.BY_AMOUNT_ASC
                        3 -> SortOrder.BY_AMOUNT_DESC
                        else -> SortOrder.BY_DATE_ASC
                    }
                    applyFilters()
                }
                .show()
        }

        binding.btnFilter.setOnClickListener {
            showFilterDialog()
        }
    }

    private fun showFilterDialog() {
        val filterView = LayoutInflater.from(this).inflate(R.layout.dialog_filter_payments, null)

        val spEmployeeFilter = filterView.findViewById<Spinner>(R.id.spEmployeeFilter)
        val spPaymentTypeFilter = filterView.findViewById<Spinner>(R.id.spPaymentTypeFilter)
        val etDateFilter = filterView.findViewById<android.widget.EditText>(R.id.etDateFilter)
        val btnClearFilters = filterView.findViewById<android.widget.Button>(R.id.btnClearFilters)

        // Загружаем данные в спиннеры
        loadEmployeesForFilterSpinner(spEmployeeFilter)
        loadPaymentTypesForFilterSpinner(spPaymentTypeFilter)

        // Устанавливаем текущие значения фильтров
        selectedEmployeeFilter?.let { selectedEmployee ->
            // Ждем загрузки адаптера
            spEmployeeFilter.post {
                val adapter = spEmployeeFilter.adapter as? ArrayAdapter<*>
                adapter?.let { arrAdapter ->
                    // Исправление: используем явное преобразование в Int
                    val itemCount = arrAdapter.count
                    for (i in 0 until itemCount) {  // Теперь itemCount точно Int, не Int?
                        if (arrAdapter.getItem(i).toString() == selectedEmployee) {
                            spEmployeeFilter.setSelection(i)
                            break
                        }
                    }
                }
            }
        }

        selectedPaymentTypeFilter?.let { selectedType ->
            // Ждем загрузки адаптера
            spPaymentTypeFilter.post {
                val adapter = spPaymentTypeFilter.adapter as? ArrayAdapter<*>
                adapter?.let { arrAdapter ->
                    // Исправление: используем явное преобразование в Int
                    val itemCount = arrAdapter.count
                    for (i in 0 until itemCount) {  // Теперь itemCount точно Int, не Int?
                        if (arrAdapter.getItem(i).toString() == selectedType) {
                            spPaymentTypeFilter.setSelection(i)
                            break
                        }
                    }
                }
            }
        }

        etDateFilter.setText(selectedDateFilter ?: "")

        // Календарь для выбора даты
        etDateFilter.setOnClickListener {
            showDatePickerDialog { selectedDate ->
                val dateStr = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(selectedDate)
                etDateFilter.setText(dateStr)
            }
        }

        btnClearFilters.setOnClickListener {
            selectedEmployeeFilter = null
            selectedPaymentTypeFilter = null
            selectedDateFilter = null
            currentFilter = FilterOption.ALL

            // Сбросить выбор в спиннерах
            spEmployeeFilter.setSelection(0)
            spPaymentTypeFilter.setSelection(0)
            etDateFilter.text.clear()

            applyFilters()
            Toast.makeText(this, "Фильтры очищены", Toast.LENGTH_SHORT).show()
        }

        AlertDialog.Builder(this)
            .setTitle("Фильтрация")
            .setView(filterView)
            .setPositiveButton("Применить") { dialog, _ ->
                selectedEmployeeFilter = if (spEmployeeFilter.selectedItemPosition > 0) {
                    spEmployeeFilter.selectedItem.toString()
                } else null

                selectedPaymentTypeFilter = if (spPaymentTypeFilter.selectedItemPosition > 0) {
                    spPaymentTypeFilter.selectedItem.toString()
                } else null

                selectedDateFilter = etDateFilter.text.toString().trim().takeIf { it.isNotEmpty() }

                // Определяем тип фильтра
                currentFilter = when {
                    selectedEmployeeFilter != null -> FilterOption.BY_EMPLOYEE
                    selectedPaymentTypeFilter != null -> FilterOption.BY_TYPE
                    selectedDateFilter != null -> FilterOption.BY_DATE
                    else -> FilterOption.ALL
                }

                applyFilters()
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun loadPayments() {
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
                    SELECT 
                        p.id, p.employee_id, p.payment_type_id, p.amount, p.payment_date, p.description, p.created_at,
                        CONCAT(e.last_name, ' ', e.first_name, ' ', COALESCE(e.middle_name, '')) AS employee_fio,
                        pt.name AS payment_type_name
                    FROM payments p
                    JOIN employees e ON p.employee_id = e.id
                    JOIN payment_types pt ON p.payment_type_id = pt.id
                    ORDER BY p.payment_date DESC
                """.trimIndent())

                fullPaymentList.clear()
                while (rs.next()) {
                    val paymentDate = rs.getDate("payment_date")?.let { date ->
                        SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(date)
                    }
                    val createdAt = rs.getTimestamp("created_at")?.let { ts ->
                        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(ts)
                    }

                    fullPaymentList.add(Payment(
                        id = rs.getInt("id"),
                        employeeId = rs.getInt("employee_id"),
                        employeeFio = rs.getString("employee_fio").trim(),
                        paymentTypeId = rs.getInt("payment_type_id"),
                        paymentTypeName = rs.getString("payment_type_name"),
                        amount = rs.getDouble("amount"),
                        paymentDate = paymentDate ?: "",
                        description = rs.getString("description"),
                        createdAt = createdAt
                    ))
                }

                rs.close()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    applyFilters()
                    binding.progressBar.visibility = View.GONE
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@PaymentsListActivity, "Ошибка загрузки: ${e.message}", Toast.LENGTH_LONG).show()
                    e.printStackTrace()
                }
            }
        }
    }

    private fun applyFilters() {
        var filtered = fullPaymentList.toMutableList()

        // 🔍 Поиск по тексту
        val query = binding.etSearch.text.toString().lowercase().trim()
        if (query.isNotEmpty()) {
            filtered = filtered.filter { payment ->
                payment.employeeFio.lowercase().contains(query) ||
                        payment.paymentTypeName.lowercase().contains(query) ||
                        payment.description?.lowercase()?.contains(query) == true
            }.toMutableList()
        }

        // 🗂 Фильтры
        if (selectedEmployeeFilter != null) {
            filtered = filtered.filter { it.employeeFio == selectedEmployeeFilter }.toMutableList()
        }

        if (selectedPaymentTypeFilter != null) {
            filtered = filtered.filter { it.paymentTypeName == selectedPaymentTypeFilter }.toMutableList()
        }

        if (selectedDateFilter != null) {
            filtered = filtered.filter { it.paymentDate == selectedDateFilter }.toMutableList()
        }

        // 🔀 Сортировка
        filtered.sortWith(
            when (currentSortOrder) {
                SortOrder.BY_DATE_ASC -> compareBy { it.paymentDate }
                SortOrder.BY_DATE_DESC -> compareByDescending { it.paymentDate }
                SortOrder.BY_AMOUNT_ASC -> compareBy { it.amount }
                SortOrder.BY_AMOUNT_DESC -> compareByDescending { it.amount }
            }
        )

        // 🖥 Обновление UI
        paymentsList.clear()
        paymentsList.addAll(filtered)
        paymentsAdapter.notifyDataSetChanged()
        updateEmptyState()
    }

    private fun updateEmptyState() {
        if (paymentsList.isEmpty()) {
            binding.emptyState.visibility = View.VISIBLE
            binding.recyclerViewPayments.visibility = View.GONE
        } else {
            binding.emptyState.visibility = View.GONE
            binding.recyclerViewPayments.visibility = View.VISIBLE
        }
    }

    // =============== Dialogs ===============

    @SuppressLint("MissingInflatedId")
    private fun showAddPaymentDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_payment, null)

        val etAmount = dialogView.findViewById<android.widget.EditText>(R.id.etAmount)
        val etPaymentDate = dialogView.findViewById<android.widget.EditText>(R.id.etPaymentDate)
        val etDescription = dialogView.findViewById<android.widget.EditText>(R.id.etDescription)
        val spEmployee = dialogView.findViewById<Spinner>(R.id.spEmployee)
        val spPaymentType = dialogView.findViewById<Spinner>(R.id.spPaymentType)

        // Календарь для выбора даты
        etPaymentDate.setOnClickListener {
            showDatePickerDialog { selectedDate ->
                val dateStr = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(selectedDate)
                etPaymentDate.setText(dateStr)
            }
        }

        // Загрузка сотрудников в Spinner
        loadEmployeesForSpinner(spEmployee)

        // Загрузка типов платежей в Spinner
        loadPaymentTypesForSpinner(spPaymentType)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Добавить платеж")
            .setView(dialogView)
            .setPositiveButton("Добавить") { dialog, _ ->
                val amountStr = etAmount.text.toString().trim()
                val paymentDate = etPaymentDate.text.toString().trim()
                val description = etDescription.text.toString().trim()

                if (amountStr.isEmpty() || paymentDate.isEmpty()) {
                    Toast.makeText(this, "Сумма и дата обязательны", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val amount = amountStr.toDoubleOrNull() ?: run {
                    Toast.makeText(this, "Сумма должна быть числом", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val employeePosition = spEmployee.selectedItemPosition
                val paymentTypePosition = spPaymentType.selectedItemPosition

                if (employeePosition < 0) {
                    Toast.makeText(this, "Выберите сотрудника", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                if (paymentTypePosition < 0) {
                    Toast.makeText(this, "Выберите тип платежа", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val employeeId = getEmployeeIdFromSpinner(spEmployee, employeePosition)
                val paymentTypeId = getPaymentTypeIdFromSpinner(spPaymentType, paymentTypePosition)

                if (employeeId == null || paymentTypeId == null) {
                    Toast.makeText(this, "Ошибка получения данных", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                addPayment(amount, paymentDate, description, employeeId, paymentTypeId)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .create()

        dialog.show()
    }

    @SuppressLint("MissingInflatedId")
    private fun showEditPaymentDialog(paymentItem: Payment) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_payment, null)

        val etAmount = dialogView.findViewById<android.widget.EditText>(R.id.etAmount)
        val etPaymentDate = dialogView.findViewById<android.widget.EditText>(R.id.etPaymentDate)
        val etDescription = dialogView.findViewById<android.widget.EditText>(R.id.etDescription)
        val spEmployee = dialogView.findViewById<Spinner>(R.id.spEmployee)
        val spPaymentType = dialogView.findViewById<Spinner>(R.id.spPaymentType)

        // Календарь для выбора даты
        etPaymentDate.setOnClickListener {
            showDatePickerDialog { selectedDate ->
                val dateStr = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(selectedDate)
                etPaymentDate.setText(dateStr)
            }
        }

        etAmount.setText(paymentItem.amount.toString())
        etPaymentDate.setText(paymentItem.paymentDate)
        etDescription.setText(paymentItem.description ?: "")

        // Загрузка сотрудников в Spinner с установкой выбранного
        loadEmployeesForSpinner(spEmployee) {
            val employees = spEmployee.tag as? List<Pair<Int, String>>
            employees?.forEachIndexed { index, pair ->
                if (pair.first == paymentItem.employeeId) {
                    spEmployee.setSelection(index)
                }
            }
        }

        // Загрузка типов платежей в Spinner с установкой выбранного
        loadPaymentTypesForSpinner(spPaymentType) {
            val types = spPaymentType.tag as? List<Pair<Int, String>>
            types?.forEachIndexed { index, pair ->
                if (pair.first == paymentItem.paymentTypeId) {
                    spPaymentType.setSelection(index)
                }
            }
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Редактировать платеж")
            .setView(dialogView)
            .setPositiveButton("Сохранить") { dialog, _ ->
                val amountStr = etAmount.text.toString().trim()
                val paymentDate = etPaymentDate.text.toString().trim()
                val description = etDescription.text.toString().trim()

                if (amountStr.isEmpty() || paymentDate.isEmpty()) {
                    Toast.makeText(this, "Сумма и дата обязательны", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val amount = amountStr.toDoubleOrNull() ?: run {
                    Toast.makeText(this, "Сумма должна быть числом", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val employeePosition = spEmployee.selectedItemPosition
                val paymentTypePosition = spPaymentType.selectedItemPosition

                if (employeePosition < 0) {
                    Toast.makeText(this, "Выберите сотрудника", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                if (paymentTypePosition < 0) {
                    Toast.makeText(this, "Выберите тип платежа", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val employeeId = getEmployeeIdFromSpinner(spEmployee, employeePosition)
                val paymentTypeId = getPaymentTypeIdFromSpinner(spPaymentType, paymentTypePosition)

                if (employeeId == null || paymentTypeId == null) {
                    Toast.makeText(this, "Ошибка получения данных", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                updatePayment(
                    paymentItem.id,
                    amount,
                    paymentDate,
                    description,
                    employeeId,
                    paymentTypeId
                )
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .create()

        dialog.show()
    }

    private fun showPaymentActionsDialog(paymentItem: Payment) {
        val options = arrayOf("Редактировать", "Удалить")
        AlertDialog.Builder(this)
            .setTitle("Платеж от ${paymentItem.paymentDate}")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showEditPaymentDialog(paymentItem)
                    1 -> showDeleteConfirmationDialog(paymentItem)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showDeleteConfirmationDialog(paymentItem: Payment) {
        AlertDialog.Builder(this)
            .setTitle("Подтверждение удаления")
            .setMessage("Вы уверены, что хотите удалить платеж на сумму ${paymentItem.amount} от ${paymentItem.paymentDate}?")
            .setPositiveButton("Удалить") { dialog, _ ->
                deletePayment(paymentItem.id)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    // =============== CRUD ===============

    private fun addPayment(
        amount: Double,
        paymentDate: String, // Приходит в формате "дд.мм.гггг"
        description: String?,
        employeeId: Int,
        paymentTypeId: Int
    ) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                // Конвертируем строку в java.sql.Date
                val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
                val parsedDate = dateFormat.parse(paymentDate)
                val sqlDate = java.sql.Date(parsedDate.time)

                val stmt = conn.prepareStatement("""
                INSERT INTO payments (employee_id, payment_type_id, amount, payment_date, description) 
                VALUES (?, ?, ?, ?, ?)
            """.trimIndent())

                stmt.setInt(1, employeeId)
                stmt.setInt(2, paymentTypeId)
                stmt.setDouble(3, amount)
                stmt.setDate(4, sqlDate) // Используем setDate вместо setString
                stmt.setString(5, description)

                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@PaymentsListActivity, "Платеж добавлен", Toast.LENGTH_SHORT).show()
                    loadPayments()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@PaymentsListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("PaymentsListActivity", "Ошибка добавления платежа", e)
                }
            }
        }
    }

    private fun updatePayment(
        id: Int,
        amount: Double,
        paymentDate: String,
        description: String?,
        employeeId: Int,
        paymentTypeId: Int
    ) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                // Конвертируем строку в java.sql.Date
                val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
                val parsedDate = dateFormat.parse(paymentDate)
                val sqlDate = java.sql.Date(parsedDate.time)

                val stmt = conn.prepareStatement("""
                UPDATE payments SET 
                    employee_id = ?, payment_type_id = ?, amount = ?, payment_date = ?, description = ?
                WHERE id = ?
            """.trimIndent())

                stmt.setInt(1, employeeId)
                stmt.setInt(2, paymentTypeId)
                stmt.setDouble(3, amount)
                stmt.setDate(4, sqlDate) // Используем setDate вместо setString
                stmt.setString(5, description)
                stmt.setInt(6, id)

                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@PaymentsListActivity, "Платеж обновлён", Toast.LENGTH_SHORT).show()
                    loadPayments()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@PaymentsListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("PaymentsListActivity", "Ошибка обновления платежа", e)
                }
            }
        }
    }



    private fun deletePayment(id: Int) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val stmt = conn.prepareStatement("DELETE FROM payments WHERE id = ?")
                stmt.setInt(1, id)
                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@PaymentsListActivity, "Платеж удалён", Toast.LENGTH_SHORT).show()
                    loadPayments()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@PaymentsListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadPayments()
    }

    // =============== Вспомогательные методы ===============

    private fun loadEmployeesForSpinner(spinner: Spinner, onLoaded: (() -> Unit)? = null) {
        CoroutineScope(Dispatchers.IO).launch {
            val employees = mutableListOf<Pair<Int, String>>()
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )
                val stmt = conn.createStatement()
                val rs = stmt.executeQuery("""
                    SELECT id, first_name, last_name, middle_name 
                    FROM employees 
                    ORDER BY last_name, first_name
                """.trimIndent())

                while (rs.next()) {
                    val firstName = rs.getString("first_name") ?: ""
                    val lastName = rs.getString("last_name") ?: ""
                    val middleName = rs.getString("middle_name") ?: ""

                    val fio = "$lastName $firstName ${middleName.takeIf { it.isNotEmpty() } ?: ""}".trim()
                    employees.add(rs.getInt("id") to fio)
                }
                rs.close()
                stmt.close()
                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            withContext(Dispatchers.Main) {
                val employeeNames = employees.map { it.second }.toTypedArray()
                val adapter = ArrayAdapter(
                    this@PaymentsListActivity,
                    android.R.layout.simple_spinner_item,
                    employeeNames
                )
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                spinner.adapter = adapter

                spinner.tag = employees
                onLoaded?.invoke()
            }
        }
    }

    private fun loadEmployeesForFilterSpinner(spinner: Spinner) {
        CoroutineScope(Dispatchers.IO).launch {
            val employees = mutableListOf("Все сотрудники")
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )
                val stmt = conn.createStatement()
                val rs = stmt.executeQuery("""
                    SELECT DISTINCT CONCAT(e.last_name, ' ', e.first_name, ' ', COALESCE(e.middle_name, '')) AS employee_fio
                    FROM employees e
                    JOIN payments p ON e.id = p.employee_id
                    ORDER BY employee_fio
                """.trimIndent())

                while (rs.next()) {
                    employees.add(rs.getString("employee_fio").trim())
                }
                rs.close()
                stmt.close()
                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            withContext(Dispatchers.Main) {
                val adapter = ArrayAdapter(
                    this@PaymentsListActivity,
                    android.R.layout.simple_spinner_item,
                    employees
                )
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                spinner.adapter = adapter
            }
        }
    }

    private fun loadPaymentTypesForSpinner(spinner: Spinner, onLoaded: (() -> Unit)? = null) {
        CoroutineScope(Dispatchers.IO).launch {
            val types = mutableListOf<Pair<Int, String>>()
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )
                val stmt = conn.createStatement()
                val rs = stmt.executeQuery("SELECT id, name FROM payment_types ORDER BY name")

                while (rs.next()) {
                    types.add(rs.getInt("id") to rs.getString("name"))
                }
                rs.close()
                stmt.close()
                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            withContext(Dispatchers.Main) {
                val typeNames = types.map { it.second }.toTypedArray()
                val adapter = ArrayAdapter(
                    this@PaymentsListActivity,
                    android.R.layout.simple_spinner_item,
                    typeNames
                )
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                spinner.adapter = adapter

                spinner.tag = types
                onLoaded?.invoke()
            }
        }
    }

    private fun loadPaymentTypesForFilterSpinner(spinner: Spinner) {
        CoroutineScope(Dispatchers.IO).launch {
            val types = mutableListOf("Все типы")
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )
                val stmt = conn.createStatement()
                val rs = stmt.executeQuery("SELECT DISTINCT name FROM payment_types ORDER BY name")

                while (rs.next()) {
                    types.add(rs.getString("name"))
                }
                rs.close()
                stmt.close()
                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            withContext(Dispatchers.Main) {
                val adapter = ArrayAdapter(
                    this@PaymentsListActivity,
                    android.R.layout.simple_spinner_item,
                    types
                )
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                spinner.adapter = adapter
            }
        }
    }

    // Получение ID из Spinner
    private fun getEmployeeIdFromSpinner(spinner: Spinner, position: Int): Int? {
        val employees = spinner.tag as? List<Pair<Int, String>>
        return employees?.getOrNull(position)?.first
    }

    private fun getPaymentTypeIdFromSpinner(spinner: Spinner, position: Int): Int? {
        val types = spinner.tag as? List<Pair<Int, String>>
        return types?.getOrNull(position)?.first
    }

    private fun showDatePickerDialog(onDateSelected: (Date) -> Unit) {
        val calendar = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, year, month, day ->
                val selectedCalendar = Calendar.getInstance()
                selectedCalendar.set(year, month, day)
                onDateSelected(selectedCalendar.time)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }
}