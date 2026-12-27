package com.feundation.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ElectricBolt
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Power
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.feundation.app.data.Calc
import com.feundation.app.data.Complex
import com.feundation.app.data.QuizEngine
import com.feundation.app.ui.Routes
import com.feundation.app.ui.components.AppCard
import com.feundation.app.ui.components.AppPage
import com.feundation.app.ui.components.KeyValue
import com.feundation.app.ui.components.TwoPane
import com.feundation.app.ui.expressive.Badge
import com.feundation.app.ui.expressive.ConnectedChoice
import com.feundation.app.ui.expressive.ShapeBadge
import com.feundation.app.ui.expressive.arriving
import com.feundation.app.ui.expressive.pressedStackShape

private data class ToolDef(val id: String, val title: String, val subtitle: String, val icon: ImageVector)

private val tools = listOf(
    ToolDef("phasor", "Phasor / complex", "Rect ↔ polar, +, −, ×, ÷", Icons.Outlined.Waves),
    ToolDef("base", "Number bases", "Dec, hex, binary, octal, two's complement", Icons.Outlined.Memory),
    ToolDef("logic", "Truth table", "Boolean expression → table and minterms", Icons.Outlined.Code),
    ToolDef("threephase", "Three-phase power", "Y/Δ phase values, P, Q, S", Icons.Outlined.Power),
    ToolDef("econ", "Interest factors", "P/F, A/P, F/A, … for any i and n", Icons.Outlined.Payments),
    ToolDef("db", "Decibels", "Power, voltage and dBm conversions", Icons.Outlined.GraphicEq),
    ToolDef("combine", "Series / parallel", "Combine R, L or C values", Icons.Outlined.Hub),
    ToolDef("rlc", "RLC resonance", "ω₀, f₀, Q and bandwidth", Icons.Outlined.ElectricBolt),
)

@Composable
fun ToolsScreen(nav: NavController) {
    var selected by rememberSaveable { mutableStateOf("phasor") }
    AppPage("Calculators", onBack = { nav.popBackStack() }) { pad ->
        TwoPane(
            modifier = Modifier.padding(pad),
            firstFraction = 0.38f,
            first = { ToolList(selected) { selected = it } },
            second = { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) { ToolBody(selected) } },
            single = { ToolList(null) { nav.navigate(Routes.tool(it)) } },
        )
    }
}

@Composable
fun ToolScreen(nav: NavController, id: String) {
    val def = tools.firstOrNull { it.id == id } ?: return
    AppPage(def.title, onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) { ToolBody(id) }
    }
}

@Composable
private fun ToolList(selected: String?, onSelect: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item {
            Text(
                "Use these to check your work — on exam day you'll only have your approved calculator.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        itemsIndexed(tools) { i, t ->
            val scheme = MaterialTheme.colorScheme
            val chosen = t.id == selected
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            Surface(
                onClick = { onSelect(t.id) },
                interactionSource = interaction,
                shape = pressedStackShape(i, tools.size, pressed),
                color = if (chosen) scheme.secondaryContainer else scheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().arriving(i),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ShapeBadge(t.icon, Badge.COOKIE, if (chosen) scheme.surface else scheme.secondaryContainer, scheme.onSecondaryContainer, active = chosen || pressed)
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.titleMedium)
                        Text(t.subtitle, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolBody(id: String) {
    when (id) {
        "phasor" -> PhasorTool()
        "base" -> BaseTool()
        "logic" -> LogicTool()
        "threephase" -> ThreePhaseTool()
        "econ" -> EconTool()
        "db" -> DbTool()
        "combine" -> CombineTool()
        "rlc" -> RlcTool()
    }
}

// ---------- shared bits ----------

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, suffix: String? = null) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        suffix = suffix?.let { { Text(it) } },
        isError = value.isNotBlank() && QuizEngine.parseNumber(value) == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

private fun String.num(): Double? = QuizEngine.parseNumber(this)

@Composable
private fun ResultCard(content: @Composable () -> Unit) {
    Spacer(Modifier.height(16.dp))
    AppCard(container = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

// ---------- tools ----------

@Composable
private fun ComplexInput(title: String, polar: Boolean, a: String, b: String, onA: (String) -> Unit, onB: (String) -> Unit) {
    Text(title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumField(if (polar) "Magnitude" else "Real", a, onA, Modifier.weight(1f))
        NumField(if (polar) "Angle" else "Imag (j)", b, onB, Modifier.weight(1f), suffix = if (polar) "°" else null)
    }
}

@Composable
private fun PhasorTool() {
    var polarA by rememberSaveable { mutableStateOf(false) }
    var polarB by rememberSaveable { mutableStateOf(true) }
    var a1 by rememberSaveable { mutableStateOf("3") }
    var a2 by rememberSaveable { mutableStateOf("4") }
    var b1 by rememberSaveable { mutableStateOf("10") }
    var b2 by rememberSaveable { mutableStateOf("-30") }
    var op by rememberSaveable { mutableIntStateOf(2) }
    fun build(polar: Boolean, x: String, y: String): Complex? {
        val p = x.num() ?: return null
        val q = y.num() ?: return null
        return if (polar) Complex.polar(p, q) else Complex(p, q)
    }
    Text("Enter each number in rectangular (a + jb) or polar (r∠θ) form.", style = MaterialTheme.typography.bodySmall)
    Spacer(Modifier.height(8.dp))
    ConnectedChoice(listOf("A: a + jb", "A: r∠θ"), if (polarA) 1 else 0) { polarA = it == 1 }
    ComplexInput("A", polarA, a1, a2, { a1 = it }, { a2 = it })
    Spacer(Modifier.height(12.dp))
    ConnectedChoice(listOf("B: a + jb", "B: r∠θ"), if (polarB) 1 else 0) { polarB = it == 1 }
    ComplexInput("B", polarB, b1, b2, { b1 = it }, { b2 = it })
    Spacer(Modifier.height(12.dp))
    ConnectedChoice(listOf("A + B", "A − B", "A × B", "A ÷ B"), op) { op = it }
    val a = build(polarA, a1, a2)
    val b = build(polarB, b1, b2)
    ResultCard {
        if (a == null || b == null) {
            Text("Enter valid numbers")
        } else {
            val r = when (op) { 0 -> a + b; 1 -> a - b; 2 -> a * b; else -> a / b }
            Text("Result", style = MaterialTheme.typography.labelLarge)
            Text(Calc.rect(r), style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
            Text(Calc.polar(r), style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            KeyValue("A", "${Calc.rect(a)}  =  ${Calc.polar(a)}")
            KeyValue("B", "${Calc.rect(b)}  =  ${Calc.polar(b)}")
            KeyValue("A* (conjugate)", Calc.rect(a.conj))
        }
    }
}

@Composable
private fun BaseTool() {
    var input by rememberSaveable { mutableStateOf("-20") }
    var base by rememberSaveable { mutableIntStateOf(0) }
    var bits by rememberSaveable { mutableIntStateOf(0) }
    val bases = listOf(10, 16, 2, 8)
    val widths = listOf(8, 16, 32)
    ConnectedChoice(listOf("DEC", "HEX", "BIN", "OCT"), base) { base = it }
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text("Value") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    ConnectedChoice(widths.map { "$it-bit" }, bits) { bits = it }
    val r = Calc.convertBase(input, bases[base], widths[bits])
    ResultCard {
        if (r == null) Text("Not a valid ${listOf("decimal", "hex", "binary", "octal")[base]} number for ${widths[bits]} bits")
        else {
            KeyValue("Unsigned", "${r.value}")
            KeyValue("Signed (two's comp.)", "${r.signed}")
            KeyValue("Hex", "0x${r.hex}")
            KeyValue("Octal", r.oct)
            Text("Binary", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(top = 4.dp))
            Text(r.bin, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace, modifier = Modifier.horizontalScroll(rememberScrollState()))
        }
    }
}

@Composable
private fun LogicTool() {
    var expr by rememberSaveable { mutableStateOf("AB + A'C") }
    OutlinedTextField(value = expr, onValueChange = { expr = it }, label = { Text("Expression") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Text(
        "NOT: A' or !A · AND: AB or A*B · OR: A+B · XOR: A^B · parentheses OK",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
    )
    val table = runCatching { Calc.truthTable(expr) }
    ResultCard {
        table.onFailure { Text(it.message ?: "Invalid expression") }
        table.onSuccess { t ->
            Text("F = Σm(${t.minterms.joinToString(", ")})", style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Serif)
            Text("F = ΠM(${t.maxterms.joinToString(", ")})", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Serif)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            val header = "  m  " + t.vars.joinToString(" ") + " | F"
            Text(header, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
            t.rows.forEachIndexed { i, (bits, out) ->
                Text(
                    "%3d  ".format(i) + bits.joinToString(" ") { if (it) "1" else "0" } + " | " + (if (out) "1" else "0"),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun ThreePhaseTool() {
    var v by rememberSaveable { mutableStateOf("480") }
    var i by rememberSaveable { mutableStateOf("50") }
    var pf by rememberSaveable { mutableStateOf("0.9") }
    var wye by rememberSaveable { mutableStateOf(true) }
    ConnectedChoice(listOf("Wye (Y)", "Delta (Δ)"), if (wye) 0 else 1) { wye = it == 0 }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumField("Line voltage", v, { v = it }, Modifier.weight(1f), "V")
        NumField("Line current", i, { i = it }, Modifier.weight(1f), "A")
    }
    NumField("Power factor", pf, { pf = it }, Modifier.fillMaxWidth().padding(top = 8.dp))
    val vv = v.num(); val ii = i.num(); val p = pf.num()
    ResultCard {
        if (vv == null || ii == null || p == null || p !in 0.0..1.0 || ii == 0.0) Text("Enter V, I and a power factor between 0 and 1")
        else {
            val r = Calc.threePhase(vv, ii, p, wye)
            KeyValue("Phase voltage", Calc.eng(r.vPhase, "V"))
            KeyValue("Phase current", Calc.eng(r.iPhase, "A"))
            KeyValue("|Z| per phase", Calc.eng(r.zPhase, "Ω"))
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            KeyValue("Apparent power S", Calc.eng(r.s, "VA"))
            KeyValue("Real power P", Calc.eng(r.p, "W"))
            KeyValue("Reactive power Q", Calc.eng(r.q, "var"))
        }
    }
}

@Composable
private fun EconTool() {
    var i by rememberSaveable { mutableStateOf("8") }
    var n by rememberSaveable { mutableStateOf("5") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumField("Interest rate i", i, { i = it }, Modifier.weight(1f), "%")
        NumField("Periods n", n, { n = it }, Modifier.weight(1f))
    }
    val ii = i.num(); val nn = n.num()?.toInt()
    ResultCard {
        if (ii == null || nn == null || ii <= 0 || nn <= 0) Text("Enter i > 0 and n ≥ 1")
        else {
            val f = Calc.econ(ii, nn)
            KeyValue("F/P  (1+i)ⁿ", "%.4f".format(f.fp))
            KeyValue("P/F", "%.4f".format(f.pf))
            KeyValue("P/A", "%.4f".format(f.pa))
            KeyValue("A/P  capital recovery", "%.4f".format(f.ap))
            KeyValue("F/A", "%.4f".format(f.fa))
            KeyValue("A/F  sinking fund", "%.4f".format(f.af))
            KeyValue("P/G", "%.4f".format(f.pg))
            KeyValue("A/G", "%.4f".format(f.ag))
        }
    }
}

@Composable
private fun DbTool() {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var x by rememberSaveable { mutableStateOf("2") }
    val modes = listOf("Power ratio → dB", "Voltage ratio → dB", "dB → ratios", "mW → dBm", "dBm → mW")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        modes.forEachIndexed { i, m -> FilterChip(selected = mode == i, onClick = { mode = i }, label = { Text(m) }) }
    }
    NumField("Value", x, { x = it }, Modifier.fillMaxWidth().padding(top = 8.dp))
    val v = x.num()
    ResultCard {
        if (v == null) Text("Enter a number")
        else when (mode) {
            0 -> KeyValue("10·log₁₀(P₂/P₁)", if (v > 0) "${Calc.num(10 * kotlin.math.log10(v), 4)} dB" else "—")
            1 -> KeyValue("20·log₁₀(V₂/V₁)", if (v > 0) "${Calc.num(20 * kotlin.math.log10(v), 4)} dB" else "—")
            2 -> {
                KeyValue("Power ratio", Calc.num(Math.pow(10.0, v / 10)))
                KeyValue("Voltage ratio", Calc.num(Math.pow(10.0, v / 20)))
            }
            3 -> KeyValue("dBm", if (v > 0) "${Calc.num(10 * kotlin.math.log10(v), 4)} dBm" else "—")
            else -> KeyValue("Power", Calc.eng(Math.pow(10.0, v / 10) / 1000, "W"))
        }
    }
}

@Composable
private fun CombineTool() {
    var values by rememberSaveable { mutableStateOf("6, 3") }
    var kind by rememberSaveable { mutableIntStateOf(0) }
    ConnectedChoice(listOf("R / L", "C"), kind) { kind = it }
    OutlinedTextField(
        value = values, onValueChange = { values = it }, label = { Text("Values, comma-separated") },
        singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
    val list = values.split(',', ';', ' ').filter { it.isNotBlank() }.map { it.num() }
    ResultCard {
        if (list.isEmpty() || list.any { it == null }) Text("Enter numbers separated by commas")
        else {
            val xs = list.filterNotNull()
            val s = Calc.series(xs)
            val p = Calc.parallel(xs)
            if (kind == 0) {
                KeyValue("Series (sum)", Calc.num(s))
                KeyValue("Parallel (1/Σ1/x)", Calc.num(p))
            } else {
                KeyValue("Capacitors in parallel (sum)", Calc.num(s))
                KeyValue("Capacitors in series (1/Σ1/C)", Calc.num(p))
            }
        }
    }
}

@Composable
private fun RlcTool() {
    var r by rememberSaveable { mutableStateOf("10") }
    var l by rememberSaveable { mutableStateOf("0.01") }
    var c by rememberSaveable { mutableStateOf("1e-6") }
    NumField("R", r, { r = it }, Modifier.fillMaxWidth(), "Ω")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        NumField("L", l, { l = it }, Modifier.weight(1f), "H")
        NumField("C", c, { c = it }, Modifier.weight(1f), "F")
    }
    Spacer(Modifier.width(1.dp))
    val rr = r.num(); val ll = l.num(); val cc = c.num()
    ResultCard {
        if (rr == null || ll == null || cc == null || rr <= 0 || ll <= 0 || cc <= 0) Text("Enter positive R, L, C (e.g. 1e-6 for 1 μF)")
        else {
            val res = Calc.resonance(rr, ll, cc)
            KeyValue("ω₀", Calc.eng(res.w0, "rad/s"))
            KeyValue("f₀", Calc.eng(res.f0, "Hz"))
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            KeyValue("Series Q = ω₀L/R", Calc.num(res.qSeries))
            KeyValue("Series BW = R/L", Calc.eng(res.bwSeries, "rad/s"))
            KeyValue("Parallel Q = ω₀RC", Calc.num(res.qParallel))
            KeyValue("Parallel BW = 1/RC", Calc.eng(res.bwParallel, "rad/s"))
        }
    }
}
