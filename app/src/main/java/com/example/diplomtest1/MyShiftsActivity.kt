package com.example.diplomtest1
//ДЛЯ ОХРАННИКА - МОИ СМЕНЫ 3 РОЛЬ



import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.*

data class Shift(
    val id: Int,
    val objectName: String,
    val startDateTime: Date,
    val endDateTime: Date,
    val status: String
)

class MyShiftsActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var adapter: ShiftAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_my_shifts)

        recyclerView = findViewById(R.id.recyclerViewShifts)
        progressBar = findViewById(R.id.progressBar)

        adapter = ShiftAdapter()
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        val userId = intent.getIntExtra("user_id", 0)
        if (userId > 0) {
            loadShifts(userId)
        } else {
            Toast.makeText(this, "Ошибка: не указан пользователь", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadShifts(userId: Int) {
        progressBar.visibility = View.VISIBLE
        recyclerView.visibility = View.GONE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                // Сначала получаем employee_id по user_id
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
                        progressBar.visibility = View.GONE
                        Toast.makeText(this@MyShiftsActivity, "Сотрудник не найден", Toast.LENGTH_SHORT).show()
                    }
                    conn.close()
                    return@launch
                }

                // Загружаем смены с названиями объектов
                val shiftStmt = conn.prepareStatement(
                    """
                    SELECT s.id, o.name AS object_name, 
                           s.start_datetime, s.end_datetime, s.status
                    FROM shifts s
                    JOIN objects o ON s.object_id = o.id
                    WHERE s.employee_id = ?
                    ORDER BY s.start_datetime DESC
                    """.trimIndent()
                )
                shiftStmt.setInt(1, employeeId)
                val shiftRs = shiftStmt.executeQuery()

                val shifts = mutableListOf<Shift>()
                while (shiftRs.next()) {
                    shifts.add(
                        Shift(
                            id = shiftRs.getInt("id"),
                            objectName = shiftRs.getString("object_name"),
                            startDateTime = shiftRs.getTimestamp("start_datetime"),
                            endDateTime = shiftRs.getTimestamp("end_datetime"),
                            status = shiftRs.getString("status")
                        )
                    )
                }

                shiftRs.close()
                shiftStmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    adapter.updateShifts(shifts)
                    progressBar.visibility = View.GONE
                    recyclerView.visibility = View.VISIBLE
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(this@MyShiftsActivity, "Ошибка загрузки: ${e.message}", Toast.LENGTH_LONG).show()
                    e.printStackTrace()
                }
            }
        }
    }
}

// Адаптер для RecyclerView
class ShiftAdapter : RecyclerView.Adapter<ShiftAdapter.ViewHolder>() {
    private val shifts = mutableListOf<Shift>()
    private val formatter = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())

    fun updateShifts(newShifts: List<Shift>) {
        shifts.clear()
        shifts.addAll(newShifts)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_shift, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(shifts[position])
    }

    override fun getItemCount() = shifts.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvObjectName = itemView.findViewById<TextView>(R.id.tvObjectName)
        private val tvDateTime = itemView.findViewById<TextView>(R.id.tvStartEnd)
        private val tvStatus = itemView.findViewById<TextView>(R.id.tvStatus)

        fun bind(shift: Shift) {
            tvObjectName.text = shift.objectName
            tvDateTime.text = "${formatter.format(shift.startDateTime)} – ${formatter.format(shift.endDateTime)}"
            tvStatus.text = when (shift.status) {
                "запланирован" -> "Запланирована"
                "выполнен" -> "Выполнена"
                "отменён" -> "Отменена"
                else -> shift.status
            }
        }
    }
}