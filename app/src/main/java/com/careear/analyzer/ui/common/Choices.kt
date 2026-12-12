package com.careear.analyzer.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.shelf.JobShelf

/** The app's store of saved and hidden ads, filters and remembered choices. */
@Composable
fun rememberShelf(): JobShelf {
    val context = LocalContext.current
    return remember { (context.applicationContext as CareearApp).container.shelf }
}

/**
 * A choice that is still there after the app is closed and opened again, such as a list's sort
 * order or a screen's open tab, stored under [name].
 */
@Composable
inline fun <reified E : Enum<E>> rememberChoice(name: String, default: E): MutableState<E> {
    val shelf = rememberShelf()
    return remember(name) {
        val first = shelf.choice(name)?.let { v -> enumValues<E>().firstOrNull { it.name == v } } ?: default
        val inner = mutableStateOf(first)
        object : MutableState<E> by inner {
            override var value: E
                get() = inner.value
                set(v) { inner.value = v; shelf.setChoice(name, v.name) }
        }
    }
}

/** Same as [rememberChoice] for a tab index. */
@Composable
fun rememberTabChoice(name: String): MutableState<Int> {
    val shelf = rememberShelf()
    return remember(name) {
        val inner = mutableStateOf(shelf.choice(name)?.toIntOrNull() ?: 0)
        object : MutableState<Int> by inner {
            override var value: Int
                get() = inner.value
                set(v) { inner.value = v; shelf.setChoice(name, v.toString()) }
        }
    }
}
