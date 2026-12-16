package br.app.lingo.domain.learning

import java.text.Normalizer
import java.util.Locale

private val punctuationRegex = Regex("[.!?¿¡,;:«»“”\\\"]")
private val whitespaceRegex = Regex("[\\s\\p{Z}]+")
private val wordSplitRegex = Regex("\\s+")

// Accents and apostrophes can distinguish words (e.g. esta/está and well/we'll).
fun normalizedAnswer(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFC)
    .lowercase(Locale.ROOT)
    .replace('’', '\'')
    .replace('‘', '\'')
    .replace('´', '\'')
    .replace('`', '\'')
    .replace(punctuationRegex, " ")
    .replace(whitespaceRegex, " ")
    .trim()

fun matchesAnswer(input: String, accepted: List<String>): Boolean {
    val result = normalizedAnswer(input)
    return result.isNotBlank() && accepted.any {
        val expected = normalizedAnswer(it)
        result == expected || PedagogicalGrader.equivalent("en", expected, result) ||
            PedagogicalGrader.equivalent("es", expected, result)
    }
}

enum class Kind {
    CHOICE, TYPE, ORDER, GAP, PAIR, LISTEN, DICTATION,
    READING, DIALOGUE_GAP, ERROR_FIX, TRANSFORM, CONTEXT_DICTATION, GUIDED_WRITING, MINIMAL_PAIR, SIMULATION
}

internal val Kind.allowsDiagnosis: Boolean get() = when (this) {
    Kind.CHOICE, Kind.LISTEN, Kind.READING, Kind.MINIMAL_PAIR, Kind.PAIR -> false
    else -> true
}

data class Phrase(
    val target: String,
    val portuguese: String,
    val gap: String,
    val note: String,
    val alternativesPt: List<String>,
    val alternativesTarget: List<String>,
    val conceptId: String = "",
    val promptHint: String = ""
)

data class Exercise(
    val id: String,
    val kind: Kind,
    val phrase: Phrase,
    val phrases: List<Phrase>,
    val conceptId: String = "",
    val promptHint: String = ""
) {
    val resolvedConceptId: String get() = conceptId.ifBlank { phrase.conceptId }
    val resolvedPromptHint: String get() = promptHint.ifBlank { phrase.promptHint }
    fun words(): List<String> = phrase.target.trim { it in ".,!?¿¡" }
        .split(wordSplitRegex).map { it.trim { ch -> ch in ".,!?¿¡" } }
    fun cloze(): String = Regex("(?<![\\p{L}])" + Regex.escape(phrase.gap) + "(?![\\p{L}])")
        .replaceFirst(phrase.target, "______")
    fun gapAlternatives(): List<String> {
        if (phrase.gap.isBlank() || phrase.alternativesTarget.isEmpty()) return emptyList()
        val marker = "______"
        val templated = cloze()
        val markerIdx = templated.indexOf(marker)
        if (markerIdx < 0) return emptyList()
        val prefix = normalizedAnswer(templated.substring(0, markerIdx))
        val suffix = normalizedAnswer(templated.substring(markerIdx + marker.length))
        return phrase.alternativesTarget.mapNotNull { alt ->
            val normAlt = normalizedAnswer(alt)
            val afterPrefix = if (prefix.isEmpty()) normAlt
            else if (normAlt.startsWith("$prefix ")) normAlt.removePrefix("$prefix ")
            else return@mapNotNull null
            val middle = if (suffix.isEmpty()) afterPrefix
            else if (afterPrefix.endsWith(" $suffix")) afterPrefix.removeSuffix(" $suffix")
            else return@mapNotNull null
            middle.trim().takeIf { it.isNotBlank() && ' ' !in it }
        }.distinct()
    }
    fun accepts(answer: String): Boolean = PedagogicalGrader.grade(this, answer).accepted
    fun solution(): String = when (kind) {
        Kind.GAP, Kind.DIALOGUE_GAP -> phrase.gap.ifBlank { phrase.target }
        Kind.CHOICE, Kind.LISTEN, Kind.READING -> phrase.portuguese
        Kind.TYPE, Kind.ORDER, Kind.DICTATION, Kind.PAIR, Kind.ERROR_FIX, Kind.TRANSFORM,
        Kind.CONTEXT_DICTATION, Kind.GUIDED_WRITING, Kind.MINIMAL_PAIR, Kind.SIMULATION -> phrase.target
    }
}

data class Lesson(val id: String, val courseId: String, val unit: String, val title: String,
    val goal: String, val exercises: List<Exercise>)
val courseNames = linkedMapOf("en" to "Inglês", "es" to "Espanhol")

private fun line(target: String, portuguese: String, gap: String, note: String,
    alternativesPt: String = "", alternativesTarget: String = "") =
    Phrase(target, portuguese, gap, note, alternativesPt.split('|').filter(String::isNotBlank),
        alternativesTarget.split('|').filter(String::isNotBlank))

private fun lesson(id: String, unit: String, title: String, goal: String, vararg entries: Phrase): Lesson {
    val rows = entries.toList()
    val exercises = listOf(
        Exercise("$id-choice", Kind.CHOICE, rows[0], rows),
        Exercise("$id-type", Kind.TYPE, rows[1], rows),
        Exercise("$id-order", Kind.ORDER, rows[2], rows),
        Exercise("$id-gap", Kind.GAP, rows[3], rows),
        Exercise("$id-pair", Kind.PAIR, rows[0], rows),
        Exercise("$id-listen", Kind.LISTEN, rows.last(), rows)
    )
    return Lesson(id, id.substringBefore('-'), unit, title, goal, exercises)
}

private val originalLessons: List<Lesson> = listOf(
    lesson("en-01", "Primeiros encontros", "Cumprimentos", "Reconheça saudações e despedidas.",
        line("Good morning.", "Bom dia.", "morning", "Use good morning ao cumprimentar alguém pela manhã."),
        line("Good evening.", "Boa noite, ao chegar.", "evening", "Ao chegar à noite, use good evening. Na despedida, good night.", "Boa noite.|Boa noite, na chegada."),
        line("See you tomorrow.", "Até amanhã.", "tomorrow", "See you tomorrow é uma despedida com referência ao dia seguinte.", "Até amanhã!|Até o dia de amanhã.", "See you tomorrow!"),
        line("Good night.", "Boa noite, ao se despedir.", "night", "Good night é usado para se despedir ou antes de dormir.", "Boa noite.|Boa noite, na despedida.")
    ),
    lesson("en-02", "Primeiros encontros", "Apresentações", "Diga seu nome e pergunte o de outra pessoa.",
        line("My name is Ana.", "Meu nome é Ana.", "name", "My name is apresenta o nome de quem fala.", "Eu me chamo Ana.|Eu sou a Ana.|Me chamo Ana.|Eu sou Ana.", "I'm Ana.|I am Ana."),
        line("What is your name?", "Qual é o seu nome?", "your", "Your indica que o nome é da pessoa com quem você fala.", "Como você se chama?|Qual o seu nome?|Qual é seu nome?", "What's your name?"),
        line("I am from Brazil.", "Eu sou do Brasil.", "from", "Em inglês, from indica origem.", "Sou do Brasil.", "I'm from Brazil."),
        line("Nice to meet you.", "Prazer em conhecer você.", "meet", "Nice to meet you é uma expressão usada ao conhecer alguém.", "Prazer em te conhecer.|Muito prazer.|Prazer em conhecê-lo.|Prazer em conhecê-la.", "It's nice to meet you.|It is nice to meet you.")
    ),
    lesson("en-03", "Primeiros encontros", "Gentileza", "Agradeça e peça licença.",
        line("Thank you very much.", "Muito obrigado.", "very", "Very much intensifica o agradecimento.", "Muito obrigada.|Muitíssimo obrigado.|Muitíssimo obrigada.", "Thank you so much.|Thanks a lot."),
        line("You are welcome.", "De nada.", "welcome", "You're welcome responde a um agradecimento.", "Por nada.", "You're welcome."),
        line("Excuse me, please.", "Com licença, por favor.", "please", "Excuse me chama a atenção ou pede passagem."),
        line("I am sorry.", "Sinto muito.", "sorry", "I am sorry pode expressar pesar ou um pedido de desculpas.", "Desculpe.|Me desculpe.|Perdão.", "I'm sorry.")
    ),
    lesson("en-04", "Coisas do dia a dia", "Em casa", "Localize objetos e cômodos.",
        line("The key is on the table.", "A chave está em cima da mesa.", "on", "On indica contato com uma superfície.", "A chave está sobre a mesa.|A chave está na mesa."),
        line("My room is small.", "Meu quarto é pequeno.", "small", "O adjetivo small descreve o tamanho.", "O meu quarto é pequeno.", "My bedroom is small."),
        line("The kitchen is here.", "A cozinha fica aqui.", "here", "Here aponta para o lugar onde a pessoa está.", "A cozinha está aqui.|A cozinha é aqui."),
        line("Close the door, please.", "Feche a porta, por favor.", "door", "O imperativo pode começar diretamente com o verbo.", "Por favor, feche a porta.", "Please close the door.|Please shut the door.|Shut the door, please.")
    ),
    lesson("en-05", "Coisas do dia a dia", "No café", "Faça pedidos simples no balcão.",
        line("A coffee, please.", "Um café, por favor.", "coffee", "A coffee é uma forma de pedir uma porção de café.", "Por favor, um café.", "One coffee, please."),
        line("I would like some water.", "Eu gostaria de água.", "water", "Would like expressa um pedido educado.", "Gostaria de água.|Eu gostaria de um pouco de água.", "I'd like some water.|I'd like water.|I would like water."),
        line("Do you have tea?", "Você tem chá?", "have", "Use do antes de you para formar esta pergunta.", "Vocês têm chá?|Tem chá?|Você tem algum chá?"),
        line("The bill, please.", "A conta, por favor.", "bill", "Bill e check podem designar a conta de uma refeição.", "Por favor, a conta.", "The check, please.")
    ),
    lesson("en-06", "Coisas do dia a dia", "Horários", "Combine horários e fale da sua rotina.",
        line("It is eight o'clock.", "São oito horas.", "eight", "Use it is para dizer as horas.", "São oito.", "It's eight o'clock.|It is eight.|It's eight."),
        line("I work on Monday.", "Eu trabalho na segunda-feira.", "Monday", "Em inglês, use on com dias da semana.", "Trabalho na segunda-feira.|Eu trabalho na segunda."),
        line("The bus leaves at six.", "O ônibus sai às seis.", "at", "Use at com um horário definido.", "O ônibus parte às seis.|O ônibus sai às seis horas.", "The bus departs at six."),
        line("See you at noon.", "Nos vemos ao meio-dia.", "noon", "Noon significa meio-dia. See you at noon combina o próximo encontro.", "Nos vemos ao meio-dia.|Até o meio-dia.|Te vejo ao meio-dia.")
    ),
    lesson("en-07", "Pela cidade", "Como chegar", "Pergunte e entenda direções.",
        line("Where is the station?", "Onde fica a estação?", "Where", "Where pede uma localização.", "Onde está a estação?|Onde é a estação?", "Where's the station?"),
        line("Turn left here.", "Vire à esquerda aqui.", "left", "Turn left pede uma mudança de direção.", "Aqui, vire à esquerda.|Vire aqui à esquerda."),
        line("Go straight ahead.", "Siga em frente.", "straight", "Go straight ahead indica seguir na mesma direção.", "Vá em frente.|Siga reto.|Vá reto.", "Go straight.|Keep going straight."),
        line("The park is near the school.", "O parque fica perto da escola.", "near", "Near indica proximidade.", "O parque está perto da escola.|O parque é perto da escola.", "The park is close to the school.")
    ),
    lesson("en-08", "Pela cidade", "Nas compras", "Consulte preços, tamanhos e meios de pagamento.",
        line("How much is this shirt?", "Quanto custa esta camisa?", "much", "How much pergunta o preço.", "Quanto custa essa camisa?|Qual é o preço desta camisa?", "How much does this shirt cost?"),
        line("Do you have a smaller size?", "Você tem um tamanho menor?", "smaller", "Smaller é o comparativo de small.", "Tem um tamanho menor?|Vocês têm um tamanho menor?"),
        line("Can I pay by card?", "Posso pagar com cartão?", "card", "By card indica o meio de pagamento.", "Posso pagar no cartão?|Eu posso pagar com cartão?", "Can I pay with a card?|May I pay by card?"),
        line("I will take this one.", "Vou levar este.", "take", "I'll take indica a decisão de comprar.", "Vou levar esse.|Vou levar esta.|Vou levar essa.", "I'll take this one.")
    ),
    lesson("en-09", "Pela cidade", "Planos", "Faça um convite e responda.",
        line("Are you free today?", "Você está livre hoje?", "free", "Free pode significar disponível em um horário.", "Você tem tempo livre hoje?"),
        line("Let's go to the park.", "Vamos ao parque.", "park", "Let's apresenta uma sugestão que inclui quem fala.", "Vamos para o parque.|Vamos pro parque.", "Let us go to the park."),
        line("I can come tomorrow.", "Posso vir amanhã.", "tomorrow", "Can é seguido do verbo sem to.", "Eu posso vir amanhã."),
        line("That sounds great.", "Parece ótimo.", "great", "That sounds great expressa uma reação positiva a uma ideia.", "Isso parece ótimo.|Parece uma ótima ideia.", "It sounds great.")
    ),
    lesson("es-01", "Conhecer pessoas", "Saudações", "Cumprimente e se despeça em espanhol.",
        line("Buenos días.", "Bom dia.", "días", "Buenos días é uma saudação de manhã."),
        line("Buenas tardes.", "Boa tarde.", "tardes", "Em boas-vindas à tarde, use buenas tardes."),
        line("Hasta mañana.", "Até amanhã.", "mañana", "Hasta indica o momento do próximo encontro."),
        line("¿Cómo estás?", "Como você está?", "estás", "Cómo leva acento quando introduz uma pergunta.", "Como vai?|Como está você?", "¿Cómo está usted?")
    ),
    lesson("es-02", "Conhecer pessoas", "Apresentações", "Apresente seu nome, sua origem e seus amigos.",
        line("Me llamo Ana.", "Eu me chamo Ana.", "llamo", "Me llamo é uma forma frequente de apresentar o próprio nome.", "Meu nome é Ana.|Me chamo Ana.", "Mi nombre es Ana."),
        line("Soy de Brasil.", "Sou do Brasil.", "Brasil", "Use soy de para falar de sua origem.", "Eu sou do Brasil.", "Yo soy de Brasil."),
        line("Ella es mi amiga.", "Ela é minha amiga.", "amiga", "Mi acompanha o substantivo e indica posse.", "Ela é a minha amiga."),
        line("Mucho gusto.", "Muito prazer.", "gusto", "Mucho gusto é uma fórmula de apresentação.", "Prazer.|Prazer em conhecer você.", "Encantado.|Encantada.")
    ),
    lesson("es-03", "Conhecer pessoas", "Na conversa", "Peça para repetir e procure uma palavra.",
        line("No entiendo.", "Não entendo.", "entiendo", "No vem antes do verbo na forma negativa.", "Eu não entendo.", "Yo no entiendo."),
        line("¿Puedes repetir?", "Você pode repetir?", "repetir", "Puedes vem de poder e se combina com um infinitivo.", "Pode repetir?", "¿Puede repetir?"),
        line("Más despacio, por favor.", "Mais devagar, por favor.", "despacio", "Más despacio pede um ritmo menor.", "Por favor, mais devagar.", "Por favor, más despacio."),
        line("¿Qué significa esta palabra?", "O que significa esta palavra?", "palabra", "Qué leva acento em perguntas.", "O que essa palavra significa?|O que esta palavra significa?|O que significa essa palavra?")
    ),
    lesson("es-04", "Vida cotidiana", "No mercado", "Peça alimentos e consulte preços.",
        line("Quiero dos manzanas.", "Quero duas maçãs.", "manzanas", "Dois itens exigem o plural manzanas.", "Eu quero duas maçãs.", "Yo quiero dos manzanas."),
        line("¿Cuánto cuesta el pan?", "Quanto custa o pão?", "cuesta", "Cuesta concorda com el pan, que é singular.", "Qual é o preço do pão?"),
        line("Una bolsa, por favor.", "Uma sacola, por favor.", "bolsa", "Bolsa pode designar a sacola de compras.", "Uma bolsa, por favor.|Por favor, uma sacola.", "Por favor, una bolsa."),
        line("La tienda está abierta.", "A loja está aberta.", "abierta", "Abierta concorda com tienda, substantivo feminino.")
    ),
    lesson("es-05", "Vida cotidiana", "Pela cidade", "Localize serviços e siga instruções.",
        line("¿Dónde está la farmacia?", "Onde fica a farmácia?", "farmacia", "Dónde pergunta por um lugar.", "Onde está a farmácia?", "¿Dónde queda la farmacia?"),
        line("Gira a la derecha.", "Vire à direita.", "derecha", "A la derecha indica o lado direito.", "Vira à direita.|Vire para a direita.", "Gire a la derecha.|Dobla a la derecha."),
        line("El banco está cerca.", "O banco fica perto.", "cerca", "Cerca descreve proximidade.", "O banco está perto.", "El banco queda cerca."),
        line("Cruza la calle.", "Atravesse a rua.", "calle", "Cruza é o imperativo de cruzar para tú.", "Atravesse a via.|Atravessa a rua.", "Cruce la calle.")
    ),
    lesson("es-06", "Vida cotidiana", "Planos de viagem", "Combine transporte e horários.",
        line("Voy a viajar mañana.", "Vou viajar amanhã.", "viajar", "Ir a + infinitivo expressa um plano.", "Eu vou viajar amanhã.", "Yo voy a viajar mañana."),
        line("¿A qué hora sale el tren?", "A que horas sai o trem?", "tren", "A qué hora pergunta o horário.", "Que horas o trem sai?|A que horas o trem sai?"),
        line("Tengo una reserva.", "Tenho uma reserva.", "reserva", "Tengo é a primeira pessoa de tener.", "Eu tenho uma reserva.", "Yo tengo una reserva."),
        line("Nos vemos el viernes.", "Nos vemos na sexta-feira.", "viernes", "El viernes identifica a sexta-feira do encontro.", "A gente se vê na sexta-feira.|Nos vemos na sexta.", "Nos vemos el próximo viernes.")
    ),
    lesson("es-07", "Vida cotidiana", "Pessoas e personagens", "Descreva pessoas e personagens de uma história.",
        line("El hombre lee un libro.", "O homem lê um livro.", "hombre", "Hombre é um substantivo masculino e usa el."),
        line("La mujer escribe una carta.", "A mulher escreve uma carta.", "mujer", "Mujer usa o artigo feminino la."),
        line("El chico abre la puerta.", "O garoto abre a porta.", "chico", "Chico pode significar garoto ou menino.", "O menino abre a porta.|O rapaz abre a porta."),
        line("La niña dibuja una casa.", "A menina desenha uma casa.", "niña", "Em niña, ñ representa um som diferente de n."),
        line("El robot habla español.", "O robô fala espanhol.", "robot", "Em espanhol, robot corresponde a robô."),
        line("El zombi camina despacio.", "O zumbi anda devagar.", "zombi", "Zombi é a grafia usada nesta história.", "O zumbi caminha devagar.")
    )
)
private fun learningPhase(lesson: Lesson): Int {
    val index = lesson.id.substringAfter('-').toInt()
    return when (lesson.courseId) {
        "en" -> when (index) {
            in 1..3 -> 1
            in 10..18 -> 2
            in 4..6 -> 3
            in 19..27 -> 4
            in 7..9 -> 5
            in 28..45 -> 6
            else -> 100 + index
        }
        else -> when (index) {
            in 1..3 -> 1
            in 8..15 -> 2
            in 4..7 -> 3
            in 16..25 -> 4
            else -> 100 + index
        }
    }
}

val learningLessons: List<Lesson> by lazy {
    // These two false cognates need a cloze instead of the default positional task.
    val lessons = originalLessons + expandedLessons.map { lesson ->
        if (lesson.id != "es-26" && lesson.id != "es-27") lesson
        else lesson.copy(exercises = lesson.exercises.map {
            if (it.id == "es-26-ex-10" || it.id == "es-27-ex-4") it.copy(kind = Kind.GAP) else it
        })
    }
    courseNames.keys.flatMap { course ->
        lessons.filter { it.courseId == course }.sortedBy(::learningPhase)
    }
}
val exercisesById: Map<String, Exercise> by lazy { learningLessons.flatMap { it.exercises }.associateBy { it.id } }
val lessonsById: Map<String, Lesson> by lazy { learningLessons.associateBy { it.id } }
