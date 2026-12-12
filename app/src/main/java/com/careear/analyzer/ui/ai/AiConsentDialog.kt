package com.careear.analyzer.ui.ai

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** Asked once, before the first résumé or ad is sent to the AI service. */
@Composable
fun AiConsentDialog(host: String, onAgree: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("ارسال به سرویس هوش مصنوعی") },
    text = {
        Text(
            "برای ساختن پروفایل و تحلیل، متن رزومهٔ شما، متن آگهی و تجربه‌های کارکنان به $host فرستاده می‌شود " +
                "و طبق سیاست‌های همان سرویس پردازش می‌شود. شماره تلفن و ایمیل در پروفایل نگه داشته نمی‌شوند، " +
                "ولی متن کامل رزومه برای ساختن پروفایل فرستاده می‌شود.",
        )
    },
    confirmButton = { TextButton(onClick = onAgree) { Text("موافقم", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
)
