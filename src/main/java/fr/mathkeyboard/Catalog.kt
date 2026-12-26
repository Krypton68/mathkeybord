package fr.mathkeyboard

// Each MAT+ tab fits four rows. The larger symbol search in MAT stays independent.
private fun symbolRows(vararg lines:String)=lines.map { it.split(" ") }
internal val matPlus=linkedMapOf(
    "Algèbre" to symbolRows("√ ∛ ∜ ² ³ ^ ≔ ∝","= ≠ < > ≤ ≥ ≡","∈ ∉ { } ℕ ℤ ℚ ℝ ℂ","× ÷ · ∘ ⊕ ⊗ ⇒ ⇔"),
    "Géométrie" to symbolRows("∠ ∟ ⊥ ∥","△ □ ○ ⌀","≅ ∼ ∆ πr² 2πr","a²+b²=c² ⁴⁄₃πr³"),
    "Analyse" to symbolRows("∫ ∬ ∭ ∮ ∂ ∇","∑ ∏ lim → Δ ∞","≈ ∼ ± ∓ ∀ ∃","∈ ∉ ℝ ∪ ∩ ⊂ ∅")
)

val catalog=linkedMapOf(
    "Analyse" to matPlus.getValue("Analyse").flatten().joinToString(" "),
    "Fractions et dérivées" to "½ ⅓ ⅔ ¼ ¾ ⅕ ⅛ ⁄ (a)/(b) f′(x) f″(x) dy/dx ∂f/∂x d²y/dx² limₓ→₀ ∫ₐᵇ ∫f(x)dx y′=ky y″+ω²y=0",
    "Algèbre" to matPlus.getValue("Algèbre").flatten().joinToString(" "),
    "Trigonométrie" to "π ° rad sin( cos( tan( arcsin( arccos( arctan( sinh( cosh( tanh( cot( sec( csc( sin²θ+cos²θ=1",
    "Géométrie" to matPlus.getValue("Géométrie").flatten().joinToString(" "),
    "Matrices" to "[ ] ( ) ; ⋮ ⋯ ⋱ det( tr( Aᵀ A⁻¹ Iₙ λ [[a,b],[c,d]]",
    "Probabilités" to "P(A) P(A|B) P(A∩B) ∪ ∩ Ω ∅ Aᶜ E(X) Var(X) n! C(n,k) ℙ ∼ 𝒩(μ,σ²)",
    "Statistiques" to "x̄ μ σ σ² Σ ρ n N Q₁ Q₂ Q₃ s² r² χ² Cov(X,Y) ∑xᵢ/n",
    "Vecteurs" to "⃗ u⃗ v⃗ a⃗ F⃗ i⃗ j⃗ k⃗ AB⃗ ‖u‖ · × ∧ ∇ ∇· ∇×",
    "Complexes" to "ℂ i i²=−1 z z̄ |z| arg(z) Re(z) Im(z) a+ib eⁱᶿ r·eⁱᶿ",
    "Mécanique du point" to "m t x v a g F p Eₖ F=ma p=mv ½mv² mgh Gm₁m₂/r²",
    "Solides" to "J I ω α τ L θ r M τ=Iα L=Iω ½Iω² r⃗×F⃗",
    "Fluides" to "ρ η ν Q p V Re Δp ρgh ρgV Q=Av p+½ρv²+ρgh",
    "Thermodynamique" to "T P V n R U H S Q W ΔU ΔH ΔS PV=nRT Q=mcΔT",
    "Optique" to "λ ν c n f′ θ α β γ c=λν n=c/v n₁sinθ₁=n₂sinθ₂",
    "Électromagnétisme" to "E⃗ B⃗ q Φ ε₀ μ₀ Ω U=RI P=UI F=qE ∇·B=0",
    "Nucléaire" to "α β⁻ β⁺ γ ν n p ⁴₂He ¹₀n ²³⁵U λ t½ E=mc²",
    "Chimie organique" to "– = ≡ ⌬ R– CH₃ CH₂ OH COOH NH₂ CHO C₆H₆ CH₃CH₂OH",
    "Atomistique" to "Z A N e⁻ p⁺ n⁰ ¹H ¹²C ¹⁶O 1s² 2s² 2p⁶ ↑ ↓ ↑↓",
    "Oxydoréduction" to "⇌ → + e⁻ H⁺ OH⁻ H₂O O₂ Fe²⁺ Fe³⁺ MnO₄⁻ SO₄²⁻ Ox Red Fe²⁺→Fe³⁺+e⁻",
    "Grec minuscule" to "α β γ δ ε ζ η θ ι κ λ μ ν ξ ο π ρ σ τ υ φ χ ψ ω ς ϕ ϵ",
    "Grec majuscule" to "Α Β Γ Δ Ε Ζ Η Θ Ι Κ Λ Μ Ν Ξ Ο Π Ρ Σ Τ Υ Φ Χ Ψ Ω",
    "Unités" to "m kg s A K mol cd Hz N Pa J W C V F Ω S Wb T H °C L eV m² m³ m·s⁻¹ m·s⁻² kg·m⁻³",
    "Exposants" to "⁰ ¹ ² ³ ⁴ ⁵ ⁶ ⁷ ⁸ ⁹ ⁺ ⁻ ⁼ ⁽ ⁾ ⁿ ⁱ ˣ ʸ ᵃ ᵇ ᶜ ᵐ ᵏ ^{ }",
    "Indices" to "₀ ₁ ₂ ₃ ₄ ₅ ₆ ₇ ₈ ₉ ₊ ₋ ₌ ₍ ₎ ₐ ₑ ₕ ᵢ ⱼ ₖ ₗ ₘ ₙ ₒ ₚ ᵣ ₛ ₜ ᵤ ᵥ ₓ _{ }",
)
