package pawnrace

import java.io.PrintWriter
import java.io.InputStreamReader
import java.io.BufferedReader


//TODO: Future optimisations
/*
If I had more time I would use bitboards, transposition tables, filter
off redundant passed pawn searches (only ever beneficial to push most advanced
passed pawn when given a choice of passed pawns to push).
 */


// You should not add any more member values or member functions to this class
// (or change its name!). The autorunner will load it in via reflection and it
// will be safer for you to just call your code from within the playGame member
// function, without any unexpected surprises!
class PawnRace {
  // Don't edit the type or the name of this method
  // The colour can take one of two values: 'W' or 'B', this indicates your player colour
  fun playGame(colour: Char, output: PrintWriter, input: BufferedReader) {
    // You should call your code from within here
    // Step 1: If you are the black player, you should send a string containing the gaps
    // It should be of the form "wb" with the white gap first and then the black gap: i.e. "AH"
    // TODO Completed: Send gaps with output.println()
      if (colour == 'B') {
          output.println("AH")
      }

    // Regardless of your colour, you should now receive the gaps verified by the autorunner
    // (or by the human if you are using your own main function below), these are provided
    // in the same form as above ("wb"), for example: "AH"
    // TODO Completed: receive the confirmed gaps with input.readLine()
      val gaps = input.readLine().lowercase()

    // Now you may construct your initial board
    // TODO Completed: Initialise the board state
      val whiteGap = gaps[0] - 'a' + 1
      val blackGap = gaps[1] - 'a' + 1
      val white = Player(Piece.WHITE)
      val black = Player(Piece.BLACK, white)
      white.opponent = black
      val game = Game(Board(whiteGap, blackGap), white)

      val engine: Engine = BitboardEngine()
      engine.reset(whiteGap, blackGap)

      val timeLimitMs = 4900L

    // If you are the white player, you are now allowed to move
    // you may send your move, once you have decided what it will be, with output.println(move)
    // for example: output.println("axb4")
    // TODO Completed: White player should decide what move to make and send it
      if (colour == 'W'){
          val move = engine.findBestMove(timeLimitMs)
          game.applyMove(move)
          engine.applyMove(move)
          output.println(move)
          println(game.board)

      }

      // After point, you may create a loop which waits to receive the other players move
    // (via input.readLine()), updates the state, checks for game over and, if not, decides
    // on a new move and again send that with output.println(move). You should check if the
    // game is over after every move.
    /* TODO Completed: Create the "game loop", which:
          * gets the opponents move
          * updates board
          * checks game over, if not then
          * choose a move
          * send this move
          * update the state
          * check game over
          * rinse, and repeat.
    */
      while (!game.over()){
          println("Your possible moves are: ")
          println(game.moves(game.player.piece))

          var inpStr = input.readLine()
          var inpMove = game.parseMove(inpStr)
          while (inpMove==null){
              //println("Invalid move")
              inpStr = input.readLine()
              inpMove = game.parseMove(inpStr)
          }
          game.applyMove(inpMove)
          engine.applyMove(inpMove)
          println(game.board)

          if (!game.over()){
              val move = engine.findBestMove(timeLimitMs)
              game.applyMove(move)
              engine.applyMove(move)
              output.println(move)
              println("Engine played: $move")
              println(game.board)
          }
      }

    // Once the loop is over, the game has finished and you may wish to print who has won
    // If your advanced AI has used any files, make sure you close them now!
    // TODO Completed: tidy up resources, if any
      output.println("The winner is: ${game.winner() ?: "No-one it's a draw"}. Congrats!!")
  }

}

// When running the command, provide an argument either W or B, this indicates your player colour
fun main(args: Array<String>) {
  PawnRace().playGame(args[0][0], PrintWriter(System.out, true), BufferedReader(InputStreamReader(System.`in`)))
}
