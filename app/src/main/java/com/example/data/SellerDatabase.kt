package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderDao {
    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    fun observeAllOrders(): Flow<List<OrderEntity>>

    @Query("SELECT COUNT(*) FROM orders")
    suspend fun getOrderCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity)

    @Query("DELETE FROM orders WHERE id = :orderId")
    suspend fun deleteOrderById(orderId: String)

    @Query("DELETE FROM orders")
    suspend fun clearAllOrders()
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallet_transactions ORDER BY createdAt DESC")
    fun observeTransactions(): Flow<List<WalletTransactionEntity>>

    @Query(
        """
        SELECT COALESCE(
            SUM(CASE WHEN type = 'CREDIT' THEN amount ELSE -amount END),
            0
        ) FROM wallet_transactions
        """
    )
    fun observeBalance(): Flow<Int>

    @Query(
        """
        SELECT COALESCE(
            SUM(CASE WHEN type = 'CREDIT' THEN amount ELSE -amount END),
            0
        ) FROM wallet_transactions
        """
    )
    suspend fun getBalanceSnapshot(): Int

    @Insert
    suspend fun insertTransaction(transaction: WalletTransactionEntity)

    @Query("DELETE FROM wallet_transactions")
    suspend fun clearAllTransactions()
}

@Database(
    entities = [OrderEntity::class, WalletTransactionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SellerDatabase : RoomDatabase() {
    abstract fun orderDao(): OrderDao
    abstract fun walletDao(): WalletDao

    @Transaction
    open suspend fun purchaseWithDemoWallet(order: OrderEntity): Boolean {
        val currentBalance = walletDao().getBalanceSnapshot()
        if (currentBalance < order.price) return false
        walletDao().insertTransaction(
            WalletTransactionEntity(
                type = LedgerType.DEBIT.name,
                amount = order.price,
                title = "${order.planName} (${order.planType})",
                reference = order.id
            )
        )
        orderDao().insertOrder(order)
        return true
    }

    companion object {
        @Volatile
        private var INSTANCE: SellerDatabase? = null

        fun getInstance(context: Context): SellerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SellerDatabase::class.java,
                    "internet_seller_pro.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
