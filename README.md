# Miuix Calculator

[![Android CI](https://github.com/minizyz/miuix-calculator/actions/workflows/android.yml/badge.svg)](https://github.com/minizyz/miuix-calculator/actions/workflows/android.yml)

一个基于 **Jetpack Compose** 与 [Miuix](https://github.com/compose-miuix-ui/miuix) 组件库的移动端计算器，支持标准 / 科学两种模式、高精度小数、记忆功能、深浅色切换与实时结果预览。

## 功能特性

- **标准模式**：4 列键盘，加减乘除、百分号、正负号、退格、清零。
- **科学模式**（顶部「科学」开关切换）：采用 7 列 6 行键盘，`=` 为跨两行大键。
  - **任意数为底的对数** `logᵧₓ`：先输入底数，按 `logᵧₓ`，再输入真数，按 `=`，即 `log_b(x) = ln(x) / ln(b)`。
  - 幂与根：`x²`、`x³`、`xʸ`、`√`、`∛x`、`1/x`、`x!`。
  - 对数与常量：`ln`、`log`（以 10 为底）、`π`、`e`。
  - **三角函数与反三角函数**：`sin`、`cos`、`tan`；按 `Inv` 切换为 `sin⁻¹`、`cos⁻¹`、`tan⁻¹`。
  - **角度制切换**：`Rad` 键在角度（Deg）/ 弧度（Rad）之间切换，显示区左上角同步提示；激活时该键高亮。
  - **括号**：`(` 将当前运算上下文压栈并开始新一层，`)` 先算出括号内结果再回到外层，显示区提示当前括号深度。
  - **记忆键**：`MC`、`M+`、`M−`、`MR` 直接集成在科学键盘首行。
- **高精度**：内部基于 `BigDecimal`，四则、`ln`、`exp`、`log` 等保留 100 位有效数字；结果去除尾随零、以纯十进制展示，不使用科学计数法（工程上的“无限位小数”）。三角与反三角函数通过 JVM `Math` 桥接，返回 16 位有效数字。
- **记忆功能**：`MC` 清除、`MS` 存入、`MR` 读取、`M+` 累加、`M−` 累减，记忆值非空时在显示区上方以 `M = ...` 提示。
- **实时结果显示**：输入右操作数时即时预览当前式子的计算结果（`= ...`）。
- **浅色 / 深色切换**：顶部「深色」开关切换 Miuix 配色方案，选择通过 `SharedPreferences` 持久化。
- **自适应应用图标**：蓝底白色线性计算器图形，随系统主题做圆形 / 方形裁切。

## 技术栈与 SDK

| 项目 | 版本 / 配置 |
| --- | --- |
| minSdk | **26**（Android 8.0） |
| targetSdk | **31**（Android 12） |
| compileSdk | 37（Miuix 0.9.4 工具链要求） |
| AGP | 9.4.1（内置 Kotlin 支持） |
| Kotlin | 2.4.20（由 compose 插件版本对齐 KGP） |
| Compose Compiler | 2.4.20 |
| Gradle | 9.7.1 |
| JDK | 21 |
| UI 库 | `top.yukonga.miuix.kmp:miuix-ui-android:0.9.4` |
| 入口 | `androidx.activity:activity-compose:1.13.0`、`activity-ktx:1.13.0` |

> AGP 9 起内置 Kotlin 编译，因此项目**不再应用** `org.jetbrains.kotlin.android` 插件；Kotlin 的 jvmTarget 默认跟随 `compileOptions.targetCompatibility`（21）。

## 目录结构

```
MiuixCalculator/
├── .github/workflows/android.yml   # GitHub Actions 自动编译
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/
        │   ├── drawable/ic_launcher_foreground.xml
        │   ├── mipmap-anydpi-v26/ic_launcher.xml
        │   ├── mipmap-anydpi-v26/ic_launcher_round.xml
        │   ├── values/colors.xml
        │   ├── values/strings.xml
        │   └── values/themes.xml
        └── java/com/minizyz/miuixcalculator/
            ├── MainActivity.kt
            ├── core/
            │   ├── CalcEngine.kt          # 高精度运算与科学函数
            │   └── CalculatorController.kt # 状态机、括号栈与按键逻辑
            └── ui/
                ├── CalculatorTheme.kt      # Miuix 深浅色主题
                └── CalculatorScreen.kt     # 显示区与两套键盘
```

## 科学键盘布局

| 行 | 键位 |
| --- | --- |
| 1 | `(` `)` `1/x` `MC` `M+` `M−` `MR` |
| 2 | `x²` `x³` `xʸ` `C` `÷` `×` `⌫` |
| 3 | `x!` `√` `∛x` `7` `8` `9` `−` |
| 4 | `e` `ln` `log` `4` `5` `6` `+` |
| 5 | `sin` `cos` `tan` `1` `2` `3` `=`（跨两行） |
| 6 | `Inv` `Rad` `π` `%` `0` `.` |

## 任意底对数用法示例

计算 `log₂(8)`：

1. 输入 `2`
2. 按 `logᵧₓ`
3. 输入 `8`
4. 按 `=`，得到 `3`

## 精度与边界说明

- 四则与 `ln` / `exp` / `log` 内部精度为 100 位有效数字；超越函数通过级数展开求解，收敛阈值比精度再多留 2 位。
- 三角、反三角函数基于 `java.lang.Math`（双精度）实现，结果为 16 位有效数字；`sin(30)` 在 Deg 模式下返回 `0.5`。
- 除零、对数真数 ≤ 0、对数底数 ≤ 0 或等于 1、负数开平方、负数 / 非整数阶乘、反三角函数超出 `[-1, 1]`、`tan(90°)` 等情况会在显示区以红色中文错误信息提示。
- 阶乘仅支持 0–1000 的非负整数。

## 构建

- 使用 Android Studio（支持 AGP 9.x 的版本）打开本目录，等待 Gradle 同步完成；或在命令行执行：

```bash
./gradlew assembleDebug
```

> 首次构建需下载 Gradle 9.7.1、AGP 9.4.1、SDK Platform 37 与依赖，请保持网络可访问 Google Maven 与 Maven Central。若缺少 Gradle Wrapper JAR，可先在装有 Gradle 9.7.1 的环境执行 `gradle wrapper --gradle-version 9.7.1`，或直接由 Android Studio 生成。

## 持续集成

`.github/workflows/android.yml` 在推送到 `main`、提交 Pull Request 或手动触发时自动编译（已实测通过）：

1. JDK 21（temurin），Gradle 9.7.1 由 `gradle/actions/setup-gradle` 临时提供，**不依赖仓库内的 Gradle Wrapper**。
2. 复用 runner 预装的 Android SDK，只做尽力而为的 license 接受与组件预装；`platforms;android-37` 缺失时由 AGP 在构建期自动下载。
3. 执行 `gradle :app:assembleDebug`，失败时把 `What went wrong` / `Caused by` 的关键行回显为运行注解。
4. 成功后上传 `miuix-calculator-debug`（APK，保留 14 天）；失败时上传 `build-reports`。

APK 可在对应运行详情页的 **Artifacts** 区下载。

## 许可证

Apache-2.0
