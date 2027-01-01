package com.feundation.app.data

/** A place in a circuit drawing, in steps of its grid. */
data class Spot(val x: Float, val y: Float)

/** What can be drawn. The letter is how it is written in the content files. */
enum class Part(val letter: String) {
    WIRE("W"),

    /** Between two spots. A source has its + or the tip of its arrow where the names of its spots say. */
    RESISTOR("R"), CAPACITOR("C"), INDUCTOR("L"),
    /** From + to −. */
    VOLTAGE("V"),
    AC("A"),
    /** The arrow points from the first spot to the second. */
    CURRENT("I"), DEPENDENT_CURRENT("E"),
    /** From anode to cathode. */
    DIODE("D"), ZENER("Z"),
    SWITCH("S"), METER("U"), BOX("X"),

    /** At one spot. */
    GROUND("G"), TERMINAL("T"), NAME("N"),
    /** Inputs at the spot and one step below it, the output two steps to the right, half a step down. */
    OP_AMP("O"),
    /** The same with the non-inverting input on top. */
    OP_AMP_PLUS("P"),
    /** An npn transistor: its base is at the spot, collector and emitter one step to the right, one up and one down. */
    TRANSISTOR("Q"),
    ;

    val spots: IntRange get() = when (this) {
        WIRE -> 2..99
        GROUND, TERMINAL, NAME, OP_AMP, OP_AMP_PLUS, TRANSISTOR -> 1..1
        else -> 2..2
    }
}

/** [aside] puts the label on the other side: to the left, or below. */
data class Element(val part: Part, val at: List<Spot>, val label: String, val aside: Boolean) {
    /** Where something else can be connected. */
    val ends: List<Spot> get() {
        val (x, y) = at.first()
        return when (part) {
            Part.OP_AMP, Part.OP_AMP_PLUS -> listOf(at.first(), Spot(x, y + 1), Spot(x + 2, y + 0.5f))
            Part.TRANSISTOR -> listOf(at.first(), Spot(x + 1, y - 1), Spot(x + 1, y + 1))
            Part.NAME -> emptyList()
            else -> at
        }
    }
}

/**
 * A circuit drawing, written as one line: its parts with "; " between them, each a letter, its spots and a label,
 * as in "V 0,0 0,2 <12 V; R 0,0 2,0 4 Ω; W 0,2 2,2". A label that starts with < goes to the other side.
 */
data class Circuit(val elements: List<Element>) {
    /** Where three or more lines meet. Lines that only cross are not connected and get no dot. */
    val dots: List<Spot> get() {
        val lines = elements.filter { it.part != Part.TERMINAL && it.part != Part.GROUND }.flatMap { e ->
            if (e.part == Part.WIRE) e.at.zipWithNext().flatMap { it.toList() } else e.ends
        }
        return lines.groupingBy { it }.eachCount().filterValues { it >= 3 }.keys.toList()
    }

    companion object {
        /** Throws [IllegalArgumentException] when [text] is not a drawing. */
        fun parse(text: String): Circuit = Circuit(
            text.split(";").map { written ->
                val words = written.trim().split(" ")
                val part = requireNotNull(Part.entries.firstOrNull { it.letter == words[0] }) { "No part is called ${words[0]} in: $text" }
                val spots = words.drop(1).map(::spot).takeWhile { it != null }.filterNotNull().take(part.spots.last)
                require(spots.size in part.spots) { "Wrong number of spots in: $written" }
                val label = words.drop(1 + spots.size).joinToString(" ")
                Element(part, spots, label.removePrefix("<"), label.startsWith("<"))
            },
        )

        private fun spot(word: String): Spot? {
            val (x, y) = word.split(",").takeIf { it.size == 2 } ?: return null
            return Spot(x.toFloatOrNull() ?: return null, y.toFloatOrNull() ?: return null)
        }
    }
}
