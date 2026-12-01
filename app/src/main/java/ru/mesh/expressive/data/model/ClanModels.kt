package ru.mesh.expressive.data.model

/**
 * Статистика участника клана по одному предмету (только агрегированные показатели, без списка оценок).
 */
data class SubjectClanStats(
    val subject: String,
    val simpleAvg: Double,
    val weightedAvg: Double,
    val marksCount: Int
)

/**
 * Участник клана (используется псевдоним, никаких ФИО/логинов/школ/конкретных оценок).
 */
data class ClanMember(
    val memberId: String,
    val alias: String,
    val publicKeyHex: String,
    val isOwner: Boolean = false,
    val shareMetricsConsent: Boolean = true,
    val simpleAvg: Double = 0.0,
    val weightedAvg: Double = 0.0,
    val marksCount: Int = 0,
    val subjectStats: Map<String, SubjectClanStats> = emptyMap(),
    val lastUpdatedAt: Long = 0L,
    val isVerified: Boolean = true,
    val isStale: Boolean = false,
    val anomalyFlagged: Boolean = false
)

/**
 * Клан города (максимум 5 участников, 1 клан на пользователя).
 */
data class ClanInfo(
    val clanId: String,
    val name: String,
    val city: String,
    val sharedSecretBase64: String,
    val publicKeyHex: String,
    val ownerMemberId: String,
    val myMemberId: String,
    val myAlias: String,
    val members: List<ClanMember> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val lastSyncAt: Long = 0L
) {
    companion object {
        const val MAX_MEMBERS = 5
    }
}

/**
 * Запись в таблице рейтинга кланов (раздельные показатели среднего балла и количества оценок).
 */
data class ClanLeaderboardEntry(
    val clanId: String,
    val name: String,
    val city: String,
    val memberCount: Int,
    val simpleAvg: Double,
    val weightedAvg: Double,
    val marksCount: Int,
    val subjectStats: Map<String, SubjectClanStats> = emptyMap(),
    val isVerified: Boolean = true,
    val isStale: Boolean = false,
    val lastUpdatedAt: Long = System.currentTimeMillis(),
    val isMyClan: Boolean = false
) {
    fun getAvgForSubject(subject: String?, weighted: Boolean): Double {
        if (subject.isNullOrBlank() || subject == "Все предметы") {
            return if (weighted) weightedAvg else simpleAvg
        }
        val st = subjectStats.entries.firstOrNull { it.key.equals(subject, ignoreCase = true) }?.value
            ?: return 0.0
        return if (weighted) st.weightedAvg else st.simpleAvg
    }

    fun getMarksCountForSubject(subject: String?): Int {
        if (subject.isNullOrBlank() || subject == "Все предметы") return marksCount
        return subjectStats.entries.firstOrNull { it.key.equals(subject, ignoreCase = true) }?.value?.marksCount ?: 0
    }
}

/**
 * Дельта-пакет для Gossip/Relay синхронизации (E2EE).
 */
data class ClanDeltaPacket(
    val packetId: String,
    val clanId: String,
    val senderMemberId: String,
    val senderAlias: String,
    val action: String, // "JOIN", "METRICS", "KICK", "LEAVE"
    val targetMemberId: String? = null,
    val simpleAvg: Double = 0.0,
    val weightedAvg: Double = 0.0,
    val marksCount: Int = 0,
    val subjectStats: Map<String, SubjectClanStats> = emptyMap(),
    val apiDigestHash: String = "",
    val dailySubjectDeltas: Map<String, Int> = emptyMap(),
    val timestamp: Long = System.currentTimeMillis(),
    val signatureHex: String = ""
)

/**
 * Локальный обновляемый справочник предметов по учебным планам Минпросвещения РФ
 * + реальные предметы из расписания школы.
 */
object SubjectCurriculumCatalog {

    private val elementarySubjects = listOf(
        "Русский язык",
        "Литературное чтение",
        "Математика",
        "Окружающий мир",
        "Иностранный язык",
        "Изобразительное искусство",
        "Музыка",
        "Технология",
        "Физическая культура"
    )

    private val middleSchoolSubjects = mapOf(
        5 to listOf("Русский язык", "Литература", "Математика", "История", "Биология", "География", "Иностранный язык", "Изобразительное искусство", "Музыка", "Технология", "Физическая культура"),
        6 to listOf("Русский язык", "Литература", "Математика", "История", "Обществознание", "Биология", "География", "Иностранный язык", "Информатика", "Изобразительное искусство", "Музыка", "Технология", "Физическая культура"),
        7 to listOf("Русский язык", "Литература", "Алгебра", "Геометрия", "Вероятность и статистика", "История", "Обществознание", "Физика", "Биология", "География", "Иностранный язык", "Информатика", "Физическая культура"),
        8 to listOf("Русский язык", "Литература", "Алгебра", "Геометрия", "Вероятность и статистика", "История", "Обществознание", "Физика", "Химия", "Биология", "География", "Иностранный язык", "Информатика", "ОБЗР", "Физическая культура"),
        9 to listOf("Русский язык", "Литература", "Алгебра", "Геометрия", "Вероятность и статистика", "История", "Обществознание", "Физика", "Химия", "Биология", "География", "Иностранный язык", "Информатика", "ОБЗР", "Физическая культура")
    )

    private val highSchoolSubjects = listOf(
        "Русский язык",
        "Литература",
        "Алгебра",
        "Геометрия",
        "Вероятность и статистика",
        "История",
        "Обществознание",
        "Физика",
        "Химия",
        "Биология",
        "География",
        "Иностранный язык",
        "Информатика",
        "ОБЗР",
        "Физическая культура",
        "Индивидуальный проект"
    )

    fun extractGradeNumber(className: String): Int {
        val match = Regex("""(\d{1,2})""").find(className) ?: return 9
        return match.groupValues[1].toIntOrNull()?.coerceIn(1, 11) ?: 9
    }

    /**
     * Динамически формирует список предметов для фильтра рейтинга:
     * "Все предметы" + реальные предметы из расписания/оценок + предметы по учебному плану для данного класса.
     */
    fun buildSubjectsForStudent(
        className: String,
        scheduleSubjects: Collection<String>,
        marksSubjects: Collection<String>
    ): List<String> {
        val grade = extractGradeNumber(className)
        val curriculum = when {
            grade in 1..4 -> elementarySubjects
            grade in 5..9 -> middleSchoolSubjects[grade] ?: highSchoolSubjects
            else -> highSchoolSubjects
        }
        val combined = linkedSetOf<String>()
        combined.add("Все предметы")
        (scheduleSubjects + marksSubjects)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .sorted()
            .forEach { combined.add(it) }
        curriculum.forEach { subj ->
            if (combined.none { it.equals(subj, ignoreCase = true) }) {
                combined.add(subj)
            }
        }
        return combined.toList()
    }
}
