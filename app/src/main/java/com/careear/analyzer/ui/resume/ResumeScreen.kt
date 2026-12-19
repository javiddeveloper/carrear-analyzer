package com.careear.analyzer.ui.resume

import com.careear.analyzer.ui.theme.Space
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.draw.clip
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.data.model.ResumeProfile
import com.careear.analyzer.data.model.ResumeSource
import com.careear.analyzer.data.model.StoredResume
import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.resume.ResumeStore
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.ai.AiConsentDialog
import com.careear.analyzer.ui.common.Accents
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.common.AppIcons
import com.careear.analyzer.ui.common.EmptyState
import com.careear.analyzer.ui.common.HelpButton
import com.careear.analyzer.ui.common.HelpTopics
import com.careear.analyzer.ui.common.IconTile
import com.careear.analyzer.ui.common.Label
import com.careear.analyzer.ui.profile.MenuGroup

/** «رزومه‌ها»: every résumé by category, with the main one of each marked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumesScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onWriteText: (ProfileCategory, String) -> Unit,
    vm: ResumeViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val library by vm.library.collectAsStateWithLifecycle()
    val work by vm.work.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var adding by rememberSaveable { mutableStateOf(false) }
    var addCategory by rememberSaveable { mutableStateOf(ProfileCategory.Employment) }
    var addTitle by rememberSaveable { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importPdf(it, addCategory, addTitle) { id -> addTitle = ""; onOpen(id) } }
    }
    LaunchedEffect(error) { error?.let { snackbar.showSnackbar(it, withDismissAction = true); vm.dismissError() } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("رزومه‌ها", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
                actions = { HelpButton(HelpTopics.resumes) },
            )
        },
        floatingActionButton = {
            if (library.items.isNotEmpty() && work == null) ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Outlined.Add, null) },
                text = { Text("افزودن رزومه") },
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding).fillMaxSize()
        when {
            work?.first == ResumeWork.Importing -> Busy("در حال خواندن رزومه…", modifier)
            library.items.isEmpty() -> EmptyState(
                icon = AppIcons.Resume,
                title = "رزومه‌تان را اضافه کنید",
                body = "می‌توانید چند رزومه داشته باشید: مثلاً یکی برای استخدام و یکی برای کارهای فریلنسر. برای هر آگهی، رزومهٔ همان دسته خودکار به کار می‌رود.",
                actionLabel = "افزودن رزومه",
                onAction = { adding = true },
                modifier = modifier,
            )
            else -> Column(
                modifier.verticalScroll(rememberScrollState()).padding(horizontal = Space.lg, vertical = Space.sm).padding(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                ProfileCategory.entries.forEach { c ->
                    val items = library.of(c)
                    MenuGroup("برای ${c.label}") {
                        if (items.isEmpty()) Text(
                            "هنوز رزومه‌ای برای ${c.label} ندارید؛ تا وقتی نسازید، رزومهٔ دستهٔ دیگر به کار می‌رود.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(Space.lg),
                        )
                        items.forEachIndexed { i, r ->
                            if (i > 0) HorizontalDivider()
                            ResumeRow(r, primary = library.primary[c] == r.id, onClick = { onOpen(r.id) })
                        }
                    }
                }
            }
        }
    }

    if (adding) AddResumeSheet(
        category = addCategory,
        onCategory = { addCategory = it },
        title = addTitle,
        onTitle = { addTitle = it },
        onPdf = { adding = false; pick.launch(arrayOf("application/pdf")) },
        onText = { adding = false; onWriteText(addCategory, addTitle.trim()); addTitle = "" },
        onLinkedIn = { adding = false; vm.importLinkedIn(addCategory, addTitle.trim()) { id -> addTitle = ""; onOpen(id) } },
        onDismiss = { adding = false },
    )
}

@Composable
private fun ResumeRow(r: StoredResume, primary: Boolean, onClick: () -> Unit) = ListItem(
    headlineContent = { Text(r.displayTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    supportingContent = {
        Text(
            listOf(
                if (r.source == ResumeSource.Pdf) "فایل PDF، ${fa(r.pages)} صفحه" else "متنی، ${fa(r.text.length)} نویسه",
                if (r.profile != null) "پروفایل آماده" else "بدون پروفایل",
            ).joinToString(" · "),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    },
    leadingContent = { IconTile(if (r.source == ResumeSource.Pdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.EditNote, if (primary) Accents.blue else Accents.teal) },
    trailingContent = { if (primary) Label("اصلی") },
    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
    modifier = Modifier.clickable(onClick = onClick),
)

/** Which category, an optional name, then PDF or text. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddResumeSheet(
    category: ProfileCategory, onCategory: (ProfileCategory) -> Unit,
    title: String, onTitle: (String) -> Unit,
    onPdf: () -> Unit, onText: () -> Unit, onLinkedIn: () -> Unit, onDismiss: () -> Unit,
) = ModalBottomSheet(onDismissRequest = onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Column(Modifier.padding(horizontal = Space.lg).padding(bottom = Space.xl).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(Space.lg)) {
        Text("رزومهٔ تازه", style = MaterialTheme.typography.titleLarge)
        Text("این رزومه برای کدام آگهی‌هاست؟", style = MaterialTheme.typography.bodyMedium)
        CategoryPicker(category, onCategory)
        com.careear.analyzer.ui.common.AppTextField(
            title, onTitle, label = { Text("اسم رزومه (اختیاری)") }, placeholder = { Text("مثلاً «اندروید» یا «طراحی سایت»") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = onPdf, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.PictureAsPdf, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("انتخاب فایل PDF", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        OutlinedButton(onClick = onText, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.EditNote, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("نوشتن یا چسباندن متن", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        OutlinedButton(onClick = onLinkedIn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.Person, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("خواندن از پروفایل لینکدین", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Text("سوابق، تحصیلات، مهارت‌ها و «درباره» از لینکدین خوانده می‌شود؛ باید در لینکدین وارد شده باشید.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * استخدام / فریلنسر as two segments. Drawn by hand: Material's segmented buttons put their round
 * corners on the inner side in right-to-left layouts; here one rounded outline clips both segments.
 */
@Composable
internal fun CategoryPicker(selected: ProfileCategory, onSelect: (ProfileCategory) -> Unit, modifier: Modifier = Modifier) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(percent = 50)
    val outline = MaterialTheme.colorScheme.outline
    Row(
        modifier.fillMaxWidth().height(48.dp)
            .clip(shape)
            .border(1.dp, outline, shape)
            .selectableGroup(),
    ) {
        ProfileCategory.entries.forEachIndexed { i, c ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(outline))
            val on = c == selected
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .background(if (on) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                    .selectable(selected = on, role = androidx.compose.ui.semantics.Role.RadioButton) { onSelect(c) },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (on) {
                        Icon(androidx.compose.material.icons.Icons.Outlined.Check, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        c.label, maxLines = 1, style = MaterialTheme.typography.labelLarge,
                        color = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** One résumé: its name and category, whether it is the main one, its file or text, and its profile. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumeScreen(
    id: String,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onEditText: (String) -> Unit,
    vm: ResumeViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val library by vm.library.collectAsStateWithLifecycle()
    val work by vm.work.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val ai by vm.aiConfig.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val r = library.get(id)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.replacePdf(id, it) } }
    var askConsent by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(error) { error?.let { snackbar.showSnackbar(it, withDismissAction = true); vm.dismissError() } }
    // Deleted (here or elsewhere): nothing left to show. A résumé just added may take a moment to reach the
    // library, so this waits before leaving instead of leaving the moment the page opens.
    LaunchedEffect(r == null) { if (r == null) { kotlinx.coroutines.delay(1500); onBack() } }
    if (r == null) return
    val build = { if (ai.consented) vm.buildProfile(id) else askConsent = true }
    val primary = library.primary[r.category] == id

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(r.displayTitle, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
                actions = {
                    HelpButton(HelpTopics.resume)
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, "حذف رزومه") }
                },
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding).fillMaxSize()
        if (work?.first == ResumeWork.Importing) { Busy("در حال خواندن رزومه…", modifier); return@Scaffold }
        Column(modifier.imePadding().verticalScroll(rememberScrollState()).padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.lg)) {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    var title by rememberSaveable(r.title) { mutableStateOf(r.title) }
                    com.careear.analyzer.ui.common.AppTextField(
                        title, { title = it }, label = { Text("اسم رزومه") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                        placeholder = { Text(r.displayTitle) },
                        trailingIcon = { if (title.trim() != r.title) TextButton(onClick = { vm.rename(id, title) }) { Text("ذخیره", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
                    )
                    Text("برای آگهی‌های", style = MaterialTheme.typography.labelLarge)
                    CategoryPicker(r.category, { vm.setCategory(id, it) })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Star, null, tint = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                        Text(
                            if (primary) "رزومهٔ اصلی ${r.category.label}؛ برای همهٔ آگهی‌های ${r.category.label} به کار می‌رود."
                            else "برای آگهی‌های ${r.category.label} رزومهٔ دیگری اصلی است.",
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(horizontal = Space.sm),
                        )
                        if (!primary) TextButton(onClick = { vm.setPrimary(id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("اصلی کن", maxLines = 1) }
                    }
                }
            }
            SourceCard(r, onReplacePdf = { pick.launch(arrayOf("application/pdf")) }, onEditText = { onEditText(id) })
            when {
                work?.first == ResumeWork.Profiling -> Busy(
                    progress?.takeIf { it > 0 }?.let { "در حال دریافت پاسخ… ${fa(it)} نویسه" } ?: "در انتظار پاسخ هوش مصنوعی…",
                    Modifier.fillMaxWidth().padding(vertical = Space.xl),
                )
                !ai.hasKey -> AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text("برای ساختن پروفایل، اول کلید سرویس هوش مصنوعی را وارد کنید.")
                        Button(onClick = onOpenAiSettings) { Text("اتصال هوش مصنوعی", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                    }
                }
                r.profile == null -> Button(onClick = build, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("ساخت پروفایل با هوش مصنوعی", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                else -> ProfileEditor(r.profile, onSave = { vm.saveProfile(id, it) }, onRebuild = build)
            }
            RawText(r.text, fromPdf = r.source == ResumeSource.Pdf)
        }
    }

    if (askConsent) AiConsentDialog(ai.host, onAgree = { askConsent = false; vm.agreeToAi(); vm.buildProfile(id) }, onDismiss = { askConsent = false })
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("حذف رزومه") },
        text = { Text("«${r.displayTitle}» و پروفایلش از گوشی پاک می‌شوند. تحلیل‌های قبلی می‌مانند.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(id) }) { Text("حذف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("انصراف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
    )
}

@Composable
private fun SourceCard(r: StoredResume, onReplacePdf: () -> Unit, onEditText: () -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Icon(if (r.source == ResumeSource.Pdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.EditNote, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
    Column(Modifier.weight(1f).padding(horizontal = Space.md)) {
        Text(if (r.source == ResumeSource.Pdf) r.fileName else "رزومهٔ متنی", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            if (r.source == ResumeSource.Pdf) "${fa(r.pages)} صفحه، ${fa(r.text.length)} نویسه" else "${fa(r.text.length)} نویسه",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (r.source == ResumeSource.Pdf) OutlinedButton(onClick = onReplacePdf) { Text("فایل دیگر", maxLines = 1) }
    else OutlinedButton(onClick = onEditText) { Text("ویرایش متن", maxLines = 1) }
}

/** A résumé written or pasted as text: a new one, or the text of [id]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumeTextScreen(
    id: String?,
    category: ProfileCategory,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    initialTitle: String = "",
    vm: ResumeViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val library by vm.library.collectAsStateWithLifecycle()
    val work by vm.work.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val existing = library.get(id)
    var text by rememberSaveable { mutableStateOf(existing?.text.orEmpty()) }
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var cat by rememberSaveable { mutableStateOf(category) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(error) { error?.let { snackbar.showSnackbar(it, withDismissAction = true); vm.dismissError() } }
    val enough = text.trim().length >= ResumeStore.MIN_TEXT

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(if (id == null) "رزومهٔ متنی" else "ویرایش متن رزومه", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
                actions = { HelpButton(HelpTopics.resumeText, overBar = true) },
            )
        },
        bottomBar = {
            Button(
                onClick = { vm.saveText(id, text, cat, title, onSaved) },
                enabled = enough && work == null,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(Space.lg).heightIn(min = 48.dp),
            ) { Text(if (work != null) "در حال ذخیره…" else "ذخیره", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            if (id == null) {
                Text("برای آگهی‌های", style = MaterialTheme.typography.labelLarge)
                CategoryPicker(cat, { cat = it })
                com.careear.analyzer.ui.common.AppTextField(title, { title = it }, label = { Text("اسم رزومه (اختیاری)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            } else Text(
                "با ذخیرهٔ متن تازه، پروفایل قبلی این رزومه پاک می‌شود و باید دوباره ساخته شود.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            com.careear.analyzer.ui.common.AppTextField(
                text, { text = it },
                label = { Text("متن رزومه") },
                placeholder = { Text("سوابق کاری، پروژه‌ها، مهارت‌ها و تحصیلات را بنویسید یا از جایی کپی کنید.") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                supportingText = { Text(if (enough) "${fa(text.length)} نویسه" else "دست‌کم چند خط بنویسید.") },
                minLines = 10,
                modifier = Modifier.fillMaxWidth(),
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

/** The editable parts of the profile; the target role matters most, the analysis reads ads for it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileEditor(profile: ResumeProfile, onSave: (ResumeProfile) -> Unit, onRebuild: () -> Unit) {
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

    Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Text("پروفایل", style = MaterialTheme.typography.titleMedium)
        com.careear.analyzer.ui.common.AppTextField(
            value = target, onValueChange = { target = it }, label = { Text("موقعیت هدف") }, textStyle = content,
            supportingText = { Text("مثلاً «اندروید». تجربه‌های کارکنان دربارهٔ همین تیم و نقش جدا خوانده می‌شود.") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        com.careear.analyzer.ui.common.AppTextField(title, { title = it }, label = { Text("عنوان شغلی فعلی") }, textStyle = content, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            com.careear.analyzer.ui.common.AppTextField(seniority, { seniority = it }, label = { Text("سطح") }, textStyle = content, singleLine = true, modifier = Modifier.weight(1f),
                placeholder = { Text("junior / mid / senior") })
            com.careear.analyzer.ui.common.AppTextField(years, { years = it }, label = { Text("سال سابقه") }, textStyle = content, singleLine = true, modifier = Modifier.weight(1f))
        }
        com.careear.analyzer.ui.common.AppTextField(skills, { skills = it }, label = { Text("مهارت‌ها (با ویرگول جدا کنید)") }, textStyle = content, modifier = Modifier.fillMaxWidth())
        com.careear.analyzer.ui.common.AppTextField(summary, { summary = it }, label = { Text("خلاصه") }, textStyle = content, modifier = Modifier.fillMaxWidth())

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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                (profile.education + profile.languages).forEach { Label(it) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            Button(enabled = edited != profile, onClick = { onSave(edited) }) { Text("ذخیرهٔ تغییرات", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            TextButton(onClick = onRebuild) { Text("ساخت دوباره از رزومه", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        }
    }
}

@Composable
internal fun RawText(text: String, fromPdf: Boolean = true) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        HorizontalDivider()
        TextButton(onClick = { open = !open }) { Text(if (open) "پنهان کردن متن رزومه" else if (fromPdf) "نمایش متن خوانده‌شده از PDF" else "نمایش متن رزومه", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        if (open) AppCard(Modifier.fillMaxWidth()) {
            SelectionContainer {
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                    modifier = Modifier.padding(Space.md),
                )
            }
        }
    }
}

private fun fa(n: Int) = PersianText.toPersianDigits(n.toString())

private fun trimNumber(f: Float) = if (f % 1f == 0f) f.toInt().toString() else f.toString()
