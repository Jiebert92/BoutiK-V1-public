package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable internal fun DeletionConfirmDialog(decision:DeletionDecision,label:String,onDismiss:()->Unit,onConfirm:(String)->Unit) {
    var reason by remember {mutableStateOf("")}
    OpalineDialog(onDismissRequest=onDismiss,title={Text(decision.title)},text={
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            val risk=when(decision.risk){DeletionRisk.LOW->"Faible";DeletionRisk.MEDIUM->"Modérée";DeletionRisk.HIGH->"Élevée";DeletionRisk.CRITICAL->"Critique"}
            AssistChip(onClick={},label={Text("Criticité : $risk")})
            Text(decision.message)
            if(decision.restorable)Text("Cette action est journalisée et restaurable lorsqu'aucune règle métier ne l'interdit.",style=MaterialTheme.typography.bodySmall)
            if(decision.requiresReason)OpalineField(reason,{reason=it},"Motif obligatoire")
        }
    },confirmButton={
        if(decision.mode!=DeletionMode.BLOCKED)Button(enabled=!decision.requiresReason || reason.trim().isNotEmpty(),onClick={onConfirm(reason.trim())}){Text(when(decision.mode){DeletionMode.DISCARD->"Retirer";DeletionMode.ARCHIVE->"Archiver";DeletionMode.CANCEL->"Annuler";DeletionMode.WITHDRAW->"Retirer";else->"Continuer"})}
    },dismissButton={TextButton(onClick=onDismiss){Text(if(decision.mode==DeletionMode.BLOCKED)"Fermer" else "Conserver")}})
}
