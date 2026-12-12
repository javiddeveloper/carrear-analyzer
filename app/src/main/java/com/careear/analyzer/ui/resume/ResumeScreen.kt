package com.careear.analyzer.ui.resume

import com.careear.analyzer.ui.common.AppCard

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.data.model.ResumeProfile
import com.careear.analyzer.data.model.StoredResume
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.ai.AiConsentDialog
import com.careear.analyzer.ui.common.AppIcons
import com.careear.analyzer.ui.common.EmptyState
import com.careear.analyzer.ui.common.Label

/** The user's résumé: the saved PDF, the profile built from it, and the target role. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumeScreen(
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit,
    vm: ResumeViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val resume by vm.resume.collectAsStateWithLifecycle()
    val work by vm.work.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val ai by vm.aiConfig.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::import) }
    val choose = { pick.launch(arrayOf("application/pdf")) }
    var askConsent by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(error) {
        error?.let { snackbar.showSnackbar(it, withDismissAction = true); vm.dismissError() }
    }
    val build = { if (ai.consented) vm.buildProfile() else askConsent = true }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("رزومهٔ من", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
                actions = {
                    com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.resume)
                    if (resume != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, "حذف رزومه") }
                },
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding).fillMaxSize()
        val r = resume
        when {
            work == ResumeWork.Importing -> Busy("در حال خواندن رزومه…", modifier)
            r == null -> EmptyState(
                icon = AppIcons.Resume,
                title = "رزومه‌تان را اضافه کنید",
                body = "فایل PDF رزومه روی همین گوشی ذخیره و خوانده می‌شود. بعد از روی آن پروفایلی ساخته می‌شود که با آگهی‌ها مقایسه می‌شود.",
                actionLabel = "انتخاب فایل PDF",
                onAction = choose,
                modifier = modifier,
            )
            else -> Column(modifier.imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                FileCard(r, onReplace = choose)
                if (work == null && r.profile != null) TailorHint()
                when {
                    work == ResumeWork.Profiling -> Busy(
                        progress?.takeIf { it > 0 }?.let { "در حال دریافت پاسخ… ${fa(it)} نویسه" } ?: "در انتظار پاسخ هوش مصنوعی…",
                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    )
                    !ai.hasKey -> AppCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("برای ساختن پروفایل، اول کلید سرویس هوش مصنوعی را وارد کنید.")
                            Button(onClick = onOpenAiSettings) { Text("تنظیمات هوش مصنوعی", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                        }
                    }
                    r.profile == null -> Button(onClick = build, modifier = Modifier.fillMaxWidth()) { Text("ساخت پروفایل با هوش مصنوعی", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                    else -> ProfileEditor(r.profile, onSave = vm::saveProfile, onRebuild = build)
                }
                RawText(r.text)
            }
        }
    }

    if (askConsent) AiConsentDialog(ai.host, onAgree = { askConsent = false; vm.agreeToAi(); vm.buildProfile() }, onDismiss = { askConsent = false })
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("حذف رزومه") },
        text = { Text("فایل رزومه و پروفایل از گوشی پاک می‌شوند. تحلیل‌های قبلی می‌مانند.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete() }) { Text("حذف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("انصراف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
    )
}

/** Where résumé advice lives now: inside each ad, fitted to it. */
@Composable
private fun TailorHint() = Card(
    modifier = Modifier.fillMaxWidth(),
    colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(AppIcons.Analytics, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text("رزومه برای هر آگهی", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                "در صفحهٔ هر آگهی، تب «رزومه» می‌گوید چه چیزی را در کدام بخش رزومه بگذارید تا با همان آگهی جور شود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun Busy(text: String, modifier: Modifier) = Column(modifier, Arrangement.Center, Alignment.CenterHorizontally) {
    CircularProgressIndicator()
    Spacer(Modifier.height(12.dp))
    Text(text)
}

@Composable
private fun FileCard(r: StoredResume, onReplace: () -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Icon(AppIcons.Resume, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
        Text(r.fileName, style = MaterialTheme.typography.titleSmall)
        Text(
            "${fa(r.pages)} صفحه، ${fa(r.text.length)} نویسه",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    OutlinedButton(onClick = onReplace) { Text("فایل دیگر", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
}

/** The editable parts of the profile; the target role matters most, the analysis reads ads for it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileEditor(profile: ResumeProfile, onSave: (ResumeProfile) -> Unit, onRebuild: () -> Unit) {
    var target by rememberSaveable(profile) { mutableStateOf(profile.targetRole) }
    var title by rememberSaveable(profile) { mutableStateOf(profile.title.orEmpty()) }
    var seniority by rememberSaveable(profile) { mutableStateOf(profile.seniority.orEmpty()) }
    var years by rememberSaveable(profile) { mutableStateOf(profile.yearsOfExperience?.let { trimNumber(it) }.orEmpty()) }
    var skills by rememberSaveable(profile) { mutableStateOf(profile.skills.joinToString("، ")) }
    var summary by rememberSaveable(profile) { mutableStateOf(profile.summary.orEmpty()) }
    val edited = profile.copy(
        targetRole = target.trim(),
        title = title.trim().ifBlank { null },
        seniority = seniority.trim().ifBlank { null },
        yearsOfExperience = PersianText.toLatinDigits(years).replace('٫', '.').toFloatOrNull(),
        skills = skills.split(',', '،', '\n').map { it.trim() }.filter { it.isNotEmpty() },
        summary = summary.trim().ifBlank { null },
    )
    val content = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("پروفایل", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = target, onValueChange = { target = it }, label = { Text("موقعیت هدف") }, textStyle = content,
            supportingText = { Text("مثلاً «اندروید». تجربه‌های کارکنان دربارهٔ همین تیم و نقش جدا خوانده می‌شود.") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(title, { title = it }, label = { Text("عنوان شغلی فعلی") }, textStyle = content, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(seniority, { seniority = it }, label = { Text("سطح") }, textStyle = content, singleLine = true, modifier = Modifier.weight(1f),
                placeholder = { Text("junior / mid / senior") })
            OutlinedTextField(years, { years = it }, label = { Text("سال سابقه") }, textStyle = content, singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(skills, { skills = it }, label = { Text("مهارت‌ها (با ویرگول جدا کنید)") }, textStyle = content, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(summary, { summary = it }, label = { Text("خلاصه") }, textStyle = content, modifier = Modifier.fillMaxWidth())

        if (profile.experiences.isNotEmpty()) {
            Text("سوابق", style = MaterialTheme.typography.titleSmall)
            profile.experiences.forEach { e ->
                Column {
                    Text(listOfNotNull(e.role.ifBlank { null }, e.company).joinToString("، "), style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content), fontWeight = FontWeight.Medium)
                    e.period?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        if (profile.education.isNotEmpty() || profile.languages.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (profile.education + profile.languages).forEach { Label(it) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = edited != profile, onClick = { onSave(edited) }) { Text("ذخیرهٔ تغییرات", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            TextButton(onClick = onRebuild) { Text("ساخت دوباره از رزومه", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        }
    }
}

@Composable
private fun RawText(text: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        HorizontalDivider()
        TextButton(onClick = { open = !open }) { Text(if (open) "پنهان کردن متن رزومه" else "نمایش متن خوانده‌شده از PDF", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        if (open) AppCard(Modifier.fillMaxWidth()) {
            SelectionContainer {
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

private fun fa(n: Int) = PersianText.toPersianDigits(n.toString())

private fun trimNumber(f: Float) = if (f % 1f == 0f) f.toInt().toString() else f.toString()
