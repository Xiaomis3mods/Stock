package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.TypeConverter
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

class MarketConverters {
    @TypeConverter
    fun fromMovementType(value: MovementType): String = value.name

    @TypeConverter
    fun toMovementType(value: String): MovementType =
        runCatching { MovementType.valueOf(value) }.getOrDefault(MovementType.ADJUSTMENT_OUT)

    @TypeConverter
    fun fromUserRole(value: UserRole): String = value.name

    @TypeConverter
    fun toUserRole(value: String): UserRole =
        runCatching { UserRole.valueOf(value) }.getOrDefault(UserRole.CASHIER)

    @TypeConverter
    fun fromPaymentMethod(value: PaymentMethod): String = value.name

    @TypeConverter
    fun toPaymentMethod(value: String): PaymentMethod =
        runCatching { PaymentMethod.valueOf(value) }.getOrDefault(PaymentMethod.CASH)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(name: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface UnitDao {
    @Query("SELECT * FROM units ORDER BY id ASC")
    fun observeAll(): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units ORDER BY id ASC")
    suspend fun getAll(): List<UnitEntity>

    @Query("SELECT * FROM units WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(name: String): UnitEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(unit: UnitEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(units: List<UnitEntity>)

    @Update
    suspend fun update(unit: UnitEntity)

    @Delete
    suspend fun delete(unit: UnitEntity)

    @Query("DELETE FROM units")
    suspend fun deleteAll()
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY id ASC")
    suspend fun getAll(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ProductEntity?

    @Query("SELECT * FROM products WHERE syncKey = :syncKey AND syncKey != '' LIMIT 1")
    suspend fun getBySyncKey(syncKey: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(product: ProductEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(products: List<ProductEntity>)

    @Update
    suspend fun update(product: ProductEntity)

    @Query("UPDATE products SET category = :newName WHERE category = :oldName")
    suspend fun renameCategory(oldName: String, newName: String)

    @Query("UPDATE products SET unit = :newName WHERE unit = :oldName")
    suspend fun renameUnit(oldName: String, newName: String)

    @Delete
    suspend fun delete(product: ProductEntity)

    @Query("DELETE FROM products")
    suspend fun deleteAll()
}

@Dao
interface MovementDao {
    @Query("SELECT * FROM movements ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<MovementEntity>>

    @Query("SELECT * FROM movements ORDER BY timestamp ASC")
    suspend fun getAll(): List<MovementEntity>

    @Query("SELECT * FROM movements WHERE dateKey = :dateKey ORDER BY timestamp DESC")
    fun observeByDate(dateKey: String): Flow<List<MovementEntity>>

    @Query("SELECT * FROM movements WHERE dateKey = :dateKey ORDER BY timestamp DESC")
    suspend fun getByDate(dateKey: String): List<MovementEntity>

    @Query("SELECT * FROM movements WHERE dateKey BETWEEN :startKey AND :endKey ORDER BY timestamp ASC")
    fun observeBetweenDates(startKey: String, endKey: String): Flow<List<MovementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(movement: MovementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(movements: List<MovementEntity>)

    @Query("UPDATE movements SET category = :newName WHERE category = :oldName")
    suspend fun renameCategory(oldName: String, newName: String)

    @Query("UPDATE movements SET unit = :newName WHERE unit = :oldName")
    suspend fun renameUnit(oldName: String, newName: String)

    @Delete
    suspend fun delete(movement: MovementEntity)

    @Query("DELETE FROM movements")
    suspend fun deleteAll()
}

@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY role ASC, displayName COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users ORDER BY role ASC, id ASC")
    suspend fun getAll(): List<UserEntity>

    @Query("SELECT * FROM users WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    suspend fun getByUsername(username: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): UserEntity?

    @Query("SELECT COUNT(*) FROM users WHERE role = 'ADMIN' AND isActive = 1")
    suspend fun countActiveAdmins(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(users: List<UserEntity>)

    @Update
    suspend fun update(user: UserEntity)

    @Delete
    suspend fun delete(user: UserEntity)

    @Query("DELETE FROM users")
    suspend fun deleteAll()
}

@Dao
interface CashClosureDao {
    @Query("SELECT * FROM cash_closures ORDER BY closedAt DESC")
    fun observeAll(): Flow<List<CashClosureEntity>>

    @Query("SELECT * FROM cash_closures ORDER BY closedAt ASC")
    suspend fun getAll(): List<CashClosureEntity>

    @Query("SELECT * FROM cash_closures WHERE dateKey = :dateKey ORDER BY closedAt DESC")
    suspend fun getByDate(dateKey: String): List<CashClosureEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(closure: CashClosureEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(closures: List<CashClosureEntity>)

    @Query("DELETE FROM cash_closures")
    suspend fun deleteAll()
}

@Dao
interface CashRegisterSessionDao {
    @Query("SELECT * FROM cash_register_sessions ORDER BY openedAt DESC")
    fun observeAll(): Flow<List<CashRegisterSessionEntity>>

    @Query("SELECT * FROM cash_register_sessions ORDER BY openedAt ASC")
    suspend fun getAll(): List<CashRegisterSessionEntity>

    @Query("SELECT * FROM cash_register_sessions WHERE isOpen = 1 ORDER BY openedAt DESC LIMIT 1")
    suspend fun getActiveSession(): CashRegisterSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: CashRegisterSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<CashRegisterSessionEntity>)

    @Update
    suspend fun update(session: CashRegisterSessionEntity)

    @Query("DELETE FROM cash_register_sessions")
    suspend fun deleteAll()
}

@Dao
interface SyncTombstoneDao {
    @Query("SELECT * FROM sync_tombstones ORDER BY deletedAt ASC")
    fun observeAll(): Flow<List<SyncTombstoneEntity>>

    @Query("SELECT * FROM sync_tombstones ORDER BY deletedAt ASC")
    suspend fun getAll(): List<SyncTombstoneEntity>

    @Query("SELECT * FROM sync_tombstones WHERE syncKey = :syncKey LIMIT 1")
    suspend fun getByKey(syncKey: String): SyncTombstoneEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tombstone: SyncTombstoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tombstones: List<SyncTombstoneEntity>)

    @Query("DELETE FROM sync_tombstones WHERE syncKey = :syncKey")
    suspend fun deleteByKey(syncKey: String)

    @Query("DELETE FROM sync_tombstones")
    suspend fun deleteAll()
}

@androidx.room.Database(
    entities = [
        CategoryEntity::class,
        UnitEntity::class,
        ProductEntity::class,
        MovementEntity::class,
        UserEntity::class,
        CashClosureEntity::class,
        CashRegisterSessionEntity::class,
        SyncTombstoneEntity::class
    ],
    version = 5,
    exportSchema = false
)
@androidx.room.TypeConverters(MarketConverters::class)
abstract class MercaditoDatabase : androidx.room.RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun unitDao(): UnitDao
    abstract fun productDao(): ProductDao
    abstract fun movementDao(): MovementDao
    abstract fun userDao(): UserDao
    abstract fun cashClosureDao(): CashClosureDao
    abstract fun cashRegisterSessionDao(): CashRegisterSessionDao
    abstract fun syncTombstoneDao(): SyncTombstoneDao

    companion object {
        @Volatile
        private var INSTANCE: MercaditoDatabase? = null

        private fun seedCategories(db: SupportSQLiteDatabase) {
            MarketCatalog.categories.forEach { catName ->
                db.execSQL(
                    "INSERT OR IGNORE INTO categories (name) VALUES (?)",
                    arrayOf(catName)
                )
            }
        }

        private fun seedUnits(db: SupportSQLiteDatabase) {
            MarketCatalog.units.forEach { unitName ->
                db.execSQL(
                    "INSERT OR IGNORE INTO units (name) VALUES (?)",
                    arrayOf(unitName)
                )
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `categories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_categories_name` ON `categories` (`name`)"
                )
                seedCategories(db)
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `movements` ADD COLUMN `performedBy` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `users` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `username` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `passwordHash` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_users_username` ON `users` (`username`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cash_closures` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `startedAt` INTEGER NOT NULL,
                        `closedAt` INTEGER NOT NULL,
                        `closedByUserId` INTEGER,
                        `closedByName` TEXT NOT NULL,
                        `openingCash` REAL NOT NULL,
                        `totalSales` REAL NOT NULL,
                        `totalCost` REAL NOT NULL,
                        `totalShrinkage` REAL NOT NULL,
                        `netProfit` REAL NOT NULL,
                        `saleTicketsCount` INTEGER NOT NULL,
                        `saleItemsCount` INTEGER NOT NULL,
                        `unitsSold` REAL NOT NULL,
                        `expectedCash` REAL NOT NULL,
                        `countedCash` REAL,
                        `difference` REAL NOT NULL,
                        `breakdownJson` TEXT NOT NULL,
                        `note` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cash_closures_dateKey` ON `cash_closures` (`dateKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cash_closures_closedAt` ON `cash_closures` (`closedAt`)"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `units` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_units_name` ON `units` (`name`)"
                )
                seedUnits(db)

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cash_register_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `openedAt` INTEGER NOT NULL,
                        `openedByUserId` INTEGER,
                        `openedByName` TEXT NOT NULL,
                        `openedByRole` TEXT NOT NULL,
                        `openingCash` REAL NOT NULL,
                        `openingNote` TEXT NOT NULL,
                        `isOpen` INTEGER NOT NULL,
                        `closedAt` INTEGER,
                        `closedByUserId` INTEGER,
                        `closedByName` TEXT NOT NULL,
                        `closedByRole` TEXT,
                        `closureId` INTEGER,
                        `totalSales` REAL NOT NULL,
                        `expectedCash` REAL NOT NULL,
                        `countedCash` REAL,
                        `difference` REAL NOT NULL,
                        `closingNote` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cash_register_sessions_dateKey` ON `cash_register_sessions` (`dateKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cash_register_sessions_openedAt` ON `cash_register_sessions` (`openedAt`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cash_register_sessions_isOpen` ON `cash_register_sessions` (`isOpen`)"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `imageFileName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `imageUpdatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `syncKey` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "UPDATE `products` SET `syncKey` = 'p_' || `id` || '_' || `createdAt` WHERE `syncKey` = ''"
                )

                db.execSQL("ALTER TABLE `movements` ADD COLUMN `paymentMethod` TEXT NOT NULL DEFAULT 'CASH'")
                db.execSQL("ALTER TABLE `movements` ADD COLUMN `cashAmount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `movements` ADD COLUMN `transferAmount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `movements` ADD COLUMN `tenderedAmount` REAL")
                db.execSQL("ALTER TABLE `movements` ADD COLUMN `changeAmount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL(
                    "UPDATE `movements` SET `cashAmount` = `totalAmount` WHERE `type` = 'SALE' AND `cashAmount` = 0.0 AND `transferAmount` = 0.0"
                )

                db.execSQL("ALTER TABLE `users` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `users` SET `updatedAt` = `createdAt` WHERE `updatedAt` = 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_tombstones` (
                        `syncKey` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`syncKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val INITIAL_CALLBACK = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                seedCategories(db)
                seedUnits(db)
            }
        }

        fun getInstance(context: android.content.Context): MercaditoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: androidx.room.Room.databaseBuilder(
                    context.applicationContext,
                    MercaditoDatabase::class.java,
                    "mercadito_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .addCallback(INITIAL_CALLBACK)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
