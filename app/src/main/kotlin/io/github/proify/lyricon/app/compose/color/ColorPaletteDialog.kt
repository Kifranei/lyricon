/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */

@file:Suppress("AssignedValueIsNeverRead")

package io.github.proify.lyricon.app.compose.color

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import top.yukonga.miuix.kmp.basic.Icon
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.proify.lyricon.app.R
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ColorPalette
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.icon.symbol.Delete
import io.github.proify.lyricon.app.compose.LocalGlassBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

private val ITEM_SPACING = 16.dp

@Composable
fun ColorPaletteDialog(
    title: String,
    show: MutableState<Boolean>,
    initialColor: Color = Color.Red,
    onDelete: () -> Unit,
    onConfirm: (Color) -> Unit,
    content: @Composable () -> Unit = {}
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    fun dismiss() {
        show.value = false
        keyboardController?.hide()
    }

    GlassBottomSheet(
        backdrop = LocalGlassBackdrop.current,
        show = show.value,
        modifier = Modifier,
        title = title,
        endAction = {
            GlassIconButton(onClick = {
                onDelete()
                dismiss()
            }) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                    tint = LocalContentColor.current,
                    contentDescription = "Delete"
                )
            }
        },
        onDismissRequest = { dismiss() },
        content = {
            var selectedColor by remember(initialColor) { mutableStateOf(initialColor) }
            val hexInput = rememberTextFieldState(selectedColor.toHexString())
            LaunchedEffect(hexInput.text) {
                val parsed = runCatching { hexInput.text.toString().parseHexColor() }.getOrNull()
                if (parsed != null && parsed.toArgb() != selectedColor.toArgb()) selectedColor = parsed
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .overScrollVertical()
            ) {
                item("color_picker_content") {
                    ColorPalette(
                        color = selectedColor,
                        onColorChanged = {
                            selectedColor = it
                            hexInput.setTextAndPlaceCursorAtEnd(it.toHexString())
                        }
                    )

                    Spacer(Modifier.height(ITEM_SPACING))

                    HexInputRow(hexInput)

                    content()
                    Spacer(Modifier.height(ITEM_SPACING))

                    DialogButtonRow(
                        onCancel = { dismiss() },
                        onConfirm = {
                            onConfirm(selectedColor)
                            dismiss()
                        }
                    )

                    Spacer(Modifier.height(ITEM_SPACING))
                }
            }
        })
}

@Composable
internal fun HexInputRow(hexInput: TextFieldState) {
    val clipboard = LocalClipboard.current
    val hapticFeedback = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassTextField(
            modifier = Modifier.weight(1f),
            state = hexInput,
            label = stringResource(id = R.string.hint_custom_color),
            lineLimits = TextFieldLineLimits.SingleLine
        )

        Spacer(modifier = Modifier.width(10.dp))

        GlassIconButton(
            fill = MiuixTheme.colorScheme.secondaryVariant,
            onClick = {
                scope.launch { clipboard.copyText(hexInput.text.toString()) }
                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_copy),
                tint = LocalContentColor.current,
                contentDescription = stringResource(R.string.copy)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        GlassIconButton(
            fill = MiuixTheme.colorScheme.secondaryVariant,
            onClick = {
                scope.launch { clipboard.pasteText()?.let { hexInput.setTextAndPlaceCursorAtEnd(it) } }
                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_paste),
                tint = LocalContentColor.current,
                contentDescription = stringResource(R.string.paste)
            )
        }
    }
}

@Composable
private fun DialogButtonRow(
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.SpaceBetween) {
        GlassDialogButton(
            onClick = onCancel,
            modifier = Modifier.weight(1f)
        ) { Text(stringResource(R.string.cancel)) }
        Spacer(Modifier.width(ITEM_SPACING))
        GlassDialogButton(
            onClick = onConfirm,
            modifier = Modifier.weight(1f),
            role = GlassDialogButtonRole.Primary
        ) { Text(stringResource(R.string.action_confirm)) }
    }
}

private suspend fun Clipboard.copyText(text: String) {
    setClipEntry(ClipEntry(ClipData.newPlainText("color", text)))
}

private suspend fun Clipboard.pasteText(): String? {
    return getClipEntry()?.clipData?.getItemAt(0)?.text?.toString()
}

internal fun Color.toHexString(): String =
    String.format("#%08X", toArgb())

internal fun String.parseHexColor(): Color {
    var hex = removePrefix("#")
    if (hex.length == 6) hex = "FF$hex"
    require(hex.length == 8) { "Invalid color format: $this" }
    return Color(hex.toULong(16).toLong())
}