package fr.mathkeyboard

import kotlin.math.*

internal data class Section(val title:String,val detail:String)
internal data class Area(val low:Double,val high:Double,val integral:Double,val surface:Double)
internal fun integrate(f:Expression,low:Double,high:Double):Area {
    require(low.isFinite() && high.isFinite() && low<high && (high-low).isFinite()) { "Choisis une borne gauche inférieure à la borne droite." }
    f.boundaries { test, excluded ->
        if(excluded) roots(test,low,high) { error("Valeur interdite sur l’intervalle. Sépare les deux branches.") }
    }
    fun run(n:Int):Pair<Double,Double> {
        val h=(high-low)/n
        var signed=0.0;var surface=0.0
        for(i in 0..n) {
            val value=f.at(if(i==n) high else low+i*h)
            require(value.isFinite()) { "Fonction indéfinie sur l’intervalle." }
            val term=value*(if(i==0 || i==n) 1 else if(i%2==0) 2 else 4)
            signed+=term;surface+=abs(term)
        }
        return signed*h/3 to surface*h/3
    }
    val a=run(1024);val b=run(2048)
    require(b.second.isFinite() && abs(a.first-b.first)+abs(a.second-b.second)<1e-5*max(1.0,b.second)) { "Intégrale incertaine. Réduis l’intervalle." }
    return Area(low,high,b.first,b.second)
}
internal fun intersections(f:Expression,g:Expression,lo:Double,hi:Double):List<Double> {
    val result=mutableListOf<Double>()
    roots(Curve { x-> f.at(x)-g.at(x) },lo,hi) { x->
        val a=f.at(x);val b=g.at(x)
        if(a.isFinite() && b.isFinite() && abs(a-b)<1e-7*max(1.0,abs(a)) && result.none { abs(it-x)<(hi-lo)*1e-8 }) result.add(x)
    }
    return result.sorted().take(40)
}
internal fun tangent(f:Expression,x:Double):Pair<Double,Double> {
    val y=f.at(x);val k=f.derivative().at(x)
    require(y.isFinite() && k.isFinite()) { "Pas de tangente de pente finie ici." }
    return k to (y-k*x)
}
internal fun lineFormula(k:Double,c:Double)="y = "+polynomialText(doubleArrayOf(c,k))
private fun derivativeSteps(f:Expression):String {
    val steps=linkedSetOf<String>()
    fun trace(e:Expression) {
        if(e.fixed || e.op=="x" || steps.size>9) return
        e.left?.let(::trace); e.right?.let(::trace)
        val rule=when(e.op) {
            "×" -> "(uv)′ = u′v + uv′"
            "/" -> "(u/v)′ = (u′v − uv′)/v²"
            "^" -> if(e.right!!.fixed) "(uⁿ)′ = n·uⁿ⁻¹·u′" else "Dérivation exponentielle"
            "√" -> "(√u)′ = u′/(2√u)"
            "ln" -> "(ln u)′ = u′/u"
            "lnabs" -> "(ln|u|)′ = u′/u"
            "|","‖" -> "Pour u ≠ 0, (|u|)′ = (u/|u|)·u′"
            "arctan" -> "Dérivée de l’arctangente"
            "log" -> "(log u)′ = u′/(u ln 10)"
            "sin","cos","tan" -> "Fonction composée"+if(e.deg) " en degrés, facteur π/180" else ""
            else -> "Linéarité de la dérivée"
        }
        val d=e.derivative()
        if(d.weight<=100) steps.add(rule+"\n("+e.pretty()+")′ = "+d.pretty())
    }
    trace(f)
    return steps.joinToString("\n\n").ifEmpty { if(f.fixed) "La dérivée d’une constante vaut 0." else "x′ = 1" }
}
internal fun derivativeNote(f:Expression,deg:Boolean):String=buildList {
    if(f.trig) add(if(deg) "DEG · facteur π/180 par dérivation d’un angle" else "RAD · angles en radians")
    if(f.hasLog) add("log₁₀(x) = ln(x)/ln(10)")
}.joinToString("\n")
internal fun derivativeAnswer(f:Expression,deg:Boolean):Answer {
    val d=f.derivative()
    require(d.weight<=500) { "Dérivée trop longue à afficher." }
    val second=d.derivative()
    require(second.weight<=650) { "Dérivée seconde trop longue à afficher." }
    val note=derivativeNote(f,deg).ifBlank { "Sur le domaine de dérivabilité de f" }
    return Answer("f(x) = ${f.pretty()}\nf′(x) = ${d.pretty()}\nf″(x) = ${second.pretty()}",
        "Première dérivée\n"+derivativeSteps(f)+"\n\nDeuxième dérivée\n"+derivativeSteps(d),notice=note)
}
private fun parity(f:Expression):String {
    val p=f.polynomial()
    if(p!=null) {
        if(p.all { it==0.0 }) return "Paire et impaire"
        if(p.indices.all { it%2==0 || p[it]==0.0 }) return "Paire"
        if(p.indices.all { it%2==1 || p[it]==0.0 }) return "Impaire"
        return "Ni paire ni impaire"
    }
    var even=true;var odd=true;var n=0
    for(i in 1..60) {
        val x=0.10473*i
        val a=f.at(x);val b=f.at(-x)
        if(a.isFinite()!=b.isFinite()) return "Domaine asymétrique"
        if(a.isFinite()) {
            n++
            if(abs(a-b)>1e-8*max(1.0,abs(a))) even=false
            if(abs(a+b)>1e-8*max(1.0,abs(a))) odd=false
        }
    }
    return when { n==0 -> "Indéterminée"; even -> "Paire sur les points testés"; odd -> "Impaire sur les points testés"; else -> "Ni paire ni impaire" }
}
private fun period(f:Expression):String {
    if(f.fixed) return "Constante sur son domaine"
    if(f.polynomial()!=null) return "Non périodique"
    if(f.op in listOf("sin","cos","tan")) {
        val p=f.left!!.polynomial()
        if(p?.size==2) {
            val t=(if(f.deg) 180.0 else PI)*(if(f.op=="tan") 1 else 2)/abs(p[1])
            return "Période ≈ "+fmt(t)+if(f.deg) "°" else " rad"
        }
    }
    return "Période non déterminée"
}
private fun interval(a:Double,b:Double)="]${fmt(a)} ; ${fmt(b)}["
internal fun study(f:Expression,l:Double,r:Double,contact:Double):List<Section> {
    val report=mutableListOf<Section>()
    fun add(title:String,detail:String) { report.add(Section(title,detail)) }
    val t=variation(f,0,l,r,true)
    val d=f.derivative()
    val second=d.derivative()
    val bounds=t.bounds
    val domains=mutableListOf<String>()
    var i=0
    while(i<t.signs.size) {
        if(t.signs[i]==null) { i++;continue }
        val a=bounds[i]
        i++
        while(i<t.signs.size && !bounds[i].excluded && t.signs[i]!=null) i++
        val b=bounds[i]
        domains.add((if(a.value.isFinite()) "[" else "]")+fmt(a.x)+" ; "+fmt(b.x)+(if(b.value.isFinite()) "]" else "["))
    }
    bounds.forEachIndexed { k,b ->
        if(b.value.isFinite() && t.signs.getOrNull(k-1)==null && t.signs.getOrNull(k)==null) domains.add("{"+fmt(b.x)+"}")
    }
    add(if(t.global) "Domaine de définition" else "Domaine sur le graphe",domains.joinToString(" ∪ ").ifEmpty { "Aucun intervalle détecté" })
    add("Parité et période",parity(f)+"\n"+period(f))
    val all=f.allZeros()
    val global=all!=null && t.global
    val zeros=(all ?: intersections(f,num(0.0),l,r))
        .filter { (global || it in l..r) && f.at(it).isFinite() && abs(f.at(it))<1e-5 && bounds.none { b->b.excluded && abs(b.x-it)<1e-9 } }
    val rootInfo=when {
        f.polynomial()?.all { it==0.0 }==true -> "Tout le domaine"
        zeros.isEmpty() -> "Aucune racine isolée détectée"
        else -> zeros.joinToString("   ·   ") { fmt(it) }
    }
    add(if(global) "Racines" else "Racines visibles",rootInfo)
    val points=(listOf(if(global) Double.NEGATIVE_INFINITY else l,if(global) Double.POSITIVE_INFINITY else r)+zeros+
        bounds.filter { it.x.isFinite() && (it.excluded || !it.slope.isFinite()) && (global || it.x in l..r) }.map { it.x }).distinct().sorted()
    val rows=points.zipWithNext { a,b->
        val x=when { a.isInfinite() && b.isInfinite()->0.0; a.isInfinite()->b-1; b.isInfinite()->a+1; else->(a+b)/2 }
        val v=f.at(x)
        interval(a,b)+"     "+when { !v.isFinite()->"ND";v>0->"＋";v<0->"−";else->"0" }
    }
    add(if(global) "Tableau de signes de f" else "Signes sur le graphe",rows.joinToString("\n"))
    val convention=derivativeNote(f,f.deg)
    add("Dérivées",(if(convention.isNotBlank()) convention+"\n" else "")+"f′(x) = "+d.pretty()+if(second.weight<450) "\n\nf″(x) = "+second.pretty() else "")
    add("Calcul de f′",derivativeSteps(f))
    if(second.weight<180) add("Calcul de f″",derivativeSteps(d))
    add(if(t.global) "Variations" else "Variations sur le graphe",t.signs.mapIndexed { j,sign ->
        interval(bounds[j].x,bounds[j+1].x)+"    "+when(sign) {
            1->"↗ croissante"; -1->"↘ décroissante"; 0->"→ constante"; else->"ND"
        }
    }.joinToString("\n"))
    val lines=mutableListOf<String>();val asymptotes=linkedSetOf<String>()
    for(b in bounds) {
        fun limit(v:Double?,dir:String) {
            if(v==null) return
            val suffix=if(b.x.isFinite()) dir else ""
            lines.add("x → ${fmt(b.x)}$suffix      f(x) → "+if(v.isNaN()) "?" else fmt(v))
            if(b.x.isFinite() && v.isInfinite()) asymptotes.add("Verticale    x = "+fmt(b.x))
            if(!b.x.isFinite() && v.isFinite()) asymptotes.add("Horizontale    y = "+fmt(v))
        }
        limit(b.fromLeft,"⁻");limit(b.fromRight,"⁺")
    }
    if(f.op=="/") {
        val a=f.left!!.polynomial();val b=f.right!!.polynomial()
        if(a!=null && b!=null && b.size>=2 && a.size==b.size+1) {
            val k=a.last()/b.last()
            asymptotes.add("Oblique    "+lineFormula(k,(a[a.lastIndex-1]-k*b[b.lastIndex-1])/b.last()))
        }
    }
    add("Limites",lines.joinToString("\n").ifEmpty { "Voir le tableau sur l’intervalle visible." })
    add("Asymptotes",asymptotes.joinToString("\n").ifEmpty { "Aucune détectée" })
    val extrema=mutableListOf<String>()
    for(j in 1 until bounds.lastIndex) {
        val b=bounds[j]
        if(!b.value.isFinite()) continue
        val before=t.signs[j-1];val after=t.signs[j]
        val name=when { before==1 && after==-1 -> "Maximum"; before==-1 && after==1 -> "Minimum"; else->continue }
        extrema.add("$name local    (${fmt(b.x)} ; ${fmt(b.value)})")
    }
    add("Extrema",extrema.joinToString("\n").ifEmpty { "Aucun extremum intérieur détecté" })
    val curvature=runCatching { variation(f,1,l,r,true) }.getOrNull()
    if(curvature!=null) {
        val convex=mutableListOf<String>()
        curvature.signs.forEachIndexed { k,sign ->
            val a=curvature.bounds[k];val b=curvature.bounds[k+1]
            if(sign!=null) {
                val previous=curvature.signs.getOrNull(k-1)
                if(a.value.isFinite() && previous!=null && sign*previous<0) convex.add("Inflexion    (${fmt(a.x)} ; ${fmt(f.at(a.x))})")
                convex.add(interval(a.x,b.x)+"    "+when(sign) { 1->"convexe";-1->"concave";else->"affine" })
            }
        }
        add(if(curvature.global) "Convexité et inflexions" else "Convexité sur le graphe",convex.joinToString("\n").ifBlank { "ND" })
    }
    val tangent=runCatching { tangent(f,contact) }.getOrNull()
    add("Tangente en x = "+fmt(contact),tangent?.let { lineFormula(it.first,it.second) } ?: "Choisis un autre point sur le graphe.")
    return report
}

