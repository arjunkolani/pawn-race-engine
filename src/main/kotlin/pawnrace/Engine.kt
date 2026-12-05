package pawnrace

interface Engine {
    val name: String
    fun reset(whiteGap: Int, blackGap: Int)
    fun applyMove(move: Move)
    fun findBestMove(timeLimitMs: Long): Move
}