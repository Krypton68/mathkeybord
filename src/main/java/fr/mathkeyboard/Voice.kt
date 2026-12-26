package fr.mathkeyboard

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.speech.*
import android.view.*
import android.widget.*
import fr.mathkeyboard.Style.*

internal fun Context.hasMicPermission()=
    checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED

internal fun Context.askForMicrophone() {
    try {
        startActivity(Intent(this,MicrophonePermission::class.java).apply {
            if(this@askForMicrophone !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch(_:RuntimeException) {
        Toast.makeText(this,"Ouvre MathKeyboard pour autoriser le micro.",Toast.LENGTH_LONG).show()
    }
}

// IMEs cannot request runtime permissions themselves. This activity only
// requests access and finishes. A new, explicit tap starts recognition.
class MicrophonePermission:Activity() {
    private var dialog:AlertDialog?=null
    private var waiting=false
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        if(hasMicPermission()) { finish();return }
        waiting=state?.getBoolean("waiting")==true
        if(!waiting) explain(state?.getBoolean("denied")==true)
    }
    private var denied=false
    private fun explain(refused:Boolean) {
        denied=refused
        dialog=AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle(if(refused) "Micro désactivé" else "Saisie vocale en français")
            .setMessage(if(refused)
                "Tu peux continuer à taper ou activer le micro dans Autorisations → Microphone."
                else "Après ton appui sur le micro, le service vocal Android transcrit ta voix. Il peut envoyer l’audio en ligne. MathKeyboard ne conserve aucun enregistrement.\n\nAprès l’autorisation, touche à nouveau le micro pour dicter.")
            .setNegativeButton("Annuler") { _,_-> finish() }
            .setOnCancelListener { finish() }
            .setPositiveButton(if(refused) "Paramètres" else "Continuer") { _,_->
                if(refused) {
                    try {
                        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))
                    } catch(_:ActivityNotFoundException) {
                        Toast.makeText(this,"Ouvre Paramètres → Applications → MathKeyboard.",Toast.LENGTH_LONG).show()
                    }
                    finish()
                } else {
                    waiting=true
                    requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),32)
                }
            }.show()
    }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if(code!=32) return
        waiting=false
        if(results.firstOrNull()==PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this,"Touche le micro du clavier pour dicter.",Toast.LENGTH_LONG).show()
            finish()
        } else explain(true)
    }
    override fun onSaveInstanceState(out:Bundle) {
        out.putBoolean("waiting",waiting)
        out.putBoolean("denied",denied)
        super.onSaveInstanceState(out)
    }
    override fun onDestroy() { dialog?.dismiss();super.onDestroy() }
}

internal class VoicePanel(
    private val ime:Keyboard, private val panel:LinearLayout, private val c:Palette,
    private val rowHeight:Int, private var math:Boolean,
    private val finish:(String?,Boolean)->Unit
) {
    private val saved=List(panel.childCount) { panel.getChildAt(it) }
    private val handler=Handler(Looper.getMainLooper())
    private var recognizer:SpeechRecognizer?=null
    private var done=false
    private var stopping=false
    private var partial=""
    private val timedOut=Runnable { failure("La dictée a pris trop de temps. Réessaie avec une phrase plus courte.") }
    private val status=label(17,c.text).apply {
        typeface=medium
        accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    private val preview=label(19,c.accent).apply {
        background=rounded(c.card,ime.dp(14))
        setPadding(ime.dp(12),0,ime.dp(12),0)
        ellipsize=android.text.TextUtils.TruncateAt.START
        isSingleLine=true
    }
    private val hint=label(14,c.muted)
    private val meter=LinearLayout(ime).apply { gravity=Gravity.CENTER }
    private val buttons=LinearLayout(ime)
    private val modes=LinearLayout(ime)
    private fun label(sp:Int,tint:Int)=TextView(ime).apply {
        gravity=Gravity.CENTER;setTextColor(tint);textSize=sp.toFloat()
        setPadding(ime.dp(5),0,ime.dp(5),0)
    }
    private fun LinearLayout.button(name:String,style:Style,action:()->Unit):TextView {
        val key=ime.keyView(c,name,style,compact=rowHeight<39,click=action)
        addView(key,LinearLayout.LayoutParams(0,-1,1f))
        return key
    }
    private fun readout() {
        val result=dictatedText(partial,math)
        preview.text=when(result) {
            "\n" -> "↵"
            "\n\n" -> "↵ ↵"
            " " -> "Espace"
            "" -> if(math) "« x au carré plus un »" else "« Bonjour tout le monde »"
            else -> result
        }
        preview.setTextColor(if(result.isEmpty()) c.muted else c.accent)
    }
    private fun showModes() {
        modes.removeAllViews()
        for((i,title) in listOf("Texte","Maths").withIndex()) {
            val value=i==1
            modes.button(title,if(value==math) PRIMARY else ACTION) {
                math=value
                showModes()
                readout()
            }.isSelected=value==math
        }
    }
    fun open() {
        panel.removeAllViews()
        val height=saved.sumOf { it.layoutParams.height.coerceAtLeast(0) }.coerceAtLeast(ime.dp(rowHeight*6))
        val body=LinearLayout(ime).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(ime.dp(10),ime.dp(2),ime.dp(10),ime.dp(2))
        }
        panel.addView(body,-1,height)
        body.addView(modes,-1,ime.dp(rowHeight))
        showModes()
        body.addView(meter,LinearLayout.LayoutParams(-1,0,1.3f))
        repeat(13) {
            meter.addView(View(ime).apply {
                background=rounded(c.accent,ime.dp(4))
                scaleY=.15f
            },LinearLayout.LayoutParams(ime.dp(5),ime.dp(minOf(rowHeight,36))).apply {
                setMargins(ime.dp(2),0,ime.dp(2),0)
            })
        }
        body.addView(status,LinearLayout.LayoutParams(-1,0,1.1f))
        body.addView(preview,LinearLayout.LayoutParams(-1,0,1.5f))
        body.addView(hint,LinearLayout.LayoutParams(-1,0,1.4f))
        body.addView(buttons,-1,ime.dp(rowHeight))
        start()
    }
    private fun start() {
        if(done || recognizer!=null) return
        if(!ime.hasMicPermission()) { close();ime.askForMicrophone();return }
        stopping=false
        partial=""
        status.text="Connexion au micro…"
        hint.text="La dictée s’insère après une pause."
        readout()
        buttons.removeAllViews()
        buttons.button("Annuler",ACTION) { close() }
        buttons.button("Terminer",PRIMARY) { stop() }
        try {
            if(!SpeechRecognizer.isRecognitionAvailable(ime)) {
                failure("Active un service de reconnaissance vocale en français dans les paramètres du téléphone.")
                return
            }
            val engine=SpeechRecognizer.createSpeechRecognizer(ime)
            recognizer=engine
            engine.setRecognitionListener(Listener(engine))
            handler.postDelayed(timedOut,12000)
            engine.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE,"fr-FR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1)
            })
        } catch(_:RuntimeException) { failure("Vérifie l’accès au micro et le service vocal Android.") }
    }
    private fun listening() {
        if(stopping) return
        status.text="Je t’écoute…"
        handler.removeCallbacks(timedOut)
        handler.postDelayed(timedOut,60000)
    }
    private fun finishing() {
        if(stopping) return
        stopping=true
        status.text="Transcription…"
        buttons.getChildAt(1).apply { isEnabled=false;alpha=.5f }
        handler.removeCallbacks(timedOut)
        handler.postDelayed(timedOut,10000)
    }
    private fun stop() {
        if(stopping) return
        finishing()
        try { recognizer?.stopListening() }
        catch(_:RuntimeException) { failure("Réessaie la dictée.") }
    }
    private fun release(cancel:Boolean) {
        handler.removeCallbacks(timedOut)
        val engine=recognizer ?: return
        recognizer=null
        if(cancel) runCatching { engine.cancel() }
        runCatching { engine.destroy() }
    }
    private fun failure(message:String) {
        if(done) return
        release(true)
        status.text="Dictée interrompue"
        hint.text=message
        buttons.removeAllViews()
        buttons.button("Retour",ACTION) { close() }
        buttons.button("Réessayer",PRIMARY) { start() }
    }
    fun close(value:String?=null) {
        if(done) return
        done=true
        release(value==null)
        panel.removeAllViews()
        saved.forEach { panel.addView(it) }
        finish(value,math)
    }
    private inner class Listener(private val source:SpeechRecognizer):RecognitionListener {
        private fun current()=!done && recognizer===source
        private fun transcript(data:Bundle?)=data?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull { it.isNotBlank() }.orEmpty()
        override fun onReadyForSpeech(params:Bundle?) { if(current()) listening() }
        override fun onBeginningOfSpeech() { if(current()) listening() }
        override fun onRmsChanged(rmsdB:Float) {
            if(!current() || stopping || !rmsdB.isFinite()) return
            for(i in 0 until meter.childCount-1) meter.getChildAt(i).scaleY=meter.getChildAt(i+1).scaleY
            meter.getChildAt(meter.childCount-1).scaleY=((rmsdB+2)/12).coerceIn(.15f,1f)
        }
        override fun onPartialResults(data:Bundle?) {
            if(!current()) return
            val result=transcript(data)
            if(result.isNotBlank()) { partial=result;readout() }
        }
        override fun onEndOfSpeech() { if(current()) finishing() }
        override fun onResults(data:Bundle?) {
            if(!current()) return
            val result=transcript(data)
            if(result.isBlank()) failure("Je n’ai rien compris. Essaie de parler plus près du micro.")
            else close(dictatedText(result,math))
        }
        override fun onError(error:Int) {
            if(!current()) return
            failure(when(error) {
                SpeechRecognizer.ERROR_AUDIO,SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    "Vérifie l’accès au micro dans les paramètres du téléphone."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Le micro est occupé. Ferme l’autre dictée et réessaie."
                SpeechRecognizer.ERROR_NO_MATCH,SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    "Aucune phrase reconnue. Parle après le signal."
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
                    "Installe le français dans le service vocal Android."
                SpeechRecognizer.ERROR_NETWORK,SpeechRecognizer.ERROR_NETWORK_TIMEOUT,SpeechRecognizer.ERROR_SERVER ->
                    "Vérifie ta connexion ou le pack de français hors ligne."
                else -> "Le service vocal Android est indisponible. Réessaie."
            })
        }
        override fun onBufferReceived(buffer:ByteArray?) {}
        override fun onEvent(eventType:Int,params:Bundle?) {}
    }
}
