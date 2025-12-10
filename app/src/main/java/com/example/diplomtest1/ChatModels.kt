// ChatModels.kt
package com.example.diplomtest1

import java.util.Date

data class ChatGroup(
    val id: Int,
    val name: String,
    val description: String?,
    val objectId: Int?,
    val shiftId: Int?,
    val createdAt: Date,
    val createdBy: Int,
    val isActive: Boolean,
    val memberCount: Int = 0,
    val unreadCount: Int = 0,
    val lastMessage: ChatMessage? = null
)

data class ChatMember(
    val id: Int,
    val chatGroupId: Int,
    val userId: Int,
    val joinedAt: Date,
    val role: String, // "admin" или "member"
    val isMuted: Boolean,
    val userName: String? = null,
    val userAvatar: String? = null
)

data class ChatMessage(
    val id: Int,
    val chatGroupId: Int,
    val userId: Int,
    val message: String,
    val messageType: String, // "text", "image", "file", "voice"
    val fileUrl: String?,
    val fileName: String?,
    val fileSize: Int?,
    val createdAt: Date,
    val isEdited: Boolean,
    val isDeleted: Boolean,
    val userName: String? = null,
    val userRole: String? = null,
    val isRead: Boolean = false,
    val isMyMessage: Boolean = false
)

data class SendMessageRequest(
    val chatGroupId: Int,
    val message: String,
    val messageType: String = "text",
    val fileUrl: String? = null,
    val fileName: String? = null,
    val fileSize: Int? = null
)
// КОНЕЦ ФАЙЛА - НИКАКОГО XML ЗДЕСЬ!