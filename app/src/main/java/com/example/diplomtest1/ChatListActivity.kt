package com.example.diplomtest1
//ГЛАВНАЯ СТР ЧАТОВ
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.example.diplomtest1.databinding.ActivityChatListBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.*

class ChatListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatListBinding
    private lateinit var adapter: ChatGroupAdapter
    private val chatGroups = mutableListOf<ChatGroup>()
    private var userId = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        userId = intent.getIntExtra("user_id", 0)

        setupToolbar()
        setupRecyclerView()
        setupListeners()
        loadChatGroups()
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupRecyclerView() {
        adapter = ChatGroupAdapter(chatGroups) { chatGroup ->
            openChat(chatGroup)
        }

        binding.rvChats.layoutManager = LinearLayoutManager(this)
        binding.rvChats.adapter = adapter
    }

    private fun setupListeners() {
        binding.swipeRefresh.setOnRefreshListener {
            loadChatGroups()
        }

        binding.fabNewChat.setOnClickListener {
            createNewChat()
        }
    }

    private fun loadChatGroups() {
        binding.swipeRefresh.isRefreshing = true

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(
                    DatabaseConfig.URL,
                    DatabaseConfig.USER,
                    DatabaseConfig.PASS
                )

                // Загружаем чаты, где пользователь является участником
                val stmt = conn.prepareStatement("""
                     SELECT 
        cg.id,
        cg.name,
        cg.description,
        cg.object_id,
        cg.shift_id,
        cg.created_at,
        cg.created_by,
        cg.is_active,
        COUNT(cmem2.user_id) AS member_count,
        COALESCE(last_msg.message, '') AS last_message,
        last_msg.created_at AS last_message_time,
        COALESCE(unread.unread_count, 0) AS unread_count
    FROM chat_groups cg
    INNER JOIN chat_members cmem ON cg.id = cmem.chat_group_id
    LEFT JOIN (
        SELECT chat_group_id, message, created_at,
               ROW_NUMBER() OVER (PARTITION BY chat_group_id ORDER BY created_at DESC) as rn
        FROM chat_messages
        WHERE is_deleted = FALSE
    ) last_msg ON cg.id = last_msg.chat_group_id AND last_msg.rn = 1
    LEFT JOIN (
        SELECT 
            cm.chat_group_id,
            COUNT(*) AS unread_count
        FROM chat_messages cm
        LEFT JOIN chat_read_status crs 
            ON cm.id = crs.message_id AND crs.user_id = ?
        WHERE crs.message_id IS NULL  -- не прочитано этим пользователем
          AND cm.is_deleted = FALSE
        GROUP BY cm.chat_group_id
    ) unread ON cg.id = unread.chat_group_id
    LEFT JOIN chat_members cmem2 ON cg.id = cmem2.chat_group_id
    WHERE cmem.user_id = ?
      AND cg.is_active = TRUE
    GROUP BY 
        cg.id, cg.name, cg.description, cg.object_id, cg.shift_id, 
        cg.created_at, cg.created_by, cg.is_active,
        last_msg.message, last_msg.created_at, unread.unread_count
    ORDER BY 
        last_msg.created_at IS NULL, 
        last_msg.created_at DESC, 
        cg.created_at DESC
""".trimIndent())

                stmt.setInt(1, userId)
                stmt.setInt(2, userId)

                val rs = stmt.executeQuery()
                val tempList = mutableListOf<ChatGroup>()

                while (rs.next()) {
                    val chatGroup = ChatGroup(
                        id = rs.getInt("id"),
                        name = rs.getString("name"),
                        description = rs.getString("description"),
                        objectId = rs.getInt("object_id").takeIf { rs.wasNull() }?.let { null } ?: rs.getInt("object_id"),
                        shiftId = rs.getInt("shift_id").takeIf { rs.wasNull() }?.let { null } ?: rs.getInt("shift_id"),
                        createdAt = rs.getTimestamp("created_at"),
                        createdBy = rs.getInt("created_by"),
                        isActive = rs.getBoolean("is_active"),
                        memberCount = rs.getInt("member_count"),
                        unreadCount = rs.getInt("unread_count"),
                        lastMessage = rs.getString("last_message")?.let { msg ->
                            ChatMessage(
                                id = 0,
                                chatGroupId = rs.getInt("id"),
                                userId = 0,
                                message = msg,
                                messageType = "text",
                                fileUrl = null,
                                fileName = null,
                                fileSize = null,
                                createdAt = rs.getTimestamp("last_message_time") ?: rs.getTimestamp("created_at"),
                                isEdited = false,
                                isDeleted = false
                            )
                        }
                    )
                    tempList.add(chatGroup)
                }

                rs.close()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    chatGroups.clear()
                    chatGroups.addAll(tempList)
                    adapter.notifyDataSetChanged()
                    binding.swipeRefresh.isRefreshing = false
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.swipeRefresh.isRefreshing = false
                    Toast.makeText(this@ChatListActivity, "Ошибка загрузки чатов: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun openChat(chatGroup: ChatGroup) {
        val intent = Intent(this, ChatListActivity::class.java).apply {
            putExtra("chat_group_id", chatGroup.id)
            putExtra("chat_group_name", chatGroup.name)
            putExtra("user_id", userId)
        }
        startActivity(intent)
    }

    private fun createNewChat() {
        // TODO: Реализовать создание нового чата
        Toast.makeText(this, "Создание чата - в разработке", Toast.LENGTH_SHORT).show()
    }
}