package com.careear.analyzer.ui.intro

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.profile.AccountsViewModel
import com.careear.analyzer.ui.profile.SiteLogin
import com.careear.analyzer.ui.theme.Space
import com.careear.analyzer.work.JobAlerts

/** Whether the first-run intro was finished; stored with the shelf's remembered choices. */
const val INTRO_DONE = "intro.done.v2"

/**
 * The first-run intro: what the app does, then the things it needs. Notifications, a résumé and a choice for the
 * job sites (an account on one of them, or guest mode) are asked for; LinkedIn and the AI service can wait.
 * Steps that open another screen (résumés, AI settings) come back to the same page.
 */
@Composable
fun IntroScreen(
    onOpenResume: () -> Unit,
    onOpenAi: () -> Unit,
    onFinish: () -> Unit,
    accountsVm: AccountsViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val context = LocalContext.current
    val container = (context.applicationContext as CareearApp).container
    var page by rememberSaveable { mutableIntStateOf(0) }
    val last = 5
    BackHandler(enabled = page > 0) { page-- }
    fun next() { if (page < last) page++ else onFinish() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(horizontal = Space.xl)) {
        // Forward, the next page comes in from the left (right-to-left reading); back reverses it.
        AnimatedContent(page, transitionSpec = {
            val dir = if (targetState > initialState) -1 else 1
            (androidx.compose.animation.slideInHorizontally(tween(420, easing = Emphasized)) { dir * it * 2 / 5 } + fadeIn(tween(300, delayMillis = 60))) togetherWith
                (androidx.compose.animation.slideOutHorizontally(tween(420, easing = Emphasized)) { -dir * it * 2 / 5 } + fadeOut(tween(200)))
        }, modifier = Modifier.weight(1f), label = "intro") { p ->
            Box(Modifier.fillMaxSize()) {
                when (p) {
                    0 -> Welcome(::next)
                    1 -> NotifyStep(::next)
                    2 -> ResumeStep(container, onOpenResume, ::next)
                    3 -> SitesStep(accountsVm, ::next)
                    4 -> LinkedInStep(container, ::next)
                    else -> AiStep(container, onOpenAi, onFinish)
                }
            }
        }
        AnimatedDots(page, last + 1, Modifier.padding(bottom = Space.lg))
    }
}

@Composable
private fun StepLayout(body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit, actions: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, content = body)
        Column(Modifier.fillMaxWidth().staggerIn(4), content = actions)
    }
}

@Composable
private fun Header(icon: ImageVector?, title: String, body: String, optional: Boolean = false, motion: HeroMotion = HeroMotion.None, hero: (@Composable () -> Unit)? = null) {
    Spacer(Modifier.height(Space.xxl))
    if (optional) {
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp), modifier = Modifier.staggerIn(0)) {
            Text("اختیاری", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = Space.sm, vertical = 2.dp))
        }
        Spacer(Modifier.height(Space.md))
    }
    HeroBadge(icon, motion, hero)
    Spacer(Modifier.height(Space.md))
    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.staggerIn(1))
    Spacer(Modifier.height(Space.sm))
    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.staggerIn(2))
    Spacer(Modifier.height(Space.xl))
}

@Composable
private fun Actions(primary: String, enabled: Boolean = true, onPrimary: () -> Unit, secondary: String? = null, onSecondary: () -> Unit = {}, hint: String? = null) {
    Spacer(Modifier.height(Space.xl))
    hint?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = Space.sm))
    }
    Button(onClick = onPrimary, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(primary) }
    if (secondary != null) {
        Spacer(Modifier.height(Space.sm))
        OutlinedButton(onClick = onSecondary, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(secondary) }
    }
    Spacer(Modifier.height(Space.lg))
}

@Composable
private fun Done(text: String) {
    Row(Modifier.staggerIn(3), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Welcome(next: () -> Unit) {
    StepLayout({
    Header(
        null, "به کارجا خوش آمدید",
        "آگهی‌های جابینجا، جاب‌ویژن، دیوار، تلگرام و سایت‌های دیگر در یک فهرست؛ همراه با تحلیل آگهی با رزومه و پیگیری رزومه‌های ارسالی.",
        hero = { KarjaMarkDrawn() },
    )
    Text("در چند گام کوتاه، تنظیمات لازم انجام می‌شود.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.staggerIn(3))
    }, {
    Actions("شروع", onPrimary = next)
    })
}

@Composable
private fun NotifyStep(next: () -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(JobAlerts.canNotify(context)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted; asked = true
        next()
    }
    StepLayout({
    Header(Icons.Default.Notifications, "اجازهٔ اعلان", "برای اطلاع از آگهی‌های تازهٔ جستجوهای ذخیره‌شده، شرکت‌های دنبال‌شده و تغییر وضعیت رزومه‌های ارسالی.", motion = HeroMotion.Ring)
    if (allowed) Done("اعلان‌ها فعال است")
    else if (asked) Text("اجازه داده نشد؛ بعداً از تنظیمات گوشی هم می‌توان آن را روشن کرد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }, {
    if (allowed || asked || Build.VERSION.SDK_INT < 33) Actions("ادامه", onPrimary = next)
    else Actions("اجازه دادن", onPrimary = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) })
    })
}

@Composable
private fun ResumeStep(container: com.careear.analyzer.AppContainer, onOpenResume: () -> Unit, next: () -> Unit) {
    val library by container.resumeStore.library.collectAsStateWithLifecycle()
    val count = library.items.size
    StepLayout({
    Header(Icons.AutoMirrored.Filled.Article, "افزودن رزومه", "رزومه برای تحلیل آگهی‌ها، سنجش تطابق و پیشنهاد اصلاح رزومه به کار می‌رود. می‌توان برای استخدام و کارهای فریلنس رزومهٔ جدا داشت.")
    if (count > 0) Done("${com.careear.analyzer.data.util.PersianText.toPersianDigits(count.toString())} رزومه اضافه شده است")
    }, {
    if (count == 0) Actions("افزودن رزومه", onPrimary = onOpenResume, hint = "برای ادامه، دست‌کم یک رزومه لازم است.")
    else Actions("ادامه", onPrimary = next, secondary = "مدیریت رزومه‌ها", onSecondary = onOpenResume)
    })
}

@Composable
private fun SitesStep(vm: AccountsViewModel, next: () -> Unit) {
    val connected by vm.connected.collectAsStateWithLifecycle()
    val guests by vm.guests.collectAsStateWithLifecycle()
    val loggingIn by vm.loggingIn.collectAsStateWithLifecycle()
    val signedIn = vm.sites.filter { it.id in connected && it.id !in guests }
    StepLayout({
    Header(
        Icons.Default.Lock, "ورود به سایت‌های کاریابی",
        "آگهی‌ها بدون ورود هم دیده می‌شوند. ورود با حساب برای پیگیری وضعیت رزومه‌های ارسالی است و در کروم انجام می‌شود؛ رمز فقط به خود سایت می‌رود.",
        motion = HeroMotion.Lock,
    )
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Space.md)) {
            vm.sites.forEachIndexed { i, site ->
                if (i > 0) HorizontalDivider()
                Row(Modifier.fillMaxWidth().staggerIn(2 + i).padding(vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                    Text(site.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (site in signedIn) Done("متصل")
                    else TextButton(onClick = { vm.startLogin(site) }) { Text("ورود با حساب") }
                }
            }
        }
    }
    }, {
    // A choice is needed: an account on at least one site, or guest mode for all of them.
    Actions(
        "ادامه", enabled = signedIn.isNotEmpty(), onPrimary = next,
        secondary = "ادامه به‌صورت مهمان",
        onSecondary = { vm.sites.filter { it.id !in connected }.forEach(vm::connectAsGuest); next() },
        hint = if (signedIn.isEmpty()) "برای ادامه، به یکی از سایت‌ها وارد شوید یا حالت مهمان را انتخاب کنید." else null,
    )
    loggingIn?.let { site -> SiteLogin(site, onOpened = vm::finishLogin) }
    })
}

@Composable
private fun LinkedInStep(container: com.careear.analyzer.AppContainer, next: () -> Unit) {
    val li = container.linkedIn
    var signedIn by remember { mutableStateOf(li.isSignedIn()) }
    var login by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    StepLayout({
    Header(Icons.Default.People, "اتصال لینکدین", "برای دیدن کارکنان و استخدام‌های اخیر هر شرکت، و خواندن رزومه از پروفایل لینکدین.", optional = true)
    if (signedIn) Done("لینکدین متصل است")
    error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
    }, {
    if (signedIn) Actions("ادامه", onPrimary = next)
    else Actions("ورود به لینکدین", onPrimary = { login = true }, secondary = "بعداً", onSecondary = next)
    if (login) com.careear.analyzer.ui.profile.TrackingLoginDialog(
        site = JobSites.LINKEDIN, title = "ورود به لینکدین", note = com.careear.analyzer.ui.detail.LINKEDIN_LOGIN_NOTE,
        onDone = {
            login = false; signedIn = li.isSignedIn(); li.signedInChanged()
            error = if (!signedIn) "ورود به لینکدین دیده نشد؛ دوباره امتحان کنید." else null
        },
        onCancel = { login = false },
    )
    })
}

@Composable
private fun AiStep(container: com.careear.analyzer.AppContainer, onOpenAi: () -> Unit, finish: () -> Unit) {
    val ai by container.aiSettings.config.collectAsStateWithLifecycle()
    val ready = ai.hasKey && ai.consented
    StepLayout({
    Header(Icons.Default.AutoAwesome, "اتصال هوش مصنوعی", "برای سنجش تطابق آگهی با رزومه، پیشنهاد اصلاح رزومه و نوشتن متن پیشنهاد فریلنس. کلید سرویس در صفحهٔ تنظیمات وارد می‌شود.", optional = true, motion = HeroMotion.Twinkle)
    if (ready) Done("هوش مصنوعی متصل است")
    }, {
    if (ready) Actions("پایان", onPrimary = finish)
    else Actions("اتصال هوش مصنوعی", onPrimary = onOpenAi, secondary = "بعداً", onSecondary = finish)
    })
}
