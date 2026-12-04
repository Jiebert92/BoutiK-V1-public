package cm.multicommerce.client

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Shared native dialog. It consumes the same Opaline palette as the application. */
@Composable fun OpalineDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: Int = R.drawable.boutik_logo,
    // T11: form dialogs that deploy their fields on tablet (catalogue
    // editors, sector forms, purchase wizard) may ask for the wide
    // presentation; it only takes effect from 600 dp up, so the phone
    // keeps the exact same window as before.
    wide: Boolean = false
) {
    val c=MaterialTheme.colorScheme
    val compact=LocalOpalineWindowWidth.current<600.dp
    val dialogMaxWidth=if(wide && LocalOpalineWindowWidth.current>=600.dp)880.dp else 490.dp
    Dialog(onDismissRequest=onDismissRequest,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        BoxWithConstraints(Modifier.fillMaxWidth().imePadding().safeDrawingPadding().padding(if(compact)6.dp else 20.dp),contentAlignment=Alignment.Center) {
            val shape=RoundedCornerShape(if(compact)18.dp else 28.dp)
            // Flat since the relief removal (modification n° 15): no cast
            // shadow — the dialog is defined by its 1 dp outline border
            // over the platform scrim.
            Surface(Modifier.testTag("opaline-dialog").widthIn(max=dialogMaxWidth).fillMaxWidth()
                .heightIn(max=(maxHeight-16.dp).coerceAtLeast(120.dp)),
                shape=shape,color=c.surface,contentColor=c.onSurface,
                border=BorderStroke(1.dp,c.outline),shadowElevation=0.dp,tonalElevation=0.dp) {
                Column(Modifier.padding(if(compact)16.dp else 26.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.weight(1f)) {
                            ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(fontSize=20.sp,lineHeight=26.sp)) { title() }
                        }
                        IconButton(onClick=onDismissRequest) {
                            Image(painterResource(R.drawable.ic_close),"Fermer la fenêtre",Modifier.size(22.dp))
                        }
                    }
                    Box(Modifier.weight(1f,fill=false).fillMaxWidth()) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium) { text() }
                    }
                    // Stack actions to keep long labels reachable on narrow windows.
                    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.End,
                        verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        dismissButton?.invoke()
                        confirmButton()
                    }
                }
            }
        }
    }
}

@Composable fun OpalineField(value: String,onValueChange: (String)->Unit,label: String,
    modifier: Modifier=Modifier,keyboard: KeyboardType=KeyboardType.Text,
    // Refonte, Chantier 0 (Charte M2) : emplacement d'exemple/format —
    // le champ dit quoi y mettre ET à quoi ça ressemble (« ex. 6 500 »,
    // « JJ/MM/AAAA »), affiché sous le champ. Null (défaut) = le champ
    // exactement comme avant.
    example: String?=null,enabled: Boolean=true,groupDigits:Boolean=false) {
    val c=MaterialTheme.colorScheme
    val missing=label.contains("*") && value.isBlank()
    OutlinedTextField(isError=missing,value=value,onValueChange={onValueChange((if(groupDigits) stripDigitGrouping(it) else it).take(500))},label={Text(label)},enabled=enabled,
        modifier=modifier.fillMaxWidth(),singleLine=true,shape=RoundedCornerShape(10.dp),
        visualTransformation=if(groupDigits) DecimalGroupingTransformation else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions=KeyboardOptions(keyboardType=keyboard),
        supportingText=example?.let { text -> {Text(text)} },
        colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=c.primary,unfocusedBorderColor=c.outline,
            focusedContainerColor=c.surface,unfocusedContainerColor=c.surfaceVariant.copy(alpha=0.28f)))
}

@Composable fun OpalineError(message: String) {
    if(message.isNotBlank()) {
        val c=MaterialTheme.colorScheme
        Row(Modifier.fillMaxWidth().semantics { liveRegion=LiveRegionMode.Polite }
            .clip(RoundedCornerShape(14.dp)).background(c.errorContainer).padding(12.dp),
            horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Image(painterResource(R.drawable.ic_alerts),null,Modifier.size(21.dp))
            Text(message,fontSize=12.sp,lineHeight=18.sp,color=c.onErrorContainer)
        }
    }
}
