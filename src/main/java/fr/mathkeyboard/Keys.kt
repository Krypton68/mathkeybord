package fr.mathkeyboard

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.InsetDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*

internal enum class Style {
    LETTER, ACCENT, ACTION, SPACE, TAB, SELECTED, PRIMARY, TOOL, FUNCTION, OPERATOR, POWER, DELETE, DANGER
}

internal fun Context.keyView(
    c:Palette, label:String, style:Style, icon:Icon?=null, description:String?=null,
    compact:Boolean=false, click:()->Unit
): TextView {
    val tab=style==Style.TAB || style==Style.SELECTED
    val (bg,fg)=when(style) {
        Style.TAB -> Color.TRANSPARENT to c.muted
        Style.PRIMARY, Style.SELECTED -> c.accent to c.contrast
        Style.ACTION,Style.DELETE -> c.utility to c.text
        Style.SPACE -> c.face to c.muted
        Style.TOOL -> c.accentBg to c.accentText
        Style.FUNCTION -> c.mathBg to c.math
        Style.OPERATOR -> c.accentBg to c.accentText
        Style.POWER -> c.utility to c.math
        Style.ACCENT -> c.utility to c.muted
        Style.DANGER -> c.dangerBg to c.danger
        else -> c.face to c.text
    }
    val maxSp = when(style) {
        Style.TAB,Style.SELECTED -> 14
        Style.ACCENT -> 18
        Style.SPACE -> 14
        Style.POWER -> 23
        Style.FUNCTION -> if(label.length==1) 21 else 16
        Style.OPERATOR -> if(label.length==1) 22 else 17
        else -> when {
            label.length==1 -> 21
            label.length==2 -> 18
            label.length>7 -> 14
            else -> 15
        }
    }
    val key=if(icon==null) TextView(this) else Glyph(this,icon)
    key.apply {
        if (icon==null) {
            text=label
            gravity=Gravity.CENTER
            isSingleLine=true
            includeFontPadding=false
            if (style !in listOf(Style.LETTER,Style.ACCENT,Style.POWER)) typeface=medium
            setTextSize(TypedValue.COMPLEX_UNIT_SP,maxSp.toFloat())
            if (Build.VERSION.SDK_INT>=26) {
                setAutoSizeTextTypeUniformWithConfiguration(9,maxSp,1,TypedValue.COMPLEX_UNIT_SP)
            } else {
                addOnLayoutChangeListener { _,l,_,r,_,_,_,_,_ ->
                    val base=TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,maxSp.toFloat(),resources.displayMetrics)
                    val factor=(r-l-dp(6))/paint.measureText(label).coerceAtLeast(1f)
                    val size=minOf(base,textSize*factor).coerceAtLeast(dp(9).toFloat())
                    if(kotlin.math.abs(size-textSize)>0.5f) setTextSize(TypedValue.COMPLEX_UNIT_PX,size)
                }
            }
        }
        setTextColor(fg)
        if(description!=null) contentDescription=description
        if(tab && icon==null) isSelected=style==Style.SELECTED
        isFocusable=true
        val h=dp(if(tab) 1 else 2)
        val v=dp(if(compact) 1 else if(tab) 5 else 3)
        val radius=dp(if(tab) 16 else if(compact) 7 else 9)
        val face=tile(bg,if(style==Style.PRIMARY || style==Style.SELECTED) (if(c.light) hex("06554F") else hex("A4F5DE")) else c.pressed,radius,
            if(tab || compact) null else c.edge)
        background=InsetDrawable(face,h,v,h,v)
        setPadding(h+dp(1),v,h+dp(1),v)
        setOnClickListener { click() }
    }
    if(style==Style.DELETE && this is Keyboard) {
        key.contentDescription=Icon.BACK.title
        key.setOnTouchListener(backspace)
        key.addOnAttachStateChangeListener(backspace)
    }
    return key
}

internal enum class ShiftState { LOWER, ONCE, LOCKED }

internal fun LinearLayout.addShiftKey(
    colors:Palette, state:ShiftState, weight:Float, compact:Boolean, change:(ShiftState)->Unit
) {
    val lower=state==ShiftState.LOWER
    val icon=if(state==ShiftState.LOCKED) Icon.CAPS_LOCK else Icon.UP
    val key=context.keyView(colors,"",if(lower) Style.ACTION else Style.PRIMARY,icon,compact=compact) {
        change(if(lower) ShiftState.ONCE else ShiftState.LOWER)
    }
    key.isSelected=!lower
    if(Build.VERSION.SDK_INT>=30 && state==ShiftState.ONCE) key.stateDescription="Prochaine lettre"
    key.setOnLongClickListener {
        if(state!=ShiftState.LOCKED) change(ShiftState.LOCKED)
        true
    }
    addView(key,LinearLayout.LayoutParams(0,-1,weight))
}

// Each IME has at most one repeating delete key, including the tools' keypad.
internal class BackspaceRepeat : View.OnTouchListener, View.OnAttachStateChangeListener, Runnable {
    private var held:View?=null

    fun stop() {
        val key=held ?: return
        held=null
        key.removeCallbacks(this)
        key.isPressed=false
    }

    override fun onTouch(key:View, event:MotionEvent):Boolean {
        when(event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                stop()
                held=key
                key.isPressed=true
                key.postDelayed(this,400L)
                // Consume the entire gesture so lifting the finger won't click twice.
                key.performClick()
            }
            MotionEvent.ACTION_MOVE -> if(held===key &&
                (event.x<0 || event.y<0 || event.x>=key.width || event.y>=key.height)) stop()
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL,
            MotionEvent.ACTION_POINTER_DOWN,MotionEvent.ACTION_POINTER_UP -> if(held===key) stop()
        }
        return true
    }

    override fun run() {
        val key=held ?: return
        if(!key.isAttachedToWindow || !key.isShown || !key.isEnabled || !key.isPressed) {
            stop()
            return
        }
        key.callOnClick()
        if(held===key) key.postDelayed(this,80L)
    }
    override fun onViewDetachedFromWindow(key:View) { if(held===key) stop() }
    override fun onViewAttachedToWindow(key:View) {}
}
