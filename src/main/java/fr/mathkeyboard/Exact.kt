package fr.mathkeyboard

import java.math.BigInteger
import kotlin.math.*

// Rational coefficients in ascending order, for school algebra and calculus.
// Polynomial cancellations are used only on the original domain.
internal typealias Coefficients=List<Ratio>
private val zero=Ratio.int(0)
private val one=Ratio.int(1)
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
