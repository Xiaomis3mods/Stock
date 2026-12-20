package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Oscuro")
}

enum class MovementType(val label: String, val badge: String, val isOutgoing: Boolean) {
    SALE("Venta", "VENTA", true),
    RESTOCK("Entrada / Surtido", "ENTRADA", false),
    ADJUSTMENT_OUT("Rebaja manual", "REBAJA", true),
    SHRINKAGE("Merma", "MERMA", true),
    ADJUSTMENT_IN("Ajuste positivo", "AJUSTE +", false)
}

enum class UserRole(val label: String) {
    ADMIN("Administrador"),
    CASHIER("Dependiente")
}

enum class PaymentMethod(val label: String, val shortLabel: String) {
    CASH("Efectivo", "Efectivo"),
    TRANSFER("Transferencia", "Transf."),
    MIXED("Mixto", "Mixto")
}

object TombstoneType {
    const val PRODUCT = "PRODUCT"
    const val CATEGORY = "CATEGORY"
    const val UNIT = "UNIT"
    const val USER = "USER"
    const val MOVEMENT = "MOVEMENT"
}

@Entity(tableName = "sync_tombstones")
data class SyncTombstoneEntity(
    @PrimaryKey val syncKey: String,
    val entityType: String,
    val deletedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

@Entity(
    tableName = "units",
    indices = [Index(value = ["name"], unique = true)]
)
data class UnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val unit: String,
    val costPrice: Double,
    val salePrice: Double,
    val stock: Double,
    val minStock: Double,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val imageFileName: String = "",
    val imageUpdatedAt: Long = 0L,
    val syncKey: String = ""
) {
    val unitProfit: Double get() = salePrice - costPrice
    val marginPercent: Double get() = if (salePrice > 0) ((salePrice - costPrice) / salePrice) * 100.0 else 0.0
    val stockCostValue: Double get() = stock * costPrice
    val stockSaleValue: Double get() = stock * salePrice
    val isLowStock: Boolean get() = stock <= minStock
    val isOutOfStock: Boolean get() = stock <= 0.0
}

@Entity(
    tableName = "movements",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("productId"),
        Index("dateKey"),
        Index("timestamp")
    ]
)
data class MovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long?,
    val productName: String,
    val category: String,
    val unit: String,
    val type: MovementType,
    val quantity: Double,
    val unitCost: Double,
    val unitPrice: Double,
    val totalAmount: Double,
    val profit: Double,
    val reason: String = "",
    val dateKey: String,
    val timestamp: Long = System.currentTimeMillis(),
    val performedBy: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val cashAmount: Double = 0.0,
    val transferAmount: Double = 0.0,
    val tenderedAmount: Double? = null,
    val changeAmount: Double = 0.0
)

@Entity(
    tableName = "users",
    indices = [Index(value = ["username"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val displayName: String,
    val role: UserRole,
    val passwordHash: String,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cash_closures",
    indices = [Index("dateKey"), Index("closedAt")]
)
data class CashClosureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateKey: String,
    val startedAt: Long,
    val closedAt: Long,
    val closedByUserId: Long?,
    val closedByName: String,
    val openingCash: Double,
    val totalSales: Double,
    val totalCost: Double,
    val totalShrinkage: Double,
    val netProfit: Double,
    val saleTicketsCount: Int,
    val saleItemsCount: Int,
    val unitsSold: Double,
    val expectedCash: Double,
    val countedCash: Double?,
    val difference: Double,
    val breakdownJson: String,
    val note: String = ""
)

@Entity(
    tableName = "cash_register_sessions",
    indices = [Index("dateKey"), Index("openedAt"), Index("isOpen")]
)
data class CashRegisterSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateKey: String,
    val openedAt: Long,
    val openedByUserId: Long?,
    val openedByName: String,
    val openedByRole: UserRole,
    val openingCash: Double,
    val openingNote: String = "",
    val isOpen: Boolean = true,
    val closedAt: Long? = null,
    val closedByUserId: Long? = null,
    val closedByName: String = "",
    val closedByRole: UserRole? = null,
    val closureId: Long? = null,
    val totalSales: Double = 0.0,
    val expectedCash: Double = 0.0,
    val countedCash: Double? = null,
    val difference: Double = 0.0,
    val closingNote: String = ""
)

object MarketCatalog {
    val categories = listOf(
        "Frutas",
        "Verduras",
        "Lácteos",
        "Abarrotes",
        "Carnes",
        "Panadería",
        "Bebidas",
        "Limpieza",
        "Otros"
    )

    val units = listOf(
        "kg",
        "lb",
        "L",
        "Oz",
        "pza",
        "caja",
        "lata",
        "botella",
        "bolsa",
        "paq",
        "manojo",
        "docena"
    )

    val shrinkageReasons = listOf(
        "Caducado / Vencido",
        "Dañado / Golpeado",
        "Podrido / Mal estado",
        "Robo / Faltante",
        "Muestra / Degustación",
        "Consumo interno",
        "Error de pesaje",
        "Otro"
    )

    val reduceReasons = listOf(
        "Ajuste de inventario",
        "Devolución a proveedor",
        "Traslado a otro puesto",
        "Regalo / Cortesía",
        "Otro"
    )

    val currencies = listOf(
        "CUP",
        "USD"
    )

    val businessTypes = listOf(
        "Mercado / Agro",
        "Bodega / Tienda",
        "Cafetería / Bar",
        "Mini-mercado",
        "Panadería",
        "Ferretería",
        "Otro"
    )
}
