package com.careear.analyzer.ui.common

import com.careear.analyzer.ui.theme.Space
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSite

/** Shows the site's own page so the user can pass its security check; loading continues after that. */
@Composable
fun VerificationOverlay(site: JobSite, onCancel: () -> Unit) {
    val repo = (LocalContext.current.applicationContext as CareearApp).container.jobRepository
    androidx.activity.compose.BackHandler(onBack = onCancel)
    HideHelp()
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.statusBarsPadding().padding(start = Space.lg, end = Space.sm, top = Space.sm, bottom = Space.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${site.name} قبل از نمایش صفحه یک بررسی امنیتی دارد. لطفاً آن را کامل کنید؛ بعد از تأیید، ادامه‌اش خودکار خوانده می‌شود.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = androidx.compose.material3.LocalContentColor.current), onClick = onCancel) { Text(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, text = "انصراف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(factory = { repo.verificationView(site.id) }, modifier = Modifier.fillMaxSize())
            }
        }
    }
}
