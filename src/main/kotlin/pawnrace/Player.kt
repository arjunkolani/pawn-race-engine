package pawnrace

import kotlin.math.abs

class Player(val piece: Piece, var opponent: Player? = null){
    private val WIN = 1000000
    private val LOSS = -WIN
    private val thinkDepth = 10 // Not needed with iterative deepening

    fun getAllPawns(game: Game): List<Position> = game.board.positionsOf(piece)

    fun getAllValidMoves(game: Game): List<Move> = game.moves(piece)

    fun orderMoves(game: Game, moves: List<Move>): List<Move> {
        // This can be improved a lot later
        return moves.sortedWith(
            compareByDescending<Move> { move ->
                // Passed pawn pushes
                move.type == MoveType.PEACEFUL && isPassedPawn(move.from, game)
            }.thenByDescending { move ->
                // Promotions
                (piece == Piece.WHITE && move.to.rank == 8) ||
                        (piece == Piece.BLACK && move.to.rank == 1)
            }.thenByDescending { move ->
                // Captures
                move.type == MoveType.CAPTURE || move.type == MoveType.EN_PASSANT
            }
        )
    }


    fun isPassedPawn(pos: Position, game: Game): Boolean {
        // Not checking for an immediate en-passant on a passed pawn
        // Quite inefficient as I check all the squares
        // For now am prioritizing readability to prevent errors
        val direction = if (piece == Piece.WHITE) 1 else -1
        return opponent!!.getAllPawns(game).none { (it.rank - pos.rank) * direction > 0 && abs(it.file - pos.file) <= 1 }
    }

    fun isIsolatedPawn(pos: Position, game: Game): Boolean =
        getAllPawns(game).none { abs(it.file - pos.file) == 1}


    fun makeMove(game: Game, timeLimitMs: Long = 4900L): Move? {
        val start = System.nanoTime()
        val timeLimit = timeLimitMs * 1_000_000L
        val deadline = start + timeLimit

        val validMoves = orderMoves(game, getAllValidMoves(game))
        if (validMoves.isEmpty()) return null

        if (game.moves.isEmpty() && game.board.whiteGap == 1 && game.board.blackGap == 8) {
            val openingMove = game.parseMove("c3")!!
            game.applyMove(openingMove)
            return openingMove
        }
        var currentDepth = 1
        // Not a random AI, just a random move if search somehow fails
        var previousBest: Move = validMoves[0]
        var previousEval = 0
        // Need some better conditions to end while loop
        // Especially when the AI knows the end result so just reaches crazy depths for no reason
        while (true) {
            if (System.nanoTime() >= deadline) break

            val result = searchRoot(game, currentDepth, previousBest, deadline, validMoves)

            if (!result.completed) break

            previousBest = result.bestMove
            previousEval = result.eval

            currentDepth += 1 // Just realised this is getting printed +1
        }
        //println(System.nanoTime() >= deadline)
        // Updates the game's board
        println("Depth $currentDepth")
        println("Evaluation: $previousEval")
        game.applyMove(previousBest)
        return previousBest
    }

    fun evaluate(game: Game): Int {

        // These are decisive checks

        if (game.over()){
            return when (game.winner()) {
                this -> WIN
                opponent -> LOSS
                else -> 0
            }
        }

        val myPawns = getAllPawns(game)
        val oppPawns = opponent!!.getAllPawns(game)

        val myPassed = myPawns.filter {isPassedPawn(it, game) }
        val oppPassed = oppPawns.filter { opponent!!.isPassedPawn(it, game) }

        val materialDiff = (myPawns.size - oppPawns.size)
        val materialScore = 30 * materialDiff

        val myFurthestPassed: Int = furthestAdvance(myPassed)
        val oppFurthestPassed: Int = opponent!!.furthestAdvance(oppPassed)

        val myFurthest = furthestAdvance(myPawns)
        val oppFurthest = opponent!!.furthestAdvance(oppPawns)

        // Un-stoppable passer
        // Need to check for two-pawn moves as well
        if (myFurthestPassed >= oppFurthest) {
            /*
            if (myFurthestPassed == oppFurthest){
                println(game.board)
                println("$piece to move")
                println("${this == game.player}")
                println(myFurthestPassed)
                println(oppFurthest)
            }

             */
            return WIN
        }

        if (oppFurthestPassed > myFurthest) {
            return LOSS
        }

        val passedPawnScore =
            200 * (myFurthestPassed - oppFurthestPassed) + 10 * (myPassed.size - oppPassed.size)

        var pawnQualityScore = 0
        for (p in myPawns) {
            pawnQualityScore += pawnScoreValue(p, piece)
        }

        for (p in oppPawns){
            pawnQualityScore -= pawnScoreValue(p, opponent!!.piece)
        }

        return materialScore + passedPawnScore + pawnQualityScore

    }

    fun pawnScoreValue(pawn: Position, piece: Piece): Int {
        // No perspective
        val weights = arrayOf(0, 1, 2, 5, 7, 9, 100, 100) // last two are pointless
        // logic will get dealt with else-where
        return when (piece) {
            Piece.WHITE -> weights[pawn.rank - 1]
            else -> weights[8 - pawn.rank]
        }
    }

    fun furthestAdvance(pawns: List<Position>): Int {
        if (pawns.isEmpty()) return 0
        return if (piece == Piece.WHITE)
            pawns.maxOf { it.rank }
        else
            pawns.maxOf { 9 - it.rank }
    }

    private fun searchRoot(game: Game, depth: Int, previousBest: Move, deadline: Long
    , legalMoves: List<Move>): RootResult{
        var alpha = LOSS
        val beta = WIN
        var bestMove = previousBest

        // Legal moves are ordered
        val moves = legalMoves.toMutableList()
        // Should keep previous ordering and just insert previousBest to front
        moves.remove(previousBest)
        moves.add(0, previousBest)
        if (depth == 1) println(moves)
        for (move in moves) {

            game.applyMove(move)
            val eval = -opponent!!.search(game, depth - 1, -beta, -alpha, deadline)
            game.unapplyMove()

            if (System.nanoTime() >= deadline) {
                return RootResult(alpha, bestMove, false)
            }

            if (eval > alpha) {
                alpha = eval
                bestMove = move
            }
        }

        return RootResult(alpha, bestMove, true)
    }

    private fun search(game: Game, depth: Int, alpha:Int = LOSS, beta:Int = WIN,
                       deadline: Long): Int {
        if (depth == 0 || game.over()) {
            //return evaluate(game)
            return quiescence(game, alpha, beta, deadline)
        }

        var alphaVar = alpha
        val validMoves = orderMoves(game, getAllValidMoves(game))

        for (move in validMoves) {
            if (System.nanoTime() >= deadline) {
                return 0
            }
            game.applyMove(move)
            val eval = -opponent!!.search(game, depth - 1, -beta, -alphaVar, deadline)
            game.unapplyMove()

            if (eval >= beta) {
                return eval
            }
            alphaVar = maxOf(alphaVar, eval)

        }

        return alphaVar
    }

    private fun quiescence(game: Game, alpha: Int, beta: Int, deadline: Long): Int {
        if (game.over()) {
            // It was bugging without this so I just added it for safety
            return evaluate(game)
        }
        var alphaVar = alpha
        val previousEval = evaluate(game)
        if (previousEval >= beta) {
            //println(game.board)
            //println(beta)
            //println(game.player.piece)
            //println(piece)
            return previousEval
        }

        if (previousEval > alpha) alphaVar = previousEval

        val noisyMoves = getAllValidMoves(game).filter { move ->
            move.type != MoveType.PEACEFUL ||
                    (move.type == MoveType.PEACEFUL && isPassedPawn(move.from, game))
        }

        val orderedNoisy = orderMoves(game, noisyMoves)

        for (move in orderedNoisy){
            if (System.nanoTime() >= deadline) {
                return previousEval
            }
            game.applyMove(move)
            val eval = -opponent!!.quiescence(game, -beta, -alphaVar, deadline)
            game.unapplyMove()

            if (eval >= beta) return eval
            if (eval > alphaVar) alphaVar = eval
        }

        return alphaVar
    }


    data class RootResult(
        val eval: Int,
        val bestMove: Move,
        val completed: Boolean
    )

    override fun toString() = if (piece == Piece.WHITE) "WHITE" else "BLACK"
}