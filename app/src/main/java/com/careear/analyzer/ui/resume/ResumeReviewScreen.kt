package com.careear.analyzer.ui.resume

import com.careear.analyzer.ui.common.AppCard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.data.model.ResumeReview
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.ai.AiConsentDialog
import com.careear.analyzer.ui.analysis.ChartColors
import com.careear.analyzer.ui.analysis.ScoreRing
import com.careear.analyzer.ui.analysis.fa

private val contentDir = TextDirection.Content

/** The whole-résumé review: section scores, rewrites of weak lines, and gaps that recur across analysed ads. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumeReviewScreen(
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit,
    vm: ResumeReviewViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val resume by vm.resume.collectAsStateWithLifecycle()
    val ai by vm.aiConfig.collectAsStateWithLifecycle()
    val running by vm.running.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val fresh by vm.newAnalyses.collectAsStateWithLifecycle()
    var askConsent by remember { mutableStateOf(false) }
    var askRerun by remember { mutableStateOf(false) }
    val start = { if (ai.consented) vm.run() else askConsent = true }
    val review = resume?.review

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("بهبود رزومه", fontWeight = FontWeight.Bold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
            actions = {
                if (review != null && !running) IconButton(onClick = { askRerun = true }) { Icon(Icons.Outlined.Refresh, "بررسی دوباره") }
            },
        )
    }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when {
                running -> Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text(progress?.takeIf { it > 0 }?.let { "در حال دریافت پیشنهادها… ${fa(it)} نویسه" } ?: "در انتظار پاسخ هوش مصنوعی…")
                }
                !ai.hasKey -> Need("کلید سرویس هوش مصنوعی وارد نشده.", "تنظیمات هوش مصنوعی", onOpenAiSettings)
                review == null -> Need(
                    "کل رزومه بررسی می‌شود: امتیاز هر بخش، بازنویسی جمله‌های ضعیف، و کمبودهایی که در آگهی‌های تحلیل‌شده تکرار شده‌اند.",
                    "شروع بررسی", start,
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (review != null && !running) {
                if (fresh > 0) AppCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "از این بررسی ${fa(fresh)} تحلیل تازه اضافه شده؛ بررسی دوباره کمبودهای تکراری را دقیق‌تر می‌کند.",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = { askRerun = true }) { Text("بررسی دوباره") }
                    }
                }
                Report(review, resume?.profile?.targetRole.orEmpty())
            }
        }
    }

    if (askRerun) AlertDialog(
        onDismissRequest = { askRerun = false },
        title = { Text("بررسی دوباره؟") },
        text = { Text("این بررسی روی گوشی ذخیره است. بررسی دوباره یک درخواست تازه می‌فرستد و دوباره توکن مصرف می‌کند.") },
        confirmButton = { TextButton(onClick = { askRerun = false; start() }) { Text("بررسی دوباره") } },
        dismissButton = { TextButton(onClick = { askRerun = false }) { Text("انصراف") } },
    )
    if (askConsent) AiConsentDialog(ai.host, onAgree = { askConsent = false; vm.agreeToAi(); vm.run() }, onDismiss = { askConsent = false })
}

@Composable
private fun Need(text: String, action: String, onAction: () -> Unit) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text)
        Button(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun Report(r: ResumeReview, targetRole: String) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ScoreRing(r.score, 112.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("قدرت رزومه", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(r.verdict, style = MaterialTheme.typography.bodyLarge.copy(textDirection = contentDir))
                Text(
                    (if (targetRole.isNotBlank()) "برای «$targetRole»، " else "") + PersianText.formatJalali(r.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (r.sections.isNotEmpty()) Panel("امتیاز بخش‌ها") {
        r.sections.forEach { s ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Bar(s.name, s.score, 100, "${fa(s.score)}٪", ChartColors.forScore(s.score))
                if (s.comment.isNotBlank()) Text(
                    s.comment,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = contentDir),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    Panel("کمبودهای تکراری در آگهی‌ها") {
        if (r.recurringGaps.isEmpty()) Text(
            if (r.analysesUsed < 2) "دست‌کم دو آگهی مرتبط با موقعیت هدف‌تان را تحلیل کنید؛ کمبودهایی که در چند آگهی تکرار شوند این‌جا با نمودار می‌آیند."
            else "در ${fa(r.analysesUsed)} تحلیل، کمبود تکراری پیدا نشد.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        ) else {
            Text(
                "از ${fa(r.analysesUsed)} آگهی تحلیل‌شده؛ هرچه بلندتر، در آگهی‌های بیشتری خواسته شده و نداشتید.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val max = r.recurringGaps.maxOf { it.count }.coerceAtLeast(1)
            r.recurringGaps.forEach { g ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Bar(g.skill, g.count, max, "${fa(g.count)} آگهی", ChartColors.bad)
                    if (g.advice.isNotBlank()) Text(
                        g.advice,
                        style = MaterialTheme.typography.bodySmall.copy(textDirection = contentDir),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (r.rewrites.isNotEmpty()) Panel("بازنویسی پیشنهادی") {
        r.rewrites.forEachIndexed { i, w ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            RewriteItem(w)
        }
    }

    if (r.tips.isNotEmpty()) Panel("پیشنهادهای دیگر") {
        r.tips.forEach { t ->
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 8.dp, end = 10.dp).size(6.dp).background(ChartColors.info, CircleShape))
                Text(t, style = MaterialTheme.typography.bodyMedium.copy(textDirection = contentDir))
            }
        }
    }

    if (r.promptTokens + r.completionTokens > 0) Text(
        "ذخیره‌شده روی گوشی؛ باز کردن دوباره هزینه ندارد. مصرف: ${fa(r.promptTokens)} توکن ورودی + ${fa(r.completionTokens)} توکن خروجی",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        "پیشنهادها را مدل هوش مصنوعی نوشته؛ پیش از گذاشتن در رزومه بخوانید و جاهای [X%] را با عدد واقعی پر کنید.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun RewriteItem(w: ResumeReview.Rewrite) {
    // Old reviews may hold a Persian translation in place of an English rewrite; show what there is.
    val translation = w.improvedFa.takeIf { it.isNotBlank() && it.trim() != w.improved.trim() && !isPersian(w.improved) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (w.section.isNotBlank()) Text(w.section, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Quote("فعلی", w.original, ChartColors.bad)
        Quote("پیشنهادی", w.improved, ChartColors.good, copyLabel = "کپی")
        translation?.let { Quote("ترجمهٔ فارسی", it, ChartColors.info, copyLabel = "کپی فارسی") }
        if (w.why.isNotBlank()) Text(
            w.why,
            style = MaterialTheme.typography.bodySmall.copy(textDirection = contentDir),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Quote(label: String, text: String, color: Color, copyLabel: String? = null) {
    if (text.isBlank()) return
    val clipboard = LocalClipboardManager.current
    var copied by remember(text) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.08f))) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(color))
        Column(Modifier.weight(1f).padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = if (copyLabel == null) 10.dp else 2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
            Text(text, style = MaterialTheme.typography.bodyMedium.copy(textDirection = contentDir))
            if (copyLabel != null) TextButton(
                onClick = { clipboard.setText(AnnotatedString(text)); copied = true },
                modifier = Modifier.align(Alignment.End),
            ) { Text(if (copied) "کپی شد ✓" else copyLabel, color = color) }
        }
    }
}

/** A labelled horizontal bar: [value] of [max], with [valueText] at its end. */
@Composable
private fun Bar(label: String, value: Int, max: Int, valueText: String, color: Color) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(value) { grow.animateTo(value.toFloat() / max.coerceAtLeast(1), tween(700)) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Hug the start side even when the label begins with a Latin name.
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Rtl), fontWeight = FontWeight.Medium)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxWidth(grow.value.coerceIn(0f, 1f)).height(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
        }
    }
}

/** Whether the text's letters are mostly Persian/Arabic script. */
private fun isPersian(text: String): Boolean {
    val letters = text.filter { it.isLetter() }
    if (letters.isEmpty()) return false
    return letters.count { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.ARABIC } * 2 > letters.length
}

@Composable
private fun Panel(title: String? = null, content: @Composable () -> Unit) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        title?.let { Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        content()
    }
}
