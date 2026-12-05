package pawnrace

class LegacyEngine : Engine{
    override val name: String = "Legacy"
    private lateinit var game: Game

    override fun reset(whiteGap: Int, blackGap: Int) {
        val white = Player(Piece.WHITE)
        val black = Player(Piece.BLACK,white)
        white.opponent = black

        game = Game(Board(whiteGap, blackGap), white)
    }

    override fun applyMove(move: Move) {
        game.applyMove(move)
    }

    override fun findBestMove(timeLimitMs: Long): Move {
        val move = game.player.makeMove(game, timeLimitMs) ?: error("No legal moves available")
        game.unapplyMove() // To make findBestMove side-effect free
        return move
    }

}