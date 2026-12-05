package pawnrace

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.random.Random

class BitboardTest {

    @Test
    fun `bitboard matches legacy game across 500 random games`() {
        val rng = Random(42)

        for (gameIdx in 1..500) {
            val whiteGap = rng.nextInt(1, 9) // 1..8
            val blackGap = rng.nextInt(1, 9) // 1..8

            val player1 = Player(Piece.WHITE, null)
            val player2 = Player(Piece.BLACK, player1)
            player1.opponent = player2

            val legacyBoard = Board(whiteGap, blackGap)
            val legacyGame = Game(legacyBoard, player1)

            val bitboard = Bitboard.fromGaps(whiteGap, blackGap)

            var ply = 0
            while (ply < 200) {
                val legacyMoves = legacyGame.moves(legacyGame.player.piece)
                val bbMoves = bitboard.generateMoves()

                // Compare as sets since moves might be the same but in different list order
                val legacySet = legacyMoves.toSet()
                val bbSet = bbMoves.toSet()

                assertEquals(
                    legacySet,
                    bbSet,
                    "Move mismatch in game $gameIdx (gaps $whiteGap/$blackGap) at ply $ply"
                )

                val bbOver = bitboard.hasWhiteWon() || bitboard.hasBlackWon() || bbMoves.isEmpty()
                assertEquals(
                    legacyGame.over(),
                    bbOver,
                    "Game-over mismatch in game $gameIdx (gaps $whiteGap/$blackGap) at ply $ply"
                )

                if (bbOver) {
                    break
                }

                val chosenMove = bbMoves[rng.nextInt(bbMoves.size)]
                legacyGame.applyMove(chosenMove)
                bitboard.makeMove(chosenMove)
                ply++
            }
        }
    }
}