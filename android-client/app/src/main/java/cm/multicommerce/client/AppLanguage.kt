package cm.multicommerce.client
import android.app.Activity
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
@Composable fun AppLanguagePanel() {
 val context=LocalContext.current
 val prefs=remember {context.getSharedPreferences("native-risk-02",android.content.Context.MODE_PRIVATE)}
 val selected=remember {prefs.getString("app_language","fr") ?: "fr"}
 var pending by remember {mutableStateOf<String?>(null)}
 Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
  Text("Langue / Language",style=MaterialTheme.typography.titleMedium)
  Row {FilterChip(selected=selected=="fr",onClick={if(selected!="fr")pending="fr"},label={Text("Français")});FilterChip(selected=selected=="en",onClick={if(selected!="en")pending="en"},label={Text("English")})}
  Text("Couverture anglaise progressive : certains formulaires et messages restent en français. Le pays, la monnaie et les données commerciales ne changent pas.",style=MaterialTheme.typography.bodySmall)
 }
 pending?.let {language ->AlertDialog(onDismissRequest={pending=null},title={Text("Changer la langue / Change language")},text={Text("L’écran sera recréé. Enregistrez vos saisies avant de continuer. / The screen will restart. Save your entries before continuing.")},confirmButton={TextButton(onClick={prefs.edit().putString("app_language",language).commit();(context as? Activity)?.recreate();pending=null}){Text("Appliquer / Apply")}},dismissButton={TextButton(onClick={pending=null}){Text("Annuler / Cancel")}})}
}
