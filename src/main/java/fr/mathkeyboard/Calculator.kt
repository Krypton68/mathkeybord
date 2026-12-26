package fr.mathkeyboard

import kotlin.math.*
import java.math.*

const val superscripts = "⁰¹²³⁴⁵⁶⁷⁸⁹"

// Parse once per expression. The graph reuses the same operations for every point.
fun interface Curve {
    fun at(x:Double):Double
}

class Calculator(input: String, private val degrees: Boolean, private val typeset:Boolean=false) {
    private val source = input.replace(',', '.').replace('-', '−').replace('*', '×').replace('·','×').replace('⋅','×')
    private var pos = 0
    private var variable = false
    private fun take(token: String): Boolean {
        if (!source.startsWith(token, pos)) return false
        pos += token.length
        return true
    }
    fun result(): String {
        val n=parse(false).at(0.0)
        require(n.isFinite())
        return BigDecimal.valueOf(n).round(MathContext(12)).stripTrailingZeros().toString().replace('.', ',')
    }
    fun parse(allowX:Boolean):Expression {
        require(source.length in 1..160)
        pos=0
        variable=allowX
        val curve=sum()
        require(pos==source.length)
        return curve
    }
    private fun sum(): Expression {
        var n=product()
        while (true) {
            val left=n
            n=when {
                take("+") -> Expression("+",left,product())
                take("−") -> Expression("−",left,product())
                else -> return n
            }
        }
    }
    private fun product(): Expression {
        var n=factor()
        while (true) {
            val left=n
            n=when {
                take("÷") || take("/") -> Expression("/",left,factor())
                take("×") || (variable && pos<source.length && (source[pos] in "xπe(√sctla" || typeset && source[pos].isLetter())) -> Expression("×",left,factor())
                else -> return n
            }
        }
    }
    private fun factor(): Expression {
        if (take("−")) return Expression("neg",factor())
        if (take("+")) return factor()
        var n=atom()
        val start=pos
        var exponent=0.0
        while (pos < source.length && source[pos] in superscripts) {
            exponent=exponent*10+superscripts.indexOf(source[pos++])
        }
        if (pos>start) n=Expression("^",n,num(exponent))
        while(take("%")) n=Expression("/",n,num(100.0))
        if(take("^")) n=Expression("^",n,factor())
        return n
    }
    private fun atom(): Expression {
        if (take("π")) return Expression("π")
        if (take("e")) return Expression("e")
        if (variable && take("x")) return Expression("x")
        if(typeset && pos<source.length && source[pos].isLetter() &&
            listOf("sin(","cos(","tan(","arctan(","ln(","lnabs(","log(","sqrt(").none { source.startsWith(it,pos) })
            return Expression(source[pos++].toString())
        val start=pos
        while (pos < source.length && source[pos] in "0123456789.") pos++
        if(pos>start) {
            val constant=source.substring(start,pos).toDouble()
            require(constant.isFinite())
            return num(constant)
        }
        while(pos<source.length && source[pos] in "abcdefghijklmnopqrstuvwxyz√") pos++
        val name=source.substring(start,pos)
        require(take("("))
        val f=sum()
        require(take(")"))
        return when(name) {
            "" -> f
            "sin","cos","tan","arctan" -> Expression(name,f,deg=degrees)
            "ln","log","lnabs" -> Expression(name,f)
            "√","sqrt" -> Expression("√",f)
            else -> throw IllegalArgumentException("Fonction inconnue")
        }
    }
}

private val shortFn=Regex("""(sin|cos|tan|ln|log|√)x([⁰¹²³⁴⁵⁶⁷⁸⁹]*)""")
private val absoluteLog=Regex("""ln\|([^|]+)\|""")
private val trigPower=Regex("""(sin|cos|tan)([²³])\(x\)""")
fun graphFormula(raw:String):String {
    val line=raw.substringAfterLast('\n').trim()
    require(line.length in 1..160)
    val input=line.filterNot { it.isWhitespace() }.lowercase().replace("log₁₀","log")
    val name=input.removePrefix("f(x)=").removePrefix("y=")
    val expanded=shortFn.replace(absoluteLog.replace(name) { "lnabs("+it.groupValues[1]+")" }) { it.groupValues[1]+"(x"+it.groupValues[2]+")" }
    return trigPower.replace(expanded) { it.groupValues[1]+"(x)"+it.groupValues[2] }
}

fun graphCurve(formula:String,degrees:Boolean) =
    Calculator(normalizeFractions(formula),degrees).parse(true)

// Only suggest a letter after a coefficient with a missing right operand.
// In particular, keep valid products such as 3×x or 3×(x+1) intact.
private val incompleteProduct=Regex("""(?<=[0-9])×(?=[)]|$)""")

fun graphSuggestion(raw:String,degrees:Boolean):String? {
    val formula=try { graphFormula(raw) } catch (_:IllegalArgumentException) { return null }
    val candidate=incompleteProduct.replace(formula,"x")
    if(candidate==formula) return null
    return try {
        graphCurve(candidate,degrees)
        candidate
    } catch (_:IllegalArgumentException) { null }
}

fun mathToken(key:String) = if (key.length>1 || key=="√") "$key(" else key

fun calculationSuffix(before:String, degrees:Boolean):String? {
    val input=before.takeLastWhile { !it.isWhitespace() && it !in "=:;" }
    if (input.length !in 1..160) return null
    return try {
        " = " + Calculator(normalizeFractions(input),degrees).result()
    } catch (_:IllegalArgumentException) {
        null
    } catch (_:IllegalStateException) {
        null
    }
}

enum class FractionPart { NONE, TOP, BOTTOM }

private const val plain = "0123456789+−()xn"
private const val upper = superscripts + "⁺⁻⁽⁾ˣⁿ"
private const val lower = "₀₁₂₃₄₅₆₇₈₉₊₋₍₎ₓₙ"

fun fractionKey(part: FractionPart, key: Char): String {
    val index = plain.indexOf(key)
    require(index >= 0)
    return when(part) {
        FractionPart.TOP -> upper[index]
        FractionPart.BOTTOM -> lower[index]
        FractionPart.NONE -> key
    }.toString()
}

private val fractionPattern = Regex("([$upper]+)⁄([$lower]+)")
internal fun normalizeFractions(input: String): String {
    fun decode(text: String, alphabet: String) = text.map { plain[alphabet.indexOf(it)] }.joinToString("")
    return fractionPattern.replace(input) {
        val top = decode(it.groupValues[1],upper)
        val bottom = decode(it.groupValues[2],lower)
        "(($top)÷($bottom))"
    }
}

enum class FormulaStage(val text:String) {
    START("("), DENOMINATOR(")/("), END(")")
}

val mathRows = listOf("sin cos tan ln log √","7 8 9 ( ) π e","4 5 6 × ÷ % ^","1 2 3 + − =","0 , .")
