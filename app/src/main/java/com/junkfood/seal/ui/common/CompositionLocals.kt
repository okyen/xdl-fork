package com.junkfood.seal.ui.common

import android.os.Build
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.theme.DEFAULT_SEED_COLOR
import com.junkfood.seal.ui.theme.FixedColorRoles
import com.junkfood.seal.util.DarkThemePreference
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.paletteStyles
import com.kyant.monet.LocalTonalPalettes
import com.kyant.monet.PaletteStyle
import com.kyant.monet.TonalPalettes.Companion.toTonalPalettes

val LocalDarkTheme = compositionLocalOf { DarkThemePreference() }
val LocalSeedColor = compositionLocalOf { DEFAULT_SEED_COLOR }
val LocalWindowWidthState = staticCompositionLocalOf { WindowWidthSizeClass.Compact }
val LocalDynamicColorSwitch = compositionLocalOf { false }
val LocalPaletteStyleIndex = compositionLocalOf { 0 }
val LocalFixedColorRoles = staticCompositionLocalOf {
    FixedColorRoles.fromColorSchemes(
        lightColors = lightColorScheme(),
        darkColors = darkColorScheme(),
    )
}

/**
 * Plays a downloaded file in the built-in player. The default falls back to the external
 * `ACTION_VIEW` picker, so a screen rendered outside the app NavHost keeps working instead of
 * silently doing nothing.
 */
val LocalVideoPlayerLauncher =
    staticCompositionLocalOf<(String) -> Unit> {
        { path ->
            FileUtil.openFile(path = path) {
                ToastUtil.makeToastSuspend(App.context.getString(R.string.file_unavailable))
            }
        }
    }

/**
 * Opens the swipeable gallery for the given history row ids (group order preserved). Outside the
 * app NavHost there is no destination to navigate to, so the default does nothing.
 */
val LocalMediaGalleryLauncher = staticCompositionLocalOf<(List<Int>) -> Unit> { {} }

@Composable
fun SettingsProvider(windowWidthSizeClass: WindowWidthSizeClass, content: @Composable () -> Unit) {
    PreferenceUtil.AppSettingsStateFlow.collectAsState().value.run {
        val tonalPalettes =
            if (isDynamicColorEnabled && Build.VERSION.SDK_INT >= 31)
                dynamicDarkColorScheme(LocalContext.current).toTonalPalettes()
            else
                Color(seedColor)
                    .toTonalPalettes(
                        paletteStyles.getOrElse(paletteStyleIndex) { PaletteStyle.TonalSpot }
                    )

        CompositionLocalProvider(
            LocalDarkTheme provides darkTheme,
            LocalSeedColor provides seedColor,
            LocalPaletteStyleIndex provides paletteStyleIndex,
            LocalTonalPalettes provides tonalPalettes,
            LocalWindowWidthState provides windowWidthSizeClass,
            LocalDynamicColorSwitch provides isDynamicColorEnabled,
            content = content,
        )
    }
}
