package com.minizyz.miuixcalculator.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import com.minizyz.miuixcalculator.core.CalcEngine
import com.minizyz.miuixcalculator.core.CalcOp
import com.minizyz.miuixcalculator.core.CalculatorController
import com.minizyz.miuixcalculator.core.UnaryOp
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun CalculatorScreen(
    darkTheme: Boolean,
    onToggleDarkTheme: () -> Unit,
) {
    val controller = remember { CalculatorController() }
    var scientific by rememberSaveable { mutableStateOf(false) }
    val scheme = MiuixTheme.colorScheme

    val numberBg = scheme.surfaceContainerHigh
    val numberFg = scheme.onSurface
    val opBg = scheme.primary
    val opFg = scheme.onPrimary
    val utilBg = scheme.tertiaryContainer
    val utilFg = scheme.onTertiaryContainer
    val sciBg = scheme.primaryContainer
    val sciFg = scheme.onPrimaryContainer

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
            .padding(horizontal = 12.dp),
    ) {
        // 顶部栏：标题 + 科学模式开关 + 深色模式开关
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "计算器",
                fontSize = 20.sp,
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
            Spacer(Modifier.width(10.dp))
            Text(
                text = "深色",
                fontSize = 13.sp,
                color = scheme.onBackgroundVariant,
            )
            Switch(checked = darkTheme, onCheckedChange = { onToggleDarkTheme() })
        }

        // 记忆指示
        controller.memoryText?.let {
            Text(
                text = "M = $it",
                fontSize = 13.sp,
                color = scheme.onBackgroundVariant,
                modifier = Modifier.padding(start = 4.dp),
            )
        }

        // 显示区：表达式 / 实时预览 / 主数值
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.Bottom,
        ) {
            if (controller.expression.isNotEmpty()) {
                Text(
                    text = controller.expression,
                    fontSize = 16.sp,
                    color = scheme.onBackgroundVariant,
                )
            }
            controller.preview?.let {
                Text(
                    text = "= $it",
                    fontSize = 18.sp,
                    color = scheme.onBackgroundVariant,
                )
            }
            val mainText = controller.error ?: controller.current
            Text(
                text = mainText,
                fontSize = CalcEngine.displayFontSize(mainText).sp,
                color = if (controller.error != null) Color(0xFFE53935) else scheme.onBackground,
                maxLines = 1,
            )
        }

        // 科学模式面板
        AnimatedVisibility(visible = scientific) {
            Column {
                KeyRow {
                    SciKey("logᵧₓ", sciBg, sciFg) { controller.enterOperator(CalcOp.LOGB) }
                    SciKey("ln", sciBg, sciFg) { controller.applyUnary(UnaryOp.LN) }
                    SciKey("log₁₀", sciBg, sciFg) { controller.applyUnary(UnaryOp.LOG10) }
                    SciKey("eˣ", sciBg, sciFg) { controller.applyUnary(UnaryOp.EXP) }
                }
                KeyRow {
                    SciKey("xʸ", sciBg, sciFg) { controller.enterOperator(CalcOp.POW) }
                    SciKey("√", sciBg, sciFg) { controller.applyUnary(UnaryOp.SQRT) }
                    SciKey("x²", sciBg, sciFg) { controller.applyUnary(UnaryOp.SQUARE) }
                    SciKey("1/x", sciBg, sciFg) { controller.applyUnary(UnaryOp.RECIPROCAL) }
                }
                KeyRow {
                    SciKey("n!", sciBg, sciFg) { controller.applyUnary(UnaryOp.FACTORIAL) }
                    SciKey("π", sciBg, sciFg) { controller.inputConstant(CalcEngine.PI) }
                    SciKey("e", sciBg, sciFg) { controller.inputConstant(CalcEngine.E) }
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // 记忆键
        KeyRow {
            SciKey("MC", utilBg, utilFg) { controller.memoryClear() }
            SciKey("MS", utilBg, utilFg) { controller.memoryStore() }
            SciKey("MR", utilBg, utilFg) { controller.memoryRecall() }
            SciKey("M+", utilBg, utilFg) { controller.memoryAdd() }
            SciKey("M−", utilBg, utilFg) { controller.memorySubtract() }
        }

        // 标准键盘
        KeyRow {
            SciKey("AC", utilBg, utilFg) { controller.clearAll() }
            SciKey("⌫", utilBg, utilFg) { controller.backspace() }
            SciKey("%", utilBg, utilFg) { controller.percent() }
            SciKey("÷", opBg, opFg) { controller.enterOperator(CalcOp.DIV) }
        }
        KeyRow {
            DigitKey("7", numberBg, numberFg) { controller.inputDigit("7") }
            DigitKey("8", numberBg, numberFg) { controller.inputDigit("8") }
            DigitKey("9", numberBg, numberFg) { controller.inputDigit("9") }
            SciKey("×", opBg, opFg) { controller.enterOperator(CalcOp.MUL) }
        }
        KeyRow {
            DigitKey("4", numberBg, numberFg) { controller.inputDigit("4") }
            DigitKey("5", numberBg, numberFg) { controller.inputDigit("5") }
            DigitKey("6", numberBg, numberFg) { controller.inputDigit("6") }
            SciKey("−", opBg, opFg) { controller.enterOperator(CalcOp.SUB) }
        }
        KeyRow {
            DigitKey("1", numberBg, numberFg) { controller.inputDigit("1") }
            DigitKey("2", numberBg, numberFg) { controller.inputDigit("2") }
            DigitKey("3", numberBg, numberFg) { controller.inputDigit("3") }
            SciKey("+", opBg, opFg) { controller.enterOperator(CalcOp.ADD) }
        }
        KeyRow {
            SciKey("±", utilBg, utilFg) { controller.negate() }
            DigitKey("0", numberBg, numberFg) { controller.inputDigit("0") }
            DigitKey(".", numberBg, numberFg) { controller.inputDot() }
            SciKey("=", opBg, opFg) { controller.equals() }
        }
    }
}

@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun RowScope.SciKey(
    label: String,
    background: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    CalcKey(
        label = label,
        background = background,
        contentColor = contentColor,
        onClick = onClick,
        modifier = Modifier.weight(1f),
    )
}

@Composable
private fun RowScope.DigitKey(
    label: String,
    background: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    CalcKey(
        label = label,
        background = background,
        contentColor = contentColor,
        onClick = onClick,
        modifier = Modifier.weight(1f),
    )
}

@Composable
private fun CalcKey(
    label: String,
    background: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(62.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 21.sp,
            color = contentColor,
        )
    }
}
