package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        QuestionEntity::class,
        ExamEntity::class,
        ExamQuestionCrossRef::class,
        ClassEntity::class,
        SectionEntity::class,
        StudentEntity::class,
        ExamSessionEntity::class,
        StudentAnswerEntity::class,
        AuditLogEntity::class,
        StaffRoleEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ExamPulseDatabase : RoomDatabase() {
    abstract fun cbtDao(): CbtDao

    companion object {
        @Volatile
        private var INSTANCE: ExamPulseDatabase? = null

        fun getInstance(context: Context): ExamPulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ExamPulseDatabase::class.java,
                    "exampulse_cbt.db"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
