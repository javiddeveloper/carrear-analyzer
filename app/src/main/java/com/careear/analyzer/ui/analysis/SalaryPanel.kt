package com.careear.analyzer.ui.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.model.SavedAnalysis
import com.careear.analyzer.data.salary.JobvisionSalaryClient
import com.careear.analyzer.data.salary.SalaryBenchmark
import com.careear.analyzer.data.salary.SalaryPosition
import com.careear.analyzer.data.salary.SeniorityFilter
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.common.AppTextField
import com.careear.analyzer.ui.theme.Space
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Prominent suggested-salary card shown near the top of the analysis summary.
 * Shows a real numeric monthly range (from a JobVision current-year sync, manual entry, AI range,
 * or the ad itself) and lets the user open a bottom sheet to pick/sync a position or enter a range.
 */
@Composable
fun SalaryAdvicePanel(saved: SavedAnalysis) {
    val context = LocalContext.current
    val container = (context.applicationContext as CareearApp).container
    val byKey by container.salaryBenchmarks.byKey.collectAsStateWithLifecycle()
    val byRole by container.salaryBenchmarks.byRole.collectAsStateWithLifecycle()
    val benchmark = remember(byKey, byRole, saved.key, saved.targetRole) {
        container.salaryBenchmarks.resolve(saved.key, saved.targetRole)
    }
    val adSalary = remember(saved.job.details) {
        saved.job.details.firstNotNullOfOrNull { PersianText.salaryMillions(it) }
    }
    val aiRange = saved.analysis.salaryRange?.takeIf { it.valid }
    var showSheet by remember { mutableStateOf(false) }

    val displayMin: Int?
    val displayMax: Int?
    val sourceLine: String?
    when {
        benchmark != null -> {
            displayMin = benchmark.suggestedMin
            displayMax = benchmark.suggestedMax
            sourceLine = benchmarkSummary(benchmark)
        }
        aiRange != null -> {
            displayMin = aiRange.minMillion
            displayMax = aiRange.maxMillion
            sourceLine = buildString {
                if (aiRange.source.isNotBlank()) append(aiRange.source)
                aiRange.marketMedian?.takeIf { it > 0 }?.let {
                    if (isNotEmpty()) append(" · ")
                    append("میانهٔ بازار: ${faNum(it)} میلیون")
                }
            }.ifBlank { null }
        }
        adSalary != null -> {
            displayMin = adSalary.first.roundToInt()
            displayMax = adSalary.second.roundToInt()
            sourceLine = "بر اساس عدد ثبت‌شده در خود آگهی"
        }
        else -> {
            displayMin = null
            displayMax = null
            sourceLine = null
        }
    }

    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                Text(
                    "حقوق پیشنهادی شما",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (displayMin != null) {
                    TextButton(
                        onClick = { showSheet = true },
                        modifier = Modifier.heightIn(min = 40.dp),
                    ) {
                        Icon(Icons.Outlined.Sync, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(Space.xs))
                        Text("تغییر / سینک", maxLines = 1)
                    }
                }
            }

            if (displayMin != null && displayMax != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        Modifier.padding(horizontal = Space.md, vertical = Space.sm),
                        verticalArrangement = Arrangement.spacedBy(Space.xs),
                    ) {
                        val rangeText = if (displayMin == displayMax) {
                            "${faNum(displayMin)} میلیون تومان / ماه"
                        } else {
                            "${faNum(displayMin)} تا ${faNum(displayMax)} میلیون تومان / ماه"
                        }
                        Text(
                            rangeText,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        sourceLine?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                Text(
                    "عدد مشخصی برای حقوق این پوزیشن ثبت نشده است. پوزیشن را از لیست جاب‌ویژن انتخاب کنید تا حقوق سال ${faNum(PersianText.currentSolarYear())} سینک شود، یا بازهٔ دلخواه‌تان را دستی وارد کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { showSheet = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Sync, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(Space.sm))
                    Text("انتخاب پوزیشن و سینک از جاب‌ویژن", maxLines = 1)
                }
            }

            if (saved.analysis.salaryAdvice.isNotBlank()) {
                Text(
                    saved.analysis.salaryAdvice,
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                )
            }
        }
    }

    if (showSheet) {
        SalaryPickerSheet(
            saved = saved,
            current = benchmark,
            onDismiss = { showSheet = false },
        )
    }
}

private fun benchmarkSummary(b: SalaryBenchmark): String = if (b.isManual) {
    "بازهٔ دستی شما برای «${b.positionTitle}» (${faNum(b.year)})"
} else {
    val sen = b.seniority.takeIf { it.isNotBlank() && it != SeniorityFilter.All.label }?.let { " · $it" } ?: ""
    "جاب‌ویژن ${faNum(b.year)} · ${b.positionTitle}$sen · میانه ${faNum(b.medianMillion)} م (از ${faNum(b.sampleCount)} آگهی، کل بازه ${faNum(b.minMillion)} تا ${faNum(b.maxMillion)} م)"
}

private fun faNum(n: Int): String = PersianText.toPersianDigits(n.toString())

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SalaryPickerSheet(
    saved: SavedAnalysis,
    current: SalaryBenchmark?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val container = (context.applicationContext as CareearApp).container
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var manualMode by remember { mutableStateOf(current?.isManual == true) }
    var positions by remember { mutableStateOf(JobvisionSalaryClient.FALLBACK_POSITIONS) }
    var loadingPositions by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<SalaryPosition?>(null) }
    var seniority by remember {
        mutableStateOf(JobvisionSalaryClient.detectSeniority("${saved.job.title} ${saved.targetRole}"))
    }
    var syncing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // Manual inputs
    var minInput by remember { mutableStateOf(current?.minMillion?.toString().orEmpty()) }
    var maxInput by remember { mutableStateOf(current?.maxMillion?.toString().orEmpty()) }
    var labelInput by remember { mutableStateOf(current?.positionTitle ?: saved.targetRole.ifBlank { saved.job.title }) }

    LaunchedEffect(Unit) {
        val loaded = runCatching { container.jobvisionSalary.positions() }.getOrDefault(JobvisionSalaryClient.FALLBACK_POSITIONS)
        positions = loaded
        if (selected == null) {
            selected = JobvisionSalaryClient.matchPosition(loaded, saved.job.title, saved.targetRole)
        }
        loadingPositions = false
    }

    val filtered = remember(positions, query) {
        if (query.isBlank()) positions else positions.filter { it.matchesQuery(query) }
    }

    fun syncSelected() {
        val pos = selected ?: return
        syncing = true
        error = null
        scope.launch {
            try {
                val res = container.jobvisionSalary.fetchBenchmark(pos, seniority)
                if (res != null) {
                    container.salaryBenchmarks.save(saved.key, saved.targetRole, res)
                    onDismiss()
                } else {
                    error = "در آگهی‌های فعلی جاب‌ویژن برای «${pos.displayTitle}» عدد حقوق ثبت نشده بود. می‌توانید بازه را دستی وارد کنید."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "خطا در ارتباط با جاب‌ویژن: ${e.message ?: "دوباره امتحان کنید"}"
            } finally {
                syncing = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.lg)
                .padding(bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Text(
                "مرجع حقوق سال ${faNum(PersianText.currentSolarYear())}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                FilterChip(
                    selected = !manualMode,
                    onClick = { manualMode = false; error = null },
                    label = { Text("سینک از جاب‌ویژن") },
                    leadingIcon = { Icon(Icons.Outlined.Sync, null, Modifier.size(16.dp)) },
                )
                FilterChip(
                    selected = manualMode,
                    onClick = { manualMode = true; error = null },
                    label = { Text("وارد کردن دستی") },
                    leadingIcon = { Icon(Icons.Outlined.Edit, null, Modifier.size(16.dp)) },
                )
            }

            if (!manualMode) {
                AppTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("جستجوی پوزیشن (مثلاً Android، Java، حسابدار...)") },
                )

                Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text("سطح ارشدیت", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        SeniorityFilter.entries.forEach { sf ->
                            FilterChip(
                                selected = seniority == sf,
                                onClick = { seniority = sf },
                                label = { Text(sf.label, maxLines = 1) },
                            )
                        }
                    }
                }

                if (loadingPositions) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("در حال خواندن لیست پوزیشن‌های جاب‌ویژن…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    items(filtered, key = { it.id }) { pos ->
                        val isSelected = selected?.id == pos.id
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                                .clickable { selected = pos; error = null }
                                .padding(horizontal = Space.md, vertical = Space.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.sm),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    pos.displayTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (pos.titleEn.isNotBlank() && pos.titleEn != pos.displayTitle) {
                                    Text(
                                        pos.titleEn,
                                        style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                "پوزیشنی با این عنوان در لیست جاب‌ویژن پیدا نشد. می‌توانید از تب «وارد کردن دستی» بازه را ثبت کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(Space.sm),
                            )
                        }
                    }
                }

                error?.let { msg ->
                    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = { manualMode = true; error = null }) {
                            Text("وارد کردن دستی بازه")
                        }
                    }
                }

                Button(
                    enabled = selected != null && !syncing,
                    onClick = ::syncSelected,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    if (syncing) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(Space.sm))
                        Text("در حال سینک از جاب‌ویژن…")
                    } else {
                        Icon(Icons.Outlined.Sync, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(Space.sm))
                        Text(
                            selected?.let { "سینک حقوق «${it.displayTitle}»" } ?: "یک پوزیشن انتخاب کنید",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Text(
                    "بازهٔ حقوق ماهانه مورد نظرتان را به میلیون تومان وارد کنید تا در بالای تحلیل نمایش داده شود و در تحلیل‌های بعدی هم لحاظ شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AppTextField(
                    value = labelInput,
                    onValueChange = { labelInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("عنوان پوزیشن") },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    AppTextField(
                        value = minInput,
                        onValueChange = { minInput = it.filter { ch -> ch.isDigit() || ch in '۰'..'۹' }.take(4) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("حداقل (میلیون)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    AppTextField(
                        value = maxInput,
                        onValueChange = { maxInput = it.filter { ch -> ch.isDigit() || ch in '۰'..'۹' }.take(4) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("حداکثر (میلیون)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                val minVal = PersianText.toLatinDigits(minInput).toIntOrNull()
                val maxVal = PersianText.toLatinDigits(maxInput).toIntOrNull() ?: minVal
                val valid = minVal != null && maxVal != null && minVal in 1..2000 && maxVal in 1..2000
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Button(
                    enabled = valid,
                    onClick = {
                        if (minVal != null && maxVal != null) {
                            container.salaryBenchmarks.saveManual(saved.key, saved.targetRole, minVal, maxVal, labelInput.trim())
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("ذخیرهٔ بازهٔ دستی")
                }
            }

            Spacer(Modifier.height(Space.xs))
        }
    }
}
