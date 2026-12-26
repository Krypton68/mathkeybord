package fr.mathkeyboard

import android.content.Context
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.*
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import kotlin.math.*

internal fun Context.dp(n: Int) = (resources.displayMetrics.density*n).roundToInt()
internal fun Context.picker() = getSystemService(InputMethodManager::class.java).showInputMethodPicker()
internal val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
internal fun hex(value:String) = Color.parseColor("#$value")

// The appearance preferences contain only the selected theme.
internal enum class ThemeMode(val title:String) { NIGHT("Nuit"), PAPER("Papier"), AUTO("Auto") }
internal fun Context.themeMode():ThemeMode {
    val name=getSharedPreferences("appearance",0).getString("mode",null)
    return ThemeMode.values().firstOrNull { it.name==name } ?: ThemeMode.NIGHT
}
internal fun Context.selectTheme(mode:ThemeMode) {
    getSharedPreferences("appearance",0).edit().putString("mode",mode.name).apply()
}
internal fun Context.palette():Palette {
    val light=when(themeMode()) {
        ThemeMode.NIGHT -> false
        ThemeMode.PAPER -> true
        ThemeMode.AUTO -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
    }
    return Palette(light)
}

internal class Palette(val light:Boolean) {
    private fun tone(day:String,night:String)=hex(if(light) day else night)
    val canvas=tone("E9EEF4","101722")
    val page=tone("F3F6FA","0E1520")
    val card=tone("FFFFFF","1C2737")
    val face=tone("FFFFFF","2B394D")
    val edge=tone("C5D0DC","111A28")
    val utility=tone("D7E1EC","202C3E")
    val text=tone("132238","F4F7FF")
    val muted=tone("415370","B6C6DB")
    val rule=tone("CFD9E5","344359")
    val accent=tone("006D61","69E5CB")
    val contrast=tone("FFFFFF","082B29")
    val accentBg=tone("C7EDE5","183D40")
    val accentText=tone("055F57","80E9D5")
    val mathBg=tone("E1E3FC","2C3050")
    val math=tone("443CA2","C3BDFF")
    val dangerBg=tone("F9DFE3","402831")
    val danger=tone("A12842","FFA2AF")
    val pressed=tone("AADFD7","3D656C")
}

internal fun rounded(color:Int, radius:Int) = GradientDrawable().apply {
    cornerRadius=radius.toFloat()
    setColor(color)
}

internal fun Context.tile(fill:Int, pressed:Int, radius:Int, edge:Int?=null):Drawable {
    val normal = if (edge==null) rounded(fill,radius) else
        LayerDrawable(arrayOf(rounded(edge,radius),rounded(fill,radius))).apply {
            setLayerInset(1,0,0,0,dp(1))
        }
    return StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed),rounded(pressed,radius))
        addState(intArrayOf(android.R.attr.state_focused),rounded(pressed,radius))
        addState(intArrayOf(),normal)
    }
}

internal enum class Icon(val title:String) {
    LEFT("Flèche gauche"), RIGHT("Flèche droite"), ENTER("Entrée"), BACK("Effacer un caractère"),
    UP("Majuscules"), CAPS_LOCK("Majuscules verrouillées"),
    WORLD("Changer de clavier"), TRASH("Tout effacer"),
    MOON("Activer le thème Nuit"), SUN("Activer le thème Papier"), 
    MIC("Saisie vocale"), CHECK("Terminé"), NEXT("Ouvrir"), MARK("MathKeyboard")
}

// A common optical size keeps system controls consistent across Android fonts.
internal class Glyph(context:Context,val symbol:Icon) : TextView(context) {
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap=Paint.Cap.ROUND; strokeJoin=Paint.Join.ROUND
        strokeWidth=1.85f; style=Paint.Style.STROKE
    }
    private val shape=Path()
    init { contentDescription=symbol.title }
    override fun onDraw(canvas: Canvas) {
        val scale = if(symbol==Icon.MARK) min(width,height)/24f
            else minOf(context.dp(23).toFloat(),height*.68f,width*.7f)/24f
        canvas.save()
        canvas.translate(width*.5f-12*scale,height*.5f-12*scale)
        canvas.scale(scale,scale)
        pen.color=currentTextColor
        fun line(x:Int,y:Int,u:Int,v:Int) = canvas.drawLine(x.toFloat(),y.toFloat(),u.toFloat(),v.toFloat(),pen)
        fun path(vararg points:Int) {
            shape.rewind()
            shape.moveTo(points[0].toFloat(),points[1].toFloat())
            for(i in 2 until points.size step 2) shape.lineTo(points[i].toFloat(),points[i+1].toFloat())
            canvas.drawPath(shape,pen)
        }
        when(symbol) {
            Icon.LEFT,Icon.RIGHT -> {
                if(symbol==Icon.RIGHT) canvas.scale(-1f,1f,12f,12f)
                line(4,12,20,12); path(10,6,4,12,10,18)
            }
            Icon.ENTER -> path(20,5,20,14,4,14,9,9,4,14,9,19)
            Icon.UP -> path(4,12,12,4,20,12,16,12,16,20,8,20,8,12,4,12)
            Icon.CAPS_LOCK -> {
                pen.style=Paint.Style.FILL
                path(3,12,12,3,21,12,17,12,17,17,7,17,7,12,3,12)
                canvas.drawRoundRect(7f,19f,17f,21.5f,1f,1f,pen)
                pen.style=Paint.Style.STROKE
            }
            Icon.BACK -> {
                path(2,12,8,5,22,5,22,19,8,19,2,12)
                line(12,9,18,15); line(12,15,18,9)
            }
            Icon.TRASH -> {
                line(3,6,21,6)
                path(9,6,9,3,15,3,15,6)
                path(5,6,6,21,18,21,19,6)
                line(10,10,10,17); line(14,10,14,17)
            }
            Icon.WORLD -> {
                pen.strokeWidth=1.6f
                canvas.drawCircle(12f,12f,9f,pen)
                canvas.drawOval(8f,3f,16f,21f,pen); line(3,12,21,12)
            }
            Icon.MIC -> {
                canvas.drawRoundRect(9f,2f,15f,14f,3f,3f,pen)
                canvas.drawArc(5f,4f,19f,18f,0f,180f,false,pen)
                line(12,18,12,22); line(9,22,15,22)
            }
            Icon.SUN -> {
                canvas.drawCircle(12f,12f,4f,pen)
                repeat(8) { line(12,2,12,4); canvas.rotate(45f,12f,12f) }
            }
            Icon.MOON -> {
                shape.rewind(); shape.moveTo(20.8f,14.1f)
                shape.cubicTo(13f,17f,7f,10f,10f,3f)
                shape.cubicTo(-1.5f,6f,2f,23f,14f,21f)
                shape.quadTo(19f,20f,20.8f,14.1f)
                canvas.drawPath(shape,pen)
            }
            Icon.NEXT -> path(10,6,16,12,10,18)
            Icon.CHECK -> path(4,12,10,18,20,6)
            Icon.MARK -> {
                pen.strokeWidth=2.2f
                path(14,6,6,6,12,12,6,18,18,18,18,16)
                pen.color=hex("CDC7FF"); pen.style=Paint.Style.FILL
                canvas.drawRoundRect(16f,4f,20f,8f,1.2f,1.2f,pen)
                pen.style=Paint.Style.STROKE
            }
        }
        canvas.restore()
    }
}
