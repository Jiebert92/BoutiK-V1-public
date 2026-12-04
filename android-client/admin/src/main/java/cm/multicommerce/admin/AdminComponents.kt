package cm.multicommerce.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The Administrateur's card — the Client's OpalineCard recipe (CP-OP11):
 * charter elevation, tinted rim, inner top light, surface gradient. Same
 * relief, simpler content: this is an operator tool.
 */
@Composable fun AdminCard(modifier: Modifier = Modifier, padding: Dp = 21.dp, content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    Column(modifier.opalineElevation(shape)
        .clip(shape).background(Brush.linearGradient(listOf(c.surface.copy(alpha = 0.95f), opalineMix(c.surface, c.surfaceVariant, 0.70f))))
        .border(1.dp, c.outline, shape).opalineEdge(shape).padding(padding),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable fun AdminSectionTitle(text: String) {
    Text(text, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable fun AdminErrorText(text: String?) {
    if (!text.isNullOrBlank()) {
        Text(text, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, lineHeight = 17.sp)
    }
}

private val dateFormat = java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale.FRENCH)
private val dateTimeFormat = java.text.SimpleDateFormat("d MMM yyyy, HH:mm", java.util.Locale.FRENCH)

fun formatDate(ms: Long): String = synchronized(dateFormat) { dateFormat.format(java.util.Date(ms)) }
fun formatDateTime(ms: Long): String = synchronized(dateTimeFormat) { dateTimeFormat.format(java.util.Date(ms)) }

/** Merchant-free, operator-plain error messages: never a raw system code on screen. */
fun friendlyError(error: Throwable): String = when (error.message) {
    "PASSWORD_INVALID" -> "Le mot de passe actuel est incorrect."
    "KEY_NOT_IMPORTED" -> "Aucune clé de signature n'a encore été importée."
    "KEY_MISMATCH" -> "Ce fichier n'est pas la clé de signature du projet : elle ne correspond pas à la clé publique du Client."
    "KEY_FILE_INVALID" -> "Ce fichier de clé est illisible ou incomplet."
    "KEY_OPEN_FAILED" -> "La clé de signature n'a pas pu être ouverte. Vérifiez le mot de passe."
    "SEAL_CORRUPT" -> "Les données scellées sont illisibles."
    "HASH_UNAVAILABLE" -> "Le calcul de sécurité est indisponible sur cet appareil."
    else -> "L'opération n'a pas pu aboutir. Réessayez."
}
