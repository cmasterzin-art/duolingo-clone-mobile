package br.app.lingo.domain.learning

import br.app.lingo.domain.adventures.AdventureCatalog
import br.app.lingo.domain.adventures.AdventureScenario
import br.app.lingo.domain.adventures.AdventureSceneType
import br.app.lingo.domain.radio.RadioCatalog
import br.app.lingo.domain.radio.RadioEpisode
import br.app.lingo.domain.writing.WritingActivity
import br.app.lingo.domain.writing.WritingCatalog

enum class ConnectionTargetKind(val labelPt: String) {
    RADIO("Ouvir no Rádio"),
    ADVENTURE("Conversar em Aventura"),
    WRITING("Praticar no Writing Lab"),
    READER("Ler História")
}

data class LearningConnection(
    val kind: ConnectionTargetKind,
    val targetId: String,
    val titlePt: String,
    val subtitlePt: String,
    val sharedThemePt: String
)

/**
 * Connects Radio episodes, Adventures, Writing Lab activities, and Stories by shared themes
 * without forcing navigation paths or duplicating FSRS-6 cards.
 */
object LearningConnections {

    private fun normalizeTheme(raw: String): String = when (raw.lowercase()) {
        "cafe", "drinks", "coffee" -> "cafe"
        "routine", "time", "morning" -> "routine"
        "travel", "transport", "airport", "hotel" -> "travel"
        "campus", "study", "school" -> "campus"
        "restaurant", "food", "dinner" -> "restaurant"
        "shopping", "market", "store" -> "shopping"
        "friends", "outdoors", "social", "hobbies" -> "friends"
        "health", "pharmacy", "sleep" -> "health"
        "work", "office" -> "work"
        "city", "news", "weather", "home", "identity", "pets" -> "city"
        else -> raw.lowercase()
    }

    private fun themeLabelPt(theme: String): String = when (normalizeTheme(theme)) {
        "cafe" -> "Cafeteria e bebidas"
        "routine" -> "Rotina e cotidiano"
        "travel" -> "Viagens e transporte"
        "campus" -> "Estudos e faculdade"
        "restaurant" -> "Restaurante e alimentação"
        "shopping" -> "Compras e mercado"
        "friends" -> "Amigos e convites"
        "health" -> "Saúde e bem-estar"
        "work" -> "Trabalho e projetos"
        else -> "Vida na cidade"
    }

    private fun adventureTheme(scene: AdventureSceneType): String = when (scene) {
        AdventureSceneType.CAFE -> "cafe"
        AdventureSceneType.AIRPORT, AdventureSceneType.HOTEL -> "travel"
        AdventureSceneType.RESTAURANT -> "restaurant"
        AdventureSceneType.MARKET, AdventureSceneType.SHOP -> "shopping"
        AdventureSceneType.CAMPUS -> "campus"
        AdventureSceneType.OFFICE -> "work"
        AdventureSceneType.HEALTH -> "health"
        AdventureSceneType.STREET -> "city"
    }

    fun forRadioEpisode(episode: RadioEpisode): List<LearningConnection> {
        val norm = normalizeTheme(episode.themeTag)
        val themePt = themeLabelPt(norm)
        val result = mutableListOf<LearningConnection>()

        AdventureCatalog.scenarios
            .firstOrNull { it.courseId == episode.courseId && adventureTheme(it.scene) == norm }
            ?.let { adv ->
                result += LearningConnection(
                    kind = ConnectionTargetKind.ADVENTURE,
                    targetId = adv.id,
                    titlePt = adv.titlePt,
                    subtitlePt = adv.goalPt,
                    sharedThemePt = themePt
                )
            }

        WritingCatalog.byCourse(episode.courseId)
            .firstOrNull { normalizeTheme(it.themeTag) == norm }
            ?.let { act ->
                result += LearningConnection(
                    kind = ConnectionTargetKind.WRITING,
                    targetId = act.id,
                    titlePt = act.titlePt,
                    subtitlePt = act.goalPt,
                    sharedThemePt = themePt
                )
            }

        return result
    }

    fun forWritingActivity(activity: WritingActivity): List<LearningConnection> {
        val norm = normalizeTheme(activity.themeTag)
        val themePt = themeLabelPt(norm)
        val result = mutableListOf<LearningConnection>()

        RadioCatalog.forCourse(activity.courseId)
            .firstOrNull { normalizeTheme(it.themeTag) == norm }
            ?.let { ep ->
                result += LearningConnection(
                    kind = ConnectionTargetKind.RADIO,
                    targetId = ep.id,
                    titlePt = ep.titlePt,
                    subtitlePt = "${ep.show.title} · ${ep.level}",
                    sharedThemePt = themePt
                )
            }

        AdventureCatalog.scenarios
            .firstOrNull { it.courseId == activity.courseId && adventureTheme(it.scene) == norm }
            ?.let { adv ->
                result += LearningConnection(
                    kind = ConnectionTargetKind.ADVENTURE,
                    targetId = adv.id,
                    titlePt = adv.titlePt,
                    subtitlePt = adv.goalPt,
                    sharedThemePt = themePt
                )
            }

        return result
    }

    fun forAdventure(scenario: AdventureScenario): List<LearningConnection> {
        val norm = adventureTheme(scenario.scene)
        val themePt = themeLabelPt(norm)
        val result = mutableListOf<LearningConnection>()

        RadioCatalog.forCourse(scenario.courseId)
            .firstOrNull { normalizeTheme(it.themeTag) == norm }
            ?.let { ep ->
                result += LearningConnection(
                    kind = ConnectionTargetKind.RADIO,
                    targetId = ep.id,
                    titlePt = ep.titlePt,
                    subtitlePt = "${ep.show.title} · ${ep.level}",
                    sharedThemePt = themePt
                )
            }

        WritingCatalog.byCourse(scenario.courseId)
            .firstOrNull { normalizeTheme(it.themeTag) == norm }
            ?.let { act ->
                result += LearningConnection(
                    kind = ConnectionTargetKind.WRITING,
                    targetId = act.id,
                    titlePt = act.titlePt,
                    subtitlePt = act.goalPt,
                    sharedThemePt = themePt
                )
            }

        return result
    }
}
