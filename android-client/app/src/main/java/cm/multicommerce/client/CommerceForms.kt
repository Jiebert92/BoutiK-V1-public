package cm.multicommerce.client

import androidx.compose.runtime.*
import androidx.compose.ui.text.input.KeyboardType

/** Values survive configuration changes with their session, never process death or logout. */
data class FormSpec(val title: String,val labels: List<String>,val defaults: List<String>,
    val keyboards: List<KeyboardType> = emptyList(),
    /** VF-2 : nature de saisie par champ (DATE = calendrier + JJ-MM-AAAA, MONEY = milliers groupés + devise). */
    val kinds: List<FieldKind> = emptyList(),
    /** Refonte, Chantier 0 (Charte M3) : choix énumérables par champ.
     * choices[i] non vide = le champ i est un SÉLECTEUR (paires
     * valeur enregistrée → libellé affiché), jamais un texte libre ;
     * la valeur échangée reste le code (ex. « CASH »), seul l'affichage
     * change (« Espèces »). Liste vide (défaut) = champ libre, comme avant. */
    val choices: List<List<Pair<String,String>>> = emptyList(),
    /** Refonte, Chantier 0 (Charte M2) : exemple/format par champ,
     * transmis à l'emplacement d'exemple des champs partagés. */
    val examples: List<String?> = emptyList(),
    val save: (List<String>)->Unit) {
    init {require(labels.size==defaults.size && labels.size in 1..30) {"FORM_FIELDS_INVALID"}}
    val values=mutableStateListOf<String>().apply {addAll(defaults)}
    var error by mutableStateOf("")
    var pending by mutableStateOf(false)
    fun clear() {
        values.indices.forEach {values[it]=""}
        error="";pending=false
    }
}
