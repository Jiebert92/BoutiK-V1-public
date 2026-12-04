package cm.multicommerce.client

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val salleNavy = Color(0xFF102B50)
internal val salleWood = Color(0xFFDA984A)
internal val salleIvory = Color(0xFFFFF1D7)

@Composable internal fun SalleArchitecture() {
    Canvas(Modifier.fillMaxSize()) {
        val u=size.width/960f
        drawRect(Brush.verticalGradient(listOf(Color(0xFFF9E5C5),Color(0xFFD8B18A))))
        val tile=60*u
        for(row in 0..(size.height/tile).toInt()) {
            for(col in 0..16) {
                val x=col*tile;val y=row*tile
                if((row+col)%2==0)drawRect(Color(0x13FFFFFF),Offset(x,y),Size(tile,tile))
                drawLine(Color(0x3583664A),Offset(x,y),Offset(x+tile,y),0.8f*u)
                drawLine(Color(0x3583664A),Offset(x,y),Offset(x,y+tile),0.8f*u)
            }
        }
        val edge=12*u
        drawRect(salleNavy,size=Size(size.width,edge))
        drawRect(salleNavy,Offset(0f,size.height-edge),Size(size.width,edge))
        drawRect(salleNavy,size=Size(edge,size.height))
        drawRect(salleNavy,Offset(size.width-edge,0f),Size(edge,size.height))
        for(i in 0..2) {
            val x=(108+300*i)*u
            drawRoundRect(Color(0xFF7DC0E0),Offset(x,2*u),Size(125*u,7*u),CornerRadius(3*u))
        }
        listOf(Offset(23*u,23*u),Offset(size.width-23*u,23*u),Offset(23*u,size.height-23*u),Offset(size.width-23*u,size.height-23*u)).forEach {p ->
            drawCircle(Color(0x77482C1C),11*u,p+Offset(2*u,3*u))
            drawCircle(Color(0xFF23654B),10*u,p)
            drawCircle(Color(0xFF7CAA60),4*u,p-Offset(2*u,2*u))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun SalleSummary(zone:String,tables:Int,seats:Int,editing:Boolean) {
    Surface(color=salleNavy,contentColor=Color.White,shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth()) {
        FlowRow(Modifier.padding(14.dp),horizontalArrangement=Arrangement.spacedBy(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Column {
                Text(if(editing)"CONFIGURATION" else "PLAN DE SALLE",color=Color(0xFFFFCB79),style=MaterialTheme.typography.labelSmall)
                Text(zone,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            }
            Text("$tables tables  •  $seats places",Modifier.padding(top=10.dp),style=MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable internal fun SalleCounter(label:String,value:Int,min:Int,max:Int,enabled:Boolean=true,change:(Int)->Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(label,style=MaterialTheme.typography.labelLarge)
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled=enabled && value>min,onClick={change(value-1)},modifier=Modifier.semantics {contentDescription="Diminuer : $label"}){Text("−")}
            Text(value.toString(),Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
            OutlinedButton(enabled=enabled && value<max,onClick={change(value+1)},modifier=Modifier.semantics {contentDescription="Augmenter : $label"}){Text("+")}
        }
    }
}

@Composable internal fun SalleFurniturePreview(label:String,capacity:Int,shape:FloorTableShape) {
    val seats=remember(capacity){FloorPlanLogic.seatAnchors(capacity)}
    BoxWithConstraints(Modifier.fillMaxWidth().height(166.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFF1D8B9)).semantics {contentDescription="Table $label, $capacity chaises numérotées"},contentAlignment=Alignment.Center) {
        val width=maxWidth;val height=maxHeight
        val topWidth=if(shape==FloorTableShape.ROUND || shape==FloorTableShape.SQUARE)92.dp else 132.dp
        val rim=if(shape==FloorTableShape.ROUND)CircleShape else RoundedCornerShape(13.dp)
        Box(Modifier.size(topWidth,80.dp).clip(rim).background(Brush.verticalGradient(listOf(Color(0xFFF0BD73),salleWood))).border(2.dp,Color(0xFFA2602C),rim),contentAlignment=Alignment.Center) {
            Text(label,Modifier.clip(CircleShape).background(salleNavy).padding(horizontal=10.dp,vertical=5.dp),color=Color.White,fontWeight=FontWeight.Bold,maxLines=1)
        }
        seats.forEachIndexed {index,(x,y) ->
            Box(Modifier.align(Alignment.TopStart).offset(width*(0.5f+(x-0.5).toFloat()*0.72f)-9.dp,height*(0.5f+(y-0.5).toFloat()*0.73f)-9.dp).size(18.dp).clip(CircleShape).background(salleIvory).border(1.dp,salleNavy,CircleShape),contentAlignment=Alignment.Center) {
                Text((index+1).toString(),color=salleNavy,fontSize=9.sp,fontWeight=FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun SalleInspector(tableId:String,label:String,capacity:Int,shape:FloorTableShape,active:Boolean,busy:Boolean,onSave:(Int,FloorTableShape)->Unit,onRename:()->Unit) {
    var draftCapacity by rememberSaveable(tableId,capacity){mutableIntStateOf(capacity)}
    var draftShape by rememberSaveable(tableId,shape.name){mutableStateOf(shape.name)}
    val selected=FloorTableShape.valueOf(draftShape)
    OpalineCard(Modifier.fillMaxWidth()) {
        Text("Table $label",style=MaterialTheme.typography.titleMedium)
        SalleFurniturePreview(label,draftCapacity,selected)
        SalleCounter("Chaises de cette table",draftCapacity,1,24,!active && !busy){draftCapacity=it}
        FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            listOf(FloorTableShape.ROUND to "Ronde",FloorTableShape.SQUARE to "Carrée",FloorTableShape.RECTANGLE to "Rectangle",FloorTableShape.LONG to "Longue").forEach {(key,title) ->
                FilterChip(selected==key,onClick={draftShape=key.name},label={Text(title)},enabled=!busy && !active)
            }
        }
        if(active)Text("Séance ouverte : la capacité permanente reste verrouillée.",style=MaterialTheme.typography.bodySmall)
        else Button(enabled=!busy && (draftCapacity!=capacity || selected!=shape),onClick={onSave(draftCapacity,selected)},modifier=Modifier.fillMaxWidth()){Text("Enregistrer la table")}
        TextButton(enabled=!busy && !active,onClick=onRename){Text("Nom et zone")}
    }
}
