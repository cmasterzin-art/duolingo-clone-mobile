package br.app.lingo.domain.writing

import br.app.lingo.domain.learning.ErrorCategory
import br.app.lingo.domain.learning.PedagogicalGrader
import java.text.Normalizer

enum class WritingFeedbackKind(val labelPt: String) {
    CONFIRMED_ERROR("Erro confirmado"), SUGGESTION("Sugestão"), INCONCLUSIVE("Avaliação inconclusiva")
}

data class WritingFeedbackItem(
    val kind: WritingFeedbackKind,
    val categoryLabelPt: String,
    val highlightedSpan: String,
    val essentialExplanationPt: String,
    val suggestedConstruction: String? = null,
    val deepDivePt: String? = null,
    val grammarNoteId: String? = null
)

data class WritingEvaluation(
    val items: List<WritingFeedbackItem>,
    val metCriteriaCount: Int,
    val totalCriteriaCount: Int,
    val summaryPt: String,
    val hasConfirmedErrors: Boolean
)

object WritingEngine {
    private val word = Regex("""[\p{L}\p{N}]+(?:'[\p{L}\p{N}]+)*""")

    private fun normalizedAnswer(raw: String): String =
        Normalizer.normalize(raw.replace('’', '\'').lowercase().trim(), Normalizer.Form.NFC)
            .replace(Regex("""\s+"""), " ")

    private fun normalizedAscii(raw: String): String =
        Normalizer.normalize(raw.replace('’', '\'').lowercase().trim(), Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "")
            .replace(Regex("""\s+"""), " ")

    fun wordCount(text: String): Int = word.findAll(normalizedAnswer(text)).count()

    fun evaluate(activity: WritingActivity, text: String): WritingEvaluation {
        val normalized = normalizedAnswer(text)
        val asciiWords = word.findAll(normalizedAscii(text)).map { it.value }.toList()
        val words = word.findAll(normalized).map { it.value }.toList()
        val searchable = asciiWords.joinToString(" ", prefix = " ", postfix = " ")
        val missing = activity.criteria.filterNot { criterion ->
            words.size >= criterion.minWords && (criterion.requiredAnyKeywords.isEmpty() ||
                criterion.requiredAnyKeywords.any { keyword ->
                    val phrase = word.findAll(normalizedAscii(keyword)).joinToString(" ") { it.value }
                    phrase.isNotEmpty() && " $phrase " in searchable
                })
        }

        val fixes = when (activity.courseId) {
            "en" -> english(text)
            "es" -> spanish(text)
            else -> emptyList()
        }
        val items = mutableListOf<WritingFeedbackItem>()
        if (fixes.isNotEmpty()) {
            // Apply only non-overlapping matched tokens. All items share one corrected draft, including its punctuation.
            val corrected = buildString {
                var start = 0
                for (fix in fixes.sortedBy { it.target.range.first }) {
                    if (fix.target.range.first < start) continue
                    append(text, start, fix.target.range.first)
                    append(matchCase(fix.target.value, fix.replacement))
                    start = fix.target.range.last + 1
                }
                append(text, start, text.length)
            }
            fixes.mapTo(items) {
                WritingFeedbackItem(WritingFeedbackKind.CONFIRMED_ERROR, it.category.labelPt, it.span,
                    it.reason, corrected, grammarNoteId = it.note)
            }
        }
        missing.mapTo(items) { criterion ->
            val hint = when {
                words.size < criterion.minWords -> "Você escreveu ${words.size} de ${criterion.minWords} palavras."
                else -> "Você pode usar expressões como ${criterion.requiredAnyKeywords.joinToString(", ")}."
            }
            WritingFeedbackItem(WritingFeedbackKind.SUGGESTION, "Objetivo da atividade", "",
                criterion.descriptionPt, deepDivePt = hint)
        }

        // Samples can confirm a familiar variant. A difference from a sample is never evidence of an error.
        if (fixes.isEmpty() && activity.sampleResponses.none {
                PedagogicalGrader.equivalent(activity.courseId, normalizedAnswer(it), normalized)
            }) {
            items += WritingFeedbackItem(WritingFeedbackKind.INCONCLUSIVE, "Escrita livre", "",
                if (words.isEmpty()) "Escreva uma resposta para que eu possa verificar o texto."
                else "As regras locais não permitem confirmar toda a construção ou o sentido do texto.")
        }
        val total = activity.criteria.size
        val met = total - missing.size
        val hasInconclusive = items.any { it.kind == WritingFeedbackKind.INCONCLUSIVE }
        val summary = when {
            fixes.isNotEmpty() -> "Revise os trechos destacados."
            hasInconclusive -> "Nenhum erro detectado pelas regras locais (cobertura limitada)."
            else -> "Nenhum erro confirmado."
        }
        return WritingEvaluation(items, met, total, "$met de $total critérios atendidos. $summary", fixes.isNotEmpty())
    }

    private data class Fix(
        val span: String, val target: MatchGroup, val replacement: String, val category: ErrorCategory,
        val reason: String, val note: String
    )

    private fun matchCase(original: String, replacement: String) = when {
        original.length > 1 && original == original.uppercase() -> replacement.uppercase()
        original.first().isUpperCase() -> replacement.replaceFirstChar { it.uppercaseChar() }
        else -> replacement
    }

    private fun pattern(source: String) = Regex(source, RegexOption.IGNORE_CASE)

    // Restrict subjects to clause boundaries: "Does she have", "Tom and she have" and
    // "the people on my bus are" do not establish a singular subject followed by a finite verb.
    private const val clause = """(?:^|[.!?;:\n]|\b(?:hi|hello|sorry|today|now),|\b(?:because|when|while|although|but|if|since|think|know)\b)[ \t]*"""
    private const val subjectPattern = """(?:he|she|it|they|we|you|(?:my|your|the|our|this|his|her|their|a)\s+""" +
        """(?:bus|train|flight|car|phone|friend|sister|brother|dog|cat))"""
    private val agreement = pattern(
        clause + """(($subjectPattern)\s+(are|is|don['’]t|have|has|doesn['’]t))\b"""
    )
    private val singular = mapOf("are" to "is", "don't" to "doesn't", "have" to "has")
    private val plural = mapOf("is" to "are", "doesn't" to "don't", "has" to "have")

    // Only words with a known initial sound. Spelling alone is unreliable for acronyms, h and u.
    private val vowelSound = setOf(
        "apple", "orange", "egg", "elephant", "umbrella", "idea", "owl", "animal", "airport",
        "office", "engineer", "artist", "actor", "actress", "apartment", "answer", "exam", "email",
        "old", "interesting", "important", "easy", "expensive", "english", "amazing", "ice",
        "hour", "honest", "honor", "honour", "heir", "unusual", "uncle", "island", "event"
    )
    private val consonantSound = setOf(
        "book", "bus", "train", "car", "dog", "cat", "house", "hotel", "horse", "bike", "banana",
        "boy", "girl", "man", "woman", "teacher", "student", "doctor", "friend", "pen", "table",
        "chair", "phone", "computer", "new", "big", "small", "good", "beautiful", "happy", "red",
        "university", "uniform", "user", "useful", "unit", "unique", "european", "one", "year"
    )
    private val article = pattern("""\b(a|an)\s+(\p{L}+)\b""")
    private val noLike = pattern("""\bI\s+(no)\s+like\b""")
    private val doubleNegative = pattern(
        """\b(?:(?:do|does|did|can|could|will|would)\s+not|(?:do|does|did|ca|could|wo|would)n['’]t|cannot|never)\s+""" +
            """(?:have|see|hear|know|find|want|like|need|buy|say|do|get|go|eat|saw|seen|had|said|went|did|found)\s+""" +
            """(nothing|nobody|nowhere|no one|no(?=\s+\p{L}))\b"""
    )
    private val refusal = pattern("""\b(?:say|said)\s+no$""")
    private val positives = mapOf("nothing" to "anything", "nobody" to "anybody", "nowhere" to "anywhere",
        "no one" to "anyone", "no" to "any")
    private val pastForms = mapOf("goed" to "went", "buyed" to "bought", "eated" to "ate")
    private val participles = mapOf("goed" to "gone", "buyed" to "bought", "eated" to "eaten")
    private val irregular = pattern("""\b(?:(have|has|had|['’]ve)\s+)?(goed|buyed|eated)\b""")

    private fun english(text: String): List<Fix> = buildList {
        for (match in agreement.findAll(text)) {
            val subject = match.groupValues[2]
            val verb = match.groups[3]!!
            val multiple = subject.lowercase() in setOf("they", "we", "you")
            val forms = if (multiple) plural else singular
            val correct = forms[normalizedAnswer(verb.value)] ?: continue
            val rule = if (multiple) "com o sujeito “$subject”" else "como “$subject” está no singular"
            val note = if (correct in setOf("is", "are")) "grammar-en-be" else "grammar-en-third-person"
            add(Fix(match.groupValues[1], verb, correct, ErrorCategory.SUBJECT_VERB_AGREEMENT,
                "Concordância verbal: $rule, utilize “$correct” em vez de “${verb.value}”.", note))
        }
        for (match in article.findAll(text)) {
            val token = match.groups[1]!!
            val next = match.groupValues[2]
            val expected = when (next.lowercase()) {
                in vowelSound -> "an"
                in consonantSound -> "a"
                else -> continue
            }
            if (expected.equals(token.value, ignoreCase = true)) continue
            val sound = if (expected == "an") "vocálico" else "consonantal"
            add(Fix(match.value, token, expected, ErrorCategory.ARTICLES,
                "Use “$expected” antes de “$next”, que começa com som $sound.", "grammar-en-articles-zero"))
        }
        for (match in noLike.findAll(text)) {
            add(Fix(match.value, match.groups[1]!!, "don't", ErrorCategory.NEGATION,
                "Para negar “like” com “I” no presente, use “don't like” ou “do not like”.", "grammar-en-do"))
        }
        for (match in doubleNegative.findAll(text)) {
            if (refusal.containsMatchIn(match.value)) continue
            val token = match.groups[1]!!
            val replacement = positives.getValue(token.value.lowercase())
            add(Fix(match.value, token, replacement, ErrorCategory.NEGATION,
                "Em inglês padrão, a negação já aparece no verbo. Para manter o sentido negativo, use “$replacement”.",
                "grammar-en-do"))
        }
        for (match in irregular.findAll(text)) {
            val token = match.groups[2]!!
            val perfect = match.groups[1] != null
            val forms = if (perfect) participles else pastForms
            val correct = forms.getValue(token.value.lowercase())
            val tense = if (perfect) "particípio" else "passado simples"
            add(Fix(token.value, token, correct, ErrorCategory.CONJUGATION,
                "Este verbo é irregular. No $tense, use “$correct”.",
                if (perfect) "grammar-en-present-perfect" else "grammar-en-past-simple"))
        }
    }

    // "La fiesta es en casa" describes an event. Restrict location checks to people,
    // physical objects and named places, followed by an explicit location.
    private const val places = "escuela|biblioteca|parque|plaza|centro|ciudad|calle|hotel|cocina|estación|" +
        "casa|playa|jardín|barrio|tienda|museo|hospital|restaurante|banco|aeropuerto|oficina"
    private const val objects = "mesa|silla|cama|bolsa|caja|mochila|libro|teléfono|coche"
    private const val physical = """(?:(?:el|la|mi|tu|su)\s+(?:$places|$objects|gato|perro|hermano|hermana|madre|padre|amigo|amiga|café|cafe|agua|sopa)|él|ella|usted|madrid|barcelona|lima)"""
    private const val location = """(?:aquí|allí|ahí|cerca de|lejos de|al lado de|encima de|en\s+""" +
        """(?:(?:la|el|mi|tu|su|una?)\s+(?:$places|$objects)|casa|madrid|barcelona|españa|méxico|lima|perú|brasil|argentina))"""
    private val misplacedSer = pattern(
        """(?:^|[.!?¿¡,:;\n]|\b(?:porque|pero|que)\b)[ \t]*((?:$physical\s+(es)|(?:yo\s+)?(soy)|(?:tú\s+)?(eres)|(?:nosotr[oa]s\s+)?(somos)|(?:ell[oa]s|ustedes)\s+(son))\s+$location)\b"""
    )
    private val estar = mapOf("soy" to "estoy", "eres" to "estás", "es" to "está", "somos" to "estamos", "son" to "están")
    private const val states = "bien|mal|muy|fr[ií][oa]|caliente|cansad[oa]|feliz|abiert[oa]|cerrad[oa]|list[oa]|enferm[oa]|ocupad[oa]|triste|content[oa]"
    private val unaccentedVerb = pattern(
        """\b$physical\s+(esta)\b(?=\s+(?:$location|en|$states)\b|[?!.]|$)|""" +
            """¿\s*(?:d[oó]nde|cómo)\s+(esta)\b(?=\s+(?:$physical|el|la|mi|tu|su)\b|\?)"""
    )
    private val coffee = pattern("""\b(?:el|un|mi|tu|su)\s+(cafe)\b""")
    private val cold = pattern("""\best[áa]\s+(?:muy\s+)?(frio|fria)\b""")
    private val pronoun = pattern("""\b(?:(tu)\s+(?:eres|estás|tienes|quieres|puedes|vives)|(el)\s+(?:es|está|tiene|quiere|puede|vive))\b""")
    private val question = pattern("""¿\s*(donde|como(?!\s+estas?\b)|cuando|quien|cuanto|que)\s+(?=(?:est[áa]s?|eres|es|tienes|cuesta|vives|quieres)\b)""")
    private val accents = mapOf("tu" to "tú", "el" to "él", "donde" to "dónde", "como" to "cómo",
        "cuando" to "cuándo", "quien" to "quién", "cuanto" to "cuánto", "que" to "qué",
        "cafe" to "café", "frio" to "frío", "fria" to "fría")

    private fun spanish(text: String): List<Fix> = buildList {
        for (match in misplacedSer.findAll(text)) {
            val verb = match.groups.drop(2).filterNotNull().single()
            val correct = estar.getValue(verb.value.lowercase())
            add(Fix(match.groupValues[1], verb, correct, ErrorCategory.CONJUGATION,
                "Para localizar uma pessoa ou um objeto, use “estar”. Aqui a forma é “$correct”.", "grammar-es-ser"))
        }
        for (match in unaccentedVerb.findAll(text)) {
            val verb = match.groups[1] ?: match.groups[2]!!
            add(Fix(verb.value, verb, "está", ErrorCategory.ACCENTUATION,
                "Aqui “está” é uma forma do verbo estar e leva acento. “Esta” sem acento acompanha um nome, como em “esta casa”.",
                "grammar-es-diacriticos"))
        }
        for (rule in listOf(pronoun, question, coffee, cold)) {
            for (match in rule.findAll(text)) {
                val token = match.groups.drop(1).filterNotNull().single()
                val correct = accents.getValue(token.value.lowercase())
                val usage = when (rule) {
                    pronoun -> "Como pronome pessoal"
                    question -> "Nesta pergunta direta"
                    else -> "Nesta palavra"
                }
                add(Fix(token.value, token, correct, ErrorCategory.ACCENTUATION,
                    "$usage, escreva “$correct” com acento.", "grammar-es-diacriticos"))
            }
        }
    }
}
