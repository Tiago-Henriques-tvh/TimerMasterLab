package com.tiagohenriques.project.timermasterlab.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tiagohenriques.project.timermasterlab.data.dao.AthletesDao
import com.tiagohenriques.project.timermasterlab.data.dao.SessionResultDao
import com.tiagohenriques.project.timermasterlab.data.dao.StartListEntryDao
import com.tiagohenriques.project.timermasterlab.data.dao.SessionDao
import com.tiagohenriques.project.timermasterlab.data.models.Athlete
import com.tiagohenriques.project.timermasterlab.data.models.SessionResult
import com.tiagohenriques.project.timermasterlab.data.models.StartListEntry
import com.tiagohenriques.project.timermasterlab.data.models.Session

@Database(
    entities = [Athlete::class, SessionResult::class, StartListEntry::class, Session::class],
    version = 3,
    exportSchema = false,
)
internal abstract class AppDatabase : RoomDatabase() {
    abstract fun athletesDao(): AthletesDao
    abstract fun sessionResultDao(): SessionResultDao
    abstract fun startListEntryDao(): StartListEntryDao
    abstract fun trialSessionDao(): SessionDao

    companion object {
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trial_session ADD COLUMN sharedCode TEXT")
                db.execSQL("CREATE UNIQUE INDEX index_trial_session_sharedCode ON trial_session (sharedCode)")
            }
        }
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DELETE FROM session_result")
                db.execSQL("DELETE FROM start_list_entry")
                db.execSQL("DELETE FROM athlete")
                db.execSQL(
                    "CREATE TABLE athlete_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, date_of_birth TEXT, gender TEXT NOT NULL, category INTEGER NOT NULL)",
                )
                db.execSQL("DROP TABLE athlete")
                db.execSQL("ALTER TABLE athlete_new RENAME TO athlete")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                Room
                    .databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        "app_database",
                    ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
                    .also { instance = it }
            }
    }
}
