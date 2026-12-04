package br.app.lingo.domain.learning

import java.text.Normalizer
import java.util.Locale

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

data class GradeResult(
    val verdict: GradeVerdict,
    val accepted: Boolean,
    val errorCategory: ErrorCategory? = null,
    val conceptId: String? = null,
    val explanation: String,
    val expectedAnswers: List<String>,
    val matchedVariant: String? = null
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
        "se" to "sé", "te" to "té", "de" to "dé", "solo" to "sólo"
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
                errorCategory = ErrorCategory.VOCABULARY,
                conceptId = concept.ifBlank { null },
                explanation = exercise.phrase.note.ifBlank { "Revise o significado desta expressão." },
                expectedAnswers = expectedList
            )
        }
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
            conceptId = concept
        )
    }

    fun gradeText(
        courseId: String,
        expectedPrimary: String,
        alternatives: List<String>,
        userInput: String,
        note: String = "",
        conceptId: String = ""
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

        val usrTokens = tokenize(normInput)

        // 3. Strict minor typo check against primary and alternatives
        for (candidate in expectedList) {
            val expTokens = tokenize(normalizedAnswer(candidate))
            val typo = checkStrictMinorTypo(courseId, expTokens, usrTokens)
            if (typo != null) {
                return GradeResult(
                    verdict = GradeVerdict.MINOR_TYPO,
                    accepted = true,
                    errorCategory = null,
                    conceptId = resolvedConcept,
                    explanation = "Pequeno erro de digitação em “${typo.first}” (esperado: “${typo.second}”). ${note}".trim(),
                    expectedAnswers = expectedList,
                    matchedVariant = candidate
                )
            }
        }

        // 4. Select best-matching candidate for deterministic diagnosis
        val bestCandidate = expectedList.minByOrNull { candidate ->
            candidateDistance(tokenize(normalizedAnswer(candidate)), usrTokens)
        } ?: expectedPrimary
        val expNorm = normalizedAnswer(bestCandidate)
        val expTokens = tokenize(expNorm)

        // 5. Check accentuation (exact same base characters, differs only in diacritics)
        if (stripAccents(normInput) == stripAccents(expNorm) && normInput != expNorm) {
            val diffAccentPair = usrTokens.zip(expTokens)
                .firstOrNull { (u, e) -> u != e && stripAccents(u) == stripAccents(e) }
            val detail = diffAccentPair?.let { (u, e) ->
                if (spanishAccentPairs[u] == e || spanishAccentPairs[e] == u) {
                    "Em espanhol, “$u” e “$e” têm funções diferentes. Use “$e” neste contexto."
                } else {
                    "Atenção à acentuação em “$e” (você escreveu “$u”)."
                }
            } ?: "Atenção aos acentos gráficos da resposta esperada."
            return GradeResult(
                verdict = GradeVerdict.GRAMMAR_ERROR,
                accepted = false,
                errorCategory = ErrorCategory.ACCENTUATION,
                conceptId = resolvedConcept ?: if (courseId == "es") "grammar-es-preguntas" else null,
                explanation = listOf(detail, note).filter { it.isNotBlank() }.joinToString(" "),
                expectedAnswers = expectedList
            )
        }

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
        )?.let { return it }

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
        if (u in knownRealWordsByCourse[courseId].orEmpty()) return null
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
        fun grammarResult(cat: ErrorCategory, msg: String, defaultConcept: String? = null) = GradeResult(
            verdict = GradeVerdict.GRAMMAR_ERROR,
            accepted = false,
            errorCategory = cat,
            conceptId = conceptId ?: defaultConcept,
            explanation = listOf(msg, note).filter { it.isNotBlank() }.joinToString(" ").trim(),
            expectedAnswers = expectedList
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
                    return grammarResult(
                        ErrorCategory.SUBJECT_VERB_AGREEMENT,
                        "Erro de concordância verbal: com este sujeito, use “$e” em vez de “$u”.",
                        if (courseId == "en") "grammar-en-be" else "grammar-es-cuanto"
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

    private fun tokenize(norm: String): List<String> = norm.split(' ').filter { it.isNotBlank() }

    private fun stripAccents(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD).replace(combiningMarks, "")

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
