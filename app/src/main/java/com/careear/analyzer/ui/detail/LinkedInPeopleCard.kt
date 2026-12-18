package com.careear.analyzer.ui.detail

import com.careear.analyzer.ui.theme.Space
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.linkedin.LinkedInCompany
import com.careear.analyzer.data.linkedin.LinkedInLoginRequired
import com.careear.analyzer.data.linkedin.LinkedInPerson
import com.careear.analyzer.data.linkedin.LinkedInSession
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.common.CompanyLogo
import com.careear.analyzer.ui.common.SectionHeader
import com.careear.analyzer.ui.common.VerificationOverlay
import kotlinx.coroutines.launch

/** Text for LinkedIn's in-app sign-in. */
const val LINKEDIN_LOGIN_NOTE =
    "برای دیدن افراد شرکت‌ها و پست‌های استخدام، یک بار در صفحهٔ خود لینکدین وارد شوید و «وارد شدم» را بزنید. " +
        "ورود با گوگل این‌جا کار نمی‌کند؛ با ایمیل و رمز وارد شوید. رمز فقط به لینکدین می‌رود و اپ آن را نمی‌خواند."

/**
 * Finds the company's LinkedIn page when it wasn't found by itself (or was wrong): the user signs
 * in, searches by name and picks it. People, hiring trend and the company's pages are then in the
 * ad's «لینکدین» tab.
 */
@Composable
fun LinkedInPeopleCard(companyName: String?, website: String?, companyPage: String?) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val li = c.linkedIn
    val scope = rememberCoroutineScope()
    val key = companyName.orEmpty()
    val changes by li.changes.collectAsStateWithLifecycle()
    var signedIn by remember { mutableStateOf(li.isSignedIn()) }
    var login by remember { mutableStateOf(false) }
    val company = remember(key, changes) { li.chosenCompany(key) ?: companyPage?.takeIf { !li.isManual(key) }?.let { LinkedInCompany(companyName ?: "", it.trimEnd('/') + "/") } }
    var query by remember(key) { mutableStateOf(LinkedInSession.guessQuery(companyName, website)) }
    val found = remember(key) { mutableStateListOf<LinkedInCompany>() }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var link by remember(key) { mutableStateOf("") }
    val pasted = LinkedInSession.companyUrl(link)

    fun work(block: suspend () -> Unit) {
        busy = true; error = null
        running = scope.launch {
            try { block() } catch (e: LinkedInLoginRequired) { signedIn = false; error = e.message } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = e.message ?: "خواندن لینکدین ناموفق بود" }
            busy = false
        }
    }

    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            SectionHeader("این شرکت در لینکدین")
            when {
                company != null -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                        CompanyLogo(company.logo, company.name, size = 36.dp)
                        Text(company.name.ifBlank { company.url.substringAfter("/company/").trimEnd('/') }, style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content), modifier = Modifier.weight(1f))
                        TextButton(onClick = { li.choose(key, null); li.forget(key) }) { Text("تغییر") }
                    }
                    Text("هم‌پوزیشن‌ها، منابع انسانی، روند استخدام و اطلاعات شرکت در تب «لینکدین» بالای صفحه است.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                !signedIn -> {
                    Text("برای پیدا کردن هم‌پوزیشن‌ها و منابع انسانی این شرکت، یک بار داخل اپ وارد لینکدین شوید.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { login = true }) { Text("ورود به لینکدین") }
                }
                else -> {
                    Text("صفحهٔ لینکدین این شرکت خودکار پیدا نشد؛ با نام انگلیسی‌اش بگردید و انتخابش کنید، یا لینک صفحه‌اش را پایین بگذارید.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    com.careear.analyzer.ui.common.AppTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        label = { Text("نام شرکت در لینکدین") }, modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        onSearch = { work { found.clear(); found += li.findCompanies(query); if (found.isEmpty()) error = "شرکتی با این نام پیدا نشد." } },
                        searchLabel = "پیدا کردن شرکت",
                    )
                    found.forEachIndexed { i, co ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            Modifier.fillMaxWidth().clickable { li.choose(key, co); found.clear() }.padding(vertical = Space.sm),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md),
                        ) {
                            CompanyLogo(co.logo, co.name, size = 40.dp)
                            Column(Modifier.weight(1f)) {
                                Text(co.name, style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content))
                                listOfNotNull(co.industry, co.followers).joinToString(" · ").takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Content), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
            if (company == null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                com.careear.analyzer.ui.common.AppTextField(
                    value = link, onValueChange = { link = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text("لینک صفحهٔ شرکت در لینکدین") },
                    placeholder = { Text("linkedin.com/company/…") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri),
                    isError = link.isNotBlank() && pasted == null,
                    supportingText = { Text(if (link.isNotBlank() && pasted == null) "این لینک صفحهٔ شرکت نیست؛ لینکی مثل linkedin.com/company/voize-ai بگذارید." else "از صفحهٔ شرکت در لینکدین کپی کنید.") },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                )
                Button(enabled = pasted != null, onClick = {
                    pasted?.let { u -> li.choose(key, LinkedInCompany(companyName.orEmpty().ifBlank { u.substringAfter("/company/").trimEnd('/') }, u)); link = "" }
                }) { Text("استفاده از این صفحه") }
            }
            if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("در حال خواندن لینکدین…", style = MaterialTheme.typography.bodySmall)
            }
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
    }

    if (login) com.careear.analyzer.ui.profile.TrackingLoginDialog(
        site = JobSites.LINKEDIN, title = "ورود به لینکدین", note = LINKEDIN_LOGIN_NOTE,
        onDone = { login = false; signedIn = li.isSignedIn(); li.signedInChanged(); error = if (!signedIn) "ورود به لینکدین دیده نشد؛ دوباره امتحان کنید." else null },
        onCancel = { login = false },
    )
    com.careear.analyzer.ui.linkedin.LinkedInVerification(busy) { running?.cancel(); busy = false }
}
