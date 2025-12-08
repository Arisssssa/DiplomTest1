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

        // Get initial data
        val userId = intent.getIntExtra("user_id", 0)
        var firstName = intent.getStringExtra("first_name") ?: ""
        var lastName = intent.getStringExtra("last_name") ?: ""
        var middleName = intent.getStringExtra("middle_name") ?: ""
        var login = intent.getStringExtra("login") ?: ""
        var email = intent.getStringExtra("email") ?: ""
        var phone = intent.getStringExtra("phone") ?: ""
        val roleId = intent.getIntExtra("role_id", 0)

        // Update UI
        updateProfileUI(firstName, lastName, middleName, login, email, phone, roleId)

        // Edit button click
        binding.btnEditProfile.setOnClickListener {
            val intent = Intent(this, EditProfileActivity::class.java).apply {
                putExtra("user_id", userId)
                putExtra("login", login)
                putExtra("email", email)
                putExtra("phone", phone)
                putExtra("first_name", firstName)
                putExtra("last_name", lastName)
                putExtra("middle_name", middleName)
            }
            startActivityForResult(intent, 1001) // Request code for edit
        }

        // Logout button
        binding.btnLogout.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }

    private fun updateProfileUI(firstName: String, lastName: String, middleName: String,
                                login: String, email: String, phone: String, roleId: Int) {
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
    }

    // Handle result from EditProfileActivity
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1001 && resultCode == RESULT_OK) {
            // Update with new data
            val newFirstName = data?.getStringExtra("updated_first_name") ?: ""
            val newLastName = data?.getStringExtra("updated_last_name") ?: ""
            val newMiddleName = data?.getStringExtra("updated_middle_name") ?: ""
            val newLogin = data?.getStringExtra("updated_login") ?: ""
            val newEmail = data?.getStringExtra("updated_email") ?: ""
            val newPhone = data?.getStringExtra("updated_phone") ?: ""
            val roleId = intent.getIntExtra("role_id", 0)

            updateProfileUI(newFirstName, newLastName, newMiddleName, newLogin, newEmail, newPhone, roleId)
        }
    }
}