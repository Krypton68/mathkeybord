package fr.mathkeyboard

// Put @ immediately above A, then keep the usual French variants in order.
private val alternatives=mapOf(
    'a' to "@àâäæáãå", 'b' to "ḃḅḇ", 'c' to "çćčĉċ", 'd' to "ďđðḋ",
    'e' to "éèêëēęě", 'f' to "ḟƒ", 'g' to "ğĝġģ", 'h' to "ĥħḧḥ",
    'i' to "îïíìīĩį", 'j' to "ĵ", 'k' to "ķḱḳ", 'l' to "łĺļľ",
    'm' to "ḿṁṃ", 'n' to "ñńňņ", 'o' to "ôœöóòõø", 'p' to "ṕṗ",
    'q' to "@", 'r' to "ŕřŗ", 's' to "ßśšşŝș", 't' to "ťţțþ",
    'u' to "ùûüúūũů", 'v' to "ṽṿ", 'w' to "ŵẃẁẅ", 'x' to "×ẋẍ",
    'y' to "ÿýŷỳ", 'z' to "źżž",
    'α' to "ά", 'ε' to "έ", 'η' to "ή", 'ι' to "ίϊ", 'ο' to "ό", 'υ' to "ύϋ", 'ω' to "ώ",
    '\'' to "’‘«»\"′", '’' to "‘'«»", '"' to "«»“”„″", '.' to "•·…’;:!?,", ',' to "‚„",
    '!' to "¡‼", '?' to "¿‽", ':' to "∶÷", '`' to "´¨^~¯¸",
    '-' to "–—−", '+' to "±∓", '=' to "≠<>≤≥≈≡∈∉", '/' to "⁄÷\\", '*' to "×⋅∗",
    '(' to "{", ')' to "}",
    '<' to "≤«‹", '>' to "≥»›", '%' to "‰‱", '&' to "§¶", '#' to "№♯",
    '€' to "$£¥₹₽₩", '$' to "€£¥¢", '£' to "€$¥", '°' to "℃℉ºª"
)

internal data class MathBars(val symbol:String,val description:String)
internal val mathBars=mapOf(
    "|x|" to MathBars("|","Valeur absolue"),
    "‖x‖" to MathBars("‖","Norme")
)

internal fun variantsFor(label:String,math:Boolean=false):List<String> {
    // The existing brace stays directly above the opening parenthesis.
    if(math && label=="(") return listOf("|x|","{","‖x‖")
    val c=label.singleOrNull() ?: return emptyList()
    if(c in '0'..'9') {
        val i=c-'0'
        return listOf(superscripts[i].toString(),"₀₁₂₃₄₅₆₇₈₉"[i].toString())
    }
    val options=alternatives[c.lowercaseChar()] ?: return emptyList()
    return options.map { if(!c.isUpperCase()) it.toString() else if(it=='ß') "ẞ" else it.uppercase() }
}
