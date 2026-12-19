package com.careear.analyzer.ui.linkedin

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import com.careear.analyzer.ui.theme.Space
import androidx.compose.foundation.layout.Box
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.linkedin.LinkedInExperience
import com.careear.analyzer.data.linkedin.LinkedInLoginRequired
import com.careear.analyzer.data.linkedin.LinkedInProfile
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.common.SectionHeader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A LinkedIn person's profile, read with the user's account: who they are, what they write about
 * themselves, where they worked and studied, all in Persian. «درخواست اتصال» opens LinkedIn's own
 * invite page, where the user sends it themselves.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkedInPersonScreen(
    url: String, name: String, photo: String?, headline: String?, onBack: () -> Unit,
    connectContext: com.careear.analyzer.data.linkedin.ConnectContext? = null,
) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val li = c.linkedIn
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember(url) { mutableStateOf<LinkedInProfile?>(null) }
    var busy by remember(url) { mutableStateOf(false) }
    var error by remember(url) { mutableStateOf<String?>(null) }
    var connect by remember { mutableStateOf(false) }
    /** The note to put in LinkedIn's invite, written or picked by the user. */
    var note by remember(url) { mutableStateOf("") }
    var running by remember { mutableStateOf<Job?>(null) }
    var needLogin by remember(url) { mutableStateOf(false) }
    var login by remember { mutableStateOf(false) }
    // Their comments, read once the profile is in (another LinkedIn page).
    var comments by remember(url) { mutableStateOf<List<com.careear.analyzer.data.linkedin.LinkedInComment>?>(null) }
    var commentsBusy by remember(url) { mutableStateOf(false) }
    var commentsError by remember(url) { mutableStateOf<String?>(null) }

    fun read() {
        busy = true; error = null; needLogin = false
        running = scope.launch {
            try { profile = li.profile(url, photo) } catch (e: CancellationException) { throw e } catch (e: LinkedInLoginRequired) { needLogin = true; error = e.message } catch (e: Exception) {
                error = e.message ?: "پروفایل خوانده نشد"
            } finally { busy = false }
        }
    }
    fun readComments() {
        commentsBusy = true; commentsError = null
        running = scope.launch {
            try { comments = li.comments(url) } catch (e: CancellationException) { throw e } catch (e: Exception) {
                commentsError = e.message ?: "کامنت‌ها خوانده نشد"
            } finally { commentsBusy = false }
        }
    }
    LaunchedEffect(profile != null, busy) {
        if (profile != null && !busy && comments == null && !commentsBusy && commentsError == null) readComments()
    }
    LaunchedEffect(url) {
        profile = li.cachedProfile(url)
        val stale = profile?.let { !it.withLogos || System.currentTimeMillis() - it.readAt > 24 * 3600_000L } ?: true
        if (stale) read()
    }

    val p = profile
    val headTr = rememberFaSection("li.person.header", listOf(p?.headline ?: headline, p?.place, p?.hiring?.removePrefix("Hiring:")?.trim()))
    val aboutTr = rememberFaSection("li.person.about", listOf(p?.about))
    val expTr = rememberFaSection("li.person.experience", p?.experience.orEmpty().flatMap { listOf(it.title, it.place, it.description) })
    val eduTr = rememberFaSection("li.person.education", p?.education.orEmpty().map { it.degree })
    val comTr = rememberFaSection("li.person.comments", comments.orEmpty().flatMap { listOf(it.text, it.postText) })

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(p?.name ?: name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "برگشت") } },
                actions = {
                    if (busy) CircularProgressIndicator(Modifier.padding(Space.md).size(20.dp), strokeWidth = 2.dp)
                    else IconButton(onClick = { comments = null; commentsError = null; read() }) { Icon(Icons.Outlined.Refresh, "خواندن دوباره از لینکدین") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.xxl),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
        ) {
            item(key = "head") {
                AppCard(Modifier.fillMaxWidth()) {
                    val fa = headTr.fa
                    Box(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(Space.lg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        PersonPhoto(if (p != null) p.photo else photo, p?.name ?: name, 112.dp)
                        Text(p?.name ?: name, style = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Content), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        listOfNotNull(p?.pronouns, LiFa.degree(p?.degree)).takeIf { it.isNotEmpty() }?.let {
                            Text(joinMixed(it), style = MaterialTheme.typography.labelMedium.copy(textDirection = lineDirection(it.joinToString())), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        (p?.headline ?: headline)?.let { h ->
                            Text(fa(h) ?: h, modifier = Modifier.faFade(headTr), style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content), textAlign = TextAlign.Center)
                        }
                        listOfNotNull(p?.company, p?.place?.let { fa(it) }).takeIf { it.isNotEmpty() }?.let {
                            Text(joinMixed(it), modifier = Modifier.faFade(headTr), style = MaterialTheme.typography.bodySmall.copy(textDirection = lineDirection(it.joinToString())), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                        listOfNotNull(LiFa.followers(p?.followers), LiFa.connections(p?.connections)).takeIf { it.isNotEmpty() }?.let {
                            Text(joinMixed(it), style = MaterialTheme.typography.labelMedium.copy(textDirection = lineDirection(it.joinToString())), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        p?.hiring?.let { h ->
                            val roles = h.removePrefix("Hiring:").trim()
                            Text("در حال استخدام: " + (fa(roles) ?: roles), modifier = Modifier.faFade(headTr), style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content), color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                        }
                        val inNetwork = p?.degree?.contains("1st") == true
                        // Already connected: a note and the main button to message them on LinkedIn, on their own lines.
                        if (inNetwork) Text("در شبکهٔ شماست", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), RoundedCornerShape(50)).padding(horizontal = Space.md, vertical = Space.xs))
                        Row(Modifier.fillMaxWidth().padding(top = Space.sm), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            if (inNetwork) Button(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("پیام در لینکدین", maxLines = 1) }
                            else {
                                Button(onClick = { connect = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("درخواست اتصال", maxLines = 1) }
                                OutlinedButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("در لینکدین", maxLines = 1) }
                            }
                        }
                    }
                    TranslateButton(headTr, Modifier.align(Alignment.TopEnd).size(48.dp))
                    }
                }
            }
            // First read: the shape of what is coming, instead of a lone spinner.
            if (busy && p == null) {
                item(key = "sk1") { SkeletonCard("سوابق کاری", rows = 3) }
                item(key = "sk2") { SkeletonCard("تحصیلات", rows = 2) }
            }
            error?.let { e -> item(key = "error") {
                StateCard(
                    icon = if (needLogin) Icons.Outlined.Lock else Icons.Outlined.CloudOff,
                    title = if (needLogin) "ورود به لینکدین لازم است" else "پروفایل خوانده نشد",
                    body = if (needLogin) "این بخش با حساب خودتان خوانده می‌شود. یک بار داخل اپ وارد لینکدین شوید." else e +
                        (if (p != null) " آخرین نسخهٔ خوانده‌شده نمایش داده می‌شود." else ""),
                    action = if (needLogin) "ورود به لینکدین" else "تلاش دوباره",
                    onAction = { if (needLogin) login = true else read() },
                    error = !needLogin,
                )
            } }
            // Read, but LinkedIn showed nothing: out of their network or a private profile.
            if (p != null && !busy && p.experience.isEmpty() && p.education.isEmpty() && p.about.isNullOrBlank()) item(key = "empty") {
                StateCard(
                    icon = Icons.Outlined.VisibilityOff, title = "جزئیاتی نمایش داده نشد",
                    body = if (p.name.startsWith("LinkedIn Member")) "این فرد خارج از شبکهٔ شماست و لینکدین نام و سوابقش را پنهان می‌کند."
                    else "این فرد سوابق، تحصیلات یا «درباره» را عمومی نکرده است. صفحه‌اش را در لینکدین ببینید.",
                    action = "در لینکدین", onAction = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) },
                )
            }
            if (p != null && p.degree?.contains("1st") != true) item(key = "note") {
                NoteCard(p, connectContext, note, onNote = { note = it }, onConnect = {
                    if (note.isNotBlank()) {
                        val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("یادداشت اتصال", note))
                    }
                    connect = true
                })
            }
            p?.about?.let { a -> item(key = "about") { Expandable("درباره", aboutTr.fa(a) ?: a, aboutTr) } }
            if (p != null && p.experience.isNotEmpty()) item(key = "exp") {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                        SectionTitle("سوابق کاری", expTr)
                        Box(Modifier.faFade(expTr)) { ExperienceTimeline(p.experience, expTr.fa) }
                    }
                }
            }
            if (p != null && p.education.isNotEmpty()) item(key = "edu") {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        SectionTitle("تحصیلات", eduTr)
                        p.education.forEach { e ->
                            Column {
                                Text(e.school, style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content))
                                e.degree?.let { Text(eduTr.fa(it) ?: it, modifier = Modifier.faFade(eduTr), style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content)) }
                                e.dates?.let { Text(LiFa.dates(it) ?: it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                        }
                    }
                }
            }
            if (p != null) item(key = "comments") {
                CommentsCard(comments, commentsBusy, commentsError, comTr, onRetry = ::readComments) { link ->
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
                }
            }
            if (p != null) item(key = "refresh") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text("خوانده‌شده در ${com.careear.analyzer.data.util.PersianText.formatJalali(p.readAt)}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(enabled = !busy, onClick = { comments = null; commentsError = null; read() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("خواندن دوباره") }
                }
            }
        }
    }

    // LinkedIn's own invite page (note or no note); people with no public name get their profile page.
    if (connect) com.careear.analyzer.ui.profile.TrackingLoginDialog(
        site = JobSites.LINKEDIN,
        title = "درخواست اتصال به ${p?.name ?: name}",
        note = if (note.isNotBlank()) "یادداشت شما در کادر لینکدین گذاشته شد (و در کلیپ‌بورد هست؛ اگر کادر خالی ماند «Add a note» را بزنید و Paste کنید). بخوانید و خودتان «Send» را بزنید. " +
            "اگر صفحهٔ پروفایل باز شد، Connect (یا More ← Connect) را بزنید."
        else "در صفحهٔ لینکدین «Add a note» را بزنید تا پیام کوتاهی بنویسید (مثلاً دربارهٔ همین موقعیت)، یا «Send without a note». ارسال با خود شماست. " +
            "اگر صفحهٔ پروفایل باز شد، دکمهٔ Connect (یا More ← Connect) را بزنید.",
        pageScript = note.takeIf { it.isNotBlank() }?.let { com.careear.analyzer.data.linkedin.ConnectNote.fillScript(it) },
        url = p?.takeIf { !it.vanity.startsWith("ACoA") }?.let { li.inviteUrl(it) } ?: url,
        doneLabel = "تمام",
        onDone = { connect = false },
        onCancel = { connect = false },
    )
    if (login) com.careear.analyzer.ui.profile.TrackingLoginDialog(
        site = JobSites.LINKEDIN, title = "ورود به لینکدین", note = com.careear.analyzer.ui.detail.LINKEDIN_LOGIN_NOTE,
        onDone = { login = false; li.signedInChanged(); if (li.isSignedIn()) read() },
        onCancel = { login = false },
    )
    LinkedInVerification(busy || commentsBusy) { running?.cancel(); busy = false; commentsBusy = false }
}

/** A gray placeholder that breathes while its content loads. */
@Composable
private fun Skeleton(modifier: Modifier) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "skeleton")
    val a by t.animateFloat(0.35f, 0.8f, androidx.compose.animation.core.infiniteRepeatable(
        androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "skeletonAlpha")
    Box(modifier.graphicsLayer { alpha = a }.background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(8.dp)))
}

@Composable
private fun SkeletonCard(title: String, rows: Int) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Space.lg).semantics { contentDescription = "در حال خواندن $title" }, verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                Skeleton(Modifier.size(48.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Skeleton(Modifier.fillMaxWidth(0.6f).height(16.dp))
                    Skeleton(Modifier.fillMaxWidth(0.4f).height(12.dp))
                    Skeleton(Modifier.fillMaxWidth(0.8f).height(12.dp))
                }
            }
        }
    }
}

/** One message for a state of the screen (error, sign-in, nothing to show) with what to do next. */
@Composable
private fun StateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String,
    action: String, onAction: () -> Unit, error: Boolean = false,
) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxWidth().padding(Space.xl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        val tint = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        Box(Modifier.size(56.dp).background(tint.copy(alpha = 0.12f), androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(28.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Space.xs))
        Button(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(action, maxLines = 1) }
    }
}

/** What the person wrote under others' posts: whose post, a line of it, their comment and when. */
@Composable
private fun CommentsCard(
    comments: List<com.careear.analyzer.data.linkedin.LinkedInComment>?, busy: Boolean, error: String?, tr: FaSection,
    onRetry: () -> Unit, open: (String) -> Unit,
) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        SectionTitle("کامنت‌ها" + (comments?.takeIf { it.isNotEmpty() }?.let { " (${com.careear.analyzer.data.util.PersianText.toPersianDigits(it.size.toString())})" } ?: ""), tr)
        when {
            busy && comments == null -> repeat(2) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Skeleton(Modifier.fillMaxWidth(0.4f).height(14.dp)); Skeleton(Modifier.fillMaxWidth().height(36.dp)); Skeleton(Modifier.fillMaxWidth(0.7f).height(14.dp))
                }
            }
            error != null && comments == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text("تلاش دوباره", maxLines = 1) }
            }
            comments.isNullOrEmpty() -> Text("کامنتی از این فرد دیده نشد (یا لینکدین آن را فقط به شبکه‌اش نشان می‌دهد).",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> comments.forEachIndexed { i, cm ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .then(if (cm.postUrl != null) Modifier.clickable(onClickLabel = "باز کردن پست در لینکدین") { open(cm.postUrl) } else Modifier)
                        .padding(vertical = Space.xs),
                    verticalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text("زیر پست \u2068${cm.postAuthor}\u2069", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        LiFa.ago(cm.ago)?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    cm.postText?.let { pt ->
                        ExpandablePostQuote(tr.fa(pt) ?: pt, key = pt, tr = tr)
                    }
                    Text(tr.fa(cm.text) ?: cm.text, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content), modifier = Modifier.faFade(tr))
                }
            }
        }
    }
}

@Composable
private fun ExpandablePostQuote(text: String, key: String, tr: FaSection) {
    var expanded by remember(key) { mutableStateOf(false) }
    var hasOverflow by remember(text) { mutableStateOf(false) }
    val toggleable = expanded || hasOverflow
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(
                if (toggleable) Modifier.clickable(onClickLabel = if (expanded) "بستن متن پست" else "نمایش کامل متن پست") { expanded = !expanded }
                else Modifier,
            )
            .animateContentSize()
            .padding(Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Text(
            text = text,
            maxLines = if (expanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) hasOverflow = it.hasVisualOverflow },
            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().faFade(tr),
        )
        if (toggleable) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text(
                    text = if (expanded) "بستن متن پست" else "نمایش کامل پست",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun Expandable(title: String, text: String, tr: FaSection) {
    var open by remember { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            SectionTitle(title, tr)
            Text(text, modifier = Modifier.faFade(tr), style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content), maxLines = if (open) Int.MAX_VALUE else 6, overflow = TextOverflow.Ellipsis)
            if (text.length > 300) TextButton(onClick = { open = !open }) { Text(if (open) "کمتر" else "همهٔ متن") }
        }
    }
}

/**
 * The invite note: the AI writes three from the user's résumé and this person's profile, within
 * LinkedIn's limit (200 characters free, 300 with Premium); the user picks or edits one.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun NoteCard(
    person: LinkedInProfile, ctx: com.careear.analyzer.data.linkedin.ConnectContext?, note: String,
    onNote: (String) -> Unit, onConnect: () -> Unit,
) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val scope = rememberCoroutineScope()
    var limit by rememberSaveableInt("linkedin.noteLimit", 200)
    var persian by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var options by remember(person.url) { mutableStateOf(emptyList<String>()) }
    val digits = { n: Int -> com.careear.analyzer.data.util.PersianText.toPersianDigits(n.toString()) }

    fun suggest() {
        val resume = c.resumeStore.pick(com.careear.analyzer.data.profiles.ProfileCategory.Employment)?.resume
        if (resume == null) { error = "اول رزومه‌تان را در «حساب کاربری» اضافه کنید تا یادداشت از روی آن نوشته شود."; return }
        busy = true; error = null
        scope.launch {
            try {
                val text = resume.profile?.let { kotlinx.serialization.json.Json.encodeToString(com.careear.analyzer.data.model.ResumeProfile.serializer(), it) } ?: resume.text
                val ans = c.aiClient.chatJson(
                    com.careear.analyzer.data.linkedin.ConnectNote.prompt(text, person, ctx, limit, persian).system,
                    com.careear.analyzer.data.linkedin.ConnectNote.prompt(text, person, ctx, limit, persian).user, 700,
                )
                options = com.careear.analyzer.data.linkedin.ConnectNote.parse(ans.json, limit)
                if (options.isEmpty()) error = "پیشنهادی در محدودهٔ ${digits(limit)} نویسه نیامد؛ دوباره امتحان کنید."
                else if (note.isBlank()) onNote(options.first())
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                error = e.message ?: "هوش مصنوعی جواب نداد"
            } finally { busy = false }
        }
    }

    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            SectionHeader("یادداشت درخواست اتصال")
            Text(
                if (ctx?.isHr == true) "برای منابع انسانی: کوتاه بگویید چرا برای «${ctx.jobTitle ?: "این موقعیت"}» مناسبید."
                else "یادداشت کوتاه و شخصی احتمال پذیرفتن درخواست را بیشتر می‌کند.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                androidx.compose.material3.FilterChip(selected = limit == 200, onClick = { limit = 200 }, label = { Text("۲۰۰ نویسه (حساب عادی)") })
                androidx.compose.material3.FilterChip(selected = limit == 300, onClick = { limit = 300 }, label = { Text("۳۰۰ (پرمیوم)") })
                androidx.compose.material3.FilterChip(selected = !persian, onClick = { persian = false }, label = { Text("انگلیسی") })
                androidx.compose.material3.FilterChip(selected = persian, onClick = { persian = true }, label = { Text("فارسی") })
            }
            OutlinedButton(enabled = !busy, onClick = ::suggest, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (options.isEmpty()) "پیشنهاد با هوش مصنوعی (از روی رزومه)" else "پیشنهادهای تازه")
            }
            if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("در حال نوشتن یادداشت…", style = MaterialTheme.typography.bodySmall)
            }
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            options.forEach { o ->
                AppCard(Modifier.fillMaxWidth(), onClick = { onNote(o) }, highlight = o == note, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.padding(Space.md)) {
                        Text(o, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content))
                        Text("${digits(o.length)} از ${digits(limit)} نویسه" + if (o == note) " · انتخاب شده" else "",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            com.careear.analyzer.ui.common.AppTextField(
                value = note, onValueChange = { onNote(it.take(limit)) }, modifier = Modifier.fillMaxWidth(), minLines = 3,
                label = { Text("متن یادداشت") },
                supportingText = { Text("${digits(note.length)} / ${digits(limit)}", color = if (note.length >= limit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
            )
            Button(enabled = note.isNotBlank(), onClick = onConnect, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("کپی و درخواست اتصال با این یادداشت")
            }
        }
    }
}

@Composable
private fun rememberSaveableInt(key: String, default: Int): androidx.compose.runtime.MutableState<Int> {
    val prefs = LocalContext.current.getSharedPreferences("linkedin", android.content.Context.MODE_PRIVATE)
    val state = remember { mutableStateOf(prefs.getInt(key, default)) }
    return object : androidx.compose.runtime.MutableState<Int> by state {
        override var value: Int
            get() = state.value
            set(v) { state.value = v; prefs.edit().putInt(key, v).apply() }
    }
}
