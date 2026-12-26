import fr.mathkeyboard.*
fun main() {
    val french=mapOf("a" to "àâäæ", "c" to "ç", "e" to "éèêë", "i" to "îï", "o" to "ôöœ", "u" to "ùûü", "y" to "ÿ")
    for((key,options) in french) for(ch in options) {
        check(ch.toString() in variantsFor(key))
        check(ch.uppercase() in variantsFor(key.uppercase()))
    }
    for(key in ('a'..'z')+('A'..'Z')+('0'..'9')) {
        val options=variantsFor(key.toString())
        val maxOptions=if(key.lowercaseChar()=='a') 8 else 7
        check(options.size in 1..maxOptions && options.toSet().size==options.size)
        check(key.toString() !in options)
    }
    check(variantsFor("a").joinToString("")=="@àâäæáãå")
    check(variantsFor("A").joinToString("")=="@ÀÂÄÆÁÃÅ")
    check("@" in variantsFor("q") && "@" in variantsFor("Q"))
    check("ẞ" in variantsFor("S") && "×" in variantsFor("X"))
    val marks=variantsFor(".")
    check(marks.size==9 && marks.toSet()==setOf(",", "?", "!", ";", ":", "’", "…", "·", "•"))
    check("’" in variantsFor("'"))
    check(variantsFor("2")==listOf("²","₂"))
    val examples=mapOf(
        "Deux x au carré moins cinq x plus deux." to "2x²−5x+2",
        "2 X au carré - 5 X + 2" to "2x²−5x+2",
        "x carré sur trois x" to "x²/(3x)",
        "un sur racine carrée de x" to "1/√(x)",
        "un sur ouvre la parenthèse x plus deux ferme la parenthèse" to "1/(x+2)",
        "racine carrée de 9" to "√(9)",
        "sinus de x plus cosinus de deux x" to "sin(x)+cos(2x)",
        "sinus d’x" to "sin(x)",
        "tangente de x" to "tan(x)",
        "logarithme népérien de x" to "ln(x)",
        "log de x" to "log(x)",
        "exponentielle de x" to "e^(x)",
        "x puissance douze moins x au cube" to "x¹²−x³",
        "x puissance moins deux" to "x^−2",
        "soixante et onze x" to "71x",
        "quatre-vingt-dix-neuf" to "99",
        "vingt-et-un" to "21",
        "zéro virgule cinq x" to "0,5x",
        "2,5 fois 4" to "2,5×4",
        "2 x 3" to "2×3",
        "x-sin(x)" to "x−sin(x)",
        "pi sur deux" to "π/2",
        "f de x égal x au carré" to "f(x)=x²",
        "x au carré plus y au carré égal z au carré" to "x²+y²=z²",
        "alpha plus bêta" to "α+β",
        "Ma formule ici." to "Ma formule ici."
    )
    for((raw,expected) in examples) check(dictatedText(raw,true)==expected) { "$raw → "+dictatedText(raw,true) }
    for(text in examples.values.take(23)) graphCurve(graphFormula(text),false)
    check(dictatedText("Deux x au carré",false)=="Deux x au carré")
    check(dictatedText("À la ligne.",false)=="\n")
    check(dictatedText("nouveau paragraphe",false)=="\n\n")
    check(dictatedText("point d’interrogation",false)==" ?")
    check(dictatedText("J’ai oublié un point",false)=="J’ai oublié un point")
    check(spacedDictation("toi",'a',null)==" toi")
    check(spacedDictation("toi",' ','x')=="toi ")
    check(spacedDictation(",", 'a',null)==",")
    check(spacedDictation("\n",'a','b')=="\n")
    check(spacedDictation("école",'’',null)=="école")
    println("Dictée validée, ${examples.size} exemples en mode Maths et 10 cas de texte")
    check(transform("2x²−5x+2",true).text=="(2x − 1) · (x − 2)")
    check(transform("x²−5x+6=0",true).text=="(x − 2) · (x − 3) = 0")
    check(transform("f(x)=x²+6x+9",true).text=="(x + 3)²")
    check(transform("2x²+2",true).text=="2 · (x² + 1)")
    check(transform("x²+1",true).notice?.contains("aucune racine réelle")==true)
    check(transform("x^2−2",true).text=="(x + √(2)) · (x − √(2))")
    check(transform("3x²−12x",true).text=="3 · x · (x − 4)" || transform("3x²−12x",true).text=="3 · (x − 4) · x")
    check(transform("−4x²−4x−1",true).text=="−(2x + 1)²")
    for(a in -4..4) if(a!=0) for(b in -5..5) for(c in -4..4) {
        val s="($a)x²+($b)x+($c)"
        val form=transform(s,true).text
        val g=parseFun(form)
        for(x in listOf(-1.25,0.0,2.25)) check(kotlin.math.abs(g.at(x)-(a*x*x+b*x+c))<1e-8) { "$s → $form" }
    }
    for(s in listOf("0,5x²−1,5x+1","x²/3−4/3","(3x+1)(2x−5)","−x²+2x+3")) {
        val form=transform(s,true).text
        for(x in listOf(-3.2,0.0,4.0)) check(kotlin.math.abs(parseFun(form).at(x)-parseFun(s).at(x))<1e-8)
    }
    for(limitsOn in listOf(false,true)) {
        fun table(s:String,k:Int)=variation(parseFun(s),k,-6.8,6.8,limitsOn)
        check(table("sinx",1).formula=="cos(x)")
        check(table("sin x",2).formula=="−sin(x)")
        check(table("logx",1).formula=="1/(x·ln(10))")
        check(table("logx",2).formula=="−1/(x²·ln(10))")
        check(table("lnx",1).formula=="1/x")
        check(table("lnx",2).formula=="−1/x²")
        check(table("(x²−1)/(x−1)",1).formula=="1")
        check(table("(x²−1)/(x−1)",2).bounds[1].excluded)
        check(table("x³/3",1).formula=="x²")
    }
    for(deg in listOf(false,true)) for(s in listOf("sinx","cosx","sin(2x)","logx","lnx","x²+3x+1","x/√(x²+1)","1/(1+x²)","1/x","√(x)","1/√(x)","e^x","2x/(x²+1)","cos(x²)","sinx²","1/(x+3)²","x^(-2)","(x²−1)/(x−1)")) {
        val f=parseFun(s,deg)
        val fp=f.derivative()
        val fpp=fp.derivative()
        val p=antiderivative(f,deg)
        for(x in listOf(.51,1.37,2.41)) {
            val h=1e-4
            fun near(actual:Double,expected:Double,tol:Double=1e-5) {
                check(kotlin.math.abs(actual-expected)<tol*(1+kotlin.math.abs(expected))) { "$s à $x, degrés $deg, $actual ≠ $expected" }
            }
            near(fp.at(x),(f.at(x+h)-f.at(x-h))/(2*h))
            near(fpp.at(x),(f.at(x+h)+f.at(x-h)-2*f.at(x))/(h*h))
            for(d in listOf(fp,fpp)) if(d.pretty().length<=160) near(parseFun(d.pretty(),deg).at(x),d.at(x),1e-8)
            if(p!=null) {
                near((p.at(x+h)-p.at(x-h))/(2*h),f.at(x))
                near(parseFun(p.formula,deg).at(x),p.at(x))
            }
        }
    }
    val square=parseFun("x²")
    val int2=integralAnswer(square,integrate(square,0.0,2.0))
    check(int2.text.contains("F(x) = x³/3 + C") && int2.text.contains("8/3"))
    check(int2.antiderivative=="x³/3")
    check(primitive(parseFun("sinx"))=="−cos(x)")
    check(primitive(parseFun("logx"))=="(x·ln(x) − x)/ln(10)")
    check(boundNumber("π/2",false)==Math.PI/2)
    check(integralAnswer(parseFun("sin(x²)"),integrate(parseFun("sin(x²)"),0.0,1.0)).notice!=null)
    check(solveEquation("x²−5x+6=0").text=="x = 2  ou  3")
    check(solveEquation("2x+3≥7").text=="S = [2 ; +∞[")
    check(solveEquation("x²≤0").text=="S = {0}")
    check(solveEquation("−2x>6").text=="S = ]−∞ ; −3[")
    check(solveEquation("x²+1=0").text=="Aucune solution réelle")
    check(linearSystem("2x+y=5","x−y=1").text=="x = 2    y = 1")
    check(transform("x²−9",true).text=="(x + 3) · (x − 3)")
    check(transform("(x+3)²",false).text=="x² + 6x + 9")
    check(exactCalculation("1/3+1/6",false).exact=="1/2")
    check(primitive(parseFun("x²"))=="x³/3")
    check(toLatex("(x²+1)/√(x)")=="\\frac{x^{2}+1}{\\sqrt{x}}")
    check(toLatex("x²+y²=z²")=="x^{2}+y^{2}=z^{2}")
    check(toLatex("α/β")=="\\frac{\\alpha }{\\beta }")
    check(runCatching { parseFun("x+y") }.isFailure)
    check(matrix("1 2; 3 4","Déterminant").text=="det A = −2")
    check(matrix("1 2; 3 4","Inverse").text.contains("−2"))
    check(matrix("1 2; 3 4","A × B","2 0; 1 2").text.contains("10"))
    check(complex("(2+3i)/(1−i)").text=="−0,5 + 2,5i")
    check(elements.size==118 && elements.last().symbol=="Og" && elements[25].name=="Fer")
    check(molar("H₂O").text.contains("18,015"))
    check(molar("Ca(OH)2").text.contains("74,092"))
    check(balance("Fe + O2 = Fe2O3").text=="4Fe + 3O₂ → 2Fe₂O₃")
    check(balance("H₂+O₂→H₂O").text=="2H₂ + O₂ → 2H₂O")
    check(runCatching { balance("Fe=Na") }.isFailure)
    check(laws[0].evaluate(listOf(10.0,9.81)).text=="98,1 N")
    check(laws.last().evaluate(listOf(.001)).text.trim()=="3")
    check(convert("Température","°C","K",0.0)==273.15)
    check(convert("Vitesse","km/h","m/s",36.0)==10.0)
    check(Stats(listOf(1.0,2.0,3.0,4.0)).variance==1.25)
    check(regression(listOf(1.0,2.0,3.0),listOf(3.0,5.0,7.0)).text.startsWith("y = 2x + 1"))
    check(kotlin.math.abs(normal(1.96)-.9750021)<.000001)
    check(binomial(10,3,.5).text.contains("0,1171875"))
    check(counting(10,3).text.contains("120"))
    val area=integrate(parseFun("x"),-1.0,1.0)
    check(kotlin.math.abs(area.surface-1)<1e-8 && kotlin.math.abs(area.integral)<1e-8)
    check(runCatching { integrate(parseFun("1/x"),-1.0,1.0) }.isFailure)
    check(intersections(parseFun("x²"),parseFun("x"),-2.0,2.0)==listOf(0.0,1.0))
    check(tangent(parseFun("x²"),2.0)==(4.0 to -4.0))
    val report=study(parseFun("x³−3x"),-6.8,6.8,1.0)
    check(report.any { it.detail.contains("Inflexion") })
    check(report.any { it.detail.contains("Maximum local") })
    check(study(parseFun("1/x"),-6.8,6.8,2.0).any { it.detail.contains("Verticale") })
    fun fn(text:String,deg:Boolean=false)=graphCurve(graphFormula(text),deg)
    fun limits(text:String,order:Int=0)=variation(fn(text),order,-6.8,6.8,true)
    val inf=Double.POSITIVE_INFINITY
    val inverse=limits("1/x")
    check(inverse.global && inverse.signs==listOf(-1,-1))
    check(inverse.bounds.first().fromRight==0.0 && inverse.bounds.last().fromLeft==0.0)
    check(inverse.bounds[1].excluded && inverse.bounds[1].fromLeft==-inf && inverse.bounds[1].fromRight==inf)
    check(inverse.bounds.none { it.x.isInfinite() && it.excluded })
    val evenPole=limits("1/(x-25)²").bounds[1]
    check(evenPole.x==25.0 && evenPole.fromLeft==inf && evenPole.fromRight==inf)
    check(limits("(3x²+2)/(x²+1)").bounds.last().fromLeft==3.0)
    check(limits("1/(x²-2)").bounds.count { it.excluded }==2)
    val cancelled=limits("(x²−1)/(x−1)").bounds[1]
    check(cancelled.excluded && cancelled.fromLeft==2.0 && cancelled.fromRight==2.0)
    val log=limits("ln(x)")
    check(log.signs==listOf(null,1) && log.bounds[1].fromLeft==null && log.bounds[1].fromRight==-inf)
    check(limits("e^x").bounds.first().fromRight==0.0)
    check(limits("e^x").bounds.last().fromLeft==inf)
    check(limits("√(x)").bounds[1].let { !it.excluded && it.value==0.0 && it.slope.isNaN() })
    check(limits("√(x²−2)").signs==listOf(-1,null,1))
    val normalized=limits("x/√(x²+1)")
    check(normalized.global && normalized.signs==listOf(1))
    check(normalized.bounds.first().fromRight== -1.0 && normalized.bounds.last().fromLeft==1.0)
    for(i in 0..2) {
        val ratio=limits("(2x²)/(3x)",i).bounds[1]
        val expected=if(i==1) 2.0/3 else 0.0
        check(ratio.excluded && ratio.fromLeft==expected && ratio.fromRight==expected)
        val pole=limits("1/x",i).bounds[1]
        check(pole.fromLeft==-inf && pole.fromRight==if(i==1) -inf else inf)
        val root=limits("1/√(x)",i).bounds[1]
        check(root.fromLeft==null && root.fromRight==if(i==1) -inf else inf)
        val trig=limits("tan(x)",i)
        check(!trig.global && trig.bounds.count { it.excluded }==4)
        check(trig.bounds.filter { it.excluded }.all { it.fromLeft==inf && it.fromRight==(if(i==1) inf else -inf) })
    }
    val zoomed=variation(fn("x³−3x"),0,2.0,4.0)
    check(zoomed.bounds.size==2 && !zoomed.limits)
    check(variation(fn("x³−3x"),0,2.0,4.0,true).bounds.map { it.x }==listOf(-inf,-1.0,1.0,inf))
    check(!limits("sin(x)").global)
    check(runCatching { fn("(2x²)/(3×)") }.isFailure)
    check(graphSuggestion("(2x²)/(3×)",false)=="(2x²)/(3x)")
    check(graphSuggestion("f(x) = (2×x²) / (3 × )",false)=="(2×x²)/(3x)")
    check(graphSuggestion("2×",false)=="2x")
    for (s in listOf("3×x","2×(x+1)","3×2","(2x²)/(3×","3×)+", "mot×", "3××", "x+"))
        check(graphSuggestion(s,false)==null)
    check(calculationSuffix("3×",false)==null)
    check(calculationSuffix("3×2",false)==" = 6")
    for(s in listOf("(2x²)/(3x)","(2×x^2)÷(3×x)","2xx/(3x)")) {
        val line=fn(s)
        check(line.at(0.0).isNaN() && line.at(3.0)==2.0 && line.at(-3.0)==-2.0)
        for(order in 0..2) {
            val v=variation(line,order,-6.8,6.8)
            check(v.signs==if(order==0) listOf(1,1) else listOf(0,0))
            check(v.bounds[1].x==0.0 && v.bounds[1].value.isNaN())
            if(order>0) check(v.bounds.last().value==if(order==1) 2.0/3 else 0.0)
        }
    }
    val cubic=fn("x³−3x")
    val t=variation(cubic,0,-3.0,3.0)
    check(t.signs==listOf(1,-1,1))
    check(t.bounds.map { it.x }==listOf(-3.0,-1.0,1.0,3.0))
    check(t.bounds.map { it.value }==listOf(-18.0,2.0,-2.0,18.0))
    check(variation(cubic,1,-3.0,3.0).signs==listOf(-1,1))
    check(variation(cubic,2,-3.0,3.0).formula=="6x")
    check(variation(cubic,2,-3.0,3.0).signs==listOf(1))
    check(variation(fn("x²"),2,-3.0,3.0).signs==listOf(0))
    check(variation(fn("1/x"),0,-3.0,3.0).signs==listOf(-1,-1))
    check(variation(fn("1/x"),2,-3.0,3.0).bounds[1].value.isNaN())
    check(variation(fn("x/x"),1,-2.0,2.0).bounds[1].value.isNaN())
    check(variation(fn("1/(x-0.7)²"),0,-3.0,3.0).bounds[1].value.isNaN())
    check(variation(fn("ln(x)"),0,-3.0,3.0).signs==listOf(null,1))
    check(variation(fn("√(x)"),0,-3.0,3.0).bounds[1].value==0.0)
    val radical=variation(fn("√(x²−2)"),0,-3.0,4.0)
    check(radical.signs==listOf(-1,null,1))
    check(radical.bounds.slice(1..2).all { it.value==0.0 && it.slope.isNaN() })
    check(variation(fn("1/√(x²−2)"),0,-3.0,4.0).bounds.slice(1..2).all { it.value.isNaN() })
    for (i in 0..2) {
        val root=variation(fn("1/√(x)"),i,-3.0,4.0)
        check(root.signs==listOf(null,if(i==1) 1 else -1))
        check(root.bounds[1].value.isNaN())
        check(root.bounds.last().value==listOf(0.5,-0.0625,0.0234375)[i])
    }
    check(variation(fn("sin(x)",true),0,-180.0,180.0).signs==listOf(-1,1,-1))
    check(variation(fn("cos(x)"),2,-2.0,2.0).signs==listOf(-1,1))
    check(variation(fn("e^x"),2,-2.0,2.0).signs==listOf(1))
    check(variation(fn("x⁴"),2,-3.0,3.0).signs==listOf(-1,1))
    check(fn("f(x) = x² − 2x + 1").at(3.0)==4.0)
    check(fn("y=2(x+1)(x-1)").at(2.0)==6.0)
    check(fn("2*x^3").at(-2.0)==-16.0)
    check(fn("1/x").at(0.0).isNaN())
    check(fn("1/x").at(-2.0)==-0.5)
    check(fn("√(x)").at(-1.0).isNaN())
    check(fn("√(x)").at(9.0)==3.0)
    check(fn("sin(x)").at(Math.PI/2)==1.0)
    check(fn("sin(x)",true).at(90.0)==1.0)
    check(fn("tan(x)",true).at(90.0).isNaN())
    check(fn("cos(x)/(x²+1)").at(0.0)==1.0)
    check(fn("¹⁄₂x").at(5.0)==2.5)
    check(fn("0,5x").at(2.0)==1.0)
    check(fn("ln(x)").at(1.0)==0.0)
    check(fn("log(x)").at(100.0)==2.0)
    for (bad in listOf("bonjour","x+","sin(","(","x^","x".repeat(165))) {
        check(runCatching { fn(bad) }.isFailure)
    }
    fun formula(top:String,bottom:String)=FormulaStage.START.text+top+FormulaStage.DENOMINATOR.text+bottom+FormulaStage.END.text
    check(formula(mathToken("cos")+"x)","x²+1")=="(cos(x))/(x²+1)")
    check(calculationSuffix(formula("cos(0)","2²+1"),false)==" = 0,2")
    check(calculationSuffix(formula("3²","√(9)"),false)==" = 3")
    check(calculationSuffix(formula("sin(30)","cos(0)"),true)==" = 0,5")
    check(calculationSuffix(formula("ln(e)","log(100)"),false)==" = 0,5")
    check(calculationSuffix(formula("1","0"),false)==null)
    check(calculationSuffix(formula("x²","1"),false)==null)
    fun fraction(a:String,b:String)=a.map { fractionKey(FractionPart.TOP,it) }.joinToString("")+"⁄"+b.map { fractionKey(FractionPart.BOTTOM,it) }.joinToString("")
    check(fraction("12","34")=="¹²⁄₃₄")
    check(fraction("x+1","n−2")=="ˣ⁺¹⁄ₙ₋₂")
    check(calculationSuffix(fraction("3","4"),false)==" = 0,75")
    check(calculationSuffix("¹⁄₂+¹⁄₄",false)==" = 0,75")
    check(calculationSuffix("¹⁄₀",false)==null)
    check(calculationSuffix(fraction("1+2","3+3"),false)==" = 0,5")
    check(listOf("sin","3","0",")","=","0",",","5").joinToString("") { mathToken(it) } == "sin(30)=0,5")
    check(mathToken("²")=="²")
    check(calculationSuffix("Test 2³+1",false)==" = 9")
    check(calculationSuffix("x=sin(30)",true)==" = 0,5")
    check(calculationSuffix("x²+",false)==null)
    val powers = mapOf("2¹⁰" to "1024", "3²+4²" to "25", "(2+3)³" to "125", "−2²" to "-4", "7⁰" to "1")
    for ((input, expected) in powers) check(Calculator(input,false).result()==expected)
    for (name in listOf("Grec minuscule","Grec majuscule")) check(catalog.getValue(name).split(" ").distinct().size >= 24)
    val cases = mapOf("2+3×4" to "14", "2^3^2" to "512", "−3^2" to "-9",
        "√(81)" to "9", "1,5÷3" to "0,5", "sin(30)" to "0,5",
        "log(100)" to "2", "ln(e)" to "1", "25%" to "0,25")
    for ((input, expected) in cases) check(Calculator(input,true).result()==expected) { input }
    check(Calculator("sin(π÷2)",false).result()=="1")
    for (bad in listOf("1÷0","√(−1)","tan(90)","2+","sin(","1,,5"))
        check(runCatching { Calculator(bad,true).result() }.isFailure)
    check(catalog.values.all { it.split(" ").none(String::isEmpty) })
    check(matPlus.keys.toList()==listOf("Algèbre","Géométrie","Analyse"))
    check(matPlus.values.map { it.flatten().size }==listOf(25,15,25))
    for((title,rows) in matPlus) {
        check(rows.size==4 && rows.all { it.size in 2..7 })
        check(rows.flatten().distinct()==catalog.getValue(title).split(" "))
    }
    println("Calculs, saisie, graphes, variations et trois onglets MAT+ validés")
}
