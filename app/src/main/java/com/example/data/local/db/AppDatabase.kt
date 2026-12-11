package com.example.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.local.dao.AuditLogDao
import com.example.data.local.dao.AxisDao
import com.example.data.local.dao.CloudBackupDao
import com.example.data.local.dao.ContestantDao
import com.example.data.local.dao.DayDao
import com.example.data.local.dao.OrderSubmissionDao
import com.example.data.local.dao.QuestionAssignmentDao
import com.example.data.local.dao.QuestionDao
import com.example.data.local.dao.ScoreTransactionDao
import com.example.data.local.dao.SectionDao
import com.example.data.local.dao.SessionAnswerDao
import com.example.data.local.dao.TeamDao
import com.example.data.local.dao.TransferDao
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.AxisEntity
import com.example.data.local.entity.ContestantEntity
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.OrderSubmissionEntity
import com.example.data.local.entity.QuestionAssignmentEntity
import com.example.data.local.entity.QuestionEntity
import com.example.data.local.entity.ScoreTransactionEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.local.entity.SessionAnswerEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.local.entity.TransferEntity

@Database(
    entities = [
        TeamEntity::class,
        ContestantEntity::class,
        DayEntity::class,
        SectionEntity::class,
        AxisEntity::class,
        QuestionEntity::class,
        SessionAnswerEntity::class,
        ScoreTransactionEntity::class,
        TransferEntity::class,
        OrderSubmissionEntity::class,
        QuestionAssignmentEntity::class,
        AuditLogEntity::class
    ],
    version = 7,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun teamDao(): TeamDao
    abstract fun contestantDao(): ContestantDao
    abstract fun dayDao(): DayDao
    abstract fun sectionDao(): SectionDao
    abstract fun axisDao(): AxisDao
    abstract fun questionDao(): QuestionDao
    abstract fun sessionAnswerDao(): SessionAnswerDao
    abstract fun scoreTransactionDao(): ScoreTransactionDao
    abstract fun transferDao(): TransferDao
    abstract fun orderSubmissionDao(): OrderSubmissionDao
    abstract fun questionAssignmentDao(): QuestionAssignmentDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun cloudBackupDao(): CloudBackupDao
}
