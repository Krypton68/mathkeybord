package fr.mathkeyboard

import android.app.Activity
import android.content.*
import android.graphics.*
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*
import kotlin.math.*

class Setup : Activity() {
    private lateinit var screen: ScrollView
    private lateinit var form: LinearLayout
    private lateinit var field: EditText
    private lateinit var colors: Palette
    private lateinit var steps: LinearLayout
    private lateinit var microphone:TextView
    private val listener=SharedPreferences.OnSharedPreferenceChangeListener { _,name ->
        if(name=="mode") render()
    }

    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        form=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            val h=dp(maxOf(20,(resources.configuration.screenWidthDp-540)/2))
            setPadding(h,dp(18),h,dp(24))
        }
        screen=ScrollView(this).apply {
            if(Build.VERSION.SDK_INT>=29) isForceDarkAllowed=false
            isFillViewport=true
            addView(form)
            if(Build.VERSION.SDK_INT>=35) setOnApplyWindowInsetsListener { v,insets ->
                val safe=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(safe.left,safe.top,safe.right,safe.bottom)
                insets
            }
        }
        field=EditText(this).apply {
            hint="Écris ici…"
            textSize=20f
            minLines=2
            gravity=Gravity.TOP or Gravity.START
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setPadding(dp(16),dp(13),dp(16),dp(13))
        }
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        setContentView(screen)
        getSharedPreferences("appearance",0).registerOnSharedPreferenceChangeListener(listener)
        render()
    }
    override fun onDestroy() {
        getSharedPreferences("appearance",0).unregisterOnSharedPreferenceChangeListener(listener)
        super.onDestroy()
    }
    override fun onResume() { super.onResume(); refreshSteps() }
    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus && ::steps.isInitialized) refreshSteps()
    }

    private fun label(value:String,size:Int,tint:Int=colors.text,strong:Boolean=false)=TextView(this).apply {
        text=value; textSize=size.toFloat(); setTextColor(tint)
        if(strong) typeface=medium
        includeFontPadding=false
    }
    private fun section(name:String) {
        form.addView(label(name,17,strong=true).apply { setPadding(0,dp(23),0,dp(11)) })
    }
    private fun refreshSteps() {
        if(::microphone.isInitialized) microphone.text=if(hasMicPermission()) "Gérer l’accès au micro" else "Autoriser le micro"
        val ime=getSystemService(InputMethodManager::class.java)
        val enabled=ime.enabledInputMethodList.any { it.packageName==packageName }
        val selected=Settings.Secure.getString(contentResolver,Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')==packageName
        steps.removeAllViews()
        fun step(index:Int,title:String,done:Boolean,action:()->Unit) {
            val strip=LinearLayout(this).apply {
                gravity=Gravity.CENTER_VERTICAL
                setPadding(dp(14),dp(13),dp(14),dp(13))
                background=tile(colors.card,colors.pressed,dp(14))
                val icon=if(done) Glyph(this@Setup,Icon.CHECK) else label(index.toString(),15,strong=true)
                icon.gravity=Gravity.CENTER
                icon.background=rounded(if(done) colors.accentBg else colors.accent,dp(18))
                icon.setTextColor(if(done) colors.accentText else colors.contrast)
                addView(icon,dp(32),dp(32))
                addView(label(title,16,strong=true).apply { setPadding(dp(12),0,dp(6),0) },LinearLayout.LayoutParams(0,-2,1f))
                addView(Glyph(this@Setup,Icon.NEXT).apply { setTextColor(colors.muted) },dp(22),dp(22))
                contentDescription=if(done) "$title, étape terminée" else title
                isFocusable=true
                setOnClickListener { action() }
            }
            steps.addView(strip,LinearLayout.LayoutParams(-1,-2).apply { if(index==2) topMargin=dp(8) })
        }
        step(1, if(enabled) "Clavier activé" else "Activer le clavier",enabled) {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        step(2, if(selected) "MathKeyboard sélectionné" else "Choisir MathKeyboard",selected) { picker() }
    }
    @Suppress("DEPRECATION")
    private fun render() {
        colors=palette()
        val c=colors
        window.statusBarColor=c.page; window.navigationBarColor=c.page
        window.decorView.systemUiVisibility=if(c.light)
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or (if(Build.VERSION.SDK_INT>=26) View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0)
            else 0
        screen.setBackgroundColor(c.page)
        val keepFocus=field.hasFocus()
        val oldScroll=screen.scrollY
        form.removeAllViews()
        form.addView(LinearLayout(this).apply {
            gravity=Gravity.CENTER_VERTICAL
            addView(Glyph(this@Setup,Icon.MARK).apply {
                background=rounded(hex("192F40"),dp(14))
                setTextColor(hex("69E5CB"))
                importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
            },dp(48),dp(48))
            addView(label("MathKeyboard",27,strong=true).apply {
                letterSpacing=-0.04f; setPadding(dp(12),0,0,0)
            })
        })
        form.addView(Wave(this,c),-1,dp(84))
        steps=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        form.addView(steps)
        refreshSteps()
        section("Apparence")
        val chooser=LinearLayout(this).apply {
            setPadding(dp(4),dp(4),dp(4),dp(4))
            background=rounded(c.utility,dp(16))
        }
        for(mode in ThemeMode.values()) {
            val chosen=themeMode()==mode
            val option=label(mode.title,15,if(chosen)c.contrast else c.muted,true).apply {
                gravity=Gravity.CENTER
                isSelected=chosen
                isFocusable=true
                background=tile(if(chosen)c.accent else Color.TRANSPARENT,c.pressed,dp(12))
                setOnClickListener { selectTheme(mode) }
            }
            chooser.addView(option,LinearLayout.LayoutParams(0,dp(44),1f))
        }
        form.addView(chooser)
        section("Zone d’essai")
        field.setTextColor(c.text); field.setHintTextColor(c.muted)
        field.highlightColor=c.pressed
        field.background=rounded(c.card,dp(15)).apply { setStroke(dp(1),c.rule) }
        form.addView(field,-1,-2)
        form.addView(label("Dans ABC, maintiens le a pendant 0,75 seconde puis glisse vers @. Pour les accents, maintiens le e et choisis é, è, ê ou ë.",14,c.muted).apply {
            setPadding(dp(2),dp(10),0,dp(8))
        })
        form.addView(label("Dans MAT, tape x³−3x puis touche Graphe → Étudier. Le menu Courbes permet de comparer trois fonctions, de tracer une tangente et de calculer une aire.",14,c.muted).apply {
            setPadding(dp(2),dp(10),0,dp(8))
        })
        form.addView(label("Dans MAT → Outils, touche le niveau en haut à droite pour choisir tes raccourcis. Retrouve les équations, les sciences, les statistiques et les options de saisie.",14,c.muted).apply {
            setPadding(dp(2),dp(10),0,dp(24))
        })
        section("Saisie vocale")
        form.addView(label("Touche le micro à côté de Grec. Avec ABC, dicte un message. Avec MAT, essaie « x au carré plus un ». Le service vocal Android peut traiter ta voix en ligne. MathKeyboard ne conserve aucun enregistrement.",14,c.muted))
        microphone=keyView(c,if(hasMicPermission()) "Gérer l’accès au micro" else "Autoriser le micro",Style.TOOL) {
            if(!hasMicPermission()) askForMicrophone()
            else try {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:$packageName")))
            } catch(_:ActivityNotFoundException) {
                Toast.makeText(this,"Ouvre Paramètres → Applications → MathKeyboard.",Toast.LENGTH_LONG).show()
            }
        }
        form.addView(microphone,LinearLayout.LayoutParams(-1,dp(52)).apply { setMargins(0,dp(10),0,dp(15)) })
        form.addView(View(this).apply { setBackgroundColor(c.rule) },-1,dp(1))
        form.addView(label("La saisie manuelle et les calculs fonctionnent hors ligne. L’historique des calculs est désactivé par défaut. Tu peux le gérer dans Outils → Saisie → Historique.",14,c.muted).apply {
            setPadding(dp(2),dp(16),0,0)
        })
        if(keepFocus) field.requestFocus()
        screen.post { screen.scrollTo(0,oldScroll) }
    }
}

// A sine curve drawn on a dotted grid, shared by both palettes.
private class Wave(ctx:Context,val c:Palette):View(ctx) {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas:Canvas) {
        val unit=height/84f
        val w=width/unit
        canvas.save()
        canvas.scale(unit,unit)
        paint.color=c.rule
        for(i in 0..(w/12).toInt()) for(j in 1..6)
            canvas.drawCircle(2+i*12f,j*12f,1f,paint)
        fun plot(color:Int,amplitude:Float,phase:Float) {
            val path=Path()
            fun y(x:Float)=42+amplitude*sin(2*PI.toFloat()*(x/w*1.35f+phase))
            for(i in 0..240) {
                val x=w*i/240
                if(i==0) path.moveTo(x,y(x)) else path.lineTo(x,y(x))
            }
            paint.color=color; paint.strokeWidth=2f; paint.style=Paint.Style.STROKE
            canvas.drawPath(path,paint)
            paint.style=Paint.Style.FILL
            val x=w*(.75f-phase)/1.35f
            canvas.drawCircle(x,y(x),4f,paint)
        }
        plot(c.math,15f,-.15f)
        plot(c.accent,25f,.40f)
        canvas.restore()
    }
}
