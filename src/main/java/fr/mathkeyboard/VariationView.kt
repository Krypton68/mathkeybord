package fr.mathkeyboard

import android.content.Context
import android.graphics.*
import android.view.View
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.*

internal val functionNames=listOf("f","f′","f″","f‴")

/** One shared abscissa per column. Long tables pan horizontally under the fixed row titles. */
internal class VariationView(
    context:Context, private val colors:Palette, private val table:Variation,
    private val order:Int, private val viewport:Int, private val variable:String
): View(context) {
    private val d=resources.displayMetrics.density
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface=medium
        textAlign=Paint.Align.CENTER
        strokeCap=Paint.Cap.ROUND
    }
    private val normal=DecimalFormat("0.###",DecimalFormatSymbols(Locale.FRANCE))
    private val small=DecimalFormat("0.##E0",DecimalFormatSymbols(Locale.FRANCE))
    private fun fmt(v:Double)=when {
        v==Double.POSITIVE_INFINITY -> "+∞"
        v==Double.NEGATIVE_INFINITY -> "−∞"
        v.isNaN() -> "?"
        abs(v)<1e-12 -> "0"
        abs(v)>=10000 || abs(v)<0.001 -> small.format(v)
        else -> normal.format(v)
    }.replace('-','−')
    private val stub=48*d
    private val pad=30*d
    private fun Bound.displayValue()=if(x.isInfinite()) fromLeft ?: fromRight ?: Double.NaN else value
    private fun limitWidth(value:Double):Float {
        p.textSize=14*d
        return p.measureText(fmt(value)).coerceAtMost(48*d)
    }
    private fun space(node:Bound,limit:Double?):Float {
        if(node.excluded && limit!=null) return limitWidth(limit)+15*d
        p.textSize=14*d
        return (p.measureText(fmt(node.displayValue()))/2+5*d).coerceIn(18*d,33*d)
    }
    private val startSpace=table.bounds.map { space(it,it.fromRight) }
    private val endSpace=table.bounds.map { space(it,it.fromLeft) }
    private val slot=max(max(86*d,(viewport-stub-2*pad)/table.signs.size),
        table.signs.indices.maxOf { startSpace[it]+endSpace[it+1]+32*d })
    val naturalWidth=max(viewport,(stub+pad*2+slot*table.signs.size).roundToInt())
    // HorizontalScrollView measures its child with an unspecified width.
    override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int) {
        setMeasuredDimension(resolveSize(naturalWidth,widthMeasureSpec),getDefaultSize(suggestedMinimumHeight,heightMeasureSpec))
    }
    var offset=0
        set(value) { field=value; invalidate() }

    init {
        contentDescription=buildString {
            append("Variations de ${functionNames[order]}. ")
            for((i,sign) in table.signs.withIndex()) {
                val a=table.bounds[i]; val b=table.bounds[i+1]
                append("De ${fmt(a.x)} à ${fmt(b.x)}, ")
                append(when(sign) { 1->"croissante"; -1->"décroissante"; 0->"constante"; else->"non définie" })
                append(". ")
                if(table.limits && sign!=null) {
                    a.fromRight?.let { append("Limite au début ${fmt(it)}. ") }
                    b.fromLeft?.let { append("Limite à la fin ${fmt(it)}. ") }
                }
                if(b.excluded) append("Valeur interdite en ${fmt(b.x)}. ")
            }
        }
    }

    private fun Canvas.label(text:String,x:Float,y:Float,color:Int,size:Float,maxW:Float=56*d) {
        p.color=color
        p.textSize=size*d
        val w=p.measureText(text)
        if(w>maxW) p.textSize*=maxW/w
        drawText(text,x,y-(p.descent()+p.ascent())/2,p)
    }
    private fun Canvas.line(x1:Float,y1:Float,x2:Float,y2:Float,color:Int,thick:Float=1f) {
        p.color=color; p.strokeWidth=thick*d
        drawLine(x1,y1,x2,y2,p)
    }
    private fun stationary(i:Int,s:Int)=table.bounds[i].value.isFinite() &&
        table.signs.getOrNull(i-1)==s && table.signs.getOrNull(i)==s

    override fun onDraw(canvas:Canvas)=with(canvas) {
        val h=this@VariationView.height.toFloat()
        val w=this@VariationView.width.toFloat()
        val first=stub+pad
        drawColor(colors.card)
        p.color=colors.utility
        drawRect(0f,0f,w,h*.24f,p)
        for((i,s) in table.signs.withIndex()) {
            val x=first+i*slot
            val mid=x+slot*.5f
            if(s==null) {
                p.color=colors.dangerBg
                drawRect(x,h*.24f,x+slot,h,p)
                label("ND",mid,h*.36f,colors.danger,12f)
                label("ND",mid,h*.74f,colors.danger,13f)
                continue
            }
            val color=when(s) { 1 -> colors.accent; -1 -> colors.math; else -> colors.muted }
            label(when(s) { 1->"+"; -1->"−"; else->"0" },mid,h*.36f,color,19f)
            val a=x+startSpace[i]; val b=x+slot-endSpace[i+1]
            val y1=h*(.74f+s*(if(stationary(i,s)) .012f else .114f))
            val y2=h*(.74f-s*(if(stationary(i+1,s)) .012f else .114f))
            line(a,y1,b,y2,color,2.1f)
            val angle=atan2(y2-y1,b-a)
            for(delta in listOf(-.55f,.55f)) {
                line(b,y2,b-8*d*cos(angle+delta),y2-8*d*sin(angle+delta),color,2.1f)
            }
        }
        for((i,node) in table.bounds.withIndex()) {
            val x=first+i*slot
            val previous=table.signs.getOrNull(i-1)
            val next=table.signs.getOrNull(i)
            val level=when {
                previous==1 && next==-1 || previous==null && next==-1 || previous==1 && next==null -> .585f
                previous==-1 && next==1 || previous==null && next==1 || previous==-1 && next==null -> .895f
                else -> .74f
            }
            label(fmt(node.x),x,.12f*h,colors.text,14f)
            if(node.excluded) {
                for(side in listOf(-2f,2f)) line(x+side*d,.25f*h,x+side*d,h-2*d,colors.danger,1.3f)
                // A finite limit does not fill the hole. Each branch retains its own label.
                node.fromLeft?.let {
                    label(fmt(it),x-9*d-limitWidth(it)/2,h*(.74f-.155f*(previous ?: 0)),colors.text,14f,48*d)
                }
                node.fromRight?.let {
                    label(fmt(it),x+9*d+limitWidth(it)/2,h*(.74f+.155f*(next ?: 0)),colors.text,14f,48*d)
                }
            } else if(node.x.isInfinite()) {
                if(node.fromLeft!=null || node.fromRight!=null)
                    label(fmt(node.displayValue()),x,level*h,colors.text,14f)
            } else {
                if(node.slope==0.0 && previous!=0 && next!=0) label("0",x,.36f*h,colors.text,14f)
                else if(!node.slope.isFinite()) {
                    for(side in listOf(-2f,2f)) line(x+side*d,.25f*h,x+side*d,.47f*h,colors.danger,1.3f)
                }
                label(fmt(node.value),x,level*h,colors.text,14f)
            }
        }
        p.color=colors.card
        drawRect(offset.toFloat(),0f,offset+stub,h,p)
        p.color=colors.utility
        drawRect(offset.toFloat(),0f,offset+stub,h*.24f,p)
        line(offset+stub,0f,offset+stub,h,colors.rule)
        for(y in listOf(.24f*h,.48f*h)) line(0f,y,w,y,colors.rule)
        label(variable,offset+stub*.5f,h*.12f,colors.muted,16f)
        label(functionNames[order+1],offset+stub*.5f,h*.36f,colors.muted,17f)
        label(functionNames[order],offset+stub*.5f,h*.74f,colors.accent,19f)
    }
}
