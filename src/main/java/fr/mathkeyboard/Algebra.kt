package fr.mathkeyboard

import kotlin.math.*
import java.math.*

internal fun fmt(x:Double):String=when {
    x.isNaN() -> "ND"
    x==Double.POSITIVE_INFINITY -> "+∞"
    x==Double.NEGATIVE_INFINITY -> "−∞"
    x==0.0 -> "0"
    else -> BigDecimal.valueOf(x).round(MathContext(9)).stripTrailingZeros().let {
        if(abs(x) in 0.00001..1e10) it.toPlainString() else it.toString()
    }.replace('.',',').replace('-','−')
}
internal fun readNumber(s:String):Double=s.trim().replace(',','.').replace('−','-').toDoubleOrNull()
    ?.takeIf { it.isFinite() } ?: error("Nombre attendu, par exemple 2,5")
internal fun numbers(s:String)=s.trim().split(Regex("[;\\s]+")).map(::readNumber)
internal fun parseFun(s:String,degree:Boolean=false)=graphCurve(graphFormula(s),degree)
internal data class Answer(val text:String,val steps:String="",val exact:String?=null,
                           val antiderivative:String?=null,val notice:String?=null,val variable:String="x",
                           val decimalSign:String="≈") {
    fun inVariable(symbol:String)=if(symbol==variable) this else copy(
        text=text.inVariable(symbol),steps=steps.inVariable(symbol),exact=exact?.inVariable(symbol),
        antiderivative=antiderivative?.inVariable(symbol),notice=notice?.inVariable(symbol),variable=symbol)
}
internal fun exponent(n:Int)=n.toString().map { superscripts[it-'0'] }.joinToString("")

// Exact ratios for decimal input, arithmetic and balancing coefficients.
internal class Ratio private constructor(val n:BigInteger,val d:BigInteger) {
    companion object {
        fun of(a:BigInteger,b:BigInteger=BigInteger.ONE):Ratio {
            require(b.signum()!=0 && max(a.bitLength(),b.bitLength())<4096)
            val g=a.gcd(b)*BigInteger.valueOf(b.signum().toLong())
            return Ratio(a/g,b/g)
        }
        fun int(i:Int)=of(BigInteger.valueOf(i.toLong()))
        fun decimal(v:Double)=decimal(BigDecimal.valueOf(v))
        fun decimal(a:BigDecimal):Ratio {
            return of(a.unscaledValue()*BigInteger.TEN.pow(max(0,-a.scale())),BigInteger.TEN.pow(max(0,a.scale())))
        }
    }
    operator fun plus(b:Ratio)=of(n*b.d+d*b.n,d*b.d)
    operator fun minus(b:Ratio)=of(n*b.d-d*b.n,d*b.d)
    operator fun times(b:Ratio)=of(n*b.n,d*b.d)
    operator fun div(b:Ratio)=of(n*b.d,d*b.n)
    operator fun unaryMinus()=of(-n,d)
    fun power(k:Int):Ratio {
        require(abs(k.toLong())<=64 && max(n.bitLength(),d.bitLength())*abs(k)<4096)
        return if(k<0) of(d.pow(-k),n.pow(-k)) else of(n.pow(k),d.pow(k))
    }
    override fun toString()=(if(d==BigInteger.ONE) "$n" else "$n/$d").replace('-','−')
}
internal fun exactNumber(x:Double):String {
    if(!x.isFinite()) return fmt(x)
    for(q in 1..500) {
        val p=round(x*q)
        if(abs(p-x*q)<1e-10 && (p!=0.0 || x==0.0)) return fmt(p)+if(q==1) "" else "/$q"
    }
    return "≈ "+fmt(x)
}
internal fun Expression.latex():String {
    fun group(e:Expression)=if(e.op in listOf("+","−","neg")) "\\left("+e.latex()+"\\right)" else e.latex()
    val a=left
    val b=right
    return when(op) {
        "#","e","x" -> pretty().replace('−','-').replace(',','.')
        "π" -> "\\pi "
        "α","β","γ","δ","ε","ζ","η","θ","ι","κ","λ","μ","ν","ξ","ρ","σ","τ","υ","φ","χ","ψ","ω" ->
            "\\"+listOf("alpha","beta","gamma","delta","epsilon","zeta","eta","theta","iota","kappa","lambda","mu","nu","xi","rho","sigma","tau","upsilon","phi","chi","psi","omega")["αβγδεζηθικλμνξρστυφχψω".indexOf(op)]+" "
        "+" -> a!!.latex()+"+"+b!!.latex()
        "−" -> a!!.latex()+"-"+group(b!!)
        "neg" -> "-"+group(a!!)
        "×" -> group(a!!)+"\\cdot "+group(b!!)
        "/" -> "\\frac{"+a!!.latex()+"}{"+b!!.latex()+"}"
        "^" -> (if(a!!.left==null) a.latex() else "\\left("+a.latex()+"\\right)")+"^{"+b!!.latex()+"}"
        "√" -> "\\sqrt{"+a!!.latex()+"}"
        "|" -> "\\left|"+a!!.latex()+"\\right|"
        "‖" -> "\\left\\Vert "+a!!.latex()+"\\right\\Vert "
        else -> if(a==null) op else "\\"+op+"\\left("+a.latex()+"\\right)"
    }
}
private fun relation(raw:String):Pair<Char,List<String>> {
    val s=raw.filterNot { it.isWhitespace() }
        .replace(">=","≥").replace("<=","≤").replace("!=","≠")
    val operators=s.filter { it in "=≠<>≤≥" }
    require(operators.length<=1) { "Utilise un seul signe de comparaison." }
    val op=operators.singleOrNull() ?: '='
    return op to s.split(op)
}

internal fun toLatex(s:String):String {
    val (op,parts)=relation(s)
    val separator=when(op) {
        '≤' -> "\\le "
        '≥' -> "\\ge "
        '≠' -> "\\neq "
        else -> op.toString()
    }
    return parts.joinToString(separator) { part ->
        if(part=="f(x)" || part=="f(t)") part else Calculator(normalizeFractions(part),false,true).parse(true).latex()
    }
}
internal fun polynomialText(p:Poly):String=buildString {
    for(i in p.indices.reversed()) {
        val c=p[i]
        if(c==0.0) continue
        if(isNotEmpty()) append(if(c<0) " − " else " + ") else if(c<0) append("−")
        if(i==0 || abs(c)!=1.0) append(fmt(abs(c)))
        if(i>0) append("x")
        if(i>1) append(exponent(i))
    }
}.ifBlank { "0" }

private fun Poly.coeff(i:Int)=getOrNull(i) ?: 0.0
internal fun solveEquation(raw:String)=polynomialSolution(raw).inVariable(graphVariable(raw))
private fun polynomialSolution(raw:String):Answer {
    val (op,parts)=relation(raw)
    val p=parseFun("("+parts[0]+")-("+(parts.getOrNull(1)?:"0")+")").polynomial()
        ?: error("Équations et inéquations polynomiales en x uniquement.")
    val r=p.realRoots() ?: error("Coefficients trop grands.")
    val c=p[0]; val b=p.coeff(1); val a=p.coeff(2)
    val steps=mutableListOf("Regrouper à gauche",polynomialText(p)+" $op 0")
    var exact:String?=null
    if(p.size==3) {
        val delta=b*b-4*a*c
        steps.add("Δ = b² − 4ac = ${fmt(delta)}")
        if(delta>=0) {
            steps.add("x = (−b ± √Δ)/(2a)")
            if(r.any { exactNumber(it).startsWith("≈") }) exact="x = (${fmt(-b)} ± √(${fmt(delta)})) / (${fmt(2*a)})"
        } else steps.add("Δ < 0, aucune racine réelle.")
    } else if(p.size==2) steps.add("Diviser par ${fmt(b)}. La racine vaut ${fmt(-c)} / ${fmt(b)}.")
    else if(p.size>3) steps.add("Isoler les zéros entre les racines successives de la dérivée, puis utiliser la dichotomie.")
    if(op=='≠') {
        steps.add("Exclure les valeurs qui annulent le polynôme.")
        val text=when {
            p.size==1 && c==0.0 -> "S = ∅"
            r.isEmpty() -> "S = ℝ"
            else -> "S = ℝ ∖ {"+r.joinToString(" ; ") { fmt(it) }+"}"
        }
        return Answer(text,steps.joinToString("\n"))
    }
    if(op=='=') {
        val text=when {
            p.size==1 && c==0.0 -> "Tous les réels"
            r.isEmpty() -> "Aucune solution réelle"
            else -> "x = "+r.joinToString("  ou  ") { fmt(it) }
        }
        if(r.isNotEmpty() && exact==null && r.all { !exactNumber(it).startsWith("≈") }) exact="x = "+r.joinToString("  ou  ") { exactNumber(it) }
        return Answer(text,steps.joinToString("\n"),exact)
    }
    val inclusive=op in "≤≥"
    val cuts=listOf(Double.NEGATIVE_INFINITY)+r+Double.POSITIVE_INFINITY
    val pieces=mutableListOf<String>()
    val kept=cuts.zipWithNext { l,h ->
        val x=when { r.isEmpty()->0.0; !l.isFinite()->h-1; !h.isFinite()->l+1; else->(l+h)/2 }
        val y=p.eval(x)
        steps.add("Pour x = ${fmt(x)}, le polynôme vaut ${fmt(y)}.")
        if(op in "≥>") y>0 || inclusive && y==0.0 else y<0 || inclusive && y==0.0
    }
    for(i in kept.indices) {
        if(kept[i]) {
            val l=cuts[i]; val h=cuts[i+1]
            pieces.add((if(inclusive && l.isFinite()) "[" else "]")+fmt(l)+" ; "+fmt(h)+(if(inclusive && h.isFinite()) "]" else "["))
        } else if(i>0 && inclusive && !kept[i-1]) pieces.add("{"+fmt(cuts[i])+"}")
    }
    return Answer("S = "+pieces.joinToString(" ∪ ").ifEmpty { "∅" },steps.joinToString("\n"))
}

internal fun transform(raw:String,factor:Boolean)=polynomialTransform(raw,factor).inVariable(graphVariable(raw))
private fun polynomialTransform(raw:String,factor:Boolean):Answer {
    val formula=graphFormula(raw).removePrefix("p(x)=").removePrefix("p(t)=")
    val sides=formula.split('=')
    require(sides.size<=2 && sides[0].isNotEmpty()) { "Entre un polynôme en x, par exemple x²−5x+6." }
    val f=if(sides.size==1 || sides[1].isEmpty()) graphCurve(sides[0],false) else
        Expression("−",graphCurve(sides[0],false),graphCurve(sides[1],false))
    var p=f.polynomial() ?: error("Polynôme en x attendu, de degré 16 au maximum.")
    val expanded=polynomialText(p)
    if(!factor) return Answer(expanded,"Distribuer les produits et regrouper les coefficients de même degré.\n"+
        p.indices.reversed().joinToString("\n") { "Degré $it   →   ${fmt(p[it])}" })
    val equation=sides.size==2 && sides[1].isNotEmpty()
    if(p.size<=3) {
        val answer=factorQuadratic(f,p)
        return if(equation) answer.copy(text=answer.text+" = 0",steps="Tout ramener à gauche.\n"+answer.steps) else answer
    }
    val factors=mutableListOf<String>()
    val steps=mutableListOf(expanded)
    while(p.size>1) {
        val root=p.realRoots()?.firstOrNull() ?: break
        val term=if(root==0.0) "x" else "(x "+(if(root>0) "−" else "+")+" "+fmt(abs(root))+")"
        factors.add(term)
        val q=DoubleArray(p.lastIndex)
        for(i in q.indices.reversed()) q[i]=p[i+1]+root*q.coeff(i+1)
        p=q
        steps.add("Racine ${fmt(root)}   →   $term × (${polynomialText(p)})")
    }
    if(factors.isEmpty()) return Answer(expanded,"Aucun facteur linéaire réel détecté.")
    if(p.size>1) factors.add("(${polynomialText(p)})") else if(p[0]!=1.0) factors.add(0,fmt(p[0]))
    val text=factors.groupingBy { it }.eachCount().entries.joinToString(" · ") { (term,n) ->
        if(n==1) term else term+exponent(n)
    }
    return Answer(text+if(equation) " = 0" else "",steps.joinToString("\n"))
}

private data class Complex(val re:Double,val im:Double=0.0) {
    operator fun times(z:Complex)=Complex(re*z.re-im*z.im,re*z.im+im*z.re)
    operator fun div(z:Complex):Complex {
        val d=z.re*z.re+z.im*z.im
        require(d!=0.0) { "Division par zéro." }
        val p=this*Complex(z.re,-z.im)
        return Complex(p.re/d,p.im/d)
    }
}
private fun Expression.imaginary():Complex {
    if(op=="x") return Complex(0.0,1.0)
    if(fixed && at(0.0).isFinite()) return Complex(at(0.0))
    val a=left!!.imaginary()
    if(op=="neg") return Complex(-a.re,-a.im)
    val b=right?.imaginary() ?: error("Utilise les quatre opérations ou une puissance entière.")
    return when(op) {
        "+"->Complex(a.re+b.re,a.im+b.im)
        "−"->Complex(a.re-b.re,a.im-b.im)
        "×"->a*b; "/"->a/b
        "^"->{
            require(b.im==0.0 && b.re%1==0.0 && abs(b.re)<=64)
            var z=Complex(1.0)
            repeat(abs(b.re.toInt())) { z*=a }
            if(b.re<0) Complex(1.0)/z else z
        }
        else->error("Opération complexe non prise en charge.")
    }
}
internal fun complex(raw:String):Answer {
    require('x' !in raw.lowercase() && graphVariable(raw)=="x")
    val z=parseFun(raw.replace('i','x')).imaginary()
    require(z.re.isFinite() && z.im.isFinite())
    val v=fmt(z.re)+(if(z.im<0) " − " else " + ")+fmt(abs(z.im))+"i"
    return Answer(v,"Utiliser i² = −1 et multiplier un quotient par le conjugué du dénominateur.\nRe = ${fmt(z.re)}    Im = ${fmt(z.im)}\n|z| = ${fmt(hypot(z.re,z.im))}"+if(z.re==0.0 && z.im==0.0) "" else "\narg z ≈ ${fmt(atan2(z.im,z.re))} rad")
}

internal fun linearSystem(line1:String,line2:String):Answer {
    fun row(s:String):List<Double> {
        val parts=s.replace(" ","").replace('-','−').split("=")
        require(parts.size==2)
        val out=DoubleArray(3)
        parts.forEachIndexed { index,side ->
            require(side.isNotEmpty())
            var at=0
            for(m in Regex("""([+−]?)(\d+(?:[.,]\d+)?)?([×*]?)([xy]?)""").findAll(side)) {
                if(m.value.isEmpty()) continue
                require(m.range.first==at && (at==0 || m.groupValues[1]!=""))
                val (_,sign,n,op,letter)=m.groupValues
                require((n!="" || letter!="") && (op=="" || n!="" && letter!=""))
                at+=m.value.length
                val i=when(letter) { "x"->0; "y"->1; else->2 }
                out[i]+=(if(index==0) 1 else -1)*(if(sign=="−") -1 else 1)*readNumber(n.ifEmpty { "1" })
            }
            require(at==side.length)
        }
        return listOf(out[0],out[1],-out[2])
    }
    val (a,b,c)=row(line1); val (d,e,f)=row(line2)
    val det=a*e-b*d
    val dx=c*e-b*f; val dy=a*f-c*d
    if(det==0.0) return Answer(if(dx!=0.0 || dy!=0.0 || a==0.0 && b==0.0 && c!=0.0 || d==0.0 && e==0.0 && f!=0.0) "Aucune solution" else "Une infinité de solutions","Les coefficients des inconnues sont liés. Le déterminant vaut 0.")
    return Answer("x = ${fmt(dx/det)}    y = ${fmt(dy/det)}","Règle de Cramer\nD = ${fmt(a)} × ${fmt(e)} − ${fmt(b)} × ${fmt(d)} = ${fmt(det)}\nx = ${fmt(dx)} / ${fmt(det)}\ny = ${fmt(dy)} / ${fmt(det)}")
}
internal fun matrix(raw:String,operation:String,rawB:String=""):Answer {
    fun read(s:String):List<List<Double>> {
        val m=s.replace("[","").replace("]","").split(';','\n').map(::numbers)
        require(m.size<=8 && m[0].size<=8 && m.all { it.size==m[0].size }) { "Maximum 8 × 8, avec des lignes de même longueur." }
        return m
    }
    fun display(m:List<List<Double>>)=m.joinToString("\n") { r->r.joinToString("    ","[ "," ]",transform=::fmt) }
    val a=read(raw)
    val n=a.size
    if(operation=="A × B") {
        val b=read(rawB)
        require(a[0].size==b.size) { "Le nombre de colonnes de A doit correspondre aux lignes de B." }
        val result=a.map { line -> b[0].indices.map { j-> line.indices.sumOf { k -> line[k]*b[k][j] } } }
        return Answer(display(result),"Produit ligne par colonne.\nPremier coefficient = "+b.indices.joinToString(" + ") { "${fmt(a[0][it])}×${fmt(b[it][0])}" })
    }
    require(a[0].size==n) { "A doit être carrée." }
    val m=Array(n) { i-> DoubleArray(n*2) { j-> if(j<n) a[i][j] else if(i==j-n) 1.0 else 0.0 } }
    var det=1.0
    val steps=mutableListOf("Réduction de Gauss-Jordan sur [ A | I ].")
    for(j in 0 until n) {
        val k=(j until n).maxBy { abs(m[it][j]) }
        if(k!=j) { val row=m[j];m[j]=m[k];m[k]=row;det= -det; steps.add("L${k+1} ↔ L${j+1}") }
        val p=m[j][j]
        if(p==0.0) return Answer(if(operation=="Inverse") "Matrice non inversible" else "det A = 0","Pivot nul en colonne ${j+1}.")
        det*=p
        steps.add("Diviser L${j+1} par ${fmt(p)} puis annuler les autres termes de la colonne.")
        for(i in m[j].indices) m[j][i]/=p
        for(i in 0 until n) if(i!=j) {
            val scale=m[i][j]
            for(t in m[i].indices) m[i][t]-=scale*m[j][t]
        }
    }
    return Answer(if(operation=="Inverse") display(m.map { it.drop(n) }) else "det A = "+fmt(det),steps.joinToString("\n"))
}

