package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurfaceElevated
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutgoingRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AuthUiState

private enum class AuthMethod(val label: String) {
    EMAIL("البريد الإلكتروني"),
    PHONE("رقم الهاتف (OTP)"),
}

@Composable
fun AuthScreen(
    authState: AuthUiState,
    isSupabaseConfigured: Boolean,
    onSignInEmail: (email: String, password: String) -> Unit,
    onSignUpEmail: (email: String, password: String) -> Unit,
    onResendConfirmation: (email: String) -> Unit,
    onSendPhoneOtp: (phone: String) -> Unit,
    onVerifyPhoneOtp: (phone: String, code: String) -> Unit,
) {
    var method by remember { mutableStateOf(AuthMethod.EMAIL) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var phone by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .imePadding(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, ForestOutline, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_vault_header_1796710866239),
                    contentDescription = stringResource(R.string.cd_vault_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .background(ObsidianBg.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Surface(
                        color = androidx.compose.ui.graphics.Color.White,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_brand_logo),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    Text(
                        text = "تسجيل الدخول للمزامنة السحابية الآمنة",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                    )
                }
            }
        }

        if (!isSupabaseConfigured) {
            item {
                Surface(
                    color = ForestSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ForestOutline, RoundedCornerShape(14.dp)),
                ) {
                    Text(
                        text = "تنبيه: يرجى ضبط مفاتيح SUPABASE_URL و SUPABASE_ANON_KEY في لوحة Secrets لتفعيل تسجيل الدخول والمزامنة الحقيقية.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AuthMethod.entries.forEach { item ->
                    FilterChip(
                        selected = method == item,
                        onClick = { method = item },
                        label = { Text(item.label) },
                    )
                }
            }
        }

        if (method == AuthMethod.EMAIL) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("البريد الإلكتروني") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_email_input"),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("كلمة المرور") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.testTag("auth_password_visibility_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (passwordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور",
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_password_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onSignInEmail(email, password) },
                            enabled = !authState.isLoading && email.isNotBlank() && password.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auth_signin_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        ) {
                            if (authState.isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ObsidianBg)
                            } else {
                                Text("تسجيل الدخول", color = ObsidianBg)
                            }
                        }
                        OutlinedButton(
                            onClick = { onSignUpEmail(email, password) },
                            enabled = !authState.isLoading && email.isNotBlank() && password.length >= 6,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auth_signup_button"),
                        ) {
                            Text("حساب جديد")
                        }
                    }
                    if (authState.canResendConfirmation && email.isNotBlank()) {
                        TextButton(
                            onClick = { onResendConfirmation(email) },
                            enabled = !authState.isLoading,
                            modifier = Modifier.testTag("auth_resend_confirmation_button"),
                        ) {
                            Text(
                                text = "إعادة إرسال رابط تأكيد البريد الإلكتروني",
                                color = EmeraldBright,
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("رقم الهاتف المصري (010...)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_phone_input"),
                    )
                    if (authState.otpSentPhone != null) {
                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = { otpCode = it },
                            label = { Text("رمز التحقق (SMS OTP)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_otp_input"),
                        )
                        Button(
                            onClick = { onVerifyPhoneOtp(authState.otpSentPhone, otpCode) },
                            enabled = !authState.isLoading && otpCode.length >= 4,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        ) {
                            Text("تأكيد الرمز والدخول", color = ObsidianBg)
                        }
                    } else {
                        Button(
                            onClick = { onSendPhoneOtp(phone) },
                            enabled = !authState.isLoading && phone.length >= 10,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        ) {
                            Text("إرسال رمز التحقق", color = ObsidianBg)
                        }
                    }
                }
            }
        }

        if (!authState.message.isNullOrBlank()) {
            item {
                Text(
                    text = authState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (authState.isError) OutgoingRed else EmeraldBright,
                )
            }
        }
    }
}
