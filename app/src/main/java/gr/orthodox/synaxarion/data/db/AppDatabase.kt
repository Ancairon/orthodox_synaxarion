package gr.orthodox.synaxarion.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [SynaxarionEntity::class, SynaxarionFtsEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [
        // v2: nullable iconUrl column.
        AutoMigration(from = 1, to = 2),
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun synaxarionDao(): SynaxarionDao

    companion object {
        const val NAME = "synaxarion.db"
    }
}
