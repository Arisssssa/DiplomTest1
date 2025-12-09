package com.example.diplomtest1

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityObjectsListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Получаем роль пользователя из Intent
        userRoleId = intent.getIntExtra("role_id", 0)

        setupRecyclerView()
        setupFloatingActionButton()
        loadObjects()
    }

    private fun setupRecyclerView() {
        objectsAdapter = ObjectsAdapter(objectsList, userRoleId,
            onEditClick = { objectItem ->
                showEditObjectDialog(objectItem)
            },
            onDeleteClick = { objectItem ->
                showDeleteConfirmationDialog(objectItem)
            }
        )

        binding.recyclerViewObjects.apply {
            layoutManager = LinearLayoutManager(this@ObjectsListActivity)
            adapter = objectsAdapter
        }
    }

    private fun setupFloatingActionButton() {
        // Показываем кнопку добавления только для админа и менеджера
        if (userRoleId == 1 || userRoleId == 2) {
            binding.fabAddObject.visibility = View.VISIBLE
            binding.fabAddObject.setOnClickListener {
                showAddObjectDialog()
            }
        } else {
            binding.fabAddObject.visibility = View.GONE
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

                val stmt = conn.createStatement()
                val rs = stmt.executeQuery("""
                    SELECT id, name, address, description, created_at 
                    FROM objects 
                    ORDER BY created_at DESC
                """.trimIndent())

                objectsList.clear()
                while (rs.next()) {
                    val createdAt = rs.getTimestamp("created_at")
                    val formattedDate = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                        .format(createdAt)

                    objectsList.add(SecurityObject(
                        id = rs.getInt("id"),
                        name = rs.getString("name"),
                        address = rs.getString("address"),
                        description = rs.getString("description"),
                        createdAt = formattedDate
                    ))
                }

                rs.close()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    objectsAdapter.notifyDataSetChanged()
                    updateEmptyState()
                    binding.progressBar.visibility = View.GONE
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(
                        this@ObjectsListActivity,
                        "Ошибка загрузки: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                    e.printStackTrace()
                }
            }
        }
    }

    private fun updateEmptyState() {
        if (objectsList.isEmpty()) {
            binding.emptyState.visibility = View.VISIBLE
            binding.recyclerViewObjects.visibility = View.GONE
        } else {
            binding.emptyState.visibility = View.GONE
            binding.recyclerViewObjects.visibility = View.VISIBLE
        }
    }

    private fun showAddObjectDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_object, null)

        val etName = dialogView.findViewById<TextView>(R.id.etObjectName)
        val etAddress = dialogView.findViewById<TextView>(R.id.etObjectAddress)
        val etDescription = dialogView.findViewById<TextView>(R.id.etObjectDescription)

        val dialog = AlertDialog.Builder(this)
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
            }
            .setNegativeButton("Отмена", null)
            .create()

        dialog.show()
    }

    private fun showEditObjectDialog(objectItem: SecurityObject) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_object, null)

        val etName = dialogView.findViewById<TextView>(R.id.etObjectName)
        val etAddress = dialogView.findViewById<TextView>(R.id.etObjectAddress)
        val etDescription = dialogView.findViewById<TextView>(R.id.etObjectDescription)

        etName.text = objectItem.name
        etAddress.text = objectItem.address
        etDescription.text = objectItem.description ?: ""

        val dialog = AlertDialog.Builder(this)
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
            }
            .setNegativeButton("Отмена", null)
            .create()

        dialog.show()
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
                    Toast.makeText(
                        this@ObjectsListActivity,
                        "Ошибка: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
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
                    Toast.makeText(
                        this@ObjectsListActivity,
                        "Ошибка: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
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
            }
            .setNegativeButton("Отмена", null)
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
                    Toast.makeText(
                        this@ObjectsListActivity,
                        "Ошибка: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadObjects()
    }
}

class ObjectsAdapter(
    private val objects: List<SecurityObject>,
    private val userRoleId: Int,
    private val onEditClick: (SecurityObject) -> Unit,
    private val onDeleteClick: (SecurityObject) -> Unit
) : RecyclerView.Adapter<ObjectsAdapter.ObjectViewHolder>() {

    class ObjectViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val cardView: LinearLayout = view.findViewById(R.id.cardObject)
        val tvName: TextView = view.findViewById(R.id.tvObjectName)
        val tvAddress: TextView = view.findViewById(R.id.tvObjectAddress)
        val tvDescription: TextView = view.findViewById(R.id.tvObjectDescription)
        val tvCreatedAt: TextView = view.findViewById(R.id.tvObjectCreatedAt)
        val btnEdit: Button = view.findViewById(R.id.btnEditObject)
        val btnDelete: Button = view.findViewById(R.id.btnDeleteObject)
        val layoutActions: LinearLayout = view.findViewById(R.id.layoutObjectActions)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ObjectViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_object, parent, false)
        return ObjectViewHolder(view)
    }

    override fun onBindViewHolder(holder: ObjectViewHolder, position: Int) {
        val objectItem = objects[position]

        holder.tvName.text = objectItem.name
        holder.tvAddress.text = objectItem.address
        holder.tvCreatedAt.text = "Добавлен: ${objectItem.createdAt}"

        if (!objectItem.description.isNullOrEmpty()) {
            holder.tvDescription.text = objectItem.description
            holder.tvDescription.visibility = View.VISIBLE
        } else {
            holder.tvDescription.visibility = View.GONE
        }

        // Показываем кнопки действий только для админа и менеджера
        if (userRoleId == 1 || userRoleId == 2) {
            holder.layoutActions.visibility = View.VISIBLE
            holder.btnEdit.setOnClickListener { onEditClick(objectItem) }
            holder.btnDelete.setOnClickListener { onDeleteClick(objectItem) }
        } else {
            holder.layoutActions.visibility = View.GONE
        }
    }

    override fun getItemCount() = objects.size
}