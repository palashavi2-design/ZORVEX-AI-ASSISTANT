package com.example.memory

import com.example.data.local.MemoryDao
import com.example.data.local.MemoryItemEntity
import com.example.security.CryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class DecryptedMemoryItem(
    val id: Long,
    val category: String,
    val title: String,
    val content: String,
    val updatedAt: Long
)

class MemoryManager(
    private val memoryDao: MemoryDao,
    private val cryptoManager: CryptoManager
) {
    val memoriesFlow: Flow<List<DecryptedMemoryItem>> = memoryDao.observeMemories().map { list ->
        list.map { item ->
            DecryptedMemoryItem(
                id = item.id,
                category = item.category,
                title = item.title,
                content = cryptoManager.decrypt(item.encryptedContent),
                updatedAt = item.updatedAt
            )
        }
    }

    suspend fun saveMemory(id: Long = 0, category: String, title: String, content: String): Long {
        val encrypted = cryptoManager.encrypt(content.trim())
        return memoryDao.upsertMemory(
            MemoryItemEntity(
                id = id,
                category = category,
                title = title.trim(),
                encryptedContent = encrypted,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteMemory(id: Long) {
        memoryDao.deleteMemory(id)
    }

    suspend fun clearAllMemories() {
        memoryDao.clearAllMemories()
    }

    suspend fun buildPromptContextBlock(): String {
        val items = memoryDao.getAllMemoriesSnapshot().take(15)
        if (items.isEmpty()) return ""
        val lines = items.mapNotNull { item ->
            val plain = cryptoManager.decrypt(item.encryptedContent)
            if (plain.isBlank()) null else "- [${item.category}] ${item.title}: $plain"
        }
        return if (lines.isEmpty()) "" else "User-approved memory:\n" + lines.joinToString("\n")
    }
}
