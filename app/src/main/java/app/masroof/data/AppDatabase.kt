package app.masroof.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Txn::class, Category::class, Rule::class, Account::class, BankTemplate::class, UnreadSms::class, SmartRule::class, Goal::class, Bill::class, SeasonPlan::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): MasroofDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "masroof.db").addMigrations(MIGRATION_1_2).build()

        /** v0.4: tags, category icons/parents/hidden, account kinds, smart rules. Keeps all existing data. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE categories ADD COLUMN icon TEXT NOT NULL DEFAULT 'other'")
                db.execSQL("ALTER TABLE categories ADD COLUMN parentId INTEGER")
                db.execSQL("ALTER TABLE categories ADD COLUMN hidden INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE accounts ADD COLUMN kind TEXT NOT NULL DEFAULT 'BANK'")
                db.execSQL("ALTER TABLE transactions ADD COLUMN paidBy TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN owed TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS goals (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, icon TEXT NOT NULL, " +
                        "targetMinor INTEGER NOT NULL, savedMinor INTEGER NOT NULL, deadlineDay INTEGER, sort INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS bills (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, amountMinor INTEGER NOT NULL, " +
                        "dayOfMonth INTEGER NOT NULL, categoryId INTEGER, subscription INTEGER NOT NULL, merchantKey TEXT, previousMinor INTEGER, dismissed INTEGER NOT NULL, confirmed INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS seasons (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `key` TEXT NOT NULL, name TEXT NOT NULL, nameAr TEXT NOT NULL, " +
                        "totalMinor INTEGER NOT NULL, savedMinor INTEGER NOT NULL, lines TEXT NOT NULL, startDay INTEGER)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS smart_rules (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, " +
                        "merchantContains TEXT, minMinor INTEGER, maxMinor INTEGER, dayOfWeek INTEGER, sender TEXT, " +
                        "setCategoryId INTEGER, setKind TEXT, addTag TEXT, enabled INTEGER NOT NULL)"
                )
                DefaultData.categories.forEach { seed ->
                    db.execSQL("UPDATE categories SET icon = ? WHERE `key` = ?", arrayOf<Any>(seed.icon, seed.key))
                }
            }
        }
    }
}
