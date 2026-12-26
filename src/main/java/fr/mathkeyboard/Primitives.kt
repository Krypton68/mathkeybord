package fr.mathkeyboard

import kotlin.math.*

// The same rule supplies both the displayed F(x) and its numerical evaluation.
// Constants of integration cancel in F(b)−F(a).
internal class Antiderivative(val formula:String,val rule:String,val coefficients:Coefficients?=null,
                             val at:(Double)->Double) {
    fun scaled(k:Double,display:String=fmt(k)):Antiderivative {
        if(k==1.0 && display=="1") return this
        val s=if(display=="−1") "−($formula)" else "($display)·($formula)"
        return Antiderivative(s,"Sortir la constante $display.\n$rule") { k*at(it) }
    }
}

private fun factorText(k:Double,body:String):String {
    val r=exactNumber(abs(k))
    val sign=if(k<0) "−" else ""
    if(r=="1") return sign+body
    if(r.startsWith("1/")) return sign+body+"/"+r.substringAfter('/')
    return sign+r.removePrefix("≈ ")+"·"+body
}
private fun powerText(v:Double):String=if(v%1==0.0 && v in 2.0..99.0) exponent(v.toInt()) else "^("+fmt(v)+")"
private fun Expression.wrap():String=if(op in listOf("x","#","π","e")) pretty() else "("+pretty()+")"

// Return k if numerator = k·d(inner)/dx, for a polynomial substitution.
private fun substitution(numerator:Expression,inner:Expression):Double? {
    val p=numerator.polynomial() ?: return null
    val q=inner.polynomial() ?: return null
    if(q.size!=p.size+1 || q.last()==0.0) return null
    val k=p.last()/(q.lastIndex*q.last())
    if(!k.isFinite() || k==0.0) return null
    if(p.indices.any { i->abs(p[i]-k*(i+1)*q[i+1])>1e-12*max(abs(p[i]),abs(k*(i+1)*q[i+1])) }) return null
    return k
}
private fun powerPrimitive(inner:Expression,n:Double,k:Double):Antiderivative {
    val u=inner.pretty()
    if(n== -1.0) return Antiderivative(factorText(k,"ln|$u|"),"Utiliser (ln|u|)′ = u′/u sur chaque intervalle où u ≠ 0.") {
        k*ln(abs(inner.at(it)))
    }
    val m=n+1
    val basis=when(m) { 0.5 -> "√($u)";1.0 -> inner.wrap();else -> inner.wrap()+powerText(m) }
    return Antiderivative(factorText(k/m,basis),"Poser u = $u. Augmenter l’exposant de 1 et diviser par ${fmt(m)}.") {
        k/m*inner.at(it).pow(m)
    }
}
private fun composed(outer:Expression,numerator:Expression):Antiderivative? {
    val a=outer.left ?: return null
    val b=outer.right
    val exponential=outer.op=="^" && a.fixed && !b!!.fixed
    val inner=if(exponential) b!! else a
    val k=substitution(numerator,inner) ?: return null
    val u=inner.pretty()
    val why="Poser u = $u et tenir compte de sa dérivée."
    if(exponential) {
        val base=a.at(0.0)
        if(base<=0 || base==1.0) return null
        val formula=if(a.op=="e") outer.pretty() else "${outer.pretty()}/ln(${a.pretty()})"
        return Antiderivative(factorText(k,formula),why) { k*outer.at(it)/ln(base) }
    }
    if(outer.op=="^" && b!!.fixed) return powerPrimitive(a,b.at(0.0),k)
    if(outer.op=="√") return powerPrimitive(a,0.5,k)
    if(outer.op=="ln" || outer.op=="log") {
        val log10=outer.op=="log"
        val formula="${a.wrap()}·ln($u) − ${a.wrap()}"
        val basic=if(log10) "($formula)/ln(10)" else if(k==1.0) formula else "($formula)"
        return Antiderivative(factorText(k,basic),"Intégration par parties. Une primitive de ln(u) en u est u·ln(u) − u."+
            if(log10) "\nlog₁₀(u) = ln(u)/ln(10)." else "") {
            val t=a.at(it)
            k*(t*ln(t)-t)/(if(log10) ln(10.0) else 1.0)
        }
    }
    val scale=if(outer.deg) PI/180 else 1.0
    val coeff=if(outer.deg) "(180/π)·" else ""
    val angle=if(outer.deg) "\nEn degrés, multiplier la primitive par 180/π." else "\nAngles en radians."
    return when(outer.op) {
        "sin" -> Antiderivative(factorText(-k,coeff+"cos($u)"),why+angle) { -k*cos(a.at(it)*scale)/scale }
        "cos" -> Antiderivative(factorText(k,coeff+"sin($u)"),why+angle) { k*sin(a.at(it)*scale)/scale }
        "tan" -> Antiderivative(factorText(-k,coeff+"ln|cos($u)|"),why+angle) { -k*ln(abs(cos(a.at(it)*scale)))/scale }
        else -> null
    }
}
internal fun antiderivative(f:Expression,deg:Boolean=false):Antiderivative? {
    f.exactPolynomial()?.let { p->
        val q=p.integrated()
        return Antiderivative(q.notation(),"Intégrer chaque terme. Pour xⁿ, on obtient xⁿ⁺¹/(n+1).",q) { x ->
            q.foldRight(0.0) { a,v -> v*x+a.n.toDouble()/a.d.toDouble() }
        }
    }
    if(f.fixed) {
        val k=f.at(0.0)
        if(!k.isFinite()) return null
        return Antiderivative("("+f.pretty()+")·x","La primitive d’une constante k est k·x.") { k*it }
    }
    val a=f.left ?: return null
    val b=f.right
    when(f.op) {
        "+","−" -> {
            val l=antiderivative(a,deg) ?: return null
            val r=antiderivative(b!!,deg) ?: return null
            return Antiderivative("(${l.formula}) ${f.op} (${r.formula})","Intégrer terme par terme.\n${l.rule}\n${r.rule}") {
                l.at(it)+(if(f.op=="+") 1 else -1)*r.at(it)
            }
        }
        "neg" -> return antiderivative(a,deg)?.scaled(-1.0)
        "×" -> {
            if(a.fixed) return antiderivative(b!!,deg)?.scaled(a.at(0.0),a.pretty())
            if(b!!.fixed) return antiderivative(a,deg)?.scaled(b.at(0.0),b.pretty())
            return composed(b,a) ?: composed(a,b)
        }
        "/" -> {
            if(b!!.fixed) {
                val k=b.at(0.0)
                if(k==0.0 || !k.isFinite()) return null
                return antiderivative(a,deg)?.scaled(1/k,"1/("+b.pretty()+")")
            }
            val inner=if(b.op=="√" || b.op=="^" && b.right!!.fixed) b.left!! else b
            val n=when { b.op=="√"-> -0.5; inner!==b -> -b.right!!.at(0.0); else -> -1.0 }
            substitution(a,inner)?.let { return powerPrimitive(inner,n,it) }
            if(a.fixed && b.polynomial()?.contentEquals(doubleArrayOf(1.0,0.0,1.0))==true) {
                return Antiderivative((if(deg) "(π/180)·" else "")+"arctan(x)","En radians, (arctan x)′ = 1/(1+x²).") { atan(it) }.scaled(a.at(0.0),a.pretty())
            }
        }
    }
    return composed(f,num(1.0))
}
internal fun primitive(f:Expression)=antiderivative(f)?.formula ?: error("Pas de forme simplifiée disponible. Utilise Intégrale avec deux bornes.")
internal fun boundNumber(s:String,deg:Boolean):Double {
    val f=parseFun(s,deg)
    require(f.fixed && f.at(0.0).isFinite()) { "Choisis une borne numérique, par exemple π/2." }
    return f.at(0.0)
}
internal fun primitiveAnswer(f:Expression,deg:Boolean=false):Answer {
    val p=antiderivative(f,deg) ?: error("Primitive non reconnue. Utilise Intégrale avec deux bornes.")
    val formula="F(x) = ${p.formula} + C"
    return Answer(formula,p.rule+"\nF′(x) = "+f.pretty()+" sur chaque intervalle de définition.",antiderivative=p.formula)
}

internal fun integralAnswer(f:Expression,area:Area,graph:Boolean=false,deg:Boolean=false,variable:String="x"):Answer {
    val (a,b,value,surface)=area
    val p=antiderivative(f,deg)
    val left=p?.at?.invoke(a) ?: Double.NaN
    val right=p?.at?.invoke(b) ?: Double.NaN
    val ok=left.isFinite() && right.isFinite() && abs((right-left)-value)<=1e-5*max(1.0,surface)
    val q=if(ok) p?.coefficients else null
    val exact=if(q==null) null else runCatching { q.evalAt(Ratio.decimal(b))-q.evalAt(Ratio.decimal(a)) }.getOrNull()?.takeIf { it.toString().length<=24 }
    val dummy=if(variable=="t") 'u' else 't'
    val formula=if(ok) p!!.formula else "∫[${fmt(a)}, x] ${f.pretty().replace('x',dummy)} d$dummy"
    val result=when {
        exact==null -> "≈ "+fmt(value)
        exact.d==java.math.BigInteger.ONE -> "= $exact"
        else -> "= $exact ≈ "+fmt(value)
    }
    val steps=buildString {
        if(ok) {
            append(p!!.rule)
            append("\nPrendre C = 0, car la constante s’annule.\n")
            append("F(${fmt(b)}) ≈ ${fmt(right)}\nF(${fmt(a)}) ≈ ${fmt(left)}\n")
        } else append("Forme simplifiée non déterminée. La primitive est définie par une intégrale à borne variable.\n")
        append("I = F(${fmt(b)}) − F(${fmt(a)}) $result\n")
        append("Aire géométrique ≈ ${fmt(surface)} en intégrant |f(x)| par la méthode de Simpson.")
        if(graph) append("\nFerme les outils pour retrouver la zone coloriée.")
    }
    val body="F(x) = $formula + C\nI = F(${fmt(b)}) − F(${fmt(a)})\nI $result\nAire ≈ ${fmt(surface)}"
    return Answer(body,steps,antiderivative=formula,notice=if(ok) null else "Primitive définie par une intégrale · calcul numérique").inVariable(variable)
}
