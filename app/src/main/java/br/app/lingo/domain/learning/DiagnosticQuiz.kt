package br.app.lingo.domain.learning

data class DiagnosticQuestion(
    val id: String,
    val courseId: String,
    val cefrLevel: String,
    val prompt: String,
    val options: List<String>,
    val answerIndex: Int,
    val explanation: String,
    val conceptId: String = ""
)

data class DiagnosticAssessment(
    val courseId: String,
    val score: Int,
    val total: Int,
    val suggestedUnit: String,
    val cefrLabel: String,
    val summary: String
)

/**
 * Optional 12-question diagnostic quiz per language spanning Pre-A1, A1, and A2.
 * Suggests a comfortable starting unit without locking any lesson on the learning path.
 */
object DiagnosticQuiz {
    fun questions(courseId: String): List<DiagnosticQuestion> {
        require(courseId in courseNames) { "Curso desconhecido: $courseId" }
        return if (courseId == "en") englishQuestions else spanishQuestions
    }

    fun evaluate(courseId: String, selectedAnswers: List<Int>): DiagnosticAssessment {
        val qs = questions(courseId)
        require(selectedAnswers.size == qs.size) { "Esperadas ${qs.size} respostas." }
        val score = qs.indices.count { i -> selectedAnswers[i] == qs[i].answerIndex }
        val (cefrLabel, preferredPrefixes) = when (score) {
            in 0..3 -> "Pré-A1" to listOf("Pré-A1", "Primeiros")
            in 4..6 -> "A1" to listOf("A1 ·", "Coisas")
            in 7..9 -> "A1+" to listOf("A1+", "A1 · Conversas")
            else -> "A2" to listOf("A2", "A1+")
        }
        val courseUnits = learningLessons.filter { it.courseId == courseId }.map { it.unit }.distinct()
        val suggestedUnit = preferredPrefixes.firstNotNullOfOrNull { prefix ->
            courseUnits.firstOrNull { it.startsWith(prefix) }
        } ?: courseUnits.first()
        val summary = when (cefrLabel) {
            "Pré-A1" -> "Sugestão: começar pelos fundamentos de $suggestedUnit. Todas as lições continuam livres."
            "A1" -> "Boa base inicial! Recomendamos seguir a partir de $suggestedUnit. Todas as lições continuam livres."
            "A1+" -> "Você já domina o básico! Sugerimos iniciar em $suggestedUnit para consolidar estruturas e evitar armadilhas."
            else -> "Excelente desempenho! Sugerimos começar em $suggestedUnit, mantendo todo o restante da trilha acessível."
        }
        return DiagnosticAssessment(
            courseId = courseId,
            score = score,
            total = qs.size,
            suggestedUnit = suggestedUnit,
            cefrLabel = cefrLabel,
            summary = summary
        )
    }

    private val englishQuestions = listOf(
        // Pre-A1 (4)
        DiagnosticQuestion(
            id = "diag-en-01", courseId = "en", cefrLevel = "Pré-A1",
            prompt = "Qual opção apresenta seu nome corretamente em inglês?",
            options = listOf("My name is Ana.", "My name are Ana.", "I name is Ana.", "Name my is Ana."),
            answerIndex = 0,
            explanation = "Com 'My name' (terceira pessoa do singular), usamos 'is'.",
            conceptId = "grammar-en-be"
        ),
        DiagnosticQuestion(
            id = "diag-en-02", courseId = "en", cefrLevel = "Pré-A1",
            prompt = "Complete: “They ______ from Brazil.”",
            options = listOf("is", "am", "are", "be"),
            answerIndex = 2,
            explanation = "Com 'they', 'we' e 'you', usamos 'are'.",
            conceptId = "grammar-en-be"
        ),
        DiagnosticQuestion(
            id = "diag-en-03", courseId = "en", cefrLevel = "Pré-A1",
            prompt = "Como se diz “Ela é minha irmã”?",
            options = listOf("She is my sister.", "She is me sister.", "Her is my sister.", "She are my sister."),
            answerIndex = 0,
            explanation = "Usamos o pronome sujeito 'she' com 'is' e o possessivo 'my'.",
            conceptId = "grammar-en-possessive"
        ),
        DiagnosticQuestion(
            id = "diag-en-04", courseId = "en", cefrLevel = "Pré-A1",
            prompt = "Escolha a frase correta sobre horário:",
            options = listOf("The bus leaves at six.", "The bus leaves on six.", "The bus leave in six.", "The bus leaves to six."),
            answerIndex = 0,
            explanation = "Horários exatos pedem a preposição 'at', e 'the bus' pede 'leaves'.",
            conceptId = "grammar-en-time"
        ),
        // A1 (4)
        DiagnosticQuestion(
            id = "diag-en-05", courseId = "en", cefrLevel = "A1",
            prompt = "Qual pergunta está gramaticalmente correta?",
            options = listOf("Does she work here?", "Does she works here?", "Do she work here?", "Work she here?"),
            answerIndex = 0,
            explanation = "Com 'she', usamos o auxiliar 'does' e o verbo principal fica na forma base ('work').",
            conceptId = "grammar-en-do"
        ),
        DiagnosticQuestion(
            id = "diag-en-06", courseId = "en", cefrLevel = "A1",
            prompt = "Complete: “I would like ______ apple and ______ water, please.”",
            options = listOf("a / a", "an / some", "an / a", "the / an"),
            answerIndex = 1,
            explanation = "'Apple' começa com som de vogal ('an apple'); 'water' é incontável ('some water').",
            conceptId = "grammar-en-a"
        ),
        DiagnosticQuestion(
            id = "diag-en-07", courseId = "en", cefrLevel = "A1",
            prompt = "Qual frase descreve uma ação acontecendo agora?",
            options = listOf("She reads every day.", "She reading a book.", "She is reading a book now.", "She read now."),
            answerIndex = 2,
            explanation = "Ações em andamento usam 'be' + verbo com '-ing' ('is reading').",
            conceptId = "grammar-en-ing"
        ),
        DiagnosticQuestion(
            id = "diag-en-08", courseId = "en", cefrLevel = "A1",
            prompt = "Qual frase segue a ordem natural em inglês?",
            options = listOf("She bought a coat blue.", "She bought an expensive blue coat.", "Bought she a blue coat.", "She a blue coat bought."),
            answerIndex = 1,
            explanation = "Em inglês, os adjetivos vêm antes do substantivo ('expensive blue coat').",
            conceptId = "en-word-order"
        ),
        // A2 (4)
        DiagnosticQuestion(
            id = "diag-en-09", courseId = "en", cefrLevel = "A2",
            prompt = "Escolha a forma correta no passado:",
            options = listOf("We goed to the museum.", "We went to the museum.", "We did went to the museum.", "We go yesterday to the museum."),
            answerIndex = 1,
            explanation = "'Went' é o passado irregular de 'go'.",
            conceptId = "en-conjugation"
        ),
        DiagnosticQuestion(
            id = "diag-en-10", courseId = "en", cefrLevel = "A2",
            prompt = "Complete a comparação: “The train is ______ than the bus.”",
            options = listOf("more fast", "fast", "faster", "fastest"),
            answerIndex = 2,
            explanation = "Adjetivos curtos como 'fast' formam o comparativo com '-er' + 'than'.",
            conceptId = "en-comparatives"
        ),
        DiagnosticQuestion(
            id = "diag-en-11", courseId = "en", cefrLevel = "A2",
            prompt = "Qual frase expressa conselho com naturalidade?",
            options = listOf("You should bring an umbrella.", "You should to bring an umbrella.", "You shoulds bring an umbrella.", "You should bringing an umbrella."),
            answerIndex = 0,
            explanation = "Verbos modais como 'should' são seguidos pelo verbo base sem 'to'.",
            conceptId = "en-modals"
        ),
        DiagnosticQuestion(
            id = "diag-en-12", courseId = "en", cefrLevel = "A2",
            prompt = "Complete: “Have you ever ______ to Recife?”",
            options = listOf("be", "was", "been", "being"),
            answerIndex = 2,
            explanation = "No present perfect ('have you ever...'), usa-se o particípio 'been'.",
            conceptId = "en-present-perfect"
        )
    )

    private val spanishQuestions = listOf(
        // Pre-A1 (4)
        DiagnosticQuestion(
            id = "diag-es-01", courseId = "es", cefrLevel = "Pré-A1",
            prompt = "Como se pergunta “Como você se chama?” de forma informal?",
            options = listOf("¿Cómo te llamas?", "¿Cómo tú llama?", "¿Qué te llamas?", "¿Dónde te llamas?"),
            answerIndex = 0,
            explanation = "Usa-se '¿Cómo te llamas?' com acento em 'cómo' por ser pergunta.",
            conceptId = "grammar-es-preguntas"
        ),
        DiagnosticQuestion(
            id = "diag-es-02", courseId = "es", cefrLevel = "Pré-A1",
            prompt = "Complete com ser ou estar: “El libro ______ en la mesa.”",
            options = listOf("es", "está", "son", "esta"),
            answerIndex = 1,
            explanation = "Para localização, usa-se 'estar' ('está', com acento).",
            conceptId = "grammar-es-ser"
        ),
        DiagnosticQuestion(
            id = "diag-es-03", courseId = "es", cefrLevel = "Pré-A1",
            prompt = "Escolha o possessivo correto: “______ zapatos son nuevos.”",
            options = listOf("Mi", "Mis", "Mío", "Me"),
            answerIndex = 1,
            explanation = "Com substantivo no plural ('zapatos'), o possessivo 'mi' vai para o plural: 'mis'.",
            conceptId = "grammar-es-posesivos"
        ),
        DiagnosticQuestion(
            id = "diag-es-04", courseId = "es", cefrLevel = "Pré-A1",
            prompt = "Como se diz “São oito horas” em espanhol?",
            options = listOf("Es las ocho.", "Son las ocho.", "Está las ocho.", "Son la ocho."),
            answerIndex = 1,
            explanation = "Para todas as horas a partir de dois, usa-se o plural 'Son las...'.",
            conceptId = "grammar-es-hora"
        ),
        // A1 (4)
        DiagnosticQuestion(
            id = "diag-es-05", courseId = "es", cefrLevel = "A1",
            prompt = "Complete a pergunta no mercado: “¿Cuánto ______ los tomates?”",
            options = listOf("cuesta", "cuestan", "cueste", "costar"),
            answerIndex = 1,
            explanation = "'Los tomates' está no plural, portanto o verbo concorda no plural: 'cuestan'.",
            conceptId = "grammar-es-cuanto"
        ),
        DiagnosticQuestion(
            id = "diag-es-06", courseId = "es", cefrLevel = "A1",
            prompt = "Qual frase sobre rotina usa o pronome reflexivo correto?",
            options = listOf("Yo levanto temprano.", "Me levanto temprano.", "Se levanto temprano.", "Te levanto temprano."),
            answerIndex = 1,
            explanation = "Com o verbo reflexivo 'levantarse' na 1ª pessoa, usa-se 'me levanto'.",
            conceptId = "grammar-es-reflexivos"
        ),
        DiagnosticQuestion(
            id = "diag-es-07", courseId = "es", cefrLevel = "A1",
            prompt = "Como expressar um plano para amanhã?",
            options = listOf("Voy viajar mañana.", "Voy a viajar mañana.", "Estoy viajar mañana.", "Voy para viajar mañana."),
            answerIndex = 1,
            explanation = "Planos futuros próximos usam a estrutura 'ir a + infinitivo' ('Voy a viajar').",
            conceptId = "grammar-es-preguntas"
        ),
        DiagnosticQuestion(
            id = "diag-es-08", courseId = "es", cefrLevel = "A1",
            prompt = "Qual frase distingue corretamente existência de localização?",
            options = listOf("Está una farmacia cerca.", "Hay una farmacia cerca.", "Son una farmacia cerca.", "Tiene una farmacia cerca."),
            answerIndex = 1,
            explanation = "Para apresentar algo indeterminado que existe em um lugar, usa-se 'hay'.",
            conceptId = "grammar-es-ser"
        ),
        // A2 (4)
        DiagnosticQuestion(
            id = "diag-es-09", courseId = "es", cefrLevel = "A2",
            prompt = "Escolha a opção com acentuação correta:",
            options = listOf("¿Donde está el tren?", "¿Dónde esta el tren?", "¿Dónde está el tren?", "¿Donde esta el tren?"),
            answerIndex = 2,
            explanation = "'Dónde' leva acento em perguntas e 'está' leva acento como forma do verbo estar.",
            conceptId = "grammar-es-preguntas"
        ),
        DiagnosticQuestion(
            id = "diag-es-10", courseId = "es", cefrLevel = "A2",
            prompt = "Complete no passado: “Ayer nosotros ______ al cine.”",
            options = listOf("vamos", "fuimos", "íbamos a ir ayer", "ir"),
            answerIndex = 1,
            explanation = "Para uma ação concluída ontem ('ayer'), usa-se o pretérito indefinido 'fuimos'.",
            conceptId = "es-past"
        ),
        DiagnosticQuestion(
            id = "diag-es-11", courseId = "es", cefrLevel = "A2",
            prompt = "Qual frase usa corretamente um pronome de objeto direto?",
            options = listOf("Compré el pan y lo comí.", "Compré el pan y le comí.", "Compré el pan y la comí.", "Compré el pan y se comí."),
            answerIndex = 0,
            explanation = "'El pan' é masculino singular; o pronome de objeto direto correspondente é 'lo'.",
            conceptId = "es-pronouns"
        ),
        DiagnosticQuestion(
            id = "diag-es-12", courseId = "es", cefrLevel = "A2",
            prompt = "Complete a comparação: “Este tren es ______ rápido que el autobús.”",
            options = listOf("muy", "más", "mas", "mejor"),
            answerIndex = 1,
            explanation = "Em comparações de superioridade, usa-se 'más ... que' (com acento; 'mas' sem acento significa 'porém').",
            conceptId = "es-comparatives"
        )
    )
}
