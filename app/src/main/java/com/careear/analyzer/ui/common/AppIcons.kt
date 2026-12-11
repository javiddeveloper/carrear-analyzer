package com.careear.analyzer.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Icons the core Material icon set doesn't have. */
object AppIcons {
    /** Three bars, for analyses. */
    val Analytics: ImageVector by lazy {
        ImageVector.Builder("Analytics", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(5f, 13f); lineTo(8f, 13f); lineTo(8f, 20f); lineTo(5f, 20f); close()
                moveTo(10.5f, 4f); lineTo(13.5f, 4f); lineTo(13.5f, 20f); lineTo(10.5f, 20f); close()
                moveTo(16f, 9f); lineTo(19f, 9f); lineTo(19f, 20f); lineTo(16f, 20f); close()
            }
        }.build()
    }

    /** A page with lines, for the résumé. */
    val Resume: ImageVector by lazy {
        ImageVector.Builder("Resume", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 2f); lineTo(14f, 2f); lineTo(20f, 8f); lineTo(20f, 22f); lineTo(4f, 22f); lineTo(4f, 2f); close()
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(7f, 11f); lineTo(17f, 11f); lineTo(17f, 12.5f); lineTo(7f, 12.5f); close()
                moveTo(7f, 14.5f); lineTo(17f, 14.5f); lineTo(17f, 16f); lineTo(7f, 16f); close()
                moveTo(7f, 18f); lineTo(13f, 18f); lineTo(13f, 19.5f); lineTo(7f, 19.5f); close()
            }
        }.build()
    }
}
