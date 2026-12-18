package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.service.KeepAliveForegroundService
import com.example.service.ServicePermissionHelper
import com.example.ui.components.StatusChip
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldMutedContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.ForestSurfaceElevated
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ReviewAmber
import com.example.ui.theme.ReviewAmberBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.PermissionStatusState

private enum class OemBrand(val label: String, val steps: String) {
    OPPO(
        "Oppo",
        "1. افتح الإعدادات ← إدارة التطبيقات ← Payment Tracker.\n" +
            "2. فعّل \"السماح بالتشغيل التلقائي\" (Auto-launch).\n" +
            "3. من استهلاك البطارية اختر \"السماح بالنشاط في الخلفية\".\n" +
            "4. ثبّت التطبيق بالقفل (Lock) في قائمة التطبيقات الحديثة.",
    ),
    XIAOMI(
        "Xiaomi",
        "1. افتح الإعدادات ← التطبيقات ← الأذونات ← التشغيل التلقائي (Autostart) وفعّل Payment Tracker.\n" +
            "2. افتح معلومات التطبيق ← موفر البطارية ← اختر \"لا توجد قيود\" (No restrictions).\n" +
            "3. اسحب التطبيق لأسفل في شاشة المهام الحديثة واضغط أيقونة القفل.",
    ),
    SAMSUNG(
        "Samsung",
        "1. افتح الإعدادات ← العناية بالجهاز ← البطارية ← حدود استخدام الخلفية.\n" +
            "2. أضف Payment Tracker إلى \"التطبيقات التي لا تدخل وضع السكون أبداً\".\n" +
            "3. من معلومات التطبيق ← البطارية ← اختر \"غير مقيّد\" (Unrestricted).",
    ),
    REALME(
        "Realme",
        "1. افتح مدير الهاتف (Phone Manager) ← أذونات الخصوصية ← مدير بدء التشغيل وفعّل Payment Tracker.\n" +
            "2. معلومات التطبيق ← استخدام البطارية ← فعّل \"السماح بالنشاط في الخلفية\" و\"السماح بالتشغيل التلقائي\".",
    ),
}

@Composable
fun PermissionGuideScreen(
    permissionStatus: PermissionStatusState,
    onRefreshStatus: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var notifPostGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val postNotificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifPostGranted = granted
        if (granted) {
            KeepAliveForegroundService.start(context)
        }
        onRefreshStatus()
    }

    val initialBrand = remember {
        val brand = ServicePermissionHelper.detectedBrand()
        when {
            brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") -> OemBrand.XIAOMI
            brand.contains("oppo") -> OemBrand.OPPO
            brand.contains("realme") -> OemBrand.REALME
            else -> OemBrand.SAMSUNG
        }
    }
    var selectedBrand by remember { mutableStateOf(initialBrand) }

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
                    modifier = Modifier.testTag("permissions_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "رجوع",
                        tint = TextPrimary,
                    )
                }
                Column {
                    Text(
                        text = "صلاحيات الرصد والاستمرارية",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "أكمل الخطوات التالية لضمان قراءة الإشعارات 24/7",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        }

        item {
            PermissionStepCard(
                icon = Icons.Rounded.NotificationsActive,
                title = "1. إذن الوصول للإشعارات (Notification Access)",
                description = "يسمح للتطبيق بقراءة إشعارات الدفع والسحب من تطبيقات المحافظ والبنوك المحددة فقط.",
                isGranted = permissionStatus.notificationListenerGranted,
                actionLabel = if (permissionStatus.notificationListenerGranted) "مراجعة الإعدادات" else "منح إذن الإشعارات",
                onAction = {
                    context.startActivity(ServicePermissionHelper.notificationAccessIntent())
                },
                testTag = "perm_notification_access_button",
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                PermissionStepCard(
                    icon = Icons.Rounded.CheckCircle,
                    title = "2. إشعار الخدمة الدائمة (Android 13+)",
                    description = "مطلوب لإظهار إشعار الخدمة المستمرة في شريط الحالة ومنع النظام من إيقاف الخدمة.",
                    isGranted = notifPostGranted,
                    actionLabel = if (notifPostGranted) "مفعل" else "السماح بالإشعارات",
                    onAction = {
                        postNotificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    testTag = "perm_post_notifications_button",
                )
            }
        }

        item {
            PermissionStepCard(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "3. استثناء توفير البطارية",
                description = "يمنع نظام أندرويد من إيقاف مزامنة Supabase أو قطع اتصال الـ Listener أثناء السكون.",
                isGranted = permissionStatus.batteryOptimizationIgnored,
                actionLabel = if (permissionStatus.batteryOptimizationIgnored) "مستثنى بالفعل" else "استثناء من توفير البطارية",
                onAction = {
                    try {
                        context.startActivity(ServicePermissionHelper.batteryOptimizationIntent(context))
                    } catch (_: Exception) {
                        context.startActivity(ServicePermissionHelper.appDetailsIntent(context))
                    }
                },
                testTag = "perm_battery_button",
            )
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ForestOutline, RoundedCornerShape(18.dp)),
                color = ForestSurfaceElevated,
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = "إعدادات الشركات",
                            tint = EmeraldBright,
                        )
                        Text(
                            text = "4. خطوات التشغيل التلقائي (Autostart)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OemBrand.entries.forEach { brand ->
                            FilterChip(
                                selected = selectedBrand == brand,
                                onClick = { selectedBrand = brand },
                                label = { Text(brand.label) },
                                modifier = Modifier.testTag("oem_chip_${brand.name.lowercase()}"),
                            )
                        }
                    }

                    Surface(
                        color = ForestSurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = selectedBrand.steps,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            context.startActivity(ServicePermissionHelper.appDetailsIntent(context))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("فتح صفحة إعدادات التطبيق في النظام")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStepCard(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ForestOutline, RoundedCornerShape(18.dp)),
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
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(imageVector = icon, contentDescription = title, tint = EmeraldBright)
                    Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                StatusChip(
                    label = if (isGranted) "مكتمل" else "مطلوب",
                    textColor = if (isGranted) IncomeGreen else ReviewAmber,
                    bgColor = if (isGranted) EmeraldMutedContainer else ReviewAmberBg,
                )
            }

            Text(text = description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

            Button(
                onClick = onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
            ) {
                Text(actionLabel, color = ObsidianBg)
            }
        }
    }
}
