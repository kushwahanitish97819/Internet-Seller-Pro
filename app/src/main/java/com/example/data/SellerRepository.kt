package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class SellerRepository(
    context: Context,
    private val database: SellerDatabase = SellerDatabase.getInstance(context)
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _profile = MutableStateFlow(loadProfileFromPrefs())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    val orders: Flow<List<OrderEntity>> = database.orderDao().observeAllOrders()
    val transactions: Flow<List<WalletTransactionEntity>> = database.walletDao().observeTransactions()
    val walletBalance: Flow<Int> = database.walletDao().observeBalance()

    private fun loadProfileFromPrefs(): UserProfile {
        val loggedIn = prefs.getBoolean(KEY_LOGGED_IN, false)
        val name = prefs.getString(KEY_NAME, "") ?: ""
        val phone = prefs.getString(KEY_PHONE, "") ?: ""
        return UserProfile(name = name, phone = phone, isLoggedIn = loggedIn && name.isNotBlank())
    }

    fun saveDemoLogin(name: String, phone: String) {
        val trimmedName = name.trim()
        val trimmedPhone = phone.trim()
        prefs.edit()
            .putString(KEY_NAME, trimmedName)
            .putString(KEY_PHONE, trimmedPhone)
            .putBoolean(KEY_LOGGED_IN, true)
            .apply()
        _profile.value = UserProfile(name = trimmedName, phone = trimmedPhone, isLoggedIn = true)
    }

    fun logout() {
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, false)
            .apply()
        _profile.value = _profile.value.copy(isLoggedIn = false)
    }

    suspend fun addDemoWalletBalance(amount: Int): Boolean {
        if (amount !in 1..10000) return false
        val ref = "DEMO-TOP-${UUID.randomUUID().toString().take(6).uppercase()}"
        database.walletDao().insertTransaction(
            WalletTransactionEntity(
                type = LedgerType.CREDIT.name,
                amount = amount,
                title = "Demo Balance Top-up",
                reference = ref
            )
        )
        return true
    }

    suspend fun createUnpaidDemoOrder(
        plan: InternetPlan,
        recipientPhone: String,
        operatorCode: String
    ): OrderEntity {
        val orderId = generateOrderId()
        val order = OrderEntity(
            id = orderId,
            planId = plan.id,
            planName = plan.name,
            planType = plan.type.label,
            price = plan.price,
            recipientPhone = recipientPhone,
            operatorCode = operatorCode,
            status = OrderStatus.DEMO_UNPAID.displayLabel
        )
        database.orderDao().insertOrder(order)
        return order
    }

    suspend fun createWalletPaidDemoOrder(
        plan: InternetPlan,
        recipientPhone: String,
        operatorCode: String
    ): OrderEntity? {
        val orderId = generateOrderId()
        val order = OrderEntity(
            id = orderId,
            planId = plan.id,
            planName = plan.name,
            planType = plan.type.label,
            price = plan.price,
            recipientPhone = recipientPhone,
            operatorCode = operatorCode,
            status = OrderStatus.DEMO_WALLET_PAID.displayLabel
        )
        val success = database.purchaseWithDemoWallet(order)
        return if (success) order else null
    }

    suspend fun deleteOrder(orderId: String) {
        database.orderDao().deleteOrderById(orderId)
    }

    suspend fun clearDemoData() {
        database.orderDao().clearAllOrders()
        database.walletDao().clearAllTransactions()
    }

    private suspend fun generateOrderId(): String {
        val count = database.orderDao().getOrderCount()
        val suffix = UUID.randomUUID().toString().take(4).uppercase()
        return "ISP-${1001 + count}-$suffix"
    }

    companion object {
        private const val PREFS_NAME = "internet_seller_pro_demo_profile"
        private const val KEY_NAME = "profile_name"
        private const val KEY_PHONE = "profile_phone"
        private const val KEY_LOGGED_IN = "profile_logged_in"
    }
}
