package cm.multicommerce.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class FloorPlanLogicTest {
    @Test fun seatLabelsFollowTableName() {
        assertEquals("A1", FloorPlanLogic.seatLabel("A", 1))
        assertEquals("A6", FloorPlanLogic.seatLabel("A", 6))
        assertEquals("12", FloorPlanLogic.seatLabel("1", 2))
        assertEquals("T3", FloorPlanLogic.seatLabel("T", 3))
    }

    @Test fun letterLabelsSkipUsedOnes() {
        assertEquals(listOf("A", "B", "C"), FloorPlanLogic.generateLabels(emptyList(), 3, true))
        assertEquals(listOf("C", "D"), FloorPlanLogic.generateLabels(listOf("A", "B"), 2, true))
        val many = FloorPlanLogic.generateLabels((0..25).map { FloorPlanLogic.generateLabels(emptyList(), 26, true)[it] }, 2, true)
        assertEquals(listOf("AA", "AB"), many)
    }

    @Test fun numberLabelsContinueAfterLargest() {
        assertEquals(listOf("1", "2"), FloorPlanLogic.generateLabels(emptyList(), 2, false))
        assertEquals(listOf("8", "9"), FloorPlanLogic.generateLabels(listOf("3", "7", "B"), 2, false))
    }

    @Test fun arrangedTablesAvoidExistingOnes() {
        val first = FloorPlanLogic.arrangeNew(emptyList(), 3)
        assertEquals(3, first.size)
        val more = FloorPlanLogic.arrangeNew(first, 2)
        assertEquals(2, more.size)
        assertTrue(more.none { candidate -> first.any { kotlin.math.abs(it.first - candidate.first) < 0.06 && kotlin.math.abs(it.second - candidate.second) < 0.10 } })
    }

    @Test fun legacyGridProjectsToFractions() {
        val (fx, fy) = FloorPlanLogic.positionOf(null, null, 2, 1)
        assertEquals(0.52, fx, 0.001)
        assertEquals(0.32, fy, 0.001)
        val (gx, gy) = FloorPlanLogic.positionOf(0.333, 0.9, 0, 0)
        assertEquals(0.33, gx, 0.001)
        assertEquals(0.9, gy, 0.001)
    }

    @Test fun snappingClampsInsidePlan() {
        assertEquals(0.0, FloorPlanLogic.clampSnap(-0.4), 0.0)
        assertEquals(1.0, FloorPlanLogic.clampSnap(1.7), 0.0)
        assertEquals(0.26, FloorPlanLogic.clampSnap(0.264), 0.001)
    }

    @Test fun seatStateFollowsRecordAndLines() {
        val seat = "A1"
        val ordered = listOf(FloorOrder(seat, 1000, 500, "ORDERED"))
        val served = listOf(FloorOrder(seat, 1000, 500, "SERVED"))
        val mixed = listOf(FloorOrder(seat, 1000, 500, "SERVED"), FloorOrder(seat, 1000, 500, "PREPARING"))
        assertEquals(FloorSeatState.FREE, FloorPlanLogic.seatState(null, ordered, seat))
        assertEquals(FloorSeatState.FREE, FloorPlanLogic.seatState("DONE", ordered, seat))
        assertEquals(FloorSeatState.SEATED, FloorPlanLogic.seatState("SEATED", emptyList(), seat))
        assertEquals(FloorSeatState.ORDERED, FloorPlanLogic.seatState("SEATED", ordered, seat))
        assertEquals(FloorSeatState.SERVED, FloorPlanLogic.seatState("ORDERED", served, seat))
        assertEquals(FloorSeatState.ORDERED, FloorPlanLogic.seatState("SERVED", mixed, seat))
        // Cancelled and paid lines no longer occupy the seat.
        val gone = listOf(FloorOrder(seat, 1000, 500, "CANCELLED"), FloorOrder(seat, 1000, 500, "PAID"))
        assertEquals(FloorSeatState.SEATED, FloorPlanLogic.seatState("SEATED", gone, seat))
        // Another seat's lines do not leak into this seat.
        assertEquals(FloorSeatState.SEATED, FloorPlanLogic.seatState("SEATED", listOf(FloorOrder("A2", 1000, 500, "ORDERED")), seat))
    }

    @Test fun seatTotalsExcludeSettledLines() {
        val orders = listOf(
            FloorOrder("A1", 2000, 500, "ORDERED"),
            FloorOrder("A1", 1000, 1500, "SERVED"),
            FloorOrder("A1", 1000, 9999, "PAID"),
            FloorOrder("A1", 1000, 9999, "CANCELLED"),
            FloorOrder("A2", 1000, 700, "SERVED")
        )
        assertEquals(2500L, FloorPlanLogic.seatTotal(orders, "A1"))
        assertEquals(1500L, FloorPlanLogic.servedTotal(orders, "A1"))
        assertEquals(700L, FloorPlanLogic.seatTotal(orders, "A2"))
    }

    @Test fun seatAnchorsSpreadAroundTable() {
        assertTrue(FloorPlanLogic.seatAnchors(0).isEmpty())
        val one = FloorPlanLogic.seatAnchors(1)
        assertEquals(1, one.size)
        val four = FloorPlanLogic.seatAnchors(4)
        assertEquals(4, four.size)
        // One anchor centred on each edge for four seats.
        assertEquals(0.5 to 0.0, four[0])
        assertEquals(1.0 to 0.5, four[1])
        assertEquals(0.5 to 1.0, four[2])
        assertEquals(0.0 to 0.5, four[3])
        val six = FloorPlanLogic.seatAnchors(6)
        assertEquals(6, six.size)
        assertTrue(six.all { it.first in 0.0..1.0 && it.second in 0.0..1.0 })
    }

    @Test fun tableShapeFollowsCapacity() {
        assertEquals(FloorTableShape.ROUND, FloorPlanLogic.tableShape(1))
        assertEquals(FloorTableShape.ROUND, FloorPlanLogic.tableShape(2))
        assertEquals(FloorTableShape.SQUARE, FloorPlanLogic.tableShape(3))
        assertEquals(FloorTableShape.SQUARE, FloorPlanLogic.tableShape(4))
        assertEquals(FloorTableShape.RECTANGLE, FloorPlanLogic.tableShape(5))
        assertEquals(FloorTableShape.RECTANGLE, FloorPlanLogic.tableShape(8))
        assertEquals(FloorTableShape.LONG, FloorPlanLogic.tableShape(9))
        assertEquals(FloorTableShape.LONG, FloorPlanLogic.tableShape(24))
    }

    @Test fun defaultParamsMatchSeatAnchors() {
        for (count in 1..12) {
            val params = FloorPlanLogic.defaultSeatParams(count)
            assertEquals(count, params.size)
            assertEquals(FloorPlanLogic.seatAnchors(count), params.map { FloorPlanLogic.perimeterPoint(it) })
        }
        assertTrue(FloorPlanLogic.defaultSeatParams(0).isEmpty())
    }

    @Test fun perimeterPointWalksClockwise() {
        assertEquals(0.0 to 0.0, FloorPlanLogic.perimeterPoint(0.0))
        assertEquals(0.5 to 0.0, FloorPlanLogic.perimeterPoint(0.5))
        assertEquals(1.0 to 0.5, FloorPlanLogic.perimeterPoint(1.5))
        assertEquals(0.5 to 1.0, FloorPlanLogic.perimeterPoint(2.5))
        assertEquals(0.0 to 0.5, FloorPlanLogic.perimeterPoint(3.5))
        // The parameter wraps: 4 is the top-left corner again.
        assertEquals(FloorPlanLogic.perimeterPoint(0.25), FloorPlanLogic.perimeterPoint(4.25))
        assertEquals(FloorPlanLogic.perimeterPoint(3.75), FloorPlanLogic.perimeterPoint(-0.25))
    }

    @Test fun storedArrangementWinsPerSeat() {
        val defaults = FloorPlanLogic.defaultSeatParams(4)
        assertEquals(defaults, FloorPlanLogic.resolveSeatParams(null, 4))
        assertEquals(defaults, FloorPlanLogic.resolveSeatParams(emptyList(), 4))
        val stored = listOf(0.1, 1.2, 2.3, 3.4)
        assertEquals(stored, FloorPlanLogic.resolveSeatParams(stored, 4))
        // A damaged entry falls back on its own default, the others stay.
        val damaged = FloorPlanLogic.resolveSeatParams(listOf(0.1, 9.9, Double.NaN, 3.4), 4)
        assertEquals(0.1, damaged[0], 0.0)
        assertEquals(defaults[1], damaged[1], 0.0)
        assertEquals(defaults[2], damaged[2], 0.0)
        assertEquals(3.4, damaged[3], 0.0)
        // A capacity change keeps the seats that still exist.
        assertEquals(listOf(0.1, 1.2), FloorPlanLogic.resolveSeatParams(stored, 2))
    }

    @Test fun droppedPointProjectsToNearestEdge() {
        // Above the top edge, centred: the top edge, mid-way.
        assertEquals(0.5, FloorPlanLogic.nearestPerimeterParam(0.5, -0.3), 0.001)
        // Far right of the right edge.
        assertEquals(1.5, FloorPlanLogic.nearestPerimeterParam(1.4, 0.5), 0.001)
        // Below the bottom edge, towards the left.
        assertEquals(2.75, FloorPlanLogic.nearestPerimeterParam(0.25, 1.3), 0.001)
        // Left of the left edge.
        assertEquals(3.5, FloorPlanLogic.nearestPerimeterParam(-0.2, 0.5), 0.001)
        // A point inside still lands on its nearest edge.
        assertEquals(0.5, FloorPlanLogic.nearestPerimeterParam(0.5, 0.1), 0.001)
        // The result always stays a usable parameter.
        val p = FloorPlanLogic.nearestPerimeterParam(-3.0, -3.0)
        assertTrue(p >= 0.0 && p < 4.0)
    }

    @Test fun roundTableParamReadsLikeAClock() {
        assertEquals(0.0, FloorPlanLogic.roundParamFromPoint(0.0, -10.0), 0.001)
        assertEquals(1.0, FloorPlanLogic.roundParamFromPoint(10.0, 0.0), 0.001)
        assertEquals(2.0, FloorPlanLogic.roundParamFromPoint(0.0, 10.0), 0.001)
        assertEquals(3.0, FloorPlanLogic.roundParamFromPoint(-10.0, 0.0), 0.001)
        assertEquals(0.5, FloorPlanLogic.roundParamFromPoint(10.0, -10.0), 0.001)
        assertEquals(0.0, FloorPlanLogic.roundParamFromPoint(0.0, 0.0), 0.0)
    }

    @Test fun chairRotationFacesOutward() {
        assertEquals(0f, FloorPlanLogic.seatRotationDegrees(0.5), 0.0f)
        assertEquals(90f, FloorPlanLogic.seatRotationDegrees(1.5), 0.0f)
        assertEquals(180f, FloorPlanLogic.seatRotationDegrees(2.5), 0.0f)
        assertEquals(270f, FloorPlanLogic.seatRotationDegrees(3.5), 0.0f)
        assertEquals(45f, FloorPlanLogic.roundSeatRotationDegrees(0.5), 0.0f)
        assertEquals(180f, FloorPlanLogic.roundSeatRotationDegrees(2.0), 0.0f)
    }

    @Test fun elapsedClockReadsNaturally() {
        val now = Instant.parse("2026-11-21T20:00:00Z")
        assertEquals("à l'instant", FloorPlanLogic.elapsedText("2026-11-21T19:59:40Z", now))
        assertEquals("12 min", FloorPlanLogic.elapsedText("2026-11-21T19:48:00Z", now))
        assertEquals("1 h 05", FloorPlanLogic.elapsedText("2026-11-21T18:55:00Z", now))
        assertEquals("2 h 30", FloorPlanLogic.elapsedText("2026-11-21T17:30:00Z", now))
        assertEquals("", FloorPlanLogic.elapsedText("not-a-date", now))
    }
}
