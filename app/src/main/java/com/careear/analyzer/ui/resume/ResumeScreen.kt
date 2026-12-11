package com.careear.analyzer.ui.resume

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.common.AppIcons
import com.careear.analyzer.ui.common.EmptyState

/** Résumé page. For now: pick a PDF and see the text read from it (prototype). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumeScreen(onBack: () -> Unit, vm: ResumeViewModel = viewModel(factory = AppViewModels.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::open) }
    val choose = { pick.launch(arrayOf("application/pdf")) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("رزومهٔ من", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت") }
            },
        )
    }) { padding ->
        val modifier = Modifier.padding(padding).fillMaxSize()
        when (val s = state) {
            ResumeState.Empty -> EmptyState(
                icon = AppIcons.Resume,
                title = "فایل PDF رزومه را انتخاب کنید",
                body = "متن رزومه روی همین گوشی از فایل خوانده می‌شود و جایی فرستاده نمی‌شود.",
                actionLabel = "انتخاب فایل PDF",
                onAction = choose,
                modifier = modifier,
            )
            is ResumeState.Reading -> Column(modifier, Arrangement.Center, Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text("در حال خواندن «${s.fileName}»…")
            }
            is ResumeState.Failed -> EmptyState(
                icon = Icons.Filled.Warning,
                title = s.fileName,
                body = s.message,
                actionLabel = "انتخاب فایل دیگر",
                onAction = choose,
                modifier = modifier,
            )
            is ResumeState.Read -> Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.fileName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${fa(s.pages)} صفحه · ${fa(s.text.length)} نویسه",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = choose) { Text("فایل دیگر") }
                }
                Spacer(Modifier.height(12.dp))
                Card(Modifier.fillMaxWidth()) {
                    SelectionContainer {
                        // Each line takes its direction from its own text, so English lines read left-to-right.
                        Text(
                            s.text,
                            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun fa(n: Int) = PersianText.toPersianDigits(n.toString())
