package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Country suggests currency and prefix; neither becomes an immutable constraint. */
@Composable fun InternationalFields(country: String,currency: String,phone: String,
    onCountry: (String)->Unit,onCurrency: (String)->Unit,onPhone: (String)->Unit,currencyEditable: Boolean=true) {
    AccessChoice("Pays du partenaire *",listOf("" to "Choisir un pays")+CountryPresets.countries.map {it.name to it.name},country) {name ->
        val previous=CountryPresets.countries.firstOrNull {it.name==country || it.iso==country}
        val next=CountryPresets.countries.firstOrNull {it.name==name || it.iso==name}
        onCountry(name)
        if(next!=null) {
            onCurrency(next.currencyCode)
            val local=if(previous!=null && phone.startsWith(previous.dial))phone.removePrefix(previous.dial) else phone
            onPhone(next.dial+local.filter {it.isDigit() || it==' ' || it=='-' || it=='(' || it==')'})
        }
    }
    if(currencyEditable)AccessChoice("Monnaie de travail",listOf("" to "Choisir une monnaie")+CountryPresets.currencies.map {it.code to "${it.code} · ${it.label}"},currency,onCurrency)
    else Text("Monnaie automatique : ${currency.ifBlank {"Choisir un pays"}}")
    val dial=CountryPresets.countries.firstOrNull {it.name==country || it.iso==country}?.dial.orEmpty()
    val national=if(dial.isNotBlank() && phone.startsWith(dial))phone.removePrefix(dial) else phone
    androidx.compose.material3.OutlinedTextField(
        value=national,onValueChange={raw ->
            val entered=raw.trim()
            val local=if(dial.isNotBlank() && entered.startsWith(dial))entered.removePrefix(dial) else entered
            onPhone(dial+local.filter {it.isDigit() || it==' ' || it=='-' || it=='(' || it==')'}.take(24))
        },label={Text("Téléphone international *")},prefix={Text(dial)},
        singleLine=true,modifier=Modifier.fillMaxWidth(),
        keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Phone))
}

@Composable fun InternationalCustomerDialog(busy: Boolean,onDismiss: ()->Unit,onSave: (String,String,String,String)->Unit) {
    var name by remember {mutableStateOf("")};var country by remember {mutableStateOf("")}
    var currency by remember {mutableStateOf("")};var phone by remember {mutableStateOf("")}
    OpalineDialog(onDismissRequest={if(!busy)onDismiss()},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_162e128fe79e))},text={
        Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            FormSubsection("Client","Identité",1)
            OpalineField(name,{name=it},"Nom ou raison sociale")
            FormSubsection("Client","Coordonnées et monnaie",2)
            InternationalFields(country,currency,phone,{country=it},{currency=it},{phone=it})
        }
    },confirmButton={Button(enabled=!busy && name.isNotBlank() && country.isNotBlank() && currency.isNotBlank(),onClick={onSave(name.trim(),phone.trim(),country,currency)}){Text(androidx.compose.ui.res.stringResource(R.string.ui_9020f117b3fb))}},
        dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text(androidx.compose.ui.res.stringResource(R.string.ui_46ad3916f6a0))}})
}
