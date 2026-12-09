package com.example.model

import androidx.annotation.DrawableRes
import com.example.R

enum class ScenarioCategory(
    val labelPt: String,
    val shortLabelPt: String,
    val descriptionPt: String,
    @param:DrawableRes val bannerRes: Int
) {
    TRAVEL(
        labelPt = "Viagens",
        shortLabelPt = "Viagens",
        descriptionPt = "Aeroporto, hotel, restaurante e imigração",
        bannerRes = R.drawable.img_cat_travel_1796754721761
    ),
    WORK(
        labelPt = "Trabalho",
        shortLabelPt = "Trabalho",
        descriptionPt = "Entrevistas, reuniões e networking",
        bannerRes = R.drawable.img_cat_work_1796754723280
    ),
    DAILY(
        labelPt = "Dia a Dia",
        shortLabelPt = "Dia a Dia",
        descriptionPt = "Cafeteria, compras, saúde e moradia",
        bannerRes = R.drawable.img_cat_daily_1796754724655
    ),
    SOCIAL(
        labelPt = "Social",
        shortLabelPt = "Social",
        descriptionPt = "Festas, amigos, small talk e hobbies",
        bannerRes = R.drawable.img_cat_social_1796754724154
    );

    companion object {
        fun fromNameOrDefault(name: String): ScenarioCategory =
            entries.firstOrNull { it.name == name } ?: TRAVEL
    }
}

enum class CefrLevel(val code: String, val labelPt: String, val shortLabelPt: String) {
    A1_A2("A1–A2", "Iniciante (A1–A2)", "A1–A2"),
    B1_B2("B1–B2", "Intermediário (B1–B2)", "B1–B2"),
    C1("C1", "Avançado (C1)", "C1");

    companion object {
        fun fromNameOrDefault(name: String): CefrLevel =
            entries.firstOrNull { it.name == name } ?: B1_B2
    }
}

enum class VoiceAccent(val labelPt: String, val shortLabel: String, val languageTag: String) {
    US("Estados Unidos", "EUA", "en-US"),
    UK("Reino Unido", "RU", "en-GB");

    companion object {
        fun fromNameOrDefault(name: String): VoiceAccent =
            entries.firstOrNull { it.name == name } ?: US
    }
}

enum class ThemePreference(val labelPt: String) {
    LIGHT("Claro"),
    DARK("Escuro"),
    SYSTEM("Sistema");

    companion object {
        fun fromNameOrDefault(name: String): ThemePreference =
            entries.firstOrNull { it.name == name } ?: LIGHT
    }
}

enum class AppUniverse(
    val labelPt: String,
    val formatLabelPt: String,
    val worldNamePt: String,
    val taglinePt: String,
    val mascotName: String,
    val mascotGreetingPt: String,
    val mascotCheerPt: String,
    val homeTabLabelPt: String,
    val notebookLabelPt: String,
    val unitPrefixPt: String,
    val challengeLabelPt: String,
    val categoryUnitNamesPt: Map<ScenarioCategory, String>,
    val levelTitlesPt: List<String>
) {
    HEROES(
        labelPt = "Heróis",
        formatLabelPt = "QUADRINHO • HQ",
        worldNamePt = "Liga da Fala",
        taglinePt = "Sua trilha como páginas de HQ, quadros de ação e balões de diálogo!",
        mascotName = "Zap",
        mascotGreetingPt = "Nova edição na banca! Escolha um quadro e entre em cena falando inglês!",
        mascotCheerPt = "FIM DA EDIÇÃO! Você salvou o dia com um inglês de herói!",
        homeTabLabelPt = "HQ",
        notebookLabelPt = "Arsenal",
        unitPrefixPt = "EDIÇÃO",
        challengeLabelPt = "EDIÇÃO EXTRA",
        categoryUnitNamesPt = mapOf(
            ScenarioCategory.TRAVEL to "Operação Fronteira",
            ScenarioCategory.WORK to "Quartel-General",
            ScenarioCategory.DAILY to "Patrulha Urbana",
            ScenarioCategory.SOCIAL to "Aliança Secreta"
        ),
        levelTitlesPt = listOf(
            "Recruta da Capa",
            "Vigilante da Voz",
            "Agente Bilíngue",
            "Defensor Global",
            "Herói Fluente",
            "Capitão do Diálogo",
            "Guardião Sônico",
            "Lenda Suprema"
        )
    ),
    RPG(
        labelPt = "RPG",
        formatLabelPt = "RPG DE MESA",
        worldNamePt = "Reino da Fluência",
        taglinePt = "Campanha em mapa de pergaminho, dados D20, ficha e selos de cera!",
        mascotName = "Runa",
        mascotGreetingPt = "Role a iniciativa, aventureiro! O mapa da campanha aguarda sua voz.",
        mascotCheerPt = "Acerto crítico! A taverna inteira celebra sua vitória na mesa!",
        homeTabLabelPt = "Mapa",
        notebookLabelPt = "Grimório",
        unitPrefixPt = "ATO",
        challengeLabelPt = "CONTRATO DO DIA",
        categoryUnitNamesPt = mapOf(
            ScenarioCategory.TRAVEL to "Terras Distantes",
            ScenarioCategory.WORK to "Salão da Guilda",
            ScenarioCategory.DAILY to "Vila do Mercado",
            ScenarioCategory.SOCIAL to "Taverna Dourada"
        ),
        levelTitlesPt = listOf(
            "Aprendiz da Vila",
            "Escudeiro das Palavras",
            "Explorador de Runas",
            "Bardo Viajante",
            "Cavaleiro Fluente",
            "Mestre de Guilda",
            "Sábio Real",
            "Arquimago da Fala"
        )
    ),
    SPACE(
        labelPt = "Sci-Fi",
        formatLabelPt = "SÉRIE ORIGINAL",
        worldNamePt = "Órbita do Inglês",
        taglinePt = "Temporadas e episódios de série espacial com guia de maratona!",
        mascotName = "Nova",
        mascotGreetingPt = "Sinal estabilizado, comandante. Pronto para dar play no próximo episódio?",
        mascotCheerPt = "Episódio concluído! Transmissão em inglês com 100% de clareza.",
        homeTabLabelPt = "Série",
        notebookLabelPt = "Diário",
        unitPrefixPt = "TEMPORADA",
        challengeLabelPt = "EPISÓDIO ESPECIAL",
        categoryUnitNamesPt = mapOf(
            ScenarioCategory.TRAVEL to "Nebulosa Atlas",
            ScenarioCategory.WORK to "Estação Nexus",
            ScenarioCategory.DAILY to "Colônia Sol",
            ScenarioCategory.SOCIAL to "Lua Estelar"
        ),
        levelTitlesPt = listOf(
            "Cadete Estelar",
            "Piloto de Órbita",
            "Navegador Sônico",
            "Viajante Cósmico",
            "Oficial da Frota",
            "Capitão Interestelar",
            "Almirante Solar",
            "Comandante Galáctico"
        )
    );

    companion object {
        fun fromNameOrDefault(name: String): AppUniverse =
            entries.firstOrNull { it.name == name } ?: HEROES
    }
}

enum class BadgeId(
    val titlePt: String,
    val descriptionPt: String
) {
    FIRST_CONVERSATION("Primeira Voz", "Complete sua 1ª conversa em inglês"),
    STREAK_3("Em Ritmo", "Mantenha 3 dias seguidos de ofensiva"),
    STREAK_7("Imparável", "Alcance 7 dias seguidos de ofensiva"),
    TRAVEL_EXPLORER("Viajante Global", "Conclua 2 cenários de Viagens"),
    CAREER_READY("Pronto p/ Vaga", "Conclua 2 cenários de Trabalho"),
    PHRASE_COLLECTOR("Colecionador", "Salve 5 frases no seu caderno")
}

enum class MainTab {
    HOME, SCENARIOS, NOTEBOOK, PROFILE
}

enum class InputMode {
    VOICE, TEXT
}

enum class ConversationMode(
    val labelPt: String,
    val shortLabelPt: String,
    val supportRank: Int
) {
    GUIDED(
        labelPt = "Modo Guiado",
        shortLabelPt = "Guiado",
        supportRank = 2
    ),
    ASSISTED(
        labelPt = "Modo Assistido",
        shortLabelPt = "Assistido",
        supportRank = 1
    ),
    FREE(
        labelPt = "Modo Livre",
        shortLabelPt = "Livre",
        supportRank = 0
    );

    fun canSwitchTo(target: ConversationMode): Boolean = target != this

    companion object {
        fun defaultFor(level: CefrLevel): ConversationMode = when (level) {
            CefrLevel.A1_A2 -> GUIDED
            CefrLevel.B1_B2 -> ASSISTED
            CefrLevel.C1 -> FREE
        }

        fun fromNameOrNull(name: String?): ConversationMode? =
            entries.firstOrNull { it.name == name }
    }
}

data class WarmupPhrase(
    val english: String,
    val portuguese: String
)

data class SuggestedReply(
    val english: String,
    val portuguese: String
)

data class ScriptedTurn(
    val replyEn: String,
    val replyPt: String,
    val missionKeywords: List<String>,
    val suggestions: List<SuggestedReply>
)

data class Scenario(
    val id: String,
    val titlePt: String,
    val subtitlePt: String,
    val contextPt: String,
    val category: ScenarioCategory,
    val level: CefrLevel,
    val personaName: String,
    val personaRolePt: String,
    val personaInitials: String,
    val defaultAccent: VoiceAccent,
    val estimatedMinutes: Int,
    val baseXp: Int,
    val missionsPt: List<String>,
    val missionHintsKeywords: List<List<String>>,
    val warmupPhrases: List<WarmupPhrase>,
    val openingLineEn: String,
    val openingLinePt: String,
    val starterSuggestions: List<SuggestedReply>,
    val scriptedTurns: List<ScriptedTurn>,
    val wrapUpLineEn: String,
    val wrapUpLinePt: String,
    val recommendedPhrases: List<RecommendedPhrase>
)

data class MissionState(
    val index: Int,
    val titlePt: String,
    val completed: Boolean,
    val id: String = "m_$index",
    val required: Boolean = true,
    val revoked: Boolean = false
)

enum class TipSeverity {
    NATURAL, GENTLE_TIP, STYLE_TIP
}

data class TurnTip(
    val severity: TipSeverity,
    val naturalVersionEn: String,
    val explanationPt: String,
    val ruleId: String = "",
    val isStyleOnly: Boolean = false
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val textEn: String,
    val translationPt: String? = null,
    val tip: TurnTip? = null,
    val isSampleAi: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class SessionCorrection(
    val userSaid: String,
    val betterVersion: String,
    val explanationPt: String,
    val kind: String = "grammar",
    val ruleId: String = ""
)

data class RecommendedPhrase(
    val english: String,
    val portuguese: String,
    val contextPt: String
)

data class SessionEvaluation(
    val overallScore: Int,
    val fluencyScore: Int,
    val grammarScore: Int,
    val vocabularyScore: Int,
    val naturalnessScore: Int,
    val summaryPt: String,
    val encouragementPt: String,
    val corrections: List<SessionCorrection>,
    val usefulPhrases: List<RecommendedPhrase>,
    val isSampleAi: Boolean = false
) {
    val stars: Int
        get() = when {
            overallScore >= 85 -> 3
            overallScore >= 65 -> 2
            else -> 1
        }
}

data class XpBreakdown(
    val baseXp: Int,
    val missionsBonusXp: Int,
    val dailyChallengeBonusXp: Int,
    val streakBonusXp: Int
) {
    val totalXp: Int
        get() = baseXp + missionsBonusXp + dailyChallengeBonusXp + streakBonusXp
}

data class UserLevelInfo(
    val level: Int,
    val titlePt: String,
    val currentLevelXp: Int,
    val nextLevelXp: Int
) {
    val progress: Float
        get() {
            val span = (nextLevelXp - currentLevelXp).coerceAtLeast(1)
            return ((xpInCurrentLevel).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }
    var xpInCurrentLevel: Int = 0
}

data class UserProfile(
    val displayName: String = "Estudante",
    val preferredLevel: CefrLevel = CefrLevel.B1_B2,
    val dailyGoalSessions: Int = 2,
    val accent: VoiceAccent = VoiceAccent.US,
    val speechRate: Float = 1.0f,
    val autoPlayAudio: Boolean = true,
    val themePreference: ThemePreference = ThemePreference.LIGHT,
    val universe: AppUniverse = AppUniverse.HEROES,
    val hasChosenUniverse: Boolean = false,
    val xpTotal: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastPracticeDate: String = "",
    val todaySessionsCount: Int = 0,
    val todayDate: String = "",
    val totalSessionsCompleted: Int = 0,
    val unlockedBadges: Set<BadgeId> = emptySet(),
    val completedScenarioIds: Set<String> = emptySet()
)

data class SessionSummaryRecord(
    val id: Long,
    val scenarioId: String,
    val scenarioTitlePt: String,
    val category: ScenarioCategory,
    val level: CefrLevel,
    val overallScore: Int,
    val fluencyScore: Int,
    val grammarScore: Int,
    val vocabularyScore: Int,
    val naturalnessScore: Int,
    val xpEarned: Int,
    val missionsCompletedCount: Int,
    val totalMissions: Int,
    val turnCount: Int,
    val summaryPt: String,
    val encouragementPt: String,
    val corrections: List<SessionCorrection>,
    val usefulPhrases: List<RecommendedPhrase>,
    val completedMissionTitles: List<String>,
    val isSampleAi: Boolean,
    val createdAtMs: Long,
    val sessionUuid: String = "",
    val engineVersion: String = "",
    val scenarioVersion: Int = 1,
    val autonomyPercent: Int? = null,
    val comprehensionPercent: Int? = null,
    val practicedVocabulary: List<String> = emptyList(),
    val isIncomplete: Boolean = false,
    val isLegacySimulated: Boolean = false
) {
    val grammarIssueCount: Int
        get() = corrections.count { it.kind != "style" }

    val styleTipCount: Int
        get() = corrections.count { it.kind == "style" }

    val isDeterministicRecord: Boolean
        get() = engineVersion.isNotBlank() && !isLegacySimulated && !isSampleAi

    val stars: Int
        get() = when {
            overallScore >= 85 -> 3
            overallScore >= 65 -> 2
            else -> 1
        }
}

data class SavedPhrase(
    val id: Long,
    val englishText: String,
    val portugueseText: String,
    val notePt: String,
    val category: ScenarioCategory,
    val sourceScenarioTitlePt: String,
    val mastered: Boolean,
    val practiceCount: Int,
    val createdAtMs: Long
)
