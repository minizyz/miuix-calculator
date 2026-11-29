package com.minizyz.miuixcalculator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minizyz.miuixcalculator.core.AngleMode
import com.minizyz.miuixcalculator.core.CalcEngine
import com.minizyz.miuixcalculator.core.CalcOp
import com.minizyz.miuixcalculator.core.CalculatorController
import com.minizyz.miuixcalculator.core.UnaryOp
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 科学键盘单键高度。 */
private val SciKeyHeight = 46.dp

/** 标准键盘单键高度。 */
private val StdKeyHeight = 60.dp

/** 键间距。 */
private val KeyGap = 6.dp

@Composable
fun CalculatorScreen(
    darkTheme: Boolean,
    onToggleDarkTheme: () -> Unit,
) {
    val controller = remember { CalculatorController() }
    var scientific by rememberSaveable { mutableStateOf(false) }
    val scheme = MiuixTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
            .padding(horizontal = 10.dp),
    ) {
        // 顶部栏：标题 + 科学模式开关 + 深色模式开关
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "计算器",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onBackground,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "科学",
                fontSize = 13.sp,
                color = scheme.onBackgroundVariant,
            )
            Switch(checked = scientific, onCheckedChange = { scientific = it })
            Spacer(Modifier.width(8.dp))
            Text(
                text = "深色",
                fontSize = 13.sp,
                color = scheme.onBackgroundVariant,
            )
            Switch(checked = darkTheme, onCheckedChange = { onToggleDarkTheme() })
        }

        // 显示区
        Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (controller.angleMode == AngleMode.DEG) "Deg" else "Rad",
                    fontSize = 12.sp,
                    color = scheme.onBackgroundVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { controller.toggleAngleMode() }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                if (controller.parenDepth > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "(".repeat(controller.parenDepth),
                        fontSize = 12.sp,
                        color = scheme.primary,
                    )
                }
                Spacer(Modifier.weight(1f))
                controller.memoryText?.let {
                    Text(
                        text = "M = $it",
                        fontSize = 12.sp,
                        color = scheme.onBackgroundVariant,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // 算式行：左对齐、自动缩放，末尾带输入光标
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = controller.formula,
                    fontSize = CalcEngine.formulaFontSize(controller.formula).sp,
                    color = scheme.onBackground,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Box(
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .width(2.dp)
                        .height(30.dp)
                        .background(scheme.primary),
                )
            }

            // 结果行：右对齐、千分位分组；出错时在此显示提示
            Box(
                modifier = Modifier.fillMaxWidth().height(42.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                val err = controller.error
                val result = controller.liveResult
                if (err != null) {
                    Text(
                        text = err,
                        fontSize = 15.sp,
                        color = Color(0xFFE53935),
                        maxLines = 2,
                    )
                } else if (result != null) {
                    Text(
                        text = CalcEngine.group(result),
                        fontSize = CalcEngine.resultFontSize(result).sp,
                        color = scheme.onBackgroundVariant,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        if (scientific) {
            SciencePad(controller)
        } else {
            StandardPad(controller)
        }

        Spacer(Modifier.height(8.dp))
    }
}

// region 科学键盘（7 列）

@Composable
private fun SciencePad(controller: CalculatorController) {
    val scheme = MiuixTheme.colorScheme
    val numBg = scheme.surfaceContainerHigh
    val numFg = scheme.onSurface
    val opFg = scheme.primary
    val accentBg = scheme.primary
    val accentFg = scheme.onPrimary
    val activeBg = scheme.primaryContainer
    val activeFg = scheme.onPrimaryContainer

    val inv = controller.inverse
    val rad = controller.angleMode == AngleMode.RAD

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(KeyGap),
    ) {
        // 第 1 行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            CalcKey("(", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.openParen() }
            CalcKey(")", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.closeParen() }
            CalcKey("1/x", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.applyUnary(UnaryOp.RECIPROCAL)
            }
            CalcKey("MC", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.memoryClear() }
            CalcKey("M+", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.memoryAdd() }
            CalcKey("M−", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.memorySubtract() }
            CalcKey("MR", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.memoryRecall() }
        }
        // 第 2 行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            CalcKey("x²", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.applyUnary(UnaryOp.SQUARE)
            }
            CalcKey("x³", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.applyUnary(UnaryOp.CUBE)
            }
            CalcKey("xʸ", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.enterOperator(CalcOp.POW)
            }
            CalcKey("C", numBg, opFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.clearAll() }
            CalcKey("÷", numBg, opFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.enterOperator(CalcOp.DIV)
            }
            CalcKey("×", numBg, opFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.enterOperator(CalcOp.MUL)
            }
            CalcKey("⌫", numBg, opFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.backspace() }
        }
        // 第 3 行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            CalcKey("x!", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.applyUnary(UnaryOp.FACTORIAL)
            }
            CalcKey("√", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.applyUnary(UnaryOp.SQRT)
            }
            CalcKey("∛x", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.applyUnary(UnaryOp.CBRT)
            }
            CalcKey("7", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.inputDigit("7") }
            CalcKey("8", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.inputDigit("8") }
            CalcKey("9", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.inputDigit("9") }
            CalcKey("−", numBg, opFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.enterOperator(CalcOp.SUB)
            }
        }
        // 第 4 行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            CalcKey("e", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.inputConstant(CalcEngine.E, "e")
            }
            CalcKey("ln", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.applyUnary(UnaryOp.LN)
            }
            CalcKey("log", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.applyUnary(UnaryOp.LOG10)
            }
            CalcKey("4", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.inputDigit("4") }
            CalcKey("5", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.inputDigit("5") }
            CalcKey("6", numBg, numFg, Modifier.weight(1f).height(SciKeyHeight)) { controller.inputDigit("6") }
            CalcKey("+", numBg, opFg, Modifier.weight(1f).height(SciKeyHeight)) {
                controller.enterOperator(CalcOp.ADD)
            }
        }
        // 第 5、6 行：左侧 6 列，右侧等号跨两行
        Row(
            modifier = Modifier.fillMaxWidth().height(SciKeyHeight * 2 + KeyGap),
            horizontalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            Column(
                modifier = Modifier.weight(6f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(KeyGap),
            ) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KeyGap),
                ) {
                    if (inv) {
                        CalcKey("sin⁻¹", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) {
                            controller.applyUnary(UnaryOp.ASIN)
                        }
                        CalcKey("cos⁻¹", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) {
                            controller.applyUnary(UnaryOp.ACOS)
                        }
                        CalcKey("tan⁻¹", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) {
                            controller.applyUnary(UnaryOp.ATAN)
                        }
                    } else {
                        CalcKey("sin", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) {
                            controller.applyUnary(UnaryOp.SIN)
                        }
                        CalcKey("cos", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) {
                            controller.applyUnary(UnaryOp.COS)
                        }
                        CalcKey("tan", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) {
                            controller.applyUnary(UnaryOp.TAN)
                        }
                    }
                    CalcKey("1", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) { controller.inputDigit("1") }
                    CalcKey("2", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) { controller.inputDigit("2") }
                    CalcKey("3", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) { controller.inputDigit("3") }
                }
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KeyGap),
                ) {
                    CalcKey(
                        "Inv",
                        if (inv) activeBg else numBg,
                        if (inv) activeFg else numFg,
                        Modifier.weight(1f).fillMaxHeight(),
                    ) { controller.toggleInverse() }
                    CalcKey(
                        "Rad",
                        if (rad) activeBg else numBg,
                        if (rad) activeFg else numFg,
                        Modifier.weight(1f).fillMaxHeight(),
                    ) { controller.toggleAngleMode() }
                    CalcKey("π", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) {
                        controller.inputConstant(CalcEngine.PI, "π")
                    }
                    CalcKey("%", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) { controller.percent() }
                    CalcKey("0", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) { controller.inputDigit("0") }
                    CalcKey(".", numBg, numFg, Modifier.weight(1f).fillMaxHeight()) { controller.inputDot() }
                }
            }
            CalcKey(
                "=",
                accentBg,
                accentFg,
                Modifier.weight(1f).fillMaxHeight(),
                fontSize = 24,
            ) { controller.equals() }
        }
    }
}

// endregion

// region 标准键盘（4 列）

@Composable
private fun StandardPad(controller: CalculatorController) {
    val scheme = MiuixTheme.colorScheme
    val numBg = scheme.surfaceContainerHigh
    val numFg = scheme.onSurface
    val opFg = scheme.primary
    val fnBg = scheme.tertiaryContainer
    val fnFg = scheme.onTertiaryContainer
    val accentBg = scheme.primary
    val accentFg = scheme.onPrimary

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(KeyGap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            CalcKey("MC", fnBg, fnFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.memoryClear() }
            CalcKey("MS", fnBg, fnFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.memoryStore() }
            CalcKey("MR", fnBg, fnFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.memoryRecall() }
            CalcKey("M−", fnBg, fnFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.memorySubtract() }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            CalcKey("AC", fnBg, fnFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.clearAll() }
            CalcKey("⌫", fnBg, fnFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.backspace() }
            CalcKey("%", fnBg, fnFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.percent() }
            CalcKey("÷", numBg, opFg, Modifier.weight(1f).height(StdKeyHeight)) {
                controller.enterOperator(CalcOp.DIV)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            CalcKey("7", numBg, numFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.inputDigit("7") }
            CalcKey("8", numBg, numFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.inputDigit("8") }
            CalcKey("9", numBg, numFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.inputDigit("9") }
            CalcKey("×", numBg, opFg, Modifier.weight(1f).height(StdKeyHeight)) {
                controller.enterOperator(CalcOp.MUL)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            CalcKey("4", numBg, numFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.inputDigit("4") }
            CalcKey("5", numBg, numFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.inputDigit("5") }
            CalcKey("6", numBg, numFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.inputDigit("6") }
            CalcKey("−", numBg, opFg, Modifier.weight(1f).height(StdKeyHeight)) {
                controller.enterOperator(CalcOp.SUB)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            CalcKey("1", numBg, numFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.inputDigit("1") }
            CalcKey("2", numBg, numFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.inputDigit("2") }
            CalcKey("3", numBg, numFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.inputDigit("3") }
            CalcKey("+", numBg, opFg, Modifier.weight(1f).height(StdKeyHeight)) {
                controller.enterOperator(CalcOp.ADD)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeyGap),
        ) {
            CalcKey("±", fnBg, fnFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.negate() }
            CalcKey("0", numBg, numFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.inputDigit("0") }
            CalcKey(".", numBg, numFg, Modifier.weight(1f).height(StdKeyHeight)) { controller.inputDot() }
            CalcKey("=", accentBg, accentFg, Modifier.weight(1f).height(StdKeyHeight), fontSize = 24) {
                controller.equals()
            }
        }
    }
}

// endregion

@Composable
private fun CalcKey(
    label: String,
    background: Color,
    contentColor: Color,
    modifier: Modifier,
    fontSize: Int = 19,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val autoSize = when {
            label.length >= 4 -> fontSize - 4
            label.length == 3 -> fontSize - 2
            else -> fontSize
        }
        Text(
            text = label,
            fontSize = autoSize.sp,
            color = contentColor,
            maxLines = 1,
        )
    }
}
