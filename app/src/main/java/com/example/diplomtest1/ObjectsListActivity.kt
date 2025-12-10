package com.example.diplomtest1

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.diplomtest1.databinding.ActivityObjectsListBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.*

data class SecurityObject(
    val id: Int,
    val name: String,
    val address: String,
    val description: String?,
    val createdAt: String
)

class ObjectsListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityObjectsListBinding
    private lateinit var objectsAdapter: ObjectsAdapter
    private val objectsList = mutableListOf<SecurityObject>()
    private var userRoleId = 0 // 1-админ, 2-менеджер, 3-охранник

    // 🔍 Сортировка и фильтрация
    private var currentSortOrder = SortOrder.BY_CREATED_AT_DESC
    private var currentFilter: FilterOption = FilterOption.ALL

    enum class SortOrder {
        BY_CREATED_AT_ASC,
        BY_CREATED_AT_DESC,
        BY_NAME_ASC
    }

    enum class FilterOption {
        ALL,
        WITH_DESCRIPTION,
        WITHOUT_DESCRIPTION
    }

    private val dateFormatter = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityObjectsListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        userRoleId = intent.getIntExtra("role_id", 0)
        Log.d("ObjectsListActivity", "User role ID: $userRoleId")

        setupRecyclerView()
        setupAddButton()
        setupSearchAndFilters()

        loadObjects()

        binding.toolbar.setNavigationOnClickListener {
            onBackPressed()
        }
    }

    private fun setupRecyclerView() {
        objectsAdapter = ObjectsAdapter(
            objects = emptyList(),
            userRoleId = userRoleId
        ) { objectItem ->
            if (userRoleId == 1 || userRoleId == 2) {
                showObjectActionsDialog(objectItem)
            }
        }

        binding.recyclerViewObjects.apply {
            layoutManager = LinearLayoutManager(this@ObjectsListActivity)
            adapter = objectsAdapter
        }
    }

    private fun setupAddButton() {
        if (userRoleId == 1 || userRoleId == 2) {
            binding.btnAddObject.visibility = View.VISIBLE
            binding.btnAddObject.setOnClickListener {
                showAddObjectDialog()
            }
        } else {
            binding.btnAddObject.visibility = View.GONE
        }
    }

    // 🔍 НОВОЕ: Настройка поиска, сортировки и фильтрации
    private fun setupSearchAndFilters() {
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                applyFiltersAndSort()
            }
        })

        binding.btnSort.setOnClickListener {
            val options = arrayOf("По дате ↑", "По дате ↓", "По названию")
            AlertDialog.Builder(this)
                .setTitle("Сортировка")
                .setItems(options) { _, which ->
                    currentSortOrder = when (which) {
                        0 -> SortOrder.BY_CREATED_AT_ASC
                        1 -> SortOrder.BY_CREATED_AT_DESC
                        2 -> SortOrder.BY_NAME_ASC
                        else -> SortOrder.BY_CREATED_AT_DESC
                    }
                    applyFiltersAndSort()
                }
                .show()
        }

        binding.btnFilter.setOnClickListener {
            val options = arrayOf("Все объекты", "С описанием", "Без описания")
            val currentIndex = when (currentFilter) {
                FilterOption.ALL -> 0
                FilterOption.WITH_DESCRIPTION -> 1
                FilterOption.WITHOUT_DESCRIPTION -> 2
            }

            AlertDialog.Builder(this)
                .setTitle("Фильтр")
                .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                    currentFilter = when (which) {
                        0 -> FilterOption.ALL
                        1 -> FilterOption.WITH_DESCRIPTION
                        2 -> FilterOption.WITHOUT_DESCRIPTION
                        else -> FilterOption.ALL
                    }
                    applyFiltersAndSort()
                    dialog.dismiss()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
    }

    private fun loadObjects() {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val rs = conn.createStatement().executeQuery("""
                    SELECT id, name, address, description, created_at 
                    FROM objects 
                    ORDER BY created_at DESC
                """.trimIndent())

                val tempList = mutableListOf<SecurityObject>()
                while (rs.next()) {
                    val createdAt = rs.getTimestamp("created_at")
                    val formattedDate = dateFormatter.format(createdAt)

                    tempList.add(SecurityObject(
                        id = rs.getInt("id"),
                        name = rs.getString("name"),
                        address = rs.getString("address"),
                        description = rs.getString("description"),
                        createdAt = formattedDate
                    ))
                }

                rs.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    objectsList.clear()
                    objectsList.addAll(tempList)
                    applyFiltersAndSort()
                    binding.progressBar.visibility = View.GONE
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@ObjectsListActivity, "Ошибка загрузки: ${e.message}", Toast.LENGTH_LONG).show()
                    e.printStackTrace()
                }
            }
        }
    }

    // 🔍 НОВОЕ: Применение фильтров, поиска и сортировки
    private fun applyFiltersAndSort() {
        var filtered = objectsList.toMutableList()

        // Поиск
        val query = binding.etSearch.text.toString().lowercase().trim()
        if (query.isNotEmpty()) {
            filtered = filtered.filter { obj ->
                obj.name.lowercase().contains(query) ||
                        obj.address.lowercase().contains(query) ||
                        (obj.description?.lowercase()?.contains(query) ?: false)
            }.toMutableList()
        }

        // Фильтрация
        filtered = when (currentFilter) {
            FilterOption.ALL -> filtered
            FilterOption.WITH_DESCRIPTION -> filtered.filter { !it.description.isNullOrEmpty() }.toMutableList()
            FilterOption.WITHOUT_DESCRIPTION -> filtered.filter { it.description.isNullOrEmpty() }.toMutableList()
        }

        // Сортировка
        filtered.sortWith(
            when (currentSortOrder) {
                SortOrder.BY_CREATED_AT_ASC -> compareBy { parseDate(it.createdAt) }
                SortOrder.BY_CREATED_AT_DESC -> compareByDescending { parseDate(it.createdAt) }
                SortOrder.BY_NAME_ASC -> compareBy { it.name }
            }
        )

        // Обновление UI
        objectsAdapter.updateObjects(filtered)
        updateEmptyStateFiltered(filtered.isEmpty())
    }

    private fun parseDate(dateStr: String): Date? {
        return try {
            dateFormatter.parse(dateStr)
        } catch (e: Exception) {
            null
        }
    }

    private fun updateEmptyStateFiltered(isEmpty: Boolean) {
        if (isEmpty) {
            binding.emptyState.visibility = View.VISIBLE
            binding.recyclerViewObjects.visibility = View.GONE
        } else {
            binding.emptyState.visibility = View.GONE
            binding.recyclerViewObjects.visibility = View.VISIBLE
        }
    }

    // =============== ОСТАЛЬНОЙ КОД (без изменений) ===============

    private fun showObjectActionsDialog(objectItem: SecurityObject) {
        val options = arrayOf("Редактировать", "Удалить")
        AlertDialog.Builder(this)
            .setTitle(objectItem.name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showEditObjectDialog(objectItem)
                    1 -> showDeleteConfirmationDialog(objectItem)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showAddObjectDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_object, null)

        val etName = dialogView.findViewById<EditText>(R.id.etObjectName)
        val etAddress = dialogView.findViewById<EditText>(R.id.etObjectAddress)
        val etDescription = dialogView.findViewById<EditText>(R.id.etObjectDescription)

        AlertDialog.Builder(this)
            .setTitle("Добавить объект")
            .setView(dialogView)
            .setPositiveButton("Добавить") { dialog, _ ->
                val name = etName.text.toString().trim()
                val address = etAddress.text.toString().trim()
                val description = etDescription.text.toString().trim()

                if (name.isEmpty() || address.isEmpty()) {
                    Toast.makeText(this, "Название и адрес обязательны", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                addObject(name, address, if (description.isEmpty()) null else description)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showEditObjectDialog(objectItem: SecurityObject) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_object, null)

        val etName = dialogView.findViewById<EditText>(R.id.etObjectName)
        val etAddress = dialogView.findViewById<EditText>(R.id.etObjectAddress)
        val etDescription = dialogView.findViewById<EditText>(R.id.etObjectDescription)

        etName.setText(objectItem.name)
        etAddress.setText(objectItem.address)
        etDescription.setText(objectItem.description ?: "")

        AlertDialog.Builder(this)
            .setTitle("Редактировать объект")
            .setView(dialogView)
            .setPositiveButton("Сохранить") { dialog, _ ->
                val name = etName.text.toString().trim()
                val address = etAddress.text.toString().trim()
                val description = etDescription.text.toString().trim()

                if (name.isEmpty() || address.isEmpty()) {
                    Toast.makeText(this, "Название и адрес обязательны", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                updateObject(objectItem.id, name, address, if (description.isEmpty()) null else description)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun addObject(name: String, address: String, description: String?) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val stmt = conn.prepareStatement("""
                    INSERT INTO objects (name, address, description) 
                    VALUES (?, ?, ?)
                """.trimIndent())

                stmt.setString(1, name)
                stmt.setString(2, address)
                stmt.setString(3, description)

                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ObjectsListActivity, "Объект добавлен", Toast.LENGTH_SHORT).show()
                    loadObjects()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@ObjectsListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun updateObject(id: Int, name: String, address: String, description: String?) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val stmt = conn.prepareStatement("""
                    UPDATE objects 
                    SET name = ?, address = ?, description = ? 
                    WHERE id = ?
                """.trimIndent())

                stmt.setString(1, name)
                stmt.setString(2, address)
                stmt.setString(3, description)
                stmt.setInt(4, id)

                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ObjectsListActivity, "Объект обновлен", Toast.LENGTH_SHORT).show()
                    loadObjects()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@ObjectsListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showDeleteConfirmationDialog(objectItem: SecurityObject) {
        AlertDialog.Builder(this)
            .setTitle("Подтверждение удаления")
            .setMessage("Вы уверены, что хотите удалить объект \"${objectItem.name}\"?")
            .setPositiveButton("Удалить") { dialog, _ ->
                deleteObject(objectItem.id)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun deleteObject(id: Int) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                val stmt = conn.prepareStatement("DELETE FROM objects WHERE id = ?")
                stmt.setInt(1, id)
                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ObjectsListActivity, "Объект удален", Toast.LENGTH_SHORT).show()
                    loadObjects()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@ObjectsListActivity, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadObjects()
    }
}

// =============== АДАПТЕР ===============
class ObjectsAdapter(
    private var objects: List<SecurityObject> = emptyList(),
    private val userRoleId: Int,
    private val onCardClick: (SecurityObject) -> Unit
) : RecyclerView.Adapter<ObjectsAdapter.ObjectViewHolder>() {

    class ObjectViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tvObjectName)
        val tvAddress: TextView = view.findViewById(R.id.tvObjectAddress)
        val tvDescription: TextView = view.findViewById(R.id.tvObjectDescription)
        val tvCreatedAt: TextView = view.findViewById(R.id.tvObjectCreatedAt)
        val cardView: LinearLayout = view.findViewById(R.id.cardObject)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ObjectViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_object, parent, false)
        return ObjectViewHolder(view)
    }

    override fun onBindViewHolder(holder: ObjectViewHolder, position: Int) {
        val item = objects[position]
        holder.tvName.text = item.name
        holder.tvAddress.text = item.address
        holder.tvCreatedAt.text = "Добавлен: ${item.createdAt}"

        if (!item.description.isNullOrEmpty()) {
            holder.tvDescription.text = item.description
            holder.tvDescription.visibility = View.VISIBLE
        } else {
            holder.tvDescription.visibility = View.GONE
        }

        holder.cardView.setOnClickListener {
            onCardClick(item)
        }
    }

    override fun getItemCount() = objects.size

    // НОВОЕ: метод для обновления списка
    fun updateObjects(newObjects: List<SecurityObject>) {
        this.objects = newObjects
        notifyDataSetChanged()
    }
}