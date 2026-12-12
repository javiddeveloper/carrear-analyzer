package com.careear.analyzer.ui.more

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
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
            actions = { com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.about) },
        )
    }) { padding ->
        EmptyState(icon = icon, title = "به‌زودی", body = body, modifier = Modifier.padding(padding).fillMaxSize())
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) = ComingSoon("دربارهٔ ما", Icons.Outlined.Info, "دربارهٔ کاریابی اینجا می‌آید.", onBack)
