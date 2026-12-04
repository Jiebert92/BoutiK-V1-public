package cm.multicommerce.admin

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// CP-OP11 relief recipe — identical in light and dark modes:
//   box-shadow: inset 0 2px 0 #ffffff55, 0 13px 28px -24px #204a6888
// That is: an inner top light strip (white at 33 %) plus a very diffuse
// blue-green cast shadow (#204a68 at 53 %). The tinted rim border is drawn at
// the call sites (MaterialTheme outline = color-mix of surface/accent); this
// file owns only light and shadow, so every card, tile and dialog shares the
// exact same depth treatment.
private val OpalineShadowTint = Color(0xFF204A68)

/** Soft tinted cast shadow of the charter (0 13px 28px -24px #204a6888). */
fun Modifier.opalineElevation(shape: Shape): Modifier =
    shadow(6.dp, shape, clip = false,
        ambientColor = OpalineShadowTint.copy(alpha = 0.40f),
        spotColor = OpalineShadowTint.copy(alpha = 0.53f))

/**
 * Inner top light strip of the charter (inset 0 2px 0 #ffffff55), clipped to
 * the shape so the rounded corners stay clean. The active navigation item uses
 * the charter's lighter variant (inset 0 1px 0 #ffffff66): 1 dp at 40 %.
 */
fun Modifier.opalineEdge(shape: Shape, lightHeight: Dp = 2.dp, lightAlpha: Float = 0.33f): Modifier =
    drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val clip = Path().apply { addOutline(outline) }
        val heightPx = lightHeight.toPx()
        onDrawWithContent {
            drawContent()
            clipPath(clip) {
                drawRect(Color.White.copy(alpha = lightAlpha), size = Size(size.width, heightPx))
            }
        }
    }

/**
 * Icon halo (owner's directive): a small glow of light behind navigation and
 * action icons, so the pastel line icons stay readable on every ground.
 * One reusable treatment, two tunings:
 *  - dark mode: a real halo — the accent lightened toward white, radial,
 *    36 % at the centre fading out — the icons visibly lift off the ground;
 *  - light mode: the inverse, kept discreet — a whisper of the charter's
 *    tinted shadow colour (#204A68 at 13 %) that seats the icon instead of
 *    shining. A halo, never a glare.
 * The mode is read from the scheme background luminance, so every call site
 * (drawer, rail, quick-action bubbles, header) shares the exact same tuning.
 */
@Composable fun OpalineHaloIcon(@DrawableRes icon: Int, iconSize: Dp,
    modifier: Modifier = Modifier, haloScale: Float = 1.8f, contentDescription: String? = null) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.45f
    val haloColor = if(dark) opalineMix(scheme.primary, Color.White, 0.55f) else OpalineShadowTint
    val centerAlpha = if(dark) 0.36f else 0.13f
    Box(modifier.size(iconSize * haloScale).drawBehind {
        drawCircle(
            Brush.radialGradient(
                listOf(haloColor.copy(alpha = centerAlpha), haloColor.copy(alpha = 0f)),
                center = center, radius = size.minDimension / 2f),
            radius = size.minDimension / 2f, center = center)
    }, contentAlignment = Alignment.Center) {
        Image(painterResource(icon), contentDescription, Modifier.size(iconSize))
    }
}
