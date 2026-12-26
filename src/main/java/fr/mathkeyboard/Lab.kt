package fr.mathkeyboard

import android.content.*
import android.view.*
import android.widget.*
import android.graphics.Typeface
import fr.mathkeyboard.Style.*
import org.json.JSONArray
import java.text.Normalizer
import kotlin.math.*

internal fun Context.labPrefs()=getSharedPreferences("tools",Context.MODE_PRIVATE)
internal fun Context.recordMath(value:String) {
    val p=labPrefs()
    if(!p.getBoolean("history",false) || value.length>750) return
    val old=JSONArray(p.getString("results","[]"))
    val entries=JSONArray().put(value)
    for(i in 0 until old.length()) if(old.getString(i)!=value && entries.length()<20) entries.put(old.getString(i))
    p.edit().putString("results",entries.toString()).apply()
}
internal fun Context.favorite(s:String):Boolean {
    val p=labPrefs()
    val set=p.getStringSet("fav",emptySet()).orEmpty().toMutableSet()
    val added=set.add(s)
    if(!added) set.remove(s)
    p.edit().putStringSet("fav",set).apply()
    Toast.makeText(this,if(added) "Ajouté aux favoris" else "Retiré des favoris",Toast.LENGTH_SHORT).show()
    return added
}

private typealias Click=()->Unit
private typealias FormData=List<Pair<String,String>>
private data class Button(val label:String,val style:Style,val weight:Float,val click:Click,val icon:Icon?=null)
private fun btn(s:String,style:Style=ACTION,weight:Float=1f,click:Click)=Button(s,style,weight,click)
private val levels=listOf("Collège","Lycée","BTS","BUT","Prépa","Université","Ingénieurs")
private val recommended=listOf(
    listOf("Exact / décimal","Résoudre","Unités","Statistiques"),
    listOf("Résoudre","Étudier","Loi binomiale","Équilibrer"),
    listOf("Formules","Unités","Régression","Intégrale"),
    listOf("Régression","Matrices","Formules","Statistiques"),
    listOf("Étudier","Primitive","Complexes","Matrices"),
    listOf("Matrices","Loi normale","Intégrale","Système"),
    listOf("Formules","Matrices","Régression","Unités")
)
private val categories=linkedMapOf(
    "Maths" to listOf("Résoudre","Système","Développer","Factoriser","Primitive","Intégrale","Dériver","Étudier","Complexes","Matrices","Exact / décimal"),
    "Sciences" to listOf("Formules","Unités","Constantes","Éléments","Masse molaire","Équilibrer","Concentrations","pH"),
    "Données" to listOf("Statistiques","Régression","Loi normale","Loi binomiale","Combinatoire"),
    "Saisie" to listOf("Favoris","Symboles","Fraction empilée","LaTeX","Copier la formule","Historique","Annuler","Rétablir","Niveau")
)

internal class Lab(
    private val ime:Keyboard, private val panel:KeyboardPanel, private val h:Int,
    private val c:Palette, private val deg:Boolean, private val restricted:Boolean,
    private val source:()->String, private val close:Click, private val send:(String)->Unit,
    private val plotFormula:(String,Boolean)->Unit
) {
    private val prefs=ime.labPrefs()
    private var category="Maths"
    private val level get()=prefs.getInt("level",1).coerceIn(levels.indices)
    private fun px(v:Int)=ime.dp(v)
    private fun message(text:String)=Toast.makeText(ime,text,Toast.LENGTH_SHORT).show()
    private fun safe(block:Click) {
        try { block() }
        catch(e:Exception) {
            val text=e.message.orEmpty()
            message(if((e is IllegalStateException || e is IllegalArgumentException) && text.isNotEmpty() &&
                !text.startsWith("Failed requirement") && !text.startsWith("For input") && text.length<120) text
                else "Vérifie les données et le format de l’exemple.")
        }
    }
    private fun newRow(parent:LinearLayout,height:Int=h)=LinearLayout(ime).also { parent.addView(it,-1,px(height)) }
    private fun LinearLayout.addButton(b:Button):TextView {
        val key=ime.keyView(c,b.label,b.style,b.icon,compact=h<39) { safe(b.click) }
        addView(key,LinearLayout.LayoutParams(0,-1,b.weight))
        return key
    }
    private fun LinearLayout.buttons(vararg items:Button) {
        val strip=newRow(this)
        for(item in items) strip.addButton(item)
    }
    private fun LinearLayout.grid(names:List<String>,n:Int=2,style:Style=LETTER,select:(String)->Unit) {
        for(line in names.chunked(n)) buttons(*line.map { item->btn(item,style) { select(item) } }.toTypedArray())
    }
    private fun label(s:String,size:Int=15,color:Int=c.text,bold:Boolean=false)=TextView(ime).apply {
        text=s;textSize=size.toFloat();setTextColor(color)
        if(bold) typeface=medium
        setLineSpacing(px(2).toFloat(),1f)
        setPadding(px(9),px(6),px(9),px(6))
    }
    private fun LinearLayout.note(s:String,color:Int=c.muted) { addView(label(s,13,color),-1,-2) }
    private fun LinearLayout.title(s:String) { addView(label(s,15,c.accent,true),-1,-2) }
    private fun LinearLayout.card(s:String,large:Boolean=false) {
        addView(label(s,if(large) 19 else 15,if(large)c.accent else c.text,large).apply {
            background=rounded(c.card,px(11))
            setPadding(px(12),px(11),px(12),px(11))
        },LinearLayout.LayoutParams(-1,-2).apply { setMargins(px(2),px(2),px(2),px(5)) })
    }
    private fun clear() {
        ime.voiceTarget()
        panel.removeViews(1,panel.childCount-1)
    }
    private fun page(name:String,back:Click,build:LinearLayout.()->Unit) {
        val body=LinearLayout(ime).apply { orientation=LinearLayout.VERTICAL }
        body.build()
        clear()
        val top=newRow(panel)
        top.addButton(btn("‹ Retour",ACTION,1.1f,back))
        top.addView(label(name,16,c.text,true).apply {
            gravity=Gravity.CENTER;isSingleLine=true
            if(android.os.Build.VERSION.SDK_INT>=26) setAutoSizeTextTypeUniformWithConfiguration(10,16,1,2)
            setPadding(px(3),0,px(3),0)
        },LinearLayout.LayoutParams(0,-1,2.7f))
        top.addButton(btn(if(name=="Outils") levels[level] else "Fermer",TOOL,1.2f) {
            if(name=="Outils") chooseLevel() else close()
        })
        panel.addView(ScrollView(ime).apply {
            isScrollbarFadingEnabled=false
            addView(body)
        },-1,px(h*7))
    }
    private fun copy(s:String) {
        require(s.isNotBlank()) { "Sélectionne une formule ou place le curseur à sa fin." }
        ime.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("MathKeyboard",s))
        message("Copié")
    }
    private fun insert(s:String) { close();send(s) }
    fun home() {
        page("Outils",close) {
            buttons(*categories.keys.map { name->btn(name,if(name==category) PRIMARY else ACTION) { category=name;home() } }.toTypedArray())
            if(category=="Maths") {
                title("Pour toi  ·  "+levels[level])
                grid(recommended[level],2,FUNCTION,::launch)
                title("Tous les outils maths")
            }
            val shortcuts=if(category=="Maths") recommended[level] else emptyList()
            grid(categories.getValue(category)-shortcuts.toSet(),select=::launch)
            if(category!="Saisie") buttons(btn("★ Favoris",TOOL) { launch("Favoris") },btn("Historique",ACTION) { history() })
        }
    }
    private fun chooseLevel() {
        page("Niveau",::home) {
            note("Le niveau place quatre outils en tête de Maths. Tu gardes toutes les rubriques.")
            for((i,s) in levels.withIndex()) buttons(btn(if(level==i) "✓  "+s else s,if(level==i) PRIMARY else LETTER) {
                prefs.edit().putInt("level",i).apply()
                category="Maths";home()
            })
        }
    }
    // A private keypad edits the tool’s own value. The host app only receives
    // text after an explicit insertion. No focus or InputConnection is redirected.
    private fun edit(name:String,initial:String,letters:Boolean,back:Click,save:(String)->Unit) {
        var s=initial
        var pos=s.length
        var alpha=letters
        var shift=if(letters) ShiftState.ONCE else ShiftState.LOWER
        var replace=true
        val characters=android.icu.text.BreakIterator.getCharacterInstance()
        fun step(left:Boolean):Int {
            characters.setText(s)
            return if(left) characters.preceding(pos).coerceAtLeast(0)
                else characters.following(pos).takeIf { it>=0 } ?: s.length
        }
        fun pad() {
            clear()
            val strip=newRow(panel)
            strip.addButton(btn("Annuler",ACTION,1.2f,back))
            strip.addView(label(name,14,c.text,true).apply {
                gravity=Gravity.CENTER;isSingleLine=true;setPadding(0,0,0,0)
            },LinearLayout.LayoutParams(0,-1,2.7f))
            strip.addButton(btn("OK",PRIMARY,1f) { save(s) })
            val field=label("",19,c.accent,true).apply { isSingleLine=true;gravity=Gravity.CENTER_VERTICAL }
            val scroll=HorizontalScrollView(ime).apply {
                background=rounded(c.card,px(10));isScrollbarFadingEnabled=false
                addView(field,-2,-1)
            }
            panel.addView(scroll,-1,px(h))
            fun refresh() {
                field.text=if(replace && s.isNotEmpty()) "⟦ $s ⟧" else s.take(pos)+"│"+s.drop(pos)
                scroll.post { scroll.scrollTo((field.paint.measureText(s.take(pos))-scroll.width*.75).toInt().coerceAtLeast(0),0) }
            }
            refresh()
            fun type(value:String) {
                if((if(replace) 0 else s.length)+value.length>800) { message("Limite de 800 caractères.");return }
                if(replace) { s="";pos=0;replace=false }
                s=s.take(pos)+value+s.drop(pos)
                pos+=value.length
                refresh()
                if(shift==ShiftState.ONCE && value.all { it.isLetter() }) { shift=ShiftState.LOWER;pad() }
            }
            ime.voiceTarget(!alpha) { value,math ->
                type(if(math || replace) value else spacedDictation(value,s.getOrNull(pos-1),s.getOrNull(pos)))
            }
            panel.buttons(btn(if(alpha) "123" else "ABC",FUNCTION) { alpha=!alpha;pad() },
                btn("◀") { pos=step(true);replace=false;refresh() },
                btn("▶") { pos=step(false);replace=false;refresh() },
                Button("",DANGER,1.1f,{
                    ime.confirmClear { s="";pos=0;replace=false;refresh() }
                },Icon.TRASH),
                btn("⌫",DELETE,1.3f) {
                    if(pos>0) {
                        val start=step(true)
                        s=s.removeRange(start,pos)
                        pos=start
                    }
                    replace=false
                    refresh()
                })
            val keys=if(alpha) listOf("azertyuiop","qsdfghjklm","wxcvbn","0123456789","( ) + − = ; , .").map {
                if(it.contains(" ")) it.split(' ') else it.map { ch -> if(shift==ShiftState.LOWER) ch.toString() else ch.uppercase() }
            } else listOf("sin cos tan ln log √ π e","7 8 9 ( ) x y t i","4 5 6 × / ² ³ ^","1 2 3 + − = < >","0 , . ; ≥ ≤ espace").map { it.split(" ") }
            for((i,line) in keys.withIndex()) {
                val row=newRow(panel)
                if(alpha && i==2) row.addShiftKey(c,shift,1f,h<39) { shift=it;pad() }
                for(k in line) {
                    val key=row.addButton(btn(k,if(k in listOf("x","y","t","=","+","−","×","/","√","²","³")) TOOL else LETTER,if(k=="espace") 1.8f else 1f) {
                        type(if(k=="espace") " " else if(alpha) k else mathToken(k))
                    })
                    if(alpha || k=="=" || k=="(" || k==")") panel.bind(key,k,c,::type)
                }
                if(alpha && i==2) row.addButton(btn("␣") { type(" ") })
            }
        }
        pad()
    }
    private fun LinearLayout.input(name:String,value:String,click:Click) {
        val r=newRow(this,max(h,38))
        r.addView(label(name,13,c.muted,true).apply { gravity=Gravity.CENTER_VERTICAL;setPadding(px(7),0,0,0) },LinearLayout.LayoutParams(0,-1,1.2f))
        r.addButton(btn(value.ifBlank { "Saisir…" },LETTER,1.65f,click)).apply {
            contentDescription="Modifier $name"
            ellipsize=android.text.TextUtils.TruncateAt.END
        }
    }
    private fun form(name:String,fields:FormData,hint:String="",back:Click=::home,
                     letters:Boolean=false,action:String="Calculer",compute:(List<String>)->Answer) {
        val data=fields.map { it.second }.toMutableList()
        fun show() {
            page(name,back) {
                if(hint.isNotEmpty()) note(hint)
                for((i,field) in fields.withIndex()) input(field.first,data[i]) {
                    edit(field.first,data[i],letters,::show) { data[i]=it.trim();show() }
                }
                buttons(btn(action,PRIMARY) {
                    val result=compute(data)
                    if(!restricted) ime.recordMath("$name\n${result.text}")
                    result(name,result,::show,if(name=="Statistiques") Stats(numbers(data[0]).sorted()) else null)
                })
                note("Touche une valeur pour la modifier. La première touche remplace le contenu sélectionné.")
            }
        }
        show()
    }
    private fun result(name:String,a:Answer,back:Click,stats:Stats?=null) {
        val numeric=name=="Exact / décimal"
        var exact=numeric && a.exact!=null
        var detail=false
        fun show() {
            val s=if(exact) a.exact!! else a.text
            page(name,back) {
                if(stats!=null) addView(DataChart(ime,c,stats),-1,px(205))
                if(name=="Tableau de valeurs") valueTable(s) else card(s,true)
                if(numeric && exact && s!=a.text) note("${a.decimalSign} ${a.text}")
                a.notice?.let { note(it,c.math) }
                buttons(btn("Copier",TOOL) { copy(s) },btn("Insérer",PRIMARY) { insert(s) })
                a.antiderivative?.let { primitive ->
                    buttons(btn("Copier F(${a.variable})",TOOL) { copy(primitive) },btn("Insérer F(${a.variable})",TOOL) { insert(primitive) })
                }
                if(a.exact!=null && a.exact!=a.text) buttons(btn(if(exact) "Décimal" else "Forme exacte",FUNCTION) { exact=!exact;show() })
                if(a.steps.isNotEmpty()) buttons(btn(if(detail) "Masquer les étapes" else "Voir les étapes",FUNCTION) { detail=!detail;show() })
                if(detail) card(a.steps)
                if(a.steps.isEmpty() && stats==null) note("Tu peux revenir aux données avec ‹ Retour.")
            }
        }
        show()
    }
    private fun LinearLayout.valueTable(s:String) {
        val rows=s.lines().map { it.split('\t') }
        val table=LinearLayout(ime).apply { orientation=LinearLayout.VERTICAL }
        val available=panel.width-panel.paddingLeft-panel.paddingRight
        val width=max(px(84),available/rows.first().size)
        rows.forEachIndexed { index,cells ->
            val r=newRow(table,33)
            r.setBackgroundColor(if(index==0)c.utility else if(index%2==1)c.card else c.canvas)
            cells.forEachIndexed { j,cell ->
                r.addView(label(cell,14,if(j==0)c.text else listOf(c.accent,c.math,c.accentText)[j-1],index==0).apply {
                    gravity=Gravity.CENTER;setPadding(px(1),0,px(1),0)
                    if(android.os.Build.VERSION.SDK_INT>=26) setAutoSizeTextTypeUniformWithConfiguration(9,14,1,2)
                },width,-1)
            }
        }
        addView(HorizontalScrollView(ime).apply { addView(table);isScrollbarFadingEnabled=false },-1,-2)
    }
    private fun choice(title:String,names:List<String>,back:Click=::home,pick:(String)->Unit) {
        page(title,back) { grid(names,if(names.maxOf { it.length }>17) 1 else 2,LETTER,pick) }
    }
    private fun current(fallback:String):String=source().takeIf { it.isNotBlank() && it.length<=160 } ?: fallback
    private fun launch(name:String) {
        val mathHint="Touche le champ pour modifier la formule. Mode "+if(deg) "DEG." else "RAD."
        fun again()=launch(name)
        when(name) {
            "Résoudre" -> form(name,listOf("Relation" to current("x²−5x+6=0")),"Équation ou inéquation polynomiale en x ou t. Solutions réelles.",action="Résoudre") { solveEquation(it[0]) }
            "Système" -> form(name,listOf("Équation 1" to "2x+y=5","Équation 2" to "x−y=1"),"Deux équations linéaires en x et y.") { linearSystem(it[0],it[1]) }
            "Factoriser","Développer" -> form(name,listOf("Polynôme" to current(if(name=="Factoriser") "2x²−5x+2" else "(x+3)²")),
                "Utilise x ou t. Tu peux aussi écrire f(t) = … ou terminer par = 0.",action=name) { transform(it[0],name=="Factoriser") }
            "Complexes" -> form(name,listOf("Expression" to current("(2+3i)/(1−i)")),"Utilise i et les opérations +, −, ×, / et les puissances entières.") { complex(it[0]) }
            "Matrices" -> choice(name,listOf("Déterminant","Inverse","A × B")) { op->
                val fields=mutableListOf("Matrice A" to "1 2; 3 4")
                if(op=="A × B") fields.add("Matrice B" to "2 0; 1 2")
                form(op,fields,"Sépare les nombres par des espaces et les lignes par un point-virgule.",::again) { matrix(it[0],op,it.getOrNull(1).orEmpty()) }
            }
            "Dériver" -> form(name,listOf("f(x)" to current("sin(x)")),mathHint+" log = base 10, ln = base e.",action="Dériver") {
                derivativeAnswer(parseFun(it[0],deg),deg).inVariable(graphVariable(it[0]))
            }
            "Primitive" -> form(name,listOf("f(x)" to current("3x²+2x")),mathHint) {
                primitiveAnswer(parseFun(it[0],deg),deg).inVariable(graphVariable(it[0]))
            }
            "Intégrale" -> form(name,listOf("f(x)" to current("x²"),"Borne a" to "0","Borne b" to "2"),mathHint) {
                val f=parseFun(it[0],deg)
                integralResult(f,it[1],it[2],variable=graphVariable(it[0]))
            }
            "Étudier" -> {
                val s=current("x³−3x")
                edit("Fonction f(x)",s,false,::home) {
                    val f=graphFormula(it)
                    graphCurve(f,deg)
                    plotFormula(f,true)
                }
            }
            "Exact / décimal" -> {
                val input=exactInput(source()).ifBlank { "1/3+1/6" }
                form(name,listOf("Calcul" to input),mathHint) { exactCalculation(it[0],deg) }
            }
            "LaTeX" -> form(name,listOf("Expression" to current("(x²+1)/√(x)")),"Formule de MAT, avec ou sans signe égal.",action="Convertir") { Answer(toLatex(it[0])) }
            "Copier la formule" -> copy(source())
            "Annuler","Rétablir" -> {
                val id=if(name=="Annuler") android.R.id.undo else android.R.id.redo
                if(ime.currentInputConnection?.performContextMenuAction(id)!=true) message("Action indisponible dans cette application.")
            }
            "Historique" -> history()
            "Favoris" -> favorites()
            "Symboles" -> symbols("")
            "Fraction empilée" -> fraction()
            "Niveau" -> chooseLevel()
            "Formules","Concentrations","pH" -> {
                val list=when(name) { "pH"->laws.takeLast(1); "Concentrations"->laws.filter { it.title.startsWith("Concentration") };else->laws }
                fun use(law:Law) { form(law.title,law.inputs,law.formula,if(list.size==1) ::home else ::again) { v->law.evaluate(v.map(::readNumber)) } }
                if(list.size==1) use(list.first()) else choice(name,list.map { it.title }) { title-> use(list.first { it.title==title }) }
            }
            "Constantes" -> page(name,::home) {
                note("Touche une valeur pour l’insérer avec son unité.")
                constants.forEach { (k,v)-> title(k);buttons(btn(v,TOOL) { insert(v) }) }
            }
            "Unités" -> choice("Unités",units.keys.toList()) { converter(it) }
            "Éléments" -> periodic()
            "Masse molaire" -> form(name,listOf("Formule" to current("Ca(OH)2")),"Symboles sensibles à la casse. Parenthèses et indices acceptés.",letters=true) { molar(it[0]) }
            "Équilibrer" -> form(name,listOf("Réaction" to current("Fe + O2 = Fe2O3")),"Espèces neutres, sans coefficients, avec = ou →.",letters=true,action=name) { balance(it[0]) }
            "Statistiques" -> form(name,listOf("Série" to "1 2 3 4 5 5 7 9 10 11"),"Sépare les valeurs par des espaces ou des points-virgules.") { Stats(numbers(it[0]).sorted()).result() }
            "Régression" -> form(name,listOf("Série x" to "1 2 3 4","Série y" to "3 5 7 9"),"Sépare les valeurs par des espaces.") { regression(numbers(it[0]),numbers(it[1])) }
            "Loi normale" -> form(name,listOf("Moyenne μ" to "0","Écart-type σ" to "1","Seuil x" to "1,96")) {
                val (m,s,x)=it.map(::readNumber);require(s>0) { "L’écart-type doit être positif." }
                val z=(x-m)/s
                Answer("P(X ≤ x) ≈ ${fmt(normal(z))}\nP(X > x) ≈ ${fmt(normal(-z))}","Centrer et réduire.\nz = (x − μ) / σ ≈ ${fmt(z)}\nUtiliser la fonction de répartition de la loi normale centrée réduite.")
            }
            "Loi binomiale" -> form(name,listOf("Essais n" to "10","Succès k" to "3","Probabilité p" to "0,5")) { binomial(it[0].toInt(),it[1].toInt(),readNumber(it[2])) }
            "Combinatoire" -> form(name,listOf("Effectif n" to "10","Taille k" to "3")) { counting(it[0].toInt(),it[1].toInt()) }
        }
    }


    private fun integralResult(f:Expression,low:String,high:String,plot:GraphView?=null,variable:String=plot?.variable ?: "x"):Answer {
        val a=boundNumber(low,deg)
        val b=boundNumber(high,deg)
        require(a<b) { "Choisis une borne gauche inférieure à la borne droite." }
        val region=try { integrate(f,a,b) } catch(e:Exception) {
            val p=antiderivative(f,deg) ?: throw e
            plot?.area=null
            return Answer("F(x) = ${p.formula} + C",p.rule,antiderivative=p.formula,
                notice="Intégrale non calculée. "+e.message.orEmpty()).inVariable(variable)
        }
        plot?.area=region
        plot?.invalidate()
        return integralAnswer(f,region,plot!=null,deg,variable)
    }
    private fun history() {
        val active=prefs.getBoolean("history",false)
        page("Historique",::home) {
            if(restricted) {
                note("Historique indisponible dans ce champ privé.")
            } else {
                note("Sur ce téléphone uniquement. Jusqu’à 20 résultats de calcul. Désactiver efface la liste.")
                buttons(btn(if(active) "Désactiver" else "Activer l’historique",if(active) ACTION else TOOL) {
                    val editor=prefs.edit().putBoolean("history",!active)
                    if(active) editor.remove("results")
                    editor.apply()
                    history()
                })
                if(active) {
                    val array=JSONArray(prefs.getString("results","[]"))
                    if(array.length()==0) note("Aucun calcul enregistré.")
                    else buttons(btn("Vider la liste",DANGER) { prefs.edit().remove("results").apply();history() })
                    for(i in 0 until array.length()) {
                        val text=array.getString(i)
                        card(text)
                        val v=text.substringAfter('\n')
                        buttons(btn("Copier",TOOL) { copy(v) },btn("Insérer",ACTION) { insert(v) })
                    }
                }
            }
        }
    }
    private fun favorites() {
        val fav=prefs.getStringSet("fav",emptySet()).orEmpty().sorted()
        page("Favoris",::home) {
            buttons(btn("Rechercher un symbole",FUNCTION) { symbols("") })
            note("Appui long sur une touche de MAT+ ou de la recherche pour l’ajouter. Appui long ici pour la retirer.")
            if(fav.isEmpty()) card("Tes favoris apparaîtront ici.")
            for(line in fav.chunked(4)) {
                val r=newRow(this)
                for(s in line) r.addButton(btn(s,TOOL) { insert(s) }).setOnLongClickListener { ime.favorite(s);favorites();true }
            }
        }
    }
    private fun symbols(query:String) {
        val names=mutableMapOf("√" to "racine carrée", "∛" to "racine cubique","∞" to "infini","∫" to "intégrale","∬" to "intégrale double","∑" to "somme","∏" to "produit","∂" to "dérivée partielle","∇" to "gradient nabla","≠" to "différent","≈" to "environ","≤" to "inférieur ou égal","≥" to "supérieur ou égal","∪" to "union","∩" to "intersection","∀" to "pour tout","∃" to "il existe","⊥" to "perpendiculaire","°" to "degré","∅" to "vide","→" to "flèche","±" to "plus ou moins","Ω" to "ohm","ℝ" to "réels","ℕ" to "naturels","ℤ" to "entiers","ℂ" to "complexes","π" to "pi")
        names["∈"]="appartient à"
        names["∉"]="n'appartient pas à"
        names["{"]="accolade ouvrante"
        names["}"]="accolade fermante"
        val greek="alpha bêta gamma delta epsilon zêta êta thêta iota kappa lambda mu nu xi omicron pi rhô sigma tau upsilon phi khi psi oméga".split(" ")
        "αβγδεζηθικλμνξοπρστυφχψω".forEachIndexed { i,ch ->
            for(s in listOf(ch.toString(),ch.uppercase())) names[s]=names[s].orEmpty()+" "+greek[i]
        }
        fun fold(s:String)=Normalizer.normalize(s.lowercase(),Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"").trim()
        val q=fold(query).replace('’','\'')
        val results=linkedSetOf<String>()
        names.filter { fold(it.value).contains(q) }.keys.forEach { results.add(it) }
        for((section,list) in catalog) for(s in list.split(" ")) if(fold("$section $s").contains(q)) results.add(s)
        page("Symboles",::home) {
            buttons(btn(query.ifEmpty { "Chercher par nom…" },TOOL,2.1f) { edit("Recherche",query,true,{ symbols(query) }) { symbols(it) } },
                btn("★ Favoris",ACTION) { favorites() })
            note("${results.size} symboles · appui long pour les favoris")
            for(line in results.chunked(5)) {
                val r=newRow(this)
                for(s in line) r.addButton(btn(s,LETTER) { insert(s) }).setOnLongClickListener { ime.favorite(s);true }
            }
        }
    }
    private fun fraction() {
        var top="x²+1";var bottom="√(x)"
        fun show() {
            page("Fraction empilée",::home) {
                note("Touche le numérateur ou le dénominateur pour le modifier.")
                val a=newRow(this,max(h,44)).addButton(btn(top.ifBlank { "Numérateur" },TOOL) {
                    edit("Numérateur",top,false,::show) { top=it;show() }
                })
                a.contentDescription="Modifier le numérateur"
                addView(View(ime).apply { setBackgroundColor(c.accent) },-1,px(2))
                val b=newRow(this,max(h,44)).addButton(btn(bottom.ifBlank { "Dénominateur" },TOOL) {
                    edit("Dénominateur",bottom,false,::show) { bottom=it;show() }
                })
                b.contentDescription="Modifier le dénominateur"
                val s="($top)/($bottom)"
                buttons(btn("LaTeX",FUNCTION) { result("LaTeX",Answer(toLatex(s)),::show) },
                    btn("Graphe",ACTION) { plotFormula(graphFormula(s),false) },
                    btn("Insérer",PRIMARY) { require(top.isNotBlank() && bottom.isNotBlank());insert(s) })
                note("Le champ de texte reçoit la forme linéaire $s.")
            }
        }
        show()
    }
    private fun converter(group:String) {
        val list=units.getValue(group).keys.toList()
        var from=list[0];var to=list[1];var v="1"
        fun show() {
            page(group,{ launch("Unités") }) {
                input("Valeur",v) { edit("Valeur",v,false,::show) { readNumber(it);v=it;show() } }
                buttons(btn(from,TOOL,2f) { choice("Unité de départ",list,::show) { from=it;show() } },
                    btn("⇄",FUNCTION) { val t=from;from=to;to=t;show() },
                    btn(to,TOOL,2f) { choice("Unité d’arrivée",list,::show) { to=it;show() } })
                val s=fmt(convert(group,from,to,readNumber(v)))+" "+to
                card(s,true)
                buttons(btn("Copier",ACTION) { copy(s) },btn("Insérer",PRIMARY) { insert(s) })
                note("Touche les unités pour les changer.")
            }
        }
        show()
    }
    private fun periodic(compact:Boolean=true) {
        page("Tableau périodique",::home) {
            buttons(btn(if(compact) "Agrandir les cases" else "Vue entière",TOOL) { periodic(!compact) })
            val width=if(compact) max(px(16),(panel.width-panel.paddingLeft-panel.paddingRight)/18) else px(41)
            val box=LinearLayout(ime).apply { orientation=LinearLayout.VERTICAL }
            val rows=List(9) { newRow(box,if(compact) (h*6/9).coerceIn(22,31) else 39) }
            for(i in rows.indices) for(j in 1..18) {
                val e=elements.firstOrNull {
                    if(it.group==0) i==it.period+1 && j==(if(it.period==6) it.z-54 else it.z-86)
                    else it.period==i+1 && it.group==j
                }
                if(e==null) {
                    val stamp=if(j==3 && i==5) "＊" else if(j==3 && i==6) "⁑" else ""
                    rows[i].addView(label(stamp,10,c.muted).apply { setPadding(0,0,0,0);gravity=Gravity.CENTER },width,-1)
                } else {
                    val style=when(e.group) { 0,1,2->TOOL; 17,18->FUNCTION; else->LETTER }
                    rows[i].addView(ime.keyView(c,e.symbol,style,compact=true) {
                        page(e.name,{ periodic(compact) }) {
                            card("${e.z}   ${e.symbol}    ·    ${e.name}",true)
                            val family=if(e.group==0) (if(e.period==6) "Lanthanide" else "Actinide") else "Groupe ${e.group}"
                            card("Numéro atomique    ${e.z}\nPériode    ${e.period}     ·     $family\n"+
                                if(e.isotope) "Nombre de masse indicatif    ${e.unitMass}" else "Masse molaire ≈ ${e.unitMass} g/mol")
                            buttons(btn("Insérer ${e.symbol}",PRIMARY) { insert(e.symbol) })
                        }
                    }.apply {
                        if(compact) {
                            if(android.os.Build.VERSION.SDK_INT>=26) setAutoSizeTextTypeWithDefaults(0)
                            setPadding(0,0,0,0)
                            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                                minOf(px(13).toFloat(),width*.54f))
                        }
                        contentDescription=e.name+" · "+e.z
                    },width,-1)
                }
            }
            addView(HorizontalScrollView(ime).apply { addView(box);isScrollbarFadingEnabled=false },-1,-2)
        }
    }
    fun report(plot:GraphView) {
        safe {
            val (lo,hi)=plot.visibleX()
            val sections=study(plot.curve,lo,hi,plot.contact).map {
                Section(it.title.inVariable(plot.variable),it.detail.inVariable(plot.variable))
            }
            page("Étudier",close) {
                card(plot.title,true)
                note("Valeurs approchées · les intervalles ouverts excluent leurs bornes.")
                buttons(btn("Copier l’étude",TOOL) {
                    copy(plot.title+"\n\n"+sections.joinToString("\n\n") { it.title+"\n"+it.detail })
                },btn("Tangente",FUNCTION) { plot.showTangent=true;plot.invalidate();close() })
                sections.forEach { title(it.title);card(it.detail) }
            }
        }
    }
    fun graphTools(plot:GraphView) {
        fun back()=graphTools(plot)
        fun finish() { plot.invalidate();close() }
        page("Courbes",close) {
            buttons(btn(if(plot.showTangent) "Retirer tangente" else "Tangente",TOOL) {
                plot.showTangent=!plot.showTangent;finish()
            },btn("Aire",TOOL) {
                form("Aire sous f",listOf("De a" to "0","À b" to "2"),"Calcule et colore l’aire de f entre a et b.",::back,action="Calculer et colorier") {
                    integralResult(plot.curve,it[0],it[1],plot)
                }
            },btn("Valeurs",TOOL) {
                form("Tableau de valeurs",listOf("Début" to "−3","Pas" to "1","Lignes" to "7"),"Jusqu’à 60 lignes. Les colonnes suivent les courbes f, g et h.",::back,action="Afficher") {
                    val start=readNumber(it[0]);val step=readNumber(it[1]);val n=it[2].toInt()
                    require(n in 1..60 && step!=0.0)
                    val plots=plot.plots
                    Answer(plot.variable+plots.indices.joinToString("") { "\t${"fgh"[it]}(${plot.variable})" }+"\n"+(0 until n).joinToString("\n") { k->
                        val x=start+k*step
                        fmt(x)+plots.joinToString("") { p-> "\t"+fmt(p.second.at(x)) }
                    })
                }
            })
            buttons(btn("+ Courbe",PRIMARY) {
                require(plot.others.size<2) { "Trois courbes maximum. Retire une courbe pour en changer." }
                edit("Autre fonction",plot.variable,false,::back) {
                    val formula=graphFormula(it)
                    val other=graphCurve(formula,deg)
                    require(other.fixed || graphVariable(formula)==plot.variable) { "Utilise ${plot.variable} pour les courbes de ce graphe." }
                    plot.others.add(formula to other); plot.markers=emptyList();finish()
                }
            },btn("Intersections",FUNCTION) {
                val lines=plot.plots
                require(lines.size>1) { "Ajoute une deuxième courbe." }
                val hits=mutableListOf<Pair<Double,Double>>()
                val (lo,hi)=plot.visibleX()
                val text=mutableListOf<String>()
                for(i in lines.indices) for(j in i+1 until lines.size) {
                    val a=lines[i].second;val b=lines[j].second
                    val pts=intersections(a,b,lo,hi)
                    if(pts.isNotEmpty()) text.add("${"fgh"[i]} ∩ ${"fgh"[j]}")
                    for(x in pts) {
                        val y=a.at(x);hits.add(x to y);text.add("(${fmt(x)} ; ${fmt(y)})")
                    }
                }
                plot.markers=hits;plot.invalidate()
                result("Intersections",Answer(text.joinToString("\n").ifBlank { "Aucune intersection isolée détectée." },
                    "Recherche numérique sur les abscisses visibles, 40 points par paire au maximum."),::back)
            })
            buttons(btn("Exporter en PNG",ACTION) { exportGraph(ime,plot,c) },btn("Effacer les ajouts",ACTION) {
                plot.area=null;plot.markers=emptyList();plot.showTangent=false;plot.others.clear();finish()
            })
            note("Active Tangente puis touche la courbe f pour déplacer le point de contact.")
            plot.plots.forEachIndexed { i,p->
                note("${"fgh"[i]}(${plot.variable}) = ${p.first}",plot.inks[i])
                if(i>0) buttons(btn("Retirer ${"fgh"[i]}",ACTION) { plot.others.removeAt(i-1);plot.markers=emptyList();back() })
            }
            title("Exemples pour f")
            grid(listOf("sin(x)","x²−2","1/x"),3,FUNCTION) { plotFormula(it,false) }
        }
    }
}

