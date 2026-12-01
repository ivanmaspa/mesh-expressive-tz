package ru.mesh.expressive.data.model

import com.google.gson.annotations.SerializedName

// ======================== API DTOs: academic_years ========================

data class AcademicYearItemDTO(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("name") val name: String? = null,
    @SerializedName("begin_date") val beginDate: String? = null,
    @SerializedName("end_date") val endDate: String? = null,
    @SerializedName("current_year") val currentYear: Boolean? = null,
    @SerializedName("calendar_id") val calendarId: Long? = null
)

// ======================== API DTOs: /api/soft_skills/v1 ========================

data class SoftSkillsPeriodDTO(
    @SerializedName("period_id") val periodId: Long = 0L,
    @SerializedName("period_name") val periodName: String? = null,
    @SerializedName("exist_teacher_answer") val existTeacherAnswer: Boolean = false,
    @SerializedName("exist_student_answer") val existStudentAnswer: Boolean = false,
    @SerializedName("is_current") val isCurrent: Boolean = false,
    @SerializedName("begin_date") val beginDate: String? = null,
    @SerializedName("end_date") val endDate: String? = null
)

data class SoftSkillsPeriodsResponseDTO(
    @SerializedName("periods") val periods: List<SoftSkillsPeriodDTO>? = null,
    @SerializedName("student_person_id") val studentPersonId: String? = null,
    @SerializedName("academic_year_id") val academicYearId: Long? = null,
    @SerializedName("academic_year_name") val academicYearName: String? = null
)

data class SoftSkillsSubjectDTO(
    @SerializedName("subject_id") val subjectId: Long = 0L,
    @SerializedName("subject_name") val subjectName: String? = null
)

data class SoftSkillsTeacherDTO(
    @SerializedName("staff_id") val staffId: Long = 0L,
    @SerializedName("organization_id") val organizationId: Long = 0L,
    @SerializedName("subjects") val subjects: List<SoftSkillsSubjectDTO>? = null,
    @SerializedName("teacher_fio") val teacherFio: String? = null
)

data class SoftSkillsTeacherSubjectsResponseDTO(
    @SerializedName("teachers") val teachers: List<SoftSkillsTeacherDTO>? = null,
    @SerializedName("student_person_id") val studentPersonId: String? = null,
    @SerializedName("academic_year_id") val academicYearId: Long? = null,
    @SerializedName("academic_year_name") val academicYearName: String? = null
)

data class SoftSkillsResultItemDTO(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("question_id") val questionId: Long = 0L,
    @SerializedName("question") val question: String? = null,
    @SerializedName("question_number") val questionNumber: Int = 0,
    @SerializedName("answer_id") val answerId: Long = 0L,
    @SerializedName("answer") val answer: String? = null,
    @SerializedName("answer_weight") val answerWeight: Int = 0
)

data class SoftSkillsGroupResultDTO(
    @SerializedName("question_group_id") val questionGroupId: Long = 0L,
    @SerializedName("question_group_number") val questionGroupNumber: Int = 0,
    @SerializedName("question_group_name") val questionGroupName: String? = null,
    @SerializedName("questions") val questions: List<SoftSkillsResultItemDTO>? = null
)

data class SoftSkillsTeacherSurveyResponseDTO(
    @SerializedName("academic_year_id") val academicYearId: Long? = null,
    @SerializedName("academic_year_name") val academicYearName: String? = null,
    @SerializedName("period_id") val periodId: Long? = null,
    @SerializedName("period_name") val periodName: String? = null,
    @SerializedName("staff_id") val staffId: Long = 0L,
    @SerializedName("organization_id") val organizationId: Long = 0L,
    @SerializedName("survey_id") val surveyId: Long? = null,
    @SerializedName("teacher_results") val teacherResults: List<SoftSkillsGroupResultDTO>? = null
)

data class SoftSkillsStudentSurveyResponseDTO(
    @SerializedName("academic_year_id") val academicYearId: Long? = null,
    @SerializedName("academic_year_name") val academicYearName: String? = null,
    @SerializedName("period_id") val periodId: Long? = null,
    @SerializedName("period_name") val periodName: String? = null,
    @SerializedName("organization_id") val organizationId: Long = 0L,
    @SerializedName("survey_id") val surveyId: Long? = null,
    @SerializedName("student_results") val studentResults: List<SoftSkillsGroupResultDTO>? = null
)

data class SoftSkillsQuestionTemplateDTO(
    @SerializedName("question_id") val questionId: Long = 0L,
    @SerializedName("question") val question: String? = null,
    @SerializedName("question_number") val questionNumber: Int = 0
)

data class SoftSkillsQuestionGroupTemplateDTO(
    @SerializedName("question_group_id") val questionGroupId: Long = 0L,
    @SerializedName("question_group_number") val questionGroupNumber: Int = 0,
    @SerializedName("question_group_name") val questionGroupName: String? = null,
    @SerializedName("questions") val questions: List<SoftSkillsQuestionTemplateDTO>? = null
)

data class SoftSkillsAnswerOptionDTO(
    @SerializedName("answer_id") val answerId: Long = 0L,
    @SerializedName("answer") val answer: String? = null,
    @SerializedName("answer_weight") val answerWeight: Int = 0
)

data class SoftSkillsQuestionsAnswersResponseDTO(
    @SerializedName("question_groups") val questionGroups: List<SoftSkillsQuestionGroupTemplateDTO>? = null,
    @SerializedName("total_questions_count") val totalQuestionsCount: Int = 0,
    @SerializedName("answers") val answers: List<SoftSkillsAnswerOptionDTO>? = null
)

data class SoftSkillsAnswerInputDTO(
    @SerializedName("question_id") val questionId: Long,
    @SerializedName("answer_id") val answerId: Long
)

data class SoftSkillsSaveSurveyRequestDTO(
    @SerializedName("student_person_id") val studentPersonId: String,
    @SerializedName("period_id") val periodId: Long,
    @SerializedName("answers") val answers: List<SoftSkillsAnswerInputDTO>
)

data class SoftSkillsSaveSurveyResponseDTO(
    @SerializedName("survey_id") val surveyId: Long? = null,
    @SerializedName("answers") val answers: List<SoftSkillsAnswerInputDTO>? = null
)

// ======================== UI / Domain Models ========================

data class SoftSkillsAcademicYear(
    val id: Long,
    val name: String,
    val beginDate: String = "",
    val endDate: String = "",
    val isCurrent: Boolean = false,
    val calendarId: Long? = null
)

data class SoftSkillsPeriod(
    val periodId: Long,
    val periodName: String,
    val existTeacherAnswer: Boolean,
    val existStudentAnswer: Boolean,
    val isCurrent: Boolean,
    val beginDate: String,
    val endDate: String
)

data class SoftSkillsSubject(
    val subjectId: Long,
    val subjectName: String
)

data class SoftSkillsTeacherInfo(
    val staffId: Long,
    val organizationId: Long,
    val teacherFio: String,
    val subjects: List<SoftSkillsSubject>,
    val surveyId: Long? = null,
    val results: List<SoftSkillsGroupResultDTO> = emptyList(),
    val averageWeight: Double = 0.0,
    val answeredCount: Int = 0,
    val error: String? = null
) {
    val subjectsLabel: String
        get() = subjects.joinToString(", ") { it.subjectName }.ifBlank { "Предмет не указан" }
}

data class SoftSkillsTeacherAnswerEntry(
    val staffId: Long,
    val organizationId: Long,
    val surveyId: Long?,
    val teacherFio: String,
    val subjectsLabel: String,
    val answerRecordId: Long,
    val answerId: Long,
    val answerText: String,
    val answerWeight: Int
)

data class SoftSkillsQuestionComparison(
    val questionId: Long,
    val questionNumber: Int,
    val questionText: String,
    val studentRecordId: Long? = null,
    val studentAnswerId: Long? = null,
    val studentAnswerText: String? = null,
    val studentWeight: Int? = null,
    val teacherEntries: List<SoftSkillsTeacherAnswerEntry> = emptyList()
) {
    fun teacherWeightFor(selectedStaffId: Long?): Int? {
        return if (selectedStaffId != null) {
            teacherEntries.firstOrNull { it.staffId == selectedStaffId }?.answerWeight
        } else {
            val weights = teacherEntries.map { it.answerWeight }
            if (weights.isEmpty()) null else Math.round(weights.average()).toInt()
        }
    }

    fun teacherAnswerTextFor(selectedStaffId: Long?): String? {
        return if (selectedStaffId != null) {
            teacherEntries.firstOrNull { it.staffId == selectedStaffId }?.answerText
        } else {
            if (teacherEntries.isEmpty()) null
            else if (teacherEntries.size == 1) teacherEntries.first().answerText
            else {
                val avg = teacherEntries.map { it.answerWeight }.average()
                "Среднее по ${teacherEntries.size} учит. (${Math.round(avg)}%)"
            }
        }
    }
}

data class SoftSkillsGroupComparison(
    val groupId: Long,
    val groupNumber: Int,
    val groupName: String,
    val questions: List<SoftSkillsQuestionComparison>
) {
    fun averageStudentWeight(): Double? {
        val vals = questions.mapNotNull { it.studentWeight }
        return if (vals.isEmpty()) null else vals.average()
    }

    fun averageTeacherWeight(selectedStaffId: Long?): Double? {
        val vals = questions.mapNotNull { it.teacherWeightFor(selectedStaffId) }
        return if (vals.isEmpty()) null else vals.average()
    }
}

data class SoftSkillsUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val actionMessage: String? = null,
    val studentPersonId: String = "",
    val organizationId: Long = 0L,
    val parallel: Int? = null,
    val academicYears: List<SoftSkillsAcademicYear> = emptyList(),
    val selectedAcademicYearId: Long? = null,
    val academicYearName: String = "",
    val periods: List<SoftSkillsPeriod> = emptyList(),
    val selectedPeriodId: Long? = null,
    val teachers: List<SoftSkillsTeacherInfo> = emptyList(),
    val selectedStaffId: Long? = null, // null = Сводка по всем учителям
    val studentSurveyId: Long? = null,
    val studentSurveyOrgId: Long? = null,
    val groups: List<SoftSkillsGroupComparison> = emptyList(),
    val questionTemplateGroups: List<SoftSkillsQuestionGroupTemplateDTO> = emptyList(),
    val answerOptions: List<SoftSkillsAnswerOptionDTO> = emptyList(),
    val totalQuestionsCount: Int = 0
) {
    val selectedPeriod: SoftSkillsPeriod?
        get() = periods.firstOrNull { it.periodId == selectedPeriodId }

    val selectedTeacher: SoftSkillsTeacherInfo?
        get() = selectedStaffId?.let { id -> teachers.firstOrNull { it.staffId == id } }

    val overallTeacherAverage: Double?
        get() {
            val weights = groups.flatMap { it.questions }.mapNotNull { it.teacherWeightFor(selectedStaffId) }
            return if (weights.isEmpty()) null else weights.average()
        }

    val overallStudentAverage: Double?
        get() {
            val weights = groups.flatMap { it.questions }.mapNotNull { it.studentWeight }
            return if (weights.isEmpty()) null else weights.average()
        }
}
