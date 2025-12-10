package com.example.diplomtest1

import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.diplomtest1.databinding.ActivityDashboardBinding
import com.github.mikephil.charting.animation.Easing
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.PercentFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.text.NumberFormat
import java.util.Locale

data class PaymentStat(
    val typeName: String,
    val totalAmount: Double,
    val count: Int,
    val percentage: Float
)

class DashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDashboardBinding
    private val paymentStats = mutableListOf<PaymentStat>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupButtons()
        loadDashboardData()
    }

    private fun setupToolbar() {
        binding.toolbar.title = "Дашборд платежей"
        // УБЕРИ ЭТУ СТРОКУ: setSupportActionBar(binding.toolbar)
        // УБЕРИ ЭТИ ДВЕ СТРОКИ:
        // supportActionBar?.setDisplayHomeAsUpEnabled(true)
        // supportActionBar?.setDisplayShowHomeEnabled(true)

        // Вместо этого настрой кнопку назад в самом Toolbar
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupButtons() {
        binding.btnRefresh.setOnClickListener {
            loadDashboardData()
        }

        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun loadDashboardData() {
        binding.progressBar.visibility = android.view.View.VISIBLE
        binding.pieChart.clear()
        binding.statsContainer.removeAllViews()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                loadPaymentStats()
                loadSummaryStats()

                withContext(Dispatchers.Main) {
                    updateCharts()
                    binding.progressBar.visibility = android.view.View.GONE
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = android.view.View.GONE
                    Toast.makeText(
                        this@DashboardActivity,
                        "Ошибка загрузки: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                    e.printStackTrace()
                }
            }
        }
    }

    private fun loadPaymentStats() {
        paymentStats.clear()

        val conn = DriverManager.getConnection(
            DatabaseConfig.URL,
            DatabaseConfig.USER,
            DatabaseConfig.PASS
        )

        try {
            val stmt = conn.createStatement()
            val rs = stmt.executeQuery("""
                SELECT 
                    pt.name as type_name,
                    SUM(p.amount) as total_amount,
                    COUNT(p.id) as payment_count
                FROM payments p
                JOIN payment_types pt ON p.payment_type_id = pt.id
                WHERE p.payment_date >= DATE_SUB(CURDATE(), INTERVAL 30 DAY)
                GROUP BY pt.name
                ORDER BY total_amount DESC
            """.trimIndent())

            var totalAmount = 0.0
            val tempStats = mutableListOf<PaymentStat>()

            while (rs.next()) {
                val typeName = rs.getString("type_name")
                val amount = rs.getDouble("total_amount")
                val count = rs.getInt("payment_count")
                totalAmount += amount
                tempStats.add(PaymentStat(typeName, amount, count, 0f))
            }

            // Рассчитываем проценты
            tempStats.forEach { stat ->
                val percentage = if (totalAmount > 0) (stat.totalAmount / totalAmount * 100).toFloat() else 0f
                paymentStats.add(PaymentStat(stat.typeName, stat.totalAmount, stat.count, percentage))
            }

            rs.close()
            stmt.close()
        } finally {
            conn.close()
        }
    }

    private suspend fun loadSummaryStats() {
        val conn = DriverManager.getConnection(
            DatabaseConfig.URL,
            DatabaseConfig.USER,
            DatabaseConfig.PASS
        )

        try {
            val stmt = conn.createStatement()
            val rs = stmt.executeQuery("""
                SELECT 
                    COUNT(DISTINCT p.employee_id) as employees_count,
                    COUNT(p.id) as total_payments,
                    SUM(p.amount) as total_amount,
                    AVG(p.amount) as avg_payment,
                    MAX(p.amount) as max_payment,
                    MIN(p.amount) as min_payment
                FROM payments p
                WHERE p.payment_date >= DATE_SUB(CURDATE(), INTERVAL 30 DAY)
            """.trimIndent())

            if (rs.next()) {
                withContext(Dispatchers.Main) {
                    val nf = NumberFormat.getNumberInstance(Locale.getDefault())
                    nf.maximumFractionDigits = 2

                    binding.tvEmployeesCount.text = rs.getInt("employees_count").toString()
                    binding.tvTotalPayments.text = rs.getInt("total_payments").toString()

                    val totalAmount = rs.getDouble("total_amount")
                    val avgPayment = rs.getDouble("avg_payment")
                    val maxPayment = rs.getDouble("max_payment")
                    val minPayment = rs.getDouble("min_payment")

                    binding.tvTotalAmount.text = "${nf.format(totalAmount)} ₽"
                    binding.tvAvgPayment.text = "${nf.format(avgPayment)} ₽"
                    binding.tvMaxPayment.text = "${nf.format(maxPayment)} ₽"
                    binding.tvMinPayment.text = "${nf.format(minPayment)} ₽"
                }
            }

            rs.close()
            stmt.close()
        } finally {
            conn.close()
        }
    }

    private fun updateCharts() {
        setupPieChart()
        setupStatsList()
    }

    private fun setupPieChart() {
        if (paymentStats.isEmpty()) {
            binding.pieChart.setNoDataText("Нет данных за выбранный период")
            binding.pieChart.setNoDataTextColor(Color.GRAY)
            return
        }

        val entries = mutableListOf<PieEntry>()
        val colors = mutableListOf<Int>()

        val colorPalette = listOf(
            Color.parseColor("#4CAF50"),
            Color.parseColor("#2196F3"),
            Color.parseColor("#FF9800"),
            Color.parseColor("#E91E63"),
            Color.parseColor("#9C27B0"),
            Color.parseColor("#00BCD4"),
            Color.parseColor("#FF5722"),
            Color.parseColor("#795548"),
            Color.parseColor("#607D8B")
        )

        paymentStats.forEachIndexed { index, stat ->
            entries.add(PieEntry(stat.percentage, stat.typeName))
            colors.add(colorPalette[index % colorPalette.size])
        }

        val dataSet = PieDataSet(entries, "")
        dataSet.colors = colors
        dataSet.valueTextSize = 12f
        dataSet.valueTextColor = Color.WHITE
        dataSet.sliceSpace = 2f
        dataSet.selectionShift = 5f

        val data = PieData(dataSet)
        data.setValueFormatter(PercentFormatter())
        data.setValueTextSize(12f)
        data.setValueTextColor(Color.WHITE)

        binding.pieChart.data = data
        binding.pieChart.setUsePercentValues(true)
        binding.pieChart.description.isEnabled = false
        binding.pieChart.setDrawEntryLabels(false)
        binding.pieChart.setExtraOffsets(20f, 0f, 20f, 0f)
        binding.pieChart.isDrawHoleEnabled = true
        binding.pieChart.holeRadius = 40f
        binding.pieChart.transparentCircleRadius = 45f
        binding.pieChart.setHoleColor(Color.TRANSPARENT)
        binding.pieChart.setTransparentCircleColor(Color.WHITE)
        binding.pieChart.setTransparentCircleAlpha(110)

        binding.pieChart.centerText = "Типы\nплатежей"
        binding.pieChart.setCenterTextSize(16f)
        binding.pieChart.setCenterTextColor(Color.parseColor("#2E7D32"))

        binding.pieChart.legend.isEnabled = true
        binding.pieChart.legend.textSize = 12f
        binding.pieChart.legend.verticalAlignment = Legend.LegendVerticalAlignment.BOTTOM
        binding.pieChart.legend.horizontalAlignment = Legend.LegendHorizontalAlignment.CENTER
        binding.pieChart.legend.orientation = Legend.LegendOrientation.HORIZONTAL
        binding.pieChart.legend.setDrawInside(false)

        binding.pieChart.animateY(1400, Easing.EaseInOutQuad)
        binding.pieChart.invalidate()
    }

    private fun setupStatsList() {
        binding.statsContainer.removeAllViews()

        if (paymentStats.isEmpty()) {
            val emptyView = android.widget.TextView(this).apply {
                text = "Нет данных для отображения"
                setTextColor(Color.GRAY)
                textSize = 16f
                gravity = android.view.Gravity.CENTER
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 32, 0, 0)
                }
            }
            binding.statsContainer.addView(emptyView)
            return
        }

        val nf = NumberFormat.getNumberInstance(Locale.getDefault())
        nf.maximumFractionDigits = 2

        paymentStats.forEach { stat ->
            val itemView = layoutInflater.inflate(R.layout.item_payment_stat, null)

            itemView.findViewById<android.widget.TextView>(R.id.tvTypeName).text = stat.typeName
            itemView.findViewById<android.widget.TextView>(R.id.tvAmount).text = "${nf.format(stat.totalAmount)} ₽"
            itemView.findViewById<android.widget.TextView>(R.id.tvCount).text = "${stat.count} платежей"
            itemView.findViewById<android.widget.TextView>(R.id.tvPercentage).text = "${String.format("%.1f", stat.percentage)}%"

            val progressBar = itemView.findViewById<android.widget.ProgressBar>(R.id.progressBar)
            progressBar.max = 100
            progressBar.progress = stat.percentage.toInt()

            binding.statsContainer.addView(itemView)
        }
    }
}