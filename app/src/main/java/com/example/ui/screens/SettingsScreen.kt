package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppPreferences
import com.example.domain.model.SourceApp
import com.example.domain.model.TeamMember
import com.example.domain.model.TeamRole
import com.example.ui.components.StatusChip
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldMutedContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurfaceElevated
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutgoingRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.PermissionStatusState

@Composable
fun SettingsScreen(
    userContact: String,
    isSignedIn: Boolean,
    isSupabaseConfigured: Boolean,
    preferences: AppPreferences,
    permissionStatus: PermissionStatusState,
    activeSourceApps: List<SourceApp>,
    teamMembers: List<TeamMember>,
    onToggleKeepAlive: (Boolean) -> Unit,
    onToggleHeartbeat: (Boolean) -> Unit,
    onToggleMonitorIncomingOnly: (Boolean) -> Unit,
    onToggleAiParser: (Boolean) -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAuth: () -> Unit,
    onInviteTeamMember: (name: String, email: String, role: TeamRole) -> Unit,
    onSignOut: () -> Unit,
) {
    var showSourcesDialog by remember { mutableStateOf(false) }
    var showTeamDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showSupportDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "الإعدادات",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
            )
        }

        // Account Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ForestOutline, RoundedCornerShape(18.dp)),
                color = ForestSurfaceElevated,
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = "الحساب",
                        tint = EmeraldBright,
                        modifier = Modifier.size(40.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userContact,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (isSignedIn) "متصل بـ Supabase" else if (isSupabaseConfigured) "غير مسجل الدخول" else "وضع محلي (Room)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                    if (!isSignedIn) {
                        Button(
                            onClick = onOpenAuth,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier.testTag("settings_login_button"),
                        ) {
                            Text("دخول", color = ObsidianBg)
                        }
                    }
                }
            }
        }

        // Service & Preferences
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ForestOutline, RoundedCornerShape(18.dp)),
                color = ForestSurfaceElevated,
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "التفضيلات والاستمرارية",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldBright,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("الخدمة الدائمة في الخلفية", color = TextPrimary, style = MaterialTheme.typography.bodyLarge)
                            Text("إشعار ثابت لضمان عدم إغلاق قارئ الإشعارات", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(
                            checked = preferences.keepAliveServiceEnabled,
                            onCheckedChange = onToggleKeepAlive,
                            modifier = Modifier.testTag("settings_keep_alive_switch"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("نبض الاتصال كل دقيقتين", color = TextPrimary, style = MaterialTheme.typography.bodyLarge)
                            Text("تحديث حالة \"متصل الآن\" في لوحة الأجهزة", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(
                            checked = preferences.heartbeatEnabled,
                            onCheckedChange = onToggleHeartbeat,
                            modifier = Modifier.testTag("settings_heartbeat_switch"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("مراقبة الإيداع والاستلام فقط", color = TextPrimary, style = MaterialTheme.typography.bodyLarge)
                            Text("رصد عمليات الإيداع واستلام الأموال فقط في الخلفية", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(
                            checked = preferences.monitorIncomingOnly,
                            onCheckedChange = onToggleMonitorIncomingOnly,
                            modifier = Modifier.testTag("settings_incoming_only_switch"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("فحص الإشعارات بالذكاء الاصطناعي (Gemini)", color = TextPrimary, style = MaterialTheme.typography.bodyLarge)
                            Text("تحليل دقيق لمبلغ الإيداع والسحب ومنع التضارب مع الرصيد", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(
                            checked = preferences.aiParserEnabled,
                            onCheckedChange = onToggleAiParser,
                            modifier = Modifier.testTag("settings_ai_parser_switch"),
                        )
                    }
                }
            }
        }

        // Settings Navigation Rows
        item {
            SettingsActionRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "صلاحيات الإشعارات والبطارية",
                subtitle = if (permissionStatus.notificationListenerGranted) "الإذن مفعل" else "بحاجة للتفعيل",
                badgeText = if (permissionStatus.notificationListenerGranted) "مفعل" else "مطلوب",
                onClick = onOpenPermissions,
                testTag = "settings_permissions_row",
            )
        }

        item {
            SettingsActionRow(
                icon = Icons.Rounded.Apps,
                title = "التطبيقات والبنوك المدعومة",
                subtitle = "${activeSourceApps.size} مصدر نشط من جدول source_apps",
                onClick = { showSourcesDialog = true },
                testTag = "settings_sources_row",
            )
        }

        item {
            SettingsActionRow(
                icon = Icons.Rounded.Group,
                title = "الفريق والصلاحيات (كاشير / مدير)",
                subtitle = if (teamMembers.isEmpty()) "إدارة صلاحيات الكاشير والمدير" else "${teamMembers.size} عضو مسجل",
                onClick = { showTeamDialog = true },
                testTag = "settings_team_row",
            )
        }

        item {
            SettingsActionRow(
                icon = Icons.Rounded.PrivacyTip,
                title = "الخصوصية والأمان",
                subtitle = "إخفاء أرقام البطاقات ومنع تخزين رموز OTP",
                onClick = { showPrivacyDialog = true },
                testTag = "settings_privacy_row",
            )
        }

        item {
            SettingsActionRow(
                icon = Icons.Rounded.SupportAgent,
                title = "الدعم والمساعدة",
                subtitle = "دليل الإعداد وإضافة بنوك جديدة",
                onClick = { showSupportDialog = true },
                testTag = "settings_support_row",
            )
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_logout_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = "تسجيل الخروج",
                    tint = OutgoingRed,
                    modifier = Modifier.size(18.dp),
                )
                Text("  تسجيل الخروج", color = OutgoingRed)
            }
        }
    }

    if (showSourcesDialog) {
        AlertDialog(
            onDismissRequest = { showSourcesDialog = false },
            title = { Text("المصادر النشطة (source_apps)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeSourceApps.forEach { src ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(src.displayNameAr.ifBlank { src.displayName }, color = TextPrimary)
                                Text(src.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            StatusChip(
                                label = src.type.arabicLabel,
                                textColor = EmeraldBright,
                                bgColor = EmeraldMutedContainer,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSourcesDialog = false }) { Text("إغلاق") }
            },
        )
    }

    if (showTeamDialog) {
        TeamManagementDialog(
            teamMembers = teamMembers,
            isSignedIn = isSignedIn,
            onInvite = onInviteTeamMember,
            onDismiss = { showTeamDialog = false },
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("سياسة الخصوصية والأمان") },
            text = {
                Text(
                    "• يقرأ التطبيق إشعارات المحافظ والبنوك المعتمدة فقط.\n" +
                        "• يتم تجاهل رسائل OTP وكلمات المرور والإعلانات تماماً ولا تُخزن.\n" +
                        "• تُخفى أرقام البطاقات والحسابات تلقائياً مع إبقاء آخر 4 أرقام فقط.\n" +
                        "• جميع الاتصالات مشفرة عبر HTTPS وتُحفظ التوكنات في EncryptedSharedPreferences."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("حسناً") }
            },
        )
    }

    if (showSupportDialog) {
        AlertDialog(
            onDismissRequest = { showSupportDialog = false },
            title = { Text("الدعم والإعداد") },
            text = {
                Text(
                    "لإضافة بنك أو محفظة جديدة دون تحديث التطبيق، أضف package_name في جدول source_apps داخل Supabase. " +
                        "لضمان عدم توقف الرصد في الخلفية، راجع شاشة صلاحيات الإشعارات والبطارية."
                )
            },
            confirmButton = {
                TextButton(onClick = { showSupportDialog = false }) { Text("إغلاق") }
            },
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ForestOutline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = ForestSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = EmeraldBright,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            if (badgeText != null) {
                StatusChip(
                    label = badgeText,
                    textColor = EmeraldBright,
                    bgColor = EmeraldMutedContainer,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "فتح",
                tint = TextMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun TeamManagementDialog(
    teamMembers: List<TeamMember>,
    isSignedIn: Boolean,
    onInvite: (name: String, email: String, role: TeamRole) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(TeamRole.CASHIER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("الفريق والصلاحيات") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isSignedIn) {
                    Text(
                        "سجّل الدخول بحساب Supabase أولاً لإدارة صلاحيات الكاشير والمدير.",
                        color = TextSecondary,
                    )
                } else {
                    teamMembers.forEach { member ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(member.name, color = TextPrimary)
                                Text(member.email, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            StatusChip(
                                label = member.role.arabicLabel,
                                textColor = EmeraldBright,
                                bgColor = EmeraldMutedContainer,
                            )
                        }
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم العضو") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("البريد الإلكتروني") },
                        singleLine = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = role == TeamRole.CASHIER,
                            onClick = { role = TeamRole.CASHIER },
                            label = { Text("كاشير") },
                        )
                        FilterChip(
                            selected = role == TeamRole.MANAGER,
                            onClick = { role = TeamRole.MANAGER },
                            label = { Text("مدير") },
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (isSignedIn) {
                Button(
                    onClick = {
                        if (name.isNotBlank() && email.isNotBlank()) {
                            onInvite(name, email, role)
                            name = ""
                            email = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                ) {
                    Text("إضافة عضو", color = ObsidianBg)
                }
            } else {
                TextButton(onClick = onDismiss) { Text("حسناً") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        },
    )
}
