package cm.multicommerce.client

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable internal fun isWorkbenchTablet():Boolean = ViewportPolicy.tabletForm(LocalConfiguration.current.smallestScreenWidthDp)

@Composable internal fun tabletWorkbenchMode(): Int = ViewportPolicy.workbench(
    LocalOpalineWindowWidth.current.value.toDouble(), LocalOpalineWindowHeight.current.value.toDouble(),
    LocalDensity.current.fontScale.toDouble(), LocalConfiguration.current.smallestScreenWidthDp.toDouble())

// The business state is hoisted by the caller. Only the placement of these slots changes.
@Composable internal fun TabletListDetail(mode:Int, selected:Boolean, hint:String,
    list:@Composable ()->Unit, detail:@Composable ()->Unit) {
    if(mode==2) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(0.42f),verticalArrangement=Arrangement.spacedBy(10.dp)) { list() }
            Column(Modifier.weight(0.58f),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                if(selected)detail() else OpalineHelp(text=hint)
            }
        }
    } else if(selected)detail() else list()
}

@Composable internal fun TabletEditorWindow(onDismiss:()->Unit,title:@Composable ()->Unit,
    body:@Composable (Boolean)->Unit, actions:@Composable ()->Unit) {
    Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(20.dp)) {
            val split=ViewportPolicy.workbench(maxWidth.value.toDouble().coerceAtMost(1180.0),
                maxHeight.value.toDouble(),LocalDensity.current.fontScale.toDouble(),
                LocalConfiguration.current.smallestScreenWidthDp.toDouble())==2
            Surface(Modifier.align(androidx.compose.ui.Alignment.Center).widthIn(max=1180.dp).fillMaxWidth().fillMaxHeight(),
                shape=MaterialTheme.shapes.extraLarge) {
                Column(Modifier.fillMaxSize().padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    title()
                    HorizontalDivider()
                    Box(Modifier.weight(1f).fillMaxWidth()) {body(split)}
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp,androidx.compose.ui.Alignment.End)) {actions()}
                }
            }
        }
    }
}
