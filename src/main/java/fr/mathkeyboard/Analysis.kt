package fr.mathkeyboard

import kotlin.math.*
import java.math.BigDecimal

internal fun num(v:Double)=Expression("#",number=v)

// The parser retains the actual expression (including removable discontinuities).
// Only derivative expressions are simplified, and their domain is checked separately.
class Expression internal constructor(
    internal val op:String, internal val left:Expression?=null, internal val right:Expression?=null,
    internal val number:Double=0.0, internal val deg:Boolean=false,
    internal val literal:String?=null
):Curve {
    private val a get()=left!!
    private val b get()=right!!
    internal val weight:Int=1+(left?.weight ?: 0)+(right?.weight ?: 0)
    internal val fixed:Boolean=op!="x" && left?.fixed!=false && right?.fixed!=false
    internal val trig:Boolean=op=="sin" || op=="cos" || op=="tan" || op=="arctan" || left?.trig==true || right?.trig==true
    internal val hasLog:Boolean=op=="log" || left?.hasLog==true || right?.hasLog==true
    private val unit=if(deg) PI/180 else 1.0
    override fun at(x:Double):Double=evaluate(x,null)
    // At a located domain boundary, use exact zero for its radicand only.
    // Rounding x to a Double alone can move a root like √2 outside the domain.
    internal fun evaluate(x:Double,edges:Set<Expression>?):Double {
        if(edges!=null && this in edges) return 0.0
        when(op) {
            "#" -> return number
            "x" -> return x
            "π" -> return PI
            "e" -> return E
        }
        val u=a.evaluate(x,edges)
        if(!u.isFinite()) return Double.NaN
        val v=right?.evaluate(x,edges) ?: 0.0
        if(!v.isFinite()) return Double.NaN
        return when(op) {
            "+" -> u+v
            "−" -> u-v
            "neg" -> -u
            "×" -> u*v
            "/" -> if(v==0.0) Double.NaN else u/v
            "^" -> u.pow(v)
            "√" -> sqrt(u)
            "|","‖" -> abs(u) // On the real line the norm is the absolute value.
            "ln" -> ln(u)
            "lnabs" -> ln(abs(u))
            "arctan" -> atan(u)/unit
            "log" -> log10(u)
            "sin" -> sin(u*unit)
            "cos" -> cos(u*unit)
            "tan" -> if(abs(cos(u*unit))<1e-15) Double.NaN else tan(u*unit)
            else -> error("Opération inconnue")
        }
    }

    private fun isValue(n:Double)=op=="#" && number==n
    private operator fun unaryMinus():Expression=when(op) {
        "#" -> num(-number)
        "neg" -> a
        else -> Expression("neg",this)
    }
    private operator fun plus(v:Expression):Expression=when {
        isValue(0.0) -> v
        v.isValue(0.0) -> this
        op=="#" && v.op=="#" -> num(number+v.number)
        v.op=="neg" -> this-v.a
        else -> Expression("+",this,v)
    }
    private operator fun minus(v:Expression):Expression=when {
        v.isValue(0.0) -> this
        isValue(0.0) -> -v
        op=="#" && v.op=="#" -> num(number-v.number)
        v.op=="neg" -> this+v.a
        else -> Expression("−",this,v)
    }
    private operator fun times(v:Expression):Expression=when {
        isValue(0.0) || v.isValue(0.0) -> num(0.0)
        isValue(1.0) -> v
        v.isValue(1.0) -> this
        isValue(-1.0) -> -v
        v.isValue(-1.0) -> -this
        op=="#" && v.op=="#" -> num(number*v.number)
        v.op=="#" -> v*this
        op=="#" && v.op=="neg" -> num(-number)*v.a
        op=="×" && b.fixed && v.fixed && b.pretty()==v.pretty() -> a*b.raised(num(2.0))
        op=="#" && v.op=="×" && v.a.op=="#" -> num(number*v.a.number)*v.b
        else -> Expression("×",this,v)
    }
    private operator fun div(v:Expression):Expression=when {
        isValue(0.0) -> num(0.0)
        v.isValue(1.0) -> this
        else -> Expression("/",this,v)
    }
    private fun raised(v:Expression):Expression=when {
        v.isValue(0.0) -> num(1.0)
        v.isValue(1.0) -> this
        else -> Expression("^",this,v)
    }
    // Collect c·xⁿ only for integer powers. Keep the coefficient symbolic.
    private fun monomial():Pair<Expression,Int>? {
        if(fixed) return this to 0
        return when(op) {
            "x" -> num(1.0) to 1
            "^" -> if(a.op=="x" && b.op=="#" && b.number in 1.0..999.0 && b.number%1==0.0)
                num(1.0) to b.number.toInt() else null
            "neg" -> a.monomial()?.let { (c,n) -> -c to n }
            "×" -> {
                val (c,n)=a.monomial() ?: return null
                val (d,m)=b.monomial() ?: return null
                c*d to n+m
            }
            else -> null
        }
    }
    // Cancelling powers before differentiation avoids round-off in a quotient
    // whose derivative is constant. The original expression still owns the domain.
    internal fun cancelledQuotient():Expression? {
        if(op!="/" || a.fixed || b.fixed) return null
        val (c,n)=a.monomial() ?: return null
        val (d,m)=b.monomial() ?: return null
        if(m==0 || n<m || d.at(0.0)==0.0 || !d.at(0.0).isFinite()) return null
        return c*Expression("x").raised(num((n-m).toDouble()))/d
    }
    internal fun derivative():Expression {
        if(fixed) return num(0.0)
        if(op=="x") return num(1.0)
        // Simplify before differentiating to avoid cancellation errors, especially
        // in a second derivative. Keep the original f for all domain checks.
        exactPolynomial()?.differentiated()?.asFormula()?.let { return it }
        if(op=="√" && a.op=="^" && a.b.isValue(4.0)) return a.a.raised(num(2.0)).derivative()
        val result=byRule()
        return result.exactPolynomial()?.asFormula() ?: result
    }
    private fun byRule():Expression {
        cancelledQuotient()?.let { return it.derivative() }
        val du=a.derivative()
        val angle=if(deg) Expression("π")/num(180.0)*du else du
        return when(op) {
            "+" -> du+b.derivative()
            "−" -> du-b.derivative()
            "neg" -> -du
            "×" -> du*b+a*b.derivative()
            "/" -> when {
                b.fixed -> du/b
                a.fixed && b.op=="√" -> a*b.a.raised(num(-0.5)).derivative()
                b.op=="^" && b.b.op=="#" -> {
                    val top=du*b.a-a*b.b*b.a.derivative()
                    (top.exactPolynomial()?.asFormula() ?: top)/b.a.raised(b.b+num(1.0))
                }
                else -> (du*b-a*b.derivative())/b.raised(num(2.0))
            }
            "^" -> when {
                b.fixed -> {
                    val n=if(b.op=="neg" && b.a.op=="#") num(-b.a.number) else b
                    n*a.raised(n-num(1.0))*du
                }
                a.op=="e" -> this*b.derivative()
                a.fixed -> this*Expression("ln",a)*b.derivative()
                else -> this*(b.derivative()*Expression("ln",a)+b*du/a)
            }
            "√" -> num(0.5)*a.raised(num(-0.5))*du
            "|","‖" -> when {
                a.op=="^" && a.b.op=="#" && a.b.number%2==0.0 -> du
                else -> (a/this)*du
            }
            "ln","lnabs" -> du/a
            "arctan" -> (if(deg) num(180.0)/Expression("π") else num(1.0))*du/(num(1.0)+a.raised(num(2.0)))
            "log" -> (du/a)/Expression("ln",num(10.0))
            "sin" -> Expression("cos",a,deg=deg)*angle
            "cos" -> -Expression("sin",a,deg=deg)*angle
            "tan" -> angle/Expression("cos",a,deg=deg).raised(num(2.0))
            else -> error("Opération inconnue")
        }
    }

    internal fun boundaries(add:(Expression,Boolean)->Unit) {
        left?.boundaries(add)
        right?.boundaries(add)
        when(op) {
            "/" -> add(b,true)
            "ln","lnabs","log" -> add(a,true)
            "√","|","‖" -> add(a,false)
            "tan" -> add(Expression("cos",a,deg=deg),true)
            "^" -> if(b.fixed) {
                val n=b.at(0.0)
                if(n<0 || n%1.0!=0.0) add(a,n<0)
            } else add(a,false)
        }
    }
    internal fun pretty(min:Int=0):String {
        val precedence=when(op) {
            "+","−" -> 1
            "×","/" -> 2
            "neg" -> 3
            "^" -> 4
            "#" -> if(number<0) 3 else 5
            else -> 5
        }
        val s=when(op) {
            "#" -> if(number.isFinite()) BigDecimal.valueOf(number).stripTrailingZeros().toPlainString()
                .replace('.',',').replace('-','−') else "?"
            "x","e","π" -> op
            "neg" -> "−"+a.pretty(4)
            "+","−" -> a.pretty(1)+" "+op+" "+b.pretty(2)
            "×" -> {
                val join=if(a.op=="#" && (b.op=="x" || b.op=="^" && b.a.op=="x")) "" else "·"
                a.pretty(2)+join+b.pretty(if(b.op=="neg") 4 else 3)
            }
            "/" -> if(a.op=="/") a.a.pretty(2)+"/("+a.b.pretty(3)+"·"+b.pretty(3)+")"
                else a.pretty(2)+"/"+b.pretty(3)
            "^" -> {
                val exponent=if(b.op=="#" && b.number%1.0==0.0 && b.number in 0.0..99.0)
                    b.number.toInt().toString().map { superscripts[it-'0'] }.joinToString("")
                else "^"+b.pretty(5)
                a.pretty(5)+exponent
            }
            "log" -> "log₁₀("+a.pretty()+")"
            "lnabs" -> "ln|"+a.pretty()+"|"
            "|","‖" -> op+a.pretty()+op
            else -> "$op("+a.pretty()+")"
        }
        return if(precedence<min) "($s)" else s
    }
}

data class Bound(val x:Double,val value:Double,val slope:Double,
                 val fromLeft:Double?=null,val fromRight:Double?=null) {
    val excluded get()=x.isFinite() && !value.isFinite()
}
data class Variation(val formula:String,val bounds:List<Bound>,val signs:List<Int?>,val limits:Boolean=false) {
    val global get()=bounds.first().x.isInfinite()
    val uncertain get()=bounds.any { it.fromLeft?.isNaN()==true || it.fromRight?.isNaN()==true }
}

private data class Cut(val x:Double, val hole:Boolean=false, val edges:Set<Expression> = emptySet(), val zero:Boolean=false)

// Refine crossings by bisection. A second pass looks for tangential zeros,
// e.g. the derivative of x³ or the denominator of 1/(x−a)².
internal fun roots(f:Curve,l:Double,r:Double,emit:(Double)->Unit) {
    val n=1024
    val dx=(r-l)/n
    fun x(i:Int)=if(i==n) r else l+i*dx
    val ys=DoubleArray(n+1) { f.at(x(it)) }
    if(ys.all { it==0.0 || !it.isFinite() }) return
    for(i in 0..n) {
        val v=ys[i]
        if(!v.isFinite()) continue
        if(v==0.0) {
            if(i==0 || i==n || ys[i-1]!=0.0 || ys[i+1]!=0.0) emit(x(i))
            continue
        }
        if(i==0) continue
        val prev=ys[i-1]
        if(prev.isFinite() && prev*v<0.0) {
            var a=x(i-1); var b=x(i)
            if(a<0.0 && b>0.0 && f.at(0.0)==0.0) {
                emit(0.0)
                continue
            }
            var best=if(abs(v)<abs(prev)) b else a
            repeat(52) {
                val m=(a+b)*0.5
                val y=f.at(m)
                if(abs(y)<abs(f.at(best))) best=m
                if((y>0)==(prev>0)) a=m else b=m
            }
            if(abs(f.at(best))<=max(abs(prev),abs(v))*1e-7) emit(best)
        }
        if(i==n || !prev.isFinite() || !ys[i+1].isFinite()) continue
        val next=ys[i+1]
        if(abs(v)<=abs(prev) && abs(v)<abs(next) && v*prev>0 && v*next>0) {
            var a=x(i-1); var b=x(i+1)
            repeat(65) {
                val p=a+(b-a)/3; val q=b-(b-a)/3
                if(abs(f.at(p))<abs(f.at(q))) b=q else a=p
            }
            val m=(a+b)/2
            if(abs(f.at(m))<min(abs(prev),abs(next))*1e-9) emit(m)
        }
    }
}

@JvmOverloads
fun variation(base:Expression,order:Int,l:Double,r:Double,limits:Boolean=false):Variation {
    require(order in 0..2 && l<r && l.isFinite() && r.isFinite())
    val functions=mutableListOf(base)
    repeat(order+1) {
        val d=functions.last().derivative()
        require(d.weight<=2500) { "Formule trop complexe pour ce tableau" }
        functions.add(d)
    }
    val g=functions[order]
    // Keep the readable symbolic formula, but evaluate the factored form when possible.
    if(limits && functions[1].exactPolynomial()==null)
        for(i in 1..order+1) base.radicalDerivative(i)?.let { functions[i]=it }
    val derivative=functions.last()
    val evaluated=functions[order]
    val constraints=mutableListOf<Pair<Expression,Boolean>>()
    base.boundaries { test, excluded -> constraints.add(test to excluded) }
    val zeros=if(limits) (constraints.map { it.first }+derivative).map { it.allZeros() } else emptyList()
    val global=limits && zeros.all { it!=null }
    val low=if(global) Double.NEGATIVE_INFINITY else l
    val high=if(global) Double.POSITIVE_INFINITY else r
    val cuts=mutableListOf(Cut(low),Cut(high))
    fun add(cut:Cut) {
        require(cuts.size<180) { "Trop de variations. Zoome sur une portion de la courbe." }
        cuts.add(cut)
    }
    fun collect(index:Int,test:Expression,emit:(Double)->Unit) {
        if(global) zeros[index]!!.forEach(emit) else roots(test,l,r,emit)
    }
    constraints.forEachIndexed { index,(test,excluded) ->
        collect(index,test) { x -> add(Cut(x,hole=excluded,edges=if(excluded) emptySet() else setOf(test))) }
    }
    collect(constraints.size,derivative) { add(Cut(it,zero=true)) }
    val distinct=mutableListOf<Cut>()
    val eps=if(global) 1e-10 else (r-l)*1e-9
    for(c in cuts.sortedBy { it.x }) {
        val prev=distinct.lastOrNull()
        if(prev==null || abs(prev.x-c.x)>eps) distinct.add(c)
        else {
            val x=when {
                prev.x==low || prev.hole || prev.edges.isNotEmpty() -> prev.x
                else -> c.x
            }
            distinct[distinct.lastIndex]=Cut(x,prev.hole||c.hole,prev.edges+c.edges,prev.zero||c.zero)
        }
    }
    // Preserve the original domain even if symbolic simplification removed a divisor.
    fun value(x:Double,k:Int,edges:Set<Expression>?=null):Double {
        for(i in 0..k) {
            val y=functions[i].evaluate(x,edges)
            if(!y.isFinite()) return Double.NaN
            if(i==k) return y
        }
        return Double.NaN
    }
    val bounds=distinct.mapNotNull { c ->
        val v=if(c.hole || !c.x.isFinite()) Double.NaN else value(c.x,order,c.edges)
        if(c.zero && c.edges.isEmpty() && !c.hole && !v.isFinite() && c.x!=low && c.x!=high)
            return@mapNotNull null
        val slope=if(v.isFinite()) value(c.x,order+1,c.edges) else Double.NaN
        Bound(c.x,v,if(c.zero && slope.isFinite()) 0.0 else slope)
    }
    val signs=bounds.zipWithNext { a,b ->
        val states=(1..7).map { j ->
            val x=when {
                a.x.isInfinite() && b.x.isInfinite() -> j-4.0
                a.x.isInfinite() -> b.x-j*max(0.5,abs(b.x)*1e-6)
                b.x.isInfinite() -> a.x+j*max(0.5,abs(a.x)*1e-6)
                else -> a.x+(b.x-a.x)*j/8
            }
            val v=value(x,order+1)
            if(v.isFinite()) v.sign.toInt() else null
        }.distinct()
        require(states.size==1) { "Variation incertaine. Zoome sur cette partie du graphe." }
        states.first()
    }
    require(bounds.size<=80) { "Trop de variations. Zoome sur une portion de la courbe." }
    if(!limits) return Variation(g.pretty(),bounds,signs)
    val annotated=bounds.mapIndexed { i,b ->
        if(b.value.isFinite()) b else {
            val left=if(signs.getOrNull(i-1)!=null)
                evaluated.oneSided(b.x,-1,b.x-bounds[i-1].x) else null
            val right=if(signs.getOrNull(i)!=null)
                evaluated.oneSided(b.x,1,bounds[i+1].x-b.x) else null
            b.copy(fromLeft=left,fromRight=right)
        }
    }
    return Variation(g.pretty(),annotated,signs,true)
}
