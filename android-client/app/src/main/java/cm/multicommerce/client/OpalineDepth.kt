package cm.multicommerce.client

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp

// This file used to own the charter's relief system (lit-from-above
// surfaces: top light strip, tinted cast shadows, surface gradient).
// REMOVED COMPLETELY by the owner's verdict (22 Nov 2026, modification
// n° 15): the rendered relief was judged badly done — "no relief is
// better than a bad relief". Surfaces are now FLAT: the appearance's
// plain surface color, plus a simple 1 dp outline border where a
// boundary is needed, defined at the call sites. Do not reintroduce a
// light simulation here without the owner's explicit agreement.
//
// What remains in this file is NOT relief — two glow treatments the
// owner asked for separately and keeps:
//  - the icon halo (directive n° 18), behind navigation/action icons;
//  - the BoutiK brand glow (modification n° 14), around the brand block.
// The shadow tint below survives only as the light-mode icon halo's
// dark core color.
private val OpalineShadowTint = Color(0xFF204A68)

@Composable private fun opalineDarkMode(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.45f

/**
 * Brand glow (owner's directive, modification n° 14): a luminous halo
 * AROUND the whole BoutiK brand block (bag, lettering, slogan and the
 * five trades), so the panel reads lit and bright on the access screen.
 * One radial aura centred on the block, tinted by the appearance's own
 * primary — the glow follows the appearance like the panel's ground
 * does (the panel itself paints no ground of its own any more: the
 * screen background shows through, in continuity). Two tunings, same
 * philosophy as the icon halo below:
 *  - dark mode: a real radiation — the primary lightened well toward
 *    white, strong at the core, melting out past the block's edges; it
 *    also lifts the brand artwork off the dark ground.
 *  - light mode: the same aura, softer and less lightened, so it stays
 *    visible as a luminous tint around the block without ever staining
 *    the pale ground.
 * The circle is drawn larger than the block, so the aura surrounds it
 * instead of sitting behind it like a disc.
 */
@Composable fun Modifier.opalineBrandGlow(): Modifier {
    val scheme = MaterialTheme.colorScheme
    val dark = opalineDarkMode()
    return drawBehind {
        val radius = maxOf(size.width, size.height) * 0.68f
        val glow = if(dark) opalineMix(scheme.primary, Color.White, 0.62f)
            else opalineMix(scheme.primary, Color.White, 0.30f)
        val stops = if(dark)
            listOf(glow.copy(alpha = 0.50f), glow.copy(alpha = 0.20f), glow.copy(alpha = 0f))
        else
            listOf(glow.copy(alpha = 0.28f), glow.copy(alpha = 0.11f), glow.copy(alpha = 0f))
        drawCircle(Brush.radialGradient(stops, center = center, radius = radius),
            radius = radius, center = center)
    }
}

/**
 * Icon halo (owner's directive): a small glow behind navigation and
 * action icons, so the pastel line icons stay readable on every ground.
 * One reusable treatment, two tunings:
 *  - dark mode: a real halo of light — the accent lightened toward
 *    white, radial, 36 % at the centre fading out — the icons visibly
 *    lift off the ground (validated by the owner);
 *  - light mode: the exact inverse — a soft DARK halo of the charter's
 *    shadow tint, strong enough to be seen (30 % at the centre), which
 *    seats the icon on the pale surface with the same contrast effect.
 * The mode is read from the scheme background luminance, so every call
 * site (drawer, rail, quick-action bubbles, header) shares the tuning.
 */
@Composable fun OpalineHaloIcon(@DrawableRes icon: Int, iconSize: Dp,
    modifier: Modifier = Modifier, haloScale: Float = 1.8f, contentDescription: String? = null) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.45f
    Box(modifier.size(iconSize * haloScale).drawBehind {
        if(dark) {
            val haloColor = opalineMix(scheme.primary, Color.White, 0.55f)
            drawCircle(
                Brush.radialGradient(
                    listOf(haloColor.copy(alpha = 0.36f), haloColor.copy(alpha = 0f)),
                    center = center, radius = size.minDimension / 2f),
                radius = size.minDimension / 2f, center = center)
        } else {
            // Dark halo: a denser core melting through a mid tone, so the
            // disc is perceptible without ever becoming a grey stain.
            drawCircle(
                Brush.radialGradient(
                    listOf(OpalineShadowTint.copy(alpha = 0.30f),
                        OpalineShadowTint.copy(alpha = 0.12f),
                        OpalineShadowTint.copy(alpha = 0f)),
                    center = center, radius = size.minDimension / 2f),
                radius = size.minDimension / 2f, center = center)
        }
    }, contentAlignment = Alignment.Center) {
        Image(painterResource(icon), contentDescription, Modifier.size(iconSize))
    }
}
