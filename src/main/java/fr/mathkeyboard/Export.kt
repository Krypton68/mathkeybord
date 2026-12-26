package fr.mathkeyboard

import android.app.Activity
import android.content.*
import android.graphics.*
import android.os.Bundle
import android.widget.Toast
import java.io.File

// The system document picker chooses the destination. No storage permission.
internal fun exportGraph(context:Context,view:GraphView,colors:Palette) {
    require(view.width>0 && view.height>0) { "Attends que le graphe s’affiche." }
    val scale=(1440f/view.width).coerceIn(.35f,2f)
    val width=(view.width*scale).toInt()
    val top=72
    val bitmap=Bitmap.createBitmap(width,top+(view.height*scale).toInt(),Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    canvas.drawColor(colors.canvas)
    val p=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=colors.text; textSize=34f;typeface=medium }
    val title="f(x) = "+view.formula+if(view.degrees) "    ·    DEG" else "    ·    RAD"
    if(p.measureText(title)>width-48) p.textSize*=(width-48)/p.measureText(title)
    canvas.drawText(title,24f,49f,p)
    canvas.translate(0f,top.toFloat());canvas.scale(scale,scale)
    view.draw(canvas)
    val file=File(context.cacheDir,"export-graphe.png")
    try {
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
        context.startActivity(Intent(context,SaveGraph::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch(e:Exception) {
        file.delete()
        error("Impossible d’ouvrir l’enregistreur Android.")
    } finally { bitmap.recycle() }
}
class SaveGraph:Activity() {
    private val source get()=File(cacheDir,"export-graphe.png")
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        if(state==null) try {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type="image/png";putExtra(Intent.EXTRA_TITLE,"MathKeyboard.png")
            },71)
        } catch(e:Exception) {
            Toast.makeText(this,"Aucun sélecteur de fichiers disponible.",Toast.LENGTH_LONG).show()
            source.delete();finish()
        }
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        try {
            val uri=data?.data
            if(resultCode==RESULT_OK && uri!=null) {
                source.inputStream().use { input ->
                    checkNotNull(contentResolver.openOutputStream(uri)).use { output -> input.copyTo(output) }
                }
                Toast.makeText(this,"Graphe enregistré.",Toast.LENGTH_SHORT).show()
            }
        } catch(e:Exception) {
            Toast.makeText(this,"Enregistrement impossible.",Toast.LENGTH_SHORT).show()
        } finally { source.delete();finish() }
    }
}
