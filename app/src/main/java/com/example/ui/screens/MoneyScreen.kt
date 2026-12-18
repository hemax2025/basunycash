package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.security.ArabicDigitsNormalizer
import com.example.domain.model.DailySummary
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionStatus
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldMutedContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.ForestSurfaceElevated
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MoneyFilterState
import com.example.ui.viewmodel.MoneyFilterTab
import com.example.ui.viewmodel.PaymentTrackerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyScreen(
    summary: DailySummary,
    transactions: List<Transaction>,
    filterState: MoneyFilterState,
    distinctSources: List<String>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onFilterTabChange: (MoneyFilterTab) -> Unit,
    onSourceFilterChange: (String?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onOpenReview: () -> Unit,
    onSelectTransaction: (Transaction) -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, EmeraldPrimary.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
                    color = ForestSurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "إجمالي المستلم اليوم",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                        )
                        Text(
                            text = "${ArabicDigitsNormalizer.formatEgp(summary.totalIn)} ج.م",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            color = IncomeGreen,
                        )
                        if (summary.bySource.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                summary.bySource.forEach { src ->
                                    Surface(
                                        color = ForestSurface,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.border(1.dp, ForestOutline, RoundedCornerShape(10.dp)),
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                            Text(
                                                text = src.sourceName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                            )
                                            Text(
                                                text = "+${ArabicDigitsNormalizer.formatEgp(src.totalIn)} ج.م",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = EmeraldBright,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = filterState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("money_search_input"),
                    placeholder = {
                        Text(
                            text = "ابحث بالاسم أو الهاتف أو المرجع...",
                            color = TextMuted,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "بحث",
                            tint = EmeraldBright,
                        )
                    },
                    trailingIcon = {
                        if (filterState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "مسح البحث",
                                    tint = TextSecondary,
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = ForestOutline,
                        focusedContainerColor = ForestSurface,
                        unfocusedContainerColor = ForestSurface,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = filterState.tab == MoneyFilterTab.ALL && filterState.selectedSource == null,
                        onClick = {
                            onFilterTabChange(MoneyFilterTab.ALL)
                            onSourceFilterChange(null)
                        },
                        label = { Text("الكل") },
                        modifier = Modifier.testTag("filter_chip_all"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldMutedContainer,
                            selectedLabelColor = EmeraldBright,
                        ),
                    )
                    FilterChip(
                        selected = filterState.tab == MoneyFilterTab.REVIEW,
                        onClick = {
                            onFilterTabChange(MoneyFilterTab.REVIEW)
                            onSourceFilterChange(null)
                        },
                        label = { Text("مراجعة (${summary.reviewCount})") },
                        modifier = Modifier.testTag("filter_chip_review"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldMutedContainer,
                            selectedLabelColor = EmeraldBright,
                        ),
                    )
                    distinctSources.forEach { source ->
                        FilterChip(
                            selected = filterState.selectedSource == source,
                            onClick = {
                                onFilterTabChange(MoneyFilterTab.ALL)
                                onSourceFilterChange(if (filterState.selectedSource == source) null else source)
                            },
                            label = { Text(source) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldMutedContainer,
                                selectedLabelColor = EmeraldBright,
                            ),
                        )
                    }
                }
            }

            if (transactions.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "لا توجد عمليات مطابقة للبحث أو الفلتر الحالي",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextMuted,
                        )
                    }
                }
            } else {
                items(transactions, key = { it.id }) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        onClick = {
                            if (tx.status == TransactionStatus.REVIEW) {
                                onOpenReview()
                            } else {
                                onSelectTransaction(tx)
                            }
                        },
                    )
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = onPrevPage,
                            enabled = filterState.pageIndex > 0,
                            modifier = Modifier.testTag("money_prev_page"),
                        ) {
                            Text("السابق")
                        }
                        Text(
                            text = "الصفحة ${filterState.pageIndex + 1} (${transactions.size} / ${PaymentTrackerViewModel.PAGE_SIZE})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Button(
                            onClick = onNextPage,
                            enabled = transactions.size >= PaymentTrackerViewModel.PAGE_SIZE,
                            modifier = Modifier.testTag("money_next_page"),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        ) {
                            Text("التالي", color = ObsidianBg)
                        }
                    }
                }
            }
        }
    }
}
