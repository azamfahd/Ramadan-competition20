package com.example.di

import com.example.domain.usecase.axis.AddAxisUseCase
import com.example.domain.usecase.axis.GetAxesUseCase
import com.example.domain.usecase.backup.BackupDatabaseUseCase
import com.example.domain.usecase.backup.RestoreDatabaseUseCase
import com.example.domain.usecase.contestant.AddContestantUseCase
import com.example.domain.usecase.contestant.DeleteContestantUseCase
import com.example.domain.usecase.contestant.GetContestantUseCase
import com.example.domain.usecase.contestant.GetContestantsUseCase
import com.example.domain.usecase.contestant.SetLeaderUseCase
import com.example.domain.usecase.contestant.UpdateContestantUseCase
import com.example.domain.usecase.export.ExportReportUseCase
import com.example.domain.usecase.leaderboard.GetDayReportUseCase
import com.example.domain.usecase.leaderboard.GetRankedLeaderboardUseCase
import com.example.domain.usecase.question.AddQuestionUseCase
import com.example.domain.usecase.question.DeleteQuestionUseCase
import com.example.domain.usecase.question.GetQuestionUseCase
import com.example.domain.usecase.question.GetQuestionsUseCase
import com.example.domain.usecase.question.ImportQuestionsUseCase
import com.example.domain.usecase.question.UpdateQuestionUseCase
import com.example.domain.usecase.score.GetContestantTotalUseCase
import com.example.domain.usecase.score.GetLeaderboardUseCase
import com.example.domain.usecase.score.GetTeamTotalUseCase
import com.example.domain.usecase.session.FinishDayUseCase
import com.example.domain.usecase.session.GetAnswersForDayUseCase
import com.example.domain.usecase.session.GetDayUseCase
import com.example.domain.usecase.session.GetDaysUseCase
import com.example.domain.usecase.session.GetSectionsUseCase
import com.example.domain.usecase.session.ReorderSectionsUseCase
import com.example.domain.usecase.session.ResetSectionsToDefaultUseCase
import com.example.domain.usecase.session.StartDayUseCase
import com.example.domain.usecase.session.SubmitAnswerUseCase
import com.example.domain.usecase.session.SubmitSection3AnswerUseCase
import com.example.domain.usecase.session.SubmitSection4AnswerUseCase
import com.example.domain.usecase.session.SubmitSection4RoundUseCase
import com.example.domain.usecase.session.SubmitSection5BatchUseCase
import com.example.domain.usecase.session.SubmitSection6CustomResultUseCase
import com.example.domain.usecase.session.SubmitSection6ResultUseCase
import com.example.domain.usecase.session.SubmitSection7ResultUseCase
import com.example.domain.usecase.session.SubmitSection8QuranResultUseCase
import com.example.domain.usecase.session.SubmitSection8TransferUseCase
import com.example.domain.usecase.session.SubmitSection9ResultUseCase
import com.example.domain.usecase.session.SubmitSessionAnswerUseCase
import com.example.domain.usecase.session.UndoLastActionUseCase
import com.example.domain.usecase.session.UndoLastAnswerUseCase
import com.example.domain.usecase.session.UpdateCurrentSectionUseCase
import com.example.domain.usecase.session.UpdateSectionUseCase
import com.example.domain.usecase.session.UpdateSessionAxisUseCase
import com.example.domain.usecase.settings.GetSettingsUseCase
import com.example.domain.usecase.settings.ResetSessionDataUseCase
import com.example.domain.usecase.settings.UpdateSettingsUseCase
import com.example.domain.usecase.team.GetTeamUseCase
import com.example.domain.usecase.team.GetTeamsUseCase
import com.example.domain.usecase.team.UpdateTeamUseCase

class UseCaseModule(repos: RepositoryModule) {
    val getTeams = GetTeamsUseCase(repos.teamRepository)
    val getTeam = GetTeamUseCase(repos.teamRepository)
    val updateTeam = UpdateTeamUseCase(repos.teamRepository)

    val getContestants = GetContestantsUseCase(repos.contestantRepository)
    val getContestant = GetContestantUseCase(repos.contestantRepository)
    val addContestant = AddContestantUseCase(repos.contestantRepository)
    val updateContestant = UpdateContestantUseCase(repos.contestantRepository)
    val deleteContestant = DeleteContestantUseCase(repos.contestantRepository)
    val setLeader = SetLeaderUseCase(repos.contestantRepository)

    val getQuestions = GetQuestionsUseCase(repos.questionRepository)
    val getQuestion = GetQuestionUseCase(repos.questionRepository)
    val addQuestion = AddQuestionUseCase(repos.questionRepository)
    val updateQuestion = UpdateQuestionUseCase(repos.questionRepository)
    val deleteQuestion = DeleteQuestionUseCase(repos.questionRepository)
    val importQuestions = ImportQuestionsUseCase(repos.questionRepository)

    val getAxes = GetAxesUseCase(repos.axisRepository)
    val addAxis = AddAxisUseCase(repos.axisRepository)

    val getDays = GetDaysUseCase(repos.dayRepository)
    val getDay = GetDayUseCase(repos.dayRepository)
    val getSections = GetSectionsUseCase(repos.dayRepository)
    val updateSection = UpdateSectionUseCase(repos.dayRepository)
    val reorderSections = ReorderSectionsUseCase(repos.dayRepository)
    val resetSectionsToDefault = ResetSectionsToDefaultUseCase(repos.dayRepository)
    val startDay = StartDayUseCase(repos.dayRepository)
    val finishDay = FinishDayUseCase(repos.dayRepository)
    val updateCurrentSection = UpdateCurrentSectionUseCase(repos.dayRepository)
    val updateSessionAxis = UpdateSessionAxisUseCase(repos.dayRepository)
    val submitAnswer = SubmitAnswerUseCase(repos.scoreEngine)
    val submitSessionAnswer = SubmitSessionAnswerUseCase(repos.sessionRepository)
    val submitSection3 = SubmitSection3AnswerUseCase(repos.sessionRepository)
    val submitSection4 = SubmitSection4AnswerUseCase(repos.sessionRepository)
    val submitSection4Round = SubmitSection4RoundUseCase(repos.sessionRepository)
    val submitSection5 = SubmitSection5BatchUseCase(repos.sessionRepository)
    val submitSection6 = SubmitSection6ResultUseCase(repos.sessionRepository)
    val submitSection6Custom = SubmitSection6CustomResultUseCase(repos.sessionRepository)
    val submitSection7 = SubmitSection7ResultUseCase(repos.sessionRepository)
    val submitSection8Quran = SubmitSection8QuranResultUseCase(repos.sessionRepository)
    val submitSection8Transfer = SubmitSection8TransferUseCase(repos.sessionRepository)
    val submitSection9 = SubmitSection9ResultUseCase(repos.sessionRepository)
    val undoLastAnswer = UndoLastAnswerUseCase(repos.sessionRepository)
    val undoLastAction = UndoLastActionUseCase(repos.scoreRepository, repos.scoreEngine)
    val getAnswersForDay = GetAnswersForDayUseCase(repos.sessionRepository)

    val getTeamTotal = GetTeamTotalUseCase(repos.scoreRepository)
    val getContestantTotal = GetContestantTotalUseCase(repos.scoreRepository)
    val getLeaderboard = GetLeaderboardUseCase(repos.teamRepository, repos.contestantRepository)
    val getRankedLeaderboard = GetRankedLeaderboardUseCase(repos.leaderboardRepository)
    val getDayReport = GetDayReportUseCase(repos.leaderboardRepository)

    val exportReport by lazy { ExportReportUseCase(repos.exportRepository) }
    val backupDatabase by lazy { BackupDatabaseUseCase(repos.backupRepository) }
    val restoreDatabase by lazy { RestoreDatabaseUseCase(repos.backupRepository) }

    val getSettings = GetSettingsUseCase(repos.settingsRepository)
    val updateSettings = UpdateSettingsUseCase(repos.settingsRepository)
    val resetSessionData = ResetSessionDataUseCase(repos.settingsRepository)
}
