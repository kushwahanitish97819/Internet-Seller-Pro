package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.InternetPlan
import com.example.data.LedgerType
import com.example.data.OrderEntity
import com.example.data.OrderStatus
import com.example.data.PlanCatalog
import com.example.data.PlanType
import com.example.data.SellerRepository
import com.example.data.UserProfile
import com.example.data.Validators
import com.example.data.WalletTransactionEntity
import com.example.network.BackendHealthClient
import com.example.network.HealthCheckResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab(val route: String, val label: String) {
    HOME("home", "Home"),
    ORDERS("orders", "Orders"),
    WALLET("wallet", "Wallet"),
    PROFILE("profile", "Profile")
}

sealed class AppDestination {
    data class Tab(val tab: MainTab) : AppDestination()
    data object Plans : AppDestination()
    data class Payment(val plan: InternetPlan) : AppDestination()
    data object DataSharing : AppDestination()
    data object Admin : AppDestination()
}

enum class PlanFilter(val label: String) {
    ALL("All"),
    MOBILE("Mobile"),
    WIFI("Wi-Fi")
}

enum class OrderFilter(val label: String) {
    ALL("All"),
    MOBILE("Mobile"),
    WIFI("Wi-Fi")
}

data class AdminMetrics(
    val totalOrders: Int = 0,
    val walletPaidOrders: Int = 0,
    val pendingUnpaidOrders: Int = 0,
    val totalOrderValue: Int = 0,
    val paidOrderValue: Int = 0,
    val totalCredited: Int = 0,
    val totalDebited: Int = 0,
    val mobileOrderCount: Int = 0,
    val wifiOrderCount: Int = 0
)

data class SellerUiState(
    val profile: UserProfile = UserProfile(),
    val walletBalance: Int = 0,
    val orders: List<OrderEntity> = emptyList(),
    val transactions: List<WalletTransactionEntity> = emptyList(),
    val adminMetrics: AdminMetrics = AdminMetrics(),
    val plans: List<InternetPlan> = PlanCatalog.allPlans,
    val selectedPlanFilter: PlanFilter = PlanFilter.ALL,
    val selectedOrderFilter: OrderFilter = OrderFilter.ALL
)

class SellerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SellerRepository(application.applicationContext)

    private val _selectedPlanFilter = MutableStateFlow(PlanFilter.ALL)
    private val _selectedOrderFilter = MutableStateFlow(OrderFilter.ALL)

    private val _destination = MutableStateFlow<AppDestination>(AppDestination.Tab(MainTab.HOME))
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _serverHealth = MutableStateFlow<HealthCheckResult>(HealthCheckResult.Idle)
    val serverHealth: StateFlow<HealthCheckResult> = _serverHealth.asStateFlow()

    private val _serverBaseUrl = MutableStateFlow("")
    val serverBaseUrl: StateFlow<String> = _serverBaseUrl.asStateFlow()

    val uiState: StateFlow<SellerUiState> = combine(
        repository.profile,
        repository.walletBalance,
        repository.orders,
        repository.transactions,
        _selectedPlanFilter,
        _selectedOrderFilter
    ) { values ->
        val profile = values[0] as UserProfile
        val balance = values[1] as Int
        @Suppress("UNCHECKED_CAST")
        val orders = values[2] as List<OrderEntity>
        @Suppress("UNCHECKED_CAST")
        val transactions = values[3] as List<WalletTransactionEntity>
        val planFilter = values[4] as PlanFilter
        val orderFilter = values[5] as OrderFilter

        val metrics = AdminMetrics(
            totalOrders = orders.size,
            walletPaidOrders = orders.count { it.status == OrderStatus.DEMO_WALLET_PAID.displayLabel },
            pendingUnpaidOrders = orders.count { it.status == OrderStatus.DEMO_UNPAID.displayLabel },
            totalOrderValue = orders.sumOf { it.price },
            paidOrderValue = orders
                .filter { it.status == OrderStatus.DEMO_WALLET_PAID.displayLabel }
                .sumOf { it.price },
            totalCredited = transactions
                .filter { it.type == LedgerType.CREDIT.name }
                .sumOf { it.amount },
            totalDebited = transactions
                .filter { it.type == LedgerType.DEBIT.name }
                .sumOf { it.amount },
            mobileOrderCount = orders.count { it.planType == PlanType.MOBILE.label },
            wifiOrderCount = orders.count { it.planType == PlanType.WIFI.label }
        )

        SellerUiState(
            profile = profile,
            walletBalance = balance,
            orders = orders,
            transactions = transactions,
            adminMetrics = metrics,
            plans = PlanCatalog.allPlans,
            selectedPlanFilter = planFilter,
            selectedOrderFilter = orderFilter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SellerUiState()
    )

    fun navigateToTab(tab: MainTab) {
        _destination.value = AppDestination.Tab(tab)
    }

    fun openPlansWithFilter(filter: PlanFilter) {
        _selectedPlanFilter.value = filter
        _destination.value = AppDestination.Plans
    }

    fun openPayment(plan: InternetPlan) {
        _destination.value = AppDestination.Payment(plan)
    }

    fun openDataSharing() {
        _destination.value = AppDestination.DataSharing
    }

    fun openAdminDashboard() {
        _destination.value = AppDestination.Admin
    }

    fun navigateBackToHome() {
        _destination.value = AppDestination.Tab(MainTab.HOME)
    }

    fun navigateBackToProfile() {
        _destination.value = AppDestination.Tab(MainTab.PROFILE)
    }

    fun navigateBackFromPayment() {
        _destination.value = AppDestination.Plans
    }

    fun setPlanFilter(filter: PlanFilter) {
        _selectedPlanFilter.value = filter
    }

    fun setOrderFilter(filter: OrderFilter) {
        _selectedOrderFilter.value = filter
    }

    fun login(name: String, phone: String): String? {
        val trimmedName = name.trim()
        val trimmedPhone = phone.trim()
        if (trimmedName.length < 2) {
            return "Please enter your name (at least 2 characters)."
        }
        if (!Validators.isValidIndianMobile(trimmedPhone)) {
            return "Enter a valid 10-digit mobile number starting with 6-9."
        }
        repository.saveDemoLogin(trimmedName, trimmedPhone)
        _destination.value = AppDestination.Tab(MainTab.HOME)
        _toastMessage.tryEmit("Welcome back, $trimmedName!")
        return null
    }

    fun logout() {
        repository.logout()
        _destination.value = AppDestination.Tab(MainTab.HOME)
    }

    fun addDemoBalance(amountText: String): String? {
        val amount = amountText.trim().toIntOrNull()
            ?: return "Enter a valid whole rupee amount."
        if (amount !in 1..10000) {
            return "Amount must be between ₹1 and ₹10,000."
        }
        viewModelScope.launch {
            if (repository.addDemoWalletBalance(amount)) {
                _toastMessage.tryEmit("Added ₹$amount demo credit to wallet")
            }
        }
        return null
    }

    fun addQuickDemoBalance(amount: Int) {
        viewModelScope.launch {
            if (repository.addDemoWalletBalance(amount)) {
                _toastMessage.tryEmit("Added ₹$amount demo credit to wallet")
            }
        }
    }

    fun createUnpaidDemoOrder(
        plan: InternetPlan,
        recipientPhone: String,
        operatorCode: String
    ) {
        val targetPhone = recipientPhone.ifBlank { uiState.value.profile.phone }
        viewModelScope.launch {
            val order = repository.createUnpaidDemoOrder(
                plan = plan,
                recipientPhone = targetPhone,
                operatorCode = if (plan.type == PlanType.MOBILE) operatorCode else "WIFI-PARTNER"
            )
            _toastMessage.tryEmit("Demo order ${order.id} created (Unpaid)")
            _destination.value = AppDestination.Tab(MainTab.ORDERS)
        }
    }

    fun payWithDemoWallet(
        plan: InternetPlan,
        recipientPhone: String,
        operatorCode: String
    ) {
        val targetPhone = recipientPhone.ifBlank { uiState.value.profile.phone }
        viewModelScope.launch {
            val order = repository.createWalletPaidDemoOrder(
                plan = plan,
                recipientPhone = targetPhone,
                operatorCode = if (plan.type == PlanType.MOBILE) operatorCode else "WIFI-PARTNER"
            )
            if (order != null) {
                _toastMessage.tryEmit("Paid ₹${plan.price} via Demo Wallet • ${order.id}")
                _destination.value = AppDestination.Tab(MainTab.ORDERS)
            } else {
                _toastMessage.tryEmit("Insufficient demo wallet balance. Add demo credit first.")
            }
        }
    }

    fun deleteOrder(orderId: String) {
        viewModelScope.launch {
            repository.deleteOrder(orderId)
            _toastMessage.tryEmit("Removed demo order $orderId")
        }
    }

    fun clearAllDemoData() {
        viewModelScope.launch {
            repository.clearDemoData()
            _toastMessage.tryEmit("All local demo orders and wallet records cleared")
        }
    }

    fun updateServerBaseUrl(url: String) {
        _serverBaseUrl.value = url
        if (_serverHealth.value !is HealthCheckResult.Idle) {
            _serverHealth.value = HealthCheckResult.Idle
        }
    }

    fun checkServerHealth() {
        val target = _serverBaseUrl.value
        _serverHealth.value = HealthCheckResult.Checking
        viewModelScope.launch {
            _serverHealth.value = BackendHealthClient.checkHealth(target)
        }
    }
}
