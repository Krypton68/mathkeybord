package fr.mathkeyboard

import kotlin.math.*

// Small polynomials, in ascending order of degree. If all the domain boundaries
// and stationary points can be isolated, the table can extend beyond the graph.
private const val MAX_DEGREE=16
internal typealias Poly=DoubleArray
private fun Poly.trim():Poly {
    val n=indexOfLast { it!=0.0 }.coerceAtLeast(0)
    return if(n==lastIndex) this else copyOf(n+1)
}
private fun Poly.timesPoly(other:Poly):Poly? {
    if(lastIndex+other.lastIndex>MAX_DEGREE) return null
    val p=DoubleArray(size+other.size-1)
    for(i in indices) for(j in other.indices) p[i+j]+=this[i]*other[j]
    return p.trim().takeIf { a -> a.all { it.isFinite() } }
}

internal fun Expression.polynomial():Poly? {
    if(fixed) return at(0.0).takeIf { it.isFinite() }?.let { doubleArrayOf(it) }
    if(op=="x") return doubleArrayOf(0.0,1.0)
    val a=left?.polynomial() ?: return null
    if(op=="neg") return DoubleArray(a.size) { -a[it] }
    val b=right?.polynomial() ?: return null
    return when(op) {
        "+","−" -> DoubleArray(max(a.size,b.size)) { i ->
            a.getOrNull(i).orZero() + (if(op=="+") 1 else -1)*b.getOrNull(i).orZero()
        }.trim()
        "×" -> a.timesPoly(b)
        "/" -> if(b.size==1 && b[0]!=0.0) DoubleArray(a.size) { a[it]/b[0] } else null
        "^" -> {
            if(b.size!=1 || b[0]%1!=0.0 || b[0] !in 0.0..MAX_DEGREE.toDouble()) return null
            var product=doubleArrayOf(1.0)
            repeat(b[0].toInt()) { product=product.timesPoly(a) ?: return null }
            product
        }
        else -> null
    }?.takeIf { p -> p.all { it.isFinite() } }
}
private fun Double?.orZero()=this ?: 0.0
internal fun Poly.eval(x:Double)=foldRight(0.0) { c,acc -> acc*x+c }
private fun Poly.derived()=if(size==1) doubleArrayOf(0.0) else DoubleArray(lastIndex) { (it+1)*this[it+1] }
private fun Poly.zeroAt(x:Double):Boolean {
    val scale=foldRight(0.0) { c,acc -> acc*abs(x)+abs(c) }
    return abs(eval(x))<=1e-12*scale
}

// For √Q and P/√Q, keep the derivatives factored as A·Q^n. This makes
// cancellations such as the leading powers in (x/√(x²+1))′ explicit.
internal fun Expression.radicalDerivative(order:Int):Expression? {
    val root=when {
        op=="√" -> this
        op=="/" && right?.op=="√" -> right
        else -> return null
    }
    val radicand=root.left!!
    val q=radicand.polynomial() ?: return null
    if(q.size<2) return null
    var p=if(op=="√") doubleArrayOf(1.0) else left!!.polynomial() ?: return null
    var n=if(op=="√") 0.5 else -0.5
    repeat(order) {
        val u=p.derived().timesPoly(q) ?: return null
        val v=p.timesPoly(q.derived()) ?: return null
        p=DoubleArray(max(u.size,v.size)) { i -> u.getOrNull(i).orZero()+n*v.getOrNull(i).orZero() }.trim()
        if(p.any { !it.isFinite() }) return null
        n--
    }
    val x=Expression("x")
    val coefficient=p.foldRightIndexed(num(0.0)) { i,c,acc ->
        if(i==p.lastIndex) num(c) else Expression("+",Expression("×",acc,x),num(c))
    }
    return Expression("×",coefficient,Expression("^",radicand,num(n)))
}

// Between consecutive zeros of the derivative a polynomial is monotone.
// Testing the separators themselves catches roots of even multiplicity.
internal fun Poly.realRoots():List<Double>? {
    if(size==1) return emptyList()
    if(size==2) return listOf(-this[0]/this[1]).takeIf { abs(it.first())<=1e9 }
    val radius=1+(0 until lastIndex).maxOf { abs(this[it]/last()) }
    if(!radius.isFinite() || radius>1e9) return null
    val separators=derived().realRoots() ?: return null
    val ends=listOf(-radius)+separators.filter { abs(it)<radius }+radius
    val result=mutableListOf<Double>()
    for(i in 0 until ends.lastIndex) {
        var a=ends[i]; var b=ends[i+1]
        if(zeroAt(a)) { result.add(a); continue }
        val s=eval(a).sign
        if(zeroAt(b) || s==eval(b).sign) continue
        if(a<0.0 && b>0.0 && this[0]==0.0) { result.add(0.0); continue }
        for(k in 0..95) {
            val m=a+(b-a)*0.5
            if(m==a || m==b) break
            if(eval(m).sign==s) a=m else b=m
        }
        result.add(if(abs(eval(a))<abs(eval(b))) a else b)
    }
    return result
}

// null means a bounded view is necessary, e.g. a periodic function.
internal fun Expression.allZeros():List<Double>? {
    polynomial()?.let { return it.realRoots() }
    val a=left ?: return null
    return when(op) {
        "neg","√","/","|","‖" -> a.allZeros()
        "×" -> {
            val l=a.allZeros() ?: return null
            val r=right!!.allZeros() ?: return null
            (l+r).distinct()
        }
        "^" -> when {
            a.fixed && a.at(0.0)>0.0 -> emptyList()
            right!!.fixed -> if(right.at(0.0)>0.0) a.allZeros() else emptyList()
            else -> null
        }
        "ln","log" -> Expression("−",a,num(1.0)).polynomial()?.realRoots()
        else -> null
    }
}

// Leading term c·h^power, h→0+. At infinity x=side/h, otherwise x=x0+side·h.
// This preserves the direction at poles and resolves 0/0 and ∞/∞ for quotients.
private data class Term(val c:Double,val power:Double) {
    fun limit()=when {
        power>0 -> 0.0
        power<0 -> c.sign*Double.POSITIVE_INFINITY
        else -> c
    }
}
private fun Expression.leading(x:Double,side:Int):Term? {
    val inf=x.isInfinite()
    polynomial()?.let { p ->
        if(inf) return Term(if(side<0 && p.lastIndex%2==1) -p.last() else p.last(),-p.lastIndex.toDouble())
        var q=p
        var n=0
        var coefficient=1.0
        while(q.size>1 && q.zeroAt(x)) {
            q=q.derived()
            n++
            coefficient*=side.toDouble()/n
        }
        return Term(q.eval(x)*coefficient,n.toDouble())
    }
    val a=left?.leading(x,side) ?: return null
    val b=right?.leading(x,side)
    val result=when(op) {
        "neg" -> Term(-a.c,a.power)
        "|","‖" -> Term(abs(a.c),a.power)
        "×","/" -> {
            if(b==null || op=="/" && b.c==0.0) return null
            if(a.c==0.0 || b.c==0.0) return Term(0.0,0.0)
            if(op=="×") Term(a.c*b.c,a.power+b.power)
            else Term(a.c/b.c,a.power-b.power)
        }
        "+","−" -> {
            if(b==null) return null
            val signed=if(op=="+") b else Term(-b.c,b.power)
            when {
                a.power<signed.power -> a
                a.power>signed.power -> signed
                else -> Term(a.c+signed.c,a.power)
            }
        }
        "^","√" -> {
            val n=if(op=="√") 0.5 else if(right!!.fixed) right.at(0.0) else return null
            Term(a.c.pow(n),a.power*n)
        }
        else -> return null
    }
    return result.takeIf { it.c.isFinite() && it.c!=0.0 && it.power.isFinite() }
}

private fun Expression.symbolicLimit(x:Double,side:Int):Double {
    leading(x,side)?.let { return it.limit() }
    val a=left ?: return Double.NaN
    val u=a.symbolicLimit(x,side)
    val v=right?.symbolicLimit(x,side) ?: Double.NaN
    return when(op) {
        "ln" -> ln(u)
        "lnabs" -> ln(abs(u))
        "|","‖" -> abs(u)
        "arctan" -> atan(u)*(if(deg) 180/PI else 1.0)
        "log" -> log10(u)
        "√" -> sqrt(u)
        "sin","cos","tan" -> {
            val angle=if(deg) u*PI/180 else u
            when(op) {
                "sin" -> sin(angle).let { if(abs(it)<1e-13) 0.0 else it }
                "cos" -> cos(angle).let { if(abs(it)<1e-13) 0.0 else it }
                else -> if(abs(cos(angle))>1e-10) tan(angle) else Double.NaN
            }
        }
        "neg" -> -u
        "+" -> u+v
        "−" -> u-v
        "×" -> u*v
        "/" -> if(v!=0.0) u/v else Double.NaN
        "^" -> if(u==1.0 && v.isInfinite() || u==0.0 && v<=0.0) Double.NaN else u.pow(v)
        else -> Double.NaN
    }
}

// Restrict numerical estimates to the adjacent interval. Do not equate a large
// value with infinity. Unresolved behaviour is shown explicitly as a question mark.
internal fun Expression.oneSided(x:Double,side:Int,span:Double):Double {
    val exact=symbolicLimit(x,if(x.isInfinite()) x.sign.toInt() else side)
    if(!exact.isNaN() || x.isInfinite()) return exact
    val step=min(span/4,max(1.0,abs(x))*0.001)
    if(step<=0.0) return Double.NaN
    val ys=DoubleArray(7) { i -> at(x+side*step/10.0.pow(i)) }
    if(ys.any { !it.isFinite() }) return Double.NaN
    if(ys.takeLast(4).all { abs(it-ys.last())<=1e-6*max(1.0,abs(ys.last())) })
        return if(abs(ys.last())<1e-8) 0.0 else ys.last()
    val ratios=(2..6).map { ys[it]/ys[it-1] }
    if(ratios.all { it>1.5 && abs(it/ratios.first()-1)<0.02 })
        return ys.last().sign*Double.POSITIVE_INFINITY
    return Double.NaN
}
