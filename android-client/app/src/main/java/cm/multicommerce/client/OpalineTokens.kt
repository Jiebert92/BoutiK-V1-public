package cm.multicommerce.client

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// CP-ALIGN01: values read from the frozen CP-OP11 CSS. No dynamic colors.
val opalineNames = listOf("Forêt", "Lagon", "Argile", "Prune", "Champagne", "Graphite")
data class OpalinePalette(val bg: Color, val surface: Color, val ink: Color, val muted: Color,
    val line: Color, val accent: Color, val soft: Color, val hero: Color,
    val edge: Color, val active: Color, val activeInk: Color)
fun opalinePalette(index: Int, dark: Boolean): OpalinePalette = when(index.coerceIn(0,5)*2 + if(dark) 1 else 0) {
    0 -> OpalinePalette(Color(0xfff4f6ef), Color(0xfffffef9), Color(0xff19392d), Color(0xff627367), Color(0xffdce5d8), Color(0xff245d43), Color(0xffe6eedf), Color(0xff20563f), Color(0xffb9cbb5), Color(0xffd6edb8), Color(0xff193b25))
    1 -> OpalinePalette(Color(0xff111d17), Color(0xff1c2e24), Color(0xfff0f5e9), Color(0xffa9bfad), Color(0xff344b3b), Color(0xffc0dfa3), Color(0xff304832), Color(0xff214b34), Color(0xff4d6852), Color(0xffd3f73b), Color(0xff172414))
    2 -> OpalinePalette(Color(0xffeff5f5), Color(0xfffcffff), Color(0xff183d46), Color(0xff5e7780), Color(0xffd5e4e6), Color(0xff1c6b7b), Color(0xffe0eff0), Color(0xff195565), Color(0xffaacbd0), Color(0xffbde8e3), Color(0xff17434b))
    3 -> OpalinePalette(Color(0xff102028), Color(0xff1b333e), Color(0xffecf8fa), Color(0xffabc5cc), Color(0xff355461), Color(0xffa7dce5), Color(0xff294c58), Color(0xff1c4757), Color(0xff507784), Color(0xffb4eee9), Color(0xff14353e))
    4 -> OpalinePalette(Color(0xfff8f0ea), Color(0xfffffbf6), Color(0xff53382e), Color(0xff886e61), Color(0xffe7d5c9), Color(0xffa8583e), Color(0xfff4e3d6), Color(0xff77442e), Color(0xffd6b7a2), Color(0xfff2d3b1), Color(0xff55321d))
    5 -> OpalinePalette(Color(0xff281d18), Color(0xff3a2a23), Color(0xfffff0df), Color(0xffcdb4a1), Color(0xff5e4435), Color(0xffeab99b), Color(0xff563c2d), Color(0xff583722), Color(0xff89654a), Color(0xffefc99b), Color(0xff432b19))
    6 -> OpalinePalette(Color(0xfff4f0f6), Color(0xfffefbff), Color(0xff45364f), Color(0xff7c6d88), Color(0xffe1d7e8), Color(0xff7c548e), Color(0xffeddfef), Color(0xff593b68), Color(0xffc9b3d3), Color(0xffe3c9f0), Color(0xff462b54))
    7 -> OpalinePalette(Color(0xff211b29), Color(0xff32273c), Color(0xfff9eefd), Color(0xffc7b0d1), Color(0xff544160), Color(0xffdcb9eb), Color(0xff4b3658), Color(0xff483052), Color(0xff80648d), Color(0xffe3c4f6), Color(0xff3c234c))
    8 -> OpalinePalette(Color(0xfff5f2e8), Color(0xfffffdf6), Color(0xff49432c), Color(0xff82795e), Color(0xffe3ddc8), Color(0xff7a7043), Color(0xffeee8d2), Color(0xff58502e), Color(0xffcec39e), Color(0xffeee0a5), Color(0xff4a4121))
    9 -> OpalinePalette(Color(0xff242217), Color(0xff353222), Color(0xfff9f2d9), Color(0xffc9c09e), Color(0xff585139), Color(0xffe3d39b), Color(0xff4b442b), Color(0xff474025), Color(0xff7d7149), Color(0xffead995), Color(0xff332d17))
    10 -> OpalinePalette(Color(0xfff0f2f1), Color(0xfffbfcfa), Color(0xff293b34), Color(0xff697a71), Color(0xffd9e1da), Color(0xff3d5d4d), Color(0xffe5ebe3), Color(0xff253e31), Color(0xffb3c2b1), Color(0xffd7e6bf), Color(0xff263d24))
    11 -> OpalinePalette(Color(0xff111715), Color(0xff202b24), Color(0xfff3f5e8), Color(0xffb3c1b0), Color(0xff3a493c), Color(0xffdfd3a3), Color(0xff39432d), Color(0xff243728), Color(0xff697655), Color(0xffe4d59a), Color(0xff2c2e18))
    else -> error("PALETTE_INVALID")
}
fun opalineScheme(index: Int, dark: Boolean): ColorScheme {
    val p = opalinePalette(index, dark)
    val base = if(dark) darkColorScheme() else lightColorScheme()
    return base.copy(primary=p.accent, onPrimary=p.bg, background=p.bg, surface=p.surface,
        onBackground=p.ink, onSurface=p.ink, onSurfaceVariant=p.muted,
        surfaceVariant=p.soft, primaryContainer=p.active, onPrimaryContainer=p.activeInk,
        secondary=p.accent, onSecondary=p.bg, secondaryContainer=p.soft, onSecondaryContainer=p.ink,
        tertiary=p.accent, onTertiary=p.bg, tertiaryContainer=p.soft, onTertiaryContainer=p.ink,
        surfaceTint=p.accent, outline=opalineMix(p.surface,p.accent,if(dark)0.55f else 0.48f), outlineVariant=p.line)
}

/** Theme display preference: SYSTEM follows the device until the user picks explicitly. */
enum class OpalineThemeMode { SYSTEM, LIGHT, DARK }

// CSS color-mix(in srgb, ...): channel interpolation, not Oklab interpolation.
fun opalineMix(first: Color, second: Color, fraction: Float): Color {
    val t=fraction.coerceIn(0f,1f)
    return Color(first.red+(second.red-first.red)*t,
        first.green+(second.green-first.green)*t,
        first.blue+(second.blue-first.blue)*t,
        first.alpha+(second.alpha-first.alpha)*t)
}
