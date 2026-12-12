package com.careear.analyzer.ui.resume

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.resume.PickedResume
import com.careear.analyzer.data.resume.ResumeStore
import com.careear.analyzer.ui.common.AppIcons
import kotlinx.coroutines.launch

/** The résumé an AI task for [job] uses right now (picked for the ad, or the category's main one). */
@Composable
fun rememberPickedResume(job: JobPosting): PickedResume? {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val library by c.resumeStore.library.collectAsStateWithLifecycle()
    return ResumeStore.pick(library, ProfileCategory.forSite(job.siteId), "${job.siteId}:${job.id}")
}

/**
 * «رزومه: …» above an AI result: which résumé is used for this ad, and a menu to use another
 * one for this ad only (or go back to the automatic choice).
 */
@Composable
fun ResumePickerChip(job: JobPosting, modifier: Modifier = Modifier) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val library by c.resumeStore.library.collectAsStateWithLifecycle()
    val category = ProfileCategory.forSite(job.siteId)
    val key = "${job.siteId}:${job.id}"
    val picked = ResumeStore.pick(library, category, key) ?: return
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        AssistChip(
            onClick = { open = true },
            label = {
                Text(
                    "رزومه: ${picked.resume.displayTitle}" + if (!picked.exact) " (${picked.resume.category.label})" else "",
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = { Icon(AppIcons.Resume, null, Modifier.size(AssistChipDefaults.IconSize)) },
            trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, "عوض کردن رزومه", Modifier.size(AssistChipDefaults.IconSize)) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("خودکار: رزومهٔ اصلی ${category.label}") },
                leadingIcon = { if (!picked.chosenForAd) Icon(Icons.Outlined.Check, null) },
                onClick = { open = false; scope.launch { c.resumeStore.choose(key, null) } },
            )
            HorizontalDivider()
            // This ad's category first.
            library.items.sortedBy { it.category != category }.forEach { r ->
                DropdownMenuItem(
                    text = {
                        Text(
                            r.displayTitle + "  ·  " + r.category.label + if (r.profile == null) "  ·  بی‌پروفایل" else "",
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (r.category == category) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    leadingIcon = { if (picked.chosenForAd && picked.resume.id == r.id) Icon(Icons.Outlined.Check, null) },
                    onClick = { open = false; scope.launch { c.resumeStore.choose(key, r.id) } },
                )
            }
        }
    }
}
