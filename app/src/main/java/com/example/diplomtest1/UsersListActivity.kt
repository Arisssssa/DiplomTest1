package com.example.diplomtest1

import android.annotation.SuppressLint
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.diplomtest1.databinding.ActivityUsersListBinding
import com.example.diplomtest1.model.Users // ← ИЗМЕНЕНО: Users
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.*

class UsersListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUsersListBinding
    private lateinit var usersAdapter: UsersAdapter
    private val usersList = mutableListOf<Users>() // ← ИЗМЕНЕНО: Users
    private var userRoleId = 0 // 1-админ, 2-менеджер, 3-охранник

    // 🔍 Фильтр и поиск
    private var currentFilter: FilterOption = FilterOption.ALL
    private var fullUserList = mutableListOf<Users>() // ← ИЗМЕНЕНО: Users

    enum class FilterOption {
        ALL,
        ADMIN,      // role_id = 1
        MANAGER,    // role_id = 2
        SECURITY    // role_id = 3
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUsersListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        userRoleId = intent.getIntExtra("role_id", 0)
        Log.d("UsersListActivity", "User role ID: $userRoleId")

        setupRecyclerView()
        setupAddButton()
        setupSearchAndFilters()
        loadUsers()

        binding.toolbar.setNavigationOnClickListener {
            onBackPressed()
        }
    }

    private fun setupRecyclerView() {
        usersAdapter = UsersAdapter(
            users = usersList,
            userRoleId = userRoleId
        ) { userItem ->
            if (userRoleId == 1 || userRoleId == 2) {
                showUserActionsDialog(userItem)
            }
        }

        binding.recyclerViewUsers.apply {
            layoutManager = LinearLayoutManager(this@UsersListActivity)
            adapter = usersAdapter
        }
    }

    private fun setupAddButton() {
        if (userRoleId == 1 || userRoleId == 2) {
            binding.btnAddUser.visibility = View.VISIBLE
            binding.btnAddUser.setOnClickListener {
                showAddUserDialog()
            }
        } else {
            binding.btnAddUser.visibility = View.GONE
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

        binding.btnFilter.setOnClickListener {
            val options = arrayOf("Все", "Администраторы", "Менеджеры", "Охранники")
            val currentIndex = when (currentFilter) {
                FilterOption.ALL -> 0
                FilterOption.ADMIN -> 1
                FilterOption.MANAGER -> 2
                FilterOption.SECURITY -> 3
            }

            AlertDialog.Builder(this)
                .setTitle("Фильтр по роли")
                .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                    currentFilter = when (which) {
                        0 -> FilterOption.ALL
                        1 -> FilterOption.ADMIN
                        2 -> FilterOption.MANAGER
                        3 -> FilterOption.SECURITY
                        else -> FilterOption.ALL
                    }
                    applyFilters()
                    dialog.dismiss()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
    }

    private fun loadUsers() {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val stmt = conn.createStatement()
                // ⬇ JOIN с employees, чтобы получить ФИО
                val rs = stmt.executeQuery("""
                SELECT 
                    u.id, u.login, u.email, u.phone, u.role_id, u.employee_id, u.created_at,
                    CONCAT(
                        e.last_name, ' ',
                        IF(e.first_name != '', CONCAT(LEFT(e.first_name, 1), '.'), ''),
                        IF(e.middle_name != '', CONCAT(LEFT(e.middle_name, 1), '.'), '')
                    ) AS employee_fio
                FROM users u
                LEFT JOIN employees e ON u.employee_id = e.id
                ORDER BY u.login
            """.trimIndent())

                fullUserList.clear()
                while (rs.next()) {
                    val createdAt = rs.getTimestamp("created_at")?.let { ts ->
                        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(ts)
                    }

                    fullUserList.add(Users(
                        id = rs.getInt("id"),
                        login = rs.getString("login"),
                        email = rs.getString("email"),
                        phone = rs.getString("phone"),
                        roleId = rs.getInt("role_id"),
                        employeeId = rs.getObject("employee_id") as? Int,
                        employeeFio = rs.getString("employee_fio"), // ← ФИО!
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
                    Toast.makeText(this@UsersListActivity, "Ошибка загрузки: ${e.message}", Toast.LENGTH_LONG).show()
                    e.printStackTrace()
                }
            }
        }
    }

    private fun applyFilters() {
        var filtered = fullUserList.toMutableList()

        // 🔍 Поиск
        val query = binding.etSearch.text.toString().lowercase().trim()
        if (query.isNotEmpty()) {
            filtered = filtered.filter { user ->
                user.login.lowercase().contains(query) ||
                        user.email.lowercase().contains(query) ||
                        (user.phone?.lowercase()?.contains(query) ?: false)
            }.toMutableList()
        }

        // 🗂 Фильтр по роли
        filtered = when (currentFilter) {
            FilterOption.ALL -> filtered
            FilterOption.ADMIN -> filtered.filter { it.roleId == 1 }.toMutableList()
            FilterOption.MANAGER -> filtered.filter { it.roleId == 2 }.toMutableList()
            FilterOption.SECURITY -> filtered.filter { it.roleId == 3 }.toMutableList()
        }

        // 🖥 Обновление UI
        usersList.clear()
        usersList.addAll(filtered)
        usersAdapter.notifyDataSetChanged()
        updateEmptyState()
    }

    private fun updateEmptyState() {
        if (usersList.isEmpty()) {
            binding.emptyState.visibility = View.VISIBLE
            binding.recyclerViewUsers.visibility = View.GONE
        } else {
            binding.emptyState.visibility = View.GONE
            binding.recyclerViewUsers.visibility = View.VISIBLE
        }
    }

    // =============== Dialogs ===============



    @SuppressLint("MissingInflatedId")
    private fun showEditUserDialog(userItem: Users) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_user, null)

        val etLogin = dialogView.findViewById<EditText>(R.id.etLogin)
        val etEmail = dialogView.findViewById<EditText>(R.id.etEmail)
        val etPhone = dialogView.findViewById<EditText>(R.id.etPhone)
        val btnSelectRole = dialogView.findViewById<Button>(R.id.btnSelectRole)
        val tvSelectedRole = dialogView.findViewById<TextView>(R.id.tvSelectedRole)
        val btnSelectEmployee = dialogView.findViewById<Button>(R.id.btnSelectEmployee)
        val tvSelectedEmployee = dialogView.findViewById<TextView>(R.id.tvSelectedEmployee)

        // Заполняем текущими данными
        etLogin.setText(userItem.login)
        etEmail.setText(userItem.email)
        etPhone.setText(userItem.phone ?: "")

        // Устанавливаем роль
        val currentRoleText = when (userItem.roleId) {
            1 -> "Администратор"
            2 -> "Менеджер"
            3 -> "Охранник"
            else -> "Неизвестно"
        }
        tvSelectedRole.text = currentRoleText
        var selectedRoleId = userItem.roleId

        // Устанавливаем сотрудника
        tvSelectedEmployee.text = userItem.employeeFio ?: "Не выбран"
        var selectedEmployeeId = userItem.employeeId

        // Выбор роли
        btnSelectRole.setOnClickListener {
            val roles = arrayOf("Администратор", "Менеджер", "Охранник")
            AlertDialog.Builder(this)
                .setTitle("Выберите роль")
                .setItems(roles) { _, index ->
                    selectedRoleId = when (index) {
                        0 -> 1
                        1 -> 2
                        2 -> 3
                        else -> selectedRoleId
                    }
                    tvSelectedRole.text = roles[index]
                }
                .setNegativeButton("Отмена", null)
                .show()
        }

        // Выбор сотрудника
        btnSelectEmployee.setOnClickListener {
            showEmployeeSelectionDialog { id, fio ->
                selectedEmployeeId = id
                tvSelectedEmployee.text = fio ?: "Не выбран"
            }
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Редактировать пользователя")
            .setView(dialogView)
            .setPositiveButton("Сохранить") { _, _ ->
                val login = etLogin.text.toString().trim()
                val email = etEmail.text.toString().trim()
                val phone = etPhone.text.toString().trim()

                if (login.isEmpty()) {
                    Toast.makeText(this, "Логин обязателен", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                if (email.isEmpty()) {
                    Toast.makeText(this, "Email обязателен", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                // selectedRoleId всегда задан (изначально userItem.roleId)

                updateUser(userItem.id, login, email, phone, selectedRoleId, selectedEmployeeId)
            }
            .setNegativeButton("Отмена", null)
            .create()

        dialog.show()
    }

    private fun showUserActionsDialog(userItem: Users) { // ← ИЗМЕНЕНО: Users
        val options = arrayOf("Редактировать", "Удалить")
        AlertDialog.Builder(this)
            .setTitle("Пользователь: ${userItem.login}")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showEditUserDialog(userItem)
                    1 -> showDeleteConfirmationDialog(userItem)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showDeleteConfirmationDialog(userItem: Users) { // ← ИЗМЕНЕНО: Users
        AlertDialog.Builder(this)
            .setTitle("Подтверждение удаления")
            .setMessage("Вы уверены, что хотите удалить пользователя \"${userItem.login}\"?")
            .setPositiveButton("Удалить") { dialog, _ ->
                deleteUser(userItem.id)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    // =============== CRUD ===============

    private fun addUser(
        login: String,
        email: String,
        phone: String?,
        roleId: Int,
        employeeId: Int?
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
                    INSERT INTO users (login, email, phone, role_id, employee_id) 
                    VALUES (?, ?, ?, ?, ?)
                """.trimIndent())

                stmt.setString(1, login)
                stmt.setString(2, email)
                stmt.setString(3, phone)
                stmt.setInt(4, roleId)
                stmt.setObject(5, employeeId) // может быть null

                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UsersListActivity, "Пользователь добавлен", Toast.LENGTH_SHORT).show()
                    loadUsers()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@UsersListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun updateUser(
        id: Int,
        login: String,
        email: String,
        phone: String?,
        roleId: Int,
        employeeId: Int?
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
                    UPDATE users SET 
                        login = ?, email = ?, phone = ?, role_id = ?, employee_id = ?
                    WHERE id = ?
                """.trimIndent())

                stmt.setString(1, login)
                stmt.setString(2, email)
                stmt.setString(3, phone)
                stmt.setInt(4, roleId)
                stmt.setObject(5, employeeId)
                stmt.setInt(6, id)

                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UsersListActivity, "Пользователь обновлён", Toast.LENGTH_SHORT).show()
                    loadUsers()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@UsersListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun deleteUser(id: Int) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val stmt = conn.prepareStatement("DELETE FROM users WHERE id = ?")
                stmt.setInt(1, id)
                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UsersListActivity, "Пользователь удалён", Toast.LENGTH_SHORT).show()
                    loadUsers()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@UsersListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadUsers()
    }

    private fun showEmployeeSelectionDialog(
        onEmployeeSelected: (Int?, String?) -> Unit
    ) {
        // Загрузи список сотрудников
        CoroutineScope(Dispatchers.IO).launch {
            val employees = mutableListOf<Pair<Int, String>>() // (id, ФИО)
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
                    val fio = "${rs.getString("last_name")} " +
                            "${rs.getString("first_name").take(1).ifEmpty { "" }.ifBlank { "" }.padEnd(1, '.')}" +
                            "${rs.getString("middle_name").take(1).ifEmpty { "" }.ifBlank { "" }.padEnd(1, '.')}"
                    employees.add(rs.getInt("id") to fio.trim())
                }
                rs.close()
                stmt.close()
                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            withContext(Dispatchers.Main) {
                val names = employees.map { it.second }.toTypedArray()
                AlertDialog.Builder(this@UsersListActivity)
                    .setTitle("Выберите сотрудника")
                    .setItems(names) { _, index ->
                        val (id, fio) = employees[index]
                        onEmployeeSelected(id, fio)
                    }
                    .setNeutralButton("Не привязывать") { _, _ ->
                        onEmployeeSelected(null, null)
                    }
                    .setNegativeButton("Отмена", null)
                    .show()
            }
        }
    }
    @SuppressLint("MissingInflatedId")
    private fun showAddUserDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_user, null)

        val etLogin = dialogView.findViewById<EditText>(R.id.etLogin)
        val etEmail = dialogView.findViewById<EditText>(R.id.etEmail)
        val etPhone = dialogView.findViewById<EditText>(R.id.etPhone)
        val btnSelectRole = dialogView.findViewById<Button>(R.id.btnSelectRole)
        val tvSelectedRole = dialogView.findViewById<TextView>(R.id.tvSelectedRole)
        val btnSelectEmployee = dialogView.findViewById<Button>(R.id.btnSelectEmployee)
        val tvSelectedEmployee = dialogView.findViewById<TextView>(R.id.tvSelectedEmployee)

        var selectedRoleId: Int? = null
        var selectedEmployeeId: Int? = null
        var selectedEmployeeFio: String? = null

        // Выбор роли
        btnSelectRole.setOnClickListener {
            val roles = arrayOf("Администратор", "Менеджер", "Охранник")
            AlertDialog.Builder(this)
                .setTitle("Выберите роль")
                .setItems(roles) { _, index ->
                    selectedRoleId = when (index) {
                        0 -> 1
                        1 -> 2
                        2 -> 3
                        else -> null
                    }
                    tvSelectedRole.text = roles[index]
                }
                .setNegativeButton("Отмена", null)
                .show()
        }

        // Выбор сотрудника
        btnSelectEmployee.setOnClickListener {
            showEmployeeSelectionDialog { id, fio ->
                selectedEmployeeId = id
                selectedEmployeeFio = fio
                tvSelectedEmployee.text = fio ?: "Не выбран"
            }
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Добавить пользователя")
            .setView(dialogView)
            .setPositiveButton("Добавить") { _, _ ->
                val login = etLogin.text.toString().trim()
                val email = etEmail.text.toString().trim()
                val phone = etPhone.text.toString().trim()

                if (login.isEmpty()) {
                    Toast.makeText(this, "Логин обязателен", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                if (email.isEmpty()) {
                    Toast.makeText(this, "Email обязателен", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                if (selectedRoleId == null) {
                    Toast.makeText(this, "Выберите роль", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                addUser(login, email, phone, selectedRoleId!!, selectedEmployeeId)
            }
            .setNegativeButton("Отмена", null)
            .create()

        dialog.show()
    }

}