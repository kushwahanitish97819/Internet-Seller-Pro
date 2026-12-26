package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CallReceived
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.DemoNoticeBanner
import com.example.ui.components.RecentOrderCompactRow
import com.example.ui.components.ServiceCategoryCard
import com.example.ui.components.UpiQuickActionButton
import com.example.ui.components.WalletHeroCard
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.LightBlueTint
import com.example.ui.theme.SuccessContainer
import com.example.viewmodel.PlanFilter
import com.example.viewmodel.SellerUiState

@Composable
fun HomeScreen(
    uiState: SellerUiState,
    onOpenPlans: (PlanFilter) -> Unit,
    onOpenWallet: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenSharing: () -> Unit,
    modifier: Modifier = Modifier
) {
    var infoDialogTitle by remember { mutableStateOf<String?>(null) }
    var infoDialogMessage by remember { mutableStateOf("") }

    if (infoDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { infoDialogTitle = null },
            title = { Text(infoDialogTitle.orEmpty()) },
            text = { Text(infoDialogMessage) },
            confirmButton = {
                TextButton(onClick = { infoDialogTitle = null }) {
                    Text("Got it")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            WalletHeroCard(
                balance = uiState.walletBalance,
                orderCount = uiState.orders.size,
                onAddClick = onOpenWallet,
                onWithdrawClick = {
                    infoDialogTitle = "Withdrawals Require Live Gateway"
                    infoDialogMessage = "Bank and UPI payouts require an authorized payment partner and KYC verification. No real funds are held in this local demo wallet."
                }
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "UPI Payments",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    UpiQuickActionButton(
                        title = "Scan & Pay",
                        icon = Icons.Rounded.QrCodeScanner,
                        testTag = "upi_scan_pay",
                        onClick = {
                            infoDialogTitle = "Scan & Pay (Demo)"
                            infoDialogMessage = "QR scanning and merchant UPI payment routing require an approved payment gateway SDK and server-side webhook confirmation."
                        },
                        modifier = Modifier.weight(1f)
                    )
                    UpiQuickActionButton(
                        title = "Send",
                        icon = Icons.Rounded.Send,
                        testTag = "upi_send",
                        onClick = {
                            infoDialogTitle = "UPI Send (Demo)"
                            infoDialogMessage = "Direct UPI transfers are not enabled in this demo build. Configure an authorized PSP backend to initiate verified transfers."
                        },
                        modifier = Modifier.weight(1f)
                    )
                    UpiQuickActionButton(
                        title = "Receive",
                        icon = Icons.Rounded.CallReceived,
                        testTag = "upi_receive",
                        onClick = {
                            infoDialogTitle = "Receive Payment (Demo)"
                            infoDialogMessage = "Dynamic payment QR codes and verified deposit callbacks are issued through your live backend payment webhook."
                        },
                        modifier = Modifier.weight(1f)
                    )
                    UpiQuickActionButton(
                        title = "UPI ID",
                        icon = Icons.Rounded.AccountBalance,
                        testTag = "upi_id_settings",
                        onClick = {
                            infoDialogTitle = "UPI ID Settings"
                            infoDialogMessage = "Connect your verified business VPA on the backend server before accepting customer payments."
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Quick Services",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ServiceCategoryCard(
                        title = "Mobile Recharge",
                        subtitle = "1 GB to 10 GB packs",
                        icon = Icons.Rounded.PhoneAndroid,
                        accent = MaterialTheme.colorScheme.primary,
                        containerAccent = LightBlueTint,
                        testTag = "service_mobile_card",
                        onClick = { onOpenPlans(PlanFilter.MOBILE) },
                        modifier = Modifier.weight(1f)
                    )
                    ServiceCategoryCard(
                        title = "Internet Plans",
                        subtitle = "Browse all demo packs",
                        icon = Icons.Rounded.Wifi,
                        accent = MaterialTheme.colorScheme.secondary,
                        containerAccent = IndigoContainer,
                        testTag = "service_plans_card",
                        onClick = { onOpenPlans(PlanFilter.ALL) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ServiceCategoryCard(
                        title = "Wi-Fi Hotspot",
                        subtitle = "30 min to 1 day access",
                        icon = Icons.Rounded.WifiTethering,
                        accent = MaterialTheme.colorScheme.primary,
                        containerAccent = LightBlueTint,
                        testTag = "service_wifi_card",
                        onClick = { onOpenPlans(PlanFilter.WIFI) },
                        modifier = Modifier.weight(1f)
                    )
                    ServiceCategoryCard(
                        title = "Data Sharing",
                        subtitle = "Operator eligibility info",
                        icon = Icons.Rounded.Share,
                        accent = MaterialTheme.colorScheme.tertiary,
                        containerAccent = SuccessContainer,
                        testTag = "service_sharing_card",
                        onClick = onOpenSharing,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Transactions",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "View All",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenOrders)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }

        if (uiState.orders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No demo transactions yet",
                    subtitle = "Open Mobile Recharge or Internet Plans to create your first local demo order.",
                    actionLabel = "Browse Plans",
                    onAction = { onOpenPlans(PlanFilter.ALL) }
                )
            }
        } else {
            items(uiState.orders.take(4), key = { it.id }) { order ->
                RecentOrderCompactRow(
                    order = order,
                    onClick = onOpenOrders
                )
            }
        }

        item {
            DemoNoticeBanner(text = stringResource(R.string.demo_banner_short))
            Spacer(Modifier.height(8.dp))
        }
    }
}
