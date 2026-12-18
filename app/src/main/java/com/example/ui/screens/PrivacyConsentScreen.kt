package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurfaceElevated
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PrivacyConsentScreen(
    onAccept: () -> Unit,
) {
    var agreedChecked by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "حماية الخصوصية",
                    tint = EmeraldBright,
                    modifier = Modifier.size(56.dp),
                )
                Text(
                    text = "الخصوصية والموافقة الصريحة",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "شفافية كاملة حول البيانات التي يقرأها تطبيق متتبع المدفوعات",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }

        item {
            PrivacyDisclosureItem(
                icon = Icons.Rounded.NotificationsNone,
                title = "ما يتم قراءته فقط",
                body = "يقرأ التطبيق إشعارات الدفع والسحب الصادرة من تطبيقات المحافظ والبنوك المعتمدة (مثل فودافون كاش، البنك الأهلي/فون كاش، إنستاباي) لاستخراج المبلغ والاتجاه والمرجع.",
            )
        }

        item {
            PrivacyDisclosureItem(
                icon = Icons.Rounded.VisibilityOff,
                title = "ما يتم تجاهله وإخفاؤه تلقائياً",
                body = "يتم تجاهل رسائل الدردشة، الإعلانات، ورموز التحقق (OTP) وكلمات المرور تماماً ولا يتم تخزينها. كما تُخفى أرقام البطاقات والحسابات البنكية مع إبقاء آخر 4 أرقام فقط.",
            )
        }

        item {
            PrivacyDisclosureItem(
                icon = Icons.Rounded.Lock,
                title = "التشفير والتحكم في البيانات",
                body = "تُحفظ العمليات محلياً في قاعدة بيانات مشفرة وتُرسل عبر HTTPS إلى حسابك الخاص في Supabase فقط بحماية Row Level Security.",
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = agreedChecked,
                    onCheckedChange = { agreedChecked = it },
                    modifier = Modifier.testTag("privacy_consent_checkbox"),
                )
                Text(
                    text = "أوافق على قراءة إشعارات المعاملات المالية وتحليلها ومزامنتها وفق سياسة الخصوصية الموضحة أعلاه.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onAccept,
                enabled = agreedChecked,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("privacy_consent_accept_button"),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
            ) {
                Text("موافق ومتابعة", color = ObsidianBg)
            }
        }
    }
}

@Composable
private fun PrivacyDisclosureItem(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ForestOutline, RoundedCornerShape(16.dp)),
        color = ForestSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = EmeraldBright,
                modifier = Modifier.size(26.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(text = body, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
    }
}
