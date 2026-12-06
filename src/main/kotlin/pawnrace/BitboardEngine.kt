package pawnrace

class BitboardEngine(private val useTT: Boolean = true) : Engine {

    companion object {
        // Important to not use Integer.MIN_VALUE as calling -Integer.MIN_VALUE overflows to Integer.MIN_VALUE
        const val WIN = 1_000_000
        const val LOSS = -1_000_000

        val WHITE_PASSED_MASK = LongArray(64)
        val BLACK_PASSED_MASK = LongArray(64)

        val RANK_WEIGHTS = intArrayOf(0, 1, 2, 5, 7, 9, 100, 100) // Used in evaluation function

        // Zobrist hashing keys
        private val ZOBRIST_RNG = kotlin.random.Random(0xFFFL)
        private val WHITE_PAWN_KEYS = LongArray(64) { ZOBRIST_RNG.nextLong() }
        private val BLACK_PAWN_KEYS = LongArray(64) { ZOBRIST_RNG.nextLong() }

        // Rank of en-pessant square is implied by side to move
        private val EP_FILE_KEYS = LongArray(8) { ZOBRIST_RNG.nextLong() }
        private val SIDE_TO_MOVE_KEY = ZOBRIST_RNG.nextLong()

        // Size of table is a power of 2, so index % TT_SIZE == index and TT_MASK
        private const val TT_SIZE = 1 shl 20
        private const val TT_MASK = TT_SIZE - 1L

        // Types of flags used in transposition table for whether evaluation stored is exact, a lowerbound or an upperbound
        private const val TT_EMPTY: Byte = 0
        private const val TT_EXACT: Byte = 1
        private const val TT_LOWERBOUND: Byte = 2
        private const val TT_UPPERBOUND: Byte = 3

        init {
            // Populate the mask arrays with the bitboard mask for passed pawns at that square
            // This mask puts 1s in the squares where if no opponent pawns are there, then the pawn is a passed pawn
            for (sq in 0..63) {
                val file = sq % 8
                val rank = sq / 8

                // Fill squares ahead of sq with 1 on files: file - 1, file,file + 1 (clamped at board edges)
                val minFile = maxOf(0, file - 1)
                val maxFile = minOf(file + 1, 7)

                var whiteMask = 0L
                for (r in (rank + 1)..7) {
                    for (f in minFile..maxFile) {
                        whiteMask = whiteMask or (1L shl (r * 8 + f))
                    }
                }
                WHITE_PASSED_MASK[sq] = whiteMask

                var blackMask = 0L
                for (r in 0 until rank) {
                    for (f in minFile..maxFile) {
                        blackMask = blackMask or (1L shl (r * 8 + f))
                    }
                }
                BLACK_PASSED_MASK[sq] = blackMask
            }
        }
    }

    override val name: String = if (useTT) "Bitboard+TT" else "Bitboard"

    private lateinit var board: Bitboard
    private var deadline: Long = 0L
    private var timeUp: Boolean = false
    private var nodes: Long = 0L

    // Parallel arrays of primitives (apart from ttBestMove for now) - so data is stored contiguously which prevents cache misses and carries less object memory overhead
    private val ttKeys = LongArray(TT_SIZE)
    private val ttDepth = ByteArray(TT_SIZE)
    private val ttEval = IntArray(TT_SIZE)
    private val ttFlag = ByteArray(TT_SIZE)
    private val ttBestMove = arrayOfNulls<Move>(TT_SIZE)

    override fun reset(whiteGap: Int, blackGap: Int) {
        board = Bitboard.fromGaps(whiteGap, blackGap)
        if (useTT) {
            ttFlag.fill(TT_EMPTY)
        }
    }

    override fun applyMove(move: Move) {
        board.makeMove(move)
    }

    override fun findBestMove(timeLimitMs: Long): Move {
        deadline = System.nanoTime() + timeLimitMs * 1_000_000L
        timeUp = false
        nodes = 0L

        val validMoves = orderMoves(board.generateMoves())
        if (validMoves.isEmpty()) {
            error("No legal moves")
        }

        var bestMove = validMoves[0]
        var bestEval = 0

        var depth = 1
        // TODO: Deal with forced draw leading to infinite depth before timing out
        while (true) {
            val result = searchRoot(depth, bestMove, validMoves)
            if (!result.completed) {
                depth--
                break
            }
            bestMove = result.bestMove
            bestEval = result.eval

            if (bestEval == WIN || bestEval == LOSS) {
                break
            }
            depth++
        }
        // Prints were used in debugging
        //println(depth)
        //println(if (board.whiteToMove) bestEval else -bestEval) // Prints out positive score for White advantage, negative score for Black advantage
        return bestMove
    }

    // Computes a 64-bit Zobrist hash of current board by XORing keys baseed on features of the board
    private fun computeHash(): Long {
        var hash = 0L

        var wp = board.whitePawns
        while (wp != 0L) {
            val sq = wp.countTrailingZeroBits()
            hash = hash xor WHITE_PAWN_KEYS[sq]
            wp = wp and (wp - 1)
        }

        var bp = board.blackPawns
        while (bp != 0L) {
            val sq = bp.countTrailingZeroBits()
            hash = hash xor BLACK_PAWN_KEYS[sq]
            bp = bp and (bp - 1)
        }

        if (!board.whiteToMove) {
            hash = hash xor SIDE_TO_MOVE_KEY
        }

        if (board.epSquare != -1) {
            hash = hash xor EP_FILE_KEYS[board.epSquare % 8]
        }

        return hash
    }

    private fun searchRoot(depth: Int, previousBest: Move, legalMoves: List<Move>): RootResult {
        val moves = legalMoves.toMutableList()
        moves.remove(previousBest)
        moves.addFirst(previousBest)

        var alpha = LOSS
        val beta = WIN
        var bestMove = previousBest
        for (move in moves) {
            val oldWhitePawns = board.whitePawns
            val oldBlackPawns = board.blackPawns
            val oldWhiteToMove = board.whiteToMove
            val oldEpSquare = board.epSquare

            board.makeMove(move)
            val eval = -negamax(depth - 1, -beta, -alpha)

            board.whitePawns = oldWhitePawns
            board.blackPawns = oldBlackPawns
            board.whiteToMove = oldWhiteToMove
            board.epSquare = oldEpSquare

            if (timeUp) {
                return RootResult(alpha, bestMove, completed = false)
            }

            if (eval > alpha) {
                alpha = eval
                bestMove = move
            }

        }
        return RootResult(alpha, bestMove, completed = true)
    }

    private fun negamax(depth: Int, alpha: Int, beta: Int): Int {
        // alpha: Minimum score current player is already guaranteed
        // beta: Maximum score opponent will allow current player to get (as opponent has a better option)
        if (checkTime()) {
            return 0
        }

        if (board.hasWhiteWon() || board.hasBlackWon()) {
            return evaluate()
        }

        if (depth == 0) {
            return quiescence(alpha, beta)
        }

        var hash = 0L
        var index = 0
        var ttMove: Move? = null

        if (useTT) {
            hash = computeHash()
            index = (hash and TT_MASK).toInt()

            if (ttFlag[index] != TT_EMPTY && ttKeys[index] == hash) {
                // Still use cached best move even if depth calculated was too low - as it helps for move-ordering to make alpha-beta pruning most efficient
                ttMove = ttBestMove[index]
                if (ttDepth[index] >= depth) {
                    val eval = ttEval[index]
                    when (ttFlag[index]) {
                        TT_EXACT -> return eval
                        TT_LOWERBOUND -> if (eval >= beta) return eval
                        TT_UPPERBOUND -> if (eval <= alpha) return eval
                    }
                }
            }
        }


        val moves = board.generateMoves()
        if (moves.isEmpty()) {
            // Stalemate
            return 0
        }

        var alphaVar = alpha
        var bestMove: Move? = null // required to fill up transposition table
        for (move in orderMoves(moves, ttMove)) {
            val oldWhitePawns = board.whitePawns
            val oldBlackPawns = board.blackPawns
            val oldWhiteToMove = board.whiteToMove
            val oldEpSquare = board.epSquare

            board.makeMove(move)
            val eval = -negamax(depth - 1, -beta, -alphaVar)

            board.whitePawns = oldWhitePawns
            board.blackPawns = oldBlackPawns
            board.whiteToMove = oldWhiteToMove
            board.epSquare = oldEpSquare

            if (timeUp) {
                return 0
            }

            if (eval > alphaVar) {
                alphaVar = eval
                bestMove = move
                // This is a beta cutoff - can stop searching as opponent can make a better move earlier on
                // We don't return, just break, so that we still save the value to the transposition table
                if (alphaVar >= beta) {
                    break
                }
            }
        }

        // We store result in Transposition Table
        if (useTT && !timeUp) {
            val flag = when {
                alphaVar <= alpha -> TT_UPPERBOUND // no move beat alpha
                alphaVar >= beta -> TT_LOWERBOUND // beta cutoff - we only know true eval is bounded below by alphaVar
                else -> TT_EXACT
            }
            ttKeys[index] = hash
            ttDepth[index] = depth.toByte()
            ttEval[index] = alphaVar
            ttFlag[index] = flag
            ttBestMove[index] = bestMove
        }

        return alphaVar

    }

    private fun quiescence(alpha: Int, beta: Int): Int {
        if (checkTime()) {
            return 0
        }

        if (board.hasWhiteWon() || board.hasBlackWon()) {
            return evaluate()
        }

        val prevEval = evaluate()
        if (prevEval >= beta) {
            return prevEval
        }

        var alphaVar = maxOf(alpha, prevEval)

        val chaoticMoves = board.generateMoves().filter { move ->
            move.type != MoveType.PEACEFUL || isPassedPawn(
                Bitboard.positionToSquare(move.from),
                move.piece == Piece.WHITE
            )
        }

        for (move in orderMoves(chaoticMoves)) {
            val oldWhitePawns = board.whitePawns
            val oldBlackPawns = board.blackPawns
            val oldWhiteToMove = board.whiteToMove
            val oldEpSquare = board.epSquare

            board.makeMove(move)
            val eval = -quiescence(-beta, -alphaVar)

            board.whitePawns = oldWhitePawns
            board.blackPawns = oldBlackPawns
            board.whiteToMove = oldWhiteToMove
            board.epSquare = oldEpSquare

            if (timeUp) {
                return 0
            }

            if (eval >= beta) {
                return eval
            }

            if (eval > alphaVar) {
                alphaVar = eval
            }

        }

        return alphaVar


    }

    private fun evaluate(): Int {
        // Returns evaluation from player to move's perspective (positive means advantage for player to move)
        if (board.hasWhiteWon()) {
            return if (board.whiteToMove) WIN else LOSS
        }
        if (board.hasBlackWon()) {
            return if (board.whiteToMove) LOSS else WIN
        }


        // Iterate through the pawns to find the passed pawns
        var wp = board.whitePawns
        var whiteFurthest = 0
        var whiteFurthestPassed = 0
        var whitePassedCount = 0
        var whiteQuality = 0
        while (wp != 0L) {
            val sq = wp.countTrailingZeroBits()
            val rank = (sq / 8) + 1

            whiteFurthest = maxOf(rank, whiteFurthest)
            whiteQuality += RANK_WEIGHTS[rank - 1]

            if (isPassedPawn(sq, isWhite = true)) {
                whitePassedCount++
                whiteFurthestPassed = maxOf(rank, whiteFurthestPassed)
            }
            wp = wp and (wp - 1)
        }

        var bp = board.blackPawns
        var blackFurthest = 0
        var blackFurthestPassed = 0
        var blackPassedCount = 0
        var blackQuality = 0
        while (bp != 0L) {
            val sq = bp.countTrailingZeroBits()
            val rank = 8 - (sq / 8)

            blackFurthest = maxOf(rank, blackFurthest)
            blackQuality += RANK_WEIGHTS[rank - 1]
            if (isPassedPawn(sq, isWhite = false)) {
                blackPassedCount++
                blackFurthestPassed = maxOf(rank, blackFurthestPassed)
            }
            bp = bp and (bp - 1)
        }

        // Unstoppable passer check (side-to-move perspective)
        val myFurthest = if (board.whiteToMove) whiteFurthest else blackFurthest
        val myFurthestPassed = if (board.whiteToMove) whiteFurthestPassed else blackFurthestPassed
        val oppFurthest = if (board.whiteToMove) blackFurthest else whiteFurthest
        val oppFurthestPassed = if (board.whiteToMove) blackFurthestPassed else whiteFurthestPassed

        // If our passed pawn is on a rank higher than the furthest pawn of our opponent, we've won as we can just keep pushing our passed pawn
        if (myFurthestPassed > 0 && myFurthestPassed >= oppFurthest) return WIN
        // ">" here as it's our move
        if (oppFurthestPassed > myFurthest) return LOSS

        // Combine material, passed pawns, and pawn quality (White minus Black)
        val materialScore = 30 * (board.whitePawns.countOneBits() - board.blackPawns.countOneBits())
        val passedScore = 200 * (whiteFurthestPassed - blackFurthestPassed) + 10 * (whitePassedCount - blackPassedCount)
        val qualityScore = whiteQuality - blackQuality

        val score = materialScore + passedScore + qualityScore
        return if (board.whiteToMove) score else -score
    }

    private fun isPassedPawn(sq: Int, isWhite: Boolean): Boolean {
        return if (isWhite) {
            (WHITE_PASSED_MASK[sq] and board.blackPawns) == 0L
        } else {
            (BLACK_PASSED_MASK[sq] and board.whitePawns) == 0L
        }
    }

    private fun scoreMove(move: Move, ttMove: Move? = null): Int {
        // Cached best move more likely to be the best
        if (move == ttMove) return 20_000
        return if ((move.piece == Piece.WHITE && move.to.rank == 8) || (move.piece == Piece.BLACK && move.to.rank == 1)) {
            10_000
        } else if (isPassedPawn(Bitboard.positionToSquare(move.from), move.piece == Piece.WHITE)) {
            5_000
        } else if (move.type == MoveType.CAPTURE || move.type == MoveType.EN_PASSANT) {
            3_000
        } else {
            0
        }
    }

    private fun orderMoves(moves: List<Move>, ttMove: Move? = null): List<Move> {
        return moves.sortedByDescending { scoreMove(it, ttMove) }
    }

    private fun checkTime(): Boolean {
        if ((++nodes and 2047L) == 0L && System.nanoTime() >= deadline) {
            timeUp = true
        }
        return timeUp
    }

    private data class RootResult(
        val eval: Int,
        val bestMove: Move,
        val completed: Boolean
    )


}