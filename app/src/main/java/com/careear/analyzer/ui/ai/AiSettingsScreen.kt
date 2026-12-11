package com.careear.analyzer.ui.ai

import androidx.compose.foundation.layout.Arrangement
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
        )
    }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "تحلیل رزومه و آگهی با یک سرویس سازگار با OpenAI انجام می‌شود (پیش‌فرض: GapGPT). " +
                    "کلید API را از پنل سرویس بگیرید؛ روی همین گوشی رمزنگاری‌شده نگه داشته می‌شود.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("آدرس سرویس") },
                singleLine = true, textStyle = ltr, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            OutlinedTextField(
                value = model, onValueChange = { model = it }, label = { Text("نام مدل") },
                singleLine = true, textStyle = ltr, modifier = Modifier.fillMaxWidth(),
                supportingText = { Text("مثلاً deepseek-v4.1-flash یا gapgpt-deepseek-v4.1-flash") },
            )
            OutlinedTextField(
                value = key, onValueChange = { key = it }, label = { Text("کلید API") },
                singleLine = true, textStyle = ltr, modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                placeholder = { if (config.hasKey) Text("ذخیره شده · برای تغییر، کلید تازه را وارد کنید") },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = changed, onClick = { vm.save(baseUrl, model, key); key = "" }) { Text("ذخیره") }
                OutlinedButton(enabled = config.hasKey && !changed && test != TestState.Running, onClick = vm::testConnection) {
                    if (test == TestState.Running) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("آزمایش اتصال")
                }
                if (config.hasKey) TextButton(onClick = vm::clearKey) { Text("حذف کلید") }
            }
            when (val t = test) {
                TestState.Ok -> Text("اتصال برقرار است ✓", color = MaterialTheme.colorScheme.primary)
                is TestState.Failed -> Text(t.message, color = MaterialTheme.colorScheme.error)
                else -> {}
            }
            if (baseUrl != AiSettings.DEFAULT_BASE_URL || model != AiSettings.DEFAULT_MODEL) {
                TextButton(onClick = { baseUrl = AiSettings.DEFAULT_BASE_URL; model = AiSettings.DEFAULT_MODEL }) {
                    Text("برگرداندن به پیش‌فرض GapGPT")
                }
            }
        }
    }
}
