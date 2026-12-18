package com.careear.analyzer.ui.ai

import com.careear.analyzer.ui.theme.Space
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.data.ai.AiSettings
import com.careear.analyzer.ui.AppViewModels

/** Where the analysis runs: an OpenAI-compatible service, its model and the user's API key. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSettingsScreen(onBack: () -> Unit, vm: AiSettingsViewModel = viewModel(factory = AppViewModels.Factory)) {
    val balance by vm.balance.collectAsStateWithLifecycle()
    val balanceError by vm.balanceError.collectAsStateWithLifecycle()
    val balanceLoading by vm.balanceLoading.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val test by vm.test.collectAsStateWithLifecycle()
    var baseUrl by rememberSaveable { mutableStateOf(config.baseUrl) }
    var model by rememberSaveable { mutableStateOf(config.model) }
    // The saved key is never shown again; typing here replaces it.
    var key by rememberSaveable { mutableStateOf("") }
    val changed = baseUrl != config.baseUrl || model != config.model || key.isNotBlank()
    val ltr = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr)

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("هوش مصنوعی", fontWeight = FontWeight.Bold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
            actions = { com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.aiSettings) },
        )
    }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Text(
                "تحلیل رزومه و آگهی با یک سرویس سازگار با OpenAI انجام می‌شود (پیش‌فرض: GapGPT). " +
                    "کلید API را از پنل سرویس بگیرید؛ روی همین گوشی رمزنگاری‌شده نگه داشته می‌شود.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (config.hasKey) BalanceCard(balance, balanceError, balanceLoading, vm::refreshBalance)
            com.careear.analyzer.ui.common.AppTextField(
                value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("آدرس سرویس") },
                singleLine = true, textStyle = ltr, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            com.careear.analyzer.ui.common.AppTextField(
                value = model, onValueChange = { model = it }, label = { Text("نام مدل") },
                singleLine = true, textStyle = ltr, modifier = Modifier.fillMaxWidth(),
                supportingText = { Text("پیش‌فرض gpt-4o؛ مثلاً gpt-4o-mini برای هزینهٔ کمتر") },
            )
            com.careear.analyzer.ui.common.AppTextField(
                value = key, onValueChange = { key = it }, label = { Text("کلید API") },
                singleLine = true, textStyle = ltr, modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                placeholder = { if (config.hasKey) Text("ذخیره شده، برای تغییر، کلید تازه را وارد کنید") },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                Button(enabled = changed, onClick = { vm.save(baseUrl, model, key); key = "" }) { Text("ذخیره", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                OutlinedButton(enabled = config.hasKey && !changed && test != TestState.Running, onClick = vm::testConnection) {
                    if (test == TestState.Running) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("آزمایش اتصال", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                if (config.hasKey) TextButton(onClick = vm::clearKey) { Text("حذف کلید", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            }
            when (val t = test) {
                TestState.Ok -> Text("اتصال برقرار است ✓", color = MaterialTheme.colorScheme.primary)
                is TestState.Failed -> Text(t.message, color = MaterialTheme.colorScheme.error)
                else -> {}
            }
            if (baseUrl != AiSettings.DEFAULT_BASE_URL || model != AiSettings.DEFAULT_MODEL) {
                TextButton(onClick = { baseUrl = AiSettings.DEFAULT_BASE_URL; model = AiSettings.DEFAULT_MODEL }) {
                    Text("برگرداندن به پیش‌فرض GapGPT", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Credit left on the service's account, e.g. «۱٫۵۹۸ USDT». */
fun formatBalance(b: com.careear.analyzer.data.ai.AiBalance): String = usdt(b.remaining)

fun usdt(v: Double): String =
    com.careear.analyzer.data.util.PersianText.toPersianDigits(String.format(java.util.Locale.US, "%.3f", v)).replace('.', '٫').let { "\u2066$it USDT\u2069" }

@Composable
private fun BalanceCard(
    balance: com.careear.analyzer.data.ai.AiBalance?,
    error: String?,
    loading: Boolean,
    onRefresh: () -> Unit,
) = androidx.compose.material3.Card(
    Modifier.fillMaxWidth(),
    colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
) {
    androidx.compose.foundation.layout.Row(
        Modifier.padding(start = Space.lg, end = Space.xs, top = Space.md, bottom = Space.md),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(if (balance?.unlimited == true) "مصرف این کلید" else "اعتبار باقی‌مانده", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            when {
                balance?.unlimited == true -> {
                    Text(usdt(balance.used), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        "این کلید سقف جداگانه ندارد و از موجودی کیف پول برداشت می‌کند؛ خود موجودی را سرویس فقط در پنل حساب نشان می‌دهد.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
                balance != null -> {
                    Text(formatBalance(balance), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        "به‌روز: ${com.careear.analyzer.data.util.PersianText.formatJalali(balance.checkedAt)}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                    )
                }
                error != null -> Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                else -> Text("در حال خواندن…", style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (loading) androidx.compose.material3.CircularProgressIndicator(Modifier.padding(Space.md).size(22.dp), strokeWidth = 2.dp)
        else IconButton(onClick = onRefresh) { Icon(Icons.Outlined.Refresh, "به‌روزرسانی موجودی") }
    }
}
