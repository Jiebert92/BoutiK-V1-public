package cm.multicommerce.client

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.Alignment
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Callback creation: the caller persists the entity before selecting it. Never fabricates an id. */
@Composable fun SearchCreateChoice(label: String,options: List<Pair<String,String>>,value: String,
    onValue: (String)->Unit,enabled: Boolean=true,onCreate: (()->Unit)?=null) {
    var pickerVisible by remember {mutableStateOf(false)}
    var query by remember {mutableStateOf("")}
    val selected=options.firstOrNull {it.first==value}?.second
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text(label,style=MaterialTheme.typography.labelLarge)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            OutlinedButton(shape=CircleShape,enabled=enabled,onClick={query="";pickerVisible=true},modifier=Modifier.weight(1f).heightIn(min=48.dp),contentPadding=PaddingValues(horizontal=14.dp,vertical=10.dp)) {
                Text(selected?.takeIf {it.isNotBlank()} ?: "Choisir",modifier=Modifier.weight(1f),maxLines=1)
                Icon(Icons.Default.Search,contentDescription="Rechercher",modifier=Modifier.size(20.dp))
            }
            if(onCreate!=null)OutlinedButton(shape=CircleShape,enabled=enabled,onClick=onCreate,contentPadding=PaddingValues(0.dp),modifier=Modifier.size(width=48.dp,height=48.dp)){Text("+",style=MaterialTheme.typography.titleLarge)}
        }
    }
    if(pickerVisible)OpalineDialog(onDismissRequest={pickerVisible=false},title={Text(label)},text={
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                OutlinedTextField(value=query,onValueChange={query=it},modifier=Modifier.weight(1f),singleLine=true,label={Text("Rechercher")},trailingIcon={Icon(Icons.Default.Search,contentDescription="Rechercher")})
                if(onCreate!=null)OutlinedButton(shape=CircleShape,enabled=enabled,onClick={pickerVisible=false;onCreate()},contentPadding=PaddingValues(0.dp),modifier=Modifier.size(width=48.dp,height=48.dp)){Text("+",style=MaterialTheme.typography.titleLarge)}
            }
            val filtered=options.filter {it.second.contains(query.trim(),ignoreCase=true)}
            if(filtered.isEmpty())Text("Aucun résultat")
            Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                filtered.forEach {option ->OutlinedButton(enabled=enabled,onClick={onValue(option.first);pickerVisible=false},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(option.second,modifier=Modifier.fillMaxWidth())}}
            }
        }
    },confirmButton={TextButton(onClick={pickerVisible=false}){Text("Fermer")}})
}


@Composable fun PurchaseSection(number: String,title: String,content: @Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(thickness=2.dp)
        Text("$number · $title",style=MaterialTheme.typography.titleLarge)
        content()
        Spacer(Modifier.height(12.dp))
    }
}

/** Embedded below the shell, never a full-screen window over the global toolbar. */
@Composable fun PurchaseWorkspaceFrame(title: String,busy: Boolean,valid: Boolean,error: String,
    onClose: ()->Unit,onSave: ()->Unit,actionLabel: String="Enregistrer",navigation: @Composable ()->Unit={},content: @Composable ColumnScope.()->Unit) {
    BackHandler(enabled=!busy,onBack=onClose)
    Column(Modifier.fillMaxSize()) {
        Surface(color=JourneyGreen,contentColor=androidx.compose.ui.graphics.Color.White,shape=androidx.compose.foundation.shape.RoundedCornerShape(10.dp)) {
            Text(title,style=MaterialTheme.typography.titleLarge,modifier=Modifier.fillMaxWidth().padding(12.dp))
        }
        navigation()
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp),content=content)
        OpalineError(error)
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            OutlinedButton(enabled=!busy,onClick=onClose){Text("Fermer")}
            Button(enabled=!busy && valid,onClick=onSave,modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColors(containerColor=JourneyGreen,contentColor=androidx.compose.ui.graphics.Color.White)){Text(if(busy)"Enregistrement…" else actionLabel)}
        }

    }
}
