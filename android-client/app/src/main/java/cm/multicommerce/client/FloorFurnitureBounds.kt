package cm.multicommerce.client

import org.json.JSONObject

internal data class FloorDimensions(val width: Double,val height: Double,val shape: FloorTableShape) {
    val footprint: Double get()=FloorLayoutPolicy.footprint(width,height)
}
internal fun floorDimensionsForData(data:JSONObject): FloorDimensions {
    val capacity=data.optInt("capacity",0).coerceIn(0,24)
    val shape=runCatching {FloorTableShape.valueOf(data.optString("shape"))}.getOrDefault(FloorPlanLogic.tableShape(capacity))
    return when(shape) {
        FloorTableShape.ROUND -> FloorDimensions(96.0,96.0,shape)
        FloorTableShape.SQUARE -> FloorDimensions(100.0,100.0,shape)
        FloorTableShape.RECTANGLE -> FloorDimensions(144.0,100.0,shape)
        FloorTableShape.LONG -> FloorDimensions((132+(capacity-6).coerceAtLeast(0)*5).coerceAtMost(212).toDouble(),84.0,shape)
    }
}

internal fun floorCollisionZone(data:JSONObject)=data.optString("zone").ifBlank {"Salle"}.trim().lowercase(java.util.Locale.ROOT)
internal fun floorFurnitureBounds(data:JSONObject):FloorCollisionPolicy.Box {
    val pos=FloorPlanLogic.positionOf(data.optDouble("fx").takeIf {it.isFinite()},data.optDouble("fy").takeIf {it.isFinite()},data.optInt("x"),data.optInt("y"))
    return FloorCollisionPolicy.box(pos.first,pos.second,floorDimensionsForData(data).footprint)
}
