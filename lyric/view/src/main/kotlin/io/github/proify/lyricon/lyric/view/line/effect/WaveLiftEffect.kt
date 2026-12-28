/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */

package io.github.proify.lyricon.lyric.view.line.effect

import io.github.proify.lyricon.lyric.view.WordMotion

/** 用实际高亮边界驱动上浮。背景和高亮两次绘制共用相位，暂停或回拖不积累动画状态。 */
internal class WaveLiftEffect(var motion: WordMotion = WordMotion()) : LyricUnitEffect {
    override val name: String = "wave_lift"

    override fun apply(unit: DrawUnit, param: EffectParam, out: UnitTransform) {
        val edge = param.highlightWidth
        if (edge <= unit.x0 || unit.x1 <= unit.x0) return

        val lift = if (unit.isCjk) motion.cjkLiftFactor else motion.latinLiftFactor
        val scale = param.textSize * param.strength
        if (edge >= unit.x1) {
            out.dy -= scale * lift
            return
        }

        val progress = (edge - unit.x0) / (unit.x1 - unit.x0)
        val t = (progress / motion.riseFraction.coerceIn(0.3f, 1f)).coerceAtMost(1f)
        val rise = t * t * (3f - 2f * t)
        // 波峰的两端位移和速度都为零，跨字交接时不突跳。波浪系数以字号百分比表示。
        val envelope = 4f * progress * (1f - progress)
        val wave = if (unit.isCjk) motion.cjkWaveFactor else motion.latinWaveFactor
        out.dy -= scale * (lift * rise + wave * 0.01f * motion.waveStrength * envelope * envelope)
    }
}
