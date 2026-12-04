package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate

private fun displayRate(raw: String)=runCatching {BigDecimal(raw).stripTrailingZeros().toPlainString()}.getOrElse {raw}
private fun displayCurrency(code: String)=if(code=="XAF")"FCFA" else code

@Composable fun FxSettingsPanel(storeId: String,canManage: Boolean) {
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    var automatic by remember {mutableStateOf(FxRates.automatic(context))}
    var status by remember {mutableStateOf(FxRates.status(context))};var busy by remember {mutableStateOf(false)}
    var source by remember {mutableStateOf("EUR")};var rate by remember {mutableStateOf("")}
    val target=LocaleSettingsHolder.currencyCode
    var manualRates by remember {mutableStateOf<List<FxQuote>>(emptyList())}
    var pendingDelete by remember {mutableStateOf<FxQuote?>(null)}
    fun loadManuals(){manualRates=FxRates.listManual(context,storeId,target)}
    LaunchedEffect(automatic,storeId){if(!automatic && canManage)loadManuals()}
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(androidx.compose.ui.res.stringResource(R.string.ui_9011d40f6216),style=MaterialTheme.typography.titleMedium)
        Row {Text(androidx.compose.ui.res.stringResource(R.string.ui_d5446dc1f822),modifier=Modifier.weight(1f));Switch(automatic,{automatic=it;FxRates.setAutomatic(context,it)},enabled=canManage)}
        Text(status,style=MaterialTheme.typography.bodySmall)
        OutlinedButton(enabled=canManage && !busy,onClick={scope.launch {
            busy=true
            status=withContext(Dispatchers.IO){runCatching {FxRates.refresh(context,true);FxRates.status(context)}.getOrElse {"Connexion impossible. Les derniers taux restent conservés."}}
            busy=false
        }}){Text(if(busy)"Actualisation…" else "Actualiser maintenant")}
        if(!automatic && canManage) {
            AccessChoice("Monnaie à convertir",CountryPresets.currencies.map {it.code to it.code},source,{source=it;rate=""})
            OpalineField(rate,{rate=it},"1 $source = combien de $target ?")
            Button(enabled=runCatching {FxQuote(source,target,rate.replace(",","."),LocalDate.now().toString(),"Manuel propriétaire").checked()}.isSuccess,onClick={
                FxRates.saveManual(context,storeId,FxQuote(source,target,rate.replace(",","."),LocalDate.now().toString(),"Manuel propriétaire"));status="Taux manuel enregistré pour cette boutique.";loadManuals()
            }){Text(androidx.compose.ui.res.stringResource(R.string.ui_2ecf1106f3f3))}
        }
        if(!automatic && canManage) {
            if(manualRates.isNotEmpty()) {
                Text("Taux manuels enregistrés",style=MaterialTheme.typography.titleSmall)
                for(quote in manualRates) {
                    Surface(modifier=Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(10.dp)) {
                        Row(Modifier.padding(horizontal=12.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text("1 ${quote.source} = ${displayRate(quote.rate)} ${displayCurrency(quote.target)}",modifier=Modifier.weight(1f))
                            JourneyActions(onEdit={source=quote.source;rate=quote.rate},onRemove={pendingDelete=quote},removeLabel="Supprimer",editLabel="Modifier")
                        }
                    }
                }
            } else {
                Text("Aucun taux manuel enregistré.",style=MaterialTheme.typography.bodySmall)
            }
        }
        pendingDelete?.let {quote ->
            AlertDialog(onDismissRequest={pendingDelete=null},
                title={Text("Supprimer ce taux ?")},
                text={Text("1 ${quote.source} = ${displayRate(quote.rate)} ${displayCurrency(quote.target)} sera supprimé définitivement.")},
                confirmButton={Button(onClick={FxRates.deleteManual(context,storeId,quote.source,quote.target);pendingDelete=null;loadManuals();status="Taux manuel supprimé."}){Text("Supprimer")}},
                dismissButton={OutlinedButton(onClick={pendingDelete=null}){Text("Annuler")}})
        }
        OpalineHelp(text="Source : Frankfurter v2, taux de référence de banques centrales, pas une cotation garantie de votre banque. La tâche quotidienne dépend d’Android et du réseau. Sans taux utilisable, une opération en devise étrangère reste bloquée. Les taux déjà appliqués aux achats ne changent jamais.")
    }
}
