package cm.multicommerce.client

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal val JourneyGreen=Color(0xFF125638)

@Composable internal fun JourneyActions(enabled: Boolean=true,onEdit: (()->Unit)?=null,onRemove: (()->Unit)?=null,removeLabel: String="Retirer",editLabel: String="Modifier",extra: List<Pair<String,()->Unit>> = emptyList()) {
    if(onEdit==null && onRemove==null && extra.isEmpty())return
    var expanded by remember { mutableStateOf(false) }
    val menuButton = Modifier.semantics { contentDescription = "Autres actions" }
    Box {
        IconButton(onClick = { expanded = true }, enabled = enabled, modifier = menuButton) {
            Text("⋮", style = MaterialTheme.typography.titleLarge)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (onEdit != null) {
                DropdownMenuItem(text = { Text(editLabel) }, onClick = {
                    expanded = false
                    onEdit()
                })
            }
            for ((label, action) in extra) {
                DropdownMenuItem(text = { Text(label) }, onClick = {
                    expanded = false
                    action()
                })
            }
            if (onRemove != null) {
                DropdownMenuItem(text = { Text(removeLabel, color = MaterialTheme.colorScheme.error) }, onClick = {
                    expanded = false
                    onRemove()
                })
            }
        }
    }
}

@Composable internal fun JourneyInfo(onClick: ()->Unit) {
    IconButton(onClick=onClick,modifier=Modifier.semantics {contentDescription="Afficher les détails"}) {Text("ⓘ")}
}

@Composable internal fun JourneyCompactRow(title: String,subtitle: String="",icon: Int?=null,onOpen: (()->Unit)?=null,thumbnail: (@Composable ()->Unit)?=null,actions: @Composable RowScope.()->Unit={}) {
    Surface(modifier=Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(10.dp)) {
        Row(Modifier.padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically) {
            val body=Modifier.weight(1f).heightIn(min=48.dp)
            Row((if(onOpen==null)body else body.clickable(role=Role.Button,onClickLabel="Ouvrir $title",onClick=onOpen)).padding(horizontal=6.dp,vertical=5.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                if(thumbnail!=null)thumbnail() else icon?.let {Image(painterResource(it),null,Modifier.size(28.dp))}
                Column(Modifier.weight(1f)) {
                    Text(title,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                    if(subtitle.isNotBlank())Text(subtitle,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                }
            }
            actions()
        }
    }
}

@Composable internal fun JourneySteps(labels: List<String>,active: Int,onStep:(Int)->Unit) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        labels.forEachIndexed {index,label ->
            val current=index==active
            val colors=ButtonDefaults.buttonColors(containerColor=if(current)JourneyGreen else MaterialTheme.colorScheme.surfaceVariant,contentColor=if(current)Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick={onStep(index)},modifier=Modifier.weight(1f),colors=colors,contentPadding=PaddingValues(horizontal=4.dp,vertical=5.dp)) {
                Text(label,style=MaterialTheme.typography.labelSmall,maxLines=2)
            }
        }
    }
}


@Composable internal fun JourneyAdd(label: String,enabled: Boolean,onClick: ()->Unit) {
    Button(onClick=onClick,enabled=enabled,colors=ButtonDefaults.buttonColors(containerColor=JourneyGreen,contentColor=Color.White)) {Text("+ $label")}
}

@Composable internal fun JourneyTiles(labels: List<String>,active: Int,onClick:(Int)->Unit) {
    val width=LocalOpalineWindowWidth.current
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        labels.indices.chunked(if(width>=840.dp)labels.size.coerceAtLeast(1) else 2).forEach {pairs ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                pairs.forEach {index ->
                    val selected=index==active
                    OutlinedButton(onClick={onClick(index)},modifier=Modifier.weight(1f).heightIn(min=48.dp),
                        colors=ButtonDefaults.outlinedButtonColors(containerColor=if(selected)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface),
                        contentPadding=PaddingValues(horizontal=8.dp,vertical=5.dp)) {
                        Text(labels[index],style=MaterialTheme.typography.labelLarge)
                    }
                }
                if(pairs.size==1 && labels.size>1)Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Grammaire visuelle commune des fiches Produit / Variante. Le produit reste un niveau distinct : ses variantes sont des enfants, jamais des résultats de recherche produit. */
@Composable internal fun JourneyEntityCard(
    title:String,
    subtitle:String="",
    info:(()->Unit)?=null,
    edit:(()->Unit)?=null,
    remove:(()->Unit)?=null,
    removeLabel:String="Retirer",
    content:@Composable ColumnScope.()->Unit={}
) {
    OpalineCard(Modifier.fillMaxWidth(),padding=12.dp,density=OpalineCardDensity.COMPACT) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title,style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                if(subtitle.isNotBlank())Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            info?.let {JourneyInfo(it)}
            JourneyActions(onEdit=edit,onRemove=remove,removeLabel=removeLabel)
        }
        content()
    }
}
