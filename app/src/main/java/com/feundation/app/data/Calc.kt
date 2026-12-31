package com.feundation.app.data

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class Complex(val re: Double, val im: Double) {
    val mag: Double get() = hypot(re, im)
    val angleDeg: Double get() = Math.toDegrees(atan2(im, re))
    operator fun plus(o: Complex) = Complex(re + o.re, im + o.im)
    operator fun minus(o: Complex) = Complex(re - o.re, im - o.im)
    operator fun times(o: Complex) = Complex(re * o.re - im * o.im, re * o.im + im * o.re)
    operator fun div(o: Complex): Complex {
        val d = o.re * o.re + o.im * o.im
        return Complex((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d)
    }
    val conj: Complex get() = Complex(re, -im)

    companion object {
        fun polar(mag: Double, angleDeg: Double): Complex {
            val r = Math.toRadians(angleDeg)
            return Complex(mag * cos(r), mag * sin(r))
        }
    }
}

object Calc {
    private val prefixes = mapOf(
        -12 to "p", -9 to "n", -6 to "μ", -3 to "m", 0 to "", 3 to "k", 6 to "M", 9 to "G", 12 to "T",
    )

    /** Engineering notation with SI prefix, e.g. 0.0047 → "4.7 m". */
    fun eng(x: Double, unit: String = "", sig: Int = 4): String {
        if (x.isNaN() || x.isInfinite()) return "—"
        if (x == 0.0) return "0 $unit".trim()
        val exp = (floor(log10(abs(x)) / 3).toInt() * 3).coerceIn(-12, 12)
        val mant = x / 10.0.pow(exp)
        return "${num(mant, sig)} ${prefixes[exp]}$unit".trim()
    }

    /** Plain number with up to `sig` significant figures, no trailing zeros. */
    fun num(x: Double, sig: Int = 5): String {
        if (x.isNaN() || x.isInfinite()) return "—"
        if (x == 0.0) return "0"
        val ax = abs(x)
        if (ax >= 1e9 || ax < 1e-4) return "%.${sig - 1}e".format(x)
        val decimals = (sig - 1 - floor(log10(ax)).toInt()).coerceIn(0, 10)
        val s = "%.${decimals}f".format(x)
        return if (s.contains('.')) s.trimEnd('0').trimEnd('.') else s
    }

    fun rect(c: Complex) = "${num(c.re)} ${if (c.im < 0) "−" else "+"} j${num(abs(c.im))}"
    fun polar(c: Complex) = "${num(c.mag)} ∠ ${num(c.angleDeg, 4)}°"

    // ---- Number bases ----
    data class BaseResult(val value: Long, val dec: String, val hex: String, val bin: String, val oct: String, val signed: Long)

    fun convertBase(input: String, base: Int, bits: Int): BaseResult? {
        val clean = input.trim().replace("_", "").replace(" ", "").removePrefix("0x").removePrefix("0b")
        if (clean.isEmpty()) return null
        val parsed = clean.toLongOrNull(base) ?: return null
        val mask = if (bits >= 64) -1L else (1L shl bits) - 1
        val unsigned = parsed and mask
        if (base != 10 && parsed != unsigned) return null // does not fit
        if (base == 10 && (parsed > mask || parsed < -(1L shl (bits - 1)))) return null
        val signed = if (bits < 64 && unsigned and (1L shl (bits - 1)) != 0L) unsigned - (1L shl bits) else unsigned
        return BaseResult(
            value = unsigned,
            dec = if (base == 10) parsed.toString() else unsigned.toString(),
            hex = java.lang.Long.toHexString(unsigned).uppercase(),
            bin = java.lang.Long.toBinaryString(unsigned).padStart(bits, '0').chunked(4).joinToString(" "),
            oct = java.lang.Long.toOctalString(unsigned),
            signed = signed,
        )
    }

    // ---- Engineering economics ----
    data class EconFactors(
        val fp: Double, val pf: Double, val pa: Double, val ap: Double,
        val fa: Double, val af: Double, val pg: Double, val ag: Double,
    )

    fun econ(iPercent: Double, n: Int): EconFactors {
        val i = iPercent / 100.0
        val g = (1 + i).pow(n)
        return EconFactors(
            fp = g,
            pf = 1 / g,
            pa = (g - 1) / (i * g),
            ap = i * g / (g - 1),
            fa = (g - 1) / i,
            af = i / (g - 1),
            pg = (g - 1) / (i * i * g) - n / (i * g),
            ag = 1 / i - n / (g - 1),
        )
    }

    // ---- Three-phase ----
    data class ThreePhase(val vPhase: Double, val iPhase: Double, val s: Double, val p: Double, val q: Double, val zPhase: Double)

    fun threePhase(vLine: Double, iLine: Double, pf: Double, wye: Boolean): ThreePhase {
        val vPh = if (wye) vLine / sqrt(3.0) else vLine
        val iPh = if (wye) iLine else iLine / sqrt(3.0)
        val s = sqrt(3.0) * vLine * iLine
        val p = s * pf
        val q = s * sqrt((1 - pf * pf).coerceAtLeast(0.0))
        return ThreePhase(vPh, iPh, s, p, q, vPh / iPh)
    }

    // ---- RLC ----
    data class Resonance(val w0: Double, val f0: Double, val qSeries: Double, val qParallel: Double, val bwSeries: Double, val bwParallel: Double)

    fun resonance(r: Double, l: Double, c: Double): Resonance {
        val w0 = 1 / sqrt(l * c)
        val qs = w0 * l / r
        val qp = w0 * r * c
        return Resonance(w0, w0 / (2 * Math.PI), qs, qp, r / l, 1 / (r * c))
    }

    fun series(values: List<Double>) = values.sum()
    fun parallel(values: List<Double>) = if (values.isEmpty() || values.any { it == 0.0 }) 0.0 else 1 / values.sumOf { 1 / it }

    // ---- Op amps ----
    data class OpAmp(val gain: Double, val vOut: Double, val bandwidth: Double?)

    /** An ideal op amp, apart from its gain-bandwidth product [gbw], which the noise gain 1 + Rf/Rin divides in both circuits. */
    fun opAmp(inverting: Boolean, rIn: Double, rF: Double, vIn: Double, gbw: Double?): OpAmp {
        val noise = 1 + rF / rIn
        val gain = if (inverting) -rF / rIn else noise
        return OpAmp(gain, gain * vIn, gbw?.div(noise))
    }

    // ---- Second-order step response ----
    /** What does not exist for an overdamped system is null. The settling time is the usual 4/(ζωn). */
    data class Step(val overshoot: Double?, val peakTime: Double?, val settling: Double?, val damped: Double?, val poles: List<Complex>)

    fun step(zeta: Double, wn: Double): Step {
        val s = zeta * wn
        if (zeta >= 1) {
            val d = wn * sqrt(zeta * zeta - 1)
            return Step(null, null, null, null, listOf(Complex(-s + d, 0.0), Complex(-s - d, 0.0)))
        }
        val root = sqrt(1 - zeta * zeta)
        val wd = wn * root
        return Step(100 * exp(-Math.PI * zeta / root), Math.PI / wd, if (s > 0) 4 / s else null, wd, listOf(Complex(-s, wd), Complex(-s, -wd)))
    }

    // ---- Transformer ----
    data class Transformer(val ratio: Double, val i1: Double, val i2: Double, val zBase1: Double, val zBase2: Double, val referred: Double)

    /** An ideal single-phase transformer rated [s] at [v1] and [v2], with a load of [z] on the secondary. */
    fun transformer(s: Double, v1: Double, v2: Double, z: Double): Transformer =
        Transformer(v1 / v2, s / v1, s / v2, v1 * v1 / s, v2 * v2 / s, z * (v1 / v2).pow(2))

    // ---- Per unit, three-phase ----
    data class PerUnit(val zBase: Double, val iBase: Double, val zPu: Double, val fault: Double)

    /** [s] is the three-phase base and [v] the line voltage; [z] is in ohms per phase. */
    fun perUnit(s: Double, v: Double, z: Double): PerUnit {
        val zb = v * v / s
        val ib = s / (sqrt(3.0) * v)
        return PerUnit(zb, ib, z / zb, ib * zb / z)
    }

    // ---- Logic minimization ----
    /** A product term: the bits in [mask] matter, and have to be as in [value]. */
    private data class Term(val value: Int, val mask: Int) {
        fun covers(m: Int) = m and mask == value
    }

    /** The shortest sum of products for [table], for up to four variables: fewest terms first, then fewest letters. */
    fun minimalSop(table: TruthTable): String {
        val n = table.vars.size
        require(n <= 4) { "Use at most 4 variables" }
        val ones = table.minterms
        if (ones.isEmpty()) return "0"
        if (ones.size == 1 shl n) return "1"
        val all = (1 shl n) - 1
        // Every term that covers ones only, without those that lie within a bigger one.
        val inside = (0..all).flatMap { mask -> (0..all).filter { it and mask == it }.map { Term(it, mask) } }
            .filter { t -> (0..all).all { !t.covers(it) || it in ones } }
        val primes = inside.filter { t -> inside.none { it != t && it.mask and t.mask == it.mask && t.value and it.mask == it.value } }
            .sortedWith(compareBy({ it.mask.countOneBits() }, { -it.value }))
        fun covers(terms: List<Term>) = ones.all { m -> terms.any { it.covers(m) } }
        fun choose(k: Int, from: Int, picked: List<Term>): List<List<Term>> =
            if (k == 0) listOfNotNull(picked.takeIf(::covers)) else (from..primes.size - k).flatMap { choose(k - 1, it + 1, picked + primes[it]) }
        val best = (1..primes.size).firstNotNullOf { k -> choose(k, 0, emptyList()).minByOrNull { terms -> terms.sumOf { it.mask.countOneBits() } } }
        return best.joinToString(" + ") { t ->
            table.vars.withIndex().filter { (i, _) -> t.mask shr (n - 1 - i) and 1 == 1 }
                .joinToString("") { (i, v) -> if (t.value shr (n - 1 - i) and 1 == 1) "$v" else "$v′" }
        }
    }

    /** The minterms of a Karnaugh map in its rows, for two to four variables. Neighbors differ in one bit. */
    fun karnaugh(vars: Int): List<List<Int>> {
        val gray = listOf(0, 1, 3, 2)
        val rowBits = vars / 2
        val columnBits = vars - rowBits
        return gray.take(1 shl rowBits).map { r -> gray.take(1 shl columnBits).map { c -> (r shl columnBits) or c } }
    }

    // ---- Boolean expressions ----
    sealed interface Expr {
        fun eval(env: Map<Char, Boolean>): Boolean
    }
    private data class Var(val name: Char) : Expr { override fun eval(env: Map<Char, Boolean>) = env.getValue(name) }
    private data class Const(val v: Boolean) : Expr { override fun eval(env: Map<Char, Boolean>) = v }
    private data class Not(val e: Expr) : Expr { override fun eval(env: Map<Char, Boolean>) = !e.eval(env) }
    private data class And(val a: Expr, val b: Expr) : Expr { override fun eval(env: Map<Char, Boolean>) = a.eval(env) && b.eval(env) }
    private data class Or(val a: Expr, val b: Expr) : Expr { override fun eval(env: Map<Char, Boolean>) = a.eval(env) || b.eval(env) }
    private data class Xor(val a: Expr, val b: Expr) : Expr { override fun eval(env: Map<Char, Boolean>) = a.eval(env) != b.eval(env) }

    data class TruthTable(val vars: List<Char>, val rows: List<Pair<List<Boolean>, Boolean>>) {
        val minterms: List<Int> get() = rows.indices.filter { rows[it].second }
        val maxterms: List<Int> get() = rows.indices.filter { !rows[it].second }
    }

    /**
     * Parses A–Z variables with NOT (' ′ ! ~ ¬), AND (implicit, * · &), XOR (^ ⊕), OR (+ |), parentheses,
     * and the constants 0/1. Precedence: NOT > AND > XOR > OR.
     */
    fun truthTable(expression: String): TruthTable {
        val src = expression.filterNot { it.isWhitespace() }.uppercase()
        require(src.isNotEmpty()) { "Enter an expression" }
        var pos = 0
        fun peek(): Char? = src.getOrNull(pos)
        fun startsUnary(c: Char?) = c != null && (c in 'A'..'Z' || c == '(' || c in "!~¬01")

        lateinit var parseOr: () -> Expr
        fun parsePrimary(): Expr {
            val c = peek() ?: throw IllegalArgumentException("Unexpected end of expression")
            return when {
                c == '(' -> {
                    pos++
                    val e = parseOr()
                    require(peek() == ')') { "Missing )" }
                    pos++
                    e
                }
                c in 'A'..'Z' -> { pos++; Var(c) }
                c == '0' || c == '1' -> { pos++; Const(c == '1') }
                else -> throw IllegalArgumentException("Unexpected '$c'")
            }
        }
        fun parseUnary(): Expr {
            val c = peek()
            if (c != null && c in "!~¬") {
                pos++
                return Not(parseUnary())
            }
            var e = parsePrimary()
            while (peek() == '\'' || peek() == '′') {
                pos++
                e = Not(e)
            }
            return e
        }
        fun parseAnd(): Expr {
            var e = parseUnary()
            while (true) {
                val c = peek()
                if (c != null && c in "*·&") {
                    pos++
                    e = And(e, parseUnary())
                } else if (startsUnary(c)) {
                    e = And(e, parseUnary())
                } else break
            }
            return e
        }
        fun parseXor(): Expr {
            var e = parseAnd()
            while (peek() == '^' || peek() == '⊕') {
                pos++
                e = Xor(e, parseAnd())
            }
            return e
        }
        parseOr = {
            var e = parseXor()
            while (peek() == '+' || peek() == '|') {
                pos++
                e = Or(e, parseXor())
            }
            e
        }
        val expr = parseOr()
        require(pos == src.length) { "Unexpected '${src[pos]}'" }
        val vars = src.filter { it in 'A'..'Z' }.toSet().sorted()
        require(vars.size <= 6) { "Use at most 6 variables" }
        val n = vars.size
        val rows = (0 until (1 shl n)).map { m ->
            val bits = vars.indices.map { k -> (m shr (n - 1 - k)) and 1 == 1 }
            bits to expr.eval(vars.zip(bits).toMap())
        }
        return TruthTable(vars, rows)
    }
}
