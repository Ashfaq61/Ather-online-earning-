package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AgentEntity::class,
        TaskEntity::class,
        PlatformEntity::class,
        DigitalProductEntity::class,
        ClientLeadEntity::class,
        FinanceEntryEntity::class,
        MemoryEntryEntity::class,
        ApprovalRequestEntity::class,
        AuditLogEntity::class,
        ApiSlotEntity::class,
        ToolRegistryEntity::class,
        BrowserHistoryEntity::class,
        ChatMessageEntity::class,
        AgentMessageEntity::class,
        TraceSpanEntity::class,
        ResearchCitationEntity::class,
        SandboxProjectEntity::class,
        BenchmarkRunEntity::class,
        BackupRecordEntity::class,
        SupportTicketEntity::class,
        CycleRunEntity::class,
        PaymentAccountEntity::class,
        EarningRecordEntity::class,
        WithdrawalRequestEntity::class,
        PaymentReceiptEntity::class,
        HealingIncidentEntity::class,
        CeoDecisionEntity::class,
        MarketOpportunityEntity::class,
        GitHubCiRunEntity::class,
        ReleaseHistoryEntity::class,
        TrustedSigningIdentityEntity::class,
        ToolVersionHistoryEntity::class,
        com.example.moneymatrix.data.MoneyMatrixDramaTaskEntity::class,
        com.example.moneymatrix.data.MoneyMatrixAdTaskEntity::class,
        com.example.moneymatrix.data.MoneyMatrixReviewOpportunityEntity::class,
        com.example.moneymatrix.data.MoneyMatrixGlobalPlatformEntity::class,
        com.example.moneymatrix.data.MoneyMatrixAccountEntity::class,
        com.example.moneymatrix.data.MoneyMatrixReportEntity::class,
        ReconciliationRecordEntity::class,
        PaymentProviderConfigEntity::class,
        FinancialAlertEntity::class,
        DoubleEntryLedgerEntity::class,
        com.example.moneymatrix.data.GlobalCategoryEntity::class,
        com.example.moneymatrix.data.DiscoveredOpportunityEntity::class,
        com.example.moneymatrix.data.PlatformVerificationProfileEntity::class,
        com.example.moneymatrix.data.ExecutionJobEntity::class,
        com.example.moneymatrix.data.AiSoftwareVentureEntity::class,
        com.example.moneymatrix.data.ContentPipelineEntity::class,
        com.example.moneymatrix.data.DailyOperationRunEntity::class,
        com.example.moneymatrix.data.PhysicalAiCollectionEntity::class,
        com.example.moneymatrix.data.SecurityBountyProgramEntity::class,
        com.example.moneymatrix.data.AgentMarketplaceListingEntity::class,
        com.example.moneymatrix.data.ComputeGpuNodeEntity::class,
        com.example.moneymatrix.data.GameTestingProjectEntity::class,
        com.example.moneymatrix.data.OpenSourceBountyEntity::class,
        com.example.moneymatrix.data.GrantAndCreditEntity::class,
        com.example.moneymatrix.data.SocialMonetizationProgramEntity::class,
        com.example.moneymatrix.data.V3AgentMarketplaceJobEntity::class,
        com.example.moneymatrix.data.V3CryptoLedgerEntity::class,
        com.example.moneymatrix.data.V3ApiProductEntity::class,
        com.example.moneymatrix.data.V3ApiCustomerKeyEntity::class,
        com.example.moneymatrix.data.V3SoftwareProductEntity::class,
        com.example.moneymatrix.data.V3AgencyProjectEntity::class,
        com.example.moneymatrix.data.V3MediaLicensingAssetEntity::class,
        com.example.moneymatrix.data.V3SupportDeskAccountEntity::class,
        com.example.moneymatrix.data.V3CrmDealEntity::class,
        com.example.moneymatrix.data.V3FinancialLegalRecordEntity::class,
        com.example.moneymatrix.data.V3OpportunityHuntEntity::class,
        com.example.moneymatrix.data.AutonomousEmpireStateEntity::class,
        com.example.moneymatrix.data.SkillRegistryEntity::class,
        com.example.moneymatrix.data.UpgradeReleaseEntity::class
    ],
    version = 13,
    exportSchema = false
)
abstract class AetherDatabase : RoomDatabase() {
    abstract fun dao(): AetherDao

    companion object {
        @Volatile
        private var INSTANCE: AetherDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS agent_messages (
                        id TEXT NOT NULL PRIMARY KEY,
                        fromAgent TEXT NOT NULL,
                        toAgent TEXT NOT NULL,
                        protocol TEXT NOT NULL,
                        messageType TEXT NOT NULL,
                        payload TEXT NOT NULL,
                        permissionChecked INTEGER NOT NULL,
                        allowed INTEGER NOT NULL,
                        supervisedByCeo INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS trace_spans (
                        id TEXT NOT NULL PRIMARY KEY,
                        traceId TEXT NOT NULL,
                        parentSpanId TEXT NOT NULL,
                        agentName TEXT NOT NULL,
                        stage TEXT NOT NULL,
                        modelUsed TEXT NOT NULL,
                        tokensIn INTEGER NOT NULL,
                        tokensOut INTEGER NOT NULL,
                        costUsd REAL NOT NULL,
                        durationMs INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        errorDetail TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS research_citations (
                        id TEXT NOT NULL PRIMARY KEY,
                        query TEXT NOT NULL,
                        sourceUrl TEXT NOT NULL,
                        title TEXT NOT NULL,
                        licenseName TEXT NOT NULL,
                        isVerifiedFact INTEGER NOT NULL,
                        evidenceNote TEXT NOT NULL,
                        outdatedDepsNote TEXT NOT NULL,
                        researchedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS sandbox_projects (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        branchName TEXT NOT NULL,
                        codeSummary TEXT NOT NULL,
                        testResult TEXT NOT NULL,
                        staticCheckResult TEXT NOT NULL,
                        vulnerabilityCheck TEXT NOT NULL,
                        status TEXT NOT NULL,
                        rollbackSnapshot TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS benchmark_runs (
                        id TEXT NOT NULL PRIMARY KEY,
                        agentId TEXT NOT NULL,
                        agentVersion TEXT NOT NULL,
                        accuracyScore REAL NOT NULL,
                        securityScore REAL NOT NULL,
                        hallucinationRate REAL NOT NULL,
                        costEfficiencyScore REAL NOT NULL,
                        passed INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS backup_records (
                        id TEXT NOT NULL PRIMARY KEY,
                        fileName TEXT NOT NULL,
                        sha256Checksum TEXT NOT NULL,
                        recordCount INTEGER NOT NULL,
                        encrypted INTEGER NOT NULL,
                        verifiedRestore INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS support_tickets (
                        id TEXT NOT NULL PRIMARY KEY,
                        customerName TEXT NOT NULL,
                        productOrProject TEXT NOT NULL,
                        subject TEXT NOT NULL,
                        status TEXT NOT NULL,
                        draftReply TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS cycle_runs (
                        id TEXT NOT NULL PRIMARY KEY,
                        stepNumber INTEGER NOT NULL,
                        stepName TEXT NOT NULL,
                        status TEXT NOT NULL,
                        evidence TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE api_slots ADD COLUMN lastSuccessAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE api_slots ADD COLUMN lastErrorDetail TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE api_slots ADD COLUMN successCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE api_slots ADD COLUMN errorCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE api_slots ADD COLUMN discoveredModelsSummary TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS payment_accounts (
                        id TEXT NOT NULL PRIMARY KEY,
                        providerType TEXT NOT NULL,
                        accountLabel TEXT NOT NULL,
                        encryptedAccountNumber TEXT NOT NULL,
                        maskedIdentifier TEXT NOT NULL,
                        bankOrProviderName TEXT NOT NULL,
                        currency TEXT NOT NULL,
                        isVerified INTEGER NOT NULL,
                        verificationNotes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS earning_records (
                        id TEXT NOT NULL PRIMARY KEY,
                        platformName TEXT NOT NULL,
                        platformAccount TEXT NOT NULL,
                        taskId TEXT NOT NULL,
                        transactionId TEXT NOT NULL,
                        grossAmount REAL NOT NULL,
                        platformFees REAL NOT NULL,
                        netAmount REAL NOT NULL,
                        currency TEXT NOT NULL,
                        exchangeRateToPkr REAL NOT NULL,
                        amountUsd REAL NOT NULL,
                        amountPkr REAL NOT NULL,
                        status TEXT NOT NULL,
                        dateReceived INTEGER,
                        paymentReference TEXT NOT NULL,
                        receiptOrEvidence TEXT NOT NULL,
                        verificationStatus TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS withdrawal_requests (
                        id TEXT NOT NULL PRIMARY KEY,
                        platformName TEXT NOT NULL,
                        receivingAccountId TEXT NOT NULL,
                        receivingAccountMasked TEXT NOT NULL,
                        receivingProvider TEXT NOT NULL,
                        grossAmountUsd REAL NOT NULL,
                        feeAmountUsd REAL NOT NULL,
                        netAmountUsd REAL NOT NULL,
                        exchangeRateToPkr REAL NOT NULL,
                        netAmountPkr REAL NOT NULL,
                        status TEXT NOT NULL,
                        requestReference TEXT NOT NULL,
                        processingTimeEst TEXT NOT NULL,
                        minRequirementUsd REAL NOT NULL,
                        receiptRef TEXT NOT NULL,
                        failureReason TEXT NOT NULL,
                        requestedAt INTEGER NOT NULL,
                        confirmedAt INTEGER,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS payment_receipts (
                        id TEXT NOT NULL PRIMARY KEY,
                        earningId TEXT,
                        withdrawalId TEXT,
                        transactionRef TEXT NOT NULL,
                        receiptType TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        fileUriOrPath TEXT NOT NULL,
                        sha256Hash TEXT NOT NULL,
                        confirmedDate INTEGER NOT NULL,
                        actualNetReceived REAL NOT NULL,
                        currency TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS healing_incidents (
                        id TEXT NOT NULL PRIMARY KEY,
                        component TEXT NOT NULL,
                        category TEXT NOT NULL,
                        severity TEXT NOT NULL,
                        errorMessage TEXT NOT NULL,
                        diagnosticDetails TEXT NOT NULL,
                        retryCount INTEGER NOT NULL,
                        maxRetries INTEGER NOT NULL,
                        backoffDelayMs INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        recoveryAction TEXT NOT NULL,
                        healthCheckVerified INTEGER NOT NULL,
                        localizedReport TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        resolvedAt INTEGER
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS decision_records (
                        id TEXT NOT NULL PRIMARY KEY,
                        cycleId TEXT NOT NULL,
                        stage TEXT NOT NULL,
                        objective TEXT NOT NULL,
                        reasoning TEXT NOT NULL,
                        epistemicTag TEXT NOT NULL,
                        assumptions TEXT NOT NULL,
                        evidence TEXT NOT NULL,
                        outcome TEXT NOT NULL,
                        lessonLearned TEXT NOT NULL,
                        confidenceScore REAL NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS market_opportunities (
                        id TEXT NOT NULL PRIMARY KEY,
                        domain TEXT NOT NULL,
                        platformName TEXT NOT NULL,
                        officialUrl TEXT NOT NULL,
                        demandSignal TEXT NOT NULL,
                        targetCustomers TEXT NOT NULL,
                        competitors TEXT NOT NULL,
                        pricingAndFees TEXT NOT NULL,
                        pakistanEligibility TEXT NOT NULL,
                        payoutRails TEXT NOT NULL,
                        requiredSkillsTools TEXT NOT NULL,
                        estimatedDevCostUsd TEXT NOT NULL,
                        risksAndScamWarnings TEXT NOT NULL,
                        evidenceUrls TEXT NOT NULL,
                        nextAction TEXT NOT NULL,
                        epistemicTag TEXT NOT NULL,
                        discoveredAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS github_ci_runs (
                        id TEXT NOT NULL PRIMARY KEY,
                        repository TEXT NOT NULL,
                        branch TEXT NOT NULL,
                        workflowName TEXT NOT NULL,
                        runId INTEGER NOT NULL,
                        commitSha TEXT NOT NULL,
                        status TEXT NOT NULL,
                        conclusion TEXT NOT NULL,
                        htmlUrl TEXT NOT NULL,
                        artifactUrl TEXT NOT NULL,
                        apkType TEXT NOT NULL,
                        verifiedSha1 TEXT NOT NULL,
                        verifiedSha256 TEXT NOT NULL,
                        errorLogSummary TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN dependsOnIdsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tasks ADD COLUMN deadlineAt INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN checkpointStep INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tasks ADD COLUMN checkpointData TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tasks ADD COLUMN retryCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tasks ADD COLUMN maxRetries INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE tasks ADD COLUMN nextRetryAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tasks ADD COLUMN resultSummary TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tasks ADD COLUMN policyTier TEXT NOT NULL DEFAULT 'A_SAFE_AUTONOMOUS'")
                db.execSQL("ALTER TABLE tasks ADD COLUMN estimatedCostUsd REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE audit_logs ADD COLUMN policyTier TEXT NOT NULL DEFAULT 'A_SAFE_AUTONOMOUS'")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tool_registry ADD COLUMN permissionsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tool_registry ADD COLUMN dependenciesCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tool_registry ADD COLUMN healthStatus TEXT NOT NULL DEFAULT 'UNVERIFIED'")
                db.execSQL("ALTER TABLE tool_registry ADD COLUMN lastCheckedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tool_registry ADD COLUMN securityReviewNote TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tool_registry ADD COLUMN prUrlOrBranch TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tool_registry ADD COLUMN ciSandboxRunId INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS release_history (
                        id TEXT NOT NULL PRIMARY KEY,
                        runId INTEGER NOT NULL,
                        versionName TEXT NOT NULL,
                        versionCode INTEGER NOT NULL,
                        releaseDateMs INTEGER NOT NULL,
                        releaseDateIso TEXT NOT NULL,
                        commitSha TEXT NOT NULL,
                        applicationId TEXT NOT NULL,
                        sha1 TEXT NOT NULL,
                        sha256 TEXT NOT NULL,
                        buildResult TEXT NOT NULL,
                        artifactLink TEXT NOT NULL,
                        fingerprintMatchesRuntime INTEGER NOT NULL,
                        sourceJson TEXT NOT NULL,
                        verifiedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS trusted_signing_identities (
                        id TEXT NOT NULL PRIMARY KEY,
                        applicationId TEXT NOT NULL,
                        sha1Normalized TEXT NOT NULL,
                        sha256Normalized TEXT NOT NULL,
                        firstVerifiedAt INTEGER NOT NULL,
                        lastVerifiedAt INTEGER NOT NULL,
                        releaseBlocked INTEGER NOT NULL,
                        pendingCandidateSha1 TEXT NOT NULL,
                        pendingCandidateSha256 TEXT NOT NULL,
                        lastStatusMessage TEXT NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS tool_version_history (
                        id TEXT NOT NULL PRIMARY KEY,
                        toolId TEXT NOT NULL,
                        toolName TEXT NOT NULL,
                        version TEXT NOT NULL,
                        permissionsCsv TEXT NOT NULL,
                        dependenciesCsv TEXT NOT NULL,
                        licenseName TEXT NOT NULL,
                        healthStatus TEXT NOT NULL,
                        securityReviewNote TEXT NOT NULL,
                        prBranch TEXT NOT NULL,
                        testsPassed INTEGER NOT NULL,
                        recordedAt INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_drama_tasks (
                        id TEXT NOT NULL PRIMARY KEY,
                        platformName TEXT NOT NULL,
                        dramaTitle TEXT NOT NULL,
                        episodeTitle TEXT NOT NULL,
                        officialWatchUrl TEXT NOT NULL,
                        durationMinutes INTEGER NOT NULL,
                        watchedSeconds INTEGER NOT NULL,
                        rewardPoints INTEGER NOT NULL,
                        rewardCurrency TEXT NOT NULL,
                        rewardAmount REAL NOT NULL,
                        status TEXT NOT NULL,
                        payoutEvidenceNote TEXT NOT NULL,
                        countryAvailabilityCsv TEXT NOT NULL,
                        timeSpentMinutes INTEGER NOT NULL,
                        isVerifiedPaying INTEGER NOT NULL,
                        scamRiskScore REAL NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_ad_tasks (
                        id TEXT NOT NULL PRIMARY KEY,
                        platformName TEXT NOT NULL,
                        officialUrl TEXT NOT NULL,
                        adFormat TEXT NOT NULL,
                        rewardAmountUsd REAL NOT NULL,
                        viewingTimeSeconds INTEGER NOT NULL,
                        earningsPerMinuteUsd REAL NOT NULL,
                        dailyLimitCount INTEGER NOT NULL,
                        dailyCompletedCount INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        platformPayingStatus TEXT NOT NULL,
                        lastCreditedAt INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_review_opportunities (
                        id TEXT NOT NULL PRIMARY KEY,
                        platformName TEXT NOT NULL,
                        officialUrl TEXT NOT NULL,
                        category TEXT NOT NULL,
                        title TEXT NOT NULL,
                        compensationUsd REAL NOT NULL,
                        estimatedMinutes INTEGER NOT NULL,
                        hourlyEquivalentUsd REAL NOT NULL,
                        eligibilityCriteria TEXT NOT NULL,
                        eligibleCountriesCsv TEXT NOT NULL,
                        submissionStatus TEXT NOT NULL,
                        reviewOutline TEXT NOT NULL,
                        disclosureIncentiveRequired INTEGER NOT NULL,
                        payoutProofVerified INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_global_platforms (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        officialWebsite TEXT NOT NULL,
                        category TEXT NOT NULL,
                        countryAvailabilityCsv TEXT NOT NULL,
                        registrationRequirements TEXT NOT NULL,
                        ageRequirements TEXT NOT NULL,
                        earningMethod TEXT NOT NULL,
                        minWithdrawalUsd REAL NOT NULL,
                        paymentMethodsCsv TEXT NOT NULL,
                        actualPayoutEvidence TEXT NOT NULL,
                        userReviewsAndComplaints TEXT NOT NULL,
                        termsAndConditionsSummary TEXT NOT NULL,
                        apiAvailability TEXT NOT NULL,
                        riskAndScamScore REAL NOT NULL,
                        legitimacyStatus TEXT NOT NULL,
                        acceptsPakistan INTEGER NOT NULL,
                        lastDiscoveredAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_accounts (
                        id TEXT NOT NULL PRIMARY KEY,
                        platformId TEXT NOT NULL,
                        platformName TEXT NOT NULL,
                        accountEmail TEXT NOT NULL,
                        maskedUsername TEXT NOT NULL,
                        credentialSecretAlias TEXT NOT NULL,
                        registrationStatus TEXT NOT NULL,
                        verificationLevel TEXT NOT NULL,
                        genuineCountry TEXT NOT NULL,
                        accountRestrictionsNote TEXT NOT NULL,
                        lastSessionActiveAt INTEGER NOT NULL,
                        requiresUserApprovalForTx INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_reports (
                        id TEXT NOT NULL PRIMARY KEY,
                        reportType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        periodStart INTEGER NOT NULL,
                        periodEnd INTEGER NOT NULL,
                        totalGrossUsd REAL NOT NULL,
                        totalNetUsd REAL NOT NULL,
                        totalPkr REAL NOT NULL,
                        hoursSpent REAL NOT NULL,
                        hourlyAverageUsd REAL NOT NULL,
                        tasksCompletedCount INTEGER NOT NULL,
                        topPerformingPlatformsCsv TEXT NOT NULL,
                        scamsDetectedCount INTEGER NOT NULL,
                        executiveSummary TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE payment_accounts ADD COLUMN isDefault INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE payment_accounts ADD COLUMN accountHolderName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE payment_accounts ADD COLUMN raastId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE payment_accounts ADD COLUMN iban TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE earning_records ADD COLUMN payerName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE earning_records ADD COLUMN earningCategory TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE earning_records ADD COLUMN responsibleAgentId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE earning_records ADD COLUMN settlementStatus TEXT NOT NULL DEFAULT 'PENDING'")
                db.execSQL("ALTER TABLE earning_records ADD COLUMN verificationDate INTEGER")
                db.execSQL("ALTER TABLE earning_records ADD COLUMN idempotencyKey TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE withdrawal_requests ADD COLUMN taxAmountUsd REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE withdrawal_requests ADD COLUMN idempotencyKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE withdrawal_requests ADD COLUMN approvedBy TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE withdrawal_requests ADD COLUMN approvalNotes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE withdrawal_requests ADD COLUMN providerTransactionId TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS reconciliation_records (
                        id TEXT NOT NULL PRIMARY KEY,
                        itemType TEXT NOT NULL,
                        referenceId TEXT NOT NULL,
                        platformOrProvider TEXT NOT NULL,
                        externalReference TEXT NOT NULL,
                        reportedAmount REAL NOT NULL,
                        actualReceivedAmount REAL NOT NULL,
                        discrepancyAmount REAL NOT NULL,
                        currency TEXT NOT NULL,
                        reconciliationStatus TEXT NOT NULL,
                        discrepancyReason TEXT NOT NULL,
                        evidenceRef TEXT NOT NULL,
                        auditedByAgent TEXT NOT NULL,
                        reconciledAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS payment_provider_configs (
                        providerKey TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        isEnabled INTEGER NOT NULL,
                        isSandboxMode INTEGER NOT NULL,
                        merchantIdOrEmail TEXT NOT NULL,
                        apiKeyOrPasswordAlias TEXT NOT NULL,
                        webhookSecretAlias TEXT NOT NULL,
                        endpointUrl TEXT NOT NULL,
                        connectionStatus TEXT NOT NULL,
                        onboardingRequirements TEXT NOT NULL,
                        lastDiagnosticsNote TEXT NOT NULL,
                        lastTestedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS financial_alerts (
                        id TEXT NOT NULL PRIMARY KEY,
                        alertType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        message TEXT NOT NULL,
                        severity TEXT NOT NULL,
                        relatedEntityId TEXT NOT NULL,
                        isRead INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS double_entry_ledger (
                        id TEXT NOT NULL PRIMARY KEY,
                        transactionRef TEXT NOT NULL,
                        debitAccount TEXT NOT NULL,
                        creditAccount TEXT NOT NULL,
                        amount REAL NOT NULL,
                        currency TEXT NOT NULL,
                        description TEXT NOT NULL,
                        sourceId TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_earning_categories (
                        id TEXT NOT NULL PRIMARY KEY,
                        groupCode TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        subcategoriesCsv TEXT NOT NULL,
                        primaryAgentRoleId TEXT NOT NULL,
                        isLegacyCanonical INTEGER NOT NULL,
                        isEnabled INTEGER NOT NULL,
                        discoveryKeywordsCsv TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_discovered_opportunities (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        platformName TEXT NOT NULL,
                        sourceUrl TEXT NOT NULL,
                        sourceChannel TEXT NOT NULL,
                        categoryGroup TEXT NOT NULL,
                        subcategory TEXT NOT NULL,
                        regionBucket TEXT NOT NULL,
                        countryCodesCsv TEXT NOT NULL,
                        acceptsPakistan INTEGER NOT NULL,
                        discoveryDate INTEGER NOT NULL,
                        verificationDate INTEGER,
                        confidenceLevel TEXT NOT NULL,
                        eligibilityEvidence TEXT NOT NULL,
                        httpProbeCode INTEGER,
                        assignedAgentRoleId TEXT NOT NULL,
                        workMode TEXT NOT NULL,
                        expectedRevenueUsd REAL NOT NULL,
                        actualRevenueUsd REAL NOT NULL,
                        platformFeePercent REAL NOT NULL,
                        operatingExpenseUsd REAL NOT NULL,
                        apiCostUsd REAL NOT NULL,
                        taxPercent REAL NOT NULL,
                        netProfitUsd REAL NOT NULL,
                        estimatedHours REAL NOT NULL,
                        paymentDelayDays INTEGER NOT NULL,
                        requiredInvestmentUsd REAL NOT NULL,
                        availableWorkVolume INTEGER NOT NULL,
                        riskLevel TEXT NOT NULL,
                        historicalSuccessRate REAL NOT NULL,
                        rankScore REAL NOT NULL,
                        hasGenuinePaymentHistory INTEGER NOT NULL,
                        requiresHumanApproval INTEGER NOT NULL,
                        isActive INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_platform_verifications (
                        platformId TEXT NOT NULL PRIMARY KEY,
                        platformName TEXT NOT NULL,
                        officialUrl TEXT NOT NULL,
                        isGenuine INTEGER NOT NULL,
                        acceptsSelectedCountry INTEGER NOT NULL,
                        registrationOpen INTEGER NOT NULL,
                        availableWork TEXT NOT NULL,
                        requiredSkills TEXT NOT NULL,
                        actualPaymentMethodsCsv TEXT NOT NULL,
                        minPayoutUsd REAL NOT NULL,
                        feesDescription TEXT NOT NULL,
                        paymentSchedule TEXT NOT NULL,
                        countryRestrictions TEXT NOT NULL,
                        requiresIdVerification INTEGER NOT NULL,
                        permitsAiAssistedWork TEXT NOT NULL,
                        permitsAutomation TEXT NOT NULL,
                        termsAndConditionsSummary TEXT NOT NULL,
                        supportedCountriesCsv TEXT NOT NULL,
                        supportedCurrenciesCsv TEXT NOT NULL,
                        pakistanPaymentRailsCsv TEXT NOT NULL,
                        globalPaymentRailsCsv TEXT NOT NULL,
                        localBankSupport INTEGER NOT NULL,
                        taxDocumentation TEXT NOT NULL,
                        confidenceLevel TEXT NOT NULL,
                        verificationNotes TEXT NOT NULL,
                        lastVerifiedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_execution_jobs (
                        id TEXT NOT NULL PRIMARY KEY,
                        opportunityId TEXT NOT NULL,
                        platformName TEXT NOT NULL,
                        categoryGroup TEXT NOT NULL,
                        jobTitle TEXT NOT NULL,
                        matchedAgentRoleId TEXT NOT NULL,
                        stage TEXT NOT NULL,
                        estimatedHours REAL NOT NULL,
                        estimatedApiCostUsd REAL NOT NULL,
                        expectedNetUsd REAL NOT NULL,
                        actualNetUsd REAL NOT NULL,
                        deliverableArtifact TEXT NOT NULL,
                        qaNotes TEXT NOT NULL,
                        requiresHumanApproval INTEGER NOT NULL,
                        approvalReason TEXT NOT NULL,
                        submissionMode TEXT NOT NULL,
                        externalReference TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_ai_software_ventures (
                        id TEXT NOT NULL PRIMARY KEY,
                        productName TEXT NOT NULL,
                        revenueModel TEXT NOT NULL,
                        marketNeedSummary TEXT NOT NULL,
                        competitorAnalysis TEXT NOT NULL,
                        architectureSpec TEXT NOT NULL,
                        buildStatus TEXT NOT NULL,
                        qaTestSummary TEXT NOT NULL,
                        documentationSummary TEXT NOT NULL,
                        promoCopySummary TEXT NOT NULL,
                        priceUsd REAL NOT NULL,
                        activeCustomersCount INTEGER NOT NULL,
                        verifiedRevenueUsd REAL NOT NULL,
                        openSupportTickets INTEGER NOT NULL,
                        requiresHumanApprovalToPublish INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_content_pipeline (
                        id TEXT NOT NULL PRIMARY KEY,
                        channelPlatform TEXT NOT NULL,
                        niche TEXT NOT NULL,
                        originalTopic TEXT NOT NULL,
                        scriptOutline TEXT NOT NULL,
                        productionStage TEXT NOT NULL,
                        voiceLicenseNote TEXT NOT NULL,
                        thumbnailSpec TEXT NOT NULL,
                        seoMetadata TEXT NOT NULL,
                        copyrightCheckStatus TEXT NOT NULL,
                        youtubePolicyStatus TEXT NOT NULL,
                        scheduledPublishAt INTEGER,
                        authorizedChannelConnected INTEGER NOT NULL,
                        verifiedRevenueUsd REAL NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_daily_operations (
                        id TEXT NOT NULL PRIMARY KEY,
                        runDateLabel TEXT NOT NULL,
                        opportunitiesDiscovered INTEGER NOT NULL,
                        platformsReverified INTEGER NOT NULL,
                        tasksDiscovered INTEGER NOT NULL,
                        activeJobsMonitored INTEGER NOT NULL,
                        rejectedWorkDetected INTEGER NOT NULL,
                        earningsReconciledCount INTEGER NOT NULL,
                        recommendedNextActions TEXT NOT NULL,
                        status TEXT NOT NULL,
                        executedAt INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE mm_discovered_opportunities ADD COLUMN requiredSkillsSummary TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE mm_discovered_opportunities ADD COLUMN paymentMethodsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE mm_discovered_opportunities ADD COLUMN minPayoutUsd REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE mm_discovered_opportunities ADD COLUMN paymentSchedule TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_physical_ai_contracts (
                        id TEXT NOT NULL PRIMARY KEY,
                        providerName TEXT NOT NULL,
                        officialUrl TEXT NOT NULL,
                        domainTrack TEXT NOT NULL,
                        taskTitle TEXT NOT NULL,
                        ratePerHourUsd REAL NOT NULL,
                        acceptedFootageHours REAL NOT NULL,
                        pendingReviewHours REAL NOT NULL,
                        qualityApprovalRate REAL NOT NULL,
                        actualSettledUsd REAL NOT NULL,
                        consentSigned INTEGER NOT NULL,
                        piiRedacted INTEGER NOT NULL,
                        countryEligiblePk INTEGER NOT NULL,
                        paymentRailsCsv TEXT NOT NULL,
                        verificationStatus TEXT NOT NULL,
                        stage TEXT NOT NULL,
                        externalRef TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_security_programs (
                        id TEXT NOT NULL PRIMARY KEY,
                        platformName TEXT NOT NULL,
                        programName TEXT NOT NULL,
                        officialProgramUrl TEXT NOT NULL,
                        programType TEXT NOT NULL,
                        authorizedScopeDomainsCsv TEXT NOT NULL,
                        outOfScopeRestrictions TEXT NOT NULL,
                        inScopeConfirmed INTEGER NOT NULL,
                        explicitAuthorizationRef TEXT NOT NULL,
                        minBountyUsd REAL NOT NULL,
                        verifiedRewardCapUsd REAL NOT NULL,
                        submissionSeverity TEXT NOT NULL,
                        reportTitle TEXT NOT NULL,
                        stage TEXT NOT NULL,
                        actualRewardUsd REAL NOT NULL,
                        paymentRailsCsv TEXT NOT NULL,
                        acceptsPakistan INTEGER NOT NULL,
                        lastVerifiedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_agent_market_listings (
                        id TEXT NOT NULL PRIMARY KEY,
                        marketplaceName TEXT NOT NULL,
                        serviceCategory TEXT NOT NULL,
                        listingTitle TEXT NOT NULL,
                        assignedAgentRoleId TEXT NOT NULL,
                        apiConnectionMode TEXT NOT NULL,
                        priceUsd REAL NOT NULL,
                        marketplaceFeePct REAL NOT NULL,
                        activeClientsCount INTEGER NOT NULL,
                        activeContractsCount INTEGER NOT NULL,
                        deliveredOrdersCount INTEGER NOT NULL,
                        actualSettledUsd REAL NOT NULL,
                        listingStatus TEXT NOT NULL,
                        requiresHumanApproval INTEGER NOT NULL,
                        lastContractRef TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_compute_gpu_nodes (
                        id TEXT NOT NULL PRIMARY KEY,
                        marketplaceName TEXT NOT NULL,
                        officialUrl TEXT NOT NULL,
                        nodeLabel TEXT NOT NULL,
                        deviceClass TEXT NOT NULL,
                        gpuModel TEXT NOT NULL,
                        vramGb INTEGER NOT NULL,
                        systemRamGb INTEGER NOT NULL,
                        storageGb INTEGER NOT NULL,
                        hasDiscreteCudaGpu INTEGER NOT NULL,
                        networkMbps INTEGER NOT NULL,
                        powerDrawWatts INTEGER NOT NULL,
                        electricityRatePerKwhUsd REAL NOT NULL,
                        grossHourlyRateUsd REAL NOT NULL,
                        platformFeePct REAL NOT NULL,
                        estimatedUptimePct REAL NOT NULL,
                        estimatedNetMonthlyUsd REAL NOT NULL,
                        countryEligible INTEGER NOT NULL,
                        recommendationVerdict TEXT NOT NULL,
                        diagnosticReason TEXT NOT NULL,
                        actualSettledUsd REAL NOT NULL,
                        rentalActive INTEGER NOT NULL,
                        lastEvaluatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_game_testing_projects (
                        id TEXT NOT NULL PRIMARY KEY,
                        platformName TEXT NOT NULL,
                        officialUrl TEXT NOT NULL,
                        projectTitle TEXT NOT NULL,
                        targetDevice TEXT NOT NULL,
                        invitationStatus TEXT NOT NULL,
                        countryEligiblePk INTEGER NOT NULL,
                        payoutPerTestUsd REAL NOT NULL,
                        estimatedDurationMinutes INTEGER NOT NULL,
                        ndaRequired INTEGER NOT NULL,
                        feedbackNotes TEXT NOT NULL,
                        paymentMethod TEXT NOT NULL,
                        actualPaidUsd REAL NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_opensource_bounties (
                        id TEXT NOT NULL PRIMARY KEY,
                        sourcePlatform TEXT NOT NULL,
                        repositoryOrOrg TEXT NOT NULL,
                        issueNumberOrRef TEXT NOT NULL,
                        issueUrl TEXT NOT NULL,
                        title TEXT NOT NULL,
                        requiredLanguage TEXT NOT NULL,
                        isIssueStillOpen INTEGER NOT NULL,
                        fundingVerified INTEGER NOT NULL,
                        rewardAmountUsd REAL NOT NULL,
                        assignedAgentRoleId TEXT NOT NULL,
                        stage TEXT NOT NULL,
                        unitTestsPassed INTEGER NOT NULL,
                        plagiarismFreeVerified INTEGER NOT NULL,
                        prUrl TEXT NOT NULL,
                        actualSettledUsd REAL NOT NULL,
                        lastVerifiedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_grants_credits (
                        id TEXT NOT NULL PRIMARY KEY,
                        providerName TEXT NOT NULL,
                        programTitle TEXT NOT NULL,
                        officialUrl TEXT NOT NULL,
                        fundingCategory TEXT NOT NULL,
                        awardValueUsd REAL NOT NULL,
                        countsAsWithdrawableCash INTEGER NOT NULL,
                        acceptsSelectedCountry INTEGER NOT NULL,
                        eligibilityCriteria TEXT NOT NULL,
                        applicationStatus TEXT NOT NULL,
                        deadlineIso TEXT NOT NULL,
                        actualCashReceivedUsd REAL NOT NULL,
                        lastVerifiedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_social_monetization (
                        id TEXT NOT NULL PRIMARY KEY,
                        platformName TEXT NOT NULL,
                        officialDocsUrl TEXT NOT NULL,
                        monitoredCountryCode TEXT NOT NULL,
                        officiallyEligibleInCountry INTEGER NOT NULL,
                        eligibilitySummary TEXT NOT NULL,
                        requiredFollowersOrSubs INTEGER NOT NULL,
                        requiredWatchOrViews INTEGER NOT NULL,
                        currentAccountFollowers INTEGER NOT NULL,
                        currentAccountWatchOrViews INTEGER NOT NULL,
                        twoFactorEnabled INTEGER NOT NULL,
                        policyStrikesCount INTEGER NOT NULL,
                        accountComplianceStatus TEXT NOT NULL,
                        payoutRailForCountry TEXT NOT NULL,
                        verifiedPayoutUsd REAL NOT NULL,
                        lastVerifiedAt INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v3_agent_marketplace_jobs (
                        id TEXT NOT NULL PRIMARY KEY,
                        marketplaceName TEXT NOT NULL,
                        officialUrl TEXT NOT NULL,
                        jobTitle TEXT NOT NULL,
                        category TEXT NOT NULL,
                        assignedAgentRoleId TEXT NOT NULL,
                        settlementAsset TEXT NOT NULL,
                        isCryptoSettlement INTEGER NOT NULL,
                        separateCryptoWalletRef TEXT NOT NULL,
                        budgetAmount REAL NOT NULL,
                        estimatedFeeUsd REAL NOT NULL,
                        riskControlStatus TEXT NOT NULL,
                        deliverableStatus TEXT NOT NULL,
                        convertedPkrSettled REAL NOT NULL,
                        countsAsSettledPkrIncome INTEGER NOT NULL,
                        verificationStatus TEXT NOT NULL,
                        requiresHumanApproval INTEGER NOT NULL,
                        externalRef TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v3_crypto_ledger (
                        id TEXT NOT NULL PRIMARY KEY,
                        walletLabel TEXT NOT NULL,
                        networkChain TEXT NOT NULL,
                        assetSymbol TEXT NOT NULL,
                        marketplaceJobId TEXT NOT NULL,
                        txHash TEXT NOT NULL,
                        tokenAmount REAL NOT NULL,
                        estimatedUsdAtReceipt REAL NOT NULL,
                        riskFlag TEXT NOT NULL,
                        convertedFiatUsd REAL NOT NULL,
                        convertedSettledPkr REAL NOT NULL,
                        countsAsSettledCashIncome INTEGER NOT NULL,
                        bankSettlementRef TEXT NOT NULL,
                        recordedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v3_api_products (
                        id TEXT NOT NULL PRIMARY KEY,
                        apiName TEXT NOT NULL,
                        capabilityType TEXT NOT NULL,
                        endpointSlug TEXT NOT NULL,
                        pricingTierName TEXT NOT NULL,
                        monthlySubscriptionUsd REAL NOT NULL,
                        perCallCostUsd REAL NOT NULL,
                        rateLimitPerMinute INTEGER NOT NULL,
                        monthlyQuotaCalls INTEGER NOT NULL,
                        callsMeteredThisCycle INTEGER NOT NULL,
                        activeSubscribersCount INTEGER NOT NULL,
                        issuedKeysCount INTEGER NOT NULL,
                        billedRevenueUsd REAL NOT NULL,
                        apiStatus TEXT NOT NULL,
                        requiresHumanApproval INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v3_api_customer_keys (
                        id TEXT NOT NULL PRIMARY KEY,
                        apiProductId TEXT NOT NULL,
                        customerName TEXT NOT NULL,
                        keyPreviewMasked TEXT NOT NULL,
                        subscriptionPlan TEXT NOT NULL,
                        rateLimitRpm INTEGER NOT NULL,
                        callsUsed INTEGER NOT NULL,
                        invoiceAmountUsd REAL NOT NULL,
                        invoiceStatus TEXT NOT NULL,
                        isRevoked INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v3_software_products (
                        id TEXT NOT NULL PRIMARY KEY,
                        productName TEXT NOT NULL,
                        productFormFactor TEXT NOT NULL,
                        versionSemver TEXT NOT NULL,
                        licenseModel TEXT NOT NULL,
                        automatedTestsPassed INTEGER NOT NULL,
                        testsPassSummary TEXT NOT NULL,
                        documentationReady INTEGER NOT NULL,
                        licensingKeyPolicy TEXT NOT NULL,
                        supportTicketsOpen INTEGER NOT NULL,
                        activeLicensesCount INTEGER NOT NULL,
                        verifiedSalesUsd REAL NOT NULL,
                        releaseStage TEXT NOT NULL,
                        assignedAgentRoleId TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v3_agency_projects (
                        id TEXT NOT NULL PRIMARY KEY,
                        clientName TEXT NOT NULL,
                        marketRegion TEXT NOT NULL,
                        serviceOffering TEXT NOT NULL,
                        quotationNumber TEXT NOT NULL,
                        quotedAmountUsd REAL NOT NULL,
                        contractSigned INTEGER NOT NULL,
                        requiresHumanApproval INTEGER NOT NULL,
                        maintenancePlanMonthlyUsd REAL NOT NULL,
                        recurringActive INTEGER NOT NULL,
                        projectStage TEXT NOT NULL,
                        invoicedUsd REAL NOT NULL,
                        collectedUsd REAL NOT NULL,
                        assignedAgentRoleId TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v3_media_licensing (
                        id TEXT NOT NULL PRIMARY KEY,
                        assetTitle TEXT NOT NULL,
                        mediaType TEXT NOT NULL,
                        creatorOriginNote TEXT NOT NULL,
                        licenseTerms TEXT NOT NULL,
                        provenanceRecordHash TEXT NOT NULL,
                        copyrightClearVerified INTEGER NOT NULL,
                        containsNoUnauthorizedPii INTEGER NOT NULL,
                        consentSigned INTEGER NOT NULL,
                        pricePerLicenseUsd REAL NOT NULL,
                        licensesSoldCount INTEGER NOT NULL,
                        verifiedLicensingRevenueUsd REAL NOT NULL,
                        catalogStatus TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v3_support_desks (
                        id TEXT NOT NULL PRIMARY KEY,
                        clientBusinessName TEXT NOT NULL,
                        supportedLanguagesCsv TEXT NOT NULL,
                        channelsCsv TEXT NOT NULL,
                        monthlyRetainerUsd REAL NOT NULL,
                        openTicketsCount INTEGER NOT NULL,
                        resolvedTicketsCount INTEGER NOT NULL,
                        csatScore REAL NOT NULL,
                        privacyConsentVerified INTEGER NOT NULL,
                        piiAccessScopedOnly INTEGER NOT NULL,
                        serviceStatus TEXT NOT NULL,
                        settledRetainerUsd REAL NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v3_crm_deals (
                        id TEXT NOT NULL PRIMARY KEY,
                        clientName TEXT NOT NULL,
                        contactChannel TEXT NOT NULL,
                        dealTitle TEXT NOT NULL,
                        pipelineStage TEXT NOT NULL,
                        quotationUsd REAL NOT NULL,
                        invoiceNumber TEXT NOT NULL,
                        contractApprovedByHuman INTEGER NOT NULL,
                        bindingAgreementGate INTEGER NOT NULL,
                        followUpDueAt INTEGER NOT NULL,
                        subscriptionRecurring INTEGER NOT NULL,
                        refundOrDisputeAmountUsd REAL NOT NULL,
                        notes TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v3_financial_legal (
                        id TEXT NOT NULL PRIMARY KEY,
                        recordCategory TEXT NOT NULL,
                        countryCode TEXT NOT NULL,
                        title TEXT NOT NULL,
                        referenceNumber TEXT NOT NULL,
                        sourceAssetType TEXT NOT NULL,
                        originalCurrency TEXT NOT NULL,
                        originalAmount REAL NOT NULL,
                        settledPkrAmount REAL NOT NULL,
                        countsAsSettledPkrIncome INTEGER NOT NULL,
                        taxRatePct REAL NOT NULL,
                        taxDueUsd REAL NOT NULL,
                        complianceDueAt INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v3_opportunity_hunts (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        opportunityType TEXT NOT NULL,
                        platformOrSource TEXT NOT NULL,
                        sourceUrl TEXT NOT NULL,
                        hunterChannel TEXT NOT NULL,
                        countryEligibility TEXT NOT NULL,
                        paymentEvidence TEXT NOT NULL,
                        integrationStatus TEXT NOT NULL,
                        verifiedAuthentic INTEGER NOT NULL,
                        estimatedMarginUsd REAL NOT NULL,
                        assignedAgentRoleId TEXT NOT NULL,
                        discoveredAt INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v4_autonomous_state (
                        id TEXT NOT NULL PRIMARY KEY,
                        autonomyLevel INTEGER NOT NULL,
                        autonomousOperationsActive INTEGER NOT NULL,
                        earningWorkflowsActive INTEGER NOT NULL,
                        selfImprovementActive INTEGER NOT NULL,
                        emergencyStopEngaged INTEGER NOT NULL,
                        monthlySpendLimitUsd REAL NOT NULL,
                        currentMonthSpendUsd REAL NOT NULL,
                        activeSoftwareVersion TEXT NOT NULL,
                        latestAvailableVersion TEXT NOT NULL,
                        pendingUpgradeAvailable INTEGER NOT NULL,
                        lastHealthCheckStatus TEXT NOT NULL,
                        lastCheckTimestamp INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v4_skill_registry (
                        id TEXT NOT NULL PRIMARY KEY,
                        skillName TEXT NOT NULL,
                        description TEXT NOT NULL,
                        sourceRepository TEXT NOT NULL,
                        license TEXT NOT NULL,
                        version TEXT NOT NULL,
                        dependenciesCsv TEXT NOT NULL,
                        securityAssessment TEXT NOT NULL,
                        testResultsSummary TEXT NOT NULL,
                        compatibility TEXT NOT NULL,
                        installationStatus TEXT NOT NULL,
                        rollbackInstructions TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS mm_v4_upgrade_releases (
                        id TEXT NOT NULL PRIMARY KEY,
                        versionName TEXT NOT NULL,
                        versionCode INTEGER NOT NULL,
                        releaseNotes TEXT NOT NULL,
                        apkChecksumSha256 TEXT NOT NULL,
                        signedIdentityVerified INTEGER NOT NULL,
                        migrationSafetyVerified INTEGER NOT NULL,
                        stage TEXT NOT NULL,
                        releaseDate INTEGER NOT NULL
                    )"""
                )
            }
        }

        fun getInstance(context: Context): AetherDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AetherDatabase::class.java,
                    "aether_ai_empire.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun resetInstanceForTests() {
            synchronized(this) {
                runCatching { INSTANCE?.close() }
                INSTANCE = null
            }
        }
    }
}
