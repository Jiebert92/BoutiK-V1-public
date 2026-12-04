package cm.multicommerce.client

enum class LifecycleState { DRAFT, SAVED_UNUSED, HISTORICAL, ACTIVE_CRITICAL }
enum class DeletionMode { DISCARD, ARCHIVE, CANCEL, WITHDRAW, BLOCKED }
enum class DeletionRisk { LOW, MEDIUM, HIGH, CRITICAL }

data class DependencySummary(
    val movements:Int=0,val documents:Int=0,val children:Int=0,val activeLinks:Int=0,val amount:Long=0L
) {
    val hasHistory get()=movements>0 || documents>0 || amount>0L
    val hasActive get()=activeLinks>0
}

data class DeletionDecision(
    val mode:DeletionMode,val risk:DeletionRisk,val requiresReason:Boolean,val restorable:Boolean,
    val title:String,val message:String
)

object DeletionPolicy {
    fun decide(label:String,state:LifecycleState,deps:DependencySummary=DependencySummary()):DeletionDecision = when {
        state==LifecycleState.DRAFT -> DeletionDecision(DeletionMode.DISCARD,DeletionRisk.LOW,false,false,"Retirer $label ?","Cet élément n'est pas encore enregistré. Il sera retiré du brouillon.")
        deps.hasActive || state==LifecycleState.ACTIVE_CRITICAL -> DeletionDecision(DeletionMode.BLOCKED,DeletionRisk.CRITICAL,true,false,"Action impossible","$label est utilisé par une opération active. Fermez, transférez ou terminez cette opération avant de le retirer.")
        deps.hasHistory || state==LifecycleState.HISTORICAL -> DeletionDecision(DeletionMode.ARCHIVE,DeletionRisk.HIGH,true,true,"Archiver $label ?","L'élément ne sera plus proposé pour de nouvelles opérations. Les achats, ventes, factures, stocks et autres traces historiques restent conservés.")
        else -> DeletionDecision(DeletionMode.ARCHIVE,DeletionRisk.MEDIUM,false,true,"Supprimer $label ?","L'élément sera retiré des choix actifs et pourra être restauré depuis Paramètres > Éléments supprimés.")
    }
}
