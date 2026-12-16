package br.app.lingo.domain.lexical

import java.text.Normalizer
import java.util.Locale

/** Original UTF-16 offsets, suitable for slicing Compose's AnnotatedString. */
data class Lexeme(
    val id: String,
    val start: Int,
    val end: Int,
    val form: String,
    val lemma: String,
    val translation: String?,
    val grammar: String,
    val example: String? = null,
    val examplePt: String? = null,
    val alternative: String? = null
)

private data class Meaning(
    val lemma: String,
    val translation: String?,
    val grammar: String,
    val sense: String = "",
    val alternative: String? = null
)

private data class Example(val target: String, val portuguese: String)

/** One immutable index per language, built only on first use. */
private class Dictionary(source: String) {
    val forms = mutableMapOf<String, Meaning>()
    val expressions = mutableMapOf<String, MutableList<List<String>>>()
    val examples = mutableMapOf<String, Example>()

    init {
        var grammar = ""
        source.lineSequence().map(String::trim).filter(String::isNotBlank).forEach { row ->
            when {
                row.startsWith('#') -> grammar = row.drop(1)
                row.startsWith('>') -> {
                    val (key, target, pt) = row.drop(1).split('|')
                    examples[key] = Example(target, pt)
                }
                else -> row.split('|').forEach { entry ->
                    val (words, gloss) = entry.split('=')
                    val variants = words.split(',')
                    val meaning = Meaning(
                        variants.first(), gloss.substringBefore('~'), grammar,
                        alternative = gloss.substringAfter('~', "").ifEmpty { null }
                    )
                    variants.forEach { form ->
                        check(forms.put(form, meaning) == null) { "Forma repetida: $form" }
                        if (' ' in form) {
                            expressions.getOrPut(form.substringBefore(' ')) { mutableListOf() }.add(form.split(' '))
                        }
                    }
                }
            }
        }
        expressions.values.forEach { it.sortByDescending { parts -> parts.size } }
    }
}

object Lexicon {
    private val english by lazy { Dictionary(englishEntries) }
    private val spanish by lazy { Dictionary(spanishEntries) }
    private val word = Regex("""(?i:[ap]\.m\.)|\p{L}[\p{L}\p{M}]*(?:['’‘´`\u2010\u2011-]\p{L}[\p{L}\p{M}]*)*""")
    private val toGo = listOf("to", "go")
    private val instruments = setOf("guitar", "piano", "violin", "drums", "flute", "bass", "cello", "trumpet")

    private fun dictionary(course: String) = when (course) {
        "en" -> english
        "es" -> spanish
        else -> null
    }

    internal fun entryCount(course: String): Int =
        dictionary(course)?.forms?.values?.distinctBy { it.lemma }?.size ?: 0

    fun isKnownForm(course: String, token: String): Boolean =
        dictionary(course)?.forms?.containsKey(normalized(token.trim())) == true

    internal fun expressionCount(course: String): Int =
        dictionary(course)?.forms?.values?.filter { ' ' in it.lemma }?.distinctBy { it.lemma }?.size ?: 0

    private fun normalized(form: String): String = Normalizer.normalize(form, Normalizer.Form.NFC)
        .lowercase(Locale.ROOT)
        .replace('’', '\'').replace('‘', '\'')
        .replace('´', '\'').replace('`', '\'')
        .replace('‐', '-').replace('‑', '-')

    /** Rehydrate optional details without guessing a sense from an isolated spelling. */
    fun details(course: String, word: Lexeme): Lexeme {
        val index = dictionary(course) ?: return word
        val example = index.examples[word.id.substringAfter(':')]
        val entry = index.forms[normalized(word.form)]
        return word.copy(
            example = example?.target,
            examplePt = example?.portuguese,
            alternative = entry?.takeIf { "$course:${it.lemma}" == word.id && it.translation == word.translation }?.alternative
        )
    }

    fun analyze(course: String, text: String): List<Lexeme> {
        val dictionary = dictionary(course) ?: return emptyList()
        val tokens = word.findAll(text).toList()
        val keys = tokens.map { normalized(it.value) }
        // Never join words across an answer blank or a punctuation boundary.
        val linked = BooleanArray(tokens.size) { i ->
            i > 0 && (tokens[i - 1].range.last + 1 until tokens[i].range.first).all { text[it].isWhitespace() }
        }
        return buildList {
            var i = 0
            while (i < tokens.size) {
                val key = keys[i]
                val phrase = dictionary.expressions[key]?.firstOrNull { parts ->
                    i + parts.size <= tokens.size &&
                        // "To go" is a takeaway order only in café contexts, not in "want to go home".
                        (parts != toGo || keys.getOrNull(i - 1) == "or" ||
                            (i == 0 || !linked[i]) && (i + 2 == tokens.size || keys.getOrNull(i + 2) == "please")) &&
                        (1 until parts.size).all { linked[i + it] && keys[i + it] == parts[it] }
                }
                val count = phrase?.size ?: 1
                val lookup = phrase?.joinToString(" ") ?: key
                val before = if (linked[i]) keys[i - 1] else ""
                val previous = if (linked[i] && linked[i - 1]) keys[i - 2] else ""
                val after = if (linked.getOrNull(i + count) == true) keys[i + count] else ""
                val next = if (after.isNotEmpty() && linked.getOrNull(i + count + 1) == true) keys[i + count + 1] else ""
                val meaning = contextual(course, lookup, previous, before, after, next) ?: dictionary.forms[lookup]
                val lemma = meaning?.lemma ?: lookup
                val senseKey = if (meaning == null || meaning.sense.isEmpty()) lemma else lemma + "#" + meaning.sense
                val example = if (meaning?.translation == null) null else dictionary.examples[senseKey]
                val start = tokens[i].range.first
                val end = tokens[i + count - 1].range.last + 1
                add(Lexeme(
                    id = "$course:$senseKey", start = start, end = end, form = text.substring(start, end),
                    lemma = lemma, translation = meaning?.translation, grammar = meaning?.grammar.orEmpty(),
                    example = example?.target, examplePt = example?.portuguese, alternative = meaning?.alternative
                ))
                i += count
            }
        }
    }

    // null uses the dictionary default. An unresolved sense must suppress that fallback.
    private fun ambiguous(key: String) = Meaning(key, null, "")

    private fun contextual(course: String, key: String, previous: String, before: String, after: String, next: String): Meaning? {
        if (course == "es") return when (key) {
            "mañana" -> if (before == "la" || before == "esta") Meaning("mañana", "manhã", "Substantivo", "morning") else null
            "banco" -> if (next == "parque" || after == "vacío") Meaning("banco", "banco de sentar", "Substantivo", "seat") else null
            "carta" -> if (after == "a" || before == "escribí" || after == "muy") Meaning("carta", "carta", "Substantivo", "letter") else null
            "bajo" -> when {
                after != "en" -> null
                before in setOf("yo", "me") || (before.isEmpty() && next in setOf("la", "el", "esta", "este")) ->
                    Meaning("bajar", "desço", "Verbo · presente")
                next in setOf("sal", "grasa", "grasas", "azúcar", "calorías", "sodio") ->
                    Meaning("bajo", "baixo", "Adjetivo", "low")
                else -> ambiguous(key)
            }
            "lista", "listo" -> if (before == "muy" || before == "es") Meaning("listo", "esperto", "Adjetivo", "clever", "inteligente") else null
            "malo" -> if (before == "está") Meaning("malo", "doente", "Adjetivo", "ill") else null
            "bueno" -> if (after == "con") Meaning("bueno", "bondoso", "Adjetivo", "kind") else null
            "clara" -> if (after == "es" || after == "y" || after == "notó") Meaning("clara", "Clara", "Nome próprio", "name") else null
            "casera", "casero" -> if (before == "el" || before == "la") Meaning("casero", "proprietário do imóvel", "Substantivo", "landlord") else null
            "fui", "fue", "fueron" -> if (after == "a" || after == "al") Meaning("ir", "ir", "Verbo · passado") else null
            "estudio" -> if (after == "español" || before == "yo") Meaning("estudiar", "estudo", "Verbo · presente") else null
            "trabajo" -> when {
                before in setOf("mi", "tu", "su", "el", "un", "este", "nuestro", "del") -> null
                before == "yo" || after in setOf("en", "desde", "con", "como", "hasta") -> Meaning("trabajar", "trabalho", "Verbo · presente")
                else -> null
            }
            "vino" -> when {
                before in setOf("el", "un", "este", "ese", "del", "mi", "de") -> null
                after == "a" || before in setOf("él", "ella") -> Meaning("venir", "veio", "Verbo · passado")
                else -> null
            }
            "como" -> if (before == "yo" || after == "pan") Meaning("comer", "como", "Verbo · presente") else null
            "piso" -> if (before in listOf("primer", "segundo", "tercer", "cuarto")) Meaning("piso", "andar", "Substantivo", "floor") else null
            "solo" -> if (before == "estoy" || before == "está") Meaning("solo", "sozinho", "Adjetivo", "alone") else null
            else -> null
        }
        return when (key) {
            "bank", "banks" -> if (before == "river" || next == "river") Meaning("bank", "margem", "Substantivo", "river", "beira") else null

            "book", "books", "booked", "booking" -> if (before == "to" || key == "booked" || after in listOf("a", "an", "my", "your", "our", "two", "rooms", "tickets")) Meaning("book", "reservar", "Verbo", "reserve", "agendar") else null
            "work", "works" -> if (before in listOf("at", "from", "my", "your", "our", "the", "of", "after", "before") || after == "updates") Meaning("work", "trabalho", "Substantivo", "job") else null
            "can" -> if (before == "a" && after == "of") Meaning("can", "lata", "Substantivo", "tin") else null
            "like" -> when {
                before in setOf("looks", "look", "feels", "sounds") -> Meaning("like", "como", "Preposição", "similar")
                before != "just" || previous in setOf("i", "we", "you", "they", "do") -> null
                previous in setOf("is", "are", "looks", "sounds", "feels", "it's", "he's", "she's") ->
                    Meaning("like", "como", "Preposição", "similar")
                else -> ambiguous(key)
            }
            "right" -> when {
                after in setOf("here", "there") -> Meaning("right", "bem", "Advérbio", "exactly")
                before in setOf("is", "are", "was", "you're", "that's") -> Meaning("right", "certo", "Adjetivo", "correct", "correto")
                else -> null
            }
            "left" -> when {
                after in setOf("it", "them", "me", "us", "him", "my", "his", "her", "your", "their", "our") -> Meaning("leave", "deixar", "Verbo · passado", "leaveBehind")
                after in listOf("arm", "hand", "leg", "foot") -> Meaning("left", "esquerdo", "Adjetivo")
                before in listOf("seats", "milk", "sugar", "rice", "battery", "time", "money") -> Meaning("left", "restante", "Adjetivo", "remaining", "que sobrou")
                before in listOf("just", "already", "i", "he", "we", "they", "she", "you", "have", "has", "everyone") -> Meaning("leave", "sair", "Verbo · passado", alternative = "partir")
                else -> null
            }
            "light", "lights" -> when {
                before in listOf("is", "very", "too", "quite", "so", "are", "feels") ||
                    after in listOf("bag", "suitcase", "jacket", "meal", "backpack", "luggage", "rain", "infection") ->
                    Meaning("light", "leve", "Adjetivo", "weight")
                else -> null
            }
            "board" -> if (before == "the") Meaning("board", "painel", "Substantivo", "screen") else null
            "points" -> if (after == "to") Meaning("point", "apontar", "Verbo", "indicate") else null
            "turn" -> if (before in listOf("my", "our", "your", "his", "their", "her")) Meaning("turn", "vez", "Substantivo", "occasion") else null
            "free" -> if (before == "park" || after in listOf("of", "entry", "wi-fi", "cancellation", "book", "library", "bike")) Meaning("free", "gratuito", "Adjetivo", "price", "de graça") else null
            "sign", "signed", "signing" -> if (after in listOf("my", "your", "the", "a", "every") || before == "to" || key != "sign") Meaning("sign", "assinar", "Verbo", "signature") else null
            "charge" -> if (before == "doesn't" || after == "with") Meaning("charge", "carregar a bateria", "Verbo", "power") else null
            "taken" -> if (before == "seat") Meaning("taken", "ocupado", "Adjetivo", "busy") else null
            "review" -> if (before == "let's" || before == "to") Meaning("review", "revisar", "Verbo", "study") else null
            "floor" -> if (before == "the") Meaning("floor", "chão", "Substantivo", "surface") else null
            "group" -> if (before == "i" && after == "my") Meaning("group", "agrupar", "Verbo", "organize") else null
            "smell" -> if (before in setOf("could", "can", "to")) Meaning("smell", "sentir o cheiro de", "Verbo", "sense") else null
            "reviews" -> if (before == "person" && after == "one") Meaning("review", "revisar", "Verbo", "study") else null
            "order" -> if (before in setOf("to", "always", "i", "we", "you")) Meaning("order", "pedir", "Verbo", "request") else null
            "fair" -> if (after == "compromise") Meaning("fair", "justo", "Adjetivo", "just") else null
            "file" -> if (after == "a" || before == "to") Meaning("file", "registrar", "Verbo", "lodge") else null
            "call" -> if (before in listOf("the", "a", "my")) Meaning("call", "ligação", "Substantivo", "phone") else null
            "past" -> if (before == "ten") Meaning("past", "minutos depois de", "Preposição", "minutes") else null
            "mind" -> if (before == "my" || before == "your") Meaning("mind", "mente", "Substantivo", "brain") else null
            "watch" -> if (before in listOf("my", "a", "your", "the")) Meaning("watch", "relógio de pulso", "Substantivo", "clock") else null
            "close" -> if (after == "to" || before == "very") Meaning("close", "perto", "Advérbio", "near") else null
            "change" -> when {
                before in setOf("my", "your", "some") || (before == "the" && previous in setOf("keep", "count", "gave", "give", "return", "take")) ->
                    Meaning("change", "troco", "Substantivo", "cash")
                before == "a" || (before == "the" && (previous in setOf("about", "made", "make", "noticed", "confirm") || after in setOf("in", "of"))) ->
                    Meaning("change", "mudança", "Substantivo", "alteration")
                before == "the" -> ambiguous(key)
                else -> null
            }

            "play", "plays", "playing", "played" -> if (after in instruments || (after == "the" && next in instruments)) Meaning("play", "tocar", "Verbo", "music") else null
            "live" -> if (after in listOf("music", "show", "concert")) Meaning("live", "ao vivo", "Adjetivo", "concert") else null
            "park" -> if (before in listOf("can", "please", "to") && after != "") Meaning("park", "estacionar", "Verbo", "car") else null
            else -> null
        }
    }
}
