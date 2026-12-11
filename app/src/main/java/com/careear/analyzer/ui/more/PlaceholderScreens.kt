package com.careear.analyzer.ui.more

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.ui.common.AppIcons
import com.careear.analyzer.ui.common.EmptyState

/** A screen that is planned but has no content yet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComingSoon(title: String, icon: ImageVector, body: String, onBack: (() -> Unit)?) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(title, fontWeight = FontWeight.Bold) },
            navigationIcon = {
                if (onBack != null) IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                }
            },
        )
    }) { padding ->
        EmptyState(icon = icon, title = "به‌زودی", body = body, modifier = Modifier.padding(padding).fillMaxSize())
    }
}

/** Analyses tab; [job] is set when opened from an ad's detail screen. */
@Composable
fun AnalysisScreen(job: JobPosting? = null, onBack: (() -> Unit)? = null) = ComingSoon(
    title = "تحلیل‌ها",
    icon = AppIcons.Analytics,
    body = job?.let { "تحلیل «${it.title}»${it.company?.let { c -> " در $c" } ?: ""} بر اساس تجربهٔ کارکنان و موقعیت هدف شما اینجا می‌آید." }
        ?: "تحلیل شرکت‌ها و آگهی‌ها بر اساس تجربهٔ کارکنان و موقعیت هدف شما اینجا می‌آید.",
    onBack = onBack,
)

@Composable
fun ResumeScreen(onBack: () -> Unit) = ComingSoon("رزومهٔ من", AppIcons.Resume, "رزومهٔ شما اینجا می‌آید.", onBack)

@Composable
fun AboutScreen(onBack: () -> Unit) = ComingSoon("دربارهٔ ما", Icons.Filled.Info, "دربارهٔ کاریابی اینجا می‌آید.", onBack)
