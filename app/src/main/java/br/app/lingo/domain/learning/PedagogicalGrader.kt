package br.app.lingo.domain.learning

import br.app.lingo.domain.lexical.Lexicon
import java.text.Normalizer

enum class ErrorCategory(val labelPt: String) {
    SUBJECT_VERB_AGREEMENT("Concordância verbal"),
    CONJUGATION("Conjugação"),
    PREPOSITION("Preposição"),
    WORD_ORDER("Ordem das palavras"),
    ARTICLES("Artigos"),
    PRONOUNS("Pronomes"),
    VOCABULARY("Vocabulário"),
    SPELLING("Ortografia"),
    ACCENTUATION("Acentuação"),
    MISSING_WORDS("Omissão de palavras"),
    EXTRA_WORDS("Palavras adicionais"),
    INTERROGATIVE("Construção interrogativa"),
    NEGATION("Negação")
}

enum class GradeVerdict {
    CORRECT, VALID_VARIANT, MINOR_TYPO, GRAMMAR_ERROR, SEMANTIC_ERROR, UNDETERMINED
}

data class ReinforcementPrompt(
    val promptPt: String,
    val expectedTarget: String,
    val acceptedVariants: List<String> = emptyList(),
    val hint: String = ""
)

data class PedagogicalExplanation(
    val title: String,
    val ruleSummary: String,
    val correctConstruction: String,
    val comparativeExample: String,
    val brazilianTip: String? = null,
    val grammarNoteId: String? = null,
    val reinforcement: ReinforcementPrompt? = null,
    val essentialReason: String = ruleSummary,
    val userAttempt: String = ""
)

data class GradeResult(
    val verdict: GradeVerdict,
    val accepted: Boolean,
    val errorCategory: ErrorCategory? = null,
    val conceptId: String? = null,
    val explanation: String,
    val expectedAnswers: List<String>,
    val matchedVariant: String? = null,
    val richExplanation: PedagogicalExplanation? = null
)

/**
 * Deterministic pedagogical grader for offline exercise feedback.
 * Diagnoses an error category only when deterministic structural/lexical rules match with high confidence.
 */
object PedagogicalGrader {
    private val combiningMarks = Regex("\\p{M}+")

    private val spanishAccentPairs = mapOf(
        "esta" to "está", "tu" to "tú", "el" to "él", "si" to "sí",
        "como" to "cómo", "que" to "qué", "quien" to "quién", "donde" to "dónde",
        "cuando" to "cuándo", "cuanto" to "cuánto", "mas" to "más", "mi" to "mí",
        "se" to "sé", "te" to "té", "de" to "dé", "aun" to "aún",
        "cual" to "cuál", "cuales" to "cuáles", "quienes" to "quiénes",
        "cuantos" to "cuántos", "cuanta" to "cuánta", "cuantas" to "cuántas",
        "hablo" to "habló", "trabajo" to "trabajó", "estudio" to "estudió",
        "llego" to "llegó", "compro" to "compró", "tomo" to "tomó"
    )

    private val enArticles = setOf("a", "an", "the")
    private val esArticles = setOf("el", "la", "los", "las", "un", "una", "unos", "unas", "al", "del")
    private val allArticles = enArticles + esArticles

    private val enPrepositions = setOf(
        "in", "on", "at", "to", "for", "from", "by", "with", "without", "of",
        "about", "near", "across", "past", "through", "under", "over", "between",
        "beside", "behind", "before", "after", "into", "onto", "until", "during"
    )
    private val esPrepositions = setOf(
        "en", "a", "de", "del", "al", "por", "para", "con", "sin", "sobre",
        "entre", "hacia", "hasta", "desde", "bajo", "ante", "tras", "cerca", "junto",
        "delante", "detrás", "detras"
    )
    private val allPrepositions = enPrepositions + esPrepositions

    private val enPronouns = setOf(
        "i", "me", "my", "mine", "myself",
        "you", "your", "yours", "yourself",
        "he", "him", "his", "himself",
        "she", "her", "hers", "herself",
        "it", "its", "itself",
        "we", "us", "our", "ours", "ourselves",
        "they", "them", "their", "theirs", "themselves",
        "this", "that", "these", "those", "who", "whom", "whose"
    )
    private val esPronouns = setOf(
        "yo", "me", "mí", "mi", "mis",
        "tú", "tu", "te", "ti", "tus",
        "él", "ella", "lo", "la", "le", "los", "las", "les", "se", "su", "sus",
        "nosotros", "nosotras", "nos", "nuestro", "nuestra", "nuestros", "nuestras",
        "ellos", "ellas", "usted", "ustedes",
        "este", "esta", "estos", "estas", "ese", "esa", "esos", "esas"
    )
    private val allPronouns = enPronouns + esPronouns

    private val enNegations = setOf(
        "not", "no", "never", "don't", "doesn't", "didn't", "isn't", "aren't",
        "wasn't", "weren't", "can't", "cannot", "won't", "wouldn't", "couldn't", "shouldn't",
        "haven't", "hasn't", "hadn't"
    )
    private val esNegations = setOf("no", "nunca", "jamás", "tampoco", "nada", "nadie", "ningún", "ninguno", "ninguna")

    private val enAuxiliaries = setOf(
        "do", "does", "did", "am", "is", "are", "was", "were",
        "can", "could", "will", "would", "should", "may", "might", "must", "have", "has", "had"
    )
    private val enWhWords = setOf("what", "where", "when", "who", "whom", "whose", "which", "why", "how")
    private val esWhWords = setOf("qué", "que", "dónde", "donde", "cuándo", "cuando", "quién", "quien", "cómo", "como", "cuánto", "cuanto", "cuántos", "cuántas", "cuál", "cuáles")

    private val numbersAndFunctionWords = setOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "twenty", "thirty", "forty", "fifty", "hundred", "first", "second", "third",
        "cero", "uno", "una", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez",
        "and", "or", "but", "so", "if", "because", "while", "than", "very", "too", "also",
        "y", "e", "o", "u", "pero", "porque", "si", "muy", "más", "mas", "también", "ya", "hay"
    )

    private val blockedTypoWords = allArticles + allPrepositions + allPronouns + enNegations +
        esNegations + enAuxiliaries + enWhWords + esWhWords + numbersAndFunctionWords

    // Known semantic/minimal-pair contrasts that must NEVER be accepted as MINOR_TYPO.
    private val semanticContrastPairs: Set<Pair<String, String>> = buildSet {
        val pairs = listOf(
            "hermano" to "hermana", "hermanos" to "hermanas",
            "amigo" to "amiga", "amigos" to "amigas",
            "primo" to "prima", "primos" to "primas",
            "abuelo" to "abuela", "abuelos" to "abuelas",
            "niño" to "niña", "niños" to "niñas",
            "chico" to "chica", "chicos" to "chicas",
            "tío" to "tía", "tíos" to "tías",
            "hijo" to "hija", "hijos" to "hijas",
            "padre" to "madre", "hombre" to "mujer",
            "panadero" to "panadera", "enfermero" to "enfermera",
            "vecino" to "vecina", "compañero" to "compañera",
            "maestro" to "maestra", "profesor" to "profesora",
            "nuestro" to "nuestra", "nuestros" to "nuestras",
            "brother" to "sister", "father" to "mother",
            "coffee" to "tea", "water" to "waiter", "milk" to "water",
            "left" to "right", "north" to "south", "east" to "west",
            "today" to "tomorrow", "today" to "tonight", "night" to "right",
            "light" to "night", "eight" to "night", "shirt" to "skirt",
            "quiet" to "quite", "there" to "where", "where" to "here",
            "these" to "those", "their" to "there", "could" to "would",
            "should" to "would", "sheep" to "ship", "leave" to "live",
            "beach" to "peach", "cheap" to "sheep", "house" to "horse",
            "month" to "mouth", "plane" to "plate", "bread" to "break",
            "clean" to "clear", "close" to "chose", "order" to "older",
            "store" to "story", "green" to "greet", "lunch" to "punch",
            "cat" to "dog", "big" to "small", "hot" to "cold",
            "good" to "bad", "yes" to "no", "man" to "men", "woman" to "women",
            "monday" to "tuesday", "monday" to "friday", "tuesday" to "thursday",
            "libro" to "libre", "perro" to "pero", "carro" to "caro",
            "cuesta" to "cuenta", "tarde" to "parte", "calle" to "valle",
            "noche" to "coche", "mesa" to "casa", "silla" to "villa",
            "nadar" to "nada", "jugar" to "lugar", "comer" to "beber"
        )
        for ((a, b) in pairs) {
            add(a to b)
            add(b to a)
        }
    }

    private val enBeForms = setOf("am", "is", "are", "was", "were", "be", "been", "being")
    private val enHaveForms = setOf("have", "has", "had")
    private val enDoForms = setOf("do", "does", "did")
    private val enDontForms = setOf("don't", "doesn't", "didn't")

    private val enIrregularConjugations: Map<String, Set<String>> = mapOf(
        "goed" to setOf("went", "go", "goes"),
        "buyed" to setOf("bought", "buy", "buys"),
        "catched" to setOf("caught", "catch"),
        "eated" to setOf("ate", "eat", "eats"),
        "drinked" to setOf("drank", "drunk", "drink"),
        "dranked" to setOf("drank", "drunk", "drink"),
        "thinked" to setOf("thought", "think"),
        "teached" to setOf("taught", "teach"),
        "speaked" to setOf("spoke", "spoken", "speak"),
        "writed" to setOf("wrote", "written", "write"),
        "readed" to setOf("read"),
        "comed" to setOf("came", "come"),
        "seed" to setOf("saw", "seen", "see"),
        "taked" to setOf("took", "taken", "take"),
        "maked" to setOf("made", "make"),
        "gived" to setOf("gave", "given", "give"),
        "finded" to setOf("found", "find"),
        "knowed" to setOf("knew", "known", "know"),
        "runned" to setOf("ran", "run"),
        "sleeped" to setOf("slept", "sleep"),
        "leaved" to setOf("left", "leave"),
        "feeled" to setOf("felt", "feel"),
        "sayed" to setOf("said", "say"),
        "payed" to setOf("paid", "pay"),
        "bringed" to setOf("brought", "bring"),
        "breaked" to setOf("broke", "broken", "break"),
        "choosed" to setOf("chose", "chosen", "choose"),
        "drived" to setOf("drove", "driven", "drive"),
        "falled" to setOf("fell", "fallen", "fall"),
        "forgetted" to setOf("forgot", "forgotten", "forget"),
        "getted" to setOf("got", "gotten", "get"),
        "heared" to setOf("heard", "hear"),
        "keeped" to setOf("kept", "keep"),
        "losed" to setOf("lost", "lose"),
        "meeted" to setOf("met", "meet"),
        "sended" to setOf("sent", "send"),
        "sitted" to setOf("sat", "sit"),
        "spended" to setOf("spent", "spend"),
        "standed" to setOf("stood", "stand"),
        "swimmed" to setOf("swam", "swum", "swim"),
        "telled" to setOf("told", "tell"),
        "understanded" to setOf("understood", "understand"),
        "weared" to setOf("wore", "worn", "wear"),
        "winned" to setOf("won", "win")
    )

    private val enVerbLemmaGroups: List<Set<String>> = listOf(
        setOf("do", "does", "did", "done", "doing"),
        setOf("go", "goes", "went", "gone", "going"),
        setOf("buy", "buys", "bought", "buying"),
        setOf("eat", "eats", "ate", "eaten", "eating"),
        setOf("drink", "drinks", "drank", "drunk", "drinking"),
        setOf("see", "sees", "saw", "seen", "seeing"),
        setOf("come", "comes", "came", "coming"),
        setOf("take", "takes", "took", "taken", "taking"),
        setOf("make", "makes", "made", "making"),
        setOf("give", "gives", "gave", "given", "giving"),
        setOf("find", "finds", "found", "finding"),
        setOf("know", "knows", "knew", "known", "knowing"),
        setOf("write", "writes", "wrote", "written", "writing"),
        setOf("speak", "speaks", "spoke", "spoken", "speaking"),
        setOf("read", "reads", "reading"),
        setOf("sleep", "sleeps", "slept", "sleeping"),
        setOf("leave", "leaves", "left", "leaving"),
        setOf("feel", "feels", "felt", "feeling"),
        setOf("say", "says", "said", "saying"),
        setOf("pay", "pays", "paid", "paying"),
        setOf("bring", "brings", "brought", "bringing"),
        setOf("think", "thinks", "thought", "thinking"),
        setOf("teach", "teaches", "taught", "teaching"),
        setOf("catch", "catches", "caught", "catching"),
        setOf("meet", "meets", "met", "meeting"),
        setOf("send", "sends", "sent", "sending"),
        setOf("spend", "spends", "spent", "spending"),
        setOf("sit", "sits", "sat", "sitting"),
        setOf("stand", "stands", "stood", "standing"),
        setOf("swim", "swims", "swam", "swum", "swimming"),
        setOf("tell", "tells", "told", "telling"),
        setOf("wear", "wears", "wore", "worn", "wearing"),
        setOf("win", "wins", "won", "winning"),
        setOf("run", "runs", "ran", "running"),
        setOf("drive", "drives", "drove", "driven", "driving"),
        setOf("break", "breaks", "broke", "broken", "breaking"),
        setOf("begin", "begins", "began", "begun", "beginning"),
        setOf("work", "works", "worked", "working"),
        setOf("walk", "walks", "walked", "walking"),
        setOf("live", "lives", "lived", "living"),
        setOf("study", "studies", "studied", "studying"),
        setOf("wait", "waits", "waited", "waiting"),
        setOf("need", "needs", "needed", "needing"),
        setOf("want", "wants", "wanted", "wanting"),
        setOf("like", "likes", "liked", "liking"),
        setOf("play", "plays", "played", "playing"),
        setOf("watch", "watches", "watched", "watching")
    )

    private val esSerForms = setOf("soy", "eres", "es", "somos", "son", "fue", "fui", "era", "ser")
    private val esEstarForms = setOf("estoy", "estás", "está", "estamos", "están", "estuvo", "estuve", "estaba", "estar")
    private val esVerbAgreementGroups: List<Set<String>> = listOf(
        setOf("soy", "eres", "es", "somos", "son"),
        setOf("estoy", "estás", "está", "estamos", "están"),
        setOf("tengo", "tienes", "tiene", "tenemos", "tienen"),
        setOf("voy", "vas", "va", "vamos", "van"),
        setOf("quiero", "quieres", "quiere", "queremos", "quieren"),
        setOf("puedo", "puedes", "puede", "podemos", "pueden"),
        setOf("cuesta", "cuestan"),
        setOf("queda", "quedan"),
        setOf("para", "paran"),
        setOf("vive", "viven", "vivo", "vives", "vivimos"),
        setOf("trabaja", "trabajan", "trabajo", "trabajas", "trabajamos", "trabajé", "trabajó", "trabajar"),
        setOf("habla", "hablan", "hablo", "hablas", "hablamos", "hablé", "habló", "hablar"),
        setOf("lee", "leen", "leo", "lees", "leemos", "leí", "leyó", "leer"),
        setOf("escribe", "escriben", "escribo", "escribes", "escribimos", "escribí", "escribió", "escribir"),
        setOf("abre", "abren", "abro", "abres", "abrimos", "abrí", "abrió", "abrir"),
        setOf("sale", "salen", "salgo", "sales", "salimos", "salí", "salió", "salir"),
        setOf("camina", "caminan", "camino", "caminas", "caminamos", "caminé", "caminó", "caminar"),
        setOf("dibuja", "dibujan", "dibujo", "dibujas", "dibujamos", "dibujé", "dibujó", "dibujar"),
        setOf("necesita", "necesitan", "necesito", "necesitas", "necesitamos", "necesité", "necesitó", "necesitar"),
        setOf("compra", "compran", "compro", "compras", "compramos", "compré", "compró", "comprar"),
        setOf("entiendo", "entiendes", "entiende", "entendemos", "entienden", "entendí", "entendió", "entender"),
        setOf("llamo", "llamas", "llama", "llamamos", "llaman", "llamé", "llamó", "llamar"),
        setOf("llego", "llegas", "llega", "llegamos", "llegan", "llegué", "llegó", "llegar"),
        setOf("viajo", "viajas", "viaja", "viajamos", "viajan", "viajé", "viajó", "viajar"),
        setOf("estudio", "estudias", "estudia", "estudiamos", "estudian", "estudié", "estudió", "estudiar"),
        setOf("visito", "visitas", "visita", "visitamos", "visitan", "visité", "visitó", "visitar"),
        setOf("mando", "mandas", "manda", "mandamos", "mandan", "mandé", "mandó", "mandar"),
        setOf("firmo", "firmas", "firma", "firmamos", "firman", "firmé", "firmó", "firmar"),
        setOf("debo", "debes", "debe", "debemos", "deben", "debí", "debió", "deber"),
        setOf("como", "comes", "come", "comemos", "comen", "comí", "comió", "comer")
    )
    private val esNonVerbRWords = setOf(
        "taller", "mayor", "menor", "mejor", "peor", "color", "calor", "dolor",
        "señor", "favor", "lugar", "mujer", "ayer", "primer", "tercer", "cualquier"
    )
    private val enSubjectPronouns = setOf("i", "you", "he", "she", "it", "we", "they", "who", "that")
    private val enNounDeterminers = setOf(
        "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "many", "some", "several", "all", "both", "these", "those", "the", "a", "an",
        "my", "your", "his", "her", "our", "their"
    )
    // Built lazily from curriculum targets + minimal/contrast vocabulary so typing a different real word
    // (e.g., tired/fired, money/honey, might/right, cheap/cheat, polvo/pollo) is never accepted as MINOR_TYPO.
    private val knownRealWordsByCourse: Map<String, Set<String>> by lazy {
        val extraEn = setOf(
            "tired", "fired", "might", "right", "money", "honey", "making", "taking", "doing", "going",
            "cheap", "cheat", "peach", "beach", "sheep", "sleep", "leave", "live", "plane", "plate",
            "bread", "break", "clean", "clear", "close", "chose", "order", "older", "store", "story",
            "green", "greet", "lunch", "punch", "quiet", "quite", "month", "mouth", "house", "horse",
            "shirt", "skirt", "light", "night", "eight", "heard", "heart", "world", "would", "could",
            "should", "think", "thank", "thing", "bring", "drink", "drive", "wrote", "write", "speak",
            "spoke", "water", "waiter", "after", "later", "other", "mother", "father", "brother", "sister",
            "friend", "school", "work", "works", "worked", "working"
        )
        val extraEs = setOf(
            "polvo", "pollo", "pero", "perro", "caro", "carro", "cuesta", "cuenta", "tarde", "parte",
            "calle", "valle", "noche", "coche", "mesa", "casa", "silla", "villa", "nadar", "nada",
            "jugar", "lugar", "comer", "beber", "talle", "taller", "mayo", "mayor", "hablo", "hablé",
            "hablar", "hablan", "compro", "compré", "comprar", "compran", "llega", "llegó", "llegar",
            "viajar", "viajan", "deber", "deben", "examen", "exame"
        )
        val byCourse = mutableMapOf("en" to extraEn.toMutableSet(), "es" to extraEs.toMutableSet())
        learningLessons.forEach { lesson ->
            val set = byCourse.getOrPut(lesson.courseId) { mutableSetOf() }
            lesson.exercises.flatMap { it.phrases }.forEach { phrase ->
                (listOf(phrase.target) + phrase.alternativesTarget).forEach { text ->
                    tokenize(normalizedAnswer(text)).forEach { token -> set.add(token) }
                }
            }
        }
        byCourse
    }
    private val esTenseOrInvalidForms: Map<String, Set<String>> = mapOf(
        "teno" to setOf("tengo"), "veno" to setOf("vengo"), "podo" to setOf("puedo"),
        "quero" to setOf("quiero"), "deco" to setOf("digo"), "haco" to setOf("hago"),
        "sabo" to setOf("sé"), "vo" to setOf("voy"),
        "fue" to setOf("iba", "es", "está", "estuvo"), "iba" to setOf("fue", "va")
    )

    // Keep expansion local to grading. normalizedAnswer also feeds persistent card IDs.
    private val contractions = mapOf("m" to "am", "re" to "are", "ll" to "will", "ve" to "have")
    private val shortS = setOf("he", "she", "it", "there", "here", "that", "who", "what", "where", "when", "why", "how")
    private val participles = setOf(
        "been", "gone", "done", "got", "gotten", "had", "seen", "eaten", "drunk", "taken", "given",
        "written", "spoken", "known", "made", "read", "left", "bought", "brought", "found", "met",
        "lost", "sent", "said", "told", "heard", "forgotten", "come", "run", "won", "sold", "slept",
        "broken", "chosen", "driven", "flown", "worn", "paid", "thought", "felt", "kept", "built",
        "put", "cut", "set", "begun", "become", "caught", "taught", "fallen", "risen",
        "sung", "swum", "grown", "shown", "understood", "spent", "stood", "sat", "woken"
    )

    private fun expandEnglish(tokens: List<String>): List<String> = buildList {
        tokens.forEach { word ->
            val stem = word.substringBeforeLast('\'')
            val suffix = word.substringAfterLast('\'', "")
            when {
                word == "cannot" || word == "can't" -> { add("can"); add("not") }
                word == "won't" -> { add("will"); add("not") }
                word == "shan't" -> { add("shall"); add("not") }
                word.endsWith("n't") -> { add(word.dropLast(3)); add("not") }
                suffix in contractions -> { add(stem); add(contractions.getValue(suffix)) }
                suffix == "d" || (suffix == "s" && stem in shortS) -> { add(stem); add("'$suffix") }
                else -> add(word)
            }
        }
    }

    // A participle can also be an adjective ("she's tired") or a base verb ("I'd read").
    // Use the other side to resolve these cases without expanding possessive nouns.
    private val modifiers = setOf("already", "just", "never", "not", "ever", "always", "recently")
    private fun resolveAuxiliaries(tokens: List<String>, other: List<String>): List<String> {
        if ("'s" !in tokens && "'d" !in tokens) return tokens
        return tokens.mapIndexed { index, token ->
            if (token != "'s" && token != "'d") return@mapIndexed token
            val verb = tokens.asSequence().drop(index + 1).firstOrNull { it !in modifiers }
            val perfect = verb in participles || (verb != null && verb.length > 3 && verb.endsWith("ed"))
            val expanded = other.getOrNull(index)
            when {
                token == "'s" -> if (perfect && (expanded == "has" || verb == "been")) "has" else "is"
                verb in setOf("read", "come", "become", "run", "put", "cut", "set") && expanded == "would" -> "would"
                perfect || verb == "better" || (verb == null && expanded == "had") -> "had"
                else -> "would"
            }
        }
    }

    private val enMovable = setOf("today", "tomorrow", "yesterday", "now", "please")
    private val esMovable = setOf("hoy", "mañana", "manana", "ayer", "ahora")
    private val subjects = setOf("yo", "tú", "tu", "él", "el", "ella", "nosotros", "nosotras", "vosotros", "vosotras", "ellos", "ellas")
    private val clitics = setOf("no", "me", "te", "se", "nos", "os", "lo", "la", "le", "les", "los", "las")

    private fun optionalSubject(tokens: List<String>): Boolean {
        val subject = tokens.firstOrNull() ?: return false
        if (subject !in subjects) return false
        val verb = tokens.drop(1).firstOrNull { it !in clitics } ?: return false
        // Unaccented el/tu may be a determiner. Never drop it before an arbitrary noun.
        if (subject == "el" || subject == "tu") {
            if (esVerbAgreementGroups.none { verb in it } && verb !in setOf("hace", "haces", "sabe", "sabes", "bebe", "bebes")) return false
        }
        return when (subject) {
            "yo" -> verb.last() in "oéí" || verb.endsWith("aba") || verb.endsWith("ía") ||
                verb in setOf("soy", "voy", "estoy", "doy", "he", "era", "fui", "tuve", "hice", "dije", "vine", "pude", "puse")
            "tú", "tu" -> verb.endsWith("ste") ||
                (verb.endsWith("s") && !verb.endsWith("mos") && !verb.endsWith("is") && verb != "es")
            "nosotros", "nosotras" -> verb.endsWith("mos")
            "vosotros", "vosotras" -> verb.endsWith("is")
            "ellos", "ellas" -> verb.endsWith("n")
            else -> verb.last() in "aeóá" || verb in setOf("es", "dijo", "hizo", "vino", "dio", "vio", "tuvo", "pudo", "puso")
        }
    }

    private fun canonical(course: String, normalized: String, isDictation: Boolean = false): List<String> {
        val words = tokenize(normalized)
        val tokens = if (course == "en") expandEnglish(words) else words
        if (isDictation) return tokens
        val movable = if (course == "es") esMovable else enMovable
        val prefix = when {
            tokens.firstOrNull() in movable -> 1
            course == "es" && tokens.take(2) == listOf("por", "favor") -> 2
            else -> 0
        }
        return if (prefix == 0) tokens else tokens.drop(prefix) + tokens.take(prefix)
    }

    private data class Comparison(val expected: List<String>, val actual: List<String>) {
        val differences get() = expected.zip(actual).filter { (e, u) -> e != u }
    }

    private fun align(
        course: String,
        expected: List<String>,
        actual: List<String>,
        isDictation: Boolean = false
    ): Comparison {
        if (course == "en") return Comparison(resolveAuxiliaries(expected, actual), resolveAuxiliaries(actual, expected))
        if (course == "es" && !isDictation) {
            if (expected.size == actual.size + 1 && optionalSubject(expected)) return Comparison(expected.drop(1), actual)
            if (actual.size == expected.size + 1 && optionalSubject(actual)) return Comparison(expected, actual.drop(1))
        }
        return Comparison(expected, actual)
    }

    private fun contrast(e: String, u: String) = spanishAccentPairs[u] == e || spanishAccentPairs[e] == u

    internal fun equivalent(course: String, expected: String, actual: String): Boolean {
        val pair = align(course, canonical(course, expected), canonical(course, actual))
        return pair.expected == pair.actual || (course == "es" && pair.expected.size == pair.actual.size &&
            pair.differences.all { (e, u) -> stripAccents(e) == stripAccents(u) && !contrast(e, u) })
    }

    fun grade(exercise: Exercise, userInput: String): GradeResult {
        val courseId = exercise.id.substringBefore('-')
        val concept = exercise.resolvedConceptId
        val expectedList = when (exercise.kind) {
            Kind.CHOICE, Kind.LISTEN, Kind.READING ->
                (listOf(exercise.phrase.portuguese) + exercise.phrase.alternativesPt).filter { it.isNotBlank() }.distinct()
            Kind.GAP, Kind.DIALOGUE_GAP ->
                listOf(exercise.solution()).filter { it.isNotBlank() }
            Kind.PAIR ->
                listOf(exercise.phrase.target).filter { it.isNotBlank() }
            else ->
                (listOf(exercise.phrase.target) + exercise.phrase.alternativesTarget).filter { it.isNotBlank() }.distinct()
        }
        val normInput = normalizedAnswer(userInput)
        if (exercise.kind == Kind.PAIR || normInput.isBlank()) {
            return GradeResult(
                verdict = GradeVerdict.UNDETERMINED,
                accepted = false,
                errorCategory = null,
                conceptId = concept.ifBlank { null },
                explanation = exercise.phrase.note.ifBlank { "Confira os pares ou digite uma resposta." },
                expectedAnswers = expectedList
            )
        }
        if (exercise.kind == Kind.MINIMAL_PAIR) {
            val heard = exercise.phrase.target
            val correct = normInput == normalizedAnswer(heard)
            return GradeResult(
                if (correct) GradeVerdict.CORRECT else GradeVerdict.SEMANTIC_ERROR, correct,
                conceptId = concept.ifBlank { null },
                explanation = "Você ouviu “$heard”; escolheu “${userInput.trim()}”.",
                expectedAnswers = listOf(heard), matchedVariant = heard.takeIf { correct }
            )
        }
        if (exercise.kind in setOf(Kind.CHOICE, Kind.LISTEN, Kind.READING)) {
            val primaryNorm = normalizedAnswer(exercise.phrase.portuguese)
            if (normInput == primaryNorm) {
                return GradeResult(
                    verdict = GradeVerdict.CORRECT,
                    accepted = true,
                    conceptId = concept.ifBlank { null },
                    explanation = exercise.phrase.note.ifBlank { "Resposta correta!" },
                    expectedAnswers = expectedList,
                    matchedVariant = exercise.phrase.portuguese
                )
            }
            val alt = exercise.phrase.alternativesPt.firstOrNull { normalizedAnswer(it) == normInput }
            if (alt != null) {
                return GradeResult(
                    verdict = GradeVerdict.VALID_VARIANT,
                    accepted = true,
                    conceptId = concept.ifBlank { null },
                    explanation = exercise.phrase.note.ifBlank { "Variante aceita: $alt" },
                    expectedAnswers = expectedList,
                    matchedVariant = alt
                )
            }
            return GradeResult(
                verdict = GradeVerdict.SEMANTIC_ERROR,
                accepted = false,
                errorCategory = null,
                conceptId = concept.ifBlank { null },
                explanation = exercise.phrase.note.ifBlank { "Revise o significado desta expressão." },
                expectedAnswers = expectedList
            )
        }
        val isDictation = exercise.kind == Kind.DICTATION || exercise.kind == Kind.CONTEXT_DICTATION
        val alts = if (exercise.kind in setOf(Kind.GAP, Kind.DIALOGUE_GAP) && exercise.phrase.gap.isNotBlank()) {
            exercise.gapAlternatives()
        } else {
            exercise.phrase.alternativesTarget
        }
        return gradeText(
            courseId = courseId,
            expectedPrimary = exercise.solution(),
            alternatives = alts,
            userInput = userInput,
            note = exercise.phrase.note,
            conceptId = concept,
            isDictation = isDictation
        )
    }

    fun gradeText(
        courseId: String,
        expectedPrimary: String,
        alternatives: List<String>,
        userInput: String,
        note: String = "",
        conceptId: String = "",
        isDictation: Boolean = false
    ): GradeResult {
        val expectedList = (listOf(expectedPrimary) + alternatives).filter { it.isNotBlank() }.distinct()
        val resolvedConcept = conceptId.ifBlank { null }
        val normInput = normalizedAnswer(userInput)
        if (normInput.isBlank()) {
            return GradeResult(
                verdict = GradeVerdict.UNDETERMINED,
                accepted = false,
                errorCategory = null,
                conceptId = resolvedConcept,
                explanation = note.ifBlank { "Digite uma resposta para conferir." },
                expectedAnswers = expectedList
            )
        }

        // 1. Exact primary match
        if (normInput == normalizedAnswer(expectedPrimary)) {
            return GradeResult(
                verdict = GradeVerdict.CORRECT,
                accepted = true,
                errorCategory = null,
                conceptId = resolvedConcept,
                explanation = note.ifBlank { "Resposta exata!" },
                expectedAnswers = expectedList,
                matchedVariant = expectedPrimary
            )
        }

        // 2. Valid alternative match
        val matchedAlt = alternatives.firstOrNull { normalizedAnswer(it) == normInput }
        if (matchedAlt != null) {
            return GradeResult(
                verdict = GradeVerdict.VALID_VARIANT,
                accepted = true,
                errorCategory = null,
                conceptId = resolvedConcept,
                explanation = note.ifBlank { "Variante aceita: $matchedAlt" },
                expectedAnswers = expectedList,
                matchedVariant = matchedAlt
            )
        }

        val actual = canonical(courseId, normInput, isDictation)
        val candidates = expectedList.associateWith {
            align(courseId, canonical(courseId, normalizedAnswer(it), isDictation), actual, isDictation)
        }
        for ((candidate, pair) in candidates) {
            if (pair.expected == pair.actual) {
                return GradeResult(GradeVerdict.VALID_VARIANT, true, conceptId = resolvedConcept,
                    explanation = note.ifBlank { "Variante aceita." }, expectedAnswers = expectedList,
                    matchedVariant = candidate)
            }
        }

        // Check every changed word. One harmless omission cannot hide a contrast elsewhere.
        val accents = candidates.filterValues { pair ->
            pair.expected.size == pair.actual.size &&
                pair.differences.all { (e, u) -> stripAccents(e) == stripAccents(u) }
        }
        if (accents.isNotEmpty()) {
            val match = accents.entries.firstOrNull { (_, pair) ->
                pair.differences.none { (e, u) -> contrast(e, u) }
            } ?: accents.entries.first()
            val changes = match.value.differences
            val conflict = changes.firstOrNull { (e, u) -> contrast(e, u) }
            val (e, u) = conflict ?: changes.first()
            val detail = if (conflict != null) {
                "Em espanhol, “$u” e “$e” têm funções diferentes. Use “$e” neste contexto."
            } else {
                "Atenção à acentuação em “$e” (você escreveu “$u”)."
            }
            val accepted = conflict == null
            val rich = if (conflict != null) {
                PedagogicalExplanation(
                    title = "Acento diferencial em espanhol (“$u” × “$e”)",
                    ruleSummary = detail,
                    correctConstruction = match.key,
                    comparativeExample = "Compare: “$u” (sem acento) × “$e” (com acento).",
                    brazilianTip = "Em espanhol, a tilde diacrítica diferencia palavras de classes ou tempos diferentes (ex.: esta/está, tu/tú, hablo/habló).",
                    grammarNoteId = "grammar-es-preguntas"
                )
            } else null
            return GradeResult(
                verdict = if (accepted) GradeVerdict.MINOR_TYPO else GradeVerdict.GRAMMAR_ERROR,
                accepted = accepted,
                errorCategory = if (accepted) null else ErrorCategory.ACCENTUATION,
                conceptId = resolvedConcept,
                explanation = "$detail $note".trim(),
                expectedAnswers = expectedList,
                matchedVariant = match.key.takeIf { accepted },
                richExplanation = rich
            )
        }

        for ((candidate, pair) in candidates) {
            val typo = checkStrictMinorTypo(courseId, pair.expected, pair.actual) ?: continue
            return GradeResult(
                verdict = GradeVerdict.MINOR_TYPO,
                accepted = true,
                conceptId = resolvedConcept,
                explanation = "Pequeno erro de digitação em “${typo.first}” (esperado: “${typo.second}”). $note".trim(),
                expectedAnswers = expectedList,
                matchedVariant = candidate
            )
        }

        val best = candidates.minByOrNull { (_, pair) -> candidateDistance(pair.expected, pair.actual) }
        val bestCandidate = best?.key ?: expectedPrimary
        val expTokens = best?.value?.expected.orEmpty()
        val usrTokens = best?.value?.actual ?: actual

        // 6. Relevance / confidence gate (prevent diagnosing unrelated text or gibberish)
        if (!passesRelevanceGate(courseId, expTokens, usrTokens)) {
            return GradeResult(
                verdict = GradeVerdict.UNDETERMINED,
                accepted = false,
                errorCategory = null,
                conceptId = resolvedConcept,
                explanation = note.ifBlank { "Não foi possível diagnosticar o padrão específico. Compare com a resposta esperada." },
                expectedAnswers = expectedList
            )
        }

        // 7. Run deterministic grammar & semantic checks in priority order
        diagnoseDeterministic(
            courseId = courseId,
            bestCandidate = bestCandidate,
            expTokens = expTokens,
            usrTokens = usrTokens,
            note = note,
            conceptId = resolvedConcept,
            expectedList = expectedList
        )?.let { res ->
            return if (res.richExplanation != null) {
                res.copy(richExplanation = res.richExplanation.copy(userAttempt = userInput.trim()))
            } else res
        }

        // 8. Fallback: never invent a diagnosis
        return GradeResult(
            verdict = GradeVerdict.UNDETERMINED,
            accepted = false,
            errorCategory = null,
            conceptId = resolvedConcept,
            explanation = note.ifBlank { "Compare sua frase com a resposta esperada." },
            expectedAnswers = expectedList
        )
    }

    private fun checkStrictMinorTypo(
        courseId: String,
        expTokens: List<String>,
        usrTokens: List<String>
    ): Pair<String, String>? {
        if (expTokens.size != usrTokens.size || expTokens.isEmpty()) return null
        val diffs = expTokens.indices.filter { expTokens[it] != usrTokens[it] }
        if (diffs.size != 1) return null
        val idx = diffs.single()
        val e = expTokens[idx]
        val u = usrTokens[idx]
        if (u.length < 5 || e.length < 5) return null
        if (editDistance(u, e) != 1) return null
        if (stripAccents(u) == stripAccents(e)) return null
        val uBase = stripAccents(u)
        val eBase = stripAccents(e)
        if (uBase in spanishAccentPairs || eBase in spanishAccentPairs) return null
        if (u in blockedTypoWords || e in blockedTypoWords) return null
        if ((u to e) in semanticContrastPairs) return null
        if (isGrammaticalInflectionDiff(courseId, u, e)) return null
        if (u.count { it == 'ñ' } != e.count { it == 'ñ' }) return null
        if ('\'' in u || '\'' in e) return null
        if (Lexicon.isKnownForm(courseId, u) || u in knownRealWordsByCourse[courseId].orEmpty()) return null
        return u to e
    }

    private fun isGrammaticalInflectionDiff(courseId: String, u: String, e: String): Boolean {
        // Plural or 3rd person -s, -es, past -d, -ed
        if (u == e + "s" || e == u + "s") return true
        if (u == e + "d" || e == u + "d") return true
        // Infinitive -r vs conjugated -n/-s/-o/-a/-e (e.g. viajar/viajan, hablar/hablan)
        if (u.length >= 4 && e.length >= 4 && (u.endsWith('r') != e.endsWith('r')) &&
            (u.endsWith("ar") || u.endsWith("er") || u.endsWith("ir") || e.endsWith("ar") || e.endsWith("er") || e.endsWith("ir"))
        ) return true
        // Romance gender/number/tense vowel swap at word end (e.g. hermano/hermana, hablo/hablé, llega/llegó)
        if (u.length == e.length && u.length >= 4) {
            val diffPos = u.indices.filter { u[it] != e[it] }
            if (diffPos.size == 1) {
                val pos = diffPos.single()
                val uc = u[pos]
                val ec = e[pos]
                if (pos == u.lastIndex && uc in "oaeséóíá" && ec in "oaeséóíá") return true
                if (pos == u.lastIndex - 1 && u.endsWith('s') && e.endsWith('s') && uc in "oae" && ec in "oae") return true
            }
        }
        // Known verb groups
        if (enVerbLemmaGroups.any { u in it && e in it }) return true
        if (courseId == "es" && esVerbAgreementGroups.any { u in it && e in it }) return true
        if (u in enIrregularConjugations || e in enIrregularConjugations) return true
        return false
    }

    private fun passesRelevanceGate(
        courseId: String,
        expTokens: List<String>,
        usrTokens: List<String>
    ): Boolean {
        if (expTokens.size == 1 && usrTokens.size == 1) {
            val e = expTokens[0]
            val u = usrTokens[0]
            if (stripAccents(e) == stripAccents(u)) return true
            if (editDistance(u, e) <= 2 && maxOf(u.length, e.length) >= 4) return true
            if (areTokensRelated(courseId, u, e)) return true
            return false
        }
        if (usrTokens.isNotEmpty() && expTokens.size - usrTokens.size == 1 && isSubsequence(usrTokens, expTokens)) {
            return true
        }
        if (expTokens.isNotEmpty() && usrTokens.size - expTokens.size == 1 && isSubsequence(expTokens, usrTokens)) {
            return true
        }
        val maxLen = maxOf(expTokens.size, usrTokens.size)
        if (maxLen == 0) return false
        val used = BooleanArray(usrTokens.size)
        var matchedOrRelated = 0
        for (e in expTokens) {
            val exactIdx = usrTokens.indices.firstOrNull { !used[it] && stripAccents(usrTokens[it]) == stripAccents(e) }
            if (exactIdx != null) {
                used[exactIdx] = true
                matchedOrRelated++
                continue
            }
            val relatedIdx = usrTokens.indices.firstOrNull { !used[it] && areTokensRelated(courseId, usrTokens[it], e) }
            if (relatedIdx != null) {
                used[relatedIdx] = true
                matchedOrRelated++
            }
        }
        // Require at least 60% overlap/relatedness (<= 40% completely different tokens)
        return matchedOrRelated.toDouble() / maxLen.toDouble() >= 0.6
    }

    private fun areTokensRelated(courseId: String, u: String, e: String): Boolean {
        if (stripAccents(u) == stripAccents(e)) return true
        if ((u to e) in semanticContrastPairs) return true
        if (u in allArticles && e in allArticles) return true
        if (u in allPrepositions && e in allPrepositions) return true
        if (u in allPronouns && e in allPronouns) return true
        if (u in enBeForms && e in enBeForms) return true
        if (u in enHaveForms && e in enHaveForms) return true
        if (u in enDoForms && e in enDoForms) return true
        if (u in enDontForms && e in enDontForms) return true
        if (u in enNegations && e in enNegations) return true
        if (u in esNegations && e in esNegations) return true
        if (u in enIrregularConjugations && e in (enIrregularConjugations[u] ?: emptySet())) return true
        if (e in enIrregularConjugations && u in (enIrregularConjugations[e] ?: emptySet())) return true
        if (enVerbLemmaGroups.any { u in it && e in it }) return true
        if (courseId == "es" && (u in esSerForms || u in esEstarForms) && (e in esSerForms || e in esEstarForms)) return true
        if (courseId == "es" && esVerbAgreementGroups.any { u in it && e in it }) return true
        if (isEnglishThirdPersonPair(u, e)) return true
        if (maxOf(u.length, e.length) >= 4 && editDistance(u, e) <= 2) return true
        return false
    }

    private fun diagnoseDeterministic(
        courseId: String,
        bestCandidate: String,
        expTokens: List<String>,
        usrTokens: List<String>,
        note: String,
        conceptId: String?,
        expectedList: List<String>
    ): GradeResult? {
        fun grammarResult(
            cat: ErrorCategory,
            msg: String,
            defaultConcept: String? = null,
            rich: PedagogicalExplanation? = null
        ) = GradeResult(
            verdict = GradeVerdict.GRAMMAR_ERROR,
            accepted = false,
            errorCategory = cat,
            conceptId = conceptId ?: defaultConcept,
            explanation = listOf(msg, note).filter { it.isNotBlank() }.joinToString(" ").trim(),
            expectedAnswers = expectedList,
            richExplanation = rich ?: buildCategoryExplanation(
                courseId = courseId,
                category = cat,
                bestCandidate = bestCandidate,
                ruleSummary = msg,
                grammarNoteId = conceptId ?: defaultConcept
            )
        )

        fun semanticResult(msg: String, defaultConcept: String? = null) = GradeResult(
            verdict = GradeVerdict.SEMANTIC_ERROR,
            accepted = false,
            errorCategory = ErrorCategory.VOCABULARY,
            conceptId = conceptId ?: defaultConcept,
            explanation = listOf(msg, note).filter { it.isNotBlank() }.joinToString(" ").trim(),
            expectedAnswers = expectedList
        )

        val isQuestion = bestCandidate.trimEnd().endsWith("?") || bestCandidate.trimStart().startsWith("¿")

        // 1. INTERROGATIVE
        if (isQuestion) {
            if (courseId == "en") {
                // Missing do/does/did in EN question (e.g. "You have tea?" vs "Do you have tea?")
                if (expTokens.firstOrNull() in setOf("do", "does", "did") &&
                    usrTokens == expTokens.drop(1)
                ) {
                    return grammarResult(
                        ErrorCategory.INTERROGATIVE,
                        "Em perguntas no presente/passado em inglês, use o auxiliar “${expTokens.first()}” antes do sujeito.",
                        "grammar-en-do"
                    )
                }
                // Wh-word + missing do/does/did (e.g. "Where you live?" vs "Where do you live?")
                if (expTokens.size >= 3 && expTokens[0] in enWhWords && expTokens[1] in setOf("do", "does", "did") &&
                    usrTokens.size == expTokens.size - 1 && usrTokens[0] == expTokens[0] &&
                    usrTokens.drop(1) == expTokens.drop(2)
                ) {
                    return grammarResult(
                        ErrorCategory.INTERROGATIVE,
                        "Após “${expTokens[0]}”, inclua o auxiliar “${expTokens[1]}” para formar a pergunta.",
                        "grammar-en-do"
                    )
                }
                // Lack of subject-auxiliary inversion (same words, different order in a question)
                if (usrTokens.size == expTokens.size && usrTokens.sorted() == expTokens.sorted() && usrTokens != expTokens) {
                    return grammarResult(
                        ErrorCategory.INTERROGATIVE,
                        "Em perguntas em inglês, o auxiliar ou verbo be vem antes do sujeito.",
                        "grammar-en-be"
                    )
                }
                // Extra -s after does/did in question (e.g. "Does she works?" vs "Does she work?")
                if (expTokens.any { it in setOf("does", "did") } && usrTokens.size == expTokens.size) {
                    val diffIdx = expTokens.indices.singleOrNull { expTokens[it] != usrTokens[it] }
                    if (diffIdx != null && isEnglishThirdPersonPair(usrTokens[diffIdx], expTokens[diffIdx]) &&
                        usrTokens[diffIdx].length > expTokens[diffIdx].length &&
                        expTokens.getOrNull(diffIdx - 1) !in enNounDeterminers
                    ) {
                        return grammarResult(
                            ErrorCategory.INTERROGATIVE,
                            "Quando “does/did” já está na pergunta, o verbo principal fica na forma base (“${expTokens[diffIdx]}”).",
                            "grammar-en-do"
                        )
                    }
                }
            } else if (courseId == "es") {
                if (usrTokens.size == expTokens.size && usrTokens.sorted() == expTokens.sorted() && usrTokens != expTokens) {
                    return grammarResult(
                        ErrorCategory.INTERROGATIVE,
                        "Revise a ordem das palavras na frase interrogativa em espanhol.",
                        "grammar-es-preguntas"
                    )
                }
                if (expTokens.firstOrNull() in esWhWords && usrTokens.firstOrNull() in esWhWords &&
                    expTokens.first() != usrTokens.first() && usrTokens.drop(1) == expTokens.drop(1)
                ) {
                    return grammarResult(
                        ErrorCategory.INTERROGATIVE,
                        "Pronome interrogativo esperado: “${expTokens.first()}” (em vez de “${usrTokens.first()}”).",
                        "grammar-es-preguntas"
                    )
                }
            }
        }

        // 2. NEGATION
        val expHasNeg = expTokens.any { it in enNegations || it in esNegations }
        if (expHasNeg) {
            if (courseId == "en") {
                val usrHasNeg = usrTokens.any { it in enNegations }
                if (!usrHasNeg && isSubsequence(usrTokens, expTokens.filter { it !in enNegations })) {
                    return grammarResult(
                        ErrorCategory.NEGATION,
                        "Faltou a negação na frase (ex.: “not”, “don't” ou “doesn't”).",
                        "grammar-en-do"
                    )
                }
                // "I no understand" / "She no works" / "I not work" (only when no valid auxiliary accompanies "not")
                val hasValidNegAux = usrTokens.any {
                    it in setOf("do", "does", "did", "am", "is", "are", "was", "were", "can", "could", "will", "would", "should", "have", "has", "had")
                }
                if ((usrTokens.any { it == "no" } || (usrTokens.any { it == "not" } && !hasValidNegAux)) &&
                    expTokens.any { it in setOf("don't", "doesn't", "didn't", "do", "does", "did") }
                ) {
                    return grammarResult(
                        ErrorCategory.NEGATION,
                        "Para negar verbos comuns em inglês, use “don't / doesn't / didn't” antes do verbo.",
                        "grammar-en-do"
                    )
                }
                // Misplaced "not" before auxiliary ("I not am ready")
                if (usrTokens.size == expTokens.size && usrTokens.sorted() == expTokens.sorted() &&
                    "not" in expTokens && usrTokens != expTokens
                ) {
                    return grammarResult(
                        ErrorCategory.NEGATION,
                        "Na negativa, “not” vem logo depois do verbo auxiliar ou de “be”.",
                        "grammar-en-be"
                    )
                }
            } else if (courseId == "es") {
                val usrHasEsNeg = usrTokens.any { it in esNegations }
                if (!usrHasEsNeg && isSubsequence(usrTokens, expTokens.filter { it !in esNegations })) {
                    return grammarResult(
                        ErrorCategory.NEGATION,
                        "Faltou a palavra negativa (“no”) antes do verbo.",
                        "grammar-es-preguntas"
                    )
                }
                if (usrTokens.any { it in setOf("not", "don't", "doesn't") }) {
                    return grammarResult(
                        ErrorCategory.NEGATION,
                        "Em espanhol, forme a negativa com “no” antes do verbo.",
                        "grammar-es-preguntas"
                    )
                }
                if (usrTokens.size == expTokens.size && usrTokens.sorted() == expTokens.sorted() &&
                    "no" in expTokens && usrTokens != expTokens
                ) {
                    return grammarResult(
                        ErrorCategory.NEGATION,
                        "Em espanhol, “no” vem imediatamente antes do verbo conjugado.",
                        "grammar-es-preguntas"
                    )
                }
            }
        }

        // 3. Single-token differences (or 2-token aligned sentences)
        if (usrTokens.size == expTokens.size) {
            val diffIndices = expTokens.indices.filter { stripAccents(expTokens[it]) != stripAccents(usrTokens[it]) }
            if (diffIndices.isEmpty()) {
                // Accentuation difference on >=1 token
                return grammarResult(
                    ErrorCategory.ACCENTUATION,
                    "Atenção à acentuação gráfica da frase.",
                    if (courseId == "es") "grammar-es-preguntas" else null
                )
            }

            if (diffIndices.size == 1) {
                val idx = diffIndices.single()
                val e = expTokens[idx]
                val u = usrTokens[idx]

                // 3a. SUBJECT_VERB_AGREEMENT
                if (isSubjectVerbAgreementError(courseId, u, e, expTokens, idx)) {
                    val isEnThirdNeg = courseId == "en" && u == "do" && e == "does" && expTokens.getOrNull(idx + 1) == "not"
                    val isEnThirdDo = courseId == "en" && u == "do" && e == "does"
                    val baseVerb = if (isEnThirdNeg) expTokens.getOrNull(idx + 2) else expTokens.getOrNull(idx + 1)
                    val msg = when {
                        isEnThirdNeg ->
                            "Na 3ª pessoa do singular (he/she/it), use “doesn't” (ou “does not”) em vez de “don't”. O verbo principal fica na forma base${baseVerb?.let { " (“$it”)" }.orEmpty()}."
                        isEnThirdDo ->
                            "Com he, she ou it no presente, o auxiliar é “does” em vez de “do”."
                        else ->
                            "Erro de concordância verbal: com este sujeito, use “$e” em vez de “$u”."
                    }
                    val rich = buildAgreementExplanation(courseId, u, e, bestCandidate, expTokens, idx, msg)
                    return grammarResult(
                        ErrorCategory.SUBJECT_VERB_AGREEMENT,
                        msg,
                        if (isEnThirdDo) "grammar-en-do" else if (courseId == "en") "grammar-en-be" else "grammar-es-cuanto",
                        rich = rich
                    )
                }

                // 3b. CONJUGATION
                if (isConjugationError(courseId, u, e, expTokens, idx)) {
                    val msg = if (courseId == "es" && (u in esSerForms || u in esEstarForms) && (e in esSerForms || e in esEstarForms)) {
                        "Atenção à escolha entre ser e estar: neste contexto, use “$e” em vez de “$u”."
                    } else {
                        "Revise a conjugação ou o tempo verbal: o esperado é “$e” em vez de “$u”."
                    }
                    return grammarResult(
                        ErrorCategory.CONJUGATION,
                        msg,
                        if (courseId == "es") "grammar-es-ser" else "grammar-en-ing"
                    )
                }

                // 3c. ARTICLES
                if (u in allArticles && e in allArticles) {
                    return grammarResult(
                        ErrorCategory.ARTICLES,
                        "Verifique o artigo: use “$e” em vez de “$u”.",
                        if (courseId == "en") "grammar-en-a" else null
                    )
                }

                // 3d. PREPOSITION
                if (u in allPrepositions && e in allPrepositions) {
                    return grammarResult(
                        ErrorCategory.PREPOSITION,
                        "Preposição inadequada neste contexto: use “$e” em vez de “$u”.",
                        if (courseId == "en") "grammar-en-time" else null
                    )
                }

                // 3e. PRONOUNS
                if (u in allPronouns && e in allPronouns) {
                    return grammarResult(
                        ErrorCategory.PRONOUNS,
                        "Atenção ao pronome ou possessivo: use “$e” em vez de “$u”.",
                        if (courseId == "en") "grammar-en-possessive" else "grammar-es-posesivos"
                    )
                }

                // 3f. Known semantic contrast -> VOCABULARY (never SPELLING!)
                if ((u to e) in semanticContrastPairs) {
                    return semanticResult(
                        "Atenção ao vocabulário: “$u” muda o sentido da frase; o esperado aqui é “$e”."
                    )
                }

                // 3g. SPELLING (close edit distance 1-2 on non-inflection, non-contrast word)
                if (editDistance(u, e) in 1..2 && maxOf(u.length, e.length) >= 3 && !isGrammaticalInflectionDiff(courseId, u, e)) {
                    return grammarResult(
                        ErrorCategory.SPELLING,
                        "Erro de ortografia em “$u”: a grafia correta é “$e”."
                    )
                }

                // 3h. VOCABULARY (single content word substitution in a >=2-word matching sentence)
                if (expTokens.size >= 2) {
                    return semanticResult(
                        "Palavra diferente do esperado: substitua “$u” por “$e”."
                    )
                }
            }
        }

        // 4. WORD_ORDER (same multiset of normalized words, different order)
        if (usrTokens.size == expTokens.size && usrTokens.sorted() == expTokens.sorted() && usrTokens != expTokens) {
            val msg = if (courseId == "en") {
                "Ordem das palavras incorreta. Lembre-se de que em inglês o adjetivo costuma vir antes do substantivo e o sujeito precede o verbo."
            } else {
                "A ordem das palavras precisa ser ajustada."
            }
            return grammarResult(ErrorCategory.WORD_ORDER, msg)
        }

        if (usrTokens.size == expTokens.size) {
            val diffIndices = expTokens.indices.filter { stripAccents(expTokens[it]) != stripAccents(usrTokens[it]) }
            if (diffIndices.size == 2 && expTokens.size >= 4) {
                // Two differences: check if both are spelling, or preposition+article, or vocabulary
                val pairs = diffIndices.map { usrTokens[it] to expTokens[it] }
                if (pairs.all { (u, e) -> u in allPrepositions && e in allPrepositions }) {
                    return grammarResult(ErrorCategory.PREPOSITION, "Revise as preposições da frase.")
                }
                if (pairs.all { (u, e) -> u in allArticles && e in allArticles }) {
                    return grammarResult(ErrorCategory.ARTICLES, "Revise os artigos da frase.")
                }
                if (pairs.all { (u, e) -> u in allPronouns && e in allPronouns }) {
                    return grammarResult(ErrorCategory.PRONOUNS, "Revise os pronomes da frase.")
                }
                if (pairs.all { (u, e) -> editDistance(u, e) in 1..2 && !isGrammaticalInflectionDiff(courseId, u, e) && (u to e) !in semanticContrastPairs }) {
                    return grammarResult(ErrorCategory.SPELLING, "Verifique a ortografia das palavras destacadas.")
                }
                return semanticResult("Algumas palavras não correspondem ao sentido esperado.")
            }
        }

        // 5. MISSING_WORDS vs single omitted Article/Preposition/Pronoun
        if (usrTokens.size < expTokens.size && isSubsequence(usrTokens, expTokens)) {
            val omitted = diffSubsequence(expTokens, usrTokens)
            if (omitted.size == 1) {
                val missing = omitted.single()
                if (missing in allArticles) {
                    return grammarResult(
                        ErrorCategory.ARTICLES,
                        "Faltou o artigo “$missing” antes do substantivo.",
                        if (courseId == "en") "grammar-en-a" else null
                    )
                }
                if (missing in allPrepositions) {
                    return grammarResult(
                        ErrorCategory.PREPOSITION,
                        "Faltou a preposição “$missing”.",
                        if (courseId == "en") "grammar-en-time" else null
                    )
                }
                if (missing in allPronouns) {
                    return grammarResult(
                        ErrorCategory.PRONOUNS,
                        "Faltou o pronome “$missing”.",
                        if (courseId == "es") "grammar-es-reflexivos" else "grammar-en-possessive"
                    )
                }
            }
            if (omitted.size <= 2) {
                return grammarResult(
                    ErrorCategory.MISSING_WORDS,
                    "Faltou incluir na frase: ${omitted.joinToString(", ") { "“$it”" }}."
                )
            }
        }

        // 6. EXTRA_WORDS vs single extra Article/Preposition/Pronoun
        if (usrTokens.size > expTokens.size && isSubsequence(expTokens, usrTokens)) {
            val extras = diffSubsequence(usrTokens, expTokens)
            if (extras.size == 1) {
                val extra = extras.single()
                if (extra in allArticles) {
                    return grammarResult(
                        ErrorCategory.ARTICLES,
                        "Não use o artigo “$extra” neste caso.",
                        if (courseId == "en") "grammar-en-a" else null
                    )
                }
                if (extra in allPrepositions) {
                    return grammarResult(
                        ErrorCategory.PREPOSITION,
                        "A preposição “$extra” não deve ser usada aqui."
                    )
                }
                if (extra in allPronouns) {
                    return grammarResult(
                        ErrorCategory.PRONOUNS,
                        "O pronome “$extra” está sobrando nesta estrutura."
                    )
                }
            }
            if (extras.size <= 2) {
                return grammarResult(
                    ErrorCategory.EXTRA_WORDS,
                    "Há palavra(s) adicionais na frase: ${extras.joinToString(", ") { "“$it”" }}."
                )
            }
        }

        return null
    }

    private fun isSubjectVerbAgreementError(
        courseId: String,
        u: String,
        e: String,
        expTokens: List<String>,
        idx: Int
    ): Boolean {
        if (courseId == "en") {
            if (u in setOf("am", "is", "are") && e in setOf("am", "is", "are")) return true
            if (u in setOf("was", "were") && e in setOf("was", "were")) return true
            if (u in setOf("have", "has") && e in setOf("have", "has")) return true
            if (u in setOf("do", "does") && e in setOf("do", "does")) return true
            if (u in setOf("don't", "doesn't") && e in setOf("don't", "doesn't")) return true
            if (isEnglishThirdPersonPair(u, e)) {
                // Only treat as SVA when it's actually a verb position (not a plural noun like "Two book please")
                val prev = expTokens.getOrNull(idx - 1)
                val looksLikeVerbContext = prev in enSubjectPronouns ||
                    (prev !in enNounDeterminers && (
                        prev in setOf("bus", "train", "class", "store", "shop", "teacher", "sister", "brother", "friend", "mother", "father") ||
                            enVerbLemmaGroups.any { u in it && e in it }
                        ))
                if (looksLikeVerbContext) return true
            }
        } else if (courseId == "es") {
            if (esVerbAgreementGroups.any { u in it && e in it }) return true
            // General Spanish singular/plural verb -n difference (cuesta/cuestan, está/están, vive/viven), excluding nouns after articles
            val prev = expTokens.getOrNull(idx - 1)
            val isVerbEnd = (u.endsWith("n") && u.dropLast(1).lastOrNull()?.let { it in "aeoáé" } == true) ||
                (e.endsWith("n") && e.dropLast(1).lastOrNull()?.let { it in "aeoáé" } == true)
            if (prev !in esArticles && isVerbEnd && u !in setOf("examen", "exame") && e !in setOf("examen", "exame") &&
                (u == e + "n" || e == u + "n")
            ) return true
        }
        return false
    }

    private fun isEnglishThirdPersonPair(a: String, b: String): Boolean {
        if (a == b) return false
        val pair = setOf(a, b)
        if (pair == setOf("has", "have") || pair == setOf("does", "do") || pair == setOf("goes", "go")) return true
        val (shorter, longer) = if (a.length < b.length) a to b else b to a
        if (longer == shorter + "s") return true
        if (longer == shorter + "es" && (shorter.endsWith("o") || shorter.endsWith("ch") ||
                shorter.endsWith("sh") || shorter.endsWith("ss") || shorter.endsWith("x") || shorter.endsWith("z"))
        ) return true
        if (shorter.endsWith("y") && longer == shorter.dropLast(1) + "ies") return true
        return false
    }

    private fun isConjugationError(
        courseId: String,
        u: String,
        e: String,
        expTokens: List<String> = emptyList(),
        idx: Int = -1
    ): Boolean {
        if (courseId == "en") {
            if (u in enIrregularConjugations && e in (enIrregularConjugations[u] ?: emptySet())) return true
            if (enVerbLemmaGroups.any { u in it && e in it }) return true
        } else if (courseId == "es") {
            if (u in esTenseOrInvalidForms && e in (esTenseOrInvalidForms[u] ?: emptySet())) return true
            if ((u in esSerForms && e in esEstarForms) || (u in esEstarForms && e in esSerForms)) return true
            if (esVerbAgreementGroups.any { u in it && e in it }) return true
            val prev = expTokens.getOrNull(idx - 1)
            val looksInfinitive = u.endsWith("ar") || u.endsWith("er") || u.endsWith("ir") ||
                e.endsWith("ar") || e.endsWith("er") || e.endsWith("ir")
            if (prev !in esArticles && looksInfinitive && u !in esNonVerbRWords && e !in esNonVerbRWords &&
                (u == e + "r" || e == u + "r")
            ) return true // infinitive vs stem
        }
        return false
    }

    private fun buildAgreementExplanation(
        courseId: String,
        u: String,
        e: String,
        bestCandidate: String,
        expTokens: List<String>,
        idx: Int,
        ruleSummary: String
    ): PedagogicalExplanation {
        if (courseId == "en") {
            if (u == "do" && e == "does" && expTokens.getOrNull(idx + 1) == "not") {
                return PedagogicalExplanation(
                    title = "Negação na 3ª pessoa (doesn't)",
                    ruleSummary = ruleSummary,
                    correctConstruction = bestCandidate,
                    comparativeExample = "I / You / We / They don't like coffee.  ×  He / She / It doesn't like coffee.",
                    brazilianTip = "Em português usamos “não” para todas as pessoas; em inglês, he/she/it exige “doesn't” e o verbo principal não ganha -s.",
                    grammarNoteId = "grammar-en-do",
                    reinforcement = ReinforcementPrompt(
                        promptPt = "Reforço rápido: traduza “Ele não gosta de chá.”",
                        expectedTarget = "He doesn't like tea.",
                        acceptedVariants = listOf("He does not like tea."),
                        hint = "Use doesn't com he e mantenha like na forma base."
                    )
                )
            }
            if (u in setOf("am", "is", "are") && e in setOf("am", "is", "are")) {
                return PedagogicalExplanation(
                    title = "Concordância do verbo be (am / is / are)",
                    ruleSummary = ruleSummary,
                    correctConstruction = bestCandidate,
                    comparativeExample = "I am ready.  ·  She is ready.  ·  They are ready.",
                    brazilianTip = "Em inglês, o sujeito é sempre obrigatório e define a forma de be: I → am, he/she/it → is, you/we/they → are.",
                    grammarNoteId = "grammar-en-be",
                    reinforcement = ReinforcementPrompt(
                        promptPt = "Reforço rápido: traduza “Ela está pronta.”",
                        expectedTarget = "She is ready.",
                        acceptedVariants = listOf("She's ready."),
                        hint = "Com she, use is."
                    )
                )
            }
            if (u in setOf("have", "has") && e in setOf("have", "has")) {
                return PedagogicalExplanation(
                    title = "Concordância de have / has",
                    ruleSummary = ruleSummary,
                    correctConstruction = bestCandidate,
                    comparativeExample = "I have a ticket.  ×  She has a ticket.",
                    brazilianTip = "Use has apenas com he, she, it ou substantivo no singular.",
                    grammarNoteId = "grammar-en-be",
                    reinforcement = ReinforcementPrompt(
                        promptPt = "Reforço rápido: traduza “Ele tem uma pergunta.”",
                        expectedTarget = "He has a question.",
                        hint = "Com he, use has."
                    )
                )
            }
            if (isEnglishThirdPersonPair(u, e)) {
                return PedagogicalExplanation(
                    title = "Terceira pessoa no presente simples (-s / -es)",
                    ruleSummary = ruleSummary,
                    correctConstruction = bestCandidate,
                    comparativeExample = "I work here.  ×  She works here.",
                    brazilianTip = "No presente afirmativo em inglês, verbos com he/she/it recebem -s, -es ou -ies.",
                    grammarNoteId = "grammar-en-do",
                    reinforcement = ReinforcementPrompt(
                        promptPt = "Reforço rápido: traduza “Ela trabalha aqui.”",
                        expectedTarget = "She works here.",
                        hint = "Acrescente -s ao verbo com she."
                    )
                )
            }
        } else if (courseId == "es") {
            return PedagogicalExplanation(
                title = "Concordância verbal em espanhol",
                ruleSummary = ruleSummary,
                correctConstruction = bestCandidate,
                comparativeExample = "Yo hablo español.  ·  Él habla español.  ·  Ellos hablan español.",
                brazilianTip = "Em espanhol, a terminação verbal muda conforme a pessoa e o número do sujeito (singular × plural).",
                grammarNoteId = "grammar-es-cuanto"
            )
        }
        return PedagogicalExplanation(
            title = ErrorCategory.SUBJECT_VERB_AGREEMENT.labelPt,
            ruleSummary = ruleSummary,
            correctConstruction = bestCandidate,
            comparativeExample = "Forma esperada: “$bestCandidate”.",
            grammarNoteId = if (courseId == "en") "grammar-en-be" else "grammar-es-cuanto"
        )
    }

    private fun buildCategoryExplanation(
        courseId: String,
        category: ErrorCategory,
        bestCandidate: String,
        ruleSummary: String,
        grammarNoteId: String?
    ): PedagogicalExplanation = when (category) {
        ErrorCategory.INTERROGATIVE -> if (courseId == "en") {
            PedagogicalExplanation(
                title = "Perguntas em inglês (auxiliar antes do sujeito)",
                ruleSummary = ruleSummary,
                correctConstruction = bestCandidate,
                comparativeExample = "You live here.  →  Do you live here?  ·  Where do you live?",
                brazilianTip = "Em português basta a entonação para perguntar; em inglês, é obrigatório colocar do/does/did ou be antes do sujeito.",
                grammarNoteId = grammarNoteId ?: "grammar-en-do",
                reinforcement = ReinforcementPrompt(
                    promptPt = "Reforço rápido: traduza “Onde você mora?”",
                    expectedTarget = "Where do you live?",
                    hint = "Use Where + do + you + live."
                )
            )
        } else {
            PedagogicalExplanation(
                title = "Perguntas em espanhol",
                ruleSummary = ruleSummary,
                correctConstruction = bestCandidate,
                comparativeExample = "¿Dónde vives?  ·  ¿Cuánto cuesta el café?",
                brazilianTip = "Pronomes interrogativos em espanhol sempre levam acento gráfico (qué, dónde, cuándo, cómo, cuánto).",
                grammarNoteId = grammarNoteId ?: "grammar-es-preguntas"
            )
        }

        ErrorCategory.NEGATION -> if (courseId == "en") {
            PedagogicalExplanation(
                title = "Negação em inglês (don't / doesn't / didn't)",
                ruleSummary = ruleSummary,
                correctConstruction = bestCandidate,
                comparativeExample = "I don't understand.  ·  She doesn't work today.  ·  I am not late.",
                brazilianTip = "Não traduza “não” como “no” antes de verbos em inglês: use don't/doesn't/didn't (ou not após be/auxiliar).",
                grammarNoteId = grammarNoteId ?: "grammar-en-do",
                reinforcement = ReinforcementPrompt(
                    promptPt = "Reforço rápido: traduza “Eu não entendo.”",
                    expectedTarget = "I don't understand.",
                    acceptedVariants = listOf("I do not understand."),
                    hint = "Use don't antes de understand."
                )
            )
        } else {
            PedagogicalExplanation(
                title = "Negação em espanhol (“no” antes do verbo)",
                ruleSummary = ruleSummary,
                correctConstruction = bestCandidate,
                comparativeExample = "No entiendo.  ·  Ella no trabaja hoy.",
                brazilianTip = "Em espanhol, basta colocar “no” imediatamente antes do verbo conjugado.",
                grammarNoteId = grammarNoteId ?: "grammar-es-preguntas"
            )
        }

        ErrorCategory.ARTICLES -> if (courseId == "en") {
            PedagogicalExplanation(
                title = "Artigos em inglês (a / an / the)",
                ruleSummary = ruleSummary,
                correctConstruction = bestCandidate,
                comparativeExample = "a coffee (som de consoante)  ×  an apple (som de vogal)  ·  the menu",
                brazilianTip = "Use “a” antes de som consonantal e “an” antes de som vocálico. Profissões em inglês também pedem a/an (I am a teacher).",
                grammarNoteId = grammarNoteId ?: "grammar-en-a",
                reinforcement = ReinforcementPrompt(
                    promptPt = "Reforço rápido: traduza “uma maçã”",
                    expectedTarget = "an apple",
                    hint = "Apple começa com som de vogal."
                )
            )
        } else {
            PedagogicalExplanation(
                title = "Artigos em espanhol (el / la / los / las)",
                ruleSummary = ruleSummary,
                correctConstruction = bestCandidate,
                comparativeExample = "el café (masc.)  ×  la cuenta (fem.)",
                brazilianTip = "Confira o gênero do substantivo em espanhol: algumas palavras mudam de gênero em relação ao português (ex.: la leche, el viaje).",
                grammarNoteId = grammarNoteId
            )
        }

        ErrorCategory.PREPOSITION -> if (courseId == "en") {
            PedagogicalExplanation(
                title = "Preposições em inglês (in / on / at / to)",
                ruleSummary = ruleSummary,
                correctConstruction = bestCandidate,
                comparativeExample = "at 8:00 (horário)  ·  on Monday (dia)  ·  in July (mês)",
                brazilianTip = "Em português “em/no/na” cobre vários casos; em inglês, horários usam at, dias e superfícies usam on, e meses/cidades/espaços fechados usam in.",
                grammarNoteId = grammarNoteId ?: "grammar-en-time"
            )
        } else {
            PedagogicalExplanation(
                title = "Preposições em espanhol (en / a / de / por / para)",
                ruleSummary = ruleSummary,
                correctConstruction = bestCandidate,
                comparativeExample = "Voy a la estación.  ·  Estoy en el hotel.",
                brazilianTip = "Movimento/destino usa “a” (ir a); localização estática usa “en” (estar en).",
                grammarNoteId = grammarNoteId
            )
        }

        ErrorCategory.CONJUGATION -> if (courseId == "es" && ruleSummary.contains("ser e estar")) {
            PedagogicalExplanation(
                title = "Ser × Estar em espanhol",
                ruleSummary = ruleSummary,
                correctConstruction = bestCandidate,
                comparativeExample = "Soy de Brasil (origem/identidade)  ×  El hotel está aquí (localização).",
                brazilianTip = "Em espanhol, localização geográfica — mesmo fixa, como um banco ou estação — usa sempre “estar”, e não “ser”.",
                grammarNoteId = "grammar-es-ser",
                reinforcement = ReinforcementPrompt(
                    promptPt = "Reforço rápido: traduza “O hotel fica aqui.”",
                    expectedTarget = "El hotel está aquí.",
                    hint = "Para localização em espanhol, use está."
                )
            )
        } else {
            PedagogicalExplanation(
                title = "Conjugação e tempo verbal",
                ruleSummary = ruleSummary,
                correctConstruction = bestCandidate,
                comparativeExample = "Construção esperada: “$bestCandidate”.",
                brazilianTip = if (courseId == "en") {
                    "Verbos irregulares no passado em inglês têm forma própria (go → went, buy → bought) e voltam à forma base após didn't."
                } else {
                    "Verifique o radical e a terminação do tempo verbal em espanhol."
                },
                grammarNoteId = grammarNoteId
            )
        }

        ErrorCategory.WORD_ORDER -> PedagogicalExplanation(
            title = "Ordem das palavras",
            ruleSummary = ruleSummary,
            correctConstruction = bestCandidate,
            comparativeExample = if (courseId == "en") "a small room (adjetivo + substantivo)  ×  um quarto pequeno" else "Ordem esperada: “$bestCandidate”.",
            brazilianTip = if (courseId == "en") "Em inglês, o adjetivo quase sempre antecede o substantivo." else null,
            grammarNoteId = grammarNoteId
        )

        ErrorCategory.PRONOUNS -> PedagogicalExplanation(
            title = "Pronomes e possessivos",
            ruleSummary = ruleSummary,
            correctConstruction = bestCandidate,
            comparativeExample = if (courseId == "en") "my ticket · your seat · her bag" else "mi boleto · tu asiento · su maleta",
            brazilianTip = if (courseId == "en") "Em inglês, os possessivos (my, your, his, her) não variam em gênero nem plural do objeto." else null,
            grammarNoteId = grammarNoteId
        )

        else -> PedagogicalExplanation(
            title = category.labelPt,
            ruleSummary = ruleSummary,
            correctConstruction = bestCandidate,
            comparativeExample = "Construção esperada: “$bestCandidate”.",
            grammarNoteId = grammarNoteId
        )
    }

    private fun tokenize(norm: String): List<String> = norm.split(' ').filter { it.isNotBlank() }

    private fun stripAccents(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD).replace("n\u0303", "ñ").replace(combiningMarks, "")

    private fun isSubsequence(sub: List<String>, full: List<String>): Boolean {
        var i = 0
        for (item in full) {
            if (i < sub.size && stripAccents(sub[i]) == stripAccents(item)) i++
        }
        return i == sub.size
    }

    private fun diffSubsequence(full: List<String>, sub: List<String>): List<String> = buildList {
        var i = 0
        for (item in full) {
            if (i < sub.size && stripAccents(sub[i]) == stripAccents(item)) i++
            else add(item)
        }
    }

    private fun candidateDistance(a: List<String>, b: List<String>): Int {
        val lenDiff = kotlin.math.abs(a.size - b.size) * 10
        val minLen = minOf(a.size, b.size)
        var tokenDiff = 0
        for (i in 0 until minLen) {
            if (a[i] != b[i]) tokenDiff += editDistance(a[i], b[i]).coerceAtMost(5)
        }
        return lenDiff + tokenDiff
    }

    private fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = minOf(curr[j] + 1, prev[j + 1] + 1, prev[j] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
