/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */

package io.github.proify.lyricon.app.compose.color

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import top.yukonga.miuix.kmp.basic.Icon
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.proify.lyricon.app.R
import io.github.proify.lyricon.app.compose.icon.MinusCircle
import top.yukonga.miuix.kmp.basic.ColorPalette
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.Delete
import io.github.proify.lyricon.app.compose.LocalGlassBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

private val ITEM_SPACING = 16.dp
private val DEFAULT_NEW_COLOR = Color.Black

@Composable
fun MultiColorEditPaletteDialog(
    title: String,
    show: MutableState<Boolean>,
    initialColor: List<Color> = listOf(DEFAULT_NEW_COLOR),
    onDelete: () -> Unit,
    onConfirm: (List<Color>) -> Unit,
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
                    contentDescription = "Delete all"
                )
            }
        },
        onDismissRequest = { dismiss() },
        content = {
            val hapticFeedback = LocalHapticFeedback.current
            val editColors = remember { initialColor.ifEmpty { listOf(DEFAULT_NEW_COLOR) }.toMutableStateList() }
            var selectedIndex by remember { mutableIntStateOf(0) }
            val selectedColor = editColors[selectedIndex]

            val hexInput = rememberTextFieldState(selectedColor.toHexString())
            LaunchedEffect(hexInput.text) {
                val parsed = runCatching { hexInput.text.toString().parseHexColor() }.getOrNull()
                if (parsed != null && parsed.toArgb() != selectedColor.toArgb()) editColors[selectedIndex] = parsed
            }

            fun addColor() {
                editColors.add(DEFAULT_NEW_COLOR)
                selectedIndex = editColors.lastIndex
                hexInput.setTextAndPlaceCursorAtEnd(DEFAULT_NEW_COLOR.toHexString())
            }

            fun deleteCurrentColor() {
                if (editColors.size <= 1) {
                    editColors[0] = DEFAULT_NEW_COLOR
                    selectedIndex = 0
                    hexInput.setTextAndPlaceCursorAtEnd(DEFAULT_NEW_COLOR.toHexString())
                } else {
                    editColors.removeAt(selectedIndex)
                    selectedIndex = selectedIndex.coerceAtMost(editColors.lastIndex)
                    hexInput.setTextAndPlaceCursorAtEnd(editColors[selectedIndex].toHexString())
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .overScrollVertical()
            ) {
                item("color_selector_row") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(editColors.size, key = { it }) { index ->
                                ColorSwatch(
                                    color = editColors[index],
                                    isSelected = index == selectedIndex,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            selectedIndex = index
                                            hexInput.setTextAndPlaceCursorAtEnd(editColors[index].toHexString())
                                        }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))
                        GlassIconButton(
                            onClick = {
                                deleteCurrentColor()
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            },
                            fill = MiuixTheme.colorScheme.secondaryVariant
                        ) {
                            Icon(
                                imageVector = MiuixIcons.MinusCircle,
                                tint = LocalContentColor.current,
                                contentDescription = stringResource(R.string.action_delete_current_color)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))

                        GlassIconButton(
                            onClick = {
                                addColor()
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)

                            },
                            fill = MiuixTheme.colorScheme.secondaryVariant
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.AddCircle),
                                tint = LocalContentColor.current,
                                contentDescription = stringResource(R.string.action_add_color)
                            )
                        }
                    }

                    Spacer(Modifier.height(ITEM_SPACING))
                }

                item("color_picker") {
                    ColorPalette(
                        color = selectedColor,
                        onColorChanged = { newColor ->
                            editColors[selectedIndex] = newColor
                            hexInput.setTextAndPlaceCursorAtEnd(newColor.toHexString())
                        }
                    )
                    Spacer(Modifier.height(ITEM_SPACING))
                }

                item("hex_input") {
                    HexInputRow(hexInput)

                    Spacer(Modifier.height(ITEM_SPACING))
                }

                item("custom_content") {
                    content()
                }

                item("confirm_buttons") {
                    DialogButtonRow(
                        onCancel = { dismiss() },
                        onConfirm = {
                            onConfirm(editColors.toList())
                            dismiss()
                        }
                    )

                    Spacer(Modifier.height(ITEM_SPACING))
                }
            }
        })
}

@Composable
private fun ColorSwatch(
    color: Color,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(color)
            .border(if (isSelected) 2.dp else 0.dp, Color.Black, CircleShape)
    ) {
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
