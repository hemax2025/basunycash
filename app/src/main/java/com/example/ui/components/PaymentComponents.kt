package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.security.ArabicDigitsNormalizer
import com.example.core.security.IsoDateUtils
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionDirection
import com.example.domain.model.TransactionStatus
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldMutedContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.ForestSurfaceElevated
import com.example.ui.theme.ForestSurfaceHigh
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutgoingRed
import com.example.ui.theme.OutgoingRedBg
import com.example.ui.theme.ReviewAmber
import com.example.ui.theme.ReviewAmberBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiInspectUiState

@Composable
fun TransactionRowCard(
    transaction: Transaction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isIncoming = transaction.direction == TransactionDirection.IN
    val amountColor = if (isIncoming) IncomeGreen else OutgoingRed
    val arrowBg = if (isIncoming) IncomeGreenBg else OutgoingRedBg
    val directionIcon = if (isIncoming) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward
    val directionDesc = if (isIncoming) {
        stringResource(R.string.cd_direction_in)
    } else {
        stringResource(R.string.cd_direction_out)
    }

    val counterpartyText = when {
        !transaction.counterpartyName.isNullOrBlank() && !transaction.counterpartyPhone.isNullOrBlank() ->
            "${transaction.counterpartyName} • ${transaction.counterpartyPhone}"
        !transaction.counterpartyName.isNullOrBlank() -> transaction.counterpartyName
        !transaction.counterpartyPhone.isNullOrBlank() -> transaction.counterpartyPhone
        else -> "طرف غير محدد"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, ForestOutline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("transaction_card_${transaction.id}"),
        color = ForestSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(arrowBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = directionIcon,
                    contentDescription = directionDesc,
                    tint = amountColor,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = transaction.sourceName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (transaction.status == TransactionStatus.REVIEW) {
                        StatusChip(
                            label = "مراجعة",
                            textColor = ReviewAmber,
                            bgColor = ReviewAmberBg,
                        )
                    } else if (transaction.status == TransactionStatus.CONFIRMED) {
                        StatusChip(
                            label = "مؤكد",
                            textColor = EmeraldBright,
                            bgColor = EmeraldMutedContainer,
                        )
                    }
                }

                Text(
                    text = counterpartyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = IsoDateUtils.formatArabicDateTime(transaction.occurredAtMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                    if (!transaction.referenceNo.isNullOrBlank()) {
                        Text(
                            text = "• #${transaction.referenceNo}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${if (isIncoming) "+" else "-"}${ArabicDigitsNormalizer.formatEgp(transaction.amount)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = amountColor,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "ج.م",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                    Icon(
                        imageVector = if (transaction.isSynced) Icons.Rounded.CloudDone else Icons.Rounded.CloudQueue,
                        contentDescription = if (transaction.isSynced) "متزامنة" else "في انتظار المزامنة",
                        tint = if (transaction.isSynced) EmeraldBright else TextMuted,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun StatusChip(
    label: String,
    textColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun SourceCategoryIcon(sourceName: String, modifier: Modifier = Modifier) {
    val icon = when {
        sourceName.contains("إنستا") || sourceName.contains("Insta", ignoreCase = true) -> Icons.Rounded.Bolt
        sourceName.contains("بنك") || sourceName.contains("CIB", ignoreCase = true) ||
            sourceName.contains("الأهلي") -> Icons.Rounded.AccountBalance
        else -> Icons.Rounded.AccountBalanceWallet
    }
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ForestSurfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = sourceName,
            tint = EmeraldBright,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun ActionBannerCard(
    title: String,
    subtitle: String,
    isWarning: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bg = if (isWarning) ReviewAmberBg else EmeraldMutedContainer
    val accent = if (isWarning) ReviewAmber else EmeraldBright
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = bg,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(26.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "فتح",
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun TransactionDetailDialog(
    transaction: Transaction,
    aiInspectState: AiInspectUiState = AiInspectUiState.Idle,
    onInspectWithAi: (Transaction) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (id: String, amount: Double, direction: TransactionDirection, counterparty: String?) -> Unit,
    onIgnore: (id: String) -> Unit,
) {
    var amountText by remember(transaction.id) {
        mutableStateOf(if (transaction.amount > 0.0) transaction.amount.toString() else "")
    }
    var counterpartyText by remember(transaction.id) {
        mutableStateOf(transaction.counterpartyName.orEmpty())
    }
    var selectedDirection by remember(transaction.id) {
        mutableStateOf(transaction.direction)
    }

    LaunchedEffect(aiInspectState) {
        if (aiInspectState is AiInspectUiState.Success) {
            val ext = aiInspectState.extraction
            if (ext.amount > 0.0) {
                amountText = ext.amount.toString()
            }
            ext.direction?.let { selectedDirection = it }
            ext.counterpartyName?.takeIf { it.isNotBlank() }?.let { counterpartyText = it }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForestSurfaceElevated,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = transaction.sourceName,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                Text(
                    text = IsoDateUtils.formatArabicDateTime(transaction.occurredAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "نص الإشعار الأصلي:",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
                Surface(
                    color = ForestSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = transaction.rawText,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(10.dp),
                    )
                }

                OutlinedButton(
                    onClick = { onInspectWithAi(transaction) },
                    enabled = aiInspectState !is AiInspectUiState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_detail_ai_inspect_button"),
                ) {
                    if (aiInspectState is AiInspectUiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = EmeraldBright,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جاري فحص الإشعار بالذكاء الاصطناعي...", color = EmeraldBright)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "فحص بالذكاء الاصطناعي",
                            tint = EmeraldBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("فحص واستخراج المبلغ بالذكاء الاصطناعي", color = EmeraldBright)
                    }
                }

                when (aiInspectState) {
                    is AiInspectUiState.Success -> {
                        val reason = aiInspectState.extraction.reasonAr
                        val summary = if (!aiInspectState.extraction.isFinancialTransaction) {
                            "نتيجة AI: ليس إشعار معاملة مالية ($reason)"
                        } else if (reason.isNotBlank()) {
                            "نتيجة AI: $reason"
                        } else {
                            "تم تحديث المبلغ والاتجاه بواسطة الذكاء الاصطناعي"
                        }
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBright,
                        )
                    }
                    is AiInspectUiState.Error -> {
                        Text(
                            text = aiInspectState.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = OutgoingRed,
                        )
                    }
                    else -> Unit
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedDirection == TransactionDirection.IN,
                        onClick = { selectedDirection = TransactionDirection.IN },
                        label = { Text("استلام (+)") },
                    )
                    FilterChip(
                        selected = selectedDirection == TransactionDirection.OUT,
                        onClick = { selectedDirection = TransactionDirection.OUT },
                        label = { Text("صادر (-)") },
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ (ج.م)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_detail_amount_input"),
                )

                OutlinedTextField(
                    value = counterpartyText,
                    onValueChange = { counterpartyText = it },
                    label = { Text("اسم الطرف الآخر (اختياري)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_detail_counterparty_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedAmount = ArabicDigitsNormalizer.parseAmount(amountText) ?: transaction.amount
                    onSave(transaction.id, parsedAmount, selectedDirection, counterpartyText)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier.testTag("tx_detail_save_button"),
            ) {
                Text("حفظ التعديل", color = ObsidianBg)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = {
                        onIgnore(transaction.id)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("tx_detail_ignore_button"),
                ) {
                    Text("تجاهل", color = OutgoingRed)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("tx_detail_close_button"),
                ) {
                    Text("إغلاق", color = TextSecondary)
                }
            }
        },
    )
}
