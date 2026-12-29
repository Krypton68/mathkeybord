package fr.mathkeyboard

import java.text.Normalizer
import java.util.Locale

// Text mode keeps the recognizer's spelling and capitalization. Commands must
// occupy the whole utterance so they cannot erase words in ordinary sentences.
private val punctuation=mapOf(
    "a la ligne" to "\n", "nouvelle ligne" to "\n", "retour a la ligne" to "\n",
    "nouveau paragraphe" to "\n\n", "virgule" to ",", "point" to ".",
    "point d'interrogation" to " ?", "point d'exclamation" to " !",
    "deux points" to " :", "point virgule" to " ;", "espace" to " "
)
private val accents=Regex("\\p{M}+")
private fun folded(s:String)=Normalizer.normalize(s.lowercase(Locale.FRENCH),Normalizer.Form.NFD)
    .replace(accents,"").replace('’','\'')
private val simpleNumbers=("zero un deux trois quatre cinq six sept huit neuf dix onze douze treize quatorze quinze seize").split(" ")
private val smallNumbers=buildMap {
    simpleNumbers.forEachIndexed { index,name -> put(name,index.toString()) }
    put("une","1")
    for(i in 17..19) put("dix "+simpleNumbers[i-10],i.toString())
    for((base,name) in listOf(20 to "vingt",30 to "trente",40 to "quarante",50 to "cinquante",60 to "soixante",80 to "quatre vingt")) {
        put(name,base.toString())
        for(i in 1..(if(base>=60)19 else 9)) {
            val item=if(i<=16) simpleNumbers[i] else "dix "+simpleNumbers[i-10]
            put(name+(if((i==1 || i==11) && base!=80)" et " else " ")+item,(base+i).toString())
        }
    }
    put("quatre vingts","80");put("cent","100");put("mille","1000")
}

private val mathWords=smallNumbers+mapOf(
    "plus" to "+","moins" to "−","fois" to "×","multiplie par" to "×","multipliee par" to "×",
    "divise par" to "/","divisee par" to "/","sur" to "/", "egal" to "=","egal a" to "=",
    "egale" to "=","egale a" to "=","est egal a" to "=","vaut" to "=",
    "different de" to "≠","est different de" to "≠","egal barre" to "≠",
    "appartient" to "∈","appartient a" to "∈",
    "n ' appartient pas" to "∉","n ' appartient pas a" to "∉",
    "n appartient pas" to "∉","n appartient pas a" to "∉",
    "ouvre l ' accolade" to "{","ouvre accolade" to "{","accolade ouvrante" to "{",
    "ferme l ' accolade" to "}","ferme accolade" to "}","accolade fermante" to "}",
    "superieur a" to ">","inferieur a" to "<","superieur ou egal a" to "≥","inferieur ou egal a" to "≤",
    "virgule" to ",","point" to ".","pour cent" to "%",
    "ouvre la parenthese" to "(","ouvre parenthese" to "(","parenthese ouvrante" to "(",
    "ferme la parenthese" to ")","ferme parenthese" to ")","parenthese fermante" to ")",
    "carre" to "²","au carre" to "²","au cube" to "³","cube" to "³","puissance" to "^",
    "a la puissance" to "^","exposant" to "^",
    "racine" to "√","racine carree" to "√","sqrt" to "√","sinus" to "sin","cosinus" to "cos",
    "tangente" to "tan","arc tangente" to "arctan","logarithme neperien" to "ln",
    "logarithme naturel" to "ln","helene" to "ln","elle n" to "ln","elle enne" to "ln","elle haine" to "ln",
    "logarithme decimal" to "log","logarithme" to "log","exponentielle" to "exp",
    "iks" to "x","ix" to "x","i grec" to "y","igrec" to "y","zed" to "z","f de x" to "f(x)",
    "te" to "t","temps" to "t","f de t" to "f(t)","f de te" to "f(t)","f du temps" to "f(t)",
    "infini" to "∞","integrale" to "∫","somme" to "∑",
    "alpha" to "α","beta" to "β","gamma" to "γ","delta" to "δ","epsilon" to "ε","zeta" to "ζ",
    "eta" to "η","theta" to "θ","iota" to "ι","kappa" to "κ","lambda" to "λ","mu" to "μ",
    "nu" to "ν","xi" to "ξ","omicron" to "ο","pi" to "π","rho" to "ρ","sigma" to "σ",
    "tau" to "τ","upsilon" to "υ","phi" to "φ","khi" to "χ","psi" to "ψ","omega" to "ω"
)
private val functions=setOf("√","sin","cos","tan","arctan","log","ln","exp")
private val wordOrSymbol=Regex("""[a-z]+|[0-9]+(?:[.,][0-9]+)?|[^\s]""")
private val compoundWord=Regex("""\b[a-z]+(?:-[a-z]+)+\b""")
// French recognition can transcribe the spoken letters L N as HLN or H.L.N.
// Leave words containing these letters intact, but accept joined forms like lnx.
private val spokenLn=Regex("""(?<![a-z])(?:h[.\s-]*)?l[.\s-]*n\.?(?=[xt]\b|[^a-z]|$)""")
private val digits=Regex("[0-9]+")
private val decimal=Regex("[0-9]+([.,][0-9]+)?")
private val names=setOf("x","y","z","a","b","c","n","i","e","t","k","u","v","π")
private fun mathDictation(s:String):String? {
    val expanded=compoundWord.replace(spokenLn.replace(s,"ln ")) { smallNumbers[it.value.replace('-',' ')] ?: it.value }
    val words=wordOrSymbol.findAll(expanded.replace("d'","de ")
        .replace("-","−").replace("*","×").replace("÷","/")).map { it.value }.toList()
    if(words.isEmpty() || words.size>200) return null
    val tokens=mutableListOf<String>()
    var i=0
    while(i<words.size) {
        var next=words[i]
        var length=1
        for(n in minOf(words.size-i,5) downTo 1) {
            val symbol=mathWords[words.subList(i,i+n).joinToString(" ")] ?: continue
            next=symbol;length=n;break
        }
        i+=length
        when {
            next=="de" && tokens.lastOrNull() in functions -> continue
            next in names || next in functions || next=="f(x)" || next=="f(t)" || decimal.matches(next) -> tokens+=next
            next.length==1 && next[0] in "αβγδεζηθικλμνξοπρστυφχψω+−×/=≠<>≥≤∈∉(){}√^.,%∞∫∑$superscripts" -> tokens+=next
            else -> return null // Preserve the full utterance if it contains unknown words.
        }
    }
    val out=StringBuilder()
    var j=0
    fun peek(offset:Int=0)=tokens.getOrNull(j+offset).orEmpty()
    fun exponent() {
        when(peek()) {
            "²","³" -> out.append(tokens[j++])
            "^" -> {
                j++
                if(digits.matches(peek())) for(c in tokens[j++]) out.append(superscripts[c-'0'])
                else out.append('^')
            }
        }
    }
    fun operand():Boolean {
        if(peek()=="−") { out.append("−"); j++ }
        if(peek()=="(") {
            var depth=0
            do {
                val part=tokens.getOrNull(j++) ?: return false
                if(part=="(") depth++
                if(part==")") depth--
                out.append(part)
            } while(depth>0)
            return true
        }
        if(decimal.matches(peek())) {
            out.append(tokens[j++])
            if(peek() in setOf(",",".") && digits.matches(peek(1))) out.append(tokens[j++]).append(tokens[j++])
            if(peek() !in names) return true
        }
        if(peek() !in names) return false
        out.append(tokens[j++])
        return true
    }
    while(j<tokens.size) {
        val token=peek()
        when {
            token in functions -> {
                j++
                out.append(if(token=="exp") "e^" else token)
                if(peek()=="(") continue
                out.append('(')
                // Saying just “LN” starts a formula, exactly like tapping the ln key.
                if(token=="ln" && j==tokens.size) continue
                if(!operand()) return null
                exponent()
                out.append(')')
            }
            token=="^" -> exponent()
            // Some French recognizers transcribe "deux fois trois" as "2 x 3".
            token=="x" && decimal.matches(tokens.getOrNull(j-1).orEmpty()) && decimal.matches(peek(1)) -> {
                j++
                out.append('×')
            }
            token=="/" && decimal.matches(peek(1)) && peek(2) in names -> {
                j++
                out.append("/(")
                if(!operand()) return null
                exponent()
                out.append(')')
            }
            else -> { out.append(token);j++ }
        }
    }
    return out.toString()
}

fun dictatedText(raw:String,math:Boolean):String {
    val original=raw.trim()
    if(original.isEmpty() || original.length>800) return original
    val plain=folded(original).trimEnd('.','!','?').trimEnd()
    if(!math) return punctuation[plain] ?: original
    return mathDictation(plain) ?: original
}

// Insert one separator between successive phrases, never inside a formula.
fun spacedDictation(value:String,left:Char?,right:Char?):String {
    if(value.isEmpty()) return ""
    val before=left!=null && !left.isWhitespace() && left !in "([«’'-" &&
        !value.first().isWhitespace() && value.first() !in ".,;:!?)]’'"
    val after=right!=null && right.isLetterOrDigit() && !value.last().isWhitespace() && value.last() !in "([«’'-"
    return (if(before) " " else "")+value+(if(after) " " else "")
}
