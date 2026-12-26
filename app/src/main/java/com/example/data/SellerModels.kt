package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class PlanType(val label: String) {
    MOBILE("Mobile"),
    WIFI("Wi-Fi")
}

enum class OrderStatus(val displayLabel: String) {
    DEMO_UNPAID("DEMO - UNPAID"),
    DEMO_WALLET_PAID("DEMO - WALLET PAID")
}

enum class LedgerType {
    CREDIT,
    DEBIT
}

data class InternetPlan(
    val id: String,
    val name: String,
    val subtitle: String,
    val validity: String,
    val price: Int,
    val type: PlanType,
    val badge: String? = null
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val planName: String,
    val planType: String,
    val price: Int,
    val recipientPhone: String,
    val operatorCode: String,
    val status: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "wallet_transactions")
data class WalletTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amount: Int,
    val title: String,
    val reference: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class UserProfile(
    val name: String = "",
    val phone: String = "",
    val isLoggedIn: Boolean = false
)

object PlanCatalog {
    val allPlans: List<InternetPlan> = listOf(
        InternetPlan(
            id = "M1",
            name = "1 GB",
            subtitle = "Mobile data demo pack",
            validity = "24 Hours",
            price = 10,
            type = PlanType.MOBILE
        ),
        InternetPlan(
            id = "M2",
            name = "2 GB",
            subtitle = "Mobile data demo pack",
            validity = "2 Days",
            price = 20,
            type = PlanType.MOBILE,
            badge = "Popular"
        ),
        InternetPlan(
            id = "M5",
            name = "5 GB",
            subtitle = "High-speed data demo pack",
            validity = "7 Days",
            price = 45,
            type = PlanType.MOBILE,
            badge = "Value"
        ),
        InternetPlan(
            id = "M10",
            name = "10 GB",
            subtitle = "Heavy usage demo pack",
            validity = "14 Days",
            price = 85,
            type = PlanType.MOBILE,
            badge = "Best Rate"
        ),
        InternetPlan(
            id = "W30",
            name = "30 Minutes",
            subtitle = "Wi-Fi hotspot demo access",
            validity = "30 Mins",
            price = 5,
            type = PlanType.WIFI
        ),
        InternetPlan(
            id = "W60",
            name = "1 Hour",
            subtitle = "Wi-Fi hotspot demo access",
            validity = "60 Mins",
            price = 10,
            type = PlanType.WIFI,
            badge = "Quick"
        ),
        InternetPlan(
            id = "W1D",
            name = "1 Day",
            subtitle = "Unlimited Wi-Fi demo access",
            validity = "24 Hours",
            price = 30,
            type = PlanType.WIFI,
            badge = "All Day"
        )
    )

    val operators = listOf("JIO", "AIRTEL", "VI", "BSNL")
}

object Validators {
    private val indianMobileRegex = Regex("^[6-9][0-9]{9}$")

    fun isValidIndianMobile(phone: String): Boolean = indianMobileRegex.matches(phone.trim())
}
