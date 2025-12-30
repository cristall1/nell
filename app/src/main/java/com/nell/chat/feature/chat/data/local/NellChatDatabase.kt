package com.nell.chat.feature.chat.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [MessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class NellChatDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao
}
