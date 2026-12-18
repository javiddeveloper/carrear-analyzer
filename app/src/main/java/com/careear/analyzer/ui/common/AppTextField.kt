package com.careear.analyzer.ui.common

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDirection

/**
 * The app's one text field. Same parameters as [OutlinedTextField], with the house style:
 * - one shape (12dp corners) and quiet borders that turn the brand color while typing;
 * - each text in its own direction: English input runs left to right, Persian right to left;
 * - the label stays visible (never a placeholder alone) and helper or error text sits under the field;
 * - [onSearch] makes it a search field: a search icon at the end and the keyboard's search key,
 *   in place of a separate button next to the field.
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    shape: Shape = MaterialTheme.shapes.medium,
    colors: TextFieldColors = appTextFieldColors(),
    onSearch: (() -> Unit)? = null,
    searchLabel: String = "جستجو",
) {
    val style = if (textStyle.textDirection == TextDirection.Unspecified) textStyle.copy(textDirection = TextDirection.Content) else textStyle
    val canSearch = onSearch != null && value.isNotBlank() && enabled
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        placeholder = placeholder,
        supportingText = supportingText,
        isError = isError,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        textStyle = style,
        keyboardOptions = if (onSearch != null) keyboardOptions.copy(imeAction = ImeAction.Search) else keyboardOptions,
        keyboardActions = if (onSearch != null) KeyboardActions(onSearch = { if (canSearch) onSearch() }) else keyboardActions,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon ?: onSearch?.let {
            {
                IconButton(onClick = it, enabled = canSearch) {
                    Icon(Icons.Outlined.Search, contentDescription = searchLabel,
                        tint = if (canSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
                }
            }
        },
        enabled = enabled,
        readOnly = readOnly,
        visualTransformation = visualTransformation,
        shape = shape,
        colors = colors,
    )
}

@Composable
fun appTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)
