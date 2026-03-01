package com.example.diplomtest1
//ГЛАВНЫЕ НАРЯДЫ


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
import com.example.diplomtest1.databinding.ActivityChangesListBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.*

class ChangesListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChangesListBinding
    private lateinit var changesAdapter: ChangeAdapter
    private val changesList = mutableListOf<Change>()
    private var userRoleId = 0 // 1-админ, 2-менеджер
    private var employeeList = mutableListOf<SpinnerItem>()
    private var objectList = mutableListOf<SpinnerItem>()
    private var currentSortOrder = SortOrder.BY_START_DATE_ASC
    private var currentFilterStatus: String? = null // null = все ИЛИ ФИЛЬТР ИНАЧЕ БУДЕТ

    companion object {
        private val mysqlDateTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        private val uiDateTimeFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
    }

    enum class SortOrder {
        BY_START_DATE_ASC,
        BY_START_DATE_DESC,
        BY_EMPLOYEE_ASC,
        BY_STATUS_ASC
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChangesListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        userRoleId = intent.getIntExtra("role_id", 0)
        Log.d("ChangesListActivity", "User role ID: $userRoleId")

        if (userRoleId != 1 && userRoleId != 2) {
            Toast.makeText(this, "Доступ запрещён", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupRecyclerView()
        setupAddButton()
        setupSearchAndFilters()

        loadEmployeesForSpinner()
        loadObjectsForSpinner()
        loadChanges()

        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupRecyclerView() {
        changesAdapter = ChangeAdapter(
            changes = emptyList(),
            userRoleId = userRoleId
        ) { changeItem ->
            showChangeActionsDialog(changeItem)
        }

        binding.recyclerViewChanges.layoutManager = LinearLayoutManager(this)
        binding.recyclerViewChanges.adapter = changesAdapter
    }
//КНОПКА ДОБАВЛЕНИЯ
    private fun setupAddButton() {
        binding.btnAddChange.visibility = View.VISIBLE
        binding.btnAddChange.setOnClickListener {
            showAddChangeDialog()
        }
    }
//ПОИСК И ФИЛЬТРЫ
    private fun setupSearchAndFilters() {
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                applyFiltersAndSort()
            }
        })

        binding.btnSort.setOnClickListener {
            val options = arrayOf("По дате ↑", "По дате ↓", "По ФИО", "По статусу")
            AlertDialog.Builder(this)
                .setTitle("Сортировка")
                .setItems(options) { _, which ->
                    currentSortOrder = when (which) {
                        0 -> SortOrder.BY_START_DATE_ASC
                        1 -> SortOrder.BY_START_DATE_DESC
                        2 -> SortOrder.BY_EMPLOYEE_ASC
                        3 -> SortOrder.BY_STATUS_ASC
                        else -> SortOrder.BY_START_DATE_ASC
                    }
                    applyFiltersAndSort()
                }
                .show()
        }

        binding.btnFilter.setOnClickListener {
            val statuses = resources.getStringArray(R.array.shift_statuses)
            val allOption = "Все статусы"
            val options = arrayOf(allOption) + statuses

            val currentIndex = if (currentFilterStatus == null) {
                -1 // nothing selected
            } else {
                options.indexOf(currentFilterStatus)
            }

            AlertDialog.Builder(this)
                .setTitle("Фильтр по статусу")
                .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                    currentFilterStatus = if (which == 0) null else options[which]
                    applyFiltersAndSort()
                    dialog.dismiss()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
    }
//ГЛАВНЫЙ МЕТОД
    private fun loadChanges() {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val rs = conn.createStatement().executeQuery("""
                SELECT s.id,
                       s.employee_id,
                       s.object_id,
                       e.first_name,
                       e.last_name,
                       e.middle_name,
                       o.name AS object_name,
                       s.start_datetime,
                       s.end_datetime,
                       s.status,
                       s.notes,
                       s.created_at
                FROM shifts s
                JOIN employees e ON s.employee_id = e.id
                JOIN objects o ON s.object_id = o.id
                ORDER BY s.start_datetime DESC
                """.trimIndent())

                val tempList = mutableListOf<Change>()
                while (rs.next()) {
                    val firstName = rs.getString("first_name")
                    val lastName = rs.getString("last_name")
                    val middleName = rs.getString("middle_name") ?: ""
                    val employeeFullName = "$lastName $firstName $middleName".trim()
                    val objectName = rs.getString("object_name")

                    val startDatetime = rs.getTimestamp("start_datetime")?.let { uiDateTimeFormat.format(it) } ?: "—"
                    val endDatetime = rs.getTimestamp("end_datetime")?.let { uiDateTimeFormat.format(it) } ?: "—"
                    val createdAt = rs.getTimestamp("created_at")?.let { uiDateTimeFormat.format(it) } ?: "—"

                    tempList.add(
                        Change(
                            id = rs.getInt("id"),
                            employeeId = rs.getInt("employee_id"),
                            objectId = rs.getInt("object_id"),
                            employeeFullName = employeeFullName,
                            objectName = objectName,
                            startDatetime = startDatetime,
                            endDatetime = endDatetime,
                            status = rs.getString("status"),
                            notes = rs.getString("notes"),
                            createdAt = createdAt
                        )
                    )
                }

                rs.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    changesList.clear()
                    changesList.addAll(tempList)
                    applyFiltersAndSort()
                    binding.progressBar.visibility = View.GONE
                }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@ChangesListActivity, "Ошибка загрузки: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
//ГЛАВНЫЙ СОРТ И ФИЛЬТР
    private fun applyFiltersAndSort() {
        var filtered = changesList.toMutableList()
        val query = binding.etSearch.text.toString().lowercase().trim()
        if (query.isNotEmpty()) {
            filtered = filtered.filter { change ->
                change.employeeFullName.lowercase().contains(query) ||
                        change.objectName.lowercase().contains(query) ||
                        change.status.lowercase().contains(query) ||
                        change.startDatetime.lowercase().contains(query) ||
                        change.endDatetime.lowercase().contains(query)
            }.toMutableList()
        }
        if (currentFilterStatus != null) {
            filtered = filtered.filter { it.status == currentFilterStatus }.toMutableList()
        }
        filtered.sortWith(
            when (currentSortOrder) {
                SortOrder.BY_START_DATE_ASC -> compareBy { parseDateTime(it.startDatetime) }
                SortOrder.BY_START_DATE_DESC -> compareByDescending { parseDateTime(it.startDatetime) }
                SortOrder.BY_EMPLOYEE_ASC -> compareBy { it.employeeFullName }
                SortOrder.BY_STATUS_ASC -> compareBy { it.status }
            }
        )
        changesAdapter.updateChanges(filtered)
        binding.emptyState.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }
//НАСТРОЙКА ДАТЫ
    private fun parseDateTime(dateTimeStr: String): Date? {
        return try {
            // ИГНОР —
            if (dateTimeStr == "—") return null
            uiDateTimeFormat.parse(dateTimeStr)
        } catch (e: Exception) {
            null
        }
    }

//ЗАГРУЗКА РАБОТНИКОВ В КОМБОБОКС
    private fun loadEmployeesForSpinner() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )
                val rs = conn.createStatement().executeQuery("""
                    SELECT id, last_name, first_name, middle_name
                    FROM employees
                    ORDER BY last_name, first_name
                """.trimIndent())

                val tempList = mutableListOf<SpinnerItem>()
                while (rs.next()) {
                    val id = rs.getInt("id")
                    val lastName = rs.getString("last_name")
                    val firstName = rs.getString("first_name")
                    val middleName = rs.getString("middle_name") ?: ""
                    val fullName = "$lastName $firstName $middleName".trim()
                    tempList.add(SpinnerItem(id, fullName))
                }
                rs.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    employeeList.clear()
                    employeeList.addAll(tempList)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
//ЗАГРУЗКА ОБЪЕКТОВ В КОМБОБОКС
    private fun loadObjectsForSpinner() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )
                val rs = conn.createStatement().executeQuery("""
                    SELECT id, name
                    FROM objects
                    ORDER BY name
                """.trimIndent())

                val tempList = mutableListOf<SpinnerItem>()
                while (rs.next()) {
                    val id = rs.getInt("id")
                    val name = rs.getString("name")
                    tempList.add(SpinnerItem(id, name))
                }
                rs.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    objectList.clear()
                    objectList.addAll(tempList)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
//ПОКАЗАТЬ
    private fun showAddChangeDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_change, null)
        val spinnerEmployee = dialogView.findViewById<Spinner>(R.id.spinnerEmployee)
        val spinnerObject = dialogView.findViewById<Spinner>(R.id.spinnerObject)
        val spinnerStatus = dialogView.findViewById<Spinner>(R.id.spinnerStatus)
        val etStart = dialogView.findViewById<android.widget.EditText>(R.id.etStartDatetime)
        val etEnd = dialogView.findViewById<android.widget.EditText>(R.id.etEndDatetime)
        val etNotes = dialogView.findViewById<android.widget.EditText>(R.id.etNotes)
        val empAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, employeeList).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerEmployee.adapter = empAdapter

        val objAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, objectList).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerObject.adapter = objAdapter

        val statusArray = resources.getStringArray(R.array.shift_statuses)
        val statusAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, statusArray)
        statusAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerStatus.adapter = statusAdapter

        AlertDialog.Builder(this)
            .setTitle("Добавить смену")
            .setView(dialogView)
            .setPositiveButton("Добавить") { dialog, _ ->
                val empItem = spinnerEmployee.selectedItem as? SpinnerItem
                val objItem = spinnerObject.selectedItem as? SpinnerItem
                val status = spinnerStatus.selectedItem.toString()
                val start = etStart.text.toString().trim()
                val end = etEnd.text.toString().trim()
                val notes = etNotes.text.toString().ifEmpty { null }

                if (empItem == null || objItem == null) {
                    Toast.makeText(this, "Выберите сотрудника и объект", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                if (start.isEmpty() || end.isEmpty()) {
                    Toast.makeText(this, "Укажите дату начала и окончания", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                addChange(empItem.id, objItem.id, start, end, status, notes)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
//ПОКАЗАТЬ РЕДАКТИРОВАНИЕ
    private fun showEditChangeDialog(change: Change) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_change, null)

        val spinnerEmployee = dialogView.findViewById<Spinner>(R.id.spinnerEmployee)
        val spinnerObject = dialogView.findViewById<Spinner>(R.id.spinnerObject)
        val spinnerStatus = dialogView.findViewById<Spinner>(R.id.spinnerStatus)
        val etStart = dialogView.findViewById<android.widget.EditText>(R.id.etStartDatetime)
        val etEnd = dialogView.findViewById<android.widget.EditText>(R.id.etEndDatetime)
        val etNotes = dialogView.findViewById<android.widget.EditText>(R.id.etNotes)

        val empAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, employeeList).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerEmployee.adapter = empAdapter

        val objAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, objectList).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerObject.adapter = objAdapter

        val statusArray = resources.getStringArray(R.array.shift_statuses)
        val statusAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, statusArray)
        statusAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerStatus.adapter = statusAdapter

        val empIndex = employeeList.indexOfFirst { it.id == change.employeeId }
        if (empIndex >= 0) spinnerEmployee.setSelection(empIndex)

        val objIndex = objectList.indexOfFirst { it.id == change.objectId }
        if (objIndex >= 0) spinnerObject.setSelection(objIndex)

        val statusIndex = statusArray.indexOf(change.status)
        if (statusIndex >= 0) spinnerStatus.setSelection(statusIndex)

        etStart.setText(change.startDatetime)
        etEnd.setText(change.endDatetime)
        etNotes.setText(change.notes)

        AlertDialog.Builder(this)
            .setTitle("Редактировать смену")
            .setView(dialogView)
            .setPositiveButton("Сохранить") { dialog, _ ->
                val empItem = spinnerEmployee.selectedItem as? SpinnerItem
                val objItem = spinnerObject.selectedItem as? SpinnerItem
                val status = spinnerStatus.selectedItem.toString()
                val start = etStart.text.toString().trim()
                val end = etEnd.text.toString().trim()
                val notes = etNotes.text.toString().ifEmpty { change.notes }

                if (empItem == null || objItem == null) {
                    Toast.makeText(this, "Выберите сотрудника и объект", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                if (start.isEmpty() || end.isEmpty()) {
                    Toast.makeText(this, "Укажите дату начала и окончания", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                updateChange(change.id, empItem.id, objItem.id, start, end, status, notes)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showChangeActionsDialog(change: Change) {
        val options = arrayOf("Редактировать", "Удалить")
        AlertDialog.Builder(this)
            .setTitle("Смена #${change.id}")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showEditChangeDialog(change)
                    1 -> showDeleteConfirm(change)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
//ПОКАЗАТЬ УАДЛЕНИЕ
    private fun showDeleteConfirm(change: Change) {
        AlertDialog.Builder(this)
            .setTitle("Удалить смену?")
            .setMessage("Смена №${change.id} будет удалена безвозвратно.")
            .setPositiveButton("Удалить") { dialog, _ ->
                deleteChange(change.id)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
//ДОБАВИТЬ
    private fun addChange(empId: Int, objId: Int, start: String, end: String, status: String, notes: String?) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val startParsed = uiDateTimeFormat.parse(start)
                val endParsed = uiDateTimeFormat.parse(end)
                val startMysql = mysqlDateTimeFormat.format(startParsed)
                val endMysql = mysqlDateTimeFormat.format(endParsed)

                val conn = DriverManager.getConnection(DatabaseConfig.URL, DatabaseConfig.USER, DatabaseConfig.PASS)
                val stmt = conn.prepareStatement(
                    "INSERT INTO shifts (employee_id, object_id, start_datetime, end_datetime, status, notes) VALUES (?, ?, ?, ?, ?, ?)"
                )
                stmt.setInt(1, empId)
                stmt.setInt(2, objId)
                stmt.setString(3, startMysql)
                stmt.setString(4, endMysql)
                stmt.setString(5, status)
                stmt.setString(6, notes)
                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ChangesListActivity, "Смена добавлена", Toast.LENGTH_SHORT).show()
                    loadChanges()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ChangesListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
//РЕДАКТИРОВАТЬ ИЛИ ОБНОВИТЬ
    private fun updateChange(id: Int, empId: Int, objId: Int, start: String, end: String, status: String, notes: String?) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val startParsed = uiDateTimeFormat.parse(start)
                val endParsed = uiDateTimeFormat.parse(end)
                val startMysql = mysqlDateTimeFormat.format(startParsed)
                val endMysql = mysqlDateTimeFormat.format(endParsed)

                val conn = DriverManager.getConnection(DatabaseConfig.URL, DatabaseConfig.USER, DatabaseConfig.PASS)
                val stmt = conn.prepareStatement(
                    "UPDATE shifts SET employee_id = ?, object_id = ?, start_datetime = ?, end_datetime = ?, status = ?, notes = ? WHERE id = ?"
                )
                stmt.setInt(1, empId)
                stmt.setInt(2, objId)
                stmt.setString(3, startMysql)
                stmt.setString(4, endMysql)
                stmt.setString(5, status)
                stmt.setString(6, notes)
                stmt.setInt(7, id)
                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ChangesListActivity, "Смена обновлена", Toast.LENGTH_SHORT).show()
                    loadChanges()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ChangesListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
//УДАЛИТЬ
    private fun deleteChange(id: Int) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(DatabaseConfig.URL, DatabaseConfig.USER, DatabaseConfig.PASS)
                val stmt = conn.prepareStatement("DELETE FROM shifts WHERE id = ?")
                stmt.setInt(1, id)
                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ChangesListActivity, "Смена удалена", Toast.LENGTH_SHORT).show()
                    loadChanges()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ChangesListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadChanges()
    }
}