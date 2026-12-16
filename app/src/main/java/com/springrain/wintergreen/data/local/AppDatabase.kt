package com.springrain.wintergreen.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.springrain.wintergreen.data.local.dao.*
import com.springrain.wintergreen.data.local.entity.*

@Database(
    entities = [
        UserEntity::class, PostEntity::class, PostMediaEntity::class,
        StoryEntity::class, StoryHighlightEntity::class, HighlightStoryCrossRef::class,
        ReelEntity::class, CommentEntity::class, LikeEntity::class,
        CollectionEntity::class, CollectionItemEntity::class,
        DirectMessageEntity::class, MessageReactionEntity::class,
        NoteEntity::class, CallLogEntity::class, MemoryEntity::class,
        AiModeConfigEntity::class, AutonomousScheduleLogEntity::class, ActivityEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun postDao(): PostDao
    abstract fun storyDao(): StoryDao
    abstract fun reelDao(): ReelDao
    abstract fun interactionDao(): InteractionDao
    abstract fun messageDao(): MessageDao
    abstract fun memoryDao(): MemoryDao
    abstract fun activityDao(): ActivityDao

    companion object {
        const val NAME = "spring_rain_wintergreen.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}
