package pawnrace

class Game(val board: Board, var player: Player, val moves: MutableList<Move> = mutableListOf()){
    fun applyMove(move: Move): Game {
        board.move(move)
        moves.add(move)
        player = player.opponent!!
        return this
    }

    fun unapplyMove(){
        if (moves.isNotEmpty()){
            val lastMove = moves.removeAt(moves.lastIndex)
            player = player.opponent!!
            when (lastMove.type) {
                MoveType.PEACEFUL -> {
                    board.setPiece(lastMove.from, lastMove.piece)
                    board.setPiece(lastMove.to, null)
                }
                MoveType.CAPTURE -> {
                    board.setPiece(lastMove.from, lastMove.piece)
                    board.setPiece(lastMove.to, lastMove.piece.opposite())
                }
                else -> {
                    val direction = if (lastMove.piece == Piece.WHITE) 1 else -1
                    board.setPiece(lastMove.from, lastMove.piece)
                    board.setPiece(Position(lastMove.to.file, lastMove.to.rank - direction), lastMove.piece.opposite())
                    board.setPiece(lastMove.to, null)
                }
            }
        }
    }

    fun moves(piece: Piece): List<Move>{
        val possibleMoves = mutableListOf<Move>()
        val positions = board.positionsOf(piece)
        for (pos in positions){
            for (step in 1..2){
                val move = moveForwardBy(pos, step, piece)
                move?.let { possibleMoves.add(it)}
            }
            // Do En Passant iterations later
            for (isLeft in listOf(true, false)){
                for (captureType in listOf(MoveType.CAPTURE, MoveType.EN_PASSANT)){
                    val move = moveDiagonalBy(pos, isLeft, piece, captureType)
                    move?.let { possibleMoves.add(it)}
                }
            }
        }

        return possibleMoves
    }

    private fun moveForwardBy(pos: Position, step: Int, piece: Piece): Move? {
        var newRank = pos.rank
        if (piece == Piece.WHITE) newRank += step else newRank -= step
        val targetMove = Move(piece, pos, Position(pos.file, newRank), MoveType.PEACEFUL)
        if (board.isValidMove(targetMove, moves.lastOrNull())) return targetMove
        else return null
    }

    private fun moveDiagonalBy(pos: Position, isLeft: Boolean, piece: Piece, type:MoveType): Move? {
        var newRank = pos.rank
        if (piece == Piece.WHITE) newRank += 1 else newRank -= 1
        var newFile = pos.file
        if (isLeft) newFile -= 1 else newFile += 1
        val targetMove =
            Move(piece, pos, Position(newFile, newRank), type)
        if (board.isValidMove(targetMove, moves.lastOrNull())) return targetMove

        return null
    }

    fun over(): Boolean {
        // Might need to check both depending on who it is to move
        for (whitePos in board.positionsOf(Piece.WHITE)) {
            if (whitePos.rank == 8) {
                return true
            }
        }
        for (blackPos in board.positionsOf(Piece.BLACK)) {
            if (blackPos.rank == 1) {
                return true
            }
        }
        return moves(player.piece).isEmpty()
    }

    fun winner(): Player? {
        for (whitePos in board.positionsOf(Piece.WHITE)) {
            if (whitePos.rank == 8) {
                return if (player.piece == Piece.WHITE) player else player.opponent!!
            }
        }
        for (blackPos in board.positionsOf(Piece.BLACK)) {
            if (blackPos.rank == 1) {
                return if (player.piece == Piece.BLACK) player else player.opponent!!
            }
        }
        if (moves(player.piece).isEmpty()) {
            if (board.positionsOf(player.piece).isEmpty()) return player.opponent!!
            else return null
        }

        return TODO() // Undefined return - should never reach here
    }

    fun parseMove(san: String): Move? {
        val isCapture = 'x' in san

        val toStr = if (isCapture) san.split('x')[1] else san
        if (toStr.length != 2) return null

        val to = Position(toStr)
        val validMoves = moves(player.piece).filter {
            it.to.file == to.file && it.to.rank == to.rank }

        if (isCapture) {
            return validMoves.find { (it.type == MoveType.CAPTURE || it.type == MoveType.EN_PASSANT)
                    && it.from.file == (san.split('x')[0].single().lowercaseChar() - 'a' + 1)}
        } else {
            return validMoves.find { it.type == MoveType.PEACEFUL }
        }
    }

}