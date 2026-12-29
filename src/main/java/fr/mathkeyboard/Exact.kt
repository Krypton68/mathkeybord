package fr.mathkeyboard

import java.math.BigInteger
import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.*

// Rational coefficients in ascending order, for school algebra and calculus.
// Polynomial cancellations are used only on the original domain.
internal typealias Coefficients=List<Ratio>
private val zero=Ratio.int(0)
private val one=Ratio.int(1)

// Exact numeric calculations use a rational coefficient times 1, √2, √3,
// √6 or π. An unsupported combination stays approximate. Never try to infer
// an angle from a nearby floating point value.
private data class ExactTerm(val scale:Ratio, val root:Int=1, val pi:Boolean=false) {
    val rational get()=root==1 && !pi
    val isZero get()=scale.n.signum()==0
    fun signed(negative:Boolean)=if(negative) copy(scale=-scale) else this
    fun product(other:ExactTerm,divide:Boolean):ExactTerm? {
        if(divide) check(!other.isZero) { "Division par zéro." }
        if(isZero || other.isZero) return ExactTerm(zero)
        // Keep at most one factor of π. Division by π can cancel an existing π.
        if(other.pi && divide!=pi) return null
        if(pi && other.root!=1 || other.pi && root!=1) return null
        val common=BigInteger.valueOf(root.toLong()).gcd(BigInteger.valueOf(other.root.toLong())).toInt()
        val c=if(divide) scale/other.scale/Ratio.int(other.root/common) else scale*other.scale*Ratio.int(common)
        return ExactTerm(c,root/common*(other.root/common),pi!=other.pi)
    }
    fun power(k:Int):ExactTerm? {
        if(pi || k !in -64..64) return null
        if(isZero && k<0) error("Division par zéro.")
        return ExactTerm(scale.power(k)*Ratio.int(root).power(Math.floorDiv(k,2)),if(k%2==0) 1 else root)
    }
    fun squareRoot():ExactTerm? {
        if(!rational || scale.n.signum()<0) return null
        val n=scale.n*scale.d
        for(r in listOf(1,2,3,6)) {
            val base=BigInteger.valueOf(r.toLong())
            val m=integerRoot(n/base)
            if(m*m*base==n) return ExactTerm(Ratio.of(m,scale.d),r)
        }
        return null
    }
    fun text():String {
        if(isZero || rational) return scale.toString()
        val n=scale.n.abs()
        return (if(scale.n.signum()<0) "−" else "")+(if(n==BigInteger.ONE) "" else n.toString())+
            (if(pi) "π" else "√$root")+(if(scale.d==BigInteger.ONE) "" else "/${scale.d}")
    }
}

private val half=Ratio.of(BigInteger.ONE,BigInteger.valueOf(2))
private fun sine(degrees:Int):ExactTerm? {
    val n=degrees%360
    val a=n%180
    val value=when(min(a,180-a)) {
        0 -> ExactTerm(zero)
        30 -> ExactTerm(half)
        45 -> ExactTerm(half,2)
        60 -> ExactTerm(half,3)
        90 -> ExactTerm(one)
        else -> return null
    }
    return value.signed(n>=180)
}

private fun ExactTerm.degrees(deg:Boolean):Ratio?=when {
    isZero -> zero
    deg && rational -> scale
    !deg && pi -> scale*Ratio.int(180)
    else -> null
}

private fun Expression.term():ExactTerm? {
    if(op=="#") return ExactTerm(literal?.let { Ratio.decimal(BigDecimal(it)) } ?: Ratio.decimal(number))
    if(op=="π") return ExactTerm(one,pi=true)
    val a=left?.term() ?: return null
    when(op) {
        "neg" -> return a.signed(true)
        "√" -> return a.squareRoot()
        "|","‖" -> return a.signed(a.scale.n.signum()<0)
        "sin","cos","tan" -> {
            val angle=a.degrees(deg) ?: return null
            if(angle.d!=BigInteger.ONE) return null
            val n=angle.n.mod(BigInteger.valueOf(360)).toInt()
            val sin=sine(n) ?: return null
            val cos=sine(n+90) ?: return null
            if(op=="tan") check(!cos.isZero) { "Tangente non définie pour cet angle." }
            return when(op) { "sin"->sin; "cos"->cos; else->sin.product(cos,true) }
        }
    }
    val b=right?.term() ?: return null
    return when(op) {
        "+","−" -> when {
            a.isZero -> b.signed(op=="−")
            b.isZero -> a
            a.root==b.root && a.pi==b.pi -> a.copy(scale=if(op=="+") a.scale+b.scale else a.scale-b.scale)
            else -> null
        }
        "×","/" -> a.product(b,op=="/")
        "^" -> if(b.rational && b.scale.d==BigInteger.ONE && b.scale.n.bitLength()<8) a.power(b.scale.n.toInt()) else null
        else -> null
    }
}

internal data class NumericResult(val decimal:String,val exact:String?,val angle:String?,val decimalSign:String)
internal fun Expression.numericResult():NumericResult {
    require(fixed) { "Entre un calcul numérique." }
    val v=at(0.0)
    require(v.isFinite()) { "Calcul non défini." }
    val term=try { term() } catch (_:IllegalArgumentException) { null }
    val precision=MathContext(12)
    val number=if(term==null) BigDecimal.valueOf(v).round(precision) else {
        val coefficient=BigDecimal(term.scale.n).divide(BigDecimal(term.scale.d),MathContext.DECIMAL128)
        val factor=if(term.pi) PI else sqrt(term.root.toDouble())
        coefficient.multiply(BigDecimal.valueOf(factor),precision)
    }
    val decimal=number.stripTrailingZeros().toString().replace('.',',')
    val angle=if(term!=null && op in listOf("sin","cos","tan")) {
        left?.term()?.degrees(deg)?.let { degrees ->
            val radians=ExactTerm(degrees/Ratio.int(180),pi=true)
            "$degrees° = ${radians.text()} rad"
        }
    } else null
    // Test the displayed decimal against the reduced fraction, not a floating point tolerance.
    val equal=term!=null && (term.rational || term.isZero) &&
        (number*BigDecimal(term.scale.d)).compareTo(BigDecimal(term.scale.n))==0
    return NumericResult(decimal,term?.text(),angle,if(equal) "=" else "≈")
}

// MAT appends its answer to the host field. Reopen the original expression,
// including lines written by older versions which only appended a decimal.
private const val decimalPattern="""[+−-]?\d+(?:[.,]\d+)?(?:E[+−-]?\d+)?"""
private val resultSuffix=Regex("""\s*[=≈]\s*(?:$decimalPattern|[+−-]?\d*(?:√[236]|π))(?:/\d+)?(?:\s*[=≈]\s*$decimalPattern)?$""")
internal fun exactInput(raw:String):String {
    val line=raw.substringAfterLast('\n').trim()
    return resultSuffix.replace(line,"").trim().ifEmpty { line }
}
internal fun exactCalculation(input:String,deg:Boolean):Answer {
    val f=parseFun(exactInput(input),deg)
    val r=f.numericResult()
    val decimal=r.decimal.replace('-','−')
    val exact=r.exact ?: if(f.trig) null else f.pretty()
    val detail=if(exact==null || exact==f.pretty()) f.pretty() else f.pretty()+" = "+exact
    val steps=if(exact==decimal) detail else "$detail ${r.decimalSign} $decimal"
    val note=r.angle ?: if(f.trig && exact==null) "Valeur approchée · forme exacte non simplifiée" else null
    return Answer(decimal,steps,exact,notice=note,decimalSign=r.decimalSign)
}
private fun Coefficients.clean()=take(indexOfLast { it.n.signum()!=0 }.coerceAtLeast(0)+1)
private fun Coefficients.product(b:Coefficients):Coefficients? {
    if(lastIndex+b.lastIndex>16) return null
    val p=MutableList(size+b.size-1) { zero }
    for(i in indices) for(j in b.indices) p[i+j]=p[i+j]+this[i]*b[j]
    return p.clean()
}
private fun Coefficients.quotient(b:Coefficients):Coefficients? {
    if(b.last().n.signum()==0 || size<b.size) return null
    val p=toMutableList()
    val q=MutableList(size-b.size+1) { zero }
    for(k in q.indices.reversed()) {
        q[k]=p[k+b.lastIndex]/b.last()
        for(i in b.indices) p[k+i]=p[k+i]-q[k]*b[i]
    }
    return if(p.all { it.n.signum()==0 }) q.clean() else null
}
private fun Expression.coefficients():Coefficients? {
    if(op=="#") return listOf(Ratio.decimal(number))
    if(op=="x") return listOf(zero,one)
    val a=left?.coefficients() ?: return null
    if(op=="neg") return a.map { -it }
    val b=right?.coefficients() ?: return null
    return when(op) {
        "+","−" -> List(max(a.size,b.size)) { i ->
            val v=b.getOrNull(i) ?: zero
            (a.getOrNull(i) ?: zero)+(if(op=="+") v else -v)
        }.clean()
        "×" -> a.product(b)
        "/" -> a.quotient(b)
        "^" -> {
            if(b.size!=1 || b[0].d!=BigInteger.ONE || b[0].n.abs()>BigInteger.valueOf(16)) return null
            val k=b[0].n.toInt()
            if(k<0) return if(a.size==1) listOf(a[0].power(k)) else null
            var p=listOf(one)
            repeat(k) { p=p.product(a) ?: return null }
            p
        }
        else -> null
    }
}
internal fun Expression.exactPolynomial():Coefficients? {
    if(weight>220) return null
    return runCatching { coefficients() }.getOrNull()
}
internal fun Coefficients.evalAt(x:Ratio):Ratio=foldRight(zero) { c,acc -> acc*x+c }
internal fun Coefficients.integrated():Coefficients=listOf(zero)+mapIndexed { i,v -> v/Ratio.int(i+1) }
internal fun Coefficients.differentiated():Coefficients=if(size==1) listOf(zero) else
    List(lastIndex) { i -> this[i+1]*Ratio.int(i+1) }
internal fun Coefficients.notation():String=buildString {
    for(i in this@notation.indices.reversed()) {
        val c=this@notation[i]
        if(c.n.signum()==0) continue
        if(isNotEmpty()) append(if(c.n.signum()<0) " − " else " + ") else if(c.n.signum()<0) append("−")
        if(i==0 || c.n.abs()!=BigInteger.ONE) append(c.n.abs())
        if(i>0) append("x")
        if(i>1) append(exponent(i))
        if(c.d!=BigInteger.ONE) append("/"+c.d)
    }
}.ifBlank { "0" }
private fun Coefficients.commonDenominator()=fold(BigInteger.ONE) { d,r -> d/d.gcd(r.d)*r.d }
internal fun Coefficients.asFormula():Expression? {
    val denominator=commonDenominator()
    if(denominator.bitLength()>52) return null
    var acc:Expression?=null
    for(i in indices.reversed()) {
        val n=this[i].n*(denominator/this[i].d)
        if(n.signum()==0) continue
        if(n.abs().bitLength()>52) return null
        val power=when(i) { 0->null;1->Expression("x");else->Expression("^",Expression("x"),num(i.toDouble())) }
        val c=num(n.abs().toDouble())
        val term=when { power==null->c; n.abs()==BigInteger.ONE->power; else->Expression("×",c,power) }
        acc=if(acc==null) {
            if(n.signum()>0) term else if(power==null) num(n.toDouble()) else Expression("neg",term)
        } else Expression(if(n.signum()<0) "−" else "+",acc,term)
    }
    val result=acc ?: return num(0.0)
    return if(denominator==BigInteger.ONE) result else Expression("/",result,num(denominator.toDouble()))
}

private fun integerRoot(n:BigInteger):BigInteger {
    if(n.signum()==0) return n
    var x=BigInteger.ONE.shiftLeft((n.bitLength()+1)/2)
    while(true) {
        val y=(x+n/x).shiftRight(1)
        if(y>=x) return x
        x=y
    }
}
private fun signed(n:BigInteger)=n.toString().replace('-','−')
private fun factorWith(scale:Ratio,body:String)=when(scale.toString()) {
    "1"->body; "−1"->"−$body"; else->"$scale · $body"
}
private fun factorFromRoot(root:Ratio):String {
    if(root.n.signum()==0) return "x"
    val x=if(root.d==BigInteger.ONE) "x" else "${root.d}x"
    return "($x "+(if(root.n.signum()<0) "+" else "−")+" ${root.n.abs()})"
}
private fun squarePart(value:BigInteger):Pair<BigInteger,BigInteger> {
    var p=BigInteger.ONE
    var rest=value
    for(j in 2..256) {
        val d=BigInteger.valueOf(j.toLong())
        val sq=d*d
        if(sq>rest) break
        while(rest%sq==BigInteger.ZERO) { rest/=sq;p*=d }
    }
    return p to rest
}
internal fun factorQuadratic(f:Expression,approx:Poly):Answer {
    val p=f.exactPolynomial()
    if(p==null) {
        require(approx.size==3) { "Entre un trinôme en x." }
        val roots=approx.realRoots() ?: error("Coefficients trop grands.")
        val exp=polynomialText(approx)
        if(roots.isEmpty()) return Answer(exp,"Aucune racine réelle, donc aucun facteur linéaire réel.")
        val result=roots.joinToString(" · ") { "(x "+(if(it<0) "+" else "−")+" "+fmt(abs(it))+")" }
        return Answer("≈ "+fmt(approx[2])+" · "+result+(if(roots.size==1) "²" else ""),"Racines réelles approchées de $exp.")
    }
    if(p.size==1) return Answer(p.notation(),"Ce polynôme est constant.")
    val den=p.commonDenominator()
    val ints=p.map { it.n*(den/it.d) }
    val gcd=ints.fold(BigInteger.ZERO) { a,b->a.gcd(b) }*BigInteger.valueOf(ints.last().signum().toLong())
    val content=Ratio.of(gcd,den)
    val q=ints.map { it/gcd }
    val reduced=q.map { Ratio.of(it) }.notation()
    val steps=mutableListOf(p.notation())
    if(content.toString()!="1") steps.add("Facteur commun   $content\n"+factorWith(content,"($reduced)"))
    if(p.size==2) return Answer(if(content.toString()=="1") reduced else factorWith(content,"($reduced)"),steps.joinToString("\n"))
    val (c,b,a)=q
    val disc=b*b-BigInteger.valueOf(4)*a*c
    steps.add("a = $a, b = ${signed(b)}, c = ${signed(c)}\nΔ = b² − 4ac = ${signed(disc)}")
    if(disc.signum()<0) {
        steps.add("Δ < 0. Le trinôme restant ne se factorise pas en facteurs réels du premier degré.")
        val text=if(content.toString()=="1") reduced else factorWith(content,"($reduced)")
        return Answer(text,steps.joinToString("\n"),notice="Δ < 0 · aucune racine réelle")
    }
    val d=BigInteger.valueOf(2)*a
    val root=integerRoot(disc)
    if(root*root==disc) {
        val x1=Ratio.of(-b-root,d)
        val x2=Ratio.of(-b+root,d)
        val same=disc.signum()==0
        steps.add(if(same) "Racine double    x₀ = −b/(2a) = $x1" else "x₁ = (−b − √Δ)/(2a) = $x1\nx₂ = (−b + √Δ)/(2a) = $x2")
        val scale=content*Ratio.of(a,x1.d*x2.d)
        val body=factorFromRoot(x1)+(if(same) "²" else " · "+factorFromRoot(x2))
        val answer=factorWith(scale,body)
        steps.add(if(same) "Utiliser a(x − x₀)²." else "Utiliser a(x − x₁)(x − x₂).")
        return Answer(answer,steps.joinToString("\n"))
    }
    val (k,m)=squarePart(disc)
    val g=b.gcd(k).gcd(d)
    val u=-b/g
    val v=k/g
    val w=d/g
    val radical=(if(v==BigInteger.ONE) "" else v.toString())+"√($m)"
    val numerator=if(u.signum()==0) radical else "(${signed(u)} ± $radical)"
    val denominator=if(w==BigInteger.ONE) "" else "/$w"
    steps.add("x₁,₂ = (−b ± √Δ)/(2a) = "+(if(u.signum()==0) "±" else "")+numerator+denominator)
    val x=if(w==BigInteger.ONE) "x" else "${w}x"
    val middle=when(u.signum()) { 0->""; -1->" + ${u.abs()}"; else->" − $u" }
    val body="($x$middle + $radical) · ($x$middle − $radical)"
    return Answer(factorWith(content*Ratio.of(a,w*w),body),steps.joinToString("\n"))
}
