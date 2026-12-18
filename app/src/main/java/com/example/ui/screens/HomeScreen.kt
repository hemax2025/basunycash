package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.security.ArabicDigitsNormalizer
import com.example.domain.model.DailySummary
import com.example.domain.model.Transaction
import com.example.ui.components.ActionBannerCard
import com.example.ui.components.SourceCategoryIcon
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurfaceElevated
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutgoingRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.PermissionStatusState

@Composable
fun HomeScreen(
    summary: DailySummary,
    recentTransactions: List<Transaction>,
    onlineDevicesCount: Int,
    permissionStatus: PermissionStatusState,
    lastSyncError: String?,
    lastAiError: String?,
    onDismissAiError: () -> Unit,
    onRetrySync: () -> Unit,
    onSeeAllTransactions: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenDevices: () -> Unit,
    onSelectTransaction: (Transaction) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_brand_logo),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height(36.dp)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.app_name_ar),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = "ملخص التدفقات المالية اليوم",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ForestSurfaceElevated,
                    modifier = Modifier.border(1.dp, ForestOutline, RoundedCornerShape(12.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "حالة الرصد",
                            tint = if (permissionStatus.notificationListenerGranted) EmeraldBright else OutgoingRed,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (permissionStatus.notificationListenerGranted) "الرصد نشط" else "غير مفعل",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                        )
                    }
                }
            }
        }

        if (!permissionStatus.notificationListenerGranted) {
            item {
                ActionBannerCard(
                    title = "فعّل إذن قراءة الإشعارات",
                    subtitle = "اضغط هنا لمنح صلاحية رصد إشعارات المحافظ والبنوك تلقائياً",
                    isWarning = true,
                    onClick = onOpenPermissions,
                    testTag = "home_permission_banner",
                )
            }
        }

        if (summary.reviewCount > 0) {
            item {
                ActionBannerCard(
                    title = "${summary.reviewCount} عمليات تحتاج مراجعة يدوية",
                    subtitle = "اضغط لمراجعة وتأكيد العمليات غير المؤكدة",
                    isWarning = true,
                    onClick = onOpenReview,
                    testTag = "home_review_banner",
                )
            }
        }

        if (!lastSyncError.isNullOrBlank()) {
            item {
                ActionBannerCard(
                    title = lastSyncError,
                    subtitle = "اضغط لإعادة محاولة الإرسال إلى Supabase الآن",
                    isWarning = true,
                    onClick = onRetrySync,
                    testTag = "home_sync_error_banner",
                )
            }
        }

        if (!lastAiError.isNullOrBlank()) {
            item {
                ActionBannerCard(
                    title = "تنبيه فحص الذكاء الاصطناعي",
                    subtitle = "$lastAiError (اضغط لإخفاء التنبيه)",
                    isWarning = true,
                    onClick = onDismissAiError,
                    testTag = "home_ai_error_banner",
                )
            }
        }

        item {
            TodayHeroSummaryCard(summary = summary)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KpiMiniCard(
                    title = "التحويلات اليوم",
                    value = summary.totalCount.toString(),
                    icon = Icons.Rounded.SwapHoriz,
                    accent = EmeraldBright,
                    modifier = Modifier.weight(1f),
                    onClick = onSeeAllTransactions,
                    testTag = "home_kpi_tx_count",
                )
                KpiMiniCard(
                    title = "الأجهزة المتصلة",
                    value = onlineDevicesCount.toString(),
                    icon = Icons.Rounded.Devices,
                    accent = EmeraldPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDevices,
                    testTag = "home_kpi_devices",
                )
            }
        }

        if (summary.bySource.isNotEmpty()) {
            item {
                Text(
                    text = "التفصيل حسب المصدر",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            }
            items(summary.bySource, key = { it.sourceName }) { breakdown ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ForestOutline, RoundedCornerShape(14.dp)),
                    color = ForestSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SourceCategoryIcon(breakdown.sourceName)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = breakdown.sourceName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = "${breakdown.txCount} عملية",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "+${ArabicDigitsNormalizer.formatEgp(breakdown.totalIn)}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodyMedium,
                                color = IncomeGreen,
                            )
                            Text(
                                text = "-${ArabicDigitsNormalizer.formatEgp(breakdown.totalOut)}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = OutgoingRed,
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "أحدث 4 عمليات",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                TextButton(
                    onClick = onSeeAllTransactions,
                    modifier = Modifier.testTag("home_see_all_button"),
                ) {
                    Text(
                        text = "عرض الكل",
                        color = EmeraldBright,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (recentTransactions.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ForestOutline, RoundedCornerShape(18.dp)),
                    color = ForestSurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = "لا توجد عمليات بعد",
                            tint = EmeraldBright,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "لا توجد عمليات مسجلة اليوم",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "بمجرد وصول إشعار دفع أو سحب من فودافون كاش أو الأهلي أو إنستاباي سيظهر هنا فوراً.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            }
        } else {
            items(recentTransactions, key = { it.id }) { tx ->
                TransactionRowCard(
                    transaction = tx,
                    onClick = {
                        if (tx.status == com.example.domain.model.TransactionStatus.REVIEW) {
                            onOpenReview()
                        } else {
                            onSelectTransaction(tx)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun TodayHeroSummaryCard(summary: DailySummary) {
    val netColor = if (summary.netAmount >= 0.0) EmeraldBright else OutgoingRed
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, EmeraldPrimary.copy(alpha = 0.4f), RoundedCornerShape(22.dp)),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_vault_header_1796710866239),
            contentDescription = stringResource(R.string.cd_vault_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .alpha(0.35f),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            EmeraldDeep.copy(alpha = 0.72f),
                            ForestSurfaceElevated.copy(alpha = 0.88f),
                        )
                    )
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "صافي اليوم",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = ArabicDigitsNormalizer.formatEgp(summary.netAmount),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.displaySmall,
                    color = netColor,
                )
                Text(
                    text = "ج.م",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryDirectionPill(
                    label = "مستلم",
                    amount = summary.totalIn,
                    color = IncomeGreen,
                    isIncoming = true,
                    modifier = Modifier.weight(1f),
                )
                SummaryDirectionPill(
                    label = "مسحوب",
                    amount = summary.totalOut,
                    color = OutgoingRed,
                    isIncoming = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SummaryDirectionPill(
    label: String,
    amount: Double,
    color: Color,
    isIncoming: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = ObsidianBg.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (isIncoming) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(18.dp),
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                Text(
                    text = "${ArabicDigitsNormalizer.formatEgp(amount)} ج.م",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    color = color,
                )
            }
        }
    }
}

@Composable
private fun KpiMiniCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .border(1.dp, ForestOutline, RoundedCornerShape(16.dp))
            .testTag(testTag),
        color = ForestSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(24.dp),
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
            }
        }
    }
}
