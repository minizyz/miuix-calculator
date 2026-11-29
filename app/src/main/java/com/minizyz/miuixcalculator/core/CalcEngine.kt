package com.minizyz.miuixcalculator.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.max

/**
 * 计算异常，携带可直接展示给用户的中文说明。
 */
class CalcException(message: String) : ArithmeticException(message)

/**
 * 高精度计算引擎。
 *
 * 所有运算均基于 [BigDecimal]，内部保留 [PRECISION] 位有效数字，
 * 展示时去除多余的尾随零，不使用科学计数法，以呈现尽可能完整的小数位。
 */
object CalcEngine {

    /** 内部参与运算的有效数字位数（“无限位小数”的工程上限）。 */
    const val PRECISION = 100

    val MC: MathContext = MathContext(PRECISION, RoundingMode.HALF_UP)

    private val ONE = BigDecimal.ONE
    private val TWO = ONE.add(ONE)
    private val THREE = ONE.add(TWO)
    private val TEN = BigDecimal.TEN

    /** ln(10)，约 100 位。 */
    private val LN10 = BigDecimal(
        "2.3025850929940456840179914546843642076011014886287729760333279009675726096773524802359972050895982983"
    )

    /** 圆周率 π，约 100 位。 */
    val PI = BigDecimal(
        "3.1415926535897932384626433832795028841971693993751058209749445923078164062862089986280348253421170679"
    )

    /** 自然常数 e，约 100 位。 */
    val E = BigDecimal(
        "2.7182818284590452353602874713526624977572470936999595749669676277240766303535475945713821785251664274"
    )

    /** 级数收敛阈值：比精度再多留 2 位。 */
    private val EPS = BigDecimal("1E-${PRECISION + 2}")

    // region 二元基本运算

    fun add(a: BigDecimal, b: BigDecimal): BigDecimal = a.add(b, MC)

    fun subtract(a: BigDecimal, b: BigDecimal): BigDecimal = a.subtract(b, MC)

    fun multiply(a: BigDecimal, b: BigDecimal): BigDecimal = a.multiply(b, MC)

    fun divide(a: BigDecimal, b: BigDecimal): BigDecimal {
        if (b.signum() == 0) throw CalcException("除数不能为零")
        return a.divide(b, MC)
    }

    // endregion

    // region 超越函数

    /** 自然对数 ln(x)，x > 0。 */
    fun ln(x: BigDecimal): BigDecimal {
        if (x.signum() <= 0) throw CalcException("ln 的定义域为正数")

        // 先把 x 归一化到 [1, 10)，记录乘以 10 的次数 k。
        var work = x
        var k = 0
        while (work >= TEN) {
            work = work.divide(TEN, MC)
            k++
        }
        while (work < ONE) {
            work = work.multiply(TEN, MC)
            k--
        }

        // ln(y) = 2 · atanh((y-1)/(y+1))，atanh(z) = z + z³/3 + z⁵/5 + ...
        val z = work.subtract(ONE).divide(work.add(ONE), MC)
        var sum = z
        var term = z
        val z2 = z.multiply(z, MC)
        var n = 1
        while (n < 5000) {
            term = term.multiply(z2, MC)
            val next = term.divide(BigDecimal.valueOf(2L * n + 1), MC)
            if (next.abs() < EPS) break
            sum = sum.add(next, MC)
            n++
        }
        var result = sum.multiply(TWO, MC)
        if (k != 0) {
            result = result.add(LN10.multiply(BigDecimal.valueOf(k.toLong()), MC), MC)
        }
        return result
    }

    /** 以任意正数（且不等于 1）为底的对数：log_b(x) = ln(x) / ln(b)。 */
    fun log(base: BigDecimal, x: BigDecimal): BigDecimal {
        if (x.signum() <= 0) throw CalcException("真数必须大于 0")
        if (base.signum() <= 0) throw CalcException("底数必须大于 0")
        if (base.compareTo(ONE) == 0) throw CalcException("底数不能为 1")
        return ln(x).divide(ln(base), MC)
    }

    /** 常用对数 log₁₀(x)。 */
    fun log10(x: BigDecimal): BigDecimal {
        if (x.signum() <= 0) throw CalcException("真数必须大于 0")
        return ln(x).divide(LN10, MC)
    }

    /** 自然指数 e^x，泰勒级数展开。 */
    fun exp(x: BigDecimal): BigDecimal {
        var sum = ONE
        var term = ONE
        var n = 1
        while (n < 5000) {
            term = term.multiply(x, MC).divide(BigDecimal.valueOf(n.toLong()), MC)
            if (term.abs() < EPS) break
            sum = sum.add(term, MC)
            n++
        }
        return sum
    }

    /** 幂运算 a^b = e^(b · ln(a))，要求 a > 0。 */
    fun pow(a: BigDecimal, b: BigDecimal): BigDecimal {
        if (a.signum() <= 0) throw CalcException("仅支持对正数求幂")
        return exp(b.multiply(ln(a), MC))
    }

    // endregion

    // region 其他科学函数

    /** 平方根，牛顿迭代。 */
    fun sqrt(x: BigDecimal): BigDecimal {
        if (x.signum() < 0) throw CalcException("负数不能开平方")
        if (x.signum() == 0) return BigDecimal.ZERO
        var guess = x.divide(TWO, MC)
        repeat(80) {
            val next = guess.add(x.divide(guess, MC)).divide(TWO, MC)
            if (next.compareTo(guess) == 0) return next
            guess = next
        }
        return guess
    }

    /** 阶乘 n!，仅支持非负整数。 */
    fun factorial(x: BigDecimal): BigDecimal {
        if (x.signum() < 0) throw CalcException("阶乘不能为负数")
        val stripped = x.stripTrailingZeros()
        if (stripped.scale() > 0) throw CalcException("阶乘仅支持整数")
        val n = stripped.toLong()
        if (n > 1000) throw CalcException("数值过大")
        var result = ONE
        for (i in 2..n) result = result.multiply(BigDecimal.valueOf(i))
        return result
    }

    /** 立方 x³。 */
    fun cube(x: BigDecimal): BigDecimal = multiply(multiply(x, x), x)

    /** 立方根，牛顿迭代；支持负数（结果为负）。 */
    fun cbrt(x: BigDecimal): BigDecimal {
        if (x.signum() == 0) return BigDecimal.ZERO
        val negative = x.signum() < 0
        val a = x.abs()
        var guess = ONE
        var prev: BigDecimal
        var iter = 0
        do {
            // g' = (2g + a / g²) / 3
            val g2 = guess.multiply(guess, MC)
            prev = guess
            guess = guess.multiply(TWO, MC).add(a.divide(g2, MC), MC).divide(THREE, MC)
            iter++
        } while (guess.compareTo(prev) != 0 && iter < 200)
        return if (negative) guess.negate() else guess
    }

    // endregion

    // region 三角函数

    /*
     * 三角与反三角函数借助 JVM 的 Math 实现，结果按 16 位有效数字返回。
     * 基础四则、ln/exp 等仍为 100 位 BigDecimal 精度。
     */

    private fun toRadians(x: BigDecimal, degrees: Boolean): Double =
        if (degrees) Math.toRadians(x.toDouble()) else x.toDouble()

    fun sin(x: BigDecimal, degrees: Boolean): BigDecimal =
        BigDecimal.valueOf(Math.sin(toRadians(x, degrees)))

    fun cos(x: BigDecimal, degrees: Boolean): BigDecimal =
        BigDecimal.valueOf(Math.cos(toRadians(x, degrees)))

    fun tan(x: BigDecimal, degrees: Boolean): BigDecimal {
        val r = toRadians(x, degrees)
        if (Math.abs(Math.cos(r)) < 1e-15) throw CalcException("该角度的正切不存在")
        return BigDecimal.valueOf(Math.tan(r))
    }

    fun asin(x: BigDecimal, degrees: Boolean): BigDecimal {
        if (x.abs() > ONE) throw CalcException("反正弦的定义域是 [-1, 1]")
        val rad = Math.asin(x.toDouble())
        return BigDecimal.valueOf(if (degrees) Math.toDegrees(rad) else rad)
    }

    fun acos(x: BigDecimal, degrees: Boolean): BigDecimal {
        if (x.abs() > ONE) throw CalcException("反余弦的定义域是 [-1, 1]")
        val rad = Math.acos(x.toDouble())
        return BigDecimal.valueOf(if (degrees) Math.toDegrees(rad) else rad)
    }

    fun atan(x: BigDecimal, degrees: Boolean): BigDecimal {
        val rad = Math.atan(x.toDouble())
        return BigDecimal.valueOf(if (degrees) Math.toDegrees(rad) else rad)
    }

    // endregion

    // region 格式化

    /**
     * 格式化为纯十进制字符串：去除尾随零与多余的小数点，不使用科学计数法。
     * 非整数结果先舍入到略低于内部精度的有效位数，消除级数展开带来的长尾误差；
     * 整数结果（如阶乘）保持完整精度，不做截断。
     */
    fun format(bd: BigDecimal): String {
        if (bd.compareTo(BigDecimal.ZERO) == 0) return "0"
        val rounded = if (bd.scale() <= 0) {
            bd
        } else {
            bd.round(MathContext(PRECISION - 6, RoundingMode.HALF_UP))
        }
        var s = rounded.stripTrailingZeros().toPlainString()
        if (s == "-0") s = "0"
        return s
    }

    /** 解析输入文本为 BigDecimal；非法输入抛出 [CalcException]。 */
    fun parse(text: String): BigDecimal {
        val cleaned = text.trim().let {
            if (it.endsWith(".")) it + "0" else it
        }.let {
            if (it == "-" || it.isEmpty()) "0" else it
        }
        return try {
            BigDecimal(cleaned, MC)
        } catch (e: NumberFormatException) {
            throw CalcException("无法识别的数字")
        }
    }

    /** 根据结果位数估算展示字号（sp），位数越多字号越小。 */
    fun displayFontSize(text: String): Int {
        val length = max(text.length, 1)
        return when {
            length <= 8 -> 44
            length <= 12 -> 36
            length <= 18 -> 28
            else -> 22
        }
    }

    /** 算式行字号：整条式子越长字越小，保证单行可读。 */
    fun formulaFontSize(text: String): Int = when {
        text.length <= 12 -> 34
        text.length <= 20 -> 28
        text.length <= 30 -> 22
        else -> 18
    }

    /** 结果行字号：跟随结果长度收放。 */
    fun resultFontSize(text: String): Int = when {
        text.length <= 10 -> 30
        text.length <= 16 -> 24
        text.length <= 24 -> 20
        else -> 16
    }

    /** 为整数部分加千分位分隔符，例如 27000 -> 27,000；小数部分原样保留。 */
    fun group(text: String): String {
        if (text.isEmpty()) return text
        val first = text.first()
        if (!first.isDigit() && first != '-') return text
        val negative = first == '-'
        val body = if (negative) text.substring(1) else text
        val dot = body.indexOf('.')
        val intPart = if (dot >= 0) body.substring(0, dot) else body
        val rest = if (dot >= 0) body.substring(dot) else ""
        if (intPart.length <= 3) return text

        val sb = StringBuilder()
        val head = intPart.length % 3
        if (head > 0) sb.append(intPart, 0, head)
        var i = head
        while (i < intPart.length) {
            if (sb.isNotEmpty()) sb.append(',')
            sb.append(intPart, i, i + 3)
            i += 3
        }
        return (if (negative) "-" else "") + sb + rest
    }
}
