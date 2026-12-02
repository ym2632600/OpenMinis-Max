package com.openminis.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Clearance a screen's first scrolled item must leave for the floating glass bar. 0.dp outside
 * glass mode, so adding `Spacer(Modifier.height(LocalGlassTopInset.current))` never changes the
 * default theme. The content runs under the bar (not padded below it) so the glass has something
 * behind it; padding the container instead clips the content at the bar edge.
 */
val LocalGlassTopInset = compositionLocalOf { 0.dp }

/**
 * Drop-in for [Scaffold] on screens that build their own top bar. Glass off: exactly [Scaffold].
 * Glass on: the bar floats as the same capsule as home, chat and settings, and the content fills
 * the screen under it, with [LocalGlassTopInset] set to the bar height.
 */
@Composable
fun GlassScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.background,
    content: @Composable (PaddingValues) -> Unit,
) {
    val backdrop = LocalGlassBackdrop.current
    if (backdrop == null) {
        Scaffold(
            modifier = modifier,
            topBar = topBar,
            snackbarHost = snackbarHost,
            floatingActionButton = floatingActionButton,
            containerColor = containerColor,
            content = content,
        )
        return
    }
    val density = LocalDensity.current
    var barHeight by remember { mutableIntStateOf(0) }
    val barDp = with(density) { barHeight.toDp() }
    val barStyle = glassBarStyle(containerColor = MaterialTheme.colorScheme.background)
    val bottomInset = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(modifier = Modifier.fillMaxSize().glassBackdrop()) {
            CompositionLocalProvider(LocalGlassTopInset provides barDp) {
                content(PaddingValues(bottom = bottomInset))
            }
        }
        CompositionLocalProvider(LocalGlassPill provides true) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .onGloballyPositioned { barHeight = it.size.height }
                    .glassPillFrame()
                    .glassBar(barStyle),
            ) { topBar() }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = bottomInset + 16.dp),
        ) { floatingActionButton() }
        Box(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset)) { snackbarHost() }
    }
}

/**
 * Drop-in for [TopAppBar]. Glass off: exactly [TopAppBar]. Glass on: transparent container and no
 * window insets, because the capsule frame already sits below the status bar and is the surface.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    colors: TopAppBarColors? = null,
) {
    if (LocalGlassBackdrop.current == null) {
        TopAppBar(
            title = title,
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            colors = colors ?: TopAppBarDefaults.topAppBarColors(),
        )
    } else {
        TopAppBar(
            title = title,
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )
    }
}
