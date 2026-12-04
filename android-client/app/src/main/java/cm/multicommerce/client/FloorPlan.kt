package cm.multicommerce.client

import java.time.Duration
import java.time.Instant

/** One order line as the floor plan needs it: which seat, how much, what state. */
data class FloorOrder(val seat: String, val quantity: Long, val price: Long, val status: String,val fixedAmount: Long?=null)

/** Display state of one seat, derived from its service record and its lines. */
enum class FloorSeatState { FREE, SEATED, ORDERED, SERVED }

/** Drawn shape of a table top, chosen from its capacity alone. */
enum class FloorTableShape { ROUND, SQUARE, RECTANGLE, LONG }

/**
 * Pure floor-plan rules (no Android, no JSON): seat labels, automatic table
 * naming and arrangement, position snapping, seat state and totals, seat
 * placement around a table, and the running clock text. Everything here is
 * covered by JVM unit tests.
 */
object FloorPlanLogic {
    /** "A" + 3 -> "A3". The seat number is 1-based. */
    fun seatLabel(tableLabel: String, seatNo: Int): String {
        require(seatNo >= 1) { "SECTOR_SEAT_RANGE" }
        return tableLabel + seatNo
    }

    /**
     * Labels for [count] new tables, skipping any label already in use.
     * Letters run A..Z then AA, AB...; numbers continue after the largest
     * existing number so a room never gets two tables with the same name.
     */
    fun generateLabels(existing: Collection<String>, count: Int, letters: Boolean): List<String> {
        if (count <= 0) return emptyList()
        val used = existing.toSet()
        val result = mutableListOf<String>()
        if (letters) {
            var index = 0
            while (result.size < count) {
                val label = letterLabel(index++)
                if (label !in used && label !in result) result.add(label)
            }
        } else {
            var next = (existing.mapNotNull { it.toIntOrNull() }.maxOrNull() ?: 0) + 1
            while (result.size < count) {
                val label = next++.toString()
                if (label !in used && label !in result) result.add(label)
            }
        }
        return result
    }

    private fun letterLabel(index: Int): String {
        var n = index
        val sb = StringBuilder()
        do {
            sb.append('A' + (n % 26))
            n = n / 26 - 1
        } while (n >= 0)
        return sb.reverse().toString()
    }

    /**
     * Positions (fx, fy as travel fractions in 0..1) for [newCount] new
     * tables, placed on the first free slots of a [columns]-wide grid so
     * generated tables never land on top of existing ones.
     */
    fun arrangeNew(existing: List<Pair<Double, Double>>, newCount: Int, columns: Int = 4): List<Pair<Double, Double>> {
        if (newCount <= 0) return emptyList()
        require(newCount<=60 && columns in 1..16) {"FLOOR_GENERATION_INVALID"}
        val result = mutableListOf<Pair<Double, Double>>()
        val candidates=(0 until columns*4).map {slotPosition(it,columns)}.filter {it.first in 0.0..1.0 && it.second in 0.0..1.0} +
            (0 until 256).map {slot -> (0.02+(slot%16)*0.064) to (0.02+(slot/16)*0.064)}
        for(candidate in candidates) {
            if(result.size==newCount)break
            val occupied=(existing+result).any {(x,y)->kotlin.math.abs(x-candidate.first)<0.04 && kotlin.math.abs(y-candidate.second)<0.04}
            if(!occupied)result.add(candidate)
        }
        require(result.size==newCount) {"FLOOR_PLAN_FULL"}

        return result
    }

    /** Grid slot position: columns across, rows stepping down the plan. */
    fun slotPosition(slot: Int, columns: Int = 4): Pair<Double, Double> {
        val col = slot % columns
        val row = slot / columns
        return (col * (1.0 / columns) + 0.02) to (row * 0.30 + 0.02)
    }

    /**
     * The position of a table document: the graphical fx/fy when present,
     * otherwise the legacy grid cell (x in 0..3, y in 0..2) projected onto
     * the same fraction space.
     */
    fun positionOf(fx: Double?, fy: Double?, legacyX: Int, legacyY: Int): Pair<Double, Double> =
        if (fx != null && fy != null) clampSnap(fx) to clampSnap(fy)
        else clampSnap(legacyX * 0.25 + 0.02) to clampSnap(legacyY * 0.30 + 0.02)

    /** Snap a travel fraction to a fine grid and keep it inside the plan. */
    fun clampSnap(value: Double, step: Double = 0.01): Double {
        val snapped = Math.round(value / step) * step
        return snapped.coerceIn(0.0, 1.0)
    }

    /** Lines of one seat that are still part of its running bill. */
    fun activeOrders(orders: List<FloorOrder>, seat: String): List<FloorOrder> =
        orders.filter { it.seat == seat && it.status != "CANCELLED" && it.status != "PAID" }

    /** The seat's display state: what the plan shows and colours. */
    fun seatState(recordStatus: String?, orders: List<FloorOrder>, seat: String): FloorSeatState {
        if (recordStatus == null || recordStatus == "DONE") return FloorSeatState.FREE
        val active = activeOrders(orders, seat)
        if (active.isEmpty()) return FloorSeatState.SEATED
        return if (active.all { it.status == "SERVED" }) FloorSeatState.SERVED else FloorSeatState.ORDERED
    }

    /** Running total of a seat's bill (settled lines excluded). */
    fun seatTotal(orders: List<FloorOrder>, seat: String): Long =
        activeOrders(orders, seat).sumOf { lineAmount(it.quantity, it.price) }

    /** Total of the lines that can be settled right now (status SERVED). */
    fun servedTotal(orders: List<FloorOrder>, seat: String): Long =
        orders.filter { it.seat == seat && it.status == "SERVED" }.sumOf { lineAmount(it.quantity, it.price) }

    /**
     * The drawn shape of a table, from its capacity only — a rule a
     * shopkeeper can predict: a small table for two is round, a family
     * table is square, then rectangles grow longer as seats are added.
     */
    fun tableShape(capacity: Int): FloorTableShape = when {
        capacity <= 2 -> FloorTableShape.ROUND
        capacity <= 4 -> FloorTableShape.SQUARE
        capacity <= 8 -> FloorTableShape.RECTANGLE
        else -> FloorTableShape.LONG
    }

    /**
     * One point of a table's perimeter, addressed by a single parameter
     * d in 0..4 walking clockwise from the top-left corner: 0..1 the top
     * edge left-to-right, 1..2 the right edge, 2..3 the bottom edge
     * right-to-left, 3..4 the left edge. Returned as fractions of the
     * rectangle (x across, y down). This parameter is also how a seat's
     * place around its table is stored (the "seatPos" array of the table
     * document) and, on a round table, it reads as an angle: d * 90°
     * clockwise from the top.
     */
    fun perimeterPoint(d: Double): Pair<Double, Double> {
        val p = ((d % 4.0) + 4.0) % 4.0
        return when {
            p < 1.0 -> p to 0.0
            p < 2.0 -> 1.0 to (p - 1.0)
            p < 3.0 -> (3.0 - p) to 1.0
            else -> 0.0 to (4.0 - p)
        }
    }

    /** Evenly spread perimeter parameters for [count] seats: the default arrangement. */
    fun defaultSeatParams(count: Int): List<Double> {
        if (count <= 0) return emptyList()
        val step = 4.0 / count
        return List(count) { index -> step / 2.0 + index * step }
    }

    /**
     * Seat anchor points around a table, as fractions of the table card
     * (x across, y down), walking the perimeter so seats spread evenly:
     * top edge left-to-right, right edge, bottom edge right-to-left, left.
     */
    fun seatAnchors(count: Int): List<Pair<Double, Double>> =
        defaultSeatParams(count).map { perimeterPoint(it) }

    /**
     * The arrangement to draw: the stored parameter of each seat when it
     * is usable (a finite number in 0..4), the evenly spread default
     * otherwise — per seat, so a shorter, longer or damaged stored array
     * never breaks the room.
     */
    fun resolveSeatParams(stored: List<Double>?, count: Int): List<Double> {
        val defaults = defaultSeatParams(count)
        if (stored == null) return defaults
        return defaults.mapIndexed { index, fallback ->
            val value = stored.getOrNull(index)
            if (value != null && value.isFinite() && value >= 0.0 && value < 4.0) value else fallback
        }
    }

    /**
     * Project a dropped point onto the perimeter: (x, y) are fractions
     * of the table top and may fall outside 0..1 (chairs orbit outside
     * the top). Each edge proposes its closest point; the nearest wins.
     * The result is snapped to 0.01 so stored arrangements stay tidy.
     */
    fun nearestPerimeterParam(x: Double, y: Double): Double {
        val cx = x.coerceIn(0.0, 1.0)
        val cy = y.coerceIn(0.0, 1.0)
        val candidates = listOf(
            cx to (cx to 0.0),
            (1.0 + cy) to (1.0 to cy),
            (3.0 - cx) to (cx to 1.0),
            (4.0 - cy) to (0.0 to cy)
        )
        val best = candidates.minByOrNull { (_, point) ->
            (x - point.first) * (x - point.first) + (y - point.second) * (y - point.second)
        }!!.first
        val snapped = Math.round(best / 0.01) * 0.01
        return if (snapped >= 4.0) 0.0 else snapped
    }

    /**
     * Perimeter parameter of a point dropped around a ROUND table:
     * (dx, dy) is the offset from the table's centre, y down. The top
     * of the circle is 0, the right 1, the bottom 2, the left 3.
     */
    fun roundParamFromPoint(dx: Double, dy: Double): Double {
        if (dx == 0.0 && dy == 0.0) return 0.0
        var angle = kotlin.math.atan2(dx, -dy)
        if (angle < 0) angle += 2.0 * Math.PI
        val snapped = Math.round(angle / (2.0 * Math.PI) * 4.0 / 0.01) * 0.01
        return if (snapped >= 4.0) 0.0 else snapped
    }

    /** How far a drawn chair turns (degrees, backrest outward) on a rectangular table. */
    fun seatRotationDegrees(param: Double): Float {
        val p = ((param % 4.0) + 4.0) % 4.0
        return when {
            p < 1.0 -> 0f
            p < 2.0 -> 90f
            p < 3.0 -> 180f
            else -> 270f
        }
    }

    /** How far a drawn chair turns (degrees, backrest outward) on a round table. */
    fun roundSeatRotationDegrees(param: Double): Float =
        ((((param % 4.0) + 4.0) % 4.0) * 90.0).toFloat()

    /** Human clock for a seat: "à l'instant", "12 min", "1 h 05", "2 h 30". */
    fun elapsedText(installedAtIso: String, now: Instant): String {
        val start = runCatching { Instant.parse(installedAtIso) }.getOrNull() ?: return ""
        val minutes = Duration.between(start, now).toMinutes()
        return when {
            minutes < 1 -> "à l'instant"
            minutes < 60 -> "$minutes min"
            else -> "${minutes / 60} h ${(minutes % 60).toString().padStart(2, '0')}"
        }
    }
}
