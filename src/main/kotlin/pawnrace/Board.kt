package pawnrace

import kotlin.math.abs

class Board(val whiteGap: Int, val blackGap: Int){
    // Remember that the gaps are from 1..8 in a human readable format
    val grid:Array<Array<Piece?>> = Array(8){Array(8){null}}
    init {
        // Fill white pawns
        for (i in 0..7) {
            if (i != (whiteGap - 1)){
                grid[6][i] = Piece.WHITE
            }
        }

        for (i in 0..7) {
            if (i != (blackGap - 1)){
                grid[1][i] = Piece.BLACK
            }
        }
    }

    fun pieceAt(pos: Position): Piece? = grid[8 - pos.rank][pos.file - 1]

    fun positionsOf(piece: Piece): List<Position> {
        val positions = mutableListOf<Position>()
        for (i in 0..7) {
            for (j in 0..7) {
                if (grid[i][j] == piece){
                    positions.add(Position(j + 1, 8 - i))
                }
            }
        }

        return positions
    }
    /*
    fun isValidMove1(move: Move, lastMove: Move? = null): Boolean =
        // Doesn't include crazy checks
        // As moves generated to check for will already meet the crazy checks
        // Can add these other checks later

        when (move.type) {
            MoveType.PEACEFUL -> pieceAt(move.to) == null &&
                    (abs(move.to.rank - move.from.rank) == 1 ||
                            abs(move.to.rank - move.from.rank) == 2 &&
                            (move.from.rank == 2 && move.piece == Piece.WHITE ||
                            move.from.rank == 7 && move.piece == Piece.BLACK)
                            )
            MoveType.CAPTURE -> pieceAt(move.to) == move.piece.opposite()
            MoveType.EN_PASSANT -> false // Will do this later
        }
    */

    fun isValidMove(move: Move, lastMove: Move?): Boolean {
        if (move.to.file !in 1..8 || move.to.rank !in 1..8) return false

        val direction = if (move.piece == Piece.WHITE) 1 else -1
        val forwardOne = move.from.rank + direction
        val forwardTwo = move.from.rank + 2 * direction
        val targetPiece = pieceAt(move.to)

        return when (move.type) {

            MoveType.PEACEFUL -> {
                if (targetPiece != null) return false
                if (move.to.file == move.from.file && move.to.rank == forwardOne) return true
                if (move.to.file == move.from.file &&
                    move.to.rank == forwardTwo &&
                    (move.from.rank == 2 && move.piece == Piece.WHITE ||
                            move.from.rank == 7 && move.piece == Piece.BLACK)
                ) {
                    val midSquare = pieceAt(Position(move.from.file, forwardOne))
                    return midSquare == null
                }
                false
            }

            MoveType.CAPTURE -> {
                if (abs(move.to.file - move.from.file) != 1) return false
                if (move.to.rank != forwardOne) return false
                targetPiece == move.piece.opposite()
            }

            MoveType.EN_PASSANT -> {
                val lm = lastMove ?: return false
                if (lm.piece != move.piece.opposite()) return false
                if (abs(lm.to.rank - lm.from.rank) != 2) return false
                if (move.to.rank != lm.to.rank + direction) return false
                if (abs(move.to.file - move.from.file) != 1) return false
                if (move.to.file != lm.to.file) return false
                true
            }
        }
    }


    fun move(m: Move): Board {
        grid[8 - m.from.rank][m.from.file - 1] = null

        if (m.type == MoveType.EN_PASSANT) {
            val direction = if (m.piece == Piece.WHITE) 1 else -1
            val capturedRank = m.to.rank - direction

            // Removes the pawn being captured en-passant
            grid[8 - capturedRank][m.to.file - 1] = null
        }

        grid[8 - m.to.rank][m.to.file - 1] = m.piece

        return this
    }

    override fun toString(): String =
        buildString {
            for (i in 0..7) {
                var line = ""
                for (j in 0..7) {
                    when (grid[i][j]) {
                        Piece.WHITE -> {line += "W"}
                        Piece.BLACK -> {line += "B"}
                        else -> {line += "."}
                    }
                    if (j != 7) {
                        line += " "
                    }
                }
                appendLine(line)
            }
        }

    fun setPiece(pos: Position, piece: Piece?) {
        grid[8 - pos.rank][pos.file - 1] = piece
    }
}