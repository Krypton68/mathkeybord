package fr.mathkeyboard

import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Layout
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

internal enum class Surprise(val holdMs:Long, val message:String, val description:String) {
    HINT(4_000L,"Tu as presque trouvé l’easter egg !\nIl se cache sur une autre touche…","Doigt d’honneur"),
    EGG(60_000L,"Bravo, tu as trouvé le secret caché !","Œuf de Pâques décoré")
}

// Confined to the IME. Neither the drawing nor the caption goes to the editor.
internal class SurpriseCard(ctx:Context, kind:Surprise, c:Palette, heightPx:Int):FrameLayout(ctx) {
    init {
        val egg=kind==Surprise.EGG
        val short=heightPx<ctx.dp(250)
        val tint=if(egg) c.mathBg else c.dangerBg
        background=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(tint,c.canvas)).apply {
            cornerRadius=ctx.dp(16).toFloat()
        }
        val stack=LinearLayout(ctx).apply {
            orientation=LinearLayout.VERTICAL
            val v=ctx.dp(if(short) 4 else 12)
            setPadding(ctx.dp(8),v,ctx.dp(8),v)
        }
        stack.addView(Sticker(ctx,kind,c.light),LinearLayout.LayoutParams(-1,0,1f))
        val caption=TextView(ctx).apply {
            text=kind.message
            gravity=Gravity.CENTER
            typeface=Typeface.create("sans-serif",Typeface.BOLD)
            setTextColor(c.text)
            maxLines=2
            breakStrategy=Layout.BREAK_STRATEGY_BALANCED
            includeFontPadding=false
            accessibilityLiveRegion=ACCESSIBILITY_LIVE_REGION_POLITE
            val size=if(egg) 25 else 19
            textSize=if(short) 15f else if(egg) 21f else 16f
            if(Build.VERSION.SDK_INT>=26)
                setAutoSizeTextTypeUniformWithConfiguration(10,size,1,TypedValue.COMPLEX_UNIT_SP)
        }
        stack.addView(caption,-1,ctx.dp(if(short) 54 else 80))
        addView(stack,-1,-1)
        val close=ctx.keyView(c,"✕",Style.ACTION,description="Fermer la surprise") { performClick() }
        val side=ctx.dp(46)
        addView(close,LayoutParams(side,side,Gravity.TOP or Gravity.END).apply {
            topMargin=ctx.dp(4)
            marginEnd=ctx.dp(4)
        })
    }
}

// Vector stickers stay sharp on both small screens and tablets, regardless of emoji fonts.
private class Sticker(ctx:Context, private val kind:Surprise, private val light:Boolean):View(ctx) {
    private val ink=hex("292043")
    private val cream=hex("FFF8E6")
    private val gold=hex("FFCA47")
    private val coral=hex("FF5470")
    private val mint=hex("42DFBF")
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin=Paint.Join.ROUND
        strokeCap=Paint.Cap.ROUND
    }
    init { contentDescription=kind.description }

    private fun fill(color:Int)=pen.apply {
        shader=null
        style=Paint.Style.FILL
        this.color=color
    }
    private fun stroke(color:Int,w:Float)=fill(color).apply {
        style=Paint.Style.STROKE
        strokeWidth=w
    }

    override fun onDraw(canvas:Canvas) {
        val z=minOf(width/312f,height/200f)
        if(z<=0) return
        canvas.save()
        canvas.translate(width/2f-160*z,height/2f-100*z)
        canvas.scale(z,z)
        val egg=kind==Surprise.EGG
        canvas.drawOval(94f,177f,226f,193f,fill(0x28231B46))
        fun sparkle(x:Float,y:Float,r:Float,color:Int) {
            val p=Path().apply {
                moveTo(x,y-r)
                quadTo(x+r*.12f,y-r*.12f,x+r,y)
                quadTo(x+r*.12f,y+r*.12f,x,y+r)
                quadTo(x-r*.12f,y+r*.12f,x-r,y)
                quadTo(x-r*.12f,y-r*.12f,x,y-r)
            }
            canvas.drawPath(p,fill(color))
        }
        val bright=if(light) hex("8060D8") else cream
        sparkle(62f,57f,16f,gold)
        sparkle(266f,108f,18f,if(egg) mint else gold)
        sparkle(240f,33f,10f,bright)
        sparkle(74f,144f,10f,bright)
        for(i in 0..1) {
            canvas.save()
            if(i==1) canvas.rotate(180f,160f,100f)
            canvas.drawCircle(84f,23f,4f,fill(coral))
            canvas.drawCircle(49f,123f,3.8f,fill(gold))
            canvas.drawLine(87f,76f,78f,68f,stroke(if(egg) mint else coral,6f))
            canvas.drawLine(38f,91f,28f,96f,stroke(bright,4.5f))
            canvas.restore()
        }
        canvas.rotate(if(egg) -11f else 7f,160f,100f)
        if(egg) egg(canvas) else hand(canvas)
        canvas.restore()
    }

    private fun egg(c:Canvas) {
        val shell=Path().apply {
            moveTo(160f,12f)
            cubicTo(196f,12f,227f,75f,227f,117f)
            cubicTo(227f,204f,93f,204f,93f,117f)
            cubicTo(93f,75f,124f,12f,160f,12f)
            close()
        }
        c.drawPath(shell,stroke(cream,12f))
        c.save()
        c.clipPath(shell)
        c.drawPath(shell,fill(cream).apply {
            shader=LinearGradient(115f,30f,195f,164f,hex("B597FF"),hex("7140DC"),Shader.TileMode.CLAMP)
        })
        fun band(y:Float,depth:Float,color:Int) {
            val path=Path().apply {
                moveTo(83f,y)
                quadTo(160f,y+27f,237f,y)
                lineTo(237f,y+depth)
                quadTo(160f,y+depth+27f,83f,y+depth)
                close()
            }
            c.drawPath(path,fill(color))
        }
        band(38f,8f,gold)
        band(61f,62f,cream)
        band(66f,52f,mint)
        band(130f,7f,coral)
        val zig=Path().apply {
            for(i in -4..4) {
                val x=160f+i*18f
                val y=155f-i*i*.7f+if(i%2==0) 10f else -2f
                if(i== -4) moveTo(x,y) else lineTo(x,y)
            }
        }
        c.drawPath(zig,stroke(gold,6f))
        for(i in -3..3) c.drawCircle(160f+17*i,68f-i*i*.72f,3.1f,fill(cream))
        for(i in -1..1) {
            c.save()
            c.translate(160f+49*i,106f-6*i*i)
            c.rotate(10f*i)
            for(j in 1..6) {
                c.drawOval(-6.3f,-19f,6.3f,-2f,fill(cream))
                c.rotate(60f)
            }
            c.drawCircle(0f,0f,7f,fill(coral))
            c.drawCircle(0f,0f,4.4f,fill(gold))
            c.restore()
        }
        c.drawPath(shell,fill(cream).apply {
            shader=RadialGradient(131f,67f,124f,intArrayOf(0x30FFFFFF,0x00000000,0x55220A56),
                floatArrayOf(0f,.59f,1f),Shader.TileMode.CLAMP)
        })
        c.drawPath(Path().apply {
            moveTo(121f,58f)
            quadTo(128f,40f,142f,31f)
        },stroke(0xBFFFFFFF.toInt(),7f))
        c.restore()
        c.drawPath(shell,stroke(ink,4f))
    }

    private fun hand(c:Canvas) {
        val palm=Path().apply {
            moveTo(128f,167f)
            cubicTo(128f,148f,111f,146f,96f,117f)
            cubicTo(88f,101f,103f,96f,115f,106f)
            lineTo(115f,89f)
            cubicTo(115f,72f,137f,71f,140f,87f)
            lineTo(140f,28f)
            cubicTo(140f,7f,168f,7f,168f,28f)
            lineTo(168f,84f)
            cubicTo(171f,68f,193f,72f,193f,90f)
            lineTo(193f,96f)
            cubicTo(197f,82f,216f,85f,216f,104f)
            cubicTo(217f,142f,200f,143f,199f,167f)
            close()
        }
        val cuff=Path().apply { addRoundRect(119f,154f,207f,184f,8f,8f,Path.Direction.CW) }
        c.drawPath(palm,stroke(cream,12f))
        c.drawPath(cuff,stroke(cream,12f))
        c.drawPath(palm,fill(gold).apply {
            shader=LinearGradient(128f,40f,178f,162f,hex("FFE16D"),hex("FFAB32"),Shader.TileMode.CLAMP)
        })
        c.drawPath(Path().apply {
            moveTo(205f,104f)
            quadTo(206f,128f,184f,147f)
            lineTo(142f,154f)
            lineTo(194f,158f)
            quadTo(212f,124f,205f,104f)
        },fill(hex("F08935")))
        c.drawPath(palm,stroke(ink,4f))
        c.drawRoundRect(146f,20f,162f,38f,7f,7f,fill(hex("FFF0AC")))
        c.drawLine(147f,48f,147f,72f,stroke(cream,3.5f))
        c.drawLine(140f,86f,140f,103f,stroke(ink,4f))
        c.drawLine(168f,84f,168f,101f,stroke(ink,4f))
        c.drawLine(193f,96f,193f,111f,stroke(ink,4f))
        c.drawPath(Path().apply {
            moveTo(115f,106f)
            quadTo(119f,111f,125f,116f)
        },stroke(ink,4f))
        c.drawPath(cuff,fill(coral))
        c.drawPath(cuff,stroke(ink,4f))
        val lettering=fill(ink).apply {
            typeface=Typeface.create("sans-serif-black",Typeface.BOLD)
            textAlign=Paint.Align.CENTER
            textSize=21f
        }
        c.drawText("FUCK",163f,177f,lettering)
    }
}
