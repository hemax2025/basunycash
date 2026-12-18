package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.security.ArabicDigitsNormalizer
import com.example.core.security.IsoDateUtils
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionDirection
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.ForestSurfaceElevated
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutgoingRed
import com.example.ui.theme.ReviewAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ReviewScreen(
    reviewQueue: List<Transaction>,
    onConfirm: (id: String, amount: Double, direction: TransactionDirection, counterparty: String?) -> Unit,
    onIgnore: (id: String) -> Unit,
    onBack: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("review_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "رجوع",
                        tint = TextPrimary,
                    )
                }
                Column {
                    Text(
                        text = "مراجعة العمليات غير المؤكدة",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "عدّل البيانات أو أكّد العملية أو تجاهلها",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        }

        if (reviewQueue.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ForestOutline, RoundedCornerShape(18.dp)),
                    color = ForestSurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "لا توجد مراجعات",
                            tint = EmeraldBright,
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = "لا توجد عمليات بحاجة لمراجعة",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }
                }
            }
        } else {
            items(reviewQueue, key = { it.id }) { tx ->
                ReviewTransactionItemCard(
                    tx = tx,
                    onConfirm = onConfirm,
                    onIgnore = onIgnore,
                )
            }
        }
    }
}

@Composable
private fun ReviewTransactionItemCard(
    tx: Transaction,
    onConfirm: (id: String, amount: Double, direction: TransactionDirection, counterparty: String?) -> Unit,
    onIgnore: (id: String) -> Unit,
) {
    var amountText by remember(tx.id) { mutableStateOf(tx.amount.toString()) }
    var counterpartyText by remember(tx.id) { mutableStateOf(tx.counterpartyName.orEmpty()) }
    var selectedDirection by remember(tx.id) { mutableStateOf(tx.direction) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ReviewAmber.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
        color = ForestSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = tx.sourceName,
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldBright,
                )
                Text(
                    text = IsoDateUtils.formatArabicDateTime(tx.occurredAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }

            Surface(
                color = ForestSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = tx.rawText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(10.dp),
                )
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
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = counterpartyText,
                onValueChange = { counterpartyText = it },
                label = { Text("اسم الطرف الآخر (اختياري)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { onIgnore(tx.id) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("review_ignore_${tx.id}"),
                ) {
                    Text("تجاهل", color = OutgoingRed)
                }
                Button(
                    onClick = {
                        val parsedAmount = ArabicDigitsNormalizer.parseAmount(amountText) ?: tx.amount
                        onConfirm(tx.id, parsedAmount, selectedDirection, counterpartyText)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("review_confirm_${tx.id}"),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                ) {
                    Text("تأكيد وحفظ", color = ObsidianBg)
                }
            }
        }
    }
}
