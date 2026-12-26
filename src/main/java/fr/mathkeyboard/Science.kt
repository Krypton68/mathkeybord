package fr.mathkeyboard

import kotlin.math.*

internal data class Law(val title:String,val formula:String,val unit:String,val inputs:List<Pair<String,String>>,val apply:(List<Double>)->Double) {
    fun evaluate(v:List<Double>):Answer {
        val x=apply(v)
        require(x.isFinite()) { "Vérifie les unités et les valeurs." }
        return Answer(fmt(x)+" "+unit,formula+"\n"+inputs.indices.joinToString("\n") { inputs[it].first+" = "+fmt(v[it]) })
    }
}
internal val laws=listOf(
    Law("Force","F = m × a","N",listOf("Masse (kg)" to "10","Accélération (m/s²)" to "9,81")) { (m,a)-> require(m>=0); m*a },
    Law("Énergie cinétique","E = mv²/2","J",listOf("Masse (kg)" to "5","Vitesse (m/s)" to "3")) { (m,v)->require(m>=0);m*v*v/2 },
    Law("Moment d’une force","τ = I × α","N·m",listOf("Inertie (kg·m²)" to "2","Accélération (rad/s²)" to "3")) { (i,a)->require(i>=0);i*a },
    Law("Pression hydrostatique","Δp = ρgh","Pa",listOf("Masse volumique (kg/m³)" to "1000","Gravité (m/s²)" to "9,81","Profondeur (m)" to "2")) { (r,g,h)->require(r>=0 && h>=0);r*g*h },
    Law("Gaz parfait","P = nRT / V","Pa",listOf("Quantité (mol)" to "1","Température (K)" to "298","Volume (m³)" to "0,024")) { (n,t,v)->require(n>=0 && t>0 && v>0);n*8.314462618*t/v },
    Law("Loi d’Ohm","U = R × I","V",listOf("Résistance (Ω)" to "220","Intensité (A)" to "0,02")) { (r,i)->r*i },
    Law("Puissance","P = U × I","W",listOf("Tension (V)" to "12","Intensité (A)" to "2")) { (u,i)->u*i },
    Law("Longueur d’onde","λ = c / ν","m",listOf("Fréquence (Hz)" to "5e14")) { require(it[0]>0);299792458/it[0] },
    Law("Énergie de masse","E = mc²","J",listOf("Masse (kg)" to "0,001")) { require(it[0]>=0);it[0]*299792458.0.pow(2) },
    Law("Concentration molaire","C = n / V","mol/L",listOf("Quantité (mol)" to "0,2","Volume (L)" to "0,5")) { (n,v)->require(n>=0 && v>0);n/v },
    Law("Concentration massique","Cₘ = m / V","g/L",listOf("Masse (g)" to "4","Volume (L)" to "2")) { (m,v)->require(m>=0 && v>0);m/v },
    Law("pH en solution diluée","pH ≈ −log₁₀([H₃O⁺] / 1 mol·L⁻¹)","",listOf("[H₃O⁺] (mol/L)" to "0,001")) { require(it[0]>0);-log10(it[0]) }
)
internal val constants=listOf("c   Vitesse de la lumière" to "299792458 m/s","g₀   Pesanteur normale" to "9,80665 m/s²","G   Gravitation" to "6,67430×10⁻¹¹ m³/(kg·s²)","h   Planck" to "6,62607015×10⁻³⁴ J·s","k   Boltzmann" to "1,380649×10⁻²³ J/K","Nₐ   Avogadro" to "6,02214076×10²³ mol⁻¹","R   Gaz parfaits" to "8,314462618 J/(mol·K)","e   Charge élémentaire" to "1,602176634×10⁻¹⁹ C","mₑ   Masse de l’électron" to "9,1093837×10⁻³¹ kg","ε₀   Permittivité du vide" to "8,8541878×10⁻¹² F/m")
internal val units=linkedMapOf(
    "Longueur" to linkedMapOf("m" to 1.0,"cm" to .01,"mm" to .001,"km" to 1000.0,"µm" to 1e-6,"nm" to 1e-9,"in" to .0254,"ft" to .3048),
    "Masse" to linkedMapOf("kg" to 1.0,"g" to .001,"mg" to 1e-6,"t" to 1000.0,"lb" to .45359237),
    "Durée" to linkedMapOf("s" to 1.0,"min" to 60.0,"h" to 3600.0,"ms" to .001,"jour" to 86400.0),
    "Vitesse" to linkedMapOf("km/h" to 1/3.6,"m/s" to 1.0,"mph" to .44704),
    "Température" to linkedMapOf("°C" to 1.0,"K" to 1.0,"°F" to 5/9.0),
    "Volume" to linkedMapOf("L" to .001,"mL" to 1e-6,"m³" to 1.0,"cm³" to 1e-6),
    "Surface" to linkedMapOf("m²" to 1.0,"cm²" to .0001,"km²" to 1e6,"ha" to 1e4),
    "Pression" to linkedMapOf("Pa" to 1.0,"bar" to 1e5,"atm" to 101325.0,"hPa" to 100.0,"mmHg" to 133.322387),
    "Énergie" to linkedMapOf("J" to 1.0,"kJ" to 1000.0,"kWh" to 3.6e6,"eV" to 1.602176634e-19,"kcal" to 4184.0),
    "Angle" to linkedMapOf("°" to PI/180,"rad" to 1.0,"tour" to 2*PI)
)
internal fun convert(group:String,from:String,to:String,value:Double):Double {
    val factors=units.getValue(group)
    fun offset(s:String)=when(s) { "°C"->273.15; "°F"->459.67; else->0.0 }
    val si=(value+offset(from))*factors.getValue(from)
    require(group!="Température" || si>=0.0) { "Température en dessous du zéro absolu." }
    val result=si/factors.getValue(to)-offset(to)
    return if(group=="Température" && abs(result)<1e-12) 0.0 else result
}
