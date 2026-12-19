package com.careear.analyzer.ui.ai

import com.careear.analyzer.ui.theme.Space
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.knowledge.KnowledgeEntry
import com.careear.analyzer.data.knowledge.KnowledgeKind
import com.careear.analyzer.data.knowledge.KnowledgeOrigin
import com.careear.analyzer.data.knowledge.KnowledgeScope
import com.careear.analyzer.data.knowledge.KnowledgeStore
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.common.Accents
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.common.EmptyState
import com.careear.analyzer.ui.common.HelpButton
import com.careear.analyzer.ui.common.HelpTopics
import com.careear.analyzer.ui.common.Label
import com.careear.analyzer.ui.profile.MenuGroup
import com.careear.analyzer.ui.profile.MenuRow

private fun fa(n: Int) = PersianText.toPersianDigits(n.toString())

private fun scopeTitle(scope: KnowledgeScope) = when (scope) {
    KnowledgeScope.All -> "برای همهٔ کارها"
    KnowledgeScope.Employment -> "برای استخدام"
    KnowledgeScope.Freelance -> "برای فریلنسر"
}

/** «هوش مصنوعی»: the connection to the AI service, and the knowledge base it follows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiHubScreen(onBack: () -> Unit, onOpenConnection: () -> Unit, onOpenKnowledge: (KnowledgeScope) -> Unit) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val config by c.aiSettings.config.collectAsStateWithLifecycle()
    val balance by c.aiClient.balance.collectAsStateWithLifecycle()
    val entries by c.knowledge.entries.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("هوش مصنوعی", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
                actions = { HelpButton(HelpTopics.aiHub) },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.lg, vertical = Space.sm),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            MenuGroup("اتصالات") {
                MenuRow(
                    Icons.Outlined.Link, Accents.pink, "سرویس هوش مصنوعی",
                    when {
                        !config.hasKey -> "هنوز وصل نیست؛ کلید را وارد کنید"
                        balance != null -> balance!!.let { if (it.unlimited) "${config.host} · مصرف: ${usdt(it.used)}" else "${config.host} · اعتبار: ${formatBalance(it)}" }
                        else -> "${config.host} · ${config.model}"
                    },
                    onOpenConnection,
                )
            }
            MenuGroup("پایگاه دانش") {
                Text(
                    "چیزهایی که هوش مصنوعی همیشه باید دربارهٔ شما بداند: معیارهایتان، لحن متن‌ها و قانون‌ها. در هر تحلیل، پیشنهاد فریلنس و رزومهٔ آگهی به کار می‌رود.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.md),
                )
                KnowledgeScope.entries.forEach { scope ->
                    HorizontalDivider()
                    val list = entries.filter { it.scope == scope }
                    val on = list.count { it.enabled }
                    MenuRow(
                        Icons.Outlined.MenuBook, when (scope) { KnowledgeScope.All -> Accents.purple; KnowledgeScope.Employment -> Accents.blue; KnowledgeScope.Freelance -> Accents.green },
                        scopeTitle(scope),
                        if (list.isEmpty()) "خالی؛ بنویسید یا بگذارید بپرسد" else "${fa(on)} مورد روشن" + if (on < list.size) "، ${fa(list.size - on)} خاموش" else "",
                    ) { onOpenKnowledge(scope) }
                }
            }
        }
    }
}

/** One scope's entries by kind: add, edit, turn off, delete; or let the AI ask. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KnowledgeScreen(
    scope: KnowledgeScope,
    onBack: () -> Unit,
    onInterview: () -> Unit,
    vm: KnowledgeViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val all by vm.entries.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val entries = all.filter { it.scope == scope }
    var editing by remember { mutableStateOf<KnowledgeEntry?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    // Errors show inside the open dialog; a snackbar only when none is open.
    LaunchedEffect(error, adding, editing) { if (error != null && !adding && editing == null) { snackbar.showSnackbar(error!!, withDismissAction = true); vm.dismissError() } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("پایگاه دانش · ${scope.label}", fontWeight = FontWeight.Bold, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
                actions = { HelpButton(HelpTopics.knowledge) },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { vm.dismissError(); adding = true }, icon = { Icon(Icons.Outlined.Add, null) }, text = { Text("افزودن") })
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.lg, vertical = Space.sm).padding(bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Card(
                onClick = onInterview, modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Row(Modifier.padding(Space.lg), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Column(Modifier.weight(1f).padding(start = Space.lg)) {
                        Text("پرسش و پاسخ", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(
                            "هوش مصنوعی چند سؤال می‌پرسد و از جواب‌هایتان قانون و معیار پیشنهاد می‌دهد؛ فقط آن‌هایی که تأیید کنید ذخیره می‌شوند.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
            if (scope != KnowledgeScope.All) Text(
                "موردهای «همه» هم برای ${scope.label} به کار می‌روند.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (entries.isEmpty()) EmptyState(
                Icons.Outlined.MenuBook, "هنوز چیزی این‌جا نیست",
                "مثلاً: «فقط کارهای دورکاری» (معیار)، «متن‌ها رسمی و کوتاه باشد» (لحن)، «هرگز سابقه‌ای که ندارم ننویس» (قانون).",
            )
            KnowledgeKind.entries.forEach { kind ->
                val list = entries.filter { it.kind == kind }
                if (list.isNotEmpty()) MenuGroup(kind.label + "‌ها") {
                    list.forEachIndexed { i, e ->
                        if (i > 0) HorizontalDivider()
                        ListItem(
                            headlineContent = {
                                Text(
                                    e.text, style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                                    color = if (e.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            supportingContent = if (e.origin == KnowledgeOrigin.Interview || !e.enabled) {
                                { Text(listOfNotNull("از مصاحبه".takeIf { e.origin == KnowledgeOrigin.Interview }, "خاموش".takeIf { !e.enabled }).joinToString(" · ")) }
                            } else null,
                            trailingContent = { Switch(checked = e.enabled, onCheckedChange = { vm.setEnabled(e.id, it) }) },
                            colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                            modifier = Modifier.clickable { vm.dismissError(); editing = e },
                        )
                    }
                }
            }
        }
    }

    if (adding) EntryDialog(null, error, onSave = { k, t -> vm.add(scope, k, t) { adding = false } }, onDelete = null, onDismiss = { adding = false; vm.dismissError() })
    editing?.let { e ->
        EntryDialog(
            e, error,
            onSave = { k, t -> vm.update(e.id, k, t) { editing = null } },
            onDelete = { vm.delete(e.id); editing = null },
            onDismiss = { editing = null; vm.dismissError() },
        )
    }
}

/** Add or edit one entry, in a sheet that stays above the keyboard. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun EntryDialog(
    entry: KnowledgeEntry?, error: String?,
    onSave: (KnowledgeKind, String) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(entry?.kind ?: KnowledgeKind.Criterion) }
    var text by rememberSaveable { mutableStateOf(entry?.text.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val tooLong = text.trim().length > KnowledgeStore.MAX_CHARS
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = Space.lg).padding(bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Text(if (entry == null) "مورد تازه" else "ویرایش", style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                KnowledgeKind.entries.forEach { k ->
                    FilterChip(selected = k == kind, onClick = { kind = k }, label = { Text(k.label, maxLines = 1) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            Text(kind.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            com.careear.analyzer.ui.common.AppTextField(
                text, { text = it }, minLines = 2, modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                isError = tooLong || error != null,
                supportingText = { Text(error ?: "${fa(text.trim().length)} از ${fa(KnowledgeStore.MAX_CHARS)} نویسه") },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onDelete != null) TextButton(onClick = { confirmDelete = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("حذف", color = MaterialTheme.colorScheme.error, maxLines = 1)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("انصراف", maxLines = 1) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onSave(kind, text) }, enabled = KnowledgeStore.key(text).isNotEmpty() && !tooLong,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("ذخیره", maxLines = 1) }
            }
        }
    }
    if (confirmDelete && onDelete != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("حذف شود؟") },
        text = { Text("این مورد از پایگاه دانش پاک می‌شود. اگر فقط موقتاً نمی‌خواهیدش، خاموشش کنید.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("حذف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("انصراف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
    )
}

/** «پرسش و پاسخ»: questions, answers, then the suggested entries to tick and save. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KnowledgeInterviewScreen(
    scope: KnowledgeScope,
    onBack: () -> Unit,
    onOpenConnection: () -> Unit,
    vm: KnowledgeViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val s by vm.interviewState.collectAsStateWithLifecycle()
    val ai by vm.aiConfig.collectAsStateWithLifecycle()
    var askConsent by remember { mutableStateOf(false) }
    val start = { if (ai.consented) vm.askQuestions(scope) else askConsent = true }
    val step = s.step

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("پرسش و پاسخ · ${scope.label}", fontWeight = FontWeight.Bold, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
                actions = { HelpButton(HelpTopics.interview, overBar = true) },
            )
        },
        bottomBar = {
            val (label, enabled, action) = when (step) {
                InterviewUi.Step.Start -> Triple("شروع سؤال‌ها", ai.hasKey, start)
                InterviewUi.Step.Answering -> Triple("ساختن پیشنهادها", s.answeredCount > 0, { vm.makeProposals(scope) })
                InterviewUi.Step.Reviewing -> Triple("ذخیرهٔ ${fa(s.selected.size)} مورد", s.selected.isNotEmpty(), vm::confirm)
                InterviewUi.Step.Done -> Triple("بازگشت به پایگاه دانش", true, { vm.resetInterview(); onBack() })
                else -> Triple("", false, {})
            }
            if (label.isNotEmpty()) Button(
                onClick = action, enabled = enabled,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(Space.lg).heightIn(min = 48.dp),
            ) { Text(label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            when (step) {
                InterviewUi.Step.Start -> {
                    Text(
                        "هوش مصنوعی چند سؤال کوتاه می‌پرسد دربارهٔ اینکه ${when (scope) { KnowledgeScope.All -> "در کار"; KnowledgeScope.Employment -> "در استخدام"; KnowledgeScope.Freelance -> "در کار فریلنسر" }} چه چیزی برایتان مهم است. به هر کدام خواستید جواب بدهید؛ بعد از روی جواب‌ها چند قانون و معیار پیشنهاد می‌دهد و فقط آن‌هایی که تیک بزنید ذخیره می‌شوند.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (!ai.hasKey) OutlinedButton(onClick = onOpenConnection) { Text("اول هوش مصنوعی را وصل کنید", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                }
                InterviewUi.Step.LoadingQuestions -> Loading("در حال آماده کردن سؤال‌ها…")
                InterviewUi.Step.LoadingProposals -> Loading("در حال تبدیل جواب‌ها به قانون و معیار…")
                InterviewUi.Step.Answering -> {
                    Text("به هر سؤالی که خواستید جواب بدهید؛ بقیه را خالی بگذارید.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    s.questions.forEachIndexed { i, q ->
                        AppCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                                Text("${fa(i + 1)}. ${q.text}", style = MaterialTheme.typography.titleSmall)
                                if (q.why.isNotBlank()) Text(q.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (q.options.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                    q.options.forEach { o ->
                                        FilterChip(selected = s.answers.getOrNull(i) == o, onClick = { vm.answer(i, o) }, label = { Text(o, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }, modifier = Modifier.heightIn(min = 48.dp))
                                    }
                                }
                                com.careear.analyzer.ui.common.AppTextField(
                                    s.answers.getOrNull(i).orEmpty(), { vm.answer(i, it) },
                                    placeholder = { Text("جواب شما") }, modifier = Modifier.fillMaxWidth(),
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                                )
                            }
                        }
                    }
                }
                InterviewUi.Step.Reviewing -> {
                    Text("این‌ها را از جواب‌هایتان ساختیم. تیک موردهایی را که نمی‌خواهید بردارید یا متنشان را درست کنید.", style = MaterialTheme.typography.bodyMedium)
                    s.proposals.forEachIndexed { i, p ->
                        AppCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(Space.sm), verticalAlignment = Alignment.Top) {
                                Checkbox(checked = i in s.selected, onCheckedChange = { vm.toggle(i) })
                                Column(Modifier.weight(1f).padding(top = Space.xs, end = Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) { Label(p.kind.label); Label(p.scope.label) }
                                    com.careear.analyzer.ui.common.AppTextField(
                                        s.edits[i] ?: p.text, { vm.editProposal(i, it) }, enabled = i in s.selected, modifier = Modifier.fillMaxWidth(),
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                                        isError = (s.edits[i] ?: p.text).trim().length > KnowledgeStore.MAX_CHARS,
                                    )
                                }
                            }
                        }
                    }
                    TextButton(onClick = vm::backToAnswers) { Text("برگشت به جواب‌ها", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                }
                InterviewUi.Step.Done -> Column(Modifier.fillMaxWidth().padding(vertical = Space.xxl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Icon(Icons.Outlined.CheckCircle, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("${fa(s.added)} مورد به پایگاه دانش اضافه شد.", style = MaterialTheme.typography.titleMedium)
                    if (s.skipped > 0) Text("${fa(s.skipped)} مورد تکراری بود و دوباره ذخیره نشد.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("از این به بعد در همهٔ کارهای هوش مصنوعی به کار می‌رود.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    if (askConsent) AiConsentDialog(ai.host, onAgree = { askConsent = false; vm.agreeToAi(); vm.askQuestions(scope) }, onDismiss = { askConsent = false })
}

@Composable
private fun Loading(text: String) = Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    CircularProgressIndicator()
    Spacer(Modifier.size(12.dp))
    Text(text)
}
