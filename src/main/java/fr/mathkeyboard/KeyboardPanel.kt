package fr.mathkeyboard

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView

private const val COUNTDOWN_DELAY_MS=10_000L

// Keep the IME window and the pressed key stationary. The row above the key
// temporarily hosts the choices, so a slide and a second tap both work.
internal class KeyboardPanel(context:Context):LinearLayout(context) {
    private var strip:LinearLayout?=null
    private var hidden:View?=null
    private var source:View?=null
    private var hover:View?=null
    private var closeSurprise:(()->Unit)?=null
    private val touches=mutableSetOf<Hold>()
    private val slop=ViewConfiguration.get(context).scaledTouchSlop
    private val side=context.dp(maxOf(4,(resources.configuration.screenWidthDp-760)/2))

    init {
        setSafePadding(0,0,0)
    }

    private fun setSafePadding(left:Int,right:Int,bottom:Int) {
        setPadding(side+left,context.dp(2),side+right,context.dp(5)+bottom)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestApplyInsets()
    }

    // Use only the space still occupied by system UI inside the IME window.
    // Never include Type.ime() here: it represents the keyboard itself.
    @Suppress("DEPRECATION")
    override fun onApplyWindowInsets(insets:WindowInsets):WindowInsets {
        if(Build.VERSION.SDK_INT>=30) {
            val bars=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            val gestures=insets.getInsets(WindowInsets.Type.mandatorySystemGestures())
            setSafePadding(bars.left,bars.right,maxOf(bars.bottom,gestures.bottom))
        } else {
            val gestures=if(Build.VERSION.SDK_INT>=29) insets.mandatorySystemGestureInsets.bottom else 0
            setSafePadding(insets.systemWindowInsetLeft,insets.systemWindowInsetRight,
                maxOf(insets.systemWindowInsetBottom,gestures))
        }
        return insets
    }

    fun bind(key:View, label:String, colors:Palette, choose:(String)->Unit, surprise:Surprise?=null, math:Boolean=false) {
        val options=variantsFor(label,math)
        if(options.isEmpty()) return
        val hold=Hold(key,surprise,colors)
        key.setOnTouchListener(hold)
        key.addOnAttachStateChangeListener(hold)
        key.setOnLongClickListener {
            if(!key.isShown || strip!=null) return@setOnLongClickListener false
            val row=key.parent as? LinearLayout ?: return@setOnLongClickListener false
            val index=indexOfChild(row)-1
            if(index<0) return@setOnLongClickListener false
            val above=getChildAt(index)
            val bar=LinearLayout(context)
            bar.setBackgroundColor(colors.utility)
            fun slot(view:View, weight:Float=1f) {
                if(weight>0f) bar.addView(view,LayoutParams(0,-1,weight))
            }
            // Keep short lists near the key, with the cancel key on the far side.
            val center=(key.left+key.right)*0.5f/row.width.coerceAtLeast(1)
            val spare=(5-options.size-1).coerceAtLeast(0).toFloat()
            // Count the close button when it precedes the choices. In particular
            // a single brace should sit above its matching parenthesis.
            val closeFirst=center>0.5f
            val before=(center*5-options.size/2f-(if(closeFirst) 1f else 0f)).coerceIn(0f,spare)
            val close=context.keyView(colors,"✕",Style.ACTION,description="Fermer les variantes") { dismiss() }
            slot(Space(context),before)
            if(closeFirst) slot(close)
            for(option in options) slot(context.keyView(colors,option,Style.TOOL,description=mathBars[option]?.description) {
                if(strip===bar) {
                    dismiss()
                    choose(option)
                }
            })
            if(!closeFirst) slot(close)
            slot(Space(context),spare-before)
            source=key
            hidden=above
            strip=bar
            above.visibility=GONE
            addView(bar,index,LayoutParams(-1,above.layoutParams.height))
            true
        }
    }

    private fun dismiss() {
        hover?.isPressed=false
        hover=null
        source=null
        hidden?.visibility=VISIBLE
        hidden=null
        strip?.let { removeView(it) }
        strip=null
    }

    fun cancelVariants() {
        touches.toList().forEach { it.stop() }
        dismiss()
        closeSurprise?.invoke()
    }

    private fun reveal(kind:Surprise, colors:Palette) {
        cancelVariants()
        val rows=List(childCount) { getChildAt(it) }
        val height=rows.sumOf { it.layoutParams.height }
        // Detaching the pressed row consumes the gesture, including the eventual lift.
        removeAllViews()
        val card=SurpriseCard(context,kind,colors,height)
        fun close() {
            if(card.parent!==this) return
            closeSurprise=null
            removeView(card)
            rows.forEach { addView(it) }
        }
        closeSurprise=::close
        card.setOnClickListener { close() }
        addView(card,-1,height)
    }

    // Consume an outside tap, especially if it lands on Enter or Delete.
    override fun dispatchTouchEvent(event:MotionEvent):Boolean {
        val bar=strip
        if(event.actionMasked==MotionEvent.ACTION_POINTER_DOWN) touches.forEach { it.disarm() }
        if(bar!=null && event.actionMasked==MotionEvent.ACTION_POINTER_DOWN) {
            // A second finger must not be forwarded to the underlying keyboard.
            val cancel=MotionEvent.obtain(event)
            cancel.action=MotionEvent.ACTION_CANCEL
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
            cancelVariants()
            return true
        }
        if(bar!=null && event.actionMasked==MotionEvent.ACTION_DOWN &&
            (event.y<bar.top || event.y>=bar.bottom ||
             choiceAt(bar,event.x-bar.left,event.y-bar.top)==null)) {
            cancelVariants()
            return true
        }
        return super.dispatchTouchEvent(event)
    }

    private fun choiceAt(bar:LinearLayout,x:Float,y:Float):View? {
        if(y<0 || y>=bar.height) return null
        for(i in 0 until bar.childCount) {
            val item=bar.getChildAt(i)
            if(item.visibility==VISIBLE && item.isClickable && x>=item.left && x<item.right) return item
        }
        return null
    }

    private inner class Hold(val key:View, val surprise:Surprise?, val colors:Palette):
        View.OnTouchListener, View.OnAttachStateChangeListener, Runnable {
        private var deadline=0L
        private var countdown:TextView?=null

        // The finger owns the gesture. The pressed drawable and the accent strip
        // can change while it stays down, so neither should gate the reveal.
        private fun held()=this in touches && key.isShown && key.isEnabled
        private val timer=surprise?.let { kind -> Runnable {
            if(deadline!=0L && held()) reveal(kind,colors)
        } }
        private val tick=surprise?.takeIf { it.holdMs>COUNTDOWN_DELAY_MS }?.let { object:Runnable {
            override fun run() {
                if(deadline==0L || !held()) return
                val left=deadline-SystemClock.uptimeMillis()
                if(left<=0) return
                val seconds=(left+999)/1000
                if(source===key && hover==null) strip?.let { bar ->
                    val counter=countdown ?: TextView(context).apply {
                        gravity=Gravity.CENTER
                        typeface=medium
                        textSize=16f
                        setTextColor(colors.accentText)
                        background=rounded(colors.accentBg,context.dp(10))
                        for(i in 0 until bar.childCount) bar.getChildAt(i).visibility=GONE
                        bar.addView(this,-1,-1)
                        countdown=this
                    }
                    counter.text="Maintiens encore $seconds s"
                }
                if(seconds>1) key.handler?.postAtTime(this,deadline-(seconds-1)*1000)
            }
        } }
        override fun run() {
            if(held()) {
                key.performLongClick()
                // Keep the screen awake only while a valid long hold is in progress.
                if(deadline!=0L) key.keepScreenOn=true
            }
        }
        fun disarm() {
            if(deadline==0L) return
            deadline=0L
            timer?.let { key.removeCallbacks(it) }
            tick?.let { key.removeCallbacks(it) }
            key.keepScreenOn=false
            countdown?.let { counter ->
                val bar=counter.parent as? LinearLayout
                if(bar!=null) {
                    bar.removeView(counter)
                    for(i in 0 until bar.childCount) bar.getChildAt(i).visibility=VISIBLE
                }
                countdown=null
            }
        }
        fun stop() {
            disarm()
            touches.remove(this)
            key.removeCallbacks(this)
            key.isPressed=false
        }
        override fun onViewAttachedToWindow(v:View) {}
        override fun onViewDetachedFromWindow(v:View) { stop() }

        override fun onTouch(v:View,e:MotionEvent):Boolean {
            if(e.actionMasked==MotionEvent.ACTION_DOWN) {
                touches.add(this)
                key.isPressed=true
                key.postDelayed(this,750L)
                if(timer!=null && surprise!=null && touches.size==1) {
                    // Use the time of contact, before Android dispatches the event
                    // and updates the pressed drawable. Both clocks use uptime.
                    deadline=e.downTime+surprise.holdMs
                    key.handler?.postAtTime(timer,deadline)
                    tick?.let { key.handler?.postAtTime(it,e.downTime+COUNTDOWN_DELAY_MS) }
                }
                return true
            }
            if(this !in touches) return true
            val up=e.actionMasked==MotionEvent.ACTION_UP
            if(!up && e.actionMasked!=MotionEvent.ACTION_MOVE) {
                stop()
                if(source===key) dismiss()
                return true
            }
            // Tolerate small finger movements even before the counter appears.
            val margin=if(deadline!=0L && source===key) slop*2 else slop
            val inside=e.x>=-margin && e.y>=-margin && e.x<key.width+margin && e.y<key.height+margin
            if(!inside) disarm()
            val bar=strip
            if(bar==null) {
                if(up || !inside) stop()
                if(up && inside) key.performClick()
            } else if(source===key) {
                val row=key.parent as View
                val item=choiceAt(bar,e.x+key.left+row.left-bar.left,e.y+key.top+row.top-bar.top)
                // A slide onto a variant takes priority over long-press tolerance.
                if(item!=null) disarm()
                hover?.isPressed=false
                hover=item
                item?.isPressed=true
                if(up) {
                    stop()
                    if(item!=null) item.performClick() else if(!inside) dismiss()
                }
            } else stop()
            return true
        }
    }
}
