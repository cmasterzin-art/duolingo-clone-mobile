package br.app.lingo.domain.learning

private val lessonIdPattern = Regex("(en|es)-[0-9]{2,3}")
private val spanishMarkers = Regex("[¿¡ñ]|\\b(cuánto|quisiera|dónde|ustedes|cuesta|autobús)\\b")
private val englishMarkers = Regex("\\b(the|what|where|you|there|this|these|your|please|could|should)\\b")

/** Checks structural invariants and flags signals for human language review. */
fun curriculumIssues(lessons: List<Lesson> = learningLessons): List<String> = buildList {
    val lessonIds = mutableSetOf<String>()
    val exerciseIds = mutableSetOf<String>()
    val expansionIds = expandedLessons.map(Lesson::id).toSet()
    val newTargets = mutableSetOf<Pair<String, String>>()
    val processedPhrases = mutableSetOf<Pair<String, Phrase>>()
    for (lesson in lessons) {
        if (!lessonIds.add(lesson.id)) add("Lição repetida: ${lesson.id}")
        if (!lesson.id.matches(lessonIdPattern) || lesson.id.substringBefore('-') != lesson.courseId) {
            add("Lição atribuída ao curso errado: ${lesson.id}")
        }
        if (lesson.title.isBlank() || lesson.unit.isBlank() || lesson.goal.isBlank()) {
            add("Metadados incompletos: ${lesson.id}")
        }
        if (lesson.exercises.isEmpty()) add("Lição vazia: ${lesson.id}")
        val primaryPhrases = lesson.exercises.filter { it.kind != Kind.PAIR }.map { it.phrase }.toSet()
        val allPhrases = lesson.exercises.flatMap { it.phrases }.toSet()
        if (lesson.id in expansionIds && primaryPhrases != allPhrases) {
            add("Frase sem exercício próprio: ${lesson.id}")
        }
        for (exercise in lesson.exercises) {
            val id = exercise.id
            val phrase = exercise.phrase
            val options = exercise.phrases
            if (!exerciseIds.add(id)) add("Exercício repetido: $id")
            if (!id.startsWith("${lesson.id}-") || phrase !in options) add("Referência quebrada: $id")
            if ("-ex-" in id && !newTargets.add(lesson.courseId to normalizedAnswer(phrase.target))) {
                add("Frase principal repetida nos exercícios novos: $id")
            }
            if (exercise.kind == Kind.PAIR || exercise.kind == Kind.CHOICE || exercise.kind == Kind.LISTEN) {
                val translations = options.map { normalizedAnswer(it.portuguese) }
                val targets = options.map { normalizedAnswer(it.target) }
                if (options.size < 3 || translations.distinct().size != options.size ||
                    targets.distinct().size != options.size) add("Alternativas repetidas ou insuficientes: $id")
                if (exercise.kind != Kind.PAIR && options.count { exercise.accepts(it.portuguese) } != 1) {
                    add("Seleção sem resposta única: $id")
                }
                if (exercise.kind == Kind.PAIR && options.any { left ->
                        val accepted = (listOf(left.portuguese) + left.alternativesPt).map(::normalizedAnswer)
                        options.any { right -> right != left && normalizedAnswer(right.portuguese) in accepted }
                    }) add("Associação potencialmente ambígua: $id")
            }
            if (exercise.kind != Kind.PAIR && !exercise.accepts(exercise.solution())) {
                add("Gabarito rejeitado: $id")
            }
            if (exercise.kind == Kind.ORDER && !exercise.accepts(exercise.words().joinToString(" "))) {
                add("Palavras não recompõem a resposta: $id")
            }
            if (exercise.kind == Kind.GAP && "______" !in exercise.cloze()) add("Lacuna ausente: $id")
            options.forEach { row ->
                if (processedPhrases.add(lesson.courseId to row)) {
                    val target = normalizedAnswer(row.target)
                    val translation = normalizedAnswer(row.portuguese)
                    if (target.isBlank() || translation.isBlank() || row.note.isBlank()) {
                        add("Tradução, frase ou explicação ausente: $id")
                    }
                    if (lesson.courseId == "en" && spanishMarkers.containsMatchIn(target) ||
                        lesson.courseId == "es" && englishMarkers.containsMatchIn(target)) {
                        add("Marcador de outro idioma: $id")
                    }
                }
            }
        }
    }
}

private fun MutableList<String>.validateQuestion(question: ScenarioQuestion, id: String) {
    val options = question.options.map(::normalizedAnswer)
    if (question.answerIndex !in options.indices || options.size < 2 || options.any(String::isBlank) ||
        options.distinct().size != options.size || question.feedback.isBlank() || question.prompt.isBlank()) {
        add("Questão inválida: $id")
    }
}

private fun hasValidUnit(courseId: String, unit: String): Boolean =
    learningLessons.any { it.courseId == courseId && it.unit == unit }

internal fun scenarioIssues(): List<String> = buildList {
    val ids = mutableSetOf<String>()
    fun register(id: String, course: String) {
        if (!ids.add(id) || course !in courseNames) add("Metadados de atividade inválidos: $id")
    }
    stories.forEach { story ->
        register(story.id, story.courseId)
        if (story.target.isBlank() || story.translation.isBlank() || story.vocabulary.isEmpty() ||
            story.questions.isEmpty()) add("História incompleta: ${story.id}")
        story.questions.forEach { validateQuestion(it, story.id) }
    }
    dialogues.forEach { dialogue ->
        register(dialogue.id, dialogue.courseId)
        if (dialogue.steps.isEmpty()) add("Diálogo vazio: ${dialogue.id}")
        dialogue.steps.forEach {
            validateQuestion(it, dialogue.id)
            if (it.scene.isBlank()) add("Passo de diálogo sem contexto: ${dialogue.id}")
        }
    }
    grammarNotes.forEach { note ->
        register(note.id, note.courseId)
        if (note.body.isBlank() || note.typicalError.isBlank() || note.examples.isEmpty()) {
            add("Nota de gramática incompleta: ${note.id}")
        }
        if (!hasValidUnit(note.courseId, note.unit)) {
            add("Unidade gramatical desconhecida: ${note.id}")
        }
    }
}

/** Checks structural invariants across immersion activities (listening, speaking, writing, pairs). */
fun immersionIssues(): List<String> = buildList {
    val ids = mutableSetOf<String>()
    fun register(id: String, courseId: String, unit: String) {
        if (!ids.add(id) || courseId !in courseNames) add("Metadados de imersão inválidos: $id")
        if (!hasValidUnit(courseId, unit)) add("Unidade de imersão desconhecida: $id")
    }
    listeningSessions.forEach { session ->
        register(session.id, session.courseId, session.unit)
        if (session.title.isBlank() || session.focus.isBlank() || session.promptAudio.isBlank() ||
            session.transcript.isBlank() || session.translation.isBlank() || session.questions.isEmpty()) {
            add("Sessão de escuta incompleta: ${session.id}")
        }
        session.questions.forEach { validateQuestion(it, session.id) }
    }
    speakingActivities.forEach { activity ->
        register(activity.id, activity.courseId, activity.unit)
        if (activity.title.isBlank() || activity.target.isBlank() || activity.portuguese.isBlank() ||
            activity.tip.isBlank()) {
            add("Atividade de fala incompleta: ${activity.id}")
        }
    }
    errorFixItems.forEach { item ->
        register(item.id, item.courseId, item.unit)
        if (item.promptPt.isBlank() || item.buggySentence.isBlank() || item.correctedSentence.isBlank() ||
            item.errorCategory.isBlank() || item.conceptId.isBlank() || item.explanation.isBlank() ||
            normalizedAnswer(item.buggySentence) == normalizedAnswer(item.correctedSentence)) {
            add("Item de correção inválido: ${item.id}")
        }
    }
    transformItems.forEach { item ->
        register(item.id, item.courseId, item.unit)
        if (item.instruction.isBlank() || item.sourceSentence.isBlank() || item.expectedSentence.isBlank() ||
            item.conceptId.isBlank() || item.explanation.isBlank() ||
            normalizedAnswer(item.sourceSentence) == normalizedAnswer(item.expectedSentence)) {
            add("Item de transformação inválido: ${item.id}")
        }
    }
    guidedWritingItems.forEach { item ->
        register(item.id, item.courseId, item.unit)
        if (item.promptPt.isBlank() || item.goalHint.isBlank() || item.conceptId.isBlank() ||
            item.explanation.isBlank() || item.expectedAnswers.isEmpty() ||
            item.expectedAnswers.any { normalizedAnswer(it).isBlank() }) {
            add("Item de escrita guiada inválido: ${item.id}")
        }
    }
    minimalPairItems.forEach { item ->
        register(item.id, item.courseId, item.unit)
        if (item.wordA.isBlank() || item.meaningA.isBlank() || item.wordB.isBlank() ||
            item.meaningB.isBlank() || item.tip.isBlank() ||
            normalizedAnswer(item.wordA) == normalizedAnswer(item.wordB) ||
            (item.targetWord != item.wordA && item.targetWord != item.wordB)) {
            add("Par mínimo inválido: ${item.id}")
        }
    }
}
