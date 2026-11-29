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
 *
 * 显示采用「公式 + 结果」两层模型：
 * - [formula] 是完整的算式文本（含括号），每次读取时按当前状态重建，输入过的内容不会被抹掉；
 * - [liveResult] 是整条式子的实时结果。
 *
 * 退格不再只删一个数字，而是回到上一次输入按键前的完整快照，
 * 因此运算符、函数、括号都能逐个撤销；`=` 与记忆键不入历史。
 */
class CalculatorController {

    /** 括号层级快照：进入括号前的运算上下文与已输入文本。 */
    private data class ParenFrame(
        val accumulator: BigDecimal?,
        val pendingOp: CalcOp?,
        val prefix: String,
        val operandText: String,
        val waitingOperand: Boolean,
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

    /** 刚按下过 `=` 或一元函数，下一次数字输入应替换当前值。 */
    var justEvaluated by mutableStateOf(false)
        private set

    /** 上一次操作是 `=`：下一次数字输入开启全新算式。 */
    private var afterEquals by mutableStateOf(false)

    /** 当前层已确定的算式文本（不含正在输入的操作数）。 */
    private var prefix by mutableStateOf("")

    /** 当前操作数在算式里的展示文本（可能与 [current] 不同，例如 `sin(30)`、`(56−6)`）。 */
    private var operandText by mutableStateOf("")

    /** 刚按下运算符/左括号，正在等待新的操作数。 */
    private var waitingOperand by mutableStateOf(false)

    /** 记忆存储。 */
    var memory by mutableStateOf(BigDecimal.ZERO)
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

    /** 退格用的历史状态快照。 */
    private data class Snapshot(
        val current: String,
        val accumulator: BigDecimal?,
        val pendingOp: CalcOp?,
        val justEvaluated: Boolean,
        val afterEquals: Boolean,
        val prefix: String,
        val operandText: String,
        val waitingOperand: Boolean,
        val parenStack: List<ParenFrame>,
        val parenDepth: Int,
        val error: String?,
    )

    private val history = ArrayDeque<Snapshot>()

    /** 当前括号深度，用于界面提示（可观察状态）。 */
    var parenDepth by mutableStateOf(0)
        private set

    private fun currentValue(): BigDecimal = CalcEngine.parse(current)

    // region 显示

    /** 完整算式文本，例如 `45×12×(56−6)`。 */
    val formula: String
        get() {
            var text = if (waitingOperand) prefix else prefix + operandText
            if (parenStack.isNotEmpty()) {
                val frames = parenStack.toList()
                var s = text
                for (i in frames.indices.reversed()) {
                    val f = frames[i]
                    s = f.prefix + (if (f.waitingOperand) "" else f.operandText) + "(" + s
                }
                text = s
            }
            return if (text.isEmpty()) "0" else text
        }

    /** 是否存在待运算上下文（决定结果行是否展示）。 */
    val hasPendingContext: Boolean
        get() = (accumulator != null && pendingOp != null) || parenStack.isNotEmpty() || afterEquals

    /** 整条算式的实时结果；无待运算上下文时返回 null。 */
    val liveResult: String?
        get() {
            if (!hasPendingContext) return null
            if (afterEquals) return current

            var value: BigDecimal = try {
                val acc = accumulator
                val op = pendingOp
                if (acc != null && op != null) evaluate(acc, op, currentValue()) else currentValue()
            } catch (e: CalcException) {
                return null
            }

            val frames = parenStack.toList()
            for (i in frames.indices.reversed()) {
                val f = frames[i]
                val fa = f.accumulator
                val fo = f.pendingOp
                if (fa != null && fo != null) {
                    value = try {
                        evaluate(fa, fo, value)
                    } catch (e: CalcException) {
                        return null
                    }
                }
            }
            return CalcEngine.format(value)
        }

    // endregion

    // region 模式切换

    fun toggleAngleMode() {
        angleMode = if (angleMode == AngleMode.DEG) AngleMode.RAD else AngleMode.DEG
    }

    fun toggleInverse() {
        inverse = !inverse
    }

    // endregion

    // region 数字与符号输入

    fun inputDigit(digit: String) {
        error = null
        if (justEvaluated) {
            record()
            if (afterEquals) resetState()
            current = digit
            operandText = digit
            waitingOperand = false
            justEvaluated = false
            afterEquals = false
            return
        }
        if (waitingOperand) {
            record()
            current = digit
            operandText = digit
            waitingOperand = false
            return
        }
        val next = when {
            current == "0" -> digit
            current == "-0" -> "-$digit"
            current.replace("-", "").replace(".", "").length >= ENTRY_DIGIT_LIMIT -> current
            else -> current + digit
        }
        if (next == current) return
        record()
        current = next
        operandText = current
    }

    fun inputDot() {
        error = null
        if (justEvaluated) {
            record()
            if (afterEquals) resetState()
            current = "0."
            operandText = "0."
            waitingOperand = false
            justEvaluated = false
            afterEquals = false
            return
        }
        if (waitingOperand) {
            record()
            current = "0."
            operandText = "0."
            waitingOperand = false
            return
        }
        if (!current.contains(".")) {
            record()
            current += "."
            operandText = current
        }
    }

    /** 直接写入常量（π、e），[label] 是算式中展示的符号。 */
    fun inputConstant(value: BigDecimal, label: String) {
        error = null
        record()
        if (afterEquals) resetState()
        current = CalcEngine.format(value)
        operandText = label
        waitingOperand = false
        justEvaluated = false
        afterEquals = false
    }

    /** 退格：回退上一次输入（数字、运算符、函数、括号）。 */
    fun backspace() {
        error = null
        val snapshot = history.removeLastOrNull() ?: return
        restore(snapshot)
    }

    fun clearAll() {
        resetState()
        history.clear()
    }

    /** 重置算式状态，但不动记忆值与历史。 */
    private fun resetState() {
        current = "0"
        accumulator = null
        pendingOp = null
        justEvaluated = false
        afterEquals = false
        prefix = ""
        operandText = ""
        waitingOperand = false
        error = null
        parenStack.clear()
        parenDepth = 0
    }

    /** 记录当前状态，供退格回退。 */
    private fun record() {
        if (history.size >= HISTORY_LIMIT) history.removeFirst()
        history.addLast(
            Snapshot(
                current = current,
                accumulator = accumulator,
                pendingOp = pendingOp,
                justEvaluated = justEvaluated,
                afterEquals = afterEquals,
                prefix = prefix,
                operandText = operandText,
                waitingOperand = waitingOperand,
                parenStack = parenStack.toList(),
                parenDepth = parenDepth,
                error = error,
            )
        )
    }

    private fun restore(snapshot: Snapshot) {
        current = snapshot.current
        accumulator = snapshot.accumulator
        pendingOp = snapshot.pendingOp
        justEvaluated = snapshot.justEvaluated
        afterEquals = snapshot.afterEquals
        prefix = snapshot.prefix
        operandText = snapshot.operandText
        waitingOperand = snapshot.waitingOperand
        parenStack.clear()
        parenStack.addAll(snapshot.parenStack)
        parenDepth = snapshot.parenDepth
        error = snapshot.error
    }

    fun negate() {
        error = null
        record()
        current = CalcEngine.format(currentValue().negate())
        operandText = current
        waitingOperand = false
    }

    fun percent() {
        error = null
        record()
        current = CalcEngine.format(CalcEngine.divide(currentValue(), BigDecimal(100)))
        operandText = current
        waitingOperand = false
    }

    // endregion

    // region 括号

    /** 进入一层括号：保存外层上下文，括号内从空状态开始。 */
    fun openParen() {
        error = null
        record()
        parenStack.addLast(
            ParenFrame(
                accumulator = accumulator,
                pendingOp = pendingOp,
                prefix = prefix,
                operandText = if (waitingOperand) "" else operandText,
                waitingOperand = waitingOperand,
            )
        )
        parenDepth = parenStack.size
        accumulator = null
        pendingOp = null
        current = "0"
        prefix = ""
        operandText = ""
        waitingOperand = true
        justEvaluated = false
        afterEquals = false
    }

    /**
     * 结束一层括号：先算出括号内的值，再把它作为外层的当前操作数。
     * `=` 触发的自动闭合传 false，不写入退格历史。
     */
    fun closeParen(recordHistory: Boolean = true) {
        error = null
        if (parenStack.isEmpty()) return

        val innerText = if (waitingOperand) prefix else prefix + operandText
        val sub = try {
            val acc = accumulator
            val op = pendingOp
            if (acc != null && op != null) evaluate(acc, op, currentValue()) else currentValue()
        } catch (e: CalcException) {
            error = e.message
            return
        }

        if (recordHistory) record()
        val frame = parenStack.removeLast()
        parenDepth = parenStack.size
        current = CalcEngine.format(sub)
        prefix = frame.prefix
        operandText = "(" + (if (innerText.isEmpty()) CalcEngine.format(sub) else innerText) + ")"
        accumulator = frame.accumulator
        pendingOp = frame.pendingOp
        waitingOperand = false
        justEvaluated = false
        afterEquals = false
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

        record()
        accumulator = base
        pendingOp = op
        prefix = if (waitingOperand && prefix.isNotEmpty()) {
            prefix.dropLast(1) + op.symbol
        } else {
            prefix + operandText + op.symbol
        }
        operandText = ""
        waitingOperand = true
        justEvaluated = true
        afterEquals = false
    }

    fun equals() {
        // 未闭合的括号先逐层结算（不写历史：`=` 不参与退格）
        while (parenStack.isNotEmpty()) {
            closeParen(recordHistory = false)
            if (error != null) return
        }
        val acc = accumulator ?: return
        val op = pendingOp ?: return
        val cur = currentValue()
        try {
            val result = evaluate(acc, op, cur)
            prefix = (if (waitingOperand) prefix else prefix + operandText) + "="
            current = CalcEngine.format(result)
            operandText = ""
            accumulator = null
            pendingOp = null
            waitingOperand = false
            justEvaluated = true
            afterEquals = true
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
            record()
            current = CalcEngine.format(result)
            operandText = "${kind.symbol}(${CalcEngine.format(v)})"
            waitingOperand = false
            justEvaluated = true
            afterEquals = false
        } catch (e: CalcException) {
            error = e.message
        }
    }

    // endregion

    // region 记忆功能

    fun memoryClear() {
        memory = BigDecimal.ZERO
    }

    /** 记忆读取：只改当前值，不写退格历史。 */
    fun memoryRecall() {
        current = CalcEngine.format(memory)
        operandText = current
        waitingOperand = false
        justEvaluated = false
        afterEquals = false
        error = null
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

    companion object {
        private const val ENTRY_DIGIT_LIMIT = 30

        /** 退格可回退的最大步数。 */
        private const val HISTORY_LIMIT = 200
    }
}
