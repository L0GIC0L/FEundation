package com.feundation.app.data

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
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
