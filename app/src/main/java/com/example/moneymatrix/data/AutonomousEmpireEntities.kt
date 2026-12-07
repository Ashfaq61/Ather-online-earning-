package com.example.moneymatrix.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Autonomous Empire Control & Command Center Entities (v13):
 * 1. Autonomous Operation Status & Autonomy Level configuration
 * 2. Skill Registry (Self-learning & open-source libraries)
 * 3. Self-Upgrade & Release candidate audit log
 */
@Entity(tableName = "mm_v4_autonomous_state")
data class AutonomousEmpireStateEntity(
    @PrimaryKey val id: String = "singleton_autonomy_state",
    val autonomyLevel: Int = 3, // 1: ASSISTED, 2: SUPERVISED, 3: CONTROLLED_AUTONOMY, 4: CONTINUOUS_AUTONOMY
    val autonomousOperationsActive: Boolean = true,
    val earningWorkflowsActive: Boolean = true,
    val selfImprovementActive: Boolean = true,
    val emergencyStopEngaged: Boolean = false,
    val monthlySpendLimitUsd: Double = 100.0,
    val currentMonthSpendUsd: Double = 0.0,
    val activeSoftwareVersion: String = "3.5.0",
    val latestAvailableVersion: String = "3.5.0",
    val pendingUpgradeAvailable: Boolean = false,
    val lastHealthCheckStatus: String = "ALL_SYSTEMS_OPERATIONAL",
    val lastCheckTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "mm_v4_skill_registry")
data class SkillRegistryEntity(
    @PrimaryKey val id: String,
    val skillName: String,
    val description: String,
    val sourceRepository: String,
    val license: String,
    val version: String,
    val dependenciesCsv: String,
    val securityAssessment: String,
    val testResultsSummary: String,
    val compatibility: String,
    val installationStatus: String, // INSTALLED, VERIFIED, PENDING_REVIEW, BLOCKED_UNTRUSTED
    val rollbackInstructions: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mm_v4_upgrade_releases")
data class UpgradeReleaseEntity(
    @PrimaryKey val id: String,
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val apkChecksumSha256: String,
    val signedIdentityVerified: Boolean,
    val migrationSafetyVerified: Boolean,
    val stage: String, // CANDIDATE, STAGING_READY, PRODUCTION_APPROVED, ROLLED_BACK
    val releaseDate: Long = System.currentTimeMillis()
)
