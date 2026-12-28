/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */

package io.github.proify.lyricon.app.compose

import io.github.proify.lyricon.app.compose.LocalGlassBackdrop
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.proify.android.extensions.formatToString
import io.github.proify.lyricon.app.R
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.basic.Text

@Composable
fun RectFInputDialog(
    title: String? = null,
    summary: String? = null,
    show: MutableState<Boolean>,
    initialLeft: Float = 0f,
    initialTop: Float = 0f,
    initialRight: Float = 0f,
    initialBottom: Float = 0f,
    allowNegative: Boolean = true,
    allowDecimal: Boolean = true,
    onConfirm: (left: Float, top: Float, right: Float, bottom: Float) -> Unit = { _, _, _, _ -> },
    maxValue: Double? = 1000.0,
    minValue: Double? = -1000.0,
    selectAllOnFocus: Boolean = true,
) {

    val keyboardController = LocalSoftwareKeyboardController.current

    fun dismiss() {
        keyboardController?.hide()
        if (show.value) show.value = false
    }

    GlassDialog(
        backdrop = LocalGlassBackdrop.current,
        title = title,
        summary = summary,
        show = show.value,
        onDismissRequest = { dismiss() }
    ) {

        val leftText = rememberTextFieldState(initialLeft.toDouble().formatToString())
        val topText = rememberTextFieldState(initialTop.toDouble().formatToString())
        val rightText = rememberTextFieldState(initialRight.toDouble().formatToString())
        val bottomText = rememberTextFieldState(initialBottom.toDouble().formatToString())
        val isValid = remember(maxValue, minValue) {
            derivedStateOf {
                listOf(leftText, topText, rightText, bottomText).all { state ->
                    state.text.toString().toDoubleOrNull()?.let { value ->
                        (minValue == null || value >= minValue) &&
                                (maxValue == null || value <= maxValue)
                    } == true
                }
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberTextField(
                    modifier = Modifier.weight(1f),
                    state = leftText,
                    label = stringResource(R.string.rect_left),
                    allowNegative = allowNegative,
                    allowDecimal = allowDecimal,
                    autoSelectOnFocus = selectAllOnFocus,
                    isError = !isValid.value,
                )

                NumberTextField(
                    modifier = Modifier.weight(1f),
                    state = topText,
                    label = stringResource(R.string.rect_top),
                    allowNegative = allowNegative,
                    allowDecimal = allowDecimal,
                    autoSelectOnFocus = selectAllOnFocus,
                    isError = !isValid.value,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberTextField(
                    modifier = Modifier.weight(1f),
                    state = rightText,
                    label = stringResource(R.string.rect_right),
                    allowNegative = allowNegative,
                    allowDecimal = allowDecimal,
                    autoSelectOnFocus = selectAllOnFocus,
                    isError = !isValid.value,
                )

                NumberTextField(
                    modifier = Modifier.weight(1f),
                    state = bottomText,
                    label = stringResource(R.string.rect_bottom),
                    allowNegative = allowNegative,
                    allowDecimal = allowDecimal,
                    autoSelectOnFocus = selectAllOnFocus,
                    isError = !isValid.value,
                )
            }
        }

        Row(
            modifier = Modifier.padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            GlassDialogButton(
                onClick = { dismiss() },
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.cancel)) }

            Spacer(Modifier.width(20.dp))

            GlassDialogButton(
                onClick = {
                    val left = leftText.text.toString().toFloatOrNull() ?: 0f
                    val top = topText.text.toString().toFloatOrNull() ?: 0f
                    val right = rightText.text.toString().toFloatOrNull() ?: 0f
                    val bottom = bottomText.text.toString().toFloatOrNull() ?: 0f

                    onConfirm(left, top, right, bottom)
                    dismiss()
                },
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Primary,
                enabled = isValid.value,
            ) { Text(stringResource(R.string.action_confirm)) }
        }
    }
}
