package cm.multicommerce.client

data class FloorTableSelection(val table: String,val revision: Long,val session: String?,val sessionRevision: Long)

fun floorSelection(table: org.json.JSONObject,sessions: List<org.json.JSONObject>): FloorTableSelection {
    val session=sessions.firstOrNull {it.optString("table_id")==table.optString("id") && it.optString("status")=="OPEN"}
    return FloorTableSelection(table.getString("id"),table.getLong("revision"),session?.getString("id"),session?.getLong("revision") ?: -1L)
}
