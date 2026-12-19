package com.careear.analyzer.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.ui.common.rememberShelf
import com.careear.analyzer.ui.theme.Space
import com.careear.analyzer.data.util.PersianText

/**
 * The three things the app needs before it can do its main work (a résumé, the AI service, an account on a job
 * site), shown at the top of the search screen until they are done or the user closes the card. Each row opens
 * the place where that step is done, so nobody has to find it in the account tab.
 */
@Composable
fun StartChecklist(
    onOpenResume: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenAccounts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = (LocalContext.current.applicationContext as CareearApp).container
    val shelf = rememberShelf()
    var dismissed by remember { mutableStateOf(shelf.choice(DISMISSED) == "1") }
    val library by container.resumeStore.library.collectAsStateWithLifecycle()
    val ai by container.aiSettings.config.collectAsStateWithLifecycle()
    val connected by container.accountStore.connected.collectAsStateWithLifecycle()
    val guests by container.accountStore.guests.collectAsStateWithLifecycle()

    val steps = listOf(
        Step("افزودن رزومه", "برای تحلیل آگهی‌ها و پیشنهاد اصلاح رزومه", library.items.isNotEmpty(), onOpenResume),
        Step("اتصال هوش مصنوعی", "برای سنجش تطابق آگهی با رزومه", ai.hasKey && ai.consented, onOpenAi),
        Step(
            "ورود به سایت‌های کاریابی",
            "برای پیگیری وضعیت رزومه‌های ارسالی",
            JobSites.boards.any { it.id in connected && it.id !in guests },
            onOpenAccounts,
        ),
    )
    val done = steps.count { it.done }
    if (dismissed || done == steps.size) return

    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f), MaterialTheme.shapes.large)
            .padding(start = Space.md, end = Space.xs, top = Space.xs, bottom = Space.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("برای شروع، سه گام", style = MaterialTheme.typography.titleSmall)
                Text(
                    "${PersianText.toPersianDigits(done.toString())} از ${PersianText.toPersianDigits(steps.size.toString())} انجام شده است",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { dismissed = true; shelf.setChoice(DISMISSED, "1") }) {
                Icon(Icons.Outlined.Close, contentDescription = "بستن راهنمای شروع")
            }
        }
        LinearProgressIndicator(
            progress = { done / steps.size.toFloat() },
            modifier = Modifier.fillMaxWidth().padding(end = Space.sm, top = Space.xs, bottom = Space.xs),
        )
        steps.forEach { step -> StepRow(step) }
    }
}

private data class Step(val title: String, val why: String, val done: Boolean, val open: () -> Unit)

@Composable
private fun StepRow(step: Step) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = !step.done, role = Role.Button, onClick = step.open)
            .padding(vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Icon(
            if (step.done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = if (step.done) "انجام شده" else "انجام نشده",
            tint = if (step.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                step.title,
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = if (step.done) TextDecoration.LineThrough else null,
                color = if (step.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (!step.done) Text(step.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!step.done) Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = Space.sm).size(20.dp),
        )
    }
}

private const val DISMISSED = "start.checklist.dismissed"
