package pawnrace

import kotlin.math.abs

class Bitboard(
    var whitePawns: Long,
    var blackPawns: Long,
    var whiteToMove: Boolean = true,
    var epSquare: Int = -1, // Square behind a double push, where en-passant capture would move to (0..63)
) {
    companion object {
        const val RANK1_FULL = 0xFFL
        const val RANK8_FULL = RANK1_FULL shl 56

        const val RANK2_FULL: Long = RANK1_FULL shl 8
        const val RANK7_FULL: Long = RANK1_FULL shl 48

        const val RANK3_FULL = RANK1_FULL shl 16
        const val RANK6_FULL = RANK1_FULL shl 40

        const val FILE_A = 0x0101010101010101L
        const val FILE_H = FILE_A shl 7

        // Uses pos.file and pos.rank and returns the square index (0..63)
        fun positionToSquare(pos: Position): Int = (pos.rank - 1) * 8 + (pos.file - 1)

        // Takes a square index (0..63) and returns the position (in terms of file and rank)
        fun squareToPosition(sq: Int): Position = Position((sq % 8) + 1, (sq / 8) + 1)

        // whiteGap, blackGap are 1..8, returns starting bitboard
        fun fromGaps(whiteGap: Int, blackGap: Int): Bitboard =
            Bitboard(punchGap(whiteGap, 2, RANK2_FULL), punchGap(blackGap, 7, RANK7_FULL))

        private fun punchGap(file: Int, rank: Int, pawns: Long): Long {
            val mask: Long = (1L shl positionToSquare(Position(file, rank))).inv()
            return pawns and mask
        }

    }

    private fun addMovesFromBitboard(
        pieces: Long,
        delta: Int,
        piece: Piece,
        type: MoveType,
        out: MutableList<Move>
    ) {
        var targets = pieces
        while (targets != 0L) {
            val toIndex = targets.countTrailingZeroBits()
            val fromIndex = toIndex - delta
            out.add(Move(piece, squareToPosition(fromIndex), squareToPosition(toIndex), type))
            targets = targets and (targets - 1) // Clears lowest 1 bit (no shifting)
        }
    }

    private fun generateWhiteMoves(): List<Move> {
        val emptyMask: Long = (whitePawns or blackPawns).inv()
        val moves: MutableList<Move> = mutableListOf()
        val pieceType: Piece = Piece.WHITE

        val singlePushes = (whitePawns shl 8) and emptyMask
        addMovesFromBitboard(singlePushes, 8, pieceType, MoveType.PEACEFUL, moves)

        // and with RANK3_FULL ensures we only double push from starting rank
        val doublePushes = ((singlePushes and RANK3_FULL) shl 8) and emptyMask
        addMovesFromBitboard(doublePushes, 16, pieceType, MoveType.PEACEFUL, moves)

        // leftCaptures = captures moving left
        val leftCaptures = ((whitePawns and FILE_A.inv()) shl 7) and blackPawns
        addMovesFromBitboard(leftCaptures, 7, pieceType, MoveType.CAPTURE, moves)

        val rightCaptures = ((whitePawns and FILE_H.inv()) shl 9) and blackPawns
        addMovesFromBitboard(rightCaptures, 9, pieceType, MoveType.CAPTURE, moves)

        if (epSquare != -1) {
            val epBit = 1L shl epSquare
            val leftEpCapture = ((whitePawns and FILE_A.inv()) shl 7) and epBit
            addMovesFromBitboard(leftEpCapture, 7, pieceType, MoveType.EN_PASSANT, moves)

            val rightEpCapture = ((whitePawns and FILE_H.inv()) shl 9) and epBit
            addMovesFromBitboard(rightEpCapture, 9, pieceType, MoveType.EN_PASSANT, moves)
        }

        return moves

    }

    private fun generateBlackMoves(): List<Move> {
        val emptyMask: Long = (whitePawns or blackPawns).inv()
        val moves: MutableList<Move> = mutableListOf()
        val pieceType: Piece = Piece.BLACK

        val singlePushes = (blackPawns ushr 8) and emptyMask
        addMovesFromBitboard(singlePushes, -8, pieceType, MoveType.PEACEFUL, moves)

        // and with RANK6_FULL ensures we only double push from starting rank
        val doublePushes = ((singlePushes and RANK6_FULL) ushr 8) and emptyMask
        addMovesFromBitboard(doublePushes, -16, pieceType, MoveType.PEACEFUL, moves)

        // leftCaptures = captures moving left (white's perspective left)
        val leftCaptures = ((blackPawns and FILE_A.inv()) ushr 9) and whitePawns
        addMovesFromBitboard(leftCaptures, -9, pieceType, MoveType.CAPTURE, moves)

        val rightCaptures = ((blackPawns and FILE_H.inv()) ushr 7) and whitePawns
        addMovesFromBitboard(rightCaptures, -7, pieceType, MoveType.CAPTURE, moves)

        if (epSquare != -1) {
            val epBit = 1L shl epSquare
            val leftEpCapture = ((blackPawns and FILE_A.inv()) ushr 9) and epBit
            addMovesFromBitboard(leftEpCapture, -9, pieceType, MoveType.EN_PASSANT, moves)

            val rightEpCapture = ((blackPawns and FILE_H.inv()) ushr 7) and epBit
            addMovesFromBitboard(rightEpCapture, -7, pieceType, MoveType.EN_PASSANT, moves)
        }

        return moves

    }

    fun generateMoves(): List<Move> {
        return if (whiteToMove) {
            generateWhiteMoves()
        } else {
            generateBlackMoves()
        }
    }

    fun copy(): Bitboard {
        return Bitboard(whitePawns, blackPawns, whiteToMove, epSquare)
    }

    fun makeMove(move: Move){
        if ((move.piece == Piece.WHITE) != whiteToMove){
            throw IllegalArgumentException("Move colour passed doesn't match board state")
        }
        val fromIndex = positionToSquare(move.from)
        val toIndex = positionToSquare(move.to)

        // Mask with 1s in just fromIndex and toIndex squares
        val moveMask = (1L shl fromIndex) or (1L shl toIndex)

        var playerPawns: Long
        var opponentPawns: Long
        if (move.piece == Piece.WHITE){
            playerPawns = whitePawns
            opponentPawns = blackPawns
        } else{
            playerPawns = blackPawns
            opponentPawns = whitePawns
        }

        // Moving the pawn
        playerPawns = playerPawns xor moveMask


        // Removing captured pawns
        if (move.type == MoveType.CAPTURE){
            opponentPawns = opponentPawns xor (1L shl toIndex)
        }
        else if (move.type == MoveType.EN_PASSANT){
            // For en-pessant, captured pawn is behind the square we moved to
            if (move.piece == Piece.WHITE){
                opponentPawns = opponentPawns xor (1L shl (toIndex - 8))
            } else{
                opponentPawns = opponentPawns xor (1L shl (toIndex + 8))
            }
        }

        if (move.piece == Piece.WHITE){
            whitePawns = playerPawns
            blackPawns = opponentPawns
        } else{
            whitePawns = opponentPawns
            blackPawns = playerPawns
        }

        // When we double push, we need to update epSquare. If no double push, we reset epSquare to -1
        if (abs(toIndex - fromIndex) == 16){
            epSquare = (fromIndex + toIndex) / 2
        } else{
            epSquare = -1
        }

        // Flip the turn
        whiteToMove = !whiteToMove
    }

    // You either win by having a pawn in last rank or opponent has no pawns
    fun hasWhiteWon(): Boolean = ((whitePawns and RANK8_FULL) != 0L) || (blackPawns == 0L)
    fun hasBlackWon(): Boolean = ((blackPawns and RANK1_FULL) != 0L) || (whitePawns == 0L)

}