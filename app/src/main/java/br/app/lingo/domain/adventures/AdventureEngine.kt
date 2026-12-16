package br.app.lingo.domain.adventures

import br.app.lingo.domain.learning.GradeResult
import br.app.lingo.domain.learning.PedagogicalGrader
import br.app.lingo.domain.learning.normalizedAnswer

enum class AdventureSceneType(val labelPt: String) {
    CAFE("Cafeteria"),
    AIRPORT("Aeroporto"),
    HOTEL("Hotel"),
    RESTAURANT("Restaurante"),
    MARKET("Supermercado"),
    CAMPUS("Faculdade"),
    OFFICE("Trabalho"),
    STREET("Rua e Transporte"),
    HEALTH("Saúde e Farmácia"),
    SHOP("Loja")
}

enum class CharacterRole(val displayNamePt: String, val badge: String) {
    BARISTA("Barista", "Café"),
    AIRPORT_AGENT("Atendente", "Embarque"),
    RECEPTIONIST("Recepcionista", "Hotel"),
    WAITER("Garçom", "Mesa"),
    CLERK("Atendente", "Loja"),
    PROFESSOR("Colega / Prof.", "Campus"),
    COLLEAGUE("Colega", "Equipe"),
    LOCAL("Morador", "Cidade"),
    PHARMACIST("Farmacêutico", "Saúde")
}

data class AdventureBranch(
    val id: String,
    val intentLabelPt: String,
    val sampleResponse: String,
    val acceptedResponses: List<String>,
    val intentKeywords: List<String>,
    val feedbackPt: String,
    val nextNodeId: String? // null = adventure completed
)

data class AdventureNode(
    val id: String,
    val speakerName: String,
    val speakerRole: CharacterRole,
    val promptTarget: String,
    val promptPt: String,
    val contextHintPt: String,
    val branches: List<AdventureBranch>
)

data class AdventureScenario(
    val id: String,
    val courseId: String,
    val level: String,
    val titlePt: String,
    val goalPt: String,
    val scene: AdventureSceneType,
    val startNodeId: String,
    val nodes: List<AdventureNode>,
    val completionSummaryPt: String
) {
    fun nodeById(nodeId: String): AdventureNode? = nodes.firstOrNull { it.id == nodeId }
}

data class AdventureTurnRecord(
    val nodeId: String,
    val speakerLine: String,
    val userResponse: String,
    val matchedBranchId: String,
    val intentLabelPt: String,
    val viaVoice: Boolean
)

data class AdventureEvaluation(
    val accepted: Boolean,
    val matchedBranch: AdventureBranch? = null,
    val feedbackPt: String,
    val gradeResult: GradeResult? = null
)

/**
 * Deterministic finite-state machine & intent matcher for offline Lingo Adventures 2.0.
 * Distinguishes affirmations vs negations, requests vs questions, refusals, ambiguities,
 * and prior-turn context without simulating unconstrained LLM chat.
 */
object AdventureEngine {

    private val enNegationMarkers = setOf("no", "not", "don't", "doesn't", "didn't", "won't", "can't", "cannot", "never", "without", "neither")
    private val esNegationMarkers = setOf("no", "nunca", "jamás", "jamas", "tampoco", "sin", "ningún", "ningun", "ninguno", "ninguna")
    private val enQuestionStarts = setOf("do", "does", "did", "is", "are", "was", "were", "can", "could", "would", "will", "what", "where", "when", "who", "which", "why", "how")
    private val esQuestionStarts = setOf("qué", "que", "dónde", "donde", "cuándo", "cuando", "quién", "quien", "cómo", "como", "cuánto", "cuanto", "cuál", "cual", "tienen", "hay", "tiene", "puedo")
    private val requestQuestionPrefixes = listOf("can i have", "could i have", "may i have", "can i pay", "could you", "can you", "can i book", "can i try")

    internal fun hasNegation(courseId: String, tokens: List<String>): Boolean {
        val markers = if (courseId == "es") esNegationMarkers else enNegationMarkers
        return tokens.any { it in markers }
    }

    internal fun isInformationQuestion(courseId: String, rawInput: String, norm: String, tokens: List<String>): Boolean {
        // Polite requests like "Can I have a coffee?" or "Can I pay by card?" are requests, not pure info questions
        if (requestQuestionPrefixes.any { norm.startsWith(it) }) return false
        val trimmed = rawInput.trim()
        if (trimmed.endsWith("?") || trimmed.startsWith("¿")) return true
        val starts = if (courseId == "es") esQuestionStarts else enQuestionStarts
        return tokens.firstOrNull() in starts
    }

    private fun branchExpectsNegation(courseId: String, branch: AdventureBranch): Boolean {
        val sampleTokens = normalizedAnswer(branch.sampleResponse).split(' ').filter { it.isNotBlank() }
        return hasNegation(courseId, sampleTokens) ||
            branch.intentKeywords.any { g -> g.split('|').any { it in enNegationMarkers || it in esNegationMarkers } }
    }

    private fun branchExpectsQuestion(courseId: String, branch: AdventureBranch): Boolean {
        val normSample = normalizedAnswer(branch.sampleResponse)
        val sampleTokens = normSample.split(' ').filter { it.isNotBlank() }
        return isInformationQuestion(courseId, branch.sampleResponse, normSample, sampleTokens)
    }

    fun evaluateResponse(
        scenario: AdventureScenario,
        node: AdventureNode,
        userInput: String,
        history: List<AdventureTurnRecord> = emptyList()
    ): AdventureEvaluation {
        val norm = normalizedAnswer(userInput)
        if (norm.isBlank()) {
            return AdventureEvaluation(
                accepted = false,
                feedbackPt = "Digite ou fale uma resposta curta seguindo uma das intenções sugeridas abaixo."
            )
        }

        val userTokensList = norm.split(' ').filter { it.isNotBlank() }
        val userTokens = userTokensList.toSet()
        val userHasNeg = hasNegation(scenario.courseId, userTokensList)
        val userIsInfoQ = isInformationQuestion(scenario.courseId, userInput, norm, userTokensList)

        // 1. Exact or PedagogicalGrader-equivalent match against curated branch responses
        for (branch in node.branches) {
            val allAccepted = (listOf(branch.sampleResponse) + branch.acceptedResponses).distinct()
            val matched = allAccepted.any { candidate ->
                val normCand = normalizedAnswer(candidate)
                norm == normCand || PedagogicalGrader.equivalent(scenario.courseId, normCand, norm)
            }
            if (matched) {
                return AdventureEvaluation(
                    accepted = true,
                    matchedBranch = branch,
                    feedbackPt = branch.feedbackPt
                )
            }
        }

        // 2. Deterministic intent matching with polarity (affirmation vs negation) and speech-act (request vs question) guards
        val rawKeywordMatches = node.branches.filter { branch ->
            branch.intentKeywords.isNotEmpty() && branch.intentKeywords.all { group ->
                group.split('|').any { syn ->
                    val normSyn = normalizedAnswer(syn)
                    if (' ' in normSyn) norm.contains(normSyn) else normSyn in userTokens
                }
            }
        }

        if (rawKeywordMatches.size > 1) {
            val labels = rawKeywordMatches.joinToString(" ou ") { "“${it.intentLabelPt}”" }
            return AdventureEvaluation(
                accepted = false,
                feedbackPt = "Sua resposta ficou ambígua entre $labels. Escolha apenas uma intenção clara nesta etapa."
            )
        }

        if (rawKeywordMatches.size == 1) {
            val branch = rawKeywordMatches.single()
            val expectsNeg = branchExpectsNegation(scenario.courseId, branch)
            val expectsQ = branchExpectsQuestion(scenario.courseId, branch)

            // Guard 1: Negation mismatch (e.g. "I don't want coffee" must NOT match affirmative "Pedir café")
            if (userHasNeg && !expectsNeg) {
                val negBranch = node.branches.firstOrNull { branchExpectsNegation(scenario.courseId, it) }
                val suggestion = negBranch?.let { " Se quiser recusar, tente: “${it.sampleResponse}”." }
                    ?: " Se quiser pedir este item, use uma frase afirmativa como “${branch.sampleResponse}”."
                return AdventureEvaluation(
                    accepted = false,
                    feedbackPt = "Você usou uma negação, mas a intenção “${branch.intentLabelPt}” é afirmativa.$suggestion"
                )
            }

            // Guard 2: Pure information question vs order/statement (e.g. "Do you have coffee?" vs "I want coffee")
            if (userIsInfoQ && !expectsQ) {
                return AdventureEvaluation(
                    accepted = false,
                    feedbackPt = "Você fez uma pergunta, mas esta etapa espera uma resposta direta ou pedido (ex.: “${branch.sampleResponse}”)."
                )
            }

            // Prior-turn context acknowledgement when applicable
            val priorNote = if (history.isNotEmpty() && branch.nextNodeId == null) " Ótima continuidade no diálogo!" else ""
            return AdventureEvaluation(
                accepted = true,
                matchedBranch = branch,
                feedbackPt = "${branch.feedbackPt}$priorNote (Exemplo natural: “${branch.sampleResponse}”.)"
            )
        }

        // 3. Fallback: grade against closest branch sample using PedagogicalGrader for helpful feedback
        val closestBranch = node.branches.minByOrNull { branch ->
            val refTokens = normalizedAnswer(branch.sampleResponse).split(' ').toSet()
            -userTokens.intersect(refTokens).size
        } ?: node.branches.first()

        val grade = PedagogicalGrader.gradeText(
            courseId = scenario.courseId,
            expectedPrimary = closestBranch.sampleResponse,
            alternatives = closestBranch.acceptedResponses,
            userInput = userInput
        )
        if (grade.accepted) {
            return AdventureEvaluation(
                accepted = true,
                matchedBranch = closestBranch,
                feedbackPt = "${closestBranch.feedbackPt} ${grade.explanation}".trim(),
                gradeResult = grade
            )
        }

        val intentsList = node.branches.joinToString(" / ") { it.intentLabelPt }
        return AdventureEvaluation(
            accepted = false,
            feedbackPt = "${grade.explanation} Intenções aceitas nesta etapa: $intentsList.",
            gradeResult = grade
        )
    }
}
