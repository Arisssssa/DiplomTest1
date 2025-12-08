package com.example.diplomtest1
//ЭТО ПОСЛЕ ВХОДА ИМБОВАЯ  ЛИЧНАЯ СТРАНИЦА
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.diplomtest1.databinding.ActivityProfileBinding

class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val firstName = intent.getStringExtra("first_name") ?: ""
        val lastName = intent.getStringExtra("last_name") ?: ""
        val middleName = intent.getStringExtra("middle_name") ?: ""
        val login = intent.getStringExtra("login") ?: ""
        val email = intent.getStringExtra("email") ?: ""
        val phone = intent.getStringExtra("phone") ?: ""
        val roleId = intent.getIntExtra("role_id", 0)

        binding.tvFullName.text = "$lastName $firstName ${middleName.trim()}"
        binding.tvLogin.text = "Логин: $login"
        binding.tvEmail.text = "Email: $email"
        binding.tvPhone.text = "Телефон: $phone"

        val roleText = when (roleId) {
            1 -> "Роль: Администратор"
            2 -> "Роль: Менеджер"
            3 -> "Роль: Охранник"
            else -> "Роль: Неизвестна"
        }
        binding.tvRole.text = roleText

        binding.btnLogout.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }
}