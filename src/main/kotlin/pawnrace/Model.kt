package pawnrace

enum class Piece {
    WHITE,
    BLACK;

    override fun toString(): String = if (this == WHITE) "W" else "B"

    fun opposite(): Piece = if (this == WHITE) BLACK else WHITE
}

data class Position (val file: Int, val rank: Int){
    // Stored as 1..8 (how a human would see it)
    constructor(pos: String): this(
        pos[0].lowercaseChar() - 'a' + 1,
        pos[1].digitToInt()
    )
    override fun toString(): String = "${'a' + (file - 1)}$rank"
}

enum class MoveType{
    PEACEFUL,
    CAPTURE,
    EN_PASSANT;
}

data class Move(val piece: Piece, val from: Position, val to: Position, val type: MoveType){
    override fun toString(): String =
        when (type) {
            MoveType.PEACEFUL -> to.toString()
            else -> "${from.toString()[0]}x${to.toString()}"
        }
}