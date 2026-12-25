package com.swiftfiles.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.swiftfiles.app.data.AppThemeMode
import com.swiftfiles.app.data.FileCategory

// Original SwiftFiles Expressive Palette (fallback when Dynamic Color is off or API < 31)
private val LightFallback = lightColorScheme(
    primary = Color(0xFF006399),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDE5FF),
    onPrimaryContainer = Color(0xFF001D32),
    secondary = Color(0xFF4F5F73),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD2E4FB),
    onSecondaryContainer = Color(0xFF0B1C2D),
    tertiary = Color(0xFF6B538C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEDDCFF),
    onTertiaryContainer = Color(0xFF250E44),
    background = Color(0xFFF6F8FB),
    onBackground = Color(0xFF171C22),
    surface = Color(0xFFF6F8FB),
    onSurface = Color(0xFF171C22),
    surfaceVariant = Color(0xFFDFE6F0),
    onSurfaceVariant = Color(0xFF454E5A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F3F8),
    surfaceContainer = Color(0xFFEAEFF6),
    surfaceContainerHigh = Color(0xFFE4E9F1),
    surfaceContainerHighest = Color(0xFFDEE4EC),
    outline = Color(0xFF737E8C),
    outlineVariant = Color(0xFFC6CFD9),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkFallback = darkColorScheme(
    primary = Color(0xFF8CCBFF),
    onPrimary = Color(0xFF003353),
    primaryContainer = Color(0xFF004B76),
    onPrimaryContainer = Color(0xFFCDE5FF),
    secondary = Color(0xFFB7C8DE),
    onSecondary = Color(0xFF213143),
    secondaryContainer = Color(0xFF37485B),
    onSecondaryContainer = Color(0xFFD2E4FB),
    tertiary = Color(0xFFD7BAFB),
    onTertiary = Color(0xFF3B255B),
    tertiaryContainer = Color(0xFF523C73),
    onTertiaryContainer = Color(0xFFEDDCFF),
    background = Color(0xFF0F1318),
    onBackground = Color(0xFFE1E6ED),
    surface = Color(0xFF0F1318),
    onSurface = Color(0xFFE1E6ED),
    surfaceVariant = Color(0xFF252C36),
    onSurfaceVariant = Color(0xFF9EA8B6),
    surfaceContainerLowest = Color(0xFF0A0D11),
    surfaceContainerLow = Color(0xFF151A21),
    surfaceContainer = Color(0xFF191F27),
    surfaceContainerHigh = Color(0xFF222933),
    surfaceContainerHighest = Color(0xFF2B333F),
    outline = Color(0xFF6B7584),
    outlineVariant = Color(0xFF2F3743),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0B0B0D),
    surfaceContainer = Color(0xFF111216),
    surfaceContainerHigh = Color(0xFF18191F),
    surfaceContainerHighest = Color(0xFF22242C),
    surfaceVariant = Color(0xFF181A20),
    outlineVariant = Color(0xFF262932)
)

val SwiftShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val SwiftTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFamily = FontFamily.SansSerif
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

data class CategoryColors(
    val images: Color,
    val videos: Color,
    val audio: Color,
    val documents: Color,
    val downloads: Color,
    val apks: Color,
    val archives: Color,
    val other: Color,
    val folder: Color
) {
    fun forCategory(cat: FileCategory): Color = when (cat) {
        FileCategory.IMAGES -> images
        FileCategory.VIDEOS -> videos
        FileCategory.AUDIO -> audio
        FileCategory.DOCUMENTS -> documents
        FileCategory.DOWNLOADS -> downloads
        FileCategory.APKS -> apks
        FileCategory.ARCHIVES -> archives
        FileCategory.OTHER, FileCategory.ALL -> other
    }
}

val LocalCategoryColors = staticCompositionLocalOf {
    CategoryColors(
        images = Color(0xFF38BDF8),
        videos = Color(0xFFFB7185),
        audio = Color(0xFFA78BFA),
        documents = Color(0xFF60A5FA),
        downloads = Color(0xFF34D399),
        apks = Color(0xFF4ADE80),
        archives = Color(0xFFFBBF24),
        other = Color(0xFF94A3B8),
        folder = Color(0xFF38BDF8)
    )
}

@Composable
fun SwiftFilesTheme(
    themeMode: AppThemeMode,
    useDynamicColors: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK, AppThemeMode.AMOLED -> true
        AppThemeMode.SYSTEM -> systemDark
    }
    val isAmoled = themeMode == AppThemeMode.AMOLED

    val colorScheme = when {
        useDynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val base = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (isAmoled) base.toAmoled() else base
        }
        isAmoled -> DarkFallback.toAmoled()
        isDark -> DarkFallback
        else -> LightFallback
    }

    val categoryColors = if (isDark) {
        CategoryColors(
            images = Color(0xFF38BDF8),
            videos = Color(0xFFFB7185),
            audio = Color(0xFFC084FC),
            documents = Color(0xFF60A5FA),
            downloads = Color(0xFF2DD4BF),
            apks = Color(0xFF4ADE80),
            archives = Color(0xFFFBBF24),
            other = Color(0xFF94A3B8),
            folder = colorScheme.primary
        )
    } else {
        CategoryColors(
            images = Color(0xFF0284C7),
            videos = Color(0xFFE11D48),
            audio = Color(0xFF7C3AED),
            documents = Color(0xFF2563EB),
            downloads = Color(0xFF0D9488),
            apks = Color(0xFF16A34A),
            archives = Color(0xFFD97706),
            other = Color(0xFF64748B),
            folder = colorScheme.primary
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.Transparent.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalCategoryColors provides categoryColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SwiftTypography,
            shapes = SwiftShapes,
            content = content
        )
    }
}
