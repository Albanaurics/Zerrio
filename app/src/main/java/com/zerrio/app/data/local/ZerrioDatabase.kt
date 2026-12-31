package com.zerrio.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zerrio.app.data.model.CategoryEntity
import com.zerrio.app.data.model.ChapterEntity
import com.zerrio.app.data.model.ExtensionRepoEntity
import com.zerrio.app.data.model.InstalledPluginEntity
import com.zerrio.app.data.model.NovelEntity
import com.zerrio.app.data.model.NovelStatus
import com.zerrio.app.source.DefaultRepos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class Converters {
    @TypeConverter
    fun fromStatus(status: NovelStatus): String = status.name

    @TypeConverter
    fun toStatus(value: String): NovelStatus =
        runCatching { NovelStatus.valueOf(value) }.getOrDefault(NovelStatus.UNKNOWN)
}

@Database(
    entities = [
        NovelEntity::class,
        ChapterEntity::class,
        CategoryEntity::class,
        ExtensionRepoEntity::class,
        InstalledPluginEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class ZerrioDatabase : RoomDatabase() {
    abstract fun novelDao(): NovelDao
    abstract fun chapterDao(): ChapterDao
    abstract fun categoryDao(): CategoryDao
    abstract fun extensionRepoDao(): ExtensionRepoDao
    abstract fun installedPluginDao(): InstalledPluginDao

    companion object {
        @Volatile
        private var INSTANCE: ZerrioDatabase? = null

        fun getInstance(context: Context): ZerrioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZerrioDatabase::class.java,
                    "zerrio.db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                val instance = getInstance(context)
                                instance.categoryDao().insert(
                                    CategoryEntity(id = 1L, name = "Default", sortOrder = 0)
                                )
                                instance.categoryDao().insert(
                                    CategoryEntity(id = 2L, name = "Reading", sortOrder = 1)
                                )
                                instance.categoryDao().insert(
                                    CategoryEntity(id = 3L, name = "Plan to Read", sortOrder = 2)
                                )
                                instance.extensionRepoDao().insertIgnore(
                                    ExtensionRepoEntity(
                                        name = DefaultRepos.LNREADER_NAME,
                                        indexUrl = DefaultRepos.LNREADER_INDEX_URL
                                    )
                                )
                            }
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            // Built-in sources are registered directly in SourceRegistry
                        }
                    })
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
