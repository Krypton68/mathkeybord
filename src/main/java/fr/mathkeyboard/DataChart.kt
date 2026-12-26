package fr.mathkeyboard

import android.graphics.*
import android.content.Context
import android.view.View
import kotlin.math.*

internal class DataChart(context:Context,val c:Palette,val stats:Stats):View(context) {
    private val d=resources.displayMetrics.density
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface=medium;textSize=12*d }
    private val bins=IntArray(if(stats.min==stats.max) 1 else ceil(sqrt(stats.n.toDouble())).toInt().coerceIn(2,20))
    init {
        for(x in stats.sorted) bins[((x-stats.min)/(stats.max-stats.min)*bins.size).toInt().coerceIn(bins.indices)]++
        contentDescription="Histogramme, effectifs "+bins.joinToString()+". Boîte de "+fmt(stats.min)+" à "+fmt(stats.max)+", médiane "+fmt(stats.median)
        background=rounded(c.card,context.dp(12))
    }
    override fun onDraw(canvas:Canvas) {
        val x0=16*d
        val w=width-2*x0
        fun x(v:Double)=x0+w*if(stats.min==stats.max) .5f else ((v-stats.min)/(stats.max-stats.min)).toFloat()
        fun text(s:String,px:Float,py:Float,align:Paint.Align=Paint.Align.LEFT) {
            p.textAlign=align;p.color=c.text
            canvas.drawText(s,px,py*d,p)
        }
        text("Histogramme  ·  effectifs",x0,20f)
        for(i in bins.indices) {
            val a=x0+w*i/bins.size;val b=x0+w*(i+1)/bins.size
            val h=55f*bins[i]/bins.max()
            p.color=c.accent
            canvas.drawRoundRect(a+d,(100-h)*d,b-d,100*d,2*d,2*d,p)
            if(bins.size<12) text(bins[i].toString(),(a+b)/2,95-h,Paint.Align.CENTER)
        }
        text(fmt(stats.min),x0,117f);text(fmt(stats.max),x0+w,117f,Paint.Align.RIGHT)
        text("Boîte à moustaches  ·  min et max",x0,147f)
        p.strokeWidth=1.6f*d;p.color=c.muted
        canvas.drawLine(x(stats.min),175*d,x(stats.max),175*d,p)
        for(v in listOf(stats.min,stats.max)) canvas.drawLine(x(v),168*d,x(v),182*d,p)
        p.color=c.math
        canvas.drawRect(x(stats.q1),162*d,x(stats.q3),188*d,p)
        p.color=c.text;p.strokeWidth=3*d
        canvas.drawLine(x(stats.median),158*d,x(stats.median),192*d,p)
    }
}
