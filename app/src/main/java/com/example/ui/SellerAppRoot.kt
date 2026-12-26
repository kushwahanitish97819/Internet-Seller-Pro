package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.DataSharingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.PaymentScreen
import com.example.ui.screens.PlansScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LightBlueTint
import com.example.ui.theme.NavyBlue
import com.example.viewmodel.AppDestination
import com.example.viewmodel.MainTab
import com.example.viewmodel.SellerViewModel

private data class NavTabMeta(
    val tab: MainTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    NavTabMeta(MainTab.HOME, Icons.Rounded.Home, Icons.Outlined.Home),
    NavTabMeta(MainTab.ORDERS, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavTabMeta(MainTab.WALLET, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    NavTabMeta(MainTab.PROFILE, Icons.Rounded.Person, Icons.Outlined.Person)
)

@Composable
fun SellerAppRoot(
    viewModel: SellerViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val serverBaseUrl by viewModel.serverBaseUrl.collectAsStateWithLifecycle()
    val serverHealth by viewModel.serverHealth.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showNotifications by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (!uiState.profile.isLoggedIn) {
        LoginScreen(
            initialName = uiState.profile.name,
            initialPhone = uiState.profile.phone,
            onLogin = viewModel::login
        )
        return
    }

    if (showNotifications) {
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            title = { Text("Notifications") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (uiState.orders.isEmpty()) {
                            "No new alerts yet. Local demo order and wallet activity will appear here."
                        } else {
                            "Latest order: ${uiState.orders.first().planName} (${uiState.orders.first().status})."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Demo Mode: Push notifications require live backend integration.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotifications = false }) {
                    Text("Close")
                }
            }
        )
    }

    val currentTab = (destination as? AppDestination.Tab)?.tab

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = if (useRail || currentTab == null) {
                WindowInsets.navigationBars
            } else {
                WindowInsets(0, 0, 0, 0)
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (currentTab == MainTab.HOME) {
                    HomeTopBar(
                        userName = uiState.profile.name,
                        onNotificationsClick = { showNotifications = true }
                    )
                } else {
                    CompactTopBar(
                        onNotificationsClick = { showNotifications = true }
                    )
                }
            },
            bottomBar = {
                if (!useRail && currentTab != null) {
                    Surface(
                        color = CrispWhite,
                        shadowElevation = 4.dp
                    ) {
                        NavigationBar(
                            containerColor = CrispWhite,
                            contentColor = NavyBlue,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            mainTabs.forEach { item ->
                                val selected = item.tab == currentTab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateToTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = item.tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = NavyBlue,
                                        selectedTextColor = NavyBlue,
                                        indicatorColor = LightBlueTint,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_${item.tab.route}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = CrispWhite,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.size(12.dp))
                        mainTabs.forEach { item ->
                            val selected = item.tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateToTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.tab.label
                                    )
                                },
                                label = {
                                    Text(item.tab.label, style = MaterialTheme.typography.labelSmall)
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = NavyBlue,
                                    selectedTextColor = NavyBlue,
                                    indicatorColor = LightBlueTint,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_${item.tab.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    AnimatedContent(
                        targetState = destination,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(220)) togetherWith
                                fadeOut(animationSpec = tween(160))
                        },
                        label = "destination_transition",
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) { target ->
                        when (target) {
                            is AppDestination.Tab -> when (target.tab) {
                                MainTab.HOME -> HomeScreen(
                                    uiState = uiState,
                                    onOpenPlans = viewModel::openPlansWithFilter,
                                    onOpenWallet = { viewModel.navigateToTab(MainTab.WALLET) },
                                    onOpenOrders = { viewModel.navigateToTab(MainTab.ORDERS) },
                                    onOpenSharing = viewModel::openDataSharing
                                )
                                MainTab.ORDERS -> OrdersScreen(
                                    orders = uiState.orders,
                                    selectedFilter = uiState.selectedOrderFilter,
                                    onFilterChange = viewModel::setOrderFilter,
                                    onDeleteOrder = viewModel::deleteOrder,
                                    onBrowsePlans = { viewModel.openPlansWithFilter(com.example.viewmodel.PlanFilter.ALL) }
                                )
                                MainTab.WALLET -> WalletScreen(
                                    balance = uiState.walletBalance,
                                    transactions = uiState.transactions,
                                    onAddCustomAmount = viewModel::addDemoBalance,
                                    onAddQuickAmount = viewModel::addQuickDemoBalance
                                )
                                MainTab.PROFILE -> ProfileScreen(
                                    profile = uiState.profile,
                                    walletBalance = uiState.walletBalance,
                                    orderCount = uiState.orders.size,
                                    onOpenAdmin = viewModel::openAdminDashboard,
                                    onClearDemoData = viewModel::clearAllDemoData,
                                    onLogout = viewModel::logout
                                )
                            }
                            AppDestination.Plans -> PlansScreen(
                                plans = uiState.plans,
                                selectedFilter = uiState.selectedPlanFilter,
                                onFilterChange = viewModel::setPlanFilter,
                                onSelectPlan = viewModel::openPayment,
                                onBack = viewModel::navigateBackToHome
                            )
                            is AppDestination.Payment -> PaymentScreen(
                                plan = target.plan,
                                defaultPhone = uiState.profile.phone,
                                walletBalance = uiState.walletBalance,
                                onBack = viewModel::navigateBackFromPayment,
                                onCreateUnpaidOrder = { phone, operator ->
                                    viewModel.createUnpaidDemoOrder(target.plan, phone, operator)
                                },
                                onPayWithWallet = { phone, operator ->
                                    viewModel.payWithDemoWallet(target.plan, phone, operator)
                                }
                            )
                            AppDestination.DataSharing -> DataSharingScreen(
                                onBack = viewModel::navigateBackToHome
                            )
                            AppDestination.Admin -> AdminScreen(
                                metrics = uiState.adminMetrics,
                                orders = uiState.orders,
                                serverBaseUrl = serverBaseUrl,
                                serverHealth = serverHealth,
                                onServerBaseUrlChange = viewModel::updateServerBaseUrl,
                                onCheckServerHealth = viewModel::checkServerHealth,
                                onBack = viewModel::navigateBackToProfile
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    userName: String,
    onNotificationsClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = NavyBlue,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Welcome back, ${userName.ifBlank { "Seller" }}!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onNotificationsClick,
                modifier = Modifier.testTag("notifications_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(LightBlueTint, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = "Notifications",
                        tint = NavyBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactTopBar(
    onNotificationsClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                color = NavyBlue,
                fontWeight = FontWeight.Bold
            )
            IconButton(
                onClick = onNotificationsClick,
                modifier = Modifier.testTag("notifications_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = "Notifications",
                    tint = NavyBlue
                )
            }
        }
        HorizontalDivider(color = HairlineBorder, thickness = 1.dp)
    }
}
