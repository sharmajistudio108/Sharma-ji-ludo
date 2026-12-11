package com.example.ludo

data class BoardCoord(val col: Float, val row: Float)

/**
 * Exact 15x15 Ludo board geometry mapping.
 * Each cell coordinate (col, row) has top-left origin (0..14, 0..14),
 * and BoardCoord returns the center in grid units (e.g., col + 0.5f, row + 0.5f).
 */
object LudoBoardGeometry {

    val SAFE_GLOBAL_INDICES: Set<Int> = setOf(0, 8, 13, 21, 26, 34, 39, 47)
    val STAR_GLOBAL_INDICES: Set<Int> = setOf(8, 21, 34, 47)

    // 52 outer clockwise squares starting at RED start (1, 6)
    val OUTER_TRACK: List<Pair<Int, Int>> = listOf(
        1 to 6, 2 to 6, 3 to 6, 4 to 6, 5 to 6,       // 0..4   (0 = RED START)
        6 to 5, 6 to 4, 6 to 3, 6 to 2, 6 to 1, 6 to 0, // 5..10 (8 = STAR)
        7 to 0,                                         // 11
        8 to 0,                                         // 12
        8 to 1, 8 to 2, 8 to 3, 8 to 4, 8 to 5,         // 13..17 (13 = GREEN START)
        9 to 6, 10 to 6, 11 to 6, 12 to 6, 13 to 6, 14 to 6, // 18..23 (21 = STAR)
        14 to 7,                                        // 24
        14 to 8,                                        // 25
        13 to 8, 12 to 8, 11 to 8, 10 to 8, 9 to 8,     // 26..30 (26 = YELLOW START)
        8 to 9, 8 to 10, 8 to 11, 8 to 12, 8 to 13, 8 to 14, // 31..36 (34 = STAR)
        7 to 14,                                        // 37
        6 to 14,                                        // 38
        6 to 13, 6 to 12, 6 to 11, 6 to 10, 6 to 9,     // 39..43 (39 = BLUE START)
        5 to 8, 4 to 8, 3 to 8, 2 to 8, 1 to 8, 0 to 8, // 44..49 (47 = STAR)
        0 to 7,                                         // 50
        0 to 6,                                         // 51
    )

    private val HOME_STRETCHES: Map<Int, List<Pair<Int, Int>>> = mapOf(
        0 to listOf(1 to 7, 2 to 7, 3 to 7, 4 to 7, 5 to 7),       // RED
        1 to listOf(7 to 1, 7 to 2, 7 to 3, 7 to 4, 7 to 5),       // GREEN
        2 to listOf(13 to 7, 12 to 7, 11 to 7, 10 to 7, 9 to 7),   // YELLOW
        3 to listOf(7 to 13, 7 to 12, 7 to 11, 7 to 10, 7 to 9),   // BLUE
    )

    private val BASE_YARD_SLOTS: Map<Int, List<BoardCoord>> = mapOf(
        0 to listOf(BoardCoord(1.8f, 1.8f), BoardCoord(4.2f, 1.8f), BoardCoord(1.8f, 4.2f), BoardCoord(4.2f, 4.2f)),
        1 to listOf(BoardCoord(10.8f, 1.8f), BoardCoord(13.2f, 1.8f), BoardCoord(10.8f, 4.2f), BoardCoord(13.2f, 4.2f)),
        2 to listOf(BoardCoord(10.8f, 10.8f), BoardCoord(13.2f, 10.8f), BoardCoord(10.8f, 13.2f), BoardCoord(13.2f, 13.2f)),
        3 to listOf(BoardCoord(1.8f, 10.8f), BoardCoord(4.2f, 10.8f), BoardCoord(1.8f, 13.2f), BoardCoord(4.2f, 13.2f)),
    )

    private val FINISHED_CENTER_SLOTS: Map<Int, BoardCoord> = mapOf(
        0 to BoardCoord(6.45f, 7.5f),
        1 to BoardCoord(7.5f, 6.45f),
        2 to BoardCoord(8.55f, 7.5f),
        3 to BoardCoord(7.5f, 8.55f),
    )

    fun toGlobalTrackIndex(seat: Int, relativePos: Int): Int? {
        if (relativePos !in 0..50) return null
        val start = PlayerColor.fromSeat(seat).startGlobalIndex
        return (start + relativePos) % 52
    }

    fun isSafePosition(seat: Int, relativePos: Int): Boolean {
        if (relativePos in 51..56) return true
        val global = toGlobalTrackIndex(seat, relativePos) ?: return false
        return global in SAFE_GLOBAL_INDICES
    }

    fun coordForToken(seat: Int, tokenIdx: Int, relativePos: Int): BoardCoord {
        return when {
            relativePos < 0 -> BASE_YARD_SLOTS[seat]?.getOrNull(tokenIdx) ?: BoardCoord(2f, 2f)
            relativePos in 0..50 -> {
                val global = toGlobalTrackIndex(seat, relativePos) ?: 0
                val (c, r) = OUTER_TRACK[global]
                BoardCoord(c + 0.5f, r + 0.5f)
            }
            relativePos in 51..55 -> {
                val stretch = HOME_STRETCHES[seat] ?: emptyList()
                val (c, r) = stretch.getOrElse(relativePos - 51) { 7 to 7 }
                BoardCoord(c + 0.5f, r + 0.5f)
            }
            else -> FINISHED_CENTER_SLOTS[seat] ?: BoardCoord(7.5f, 7.5f)
        }
    }
}
