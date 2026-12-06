package pawnrace

enum class GameOutcome { WHITE_WIN, BLACK_WIN, DRAW }

fun playGame(
    white: Engine,
    black: Engine,
    whiteGap: Int,
    blackGap: Int,
    timePerMoveMs: Long
): GameOutcome {
    val referee = Bitboard.fromGaps(whiteGap, blackGap)
    white.reset(whiteGap, blackGap)
    black.reset(whiteGap, blackGap)

    while (true) {
        if (referee.hasWhiteWon()) return GameOutcome.WHITE_WIN
        if (referee.hasBlackWon()) return GameOutcome.BLACK_WIN
        if (referee.generateMoves().isEmpty()) return GameOutcome.DRAW

        val currentEngine = if (referee.whiteToMove) white else black
        val move = currentEngine.findBestMove(timePerMoveMs)

        referee.makeMove(move)
        white.applyMove(move)
        black.applyMove(move)
    }
}

fun main() {
    val engineA: Engine = BitboardEngine(useTT = false)
    val engineB: Engine = BitboardEngine(useTT = true)

    var winsA = 0
    var winsB = 0
    var draws = 0

    // We warmup the JVM so JIT compilation doesn't skew results for Game 1
    println("Warming up...")
    engineA.reset(1, 8)
    engineA.findBestMove(150L)
    engineB.reset(1, 8)
    engineB.findBestMove(150L)

    // 10 gap pairs × 2 colors = 20 games
    val gapSuite = listOf(
        1 to 8, 2 to 7, 3 to 6, 4 to 5,
        1 to 4, 2 to 6, 3 to 8, 5 to 2,
        6 to 1, 7 to 3
    )
    val timePerMoveMs = 200L

    println("${engineA.name} vs ${engineB.name} (${timePerMoveMs}ms/move)\n")

    // Engines play 2 games from each pair of gaps (1 game with each colour)
    for ((wGap, bGap) in gapSuite) {
        when (playGame(engineA, engineB, wGap, bGap, timePerMoveMs)) {
            GameOutcome.WHITE_WIN -> winsA++
            GameOutcome.BLACK_WIN -> winsB++
            GameOutcome.DRAW -> draws++
        }

        when (playGame(engineB, engineA, wGap, bGap, timePerMoveMs)) {
            GameOutcome.WHITE_WIN -> winsB++
            GameOutcome.BLACK_WIN -> winsA++
            GameOutcome.DRAW -> draws++
        }

        println("Gap (${'A' + wGap - 1}, ${'A' + bGap - 1}) done!")
    }

    println("Result: ${engineA.name} $winsA - $winsB ${engineB.name} ($draws draws)\n")
}