/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */

package io.github.proify.lyricon.app.compose

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTextFieldDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 数字文本输入框。
 *
 * 组件只负责把用户输入过滤为“可编辑的数字文本”，不负责范围校验和业务合法性判断。
 * 例如空字符串、负号、小数点等编辑中间态会保留下来，由外层决定是否允许保存。
 *
 * @param state 输入文本及选区。
 * @param label 输入框标签。
 * @param allowDecimal 是否允许输入小数点。
 * @param allowNegative 是否允许输入负号。
 * @param autoSelectOnFocus 首次获得焦点时是否全选已有内容。
 * @param isError 是否显示错误态边框。
 * @param borderColor 自定义边框颜色；默认根据 [isError] 在主色和错误色之间切换。
 */
@Composable
fun NumberTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    label: String = "",
    allowDecimal: Boolean = false,
    allowNegative: Boolean = true,
    autoSelectOnFocus: Boolean = false,
    isError: Boolean = false,
    borderColor: Color = if (isError) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
) {
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused, autoSelectOnFocus) {
        if (focused && autoSelectOnFocus) state.edit { selection = TextRange(0, length) }
    }
    GlassTextField(
        state = state,
        modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        colors = GlassTextFieldDefaults.textFieldColors(borderColor = borderColor),
        label = label,
        inputTransformation = InputTransformation {
            val raw = asCharSequence().toString()
            val filtered = filterNumericInput(raw, allowDecimal, allowNegative)
            if (filtered != raw) {
                fun offset(index: Int) = filterNumericInput(raw.take(index), allowDecimal, allowNegative).length
                val range = TextRange(offset(selection.start), offset(selection.end))
                replace(0, length, filtered)
                selection = range
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number
        ),
        lineLimits = TextFieldLineLimits.SingleLine,
    )
}

/**
 * 过滤数字输入文本。
 *
 * 规则：只保留数字、可选小数点和可选负号；负号最多保留在开头，小数点最多保留一个。
 */
internal fun filterNumericInput(
    input: String,
    allowDecimal: Boolean,
    allowNegative: Boolean
): String {
    if (input.isEmpty()) return input

    var result = input.filter { char ->
        char.isDigit() ||
                (char == '.' && allowDecimal) ||
                (char == '-' && allowNegative)
    }

    if (allowNegative) {
        val hasLeadingNegative = result.startsWith('-')
        result = result.replace("-", "")
        if (hasLeadingNegative) {
            result = "-$result"
        }
    }

    if (allowDecimal) {
        val firstDot = result.indexOf('.')
        if (firstDot != -1) {
            result = result.take(firstDot + 1) +
                    result.substring(firstDot + 1).replace(".", "")
        }
    }

    return result
}
