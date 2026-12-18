package com.careear.analyzer.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The app's spacing scale, on a 4/8dp grid (Material). Use these instead of loose numbers so the
 * same level of the UI always has the same space:
 * - [xs] between lines of one block (title and its subtitle);
 * - [sm] between chips, buttons and small items;
 * - [md] between rows inside a card, and around an icon;
 * - [lg] inside a card ([cardPadding]), page gutters ([gutter]) and between cards ([cardGap]);
 * - [xl] between groups of cards ([sectionGap]); [xxl] around empty states.
 */
object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    val cardPadding = lg
    val gutter = lg
    val cardGap = lg
    val sectionGap = xl
    /** Room under the last item so a bottom bar or FAB doesn't cover it. */
    val bottomBarClearance = 120.dp
}
