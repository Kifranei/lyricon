package io.github.proify.lyricon.app.compose

import androidx.compose.foundation.shape.CornerSize
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyles
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem

data class MainBottomBarItem(
    val label: String,
    val icon: ImageVector,
)

@Composable
fun MainBottomBar(
    items: List<MainBottomBarItem>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFloating = LocalFloatingBottomBarEnabled.current
    val liquid = isFloating && LocalFloatingBottomBarStyle.current == BarStylePrefs.STYLE_IOS
    GlassNavigationBar(
        items = items.map { GlassNavigationItem(it.icon, it.label, it.label) },
        selectedIndex = selectedIndex,
        onSelect = onSelected,
        backdrop = LocalBottomBarBackdrop.current,
        modifier = if (isFloating) modifier.padding(horizontal = 16.dp) else modifier,
        style = if (liquid) GlassStyles.BionicMediumNormalMotion else GlassDefaults.Style,
        shape = if (isFloating) {
            GlassShape(CornerSize(50), CornerSize(50), CornerSize(50), CornerSize(50))
        } else GlassShape(0.dp),
        shadow = if (isFloating) GlassShadows.Float else null,
        stroke = if (isFloating) GlassNavigationBarDefaults.stroke() else null,
    )
}
