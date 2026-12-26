package fr.mathkeyboard

import kotlin.math.*
import java.math.BigInteger

internal data class Stats(val sorted:List<Double>) {
    val n=sorted.size
    init { require(n in 1..5000 && sorted.all { it.isFinite() }) }
    val mean=sorted.average()
    val variance=sorted.sumOf { (it-mean).pow(2) }/n
    val min=sorted.first()
    val max=sorted.last()
    val median=(sorted[(n-1)/2]+sorted[n/2])/2
    val q1=sorted[ceil(n/4.0).toInt()-1]
    val q3=sorted[ceil(3*n/4.0).toInt()-1]
    fun result()=Answer("Moyenne   ${fmt(mean)}\nMédiane   ${fmt(median)}\nVariance   ${fmt(variance)}\nÉcart-type   ${fmt(sqrt(variance))}\nQ₁   ${fmt(q1)}      Q₃   ${fmt(q3)}",
        "Population de $n valeurs, min ${fmt(min)}, max ${fmt(max)}.\nMoyenne = somme / $n\nVariance = Σ(xᵢ − x̄)² / $n\nÉcart-type = √(variance)\nQuartiles aux rangs ⌈n/4⌉ et ⌈3n/4⌉.")
}
internal fun regression(x:List<Double>,y:List<Double>):Answer {
    require(x.size==y.size && x.size>=2) { "Les deux séries doivent avoir la même taille, au moins 2." }
    val mx=x.average();val my=y.average()
    val xx=x.sumOf { (it-mx).pow(2) }
    val yy=y.sumOf { (it-my).pow(2) }
    val xy=x.indices.sumOf { (x[it]-mx)*(y[it]-my) }
    require(xx>0) { "Les abscisses doivent être distinctes." }
    val slope=xy/xx; val c=my-slope*mx
    return Answer(lineFormula(slope,c)+"\nR² ≈ "+fmt(xy*xy/xx/yy),
        "Moindres carrés\nx̄ = ${fmt(mx)}      ȳ = ${fmt(my)}\na = Σ(x−x̄)(y−ȳ) / Σ(x−x̄)² = ${fmt(xy)} / ${fmt(xx)}\nb = ȳ − ax̄ = ${fmt(c)}")
}
internal fun normal(z:Double):Double {
    if(z==0.0) return .5
    val t=1/(1+.2316419*abs(z))
    val q=exp(-z*z/2)/sqrt(2*PI)*t*(.31938153+t*(-.356563782+t*(1.781477937+t*(-1.821255978+t*1.330274429))))
    return if(z<0) q else 1-q
}
internal fun binomial(n:Int,k:Int,p:Double):Answer {
    require(n in 0..5000 && k in 0..n && p in 0.0..1.0) { "0 ≤ k ≤ n ≤ 5000 et 0 ≤ p ≤ 1." }
    var logC=0.0;var mass=0.0;var sum=0.0
    for(j in 0..k) {
        if(j>0) logC+=ln((n-j+1.0)/j)
        mass=when(p) {
            0.0->if(j==0) 1.0 else 0.0
            1.0->if(j==n) 1.0 else 0.0
            else->exp(logC+j*ln(p)+(n-j)*ln1p(-p))
        }
        sum+=mass
    }
    return Answer("P(X = $k) ≈ ${fmt(mass)}\nP(X ≤ $k) ≈ ${fmt(sum.coerceIn(0.0,1.0))}",
        "P(X = k) = C(n,k) pᵏ (1−p)ⁿ⁻ᵏ\nAdditionner les probabilités de 0 à k.\nE(X) = ${fmt(n*p)}     Var(X) = ${fmt(n*p*(1-p))}")
}
internal fun counting(n:Int,k:Int):Answer {
    require(n in 0..300 && k in 0..n) { "Choisis 0 ≤ k ≤ n ≤ 300." }
    fun factorial(v:Int)=(1..v).fold(BigInteger.ONE) { a,j -> a*BigInteger.valueOf(j.toLong()) }
    val f=factorial(n);val a=f/factorial(n-k)
    return Answer("C($n,$k) = ${a/factorial(k)}\nA($n,$k) = $a\n$n! = $f","Arrangements sans répétition   n! / (n−k)!\nCombinaisons   A(n,k) / k!")
}
