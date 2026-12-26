package fr.mathkeyboard

import java.math.BigInteger

internal data class Element(val z:Int,val symbol:String,val name:String,val mass:Double,val period:Int,val group:Int) {
    val isotope get()=z in listOf(43,61) || z>=84 && z!=90 && z!=91 && z!=92
    val unitMass get()=if(isotope) "[${mass.toInt()}]" else fmt(mass)
}
internal val elements:List<Element> by lazy {
    val data="""
H Hydrogène 1.008
He Hélium 4.0026
Li Lithium 6.94
Be Béryllium 9.0122
B Bore 10.81
C Carbone 12.011
N Azote 14.007
O Oxygène 15.999
F Fluor 18.9984
Ne Néon 20.1797
Na Sodium 22.98977
Mg Magnésium 24.305
Al Aluminium 26.98154
Si Silicium 28.085
P Phosphore 30.97376
S Soufre 32.06
Cl Chlore 35.45
Ar Argon 39.948
K Potassium 39.0983
Ca Calcium 40.078
Sc Scandium 44.9559
Ti Titane 47.867
V Vanadium 50.9415
Cr Chrome 51.9961
Mn Manganèse 54.938
Fe Fer 55.845
Co Cobalt 58.933
Ni Nickel 58.6934
Cu Cuivre 63.546
Zn Zinc 65.38
Ga Gallium 69.723
Ge Germanium 72.630
As Arsenic 74.9216
Se Sélénium 78.971
Br Brome 79.904
Kr Krypton 83.798
Rb Rubidium 85.4678
Sr Strontium 87.62
Y Yttrium 88.9058
Zr Zirconium 91.224
Nb Niobium 92.9064
Mo Molybdène 95.95
Tc Technétium 98
Ru Ruthénium 101.07
Rh Rhodium 102.9055
Pd Palladium 106.42
Ag Argent 107.8682
Cd Cadmium 112.414
In Indium 114.818
Sn Étain 118.710
Sb Antimoine 121.760
Te Tellure 127.60
I Iode 126.90447
Xe Xénon 131.293
Cs Césium 132.90545
Ba Baryum 137.327
La Lanthane 138.90547
Ce Cérium 140.116
Pr Praséodyme 140.90766
Nd Néodyme 144.242
Pm Prométhium 145
Sm Samarium 150.36
Eu Europium 151.964
Gd Gadolinium 157.25
Tb Terbium 158.92535
Dy Dysprosium 162.500
Ho Holmium 164.93033
Er Erbium 167.259
Tm Thulium 168.93422
Yb Ytterbium 173.045
Lu Lutécium 174.9668
Hf Hafnium 178.49
Ta Tantale 180.94788
W Tungstène 183.84
Re Rhénium 186.207
Os Osmium 190.23
Ir Iridium 192.217
Pt Platine 195.084
Au Or 196.96657
Hg Mercure 200.592
Tl Thallium 204.38
Pb Plomb 207.2
Bi Bismuth 208.9804
Po Polonium 209
At Astate 210
Rn Radon 222
Fr Francium 223
Ra Radium 226
Ac Actinium 227
Th Thorium 232.0377
Pa Protactinium 231.03588
U Uranium 238.02891
Np Neptunium 237
Pu Plutonium 244
Am Américium 243
Cm Curium 247
Bk Berkélium 247
Cf Californium 251
Es Einsteinium 252
Fm Fermium 257
Md Mendélévium 258
No Nobélium 259
Lr Lawrencium 266
Rf Rutherfordium 267
Db Dubnium 268
Sg Seaborgium 269
Bh Bohrium 270
Hs Hassium 269
Mt Meitnérium 278
Ds Darmstadtium 281
Rg Roentgenium 282
Cn Copernicium 285
Nh Nihonium 286
Fl Flérovium 289
Mc Moscovium 290
Lv Livermorium 293
Ts Tennesse 294
Og Oganesson 294
""".trim()
    data.lines().mapIndexed { i,row ->
        val (s,name,m)=row.split(' ')
        val z=i+1
        val end=listOf(2,10,18,36,54,86,118)
        val period=end.indexOfFirst { it>=z }+1
        val j=z-(end.getOrNull(period-2) ?: 0)
        val group=when {
            z==2 -> 18
            j<=2 -> j
            period<=3 -> j+10
            period<=5 -> j
            j<=17 -> 0
            else -> j-14
        }
        Element(z,s,name,m.toDouble(),period,group)
    }
}
private val atomMap by lazy { elements.associateBy { it.symbol } }
private const val subDigits="₀₁₂₃₄₅₆₇₈₉"
private fun chemicalText(s:String)=s.map { if(it in '0'..'9') subDigits[it-'0'] else it }.joinToString("")
private fun atoms(input:String):Map<String,Int> {
    val s=input.map { if(it in subDigits) '0'+subDigits.indexOf(it) else it }.joinToString("")
    require(s.length in 1..96)
    var pos=0
    fun count():Int {
        val start=pos
        while(pos<s.length && s[pos].isDigit()) pos++
        if(start==pos) return 1
        return s.substring(start,pos).toInt().also { require(it in 1..9999) }
    }
    fun group(level:Int):Map<String,Int> {
        require(level<9)
        val result=linkedMapOf<String,Int>()
        while(pos<s.length && s[pos]!=')') {
            val part=if(s[pos]=='(') {
                pos++
                val v=group(level+1)
                require(pos<s.length && s[pos++]==')')
                v
            } else {
                val start=pos
                require(s[pos++] in 'A'..'Z') { "Respecte les majuscules des symboles chimiques, par exemple NaCl." }
                if(pos<s.length && s[pos] in 'a'..'z') pos++
                val name=s.substring(start,pos)
                require(name in atomMap) { "Élément inconnu   $name" }
                mapOf(name to 1)
            }
            val n=count()
            for((name,v) in part) {
                val total=(result[name] ?: 0)+n.toLong()*v
                require(total<=1000000)
                result[name]=total.toInt()
            }
        }
        require(result.isNotEmpty())
        return result
    }
    val counts=group(0)
    require(pos==s.length)
    return counts
}
internal fun molar(raw:String):Answer {
    val s=raw.trim()
    val a=atoms(s)
    require(a.keys.none { atomMap.getValue(it).isotope }) { "Masse molaire standard indisponible pour cet élément." }
    val mass=a.entries.sumOf { (k,n)->atomMap.getValue(k).mass*n }
    return Answer("M(${chemicalText(s)}) ≈ ${fmt(mass)} g/mol",a.entries.joinToString("\n") { (k,n) ->
        val v=atomMap.getValue(k).mass
        "$k    $n × ${fmt(v)} = ${fmt(n*v)}"
    })
}
internal fun balance(raw:String):Answer {
    val sides=raw.replace(" ","").replace("->","=").replace('→','=').split('=')
    require(sides.size==2) { "Sépare les deux côtés avec = ou →." }
    val left=sides.first().split('+')
    val formulas=left+sides.last().split('+')
    require(formulas.size in 2..12)
    val terms=formulas.map(::atoms)
    val names=terms.flatMap { it.keys }.distinct()
    val n=terms.size
    val a=names.map { name -> Array(n) { k -> Ratio.int((terms[k][name] ?: 0)*(if(k<left.size) 1 else -1)) } }.toTypedArray()
    val pivots=mutableListOf<Int>()
    for(col in 0 until n) {
        val i=pivots.size
        val k=(i until a.size).firstOrNull { a[it][col].n.signum()!=0 } ?: continue
        val row=a[k];a[k]=a[i];a[i]=row
        val d=row[col]
        for(j in col until n) row[j]=row[j]/d
        for(r in a.indices) if(r!=i) {
            val s=a[r][col]
            for(j in col until n) a[r][j]=a[r][j]-s*row[j]
        }
        pivots.add(col)
    }
    require(pivots.size==n-1) { "Il faut un équilibrage unique à un facteur près. Vérifie les espèces." }
    val free=(0 until n).first { it !in pivots }
    val coeff=Array(n) { Ratio.int(1) }
    pivots.forEachIndexed { i,c-> coeff[c]= -a[i][free] }
    val lcm=coeff.fold(BigInteger.ONE) { v,q -> v/v.gcd(q.d)*q.d }
    val ints=coeff.map { q->q.n*(lcm/q.d) }
    require(ints.all { it.signum()>0 }) { "Aucun équilibrage positif pour ces espèces." }
    val result=formulas.mapIndexed { i,f ->
        (if(i==0) "" else if(i==left.size) " → " else " + ")+(if(ints[i]==BigInteger.ONE) "" else ints[i].toString())+chemicalText(f)
    }.joinToString("")
    return Answer(result,"Conserver le nombre d’atomes de chaque élément. Réduire les coefficients aux plus petits entiers.\n"+
        names.joinToString("\n") { name ->
            val t=left.indices.fold(BigInteger.ZERO) { v,j -> v+ints[j]*BigInteger.valueOf((terms[j][name] ?: 0).toLong()) }
            "$name    $t = $t"
        })
}

