package fr.mathkeyboard

import android.content.Context
import android.graphics.*
import android.view.*
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.*

/** Cartesian viewport. The formula never leaves the current input session. */
internal class GraphView(
    context:Context, private val palette:Palette, val curve:Expression,
    val formula:String, val degrees:Boolean
):View(context) {
    val variable=graphVariable(formula)
    val title="f($variable) = $formula"
    private val density=resources.displayMetrics.density
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val holeAtZero=curve.cancelledQuotient()?.at(0.0)?.takeIf { it.isFinite() && !curve.at(0.0).isFinite() }
    private val labels=DecimalFormat("0.####", DecimalFormatSymbols(Locale.FRANCE))
    private val scientific=DecimalFormat("0.##E0", DecimalFormatSymbols(Locale.FRANCE))
    private val trig=listOf("sin(","cos(","tan(").any { it in formula }
    private val xUnit=if(degrees && trig) 180/PI else 1.0
    private var centerX=0.0
    private var centerY=0.0
    private var zoom=1.0
    private var vertical=1.0
    private var probe:Double?=null
    val contact get()=probe ?: centerX
    var showTangent=false
    var area:Area?=null
    val others=mutableListOf<Pair<String,Expression>>()
    val inks=listOf(palette.accent,palette.math,if(palette.light) hex("A64D03") else hex("FFBB79"))
    val plots get()=listOf(formula to curve)+others
    var markers=emptyList<Pair<Double,Double>>()
    fun tangentLabel():String {
        val (m,b)=tangent(curve,contact)
        return "T    "+lineFormula(m,b).inVariable(variable)
    }
    private var downX=0f
    private var downY=0f
    private var lastX=0f
    private var lastY=0f
    private var dragging=false
    private var pinched=false
    private val slop=ViewConfiguration.get(context).scaledTouchSlop
    private val scale get()=width*zoom/13.6
    private val yScale get()=scale*vertical
    private fun valueX(px:Float)=centerX+(px-width/2.0)*xUnit/scale
    private fun valueY(py:Float)=centerY-(py-height/2.0)/yScale
    fun visibleX():Pair<Double,Double> {
        val half=6.8*xUnit/zoom
        return centerX-half to centerX+half
    }
    private fun screenX(x:Double)=(width/2+(x-centerX)*scale/xUnit).toFloat()
    private fun screenY(y:Double)=(height/2-(y-centerY)*yScale).toFloat()

    init {
        isClickable=true
        contentDescription="Courbe de $formula. Glisse pour déplacer, pince pour zoomer ou touche un point."
        background=rounded(palette.card,context.dp(14))
        clipToOutline=true
    }
    fun reset() {
        zoom=1.0
        vertical=1.0
        centerX=0.0
        centerY=0.0
        probe=null
        invalidate()
    }
    // Keep x fixed. Ignore isolated spikes near poles when choosing the vertical range.
    fun fitHeight() {
        if(width==0 || height==0) return
        val samples=plots.flatMap { (_,fn) -> (0..400).map { fn.at(valueX(width*it/400f)) } }
            .filter { it.isFinite() && abs(it)<1e12 }.sorted()
        if(samples.isEmpty()) return
        val trim=samples.size/50
        val lo=samples[trim]
        val hi=samples[samples.lastIndex-trim]
        centerY=(lo+hi)/2
        vertical=if(hi>lo) (height*0.78/((hi-lo)*scale)).coerceIn(1e-8,1e8) else 1.0
        probe=null
        invalidate()
    }
    fun magnify(by:Double,fx:Float=width/2f,fy:Float=height/2f) {
        if(width==0) return
        val x=valueX(fx)
        val y=valueY(fy)
        zoom=(zoom*by).coerceIn(0.002,2000.0)
        centerX+=x-valueX(fx)
        centerY+=y-valueY(fy)
        probe=null
        invalidate()
    }
    private val pinch=ScaleGestureDetector(context,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(detector:ScaleGestureDetector):Boolean {
            magnify(detector.scaleFactor.toDouble(),detector.focusX,detector.focusY)
            return true
        }
    }).apply { isQuickScaleEnabled=false }

    override fun onTouchEvent(event:MotionEvent):Boolean {
        pinch.onTouchEvent(event)
        when(event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastX=event.x; downX=lastX
                lastY=event.y; downY=lastY
                dragging=false; pinched=false
            }
            MotionEvent.ACTION_POINTER_DOWN -> pinched=true
            MotionEvent.ACTION_MOVE -> if(!pinched && width>0) {
                if(hypot(event.x-downX,event.y-downY)>slop) dragging=true
                if(dragging) {
                    centerX+=(lastX-event.x)*xUnit/scale
                    centerY+=(event.y-lastY)/yScale
                    lastX=event.x; lastY=event.y
                    probe=null
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if(!pinched && !dragging && event.actionMasked==MotionEvent.ACTION_UP && width>0) {
                    probe=valueX(event.x)
                    performClick()
                    invalidate()
                }
            }
        }
        return true
    }
    override fun performClick():Boolean {
        super.performClick()
        probe?.let { announceForAccessibility(coordinates(it)) }
        return true
    }
    private fun step(raw:Double):Double {
        val unit=10.0.pow(floor(log10(raw)))
        return unit*when {
            raw<=unit -> 1
            raw<=2*unit -> 2
            raw<=5*unit -> 5
            else -> 10
        }
    }
    private fun fmt(n:Double):String=when {
        !n.isFinite() -> "indéfini"
        abs(n)<1e-12 -> "0"
        abs(n)>=1e5 || abs(n)<0.0001 -> scientific.format(n)
        else -> labels.format(n)
    }
    private fun coordinates(x:Double)="$variable = ${fmt(x)}     y = ${fmt(curve.at(x))}"
    private fun grid(canvas:Canvas) {
        val d=density
        val sx=step(43*d*xUnit/scale)
        val sy=step(32*d/yScale)
        val axisX=screenX(0.0)
        val axisY=screenY(0.0)
        val startX=ceil(valueX(0f)/sx)
        val startY=ceil(valueY(height.toFloat())/sy)
        pen.style=Paint.Style.STROKE
        pen.strokeWidth=d*.8f
        pen.color=palette.rule
        for(i in 0..ceil(width/(sx*scale/xUnit)).toInt()) {
            val px=screenX((startX+i)*sx)
            canvas.drawLine(px,0f,px,height.toFloat(),pen)
        }
        for(i in 0..ceil(height/(sy*yScale)).toInt()) {
            val py=screenY((startY+i)*sy)
            canvas.drawLine(0f,py,width.toFloat(),py,pen)
        }
        pen.color=palette.muted
        pen.strokeWidth=d*1.1f
        canvas.drawLine(axisX,0f,axisX,height.toFloat(),pen)
        canvas.drawLine(0f,axisY,width.toFloat(),axisY,pen)
        pen.style=Paint.Style.FILL
        pen.textSize=11.5f*d
        pen.textAlign=Paint.Align.CENTER
        var last=-1f
        for(i in 0..ceil(width/(sx*scale/xUnit)).toInt()) {
            val n=(startX+i)*sx
            val px=screenX(n)
            val s=fmt(n)
            val half=pen.measureText(s)/2
            if(px-half>last+4*d && px+half<width-3*d && n!=0.0) {
                val near=screenY(curve.at(n))-axisY
                val baseline=(axisY+if(near in 1f..(18*d)) -7*d else 15*d).coerceIn(15*d,height-6*d)
                canvas.drawText(s,px,baseline,pen)
                last=px+half
            }
        }
        pen.textAlign=Paint.Align.LEFT
        for(i in 0..ceil(height/(sy*yScale)).toInt()) {
            val n=(startY+i)*sy
            val py=screenY(n)
            if(py>9*d && py<height-9*d && n!=0.0 && abs(py-axisY)>20*d) {
                val s=fmt(n)
                val tw=pen.measureText(s)
                val right=axisX+6*d
                val overlaps=abs(screenY(curve.at(valueX(right+tw/2)))-py)<9*d
                val px=(if(overlaps) axisX-tw-6*d else right).coerceIn(5*d,width-tw-5*d)
                val offset=if(overlaps && abs(screenY(curve.at(valueX(px+tw/2)))-py)<9*d) 13*d else 4*d
                canvas.drawText(s,px,py+offset,pen)
            }
        }
    }
    private fun drawLinePlot(canvas:Canvas,fn:Curve,ink:Int,dashed:Boolean=false):Boolean {
        path.rewind()
        var previous=Float.NaN
        var visible=false
        val count=minOf(width,1500)
        for(i in 0..count) {
            val px=width.toFloat()*i/count
            val py=screenY(fn.at(valueX(px)))
            if(py.isFinite()) {
                // Break the path at holes and poles instead of drawing a false vertical line.
                val bounded=py.coerceIn(-height.toFloat(),2f*height)
                if(previous.isFinite() && abs(py-previous)<height) {
                    path.lineTo(px,bounded)
                    if(max(previous,py)>=0 && min(previous,py)<=height) visible=true
                } else path.moveTo(px,bounded)
            }
            previous=py
        }
        pen.color=ink
        pen.style=Paint.Style.STROKE
        pen.strokeWidth=2.5f*density
        pen.strokeJoin=Paint.Join.ROUND
        if(dashed) pen.pathEffect=DashPathEffect(floatArrayOf(6*density,5*density),0f)
        canvas.drawPath(path,pen)
        pen.pathEffect=null
        pen.style=Paint.Style.FILL
        return visible
    }
    override fun onDraw(canvas:Canvas) {
        if(width<100*density || height<50*density) return
        grid(canvas)
        area?.let { region ->
            val left=max(0f,screenX(region.low))
            val right=min(width.toFloat(),screenX(region.high))
            if(left<right) {
                path.rewind()
                val origin=screenY(0.0).coerceIn(-height.toFloat(),2f*height)
                path.moveTo(left,origin)
                for(i in 0..400) {
                    val x=left+(right-left)*i/400f
                    val y=screenY(curve.at(valueX(x).coerceIn(region.low,region.high)))
                    if(y.isFinite()) path.lineTo(x,y.coerceIn(-height.toFloat(),2f*height))
                }
                path.lineTo(right,origin)
                path.close()
                pen.color=palette.accent;pen.alpha=63;pen.style=Paint.Style.FILL
                canvas.drawPath(path,pen)
                pen.alpha=255
            }
        }
        var visible=drawLinePlot(canvas,curve,inks[0])
        others.forEachIndexed { i,(_,fn) -> visible=drawLinePlot(canvas,fn,inks[i+1]) || visible }
        val line=if(showTangent) runCatching { tangent(curve,contact) }.getOrNull() else null
        line?.let { (m,b)->drawLinePlot(canvas,Curve { it*m+b },palette.text,true) }
        for((x,y) in markers) {
            pen.color=palette.text
            canvas.drawCircle(screenX(x),screenY(y),4*density,pen)
            pen.color=palette.card
            canvas.drawCircle(screenX(x),screenY(y),2*density,pen)
        }
        // A missing single point can fall between two sampled pixels.
        holeAtZero?.let { limit ->
            val px=screenX(0.0)
            val py=screenY(limit)
            if(px in 0f..width.toFloat() && py in 0f..height.toFloat()) {
                pen.color=palette.accent
                canvas.drawCircle(px,py,5.5f*density,pen)
                pen.color=palette.card
                canvas.drawCircle(px,py,3.3f*density,pen)
            }
        }
        val point=probe ?: if(showTangent) centerX else null
        if(point!=null) {
            val px=screenX(point)
            val py=screenY(curve.at(point))
            pen.color=palette.math
            pen.strokeWidth=density
            canvas.drawLine(px,0f,px,height.toFloat(),pen)
            if(py.isFinite() && py in 0f..height.toFloat()) {
                canvas.drawCircle(px,py,6f*density,pen)
                pen.color=palette.card
                canvas.drawCircle(px,py,2.5f*density,pen)
            }
        }
        if(point!=null || !visible) {
            val message=when {
                showTangent && line!=null -> tangentLabel()
                showTangent -> "Pente non définie ici"
                point!=null -> coordinates(point)
                else -> "Essaie Ajuster ou dézoome"
            }
            pen.textSize=13f*density
            if(pen.measureText(message)>width-30*density) pen.textSize*=(width-30*density)/pen.measureText(message)
            pen.textAlign=Paint.Align.CENTER
            val half=pen.measureText(message)*.5f+12*density
            val y=if(point!=null && screenY(curve.at(point))<height/2) height-22*density else 22*density
            pen.color=palette.text
            canvas.drawRoundRect(width/2f-half,y-14*density,width/2f+half,y+14*density,14*density,14*density,pen)
            pen.color=palette.page
            canvas.drawText(message,width/2f,y+4.5f*density,pen)
        }
        if(others.isNotEmpty() || area!=null) {
            val legend=if(others.isNotEmpty()) plots.map { it.first } else emptyList()
            val y=if(point!=null && screenY(curve.at(point))>=height/2) height-14*density else 19*density
            val labels=legend+listOfNotNull(area?.let { "A ≈ "+fmt(it.surface) })
            val w=width.toFloat()/labels.size
            labels.forEachIndexed { i,s ->
                val x=(i+.5f)*w
                pen.textSize=12*density
                val shorten=android.text.TextUtils.ellipsize(s,android.text.TextPaint(pen),w-14*density,android.text.TextUtils.TruncateAt.END).toString()
                val half=pen.measureText(shorten)/2+5*density
                pen.color=palette.card
                canvas.drawRoundRect(x-half,y-13*density,x+half,y+5*density,6*density,6*density,pen)
                pen.color=inks.getOrElse(i) { palette.accent }
                pen.textAlign=Paint.Align.CENTER
                canvas.drawText(shorten,x,y,pen)
            }
        }
    }
}
