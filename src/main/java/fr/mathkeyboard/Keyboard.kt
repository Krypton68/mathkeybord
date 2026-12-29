package fr.mathkeyboard

import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.*
import android.view.inputmethod.*
import android.widget.*
import fr.mathkeyboard.Style.*

class Keyboard : InputMethodService() {
    private lateinit var panel: KeyboardPanel
    private lateinit var colors: Palette
    private var mode="ABC"
    private var upperGreek=false
    private var shift=ShiftState.LOWER
    private var category=matPlus.keys.first()
    private var degrees=false
    private var graph:String?=null
    private var proposedGraph:String?=null
    private var studyNext=false
    private var compact=false
    private var fraction=FractionPart.NONE
    private var heightKey=44
    private lateinit var microphone:TextView
    private var voice:VoicePanel?=null
    private var cancelClear:(()->Unit)?=null
    internal val backspace=BackspaceRepeat()
    private fun stopInputActions() {
        if(::panel.isInitialized) panel.cancelVariants()
        backspace.stop()
        cancelClear?.invoke()
        voice?.close()
    }
    override fun onEvaluateFullscreenMode()=false
    override fun onCreateInputView(): View {
        stopInputActions()
        panel=KeyboardPanel(this).apply {
            orientation=LinearLayout.VERTICAL
            if (android.os.Build.VERSION.SDK_INT>=29) isForceDarkAllowed=false
        }
        draw()
        return panel
    }
    override fun onStartInput(info:EditorInfo, restarting:Boolean) {
        stopInputActions()
        super.onStartInput(info,restarting)
        graph=null
        proposedGraph=null
        if (!restarting) {
            fraction=FractionPart.NONE
            mode=when(info.inputType and InputType.TYPE_MASK_CLASS) {
                InputType.TYPE_CLASS_NUMBER,InputType.TYPE_CLASS_PHONE,InputType.TYPE_CLASS_DATETIME -> "123"
                else -> "ABC"
            }
            shift=ShiftState.LOWER
        }
        if (::panel.isInitialized) draw()
    }
    override fun onStartInputView(info:EditorInfo, restarting:Boolean) {
        super.onStartInputView(info,restarting)
        if (::panel.isInitialized && colors.light!=palette().light) draw()
    }
    private fun insert(s:String) { currentInputConnection?.commitText(s,1) }
    internal fun voiceTarget(math:Boolean=false,receive:((String,Boolean)->Unit)?=null) {
        panel.cancelVariants()
        microphone.visibility=if(receive!=null && !privateField()) View.VISIBLE else View.GONE
        microphone.setOnClickListener(null)
        if(receive==null) return
        microphone.setOnClickListener {
            if(voice!=null || privateField()) return@setOnClickListener
            panel.cancelVariants()
            val target=currentInputConnection ?: return@setOnClickListener
            if(!hasMicPermission()) { askForMicrophone(); return@setOnClickListener }
            val session=VoicePanel(this,panel,colors,heightKey,math) { text,asMath ->
                voice=null
                if(text!=null && currentInputConnection===target && !privateField()) receive(text,asMath)
            }
            voice=session
            session.open()
        }
    }
    private fun dictate(text:String,math:Boolean) {
        val ic=currentInputConnection ?: return
        val value=when {
            compact && fraction!=FractionPart.NONE -> {
                if(text.any { it !in "0123456789+−()xn" }) {
                    Toast.makeText(this,"Utilise Fraction pour une formule complète.",Toast.LENGTH_LONG).show()
                    return
                }
                text.map { fractionKey(fraction,it) }.joinToString("")
            }
            math -> text
            else -> spacedDictation(text,ic.getTextBeforeCursor(1,0)?.lastOrNull(),ic.getTextAfterCursor(1,0)?.firstOrNull())
        }
        insert(value)
    }
    private fun row(parent:LinearLayout=panel, height:Int=heightKey) =
        LinearLayout(this).also { parent.addView(it,-1,dp(height)) }

    private fun LinearLayout.key(s:String, style:Style=LETTER, weight:Float=1f, icon:Icon?=null,
                                 desc:String?=null, click:()->Unit={ insert(s) }) {
        addView(keyView(colors,s,style,icon,desc,heightKey<39,click),LinearLayout.LayoutParams(0,-1,weight))
    }

    private fun draw() {
        stopInputActions()
        panel.removeAllViews()
        colors=palette()
        panel.setBackgroundColor(colors.canvas)
        val config=resources.configuration
        val rows=when(mode) {
            "MAT" -> if(fraction==FractionPart.NONE) 9 else if(compact) 7 else 10
            "MAT+", "123" -> 7
            else -> 6
        }
        val landscape=config.screenWidthDp>config.screenHeightDp
        val budget=if(landscape) config.screenHeightDp*0.68 else config.screenHeightDp*0.55
        heightKey=((budget-10)/rows).toInt().coerceIn(28,if(rows>=9) 46 else 50)
        row(height=minOf(heightKey,46)).apply {
            for (m in listOf("ABC","123","MAT","MAT+","Grec")) {
                key(m,if(mode==m) SELECTED else TAB,if(m=="MAT+") 1.16f else 1f) {
                    graph=null; proposedGraph=null; fraction=FractionPart.NONE; mode=m; draw()
                }
            }
            microphone=keyView(colors,"",TOOL,Icon.MIC,compact=heightKey<39) {}
            addView(microphone,LinearLayout.LayoutParams(0,-1,.98f))
            if(graph!=null || proposedGraph!=null) voiceTarget()
            else voiceTarget(mode in listOf("MAT","MAT+","Grec","123"),::dictate)
            key("",TAB,.83f,if(colors.light) Icon.MOON else Icon.SUN) {
                selectTheme(if(colors.light) ThemeMode.NIGHT else ThemeMode.PAPER)
                draw()
            }
            if(mode!="MAT") trashKey(.86f)
            key("",TAB,.83f,Icon.WORLD) { picker() }
        }
        when(mode) {
            "MAT" -> { calculator(); return }
            "MAT+" -> symbols()
            "Grec" -> greek()
            else -> letters()
        }
        (panel.getChildAt(panel.childCount-1) as LinearLayout).apply {
            character(".",ACTION)
            backspaceKey()
        }
        spaceRow()
    }
    private fun LinearLayout.trashKey(weight:Float=1.4f) {
        key("",DANGER,weight,Icon.TRASH) { confirmClear() }
    }
    // Both rightmost keys occupy 1/7 of their row, regardless of its key count.
    private fun LinearLayout.endWeight():Float =
        (0 until childCount).sumOf { (getChildAt(it).layoutParams as LinearLayout.LayoutParams).weight.toDouble() }.toFloat()/6f

    private fun LinearLayout.backspaceKey() {
        key("",DELETE,endWeight(),Icon.BACK) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) }
    }
    // Keep the prompt inside the keyboard and preserve the current tool and cursor on cancel.
    internal fun confirmClear(clearTool:(()->Unit)?=null) {
        if(cancelClear!=null || voice!=null) return
        val target=currentInputConnection
        if(clearTool==null && target==null) return
        panel.cancelVariants()
        backspace.stop()
        val saved=List(panel.childCount) { panel.getChildAt(it) }
        val height=saved.sumOf { it.layoutParams.height.coerceAtLeast(0) }
        val prompt=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            gravity=Gravity.CENTER
            setPadding(dp(18),0,dp(18),0)
        }
        fun dismiss(confirmed:Boolean) {
            if(prompt.parent!==panel) return
            cancelClear=null
            panel.removeView(prompt)
            saved.forEach { panel.addView(it) }
            if(!confirmed || currentInputConnection!==target) return
            if(clearTool!=null) clearTool() else if(target!=null) clearAll(target)
        }
        val compact=height<dp(230)
        val size=dp(if(compact) 34 else 50)
        prompt.addView(Glyph(this,Icon.TRASH).apply {
            background=rounded(colors.dangerBg,size/2)
            setTextColor(colors.danger)
            importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
        },size,size)
        prompt.addView(TextView(this).apply {
            text=if(clearTool==null) "Effacer tout le texte ?" else "Vider ce champ ?"
            typeface=medium
            textSize=if(compact) 17f else 20f
            setTextColor(colors.text)
            gravity=Gravity.CENTER
            setPadding(0,dp(if(compact) 5 else 14),0,dp(5))
            accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
        },-1,-2)
        prompt.addView(TextView(this).apply {
            text=if(clearTool==null) "Toutes les lignes du champ actif seront supprimées."
                else "Seule la valeur en cours sera effacée."
            textSize=14f
            setTextColor(colors.muted)
            gravity=Gravity.CENTER
            setPadding(0,0,0,dp(if(compact) 8 else 20))
        },-1,-2)
        row(prompt,maxOf(44,heightKey)).apply {
            key("Annuler",ACTION) { dismiss(false) }
            key("Tout effacer",DANGER) { dismiss(true) }
        }
        panel.removeAllViews()
        panel.addView(prompt,-1,height)
        cancelClear={ dismiss(false) }
    }

    private fun clearAll(ic:InputConnection) {
        // Select in the host app. Never copy the field into the keyboard or clipboard.
        val cleared=try {
            ic.beginBatchEdit()
            try {
                ic.finishComposingText()
                // Some editors only implement surrounding deletion. Leave headroom
                // for implementations adding the cursor offset to the requested length.
                val ready=ic.performContextMenuAction(android.R.id.selectAll) ||
                    ic.deleteSurroundingText(Int.MAX_VALUE/2,Int.MAX_VALUE/2)
                ready && ic.commitText("",1)
            } finally { ic.endBatchEdit() }
        } catch(_:RuntimeException) { false }
        if(!cleared) {
            Toast.makeText(this,"Impossible de vider ce champ dans cette application.",Toast.LENGTH_SHORT).show()
        } else if(currentInputConnection===ic && fraction!=FractionPart.NONE) {
            fraction=FractionPart.NONE
            draw()
        }
    }
    private fun spaceRow() {
        // The two arrows together balance Enter so the space bar stays centered.
        row(height=heightKey+heightKey/4).apply {
            key("",ACTION,1f,Icon.LEFT) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT) }
            key("",ACTION,1f,Icon.RIGHT) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT) }
            key("Espace",SPACE,10f) { insert(" ") }
            key("",TOOL,endWeight(),Icon.ENTER) {
                if(!sendDefaultEditorAction(true)) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
            }
        }
    }
    private fun insertBars(bar:String) {
        val ic=currentInputConnection ?: return
        val selected=if(privateField()) null else ic.getSelectedText(InputConnection.GET_TEXT_WITH_STYLES)
        ic.beginBatchEdit()
        try {
            if(!selected.isNullOrEmpty()) {
                ic.commitText(android.text.TextUtils.concat(bar,selected,bar),1)
            } else if(ic.commitText(bar,0)) {
                // Commit the closing bar first, then the opening one at the same
                // position. This works even if the editor refuses text extraction.
                ic.commitText(bar,1)
            }
        } finally {
            ic.endBatchEdit()
        }
    }
    private fun LinearLayout.character(label:String,style:Style=LETTER,latin:Boolean=false,weight:Float=1f) {
        fun type(value:String) {
            val bars=mathBars[value]
            if(bars!=null) insertBars(bars.symbol) else insert(value)
            if(latin && shift==ShiftState.ONCE && value.first().isLetter()) {
                shift=ShiftState.LOWER
                draw()
            }
        }
        key(label,style,weight) { type(label) }
        val surprise=if(!latin) null else when(label.lowercase()) {
            "f" -> Surprise.HINT
            "o" -> Surprise.EGG
            else -> null
        }
        panel.bind(getChildAt(childCount-1),label,colors,::type,surprise,math=mode=="MAT")
    }
    private fun letters() {
        val abc=mode=="ABC"
        val lines=if(abc) listOf("1234567890","azertyuiop","qsdfghjklm","'wxcvbn")
            else listOf("1234567890","@#€%&*+-=/","()[]{}±×÷","_~£$<>|°\"\\","«»…^`¥©®")
        for(line in lines) row().apply {
            if(abc && line==lines.last()) addShiftKey(colors,shift,1.4f,heightKey<39) { shift=it;draw() }
            for(c in line) {
                val s=if(shift==ShiftState.LOWER) c.toString() else c.uppercase()
                character(s,if(abc && c.isDigit()) ACCENT else LETTER,abc)
            }
        }
    }
    private fun greek() {
        row().apply {
            key("αβγ   Minuscules",if(!upperGreek) TOOL else ACTION) { upperGreek=false; draw() }
            key("ΑΒΓ   Majuscules",if(upperGreek) TOOL else ACTION) { upperGreek=true; draw() }
        }
        val name = if (upperGreek) "Grec majuscule" else "Grec minuscule"
        val letters=catalog.getValue(name).split(" ")
        for(group in letters.chunked(letters.size/3)) row().apply {
            for(letter in group) character(letter)
        }
    }
    private fun symbols() {
        row().apply {
            for(name in matPlus.keys) {
                key(name,if(name==category) PRIMARY else ACTION) {
                    if(category!=name) {
                        category=name
                        draw()
                    }
                }
                getChildAt(childCount-1).isSelected=name==category
            }
        }
        for(line in matPlus.getValue(category)) row().apply {
            for(item in line) {
                if(item=="=") {
                    character(item,OPERATOR)
                    continue
                }
                key(item,if(item.length>=5) FUNCTION else LETTER)
                getChildAt(childCount-1).setOnLongClickListener { favorite(item);true }
            }
        }
    }
    private fun calculateAtCursor() {
        if(privateField()) {
            Toast.makeText(this,"Calcul indisponible dans ce champ privé.",Toast.LENGTH_SHORT).show()
            return
        }
        val connection=currentInputConnection ?: return
        if (!connection.getSelectedText(0).isNullOrEmpty()) {
            Toast.makeText(this,"Placez le curseur après le calcul.",Toast.LENGTH_SHORT).show()
            return
        }
        val before=connection.getTextBeforeCursor(161,0)?.toString().orEmpty()
        val suffix=calculationSuffix(before,degrees)
        if (suffix==null) {
            Toast.makeText(this,"Exemple de calcul sans espaces : 2×(3+4)",Toast.LENGTH_SHORT).show()
        } else {
            if(!noHistory()) recordMath(before.takeLastWhile { !it.isWhitespace() && it !in "=:;" }+suffix)
            insert(suffix)
        }
    }
    private fun fractionPad() {
        val top=fraction==FractionPart.TOP
        row().apply {
            if(top) key("Dénominateur ↓",TOOL,2f) {
                insert("⁄")
                fraction=FractionPart.BOTTOM
                draw()
            }
            key(if(top) "Quitter" else "Terminé",if(top) ACTION else PRIMARY) {
                fraction=FractionPart.NONE
                draw()
            }
        }
        val lines=listOf("789+","456−","123(","0xtn)")
        for(line in lines) row().apply {
            for(c in line) key(fractionKey(fraction,c),if(c.isDigit()) LETTER else OPERATOR)
            if(line==lines.last()) {
                trashKey()
                backspaceKey()
            }
        }
        spaceRow()
    }
    override fun onWindowHidden() {
        stopInputActions()
        super.onWindowHidden()
    }
    override fun onFinishInputView(finishingInput:Boolean) {
        stopInputActions()
        super.onFinishInputView(finishingInput)
    }
    override fun onDestroy() {
        stopInputActions()
        super.onDestroy()
    }
    override fun onFinishInput() {
        stopInputActions()
        if(::panel.isInitialized) panel.removeAllViews()
        graph=null
        proposedGraph=null
        super.onFinishInput()
    }
    private fun privateField():Boolean {
        val type=currentInputEditorInfo?.inputType ?: 0
        return when(type and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_TEXT -> (type and InputType.TYPE_MASK_VARIATION) in listOf(
                InputType.TYPE_TEXT_VARIATION_PASSWORD,InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
            InputType.TYPE_CLASS_NUMBER -> (type and InputType.TYPE_MASK_VARIATION)==InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }
    private fun noHistory()=privateField() ||
        ((currentInputEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)!=0
    private fun formulaText():String {
        if(privateField()) return ""
        val ic=currentInputConnection ?: return ""
        val selected=ic.getSelectedText(0)
        return if(!selected.isNullOrEmpty()) selected.take(801).toString()
        else ic.getTextBeforeCursor(801,0)?.toString()?.substringAfterLast('\n').orEmpty()
    }
    private fun lab(back:()->Unit=::draw)=Lab(this,panel,heightKey,colors,degrees,noHistory(),
        ::formulaText,back,::insert) { formula,study ->
        graphCurve(formula,degrees)
        graph=formula
        studyNext=study
        draw()
    }
    private fun showGraph() {
        val raw=formulaText()
        try {
            val formula=if(raw.isBlank()) "sin(x)" else graphFormula(raw)
            graphCurve(formula,degrees)
            graph=formula
        } catch (_:IllegalArgumentException) {
            proposedGraph=graphSuggestion(raw,degrees)
            if(proposedGraph==null) {
                Toast.makeText(this,"Utilise une seule variable, x ou t. Essaie x²−2 ou sin(t).",Toast.LENGTH_LONG).show()
                return
            }
        }
        draw()
    }
    private fun graphSuggestionPanel(formula:String) {
        fun message(label:String,size:Float,color:Int,rows:Int) {
            panel.addView(TextView(this).apply {
                text=label
                textSize=size
                if(size>=17) typeface=medium
                gravity=Gravity.CENTER
                setTextColor(color)
                setPadding(dp(12),0,dp(12),0)
            },-1,dp(heightKey*rows))
        }
        val variable=graphVariable(formula)
        message("Tu voulais écrire la lettre $variable ?",18f,colors.text,2)
        message("Le signe × sert à multiplier. Il manque un nombre ou une lettre après ce signe.",15f,colors.muted,2)
        val preview=TextView(this).apply {
            text="f($variable) = $formula"
            isSingleLine=true
            textSize=20f
            typeface=medium
            gravity=Gravity.CENTER
            setTextColor(colors.accent)
            setPadding(dp(12),0,dp(12),0)
        }
        panel.addView(HorizontalScrollView(this).apply {
            isFillViewport=true
            background=rounded(colors.card,dp(12))
            addView(preview,-2,-1)
        },-1,dp(heightKey*2))
        message("Le tracé laisse ton texte intact.",13f,colors.muted,1)
        row().apply {
            key("Retour",ACTION) { proposedGraph=null; draw() }
            key("Tracer avec $variable",PRIMARY,1.6f) {
                proposedGraph=null
                graph=formula
                draw()
            }
        }
    }
    private fun graphPanel(formula:String,reopenOrder:Int?=null,limits:Boolean=false) {
        val base=graphCurve(formula,degrees)
        val plot=GraphView(this,colors,base,formula,degrees)
        row().apply {
            addView(TextView(this@Keyboard).apply {
                text=plot.title
                typeface=medium
                gravity=Gravity.CENTER_VERTICAL
                setTextColor(colors.accent)
                textSize=17f
                setPadding(dp(9),0,dp(6),0)
                isSingleLine=true
                ellipsize=android.text.TextUtils.TruncateAt.END
            },LinearLayout.LayoutParams(0,-1,3.8f))
            key(if(degrees) "DEG" else "RAD",ACTION,1.15f) { degrees=!degrees; draw() }
            key("Ajuster",TOOL,1.5f,desc="Ajuster la hauteur du graphe") { plot.fitHeight() }
        }
        panel.addView(plot,LinearLayout.LayoutParams(-1,dp(heightKey*5)).apply {
            setMargins(dp(2),0,dp(2),0)
        })
        row().apply {
            key("−",ACTION,desc="Dézoomer") { plot.magnify(0.5) }
            key("+",ACTION,desc="Zoomer") { plot.magnify(2.0) }
            key("Recentrer",ACTION,2f) { plot.reset() }
            key("Retour",PRIMARY,1.7f) { graph=null; draw() }
        }
        fun backToGraph():()->Unit {
            val views=(1 until panel.childCount).map { panel.getChildAt(it) }
            return {
                panel.removeViews(1,panel.childCount-1)
                views.forEach { panel.addView(it) }
            }
        }
        row().apply {
            key("Tableau de variation",TOOL,2.4f) {
                val (lo,hi)=plot.visibleX()
                showTable(base,lo,hi,0,backToGraph())
            }
            key("Étudier",FUNCTION,1.12f) { lab(backToGraph()).report(plot) }
            key("Courbes",FUNCTION,1.22f) { lab(backToGraph()).graphTools(plot) }
        }
        if(reopenOrder!=null) {
            val (lo,hi)=plot.visibleX()
            showTable(base,lo,hi,reopenOrder,backToGraph(),limits)
        } else if(studyNext) { studyNext=false;lab(backToGraph()).report(plot) }
    }
    private fun showTable(base:Expression,lo:Double,hi:Double,order:Int,back:()->Unit,limits:Boolean=false) {
        val variable=graphVariable(graph.orEmpty())
        panel.removeViews(1,panel.childCount-1)
        row().apply {
            addView(TextView(this@Keyboard).apply {
                text=if(base.trig && resources.configuration.screenWidthDp<355) "Variations" else "Tableau de variation"
                typeface=medium; textSize=16f
                setTextColor(colors.text)
                gravity=Gravity.CENTER_VERTICAL
                setPadding(dp(7),0,0,0)
            },LinearLayout.LayoutParams(0,-1,2.4f))
            if(base.trig) key(if(degrees) "DEG" else "RAD",TOOL,.78f) {
                degrees=!degrees
                panel.removeViews(1,panel.childCount-1)
                graphPanel(graph!!,order,limits)
            }
            key("‹ Graphe",ACTION,1f,click=back)
        }
        row().apply {
            for(i in 0..2) key(functionNames[i]+"($variable)",if(i==order) PRIMARY else ACTION) {
                showTable(base,lo,hi,i,back,limits)
            }
            key(if(limits) "✓ Limites" else "Avec limites",if(limits) FUNCTION else TOOL,1.56f,
                desc=if(limits) "Masquer les limites" else null) {
                showTable(base,lo,hi,order,back,!limits)
            }
        }
        val table=try {
            variation(base,order,lo,hi,limits)
        } catch(e:IllegalArgumentException) {
            panel.addView(TextView(this).apply {
                text=e.message
                setTextColor(colors.muted)
                gravity=Gravity.CENTER
                textSize=15f
            },-1,dp(heightKey*6))
            return
        }
        val expression=TextView(this).apply {
            text="${functionNames[order]}($variable) = ${table.formula.inVariable(variable)}"
            typeface=medium; textSize=17f; isSingleLine=true
            setTextColor(colors.accent)
            gravity=Gravity.CENTER_VERTICAL
            setPadding(dp(8),0,dp(8),0)
        }
        panel.addView(HorizontalScrollView(this).apply {
            addView(expression,-2,-1)
            isScrollbarFadingEnabled=false
        },-1,dp(heightKey))
        val available=panel.width.takeIf { it>0 } ?: resources.displayMetrics.widthPixels
        val viewport=available-panel.paddingLeft-panel.paddingRight-dp(4)
        val grid=VariationView(this,colors,table,order,viewport,variable)
        val scroller=HorizontalScrollView(this).apply {
            addView(grid,grid.naturalWidth,-1)
            isScrollbarFadingEnabled=false
            background=rounded(colors.card,dp(12))
            clipToOutline=true
            setOnScrollChangeListener { _,x,_,_,_ -> grid.offset=x }
        }
        panel.addView(scroller,LinearLayout.LayoutParams(-1,dp(heightKey*4)).apply {
            setMargins(dp(2),0,dp(2),0)
        })
        panel.addView(TextView(this).apply {
            val note=if(grid.naturalWidth>viewport+1) " · Glisse ↔" else ""
            val info=when {
                table.uncertain -> "Limites approchées · ? = incertaine"
                base.trig && degrees -> "Degrés · touche DEG pour les radians"
                base.hasLog -> "log en base 10 · ln en base e"
                limits && !table.global -> "Intervalle visible · limites approchées"
                limits && null !in table.signs -> "Limites et valeurs approchées"
                else -> "Valeurs approchées · ND = non défini"
            }
            text=info+note
            textSize=12f
            setTextColor(colors.muted)
            gravity=Gravity.CENTER
        },-1,dp(heightKey))
    }
    private fun calculator() {
        proposedGraph?.let { graphSuggestionPanel(it); return }
        graph?.let { graphPanel(it); return }
        val inFraction=fraction!=FractionPart.NONE
        if(inFraction && compact) { fractionPad(); return }
        row().apply {
            if(inFraction) {
                val top=fraction==FractionPart.TOP
                key(if(top) "Numérateur → Dénominateur" else "Terminer le dénominateur",TOOL,3f) {
                    insert(if(top) FormulaStage.DENOMINATOR.text else FormulaStage.END.text)
                    fraction=if(top) FractionPart.BOTTOM else FractionPart.NONE
                    draw()
                }
                key("Quitter",ACTION) { fraction=FractionPart.NONE; draw() }
            } else {
                key(if(degrees) "DEG" else "RAD",ACTION) { degrees=!degrees; draw() }
                key("Fraction",ACTION,1.7f) {
                    compact=false
                    insert(FormulaStage.START.text)
                    fraction=FractionPart.TOP
                    draw()
                }
                key("³⁄₄",ACTION,desc="Fraction compacte") { compact=true; fraction=FractionPart.TOP; draw() }
                key("Graphe",FUNCTION,1.55f) { showGraph() }
                key("Calculer",PRIMARY,1.8f) { calculateAtCursor() }
            }
        }
        if(inFraction) row().apply {
            for(s in mathVariables+listOf("x²","n","a","b","θ")) key(s,TOOL)
        }
        row().apply {
            for ((n,digit) in superscripts.withIndex()) key(digit.toString(),POWER,desc="Exposant $n")
        }
        for((i,line) in mathRows.withIndex()) row().apply {
            for(s in line.split(" ")) {
                val style=when {
                    i==0 -> FUNCTION
                    s in "0123456789,." -> LETTER
                    s in "πe" -> FUNCTION
                    else -> OPERATOR
                }
                when(s) {
                    "=" -> character(s,style,weight=2f)
                    "(",")" -> character(s,style)
                    else -> key(s,style) { insert(mathToken(s)) }
                }
            }
            if(i==0 && !inFraction) for(v in mathVariables) key(v,TOOL)
            if(i==mathRows.lastIndex) {
                if(!inFraction) key("Outils",TOOL,1.55f) { lab().home() }
                trashKey()
                backspaceKey()
            }
        }
        spaceRow()
    }
}
