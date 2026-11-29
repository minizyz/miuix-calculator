package com.minizyz.miuixcalculator.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.math.BigDecimal

/** 二元运算。 */
enum class CalcOp(val symbol: String) {
    ADD("+"),
    SUB("−"),
    MUL("×"),
    DIV("÷"),
    POW("xʸ"),
    LOGB("logᵧₓ"),
}

/** 一元科学运算。 */
enum class UnaryOp(val symbol: String) {
    SQRT("√"),
    SQUARE("x²"),
    CUBE("x³"),
    CBRT("∛"),
    RECIPROCAL("1/x"),
    LN("ln"),
    LOG10("log"),
    EXP("eˣ"),
    FACTORIAL("x!"),
    SIN("sin"),
    COS("cos"),
    TAN("tan"),
    ASIN("sin⁻¹"),
    ACOS("cos⁻¹"),
    ATAN("tan⁻¹"),
}

/** 角度单位。 */
enum class AngleMode { DEG, RAD }

/**
 * 计算器状态控制器。持有所有界面状态并处理按键逻辑，
 * 不依赖 Android 框架，便于测试与复用。
 */
class CalculatorController {

    /** 括号层级快照：进入括号前的运算上下文。 */
    private data class ParenFrame(
        val accumulator: BigDecimal?,
        val pendingOp: CalcOp?,
    )

    /** 当前输入框（原始文本）。 */
    var current by mutableStateOf("0")
        private set

    /** 暂存的左操作数。 */
    var accumulator by mutableStateOf<BigDecimal?>(null)
        private set

    /** 待执行的二元运算。 */
    var pendingOp by mutableStateOf<CalcOp?>(null)
        private set

    /** 刚按下过 `=` 或运算符，下一次数字输入应替换当前值。 */
    var justEvaluated by mutableStateOf(false)
        private set

    /** 记忆存储。 */
    var memory by mutableStateOf(BigDecimal.ZERO)
        private set

    /** 顶部表达式行，例如 `12 +`。 */
    var expression by mutableStateOf("")
        private set

    /** 实时预览结果（输入右操作数时即时算出）。 */
    var preview by mutableStateOf<String?>(null)
        private set

    /** 最近一次错误信息，null 表示无错误。 */
    var error by mutableStateOf<String?>(null)
        private set

    /** 角度单位（仅影响三角与反三角函数）。 */
    var angleMode by mutableStateOf(AngleMode.DEG)
        private set

    /** 反函数开关（仅影响三角函数键的语义）。 */
    var inverse by mutableStateOf(false)
        private set

    /** 括号栈。 */
    private val parenStack = ArrayDeque<ParenFrame>()

    /** 当前括号深度，用于界面提示（可观察状态）。 */
    var parenDepth by mutableStateOf(0)
        private set

    private fun currentValue(): BigDecimal = CalcEngine.parse(current)

    // region 模式切换

    fun toggleAngleMode() {
        angleMode = if (angleMode == AngleMode.DEG) AngleMode.RAD else AngleMode.DEG
        refreshPreview()
    }

    fun toggleInverse() {
        inverse = !inverse
    }

    // endregion

    // region 数字与符号输入

    fun inputDigit(digit: String) {
        error = null
        if (justEvaluated) {
            current = digit
            justEvaluated = false
            clearTransient()
            return
        }
        current = when {
            current == "0" -> digit
            current == "-0" -> "-$digit"
            current.replace("-", "").replace(".", "").length >= ENTRY_DIGIT_LIMIT -> current
            else -> current + digit
        }
        refreshPreview()
    }

    fun inputDot() {
        error = null
        if (justEvaluated) {
            current = "0."
            justEvaluated = false
            clearTransient()
            return
        }
        if (!current.contains(".")) current += "."
        refreshPreview()
    }

    /** 直接写入常量（π、e）。 */
    fun inputConstant(value: BigDecimal) {
        error = null
        current = CalcEngine.format(value)
        justEvaluated = false
        refreshPreview()
    }

    fun backspace() {
        if (justEvaluated) return
        current = when {
            current.length <= 1 -> "0"
            current.length == 2 && current.startsWith("-") -> "0"
            else -> current.dropLast(1)
        }
        refreshPreview()
    }

    fun clearAll() {
        current = "0"
        accumulator = null
        pendingOp = null
        justEvaluated = false
        expression = ""
        preview = null
        error = null
        parenStack.clear()
        parenDepth = 0
    }

    fun negate() {
        error = null
        current = CalcEngine.format(currentValue().negate())
        refreshPreview()
    }

    fun percent() {
        error = null
        current = CalcEngine.format(CalcEngine.divide(currentValue(), BigDecimal(100)))
        refreshPreview()
    }

    // endregion

    // region 括号

    /** 进入一层括号：保存外层上下文，括号内从空状态开始。 */
    fun openParen() {
        error = null
        parenStack.addLast(ParenFrame(accumulator, pendingOp))
        parenDepth = parenStack.size
        accumulator = null
        pendingOp = null
        current = "0"
        justEvaluated = false
        preview = null
    }

    /** 结束一层括号：先算出括号内的值，再把它作为外层的当前值。 */
    fun closeParen() {
        error = null
        if (parenStack.isEmpty()) return

        val sub = try {
            val acc = accumulator
            val op = pendingOp
            if (acc != null && op != null) evaluate(acc, op, currentValue()) else currentValue()
        } catch (e: CalcException) {
            error = e.message
            return
        }

        val frame = parenStack.removeLast()
        parenDepth = parenStack.size
        current = CalcEngine.format(sub)
        accumulator = frame.accumulator
        pendingOp = frame.pendingOp
        justEvaluated = false
        refreshPreview()
    }

    // endregion

    // region 运算

    fun enterOperator(op: CalcOp) {
        error = null
        val cur = currentValue()
        val acc = accumulator
        val pending = pendingOp

        val base = try {
            when {
                // 连续运算：先把上一条式子算完
                acc != null && pending != null && !justEvaluated -> evaluate(acc, pending, cur)
                acc != null -> acc
                else -> cur
            }
        } catch (e: CalcException) {
            error = e.message
            return
        }

        accumulator = base
        pendingOp = op
        justEvaluated = true
        expression = "${CalcEngine.format(base)} ${op.symbol}"
        preview = null
    }

    fun equals() {
        val acc = accumulator ?: return
        val op = pendingOp ?: return
        val cur = currentValue()
        try {
            val result = evaluate(acc, op, cur)
            expression = "${CalcEngine.format(acc)} ${op.symbol} ${CalcEngine.format(cur)} ="
            current = CalcEngine.format(result)
            accumulator = null
            pendingOp = null
            justEvaluated = true
            preview = null
            error = null
        } catch (e: CalcException) {
            error = e.message
        }
    }

    fun applyUnary(kind: UnaryOp) {
        error = null
        val v = currentValue()
        try {
            val deg = angleMode == AngleMode.DEG
            val result = when (kind) {
                UnaryOp.SQRT -> CalcEngine.sqrt(v)
                UnaryOp.SQUARE -> CalcEngine.multiply(v, v)
                UnaryOp.CUBE -> CalcEngine.cube(v)
                UnaryOp.CBRT -> CalcEngine.cbrt(v)
                UnaryOp.RECIPROCAL -> CalcEngine.divide(BigDecimal.ONE, v)
                UnaryOp.LN -> CalcEngine.ln(v)
                UnaryOp.LOG10 -> CalcEngine.log10(v)
                UnaryOp.EXP -> CalcEngine.exp(v)
                UnaryOp.FACTORIAL -> CalcEngine.factorial(v)
                UnaryOp.SIN -> CalcEngine.sin(v, deg)
                UnaryOp.COS -> CalcEngine.cos(v, deg)
                UnaryOp.TAN -> CalcEngine.tan(v, deg)
                UnaryOp.ASIN -> CalcEngine.asin(v, deg)
                UnaryOp.ACOS -> CalcEngine.acos(v, deg)
                UnaryOp.ATAN -> CalcEngine.atan(v, deg)
            }
            expression = "${kind.symbol}(${CalcEngine.format(v)})"
            current = CalcEngine.format(result)
            justEvaluated = true
            preview = null
        } catch (e: CalcException) {
            error = e.message
        }
    }

    // endregion

    // region 记忆功能

    fun memoryClear() {
        memory = BigDecimal.ZERO
    }

    fun memoryRecall() {
        current = CalcEngine.format(memory)
        justEvaluated = false
        error = null
        refreshPreview()
    }

    fun memoryStore() {
        memory = currentValue()
    }

    fun memoryAdd() {
        memory = CalcEngine.add(memory, currentValue())
    }

    fun memorySubtract() {
        memory = CalcEngine.subtract(memory, currentValue())
    }

    /** 记忆区非空时展示的文本，否则为 null。 */
    val memoryText: String?
        get() = if (memory.compareTo(BigDecimal.ZERO) != 0) CalcEngine.format(memory) else null

    // endregion

    private fun evaluate(a: BigDecimal, op: CalcOp, b: BigDecimal): BigDecimal = when (op) {
        CalcOp.ADD -> CalcEngine.add(a, b)
        CalcOp.SUB -> CalcEngine.subtract(a, b)
        CalcOp.MUL -> CalcEngine.multiply(a, b)
        CalcOp.DIV -> CalcEngine.divide(a, b)
        CalcOp.POW -> CalcEngine.pow(a, b)
        CalcOp.LOGB -> CalcEngine.log(a, b)
    }

    private fun refreshPreview() {
        val acc = accumulator
        val op = pendingOp
        if (acc == null || op == null) {
            preview = null
            return
        }
        try {
            preview = CalcEngine.format(evaluate(acc, op, currentValue()))
        } catch (e: CalcException) {
            preview = null
        }
    }

    private fun clearTransient() {
        accumulator = null
        pendingOp = null
        expression = ""
        preview = null
    }

    companion object {
        private const val ENTRY_DIGIT_LIMIT = 30
    }
}
