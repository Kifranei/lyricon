package io.github.proify.lyricon.app.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.proify.lyricon.app.R
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail

/** Uses the same window breakpoints and expanded navigation as KnSQL's App.kt / Adaptive.kt. */
@Composable
fun shouldShowNavigationRail(): Boolean {
    val windowInfo = LocalWindowInfo.current
    return with(LocalDensity.current) {
        val width = windowInfo.containerSize.width.toDp()
        val height = windowInfo.containerSize.height.toDp()
        val ratio = if (width.value == 0f) 1f else height / width
        width >= 840.dp || (width >= 600.dp && ratio < 1.2f)
    }
}

@Composable
fun MainNavigationRail(
    items: List<MainBottomBarItem>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    backdrop: Backdrop? = null,
) {
    GlassNavigationRail(
        items = items.map { GlassNavigationItem(it.icon, it.label, it.label) },
        selectedIndex = selectedIndex,
        onSelect = onSelected,
        backdrop = backdrop,
        expandContentDescription = stringResource(R.string.expand_navigation),
        collapseContentDescription = stringResource(R.string.collapse_navigation),
    )
}
