package com.example.diplomtest1

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class EditProfileActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_profile)

        // Get data passed from ProfileActivity
        val userId = intent.getIntExtra("user_id", 0)
        val currentLogin = intent.getStringExtra("login") ?: ""
        val currentEmail = intent.getStringExtra("email") ?: ""
        val currentPhone = intent.getStringExtra("phone") ?: ""
        val currentFirstName = intent.getStringExtra("first_name") ?: ""
        val currentLastName = intent.getStringExtra("last_name") ?: ""
        val currentMiddleName = intent.getStringExtra("middle_name") ?: ""

        // Populate fields
        findViewById<android.widget.EditText>(R.id.etEditLogin).setText(currentLogin)
        findViewById<android.widget.EditText>(R.id.etEditEmail).setText(currentEmail)
        findViewById<android.widget.EditText>(R.id.etEditPhone).setText(currentPhone)
        findViewById<android.widget.EditText>(R.id.etEditFirstName).setText(currentFirstName)
        findViewById<android.widget.EditText>(R.id.etEditLastName).setText(currentLastName)
        findViewById<android.widget.EditText>(R.id.etEditMiddleName).setText(currentMiddleName)

        findViewById<android.widget.Button>(R.id.btnSaveChanges).setOnClickListener {
            val newLogin = findViewById<android.widget.EditText>(R.id.etEditLogin).text.toString().trim()
            val newEmail = findViewById<android.widget.EditText>(R.id.etEditEmail).text.toString().trim()
            val newPhone = findViewById<android.widget.EditText>(R.id.etEditPhone).text.toString().trim()
            val newFirstName = findViewById<android.widget.EditText>(R.id.etEditFirstName).text.toString().trim()
            val newLastName = findViewById<android.widget.EditText>(R.id.etEditLastName).text.toString().trim()
            val newMiddleName = findViewById<android.widget.EditText>(R.id.etEditMiddleName).text.toString().trim()

            if (newLogin.isEmpty() || newEmail.isEmpty() || newPhone.isEmpty() ||
                newFirstName.isEmpty() || newLastName.isEmpty()) {
                Toast.makeText(this, "Заполните все обязательные поля", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Update in background
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val conn = DriverManager.getConnection(
                        DatabaseConfig.URL,
                        DatabaseConfig.USER,
                        DatabaseConfig.PASS
                    )

                    val stmt = conn.prepareStatement(
                        "UPDATE users SET login = ?, email = ?, phone = ?, first_name = ?, last_name = ?, middle_name = ? WHERE id = ?"
                    )
                    stmt.setString(1, newLogin)
                    stmt.setString(2, newEmail)
                    stmt.setString(3, newPhone)
                    stmt.setString(4, newFirstName)
                    stmt.setString(5, newLastName)
                    stmt.setString(6, newMiddleName)
                    stmt.setInt(7, userId)

                    val rowsAffected = stmt.executeUpdate()
                    stmt.close()
                    conn.close()

                    withContext(Dispatchers.Main) {
                        if (rowsAffected > 0) {
                            Toast.makeText(this@EditProfileActivity, "Данные успешно обновлены!", Toast.LENGTH_SHORT).show()

                            // Return to ProfileActivity with updated data
                            val resultIntent = Intent().apply {
                                putExtra("updated_login", newLogin)
                                putExtra("updated_email", newEmail)
                                putExtra("updated_phone", newPhone)
                                putExtra("updated_first_name", newFirstName)
                                putExtra("updated_last_name", newLastName)
                                putExtra("updated_middle_name", newMiddleName)
                            }
                            setResult(RESULT_OK, resultIntent)
                            finish()
                        } else {
                            Toast.makeText(this@EditProfileActivity, "Ошибка обновления", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@EditProfileActivity, "Ошибка БД: ${e.message}", Toast.LENGTH_LONG).show()
                        e.printStackTrace()
                    }
                }
            }
        }
    }
}