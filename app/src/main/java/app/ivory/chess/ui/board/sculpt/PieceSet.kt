package app.ivory.chess.ui.board.sculpt

/**
 * The materials the Staunton set can be turned in. The carving is the same for every set; only
 * the wood or stone changes.
 */
enum class PieceSet(val id: String, val label: String, val blurb: String) {
    IVORY("ivory", "Ivory & Ebony", "The classic: warm ivory against black ebony"),
    BOXWOOD("boxwood", "Boxwood & Rosewood", "Tournament woods, honey and red-brown"),
    ALABASTER("alabaster", "Alabaster & Onyx", "Cool polished stone, white and black"),
    ;

    internal val light: Material
        get() = when (this) {
            IVORY -> Materials.Ivory
            BOXWOOD -> Materials.Boxwood
            ALABASTER -> Materials.Alabaster
        }

    internal val dark: Material
        get() = when (this) {
            IVORY -> Materials.Ebony
            BOXWOOD -> Materials.Rosewood
            ALABASTER -> Materials.Onyx
        }

    companion object {
        fun byId(id: String?): PieceSet = entries.firstOrNull { it.id == id } ?: IVORY
    }
}
