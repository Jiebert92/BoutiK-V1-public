package cm.multicommerce.client

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Fixed logical world + bounded scroll camera. No pinch required, no DB writes. */
@Composable fun FloorViewport(roomKey: String,height: Dp,focusX: Double?,focusY: Double?,content: @Composable (Dp,Dp)->Unit) {
 val scope=rememberCoroutineScope();val density=LocalDensity.current
 var zoomValue by rememberSaveable(roomKey){mutableFloatStateOf(0f)}
 val horizontal=key(roomKey){rememberScrollState()};val vertical=key(roomKey){rememberScrollState()}
 val worldWidth=ViewportPolicy.WORLD_WIDTH.toFloat().dp;val worldHeight=ViewportPolicy.WORLD_HEIGHT.toFloat().dp
 BoxWithConstraints(Modifier.fillMaxWidth()) {
  val viewportWidth=maxWidth;val viewportHeight=height.coerceIn(180.dp,560.dp)
  val fit=ViewportPolicy.fit(viewportWidth.value.toDouble(),viewportHeight.value.toDouble()).toFloat()
  val zoom=if(zoomValue<=0f)fit else ViewportPolicy.zoom(zoomValue.toDouble()).toFloat()
  fun move(dx: Float,dy: Float){scope.launch {horizontal.scrollTo((horizontal.value+with(density){dx.dp.toPx()}).toInt().coerceIn(0,horizontal.maxValue));vertical.scrollTo((vertical.value+with(density){dy.dp.toPx()}).toInt().coerceIn(0,vertical.maxValue))}}
  fun origin(){scope.launch{horizontal.scrollTo(0);vertical.scrollTo(0)}}
  Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
    OutlinedButton(enabled=zoom>0.25f,onClick={zoomValue=ViewportPolicy.zoom(zoom/1.25).toFloat()},modifier=Modifier.weight(1f).heightIn(min=48.dp).testTag("floor-zoom-out")){Text(stringResource(R.string.b56_zoom_out))}
    Text("${(zoom*100).toInt()} %",Modifier.align(Alignment.CenterVertically).testTag("floor-zoom-level").semantics{liveRegion=LiveRegionMode.Polite})
    OutlinedButton(enabled=zoom<3f,onClick={zoomValue=ViewportPolicy.zoom(zoom*1.25).toFloat()},modifier=Modifier.weight(1f).heightIn(min=48.dp).testTag("floor-zoom-in")){Text(stringResource(R.string.b56_zoom_in))}
   }
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
    TextButton(onClick={zoomValue=0f;origin()},modifier=Modifier.weight(1f).heightIn(min=48.dp)){Text(stringResource(R.string.b56_fit))}
    TextButton(onClick={zoomValue=1f;origin()},modifier=Modifier.weight(1f).heightIn(min=48.dp)){Text(stringResource(R.string.b56_reset))}
    TextButton(enabled=focusX!=null&&focusY!=null,onClick={scope.launch {
     val x=with(density){ViewportPolicy.center(focusX ?: 0.5,worldWidth.value.toDouble(),viewportWidth.value.toDouble(),zoom.toDouble()).toFloat().dp.toPx()}.toInt()
     val y=with(density){ViewportPolicy.center(focusY ?: 0.5,worldHeight.value.toDouble(),viewportHeight.value.toDouble(),zoom.toDouble()).toFloat().dp.toPx()}.toInt()
     horizontal.scrollTo(x.coerceIn(0,horizontal.maxValue));vertical.scrollTo(y.coerceIn(0,vertical.maxValue))
    }},modifier=Modifier.weight(1f).heightIn(min=48.dp)){Text(stringResource(R.string.b56_center))}
   }
   Text(stringResource(R.string.b56_camera_help),style=MaterialTheme.typography.bodySmall)
   Box(Modifier.fillMaxWidth().height(viewportHeight).clip(RoundedCornerShape(14.dp))
    .background(MaterialTheme.colorScheme.surfaceVariant).border(1.dp,MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(14.dp))
    .testTag("floor-viewport").horizontalScroll(horizontal).verticalScroll(vertical)) {
    Box(Modifier.requiredSize(worldWidth*zoom,worldHeight*zoom)) {
     Box(Modifier.wrapContentSize(Alignment.TopStart,unbounded=true).requiredSize(worldWidth,worldHeight)
      .graphicsLayer {scaleX=zoom;scaleY=zoom;transformOrigin=TransformOrigin(0f,0f)}) {content(worldWidth,worldHeight)}
    }
   }
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
    TextButton(enabled=horizontal.value>0,onClick={move(-160f,0f)},modifier=Modifier.weight(1f).heightIn(min=48.dp)){Text(stringResource(R.string.b56_left))}
    TextButton(enabled=vertical.value>0,onClick={move(0f,-160f)},modifier=Modifier.weight(1f).heightIn(min=48.dp)){Text(stringResource(R.string.b56_up))}
    TextButton(enabled=vertical.value<vertical.maxValue,onClick={move(0f,160f)},modifier=Modifier.weight(1f).heightIn(min=48.dp)){Text(stringResource(R.string.b56_down))}
    TextButton(enabled=horizontal.value<horizontal.maxValue,onClick={move(160f,0f)},modifier=Modifier.weight(1f).heightIn(min=48.dp)){Text(stringResource(R.string.b56_right))}
   }
  }
 }
}
