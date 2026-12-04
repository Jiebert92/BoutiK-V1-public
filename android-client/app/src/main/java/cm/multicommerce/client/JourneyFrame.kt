package cm.multicommerce.client

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable fun JourneyFrame(title: String,steps: List<String>,page: Int,busy: Boolean,
    nextEnabled: Boolean=true,error: String="",onBack: ()->Unit,onNext: ()->Unit,onClose: ()->Unit,
    nextLabel: String=if(page==steps.lastIndex)"Enregistrer" else "Continuer",
    closeMessage: String="Les fiches déjà créées sont conservées. Une saisie non enregistrée peut être perdue en quittant ce parcours.",
    preserveTopBar:Boolean=false,
    summary: @Composable ColumnScope.()->Unit={},content: @Composable ColumnScope.()->Unit) {
    val width=LocalConfiguration.current.screenWidthDp
    val tabletForm=isWorkbenchTablet()
    val reserve=if(preserveTopBar)64.dp else 0.dp
    var confirmClose by remember {mutableStateOf(false)}
    fun close(){if(!busy)confirmClose=true}
    BackHandler {if(!busy){if(page>0)onBack() else close()}}
    Dialog(onDismissRequest={close()},properties=DialogProperties(usePlatformDefaultWidth=false,dismissOnBackPress=false)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(top=reserve).padding(if((!tabletForm || width<600) && !preserveTopBar)0.dp else if((!tabletForm || width<600))8.dp else 24.dp),contentAlignment=Alignment.Center) {
            val expanded=tabletForm && ViewportPolicy.twoPanels(maxWidth.value.toDouble().coerceAtMost(1120.0),maxHeight.value.toDouble(),
                androidx.compose.ui.platform.LocalDensity.current.fontScale.toDouble())
            Surface(Modifier.widthIn(max=1120.dp).fillMaxWidth().fillMaxHeight(if((!tabletForm || width<600))1f else 0.96f),
                shape=RoundedCornerShape(if((!tabletForm || width<600) && !preserveTopBar)0.dp else 24.dp),color=MaterialTheme.colorScheme.surface,
                border=if((!tabletForm || width<600))null else BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text(title,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                        TextButton(enabled=!busy,onClick={close()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_711e5f2e198d))}
                    }
                    Text("Étape ${page+1} sur ${steps.size} · ${steps[page]}",style=MaterialTheme.typography.titleSmall,modifier=Modifier.padding(horizontal=16.dp,vertical=6.dp))
                    LinearProgressIndicator(progress={((page+1).toFloat()/steps.size)},modifier=Modifier.fillMaxWidth())
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        key(page) {
                            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
                        }
                        if(expanded) {
                            VerticalDivider()
                            Column(Modifier.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                Text(androidx.compose.ui.res.stringResource(R.string.ui_f40d9f5bf883),style=MaterialTheme.typography.titleMedium)
                                summary()
                                HorizontalDivider()
                                steps.forEachIndexed {index,label -> Text("${index+1}. $label",color=if(index==page)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)}
                            }
                        }
                    }
                    if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(16.dp).semantics {liveRegion=LiveRegionMode.Polite})
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth().padding(12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(enabled=!busy,onClick={if(page>0)onBack() else close()},modifier=Modifier.weight(1f).heightIn(min=48.dp)){Text(if(page>0)"Retour" else "Annuler")}
                        Button(enabled=!busy && nextEnabled,onClick=onNext,modifier=Modifier.weight(1.4f).heightIn(min=48.dp)){Text(if(busy)"Enregistrement…" else nextLabel)}
                    }
                }
            }
        }
        if(confirmClose)AlertDialog(onDismissRequest={confirmClose=false},title={Text(androidx.compose.ui.res.stringResource(R.string.ui_83b9a14e0f88))},text={Text(closeMessage)},confirmButton={TextButton(onClick={confirmClose=false;onClose()}){Text(androidx.compose.ui.res.stringResource(R.string.ui_4974161dd854))}},dismissButton={TextButton(onClick={confirmClose=false}){Text(androidx.compose.ui.res.stringResource(R.string.ui_c37ffafde140))}})
    }
}
