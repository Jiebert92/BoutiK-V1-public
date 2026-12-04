package cm.multicommerce.client

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * VF-2 — Les deux champs de saisie partagés par toute l'application.
 * [OpalineMoneyField] : les milliers se groupent pendant la frappe, la devise
 * est affichée dans le champ ; la valeur échangée reste la suite de chiffres.
 * [OpalineDateField] : la date s'affiche JJ-MM-AAAA, se choisit au calendrier
 * ou se tape JJ-MM-AAAA ; la valeur échangée reste l'ISO du moteur.
 */

internal fun stripDigitGrouping(value:String):String = value.filterNot {it==' ' || it==' ' || it==' '}

internal object DecimalGroupingTransformation:VisualTransformation {
    override fun filter(text:AnnotatedString):TransformedText {
        val raw=text.text
        val end=raw.indexOfFirst {it==',' || it=='.'}.let {if(it<0)raw.length else it}
        val whole=raw.substring(0,end)
        if(!whole.removePrefix("-").all {it in '0'..'9'})return TransformedText(text,OffsetMapping.Identity)
        val sign=if(whole.startsWith("-"))"-" else ""
        val sep=java.text.DecimalFormatSymbols(java.util.Locale.FRANCE).groupingSeparator
        val head=sign+whole.removePrefix("-").reversed().chunked(3).joinToString(sep.toString()).reversed()
        val mapped=head+raw.substring(end)
        return TransformedText(AnnotatedString(mapped),object:OffsetMapping {
            override fun originalToTransformed(offset:Int):Int = if(offset>end) head.length+offset-end else if(offset==0)0 else head.indices.firstOrNull {i -> head.take(i+1).count {it!=sep}==offset}?.plus(1) ?: head.length
            override fun transformedToOriginal(offset:Int):Int = if(offset>head.length) end+offset-head.length else head.take(offset).count {it!=sep}
        })
    }
}

class MoneyVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = MoneyEntry.transformedOffset(raw, offset)
            override fun transformedToOriginal(offset: Int): Int = MoneyEntry.originalOffset(raw, offset)
        }
        return TransformedText(AnnotatedString(MoneyEntry.format(raw)), mapping)
    }
}

@Composable
fun OpalineMoneyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    allowNegative: Boolean = false,
    // Refonte, Chantier 0 (Charte M2) : emplacement d'exemple/format,
    // affiché sous le champ (« ex. 6 500 »). Null (défaut) = le champ
    // VF-2 exactement comme avant, aucun comportement ne change.
    example: String? = null
) {
    val c = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(MoneyEntry.normalize(it, allowNegative)) },
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        visualTransformation = MoneyVisualTransformation(),
        suffix = { Text(LocaleSettingsHolder.currencySymbol) },
        supportingText = example?.let { text -> { Text(text) } },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.primary, unfocusedBorderColor = c.outline,
            focusedContainerColor = c.surface, unfocusedContainerColor = c.surfaceVariant.copy(alpha = 0.28f)
        )
    )
}

/**
 * Champ téléphone partagé (modification n° 2 du propriétaire) : l'indicatif
 * du pays choisi s'affiche en préfixe fixe et la valeur échangée reste le
 * numéro complet à enregistrer. Un numéro déjà complet avec un autre
 * indicatif (commençant par « + ») s'affiche et s'édite tel quel — jamais
 * de double indicatif. Les règles vivent dans [PhoneNumbers] (logique pure).
 */
@Composable
fun OpalinePhoneField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    // Refonte, Chantier 0 (Charte M2) : exemple/format sous le champ.
    // Null (défaut) = comportement inchangé.
    example: String? = null
) {
    val c = MaterialTheme.colorScheme
    val dial = LocaleSettingsHolder.dialCode
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.primary, unfocusedBorderColor = c.outline,
        focusedContainerColor = c.surface, unfocusedContainerColor = c.surfaceVariant.copy(alpha = 0.28f)
    )
    if (PhoneNumbers.hasForeignPrefix(value, dial)) {
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(it.take(40)) },
            label = { Text(label) },
            modifier = modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            supportingText = example?.let { text -> { Text(text) } },
            colors = colors
        )
    } else {
        OutlinedTextField(
            value = PhoneNumbers.localPart(value, dial),
            onValueChange = { onValueChange(PhoneNumbers.compose(dial, it.take(40))) },
            label = { Text(label) },
            modifier = modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            prefix = { Text(dial + " ") },
            supportingText = example?.let { text -> { Text(text) } },
            colors = colors
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpalineDateField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    // Refonte, Chantier 0 (Charte M2) : exemple/format sous le champ
    // (« JJ/MM/AAAA »). L'aide d'erreur VF-2 garde la priorité quand
    // elle existe ; null (défaut) = comportement inchangé.
    example: String? = null
) {
    val c = MaterialTheme.colorScheme
    var text by remember { mutableStateOf(DateEntry.displayText(value)) }
    var pickerOpen by remember { mutableStateOf(false) }
    // Changement venu de l'extérieur (autre valeur, effacement) : on resynchronise
    // l'affichage, sans jamais écraser une frappe en cours équivalente.
    LaunchedEffect(value) {
        if (text != value && DateEntry.toIso(text) != value) text = DateEntry.displayText(value)
    }
    val hint = DateEntry.hint(text)
    OutlinedTextField(
        value = text,
        onValueChange = { typed ->
            val kept = typed.take(40)
            text = kept
            // Date lisible → ISO pour le moteur ; sinon le texte tapé est transmis
            // tel quel et la validation habituelle répond en français commerçant.
            onValueChange(DateEntry.toIso(kept) ?: kept.trim())
        },
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        isError = hint != null,
        shape = RoundedCornerShape(10.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        trailingIcon = {
            IconButton(enabled = enabled, onClick = { pickerOpen = true }) {
                Image(
                    painterResource(R.drawable.ic_calendar), "Choisir la date dans le calendrier",
                    Modifier.size(24.dp)
                )
            }
        },
        supportingText = (hint ?: example)?.let { message -> { Text(message) } },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.primary, unfocusedBorderColor = c.outline,
            focusedContainerColor = c.surface, unfocusedContainerColor = c.surfaceVariant.copy(alpha = 0.28f)
        )
    )
    if (pickerOpen) {
        val initial = DateEntry.parse(text) ?: DateEntry.parse(value) ?: LocalDate.now()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickerOpen = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        text = DateEntry.formatFr(date)
                        onValueChange(date.toString())
                    }
                    pickerOpen = false
                }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_3f2aaae20144)) }
            },
            dismissButton = { TextButton(onClick = { pickerOpen = false }) { Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0)) } }
        ) {
            DatePicker(state = pickerState, showModeToggle = false)
        }
    }
}
