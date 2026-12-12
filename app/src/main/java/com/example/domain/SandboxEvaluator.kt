package com.example.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class DataScienceSummary(
    val count: Int,
    val mean: Double,
    val median: Double,
    val stdDev: Double,
    val min: Double,
    val max: Double,
    val linearSlope: Double,
    val linearIntercept: Double,
    val values: List<Double>
)

/**
 * Play-Policy compliant in-app deterministic computation sandbox (no dynamic .dex/.jar/.so loading).
 * Supports mathematical expression evaluation, numerical derivatives, and statistical/regression analysis.
 */
object SandboxEvaluator {

    private val piRegex = Regex("(?<![a-zA-Z])pi(?![a-zA-Z])", RegexOption.IGNORE_CASE)
    private val eRegex = Regex("(?<![a-zA-Z])e(?![a-zA-Z])", RegexOption.IGNORE_CASE)
    private val xVarRegex = Regex("(?<![a-zA-Z])x(?![a-zA-Z])", RegexOption.IGNORE_CASE)

    fun evaluateExpression(rawExpr: String): Result<Double> {
        return try {
            val cleaned = rawExpr
                .replace(piRegex, PI.toString())
                .replace(eRegex, kotlin.math.E.toString())
                .replace(" ", "")
            require(cleaned.isNotEmpty() && cleaned.length <= 240) {
                "Expression must be 1..240 characters."
            }
            val parser = ExprParser(cleaned)
            val value = parser.parse()
            require(!value.isNaN() && !value.isInfinite()) { "Result is undefined or infinite." }
            Result.success(value)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun evaluateAt(exprWithX: String, xValue: Double): Result<Double> {
        val substituted = exprWithX.replace(xVarRegex, "($xValue)")
        return evaluateExpression(substituted)
    }

    fun numericalDerivative(exprWithX: String, xValue: Double): Result<Double> {
        return try {
            val h = 1e-5
            val fPlus = evaluateAt(exprWithX, xValue + h).getOrThrow()
            val fMinus = evaluateAt(exprWithX, xValue - h).getOrThrow()
            Result.success((fPlus - fMinus) / (2.0 * h))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun analyzeSeries(rawCsvOrNumbers: String): Result<DataScienceSummary> {
        return try {
            val nums = rawCsvOrNumbers
                .split(Regex("[,\\s;\\n]+"))
                .mapNotNull { it.trim().toDoubleOrNull() }
            require(nums.size >= 2) { "Provide at least 2 numeric values separated by commas or spaces." }
            val n = nums.size
            val sorted = nums.sorted()
            val mean = nums.average()
            val median = if (n % 2 == 0) (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0 else sorted[n / 2]
            val variance = nums.sumOf { (it - mean) * (it - mean) } / n
            val stdDev = sqrt(variance)

            // Ordinary least squares linear trend y = slope * i + intercept
            val xMean = (n - 1) / 2.0
            var num = 0.0
            var den = 0.0
            nums.forEachIndexed { idx, y ->
                num += (idx - xMean) * (y - mean)
                den += (idx - xMean) * (idx - xMean)
            }
            val slope = if (abs(den) > 1e-9) num / den else 0.0
            val intercept = mean - slope * xMean

            Result.success(
                DataScienceSummary(
                    count = n,
                    mean = mean,
                    median = median,
                    stdDev = stdDev,
                    min = sorted.first(),
                    max = sorted.last(),
                    linearSlope = slope,
                    linearIntercept = intercept,
                    values = nums
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    data class Matrix2x2Analysis(
        val determinant: Double,
        val trace: Double,
        val inverseFormatted: String
    )

    fun analyzeMatrix2x2(a: Double, b: Double, c: Double, d: Double): Matrix2x2Analysis {
        val det = a * d - b * c
        val trace = a + d
        val inv = if (abs(det) < 1e-12) {
            "Singular matrix (det = 0, no inverse)"
        } else {
            val invA = d / det
            val invB = -b / det
            val invC = -c / det
            val invD = a / det
            "[%.4f, %.4f ; %.4f, %.4f]".format(java.util.Locale.US, invA, invB, invC, invD)
        }
        return Matrix2x2Analysis(determinant = det, trace = trace, inverseFormatted = inv)
    }

    /**
     * Standard Normal CDF approximation (Abramowitz & Stegun 7.1.26) for Module 55 probability checks.
     */
    fun standardNormalCdf(z: Double): Double {
        val sign = if (z < 0) -1.0 else 1.0
        val x = abs(z) / sqrt(2.0)
        val t = 1.0 / (1.0 + 0.3275911 * x)
        val poly = (((((1.061405429 * t - 1.453152027) * t + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t)
        val erf = 1.0 - poly * exp(-x * x)
        return 0.5 * (1.0 + sign * erf)
    }

    private class ExprParser(private val s: String) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            ch = if (++pos < s.length) s[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < s.length) throw IllegalArgumentException("Unexpected character: '${ch.toChar()}'")
            return x
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                when {
                    eat('+'.code) -> x += parseTerm()
                    eat('-'.code) -> x -= parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                when {
                    eat('*'.code) -> x *= parseFactor()
                    eat('/'.code) -> {
                        val d = parseFactor()
                        require(abs(d) > 1e-12) { "Division by zero" }
                        x /= d
                    }
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()
            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                require(eat(')'.code)) { "Missing closing parenthesis" }
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = s.substring(startPos, pos).toDouble()
            } else if (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) {
                while (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) nextChar()
                val func = s.substring(startPos, pos).lowercase()
                x = parseFactor()
                x = when (func) {
                    "sqrt" -> sqrt(x)
                    "sin" -> sin(x)
                    "cos" -> cos(x)
                    "tan" -> tan(x)
                    "ln" -> ln(x)
                    "exp" -> exp(x)
                    "abs" -> abs(x)
                    else -> throw IllegalArgumentException("Unknown function: $func")
                }
            } else {
                throw IllegalArgumentException("Unexpected token near position $pos")
            }
            if (eat('^'.code)) x = x.pow(parseFactor())
            return x
        }
    }
}
