package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AetherDao {
    // Agents
    @Query("SELECT * FROM agents ORDER BY isCustomCreated ASC, department ASC")
    fun observeAgents(): Flow<List<AgentEntity>>

    @Query("SELECT * FROM agents")
    suspend fun getAgentsOnce(): List<AgentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgent(agent: AgentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgents(agents: List<AgentEntity>)

    // Tasks
    @Query("SELECT * FROM tasks ORDER BY priority ASC, updatedAt DESC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status IN ('QUEUED', 'RUNNING', 'RECOVERING') ORDER BY priority ASC")
    suspend fun getRunnableTasksOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskByIdOnce(id: String): TaskEntity?

    @Query("SELECT * FROM tasks")
    suspend fun getAllTasksOnce(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: TaskEntity)

    @Query("UPDATE tasks SET status = 'PAUSED', updatedAt = :now WHERE status IN ('QUEUED', 'RUNNING', 'RECOVERING')")
    suspend fun pauseActiveTasks(now: Long = System.currentTimeMillis()): Int

    @Query("UPDATE tasks SET status = 'RECOVERING', updatedAt = :now WHERE status = 'RUNNING'")
    suspend fun markInterruptedRunningTasksAsRecovering(now: Long = System.currentTimeMillis()): Int

    @Query("UPDATE tasks SET status = 'RECOVERING', updatedAt = :now WHERE status = 'PAUSED' AND requiresApproval = 0")
    suspend fun resumePausedTasks(now: Long = System.currentTimeMillis()): Int

    // Platforms
    @Query("SELECT * FROM platforms ORDER BY acceptsPakistan DESC, name ASC")
    fun observePlatforms(): Flow<List<PlatformEntity>>

    @Query("SELECT * FROM platforms")
    suspend fun getPlatformsOnce(): List<PlatformEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlatform(platform: PlatformEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlatforms(platforms: List<PlatformEntity>)

    // Digital Products
    @Query("SELECT * FROM digital_products ORDER BY createdAt DESC")
    fun observeProducts(): Flow<List<DigitalProductEntity>>

    @Query("SELECT * FROM digital_products")
    suspend fun getProductsOnce(): List<DigitalProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: DigitalProductEntity)

    // Clients & Sales
    @Query("SELECT * FROM client_leads ORDER BY updatedAt DESC")
    fun observeClientLeads(): Flow<List<ClientLeadEntity>>

    @Query("SELECT * FROM client_leads WHERE id = :id LIMIT 1")
    suspend fun getClientLeadByIdOnce(id: String): ClientLeadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClientLead(lead: ClientLeadEntity)

    @Query("SELECT * FROM client_leads WHERE stage IN ('DISCOVERED', 'PROPOSAL_DRAFTED', 'DRAFT') AND (proposalDraft IS NULL OR TRIM(proposalDraft) = '') ORDER BY updatedAt DESC LIMIT :limit")
    suspend fun getUndraftedClientLeads(limit: Int = 5): List<ClientLeadEntity>

    @Query("SELECT * FROM client_leads WHERE TRIM(proposalDraft) != '' AND stage NOT IN ('SENT', 'SUBMITTED', 'PENDING_RESPONSE')")
    suspend fun getSavedUnsentProposalLeadsOnce(): List<ClientLeadEntity>

    // Finance
    @Query("SELECT * FROM finance_entries ORDER BY createdAt DESC")
    fun observeFinanceEntries(): Flow<List<FinanceEntryEntity>>

    @Query("SELECT * FROM finance_entries")
    suspend fun getFinanceEntriesOnce(): List<FinanceEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFinanceEntry(entry: FinanceEntryEntity)

    @Query("DELETE FROM finance_entries WHERE id = :id")
    suspend fun deleteFinanceEntry(id: String)

    // Company Memory
    @Query("SELECT * FROM memory_entries ORDER BY createdAt DESC")
    fun observeMemory(): Flow<List<MemoryEntryEntity>>

    @Query("SELECT * FROM memory_entries ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecentMemoryOnce(limit: Int = 10): List<MemoryEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(entry: MemoryEntryEntity)

    // Approvals
    @Query("SELECT * FROM approval_requests ORDER BY CASE WHEN status = 'PENDING' THEN 0 ELSE 1 END, createdAt DESC")
    fun observeApprovals(): Flow<List<ApprovalRequestEntity>>

    @Query("SELECT * FROM approval_requests")
    suspend fun getApprovalsOnce(): List<ApprovalRequestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApproval(request: ApprovalRequestEntity)

    // Never replace an existing approval decision when backfilling legacy proposal drafts.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertApprovalIfMissing(request: ApprovalRequestEntity): Long

    // Append-only Audit Log: agents cannot overwrite, edit, or delete existing entries.
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
    suspend fun getAuditLogsOnce(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    // API Slots
    @Query("SELECT * FROM api_slots ORDER BY priorityOrder ASC")
    fun observeApiSlots(): Flow<List<ApiSlotEntity>>

    @Query("SELECT * FROM api_slots WHERE isEnabled = 1 ORDER BY isFreeTier DESC, priorityOrder ASC")
    suspend fun getEnabledApiSlotsOnce(): List<ApiSlotEntity>

    @Query("SELECT * FROM api_slots ORDER BY priorityOrder ASC")
    suspend fun getAllApiSlotsOnce(): List<ApiSlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApiSlot(slot: ApiSlotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApiSlots(slots: List<ApiSlotEntity>)

    @Query("DELETE FROM api_slots WHERE id = :slotId")
    suspend fun deleteApiSlot(slotId: String)

    // Tool Registry
    @Query("SELECT * FROM tool_registry ORDER BY createdAt DESC")
    fun observeTools(): Flow<List<ToolRegistryEntity>>

    @Query("SELECT * FROM tool_registry")
    suspend fun getToolsOnce(): List<ToolRegistryEntity>

    @Query("SELECT * FROM tool_registry WHERE id = :toolId LIMIT 1")
    suspend fun getToolByIdOnce(toolId: String): ToolRegistryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTool(tool: ToolRegistryEntity)

    @Query("DELETE FROM tool_registry WHERE id = :toolId")
    suspend fun deleteTool(toolId: String)

    @Query("SELECT * FROM tool_version_history ORDER BY recordedAt DESC LIMIT 100")
    fun observeToolVersionHistory(): Flow<List<ToolVersionHistoryEntity>>

    @Query("SELECT * FROM tool_version_history WHERE toolId = :toolId ORDER BY recordedAt DESC")
    suspend fun getToolVersionHistoryOnce(toolId: String): List<ToolVersionHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertToolVersionHistory(entry: ToolVersionHistoryEntity)

    // Browser History
    @Query("SELECT * FROM browser_history ORDER BY timestamp DESC LIMIT 100")
    fun observeBrowserHistory(): Flow<List<BrowserHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBrowserHistory(entry: BrowserHistoryEntity)

    // Chat
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun observeChatMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessageEntity)

    // --- PART 20 - 32 DAOs ---

    @Query("SELECT * FROM agent_messages ORDER BY timestamp DESC LIMIT 120")
    fun observeAgentMessages(): Flow<List<AgentMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAgentMessage(message: AgentMessageEntity)

    @Query("SELECT * FROM trace_spans ORDER BY timestamp DESC LIMIT 150")
    fun observeTraceSpans(): Flow<List<TraceSpanEntity>>

    @Query("SELECT * FROM trace_spans")
    suspend fun getTraceSpansOnce(): List<TraceSpanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTraceSpan(span: TraceSpanEntity)

    @Query("SELECT * FROM research_citations ORDER BY researchedAt DESC LIMIT 100")
    fun observeCitations(): Flow<List<ResearchCitationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCitation(citation: ResearchCitationEntity)

    @Query("SELECT * FROM sandbox_projects ORDER BY createdAt DESC")
    fun observeSandboxProjects(): Flow<List<SandboxProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSandboxProject(project: SandboxProjectEntity)

    @Query("SELECT * FROM benchmark_runs ORDER BY timestamp DESC LIMIT 50")
    fun observeBenchmarks(): Flow<List<BenchmarkRunEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBenchmarkRun(run: BenchmarkRunEntity)

    @Query("SELECT * FROM backup_records ORDER BY createdAt DESC LIMIT 30")
    fun observeBackups(): Flow<List<BackupRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackupRecord(record: BackupRecordEntity)

    @Query("SELECT * FROM support_tickets ORDER BY createdAt DESC")
    fun observeSupportTickets(): Flow<List<SupportTicketEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupportTicket(ticket: SupportTicketEntity)

    @Query("SELECT * FROM cycle_runs ORDER BY stepNumber ASC")
    fun observeCycleRuns(): Flow<List<CycleRunEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCycleRun(step: CycleRunEntity)

    // --- PAYMENT ACCOUNTS ---
    @Query("SELECT * FROM payment_accounts ORDER BY createdAt DESC")
    fun observePaymentAccounts(): Flow<List<PaymentAccountEntity>>

    @Query("SELECT * FROM payment_accounts")
    suspend fun getPaymentAccountsOnce(): List<PaymentAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaymentAccount(account: PaymentAccountEntity)

    @Query("UPDATE payment_accounts SET isDefault = 0")
    suspend fun clearDefaultPaymentAccounts()

    @Query("UPDATE payment_accounts SET isDefault = CASE WHEN id = :id THEN 1 ELSE 0 END, updatedAt = :updatedAt")
    suspend fun setDefaultPaymentAccount(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM payment_accounts WHERE id = :id")
    suspend fun deletePaymentAccount(id: String)

    // --- EARNING RECORDS ---
    @Query("SELECT * FROM earning_records ORDER BY createdAt DESC")
    fun observeEarningRecords(): Flow<List<EarningRecordEntity>>

    @Query("SELECT * FROM earning_records")
    suspend fun getEarningRecordsOnce(): List<EarningRecordEntity>

    @Query("SELECT * FROM earning_records WHERE transactionId = :txId LIMIT 1")
    suspend fun getEarningRecordByTransactionId(txId: String): EarningRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEarningRecord(record: EarningRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEarningRecords(records: List<EarningRecordEntity>)

    @Query("DELETE FROM earning_records WHERE id = :id")
    suspend fun deleteEarningRecord(id: String)

    // --- WITHDRAWAL REQUESTS ---
    @Query("SELECT * FROM withdrawal_requests ORDER BY requestedAt DESC")
    fun observeWithdrawalRequests(): Flow<List<WithdrawalRequestEntity>>

    @Query("SELECT * FROM withdrawal_requests")
    suspend fun getWithdrawalRequestsOnce(): List<WithdrawalRequestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWithdrawalRequest(req: WithdrawalRequestEntity)

    @Query("UPDATE withdrawal_requests SET status = :status, confirmedAt = :confirmedAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateWithdrawalStatus(id: String, status: String, confirmedAt: Long?, updatedAt: Long = System.currentTimeMillis())

    // --- PAYMENT RECEIPTS ---
    @Query("SELECT * FROM payment_receipts ORDER BY confirmedDate DESC")
    fun observePaymentReceipts(): Flow<List<PaymentReceiptEntity>>

    @Query("SELECT * FROM payment_receipts")
    suspend fun getPaymentReceiptsOnce(): List<PaymentReceiptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentReceipt(receipt: PaymentReceiptEntity)

    @Query("DELETE FROM payment_receipts WHERE id = :id")
    suspend fun deletePaymentReceipt(id: String)

    // --- SELF-HEALING INCIDENTS ---
    @Query("SELECT * FROM healing_incidents ORDER BY createdAt DESC LIMIT 100")
    fun observeHealingIncidents(): Flow<List<HealingIncidentEntity>>

    @Query("SELECT * FROM healing_incidents ORDER BY createdAt DESC")
    suspend fun getHealingIncidentsOnce(): List<HealingIncidentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHealingIncident(incident: HealingIncidentEntity)

    // --- CEO DECISIONS & EPISTEMIC LEARNING ---
    @Query("SELECT * FROM decision_records ORDER BY createdAt DESC LIMIT 120")
    fun observeCeoDecisions(): Flow<List<CeoDecisionEntity>>

    @Query("SELECT * FROM decision_records ORDER BY createdAt DESC")
    suspend fun getCeoDecisionsOnce(): List<CeoDecisionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCeoDecision(decision: CeoDecisionEntity)

    // --- MARKET RESEARCH OPPORTUNITIES ---
    @Query("SELECT * FROM market_opportunities ORDER BY discoveredAt DESC LIMIT 100")
    fun observeMarketOpportunities(): Flow<List<MarketOpportunityEntity>>

    @Query("SELECT * FROM market_opportunities")
    suspend fun getMarketOpportunitiesOnce(): List<MarketOpportunityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMarketOpportunity(opportunity: MarketOpportunityEntity)

    // --- GITHUB CI/CD RUNS ---
    @Query("SELECT * FROM github_ci_runs ORDER BY createdAt DESC LIMIT 50")
    fun observeGitHubCiRuns(): Flow<List<GitHubCiRunEntity>>

    @Query("SELECT * FROM github_ci_runs ORDER BY createdAt DESC")
    suspend fun getGitHubCiRunsOnce(): List<GitHubCiRunEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGitHubCiRun(run: GitHubCiRunEntity)

    // --- PHASE 2: RELEASE HISTORY & TRUSTED SIGNING IDENTITY ---
    @Query("SELECT * FROM release_history ORDER BY releaseDateMs DESC, versionCode DESC LIMIT 100")
    fun observeReleaseHistory(): Flow<List<ReleaseHistoryEntity>>

    @Query("SELECT * FROM release_history ORDER BY releaseDateMs DESC")
    suspend fun getReleaseHistoryOnce(): List<ReleaseHistoryEntity>

    @Query("SELECT * FROM release_history WHERE id = :id LIMIT 1")
    suspend fun getReleaseHistoryByIdOnce(id: String): ReleaseHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReleaseHistory(release: ReleaseHistoryEntity)

    @Query("DELETE FROM release_history WHERE id = :id")
    suspend fun deleteReleaseHistory(id: String)

    @Query("SELECT * FROM trusted_signing_identities WHERE id = 'primary_app_signer' LIMIT 1")
    fun observeTrustedSigningIdentity(): Flow<TrustedSigningIdentityEntity?>

    @Query("SELECT * FROM trusted_signing_identities WHERE id = 'primary_app_signer' LIMIT 1")
    suspend fun getTrustedSigningIdentityOnce(): TrustedSigningIdentityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrustedSigningIdentity(identity: TrustedSigningIdentityEntity)

    // --- MONEY MATRIX: DRAMA WATCHING EARNING ENGINE ---
    @Query("SELECT * FROM mm_drama_tasks ORDER BY updatedAt DESC")
    fun observeDramaTasks(): Flow<List<com.example.moneymatrix.data.MoneyMatrixDramaTaskEntity>>

    @Query("SELECT * FROM mm_drama_tasks ORDER BY updatedAt DESC")
    suspend fun getDramaTasksOnce(): List<com.example.moneymatrix.data.MoneyMatrixDramaTaskEntity>

    @Query("SELECT * FROM mm_drama_tasks WHERE id = :id LIMIT 1")
    suspend fun getDramaTaskByIdOnce(id: String): com.example.moneymatrix.data.MoneyMatrixDramaTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDramaTask(task: com.example.moneymatrix.data.MoneyMatrixDramaTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDramaTasks(tasks: List<com.example.moneymatrix.data.MoneyMatrixDramaTaskEntity>)

    @Query("DELETE FROM mm_drama_tasks WHERE id = :id")
    suspend fun deleteDramaTask(id: String)

    // --- MONEY MATRIX: ADS WATCHING EARNING ENGINE ---
    @Query("SELECT * FROM mm_ad_tasks ORDER BY updatedAt DESC")
    fun observeAdTasks(): Flow<List<com.example.moneymatrix.data.MoneyMatrixAdTaskEntity>>

    @Query("SELECT * FROM mm_ad_tasks ORDER BY updatedAt DESC")
    suspend fun getAdTasksOnce(): List<com.example.moneymatrix.data.MoneyMatrixAdTaskEntity>

    @Query("SELECT * FROM mm_ad_tasks WHERE id = :id LIMIT 1")
    suspend fun getAdTaskByIdOnce(id: String): com.example.moneymatrix.data.MoneyMatrixAdTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdTask(task: com.example.moneymatrix.data.MoneyMatrixAdTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdTasks(tasks: List<com.example.moneymatrix.data.MoneyMatrixAdTaskEntity>)

    @Query("DELETE FROM mm_ad_tasks WHERE id = :id")
    suspend fun deleteAdTask(id: String)

    // --- MONEY MATRIX: REVIEW & FEEDBACK EARNING ENGINE ---
    @Query("SELECT * FROM mm_review_opportunities ORDER BY updatedAt DESC")
    fun observeReviewOpportunities(): Flow<List<com.example.moneymatrix.data.MoneyMatrixReviewOpportunityEntity>>

    @Query("SELECT * FROM mm_review_opportunities ORDER BY updatedAt DESC")
    suspend fun getReviewOpportunitiesOnce(): List<com.example.moneymatrix.data.MoneyMatrixReviewOpportunityEntity>

    @Query("SELECT * FROM mm_review_opportunities WHERE id = :id LIMIT 1")
    suspend fun getReviewOpportunityByIdOnce(id: String): com.example.moneymatrix.data.MoneyMatrixReviewOpportunityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReviewOpportunity(opp: com.example.moneymatrix.data.MoneyMatrixReviewOpportunityEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReviewOpportunities(opps: List<com.example.moneymatrix.data.MoneyMatrixReviewOpportunityEntity>)

    @Query("DELETE FROM mm_review_opportunities WHERE id = :id")
    suspend fun deleteReviewOpportunity(id: String)

    // --- MONEY MATRIX: GLOBAL PLATFORM DISCOVERY ---
    @Query("SELECT * FROM mm_global_platforms ORDER BY riskAndScamScore DESC, name ASC")
    fun observeGlobalPlatforms(): Flow<List<com.example.moneymatrix.data.MoneyMatrixGlobalPlatformEntity>>

    @Query("SELECT * FROM mm_global_platforms ORDER BY riskAndScamScore DESC, name ASC")
    suspend fun getGlobalPlatformsOnce(): List<com.example.moneymatrix.data.MoneyMatrixGlobalPlatformEntity>

    @Query("SELECT * FROM mm_global_platforms WHERE id = :id LIMIT 1")
    suspend fun getGlobalPlatformByIdOnce(id: String): com.example.moneymatrix.data.MoneyMatrixGlobalPlatformEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGlobalPlatform(platform: com.example.moneymatrix.data.MoneyMatrixGlobalPlatformEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGlobalPlatforms(platforms: List<com.example.moneymatrix.data.MoneyMatrixGlobalPlatformEntity>)

    @Query("DELETE FROM mm_global_platforms WHERE id = :id")
    suspend fun deleteGlobalPlatform(id: String)

    // --- MONEY MATRIX: AUTONOMOUS ACCOUNT MANAGEMENT ---
    @Query("SELECT * FROM mm_accounts ORDER BY updatedAt DESC")
    fun observeMoneyMatrixAccounts(): Flow<List<com.example.moneymatrix.data.MoneyMatrixAccountEntity>>

    @Query("SELECT * FROM mm_accounts ORDER BY updatedAt DESC")
    suspend fun getMoneyMatrixAccountsOnce(): List<com.example.moneymatrix.data.MoneyMatrixAccountEntity>

    @Query("SELECT * FROM mm_accounts WHERE id = :id LIMIT 1")
    suspend fun getMoneyMatrixAccountByIdOnce(id: String): com.example.moneymatrix.data.MoneyMatrixAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMoneyMatrixAccount(account: com.example.moneymatrix.data.MoneyMatrixAccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMoneyMatrixAccounts(accounts: List<com.example.moneymatrix.data.MoneyMatrixAccountEntity>)

    @Query("DELETE FROM mm_accounts WHERE id = :id")
    suspend fun deleteMoneyMatrixAccount(id: String)

    // --- MONEY MATRIX: CEO REPORTS & PROFIT LEDGER ---
    @Query("SELECT * FROM mm_reports ORDER BY periodEnd DESC LIMIT 100")
    fun observeMoneyMatrixReports(): Flow<List<com.example.moneymatrix.data.MoneyMatrixReportEntity>>

    @Query("SELECT * FROM mm_reports ORDER BY periodEnd DESC")
    suspend fun getMoneyMatrixReportsOnce(): List<com.example.moneymatrix.data.MoneyMatrixReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoneyMatrixReport(report: com.example.moneymatrix.data.MoneyMatrixReportEntity)

    @Query("DELETE FROM mm_reports WHERE id = :id")
    suspend fun deleteMoneyMatrixReport(id: String)

    // --- REAL PAYMENT EMPIRE: RECONCILIATION RECORDS ---
    @Query("SELECT * FROM reconciliation_records ORDER BY reconciledAt DESC")
    fun observeReconciliationRecords(): Flow<List<ReconciliationRecordEntity>>

    @Query("SELECT * FROM reconciliation_records ORDER BY reconciledAt DESC")
    suspend fun getReconciliationRecordsOnce(): List<ReconciliationRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReconciliationRecord(record: ReconciliationRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReconciliationRecords(records: List<ReconciliationRecordEntity>)

    // --- REAL PAYMENT EMPIRE: PROVIDER CONFIGS ---
    @Query("SELECT * FROM payment_provider_configs ORDER BY displayName ASC")
    fun observePaymentProviderConfigs(): Flow<List<PaymentProviderConfigEntity>>

    @Query("SELECT * FROM payment_provider_configs ORDER BY displayName ASC")
    suspend fun getPaymentProviderConfigsOnce(): List<PaymentProviderConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaymentProviderConfig(config: PaymentProviderConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaymentProviderConfigs(configs: List<PaymentProviderConfigEntity>)

    // --- REAL PAYMENT EMPIRE: FINANCIAL ALERTS ---
    @Query("SELECT * FROM financial_alerts ORDER BY timestamp DESC LIMIT 150")
    fun observeFinancialAlerts(): Flow<List<FinancialAlertEntity>>

    @Query("SELECT * FROM financial_alerts ORDER BY timestamp DESC")
    suspend fun getFinancialAlertsOnce(): List<FinancialAlertEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFinancialAlert(alert: FinancialAlertEntity)

    @Query("UPDATE financial_alerts SET isRead = 1 WHERE id = :id")
    suspend fun markFinancialAlertRead(id: String)

    @Query("UPDATE financial_alerts SET isRead = 1")
    suspend fun markAllFinancialAlertsRead()

    // --- REAL PAYMENT EMPIRE: IMMUTABLE DOUBLE-ENTRY LEDGER ---
    @Query("SELECT * FROM double_entry_ledger ORDER BY timestamp DESC LIMIT 300")
    fun observeDoubleEntryLedger(): Flow<List<DoubleEntryLedgerEntity>>

    @Query("SELECT * FROM double_entry_ledger ORDER BY timestamp DESC")
    suspend fun getDoubleEntryLedgerOnce(): List<DoubleEntryLedgerEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDoubleEntryLedger(entry: DoubleEntryLedgerEntity)

    // --- GLOBAL AUTONOMOUS EARNING EMPIRE 2026 ---
    @Query("SELECT * FROM mm_earning_categories ORDER BY isLegacyCanonical DESC, groupCode ASC")
    fun observeGlobalCategories(): Flow<List<com.example.moneymatrix.data.GlobalCategoryEntity>>

    @Query("SELECT * FROM mm_earning_categories ORDER BY isLegacyCanonical DESC, groupCode ASC")
    suspend fun getGlobalCategoriesOnce(): List<com.example.moneymatrix.data.GlobalCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGlobalCategories(categories: List<com.example.moneymatrix.data.GlobalCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGlobalCategory(category: com.example.moneymatrix.data.GlobalCategoryEntity)

    @Query("SELECT * FROM mm_discovered_opportunities ORDER BY rankScore DESC, discoveryDate DESC")
    fun observeDiscoveredOpportunities(): Flow<List<com.example.moneymatrix.data.DiscoveredOpportunityEntity>>

    @Query("SELECT * FROM mm_discovered_opportunities ORDER BY rankScore DESC, discoveryDate DESC")
    suspend fun getDiscoveredOpportunitiesOnce(): List<com.example.moneymatrix.data.DiscoveredOpportunityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiscoveredOpportunity(opportunity: com.example.moneymatrix.data.DiscoveredOpportunityEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiscoveredOpportunities(opportunities: List<com.example.moneymatrix.data.DiscoveredOpportunityEntity>)

    @Query("SELECT * FROM mm_platform_verifications ORDER BY lastVerifiedAt DESC")
    fun observePlatformVerifications(): Flow<List<com.example.moneymatrix.data.PlatformVerificationProfileEntity>>

    @Query("SELECT * FROM mm_platform_verifications ORDER BY lastVerifiedAt DESC")
    suspend fun getPlatformVerificationsOnce(): List<com.example.moneymatrix.data.PlatformVerificationProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlatformVerification(profile: com.example.moneymatrix.data.PlatformVerificationProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlatformVerifications(profiles: List<com.example.moneymatrix.data.PlatformVerificationProfileEntity>)

    @Query("SELECT * FROM mm_execution_jobs ORDER BY updatedAt DESC")
    fun observeExecutionJobs(): Flow<List<com.example.moneymatrix.data.ExecutionJobEntity>>

    @Query("SELECT * FROM mm_execution_jobs ORDER BY updatedAt DESC")
    suspend fun getExecutionJobsOnce(): List<com.example.moneymatrix.data.ExecutionJobEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExecutionJob(job: com.example.moneymatrix.data.ExecutionJobEntity)

    @Query("SELECT * FROM mm_ai_software_ventures ORDER BY updatedAt DESC")
    fun observeAiSoftwareVentures(): Flow<List<com.example.moneymatrix.data.AiSoftwareVentureEntity>>

    @Query("SELECT * FROM mm_ai_software_ventures ORDER BY updatedAt DESC")
    suspend fun getAiSoftwareVenturesOnce(): List<com.example.moneymatrix.data.AiSoftwareVentureEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiSoftwareVenture(venture: com.example.moneymatrix.data.AiSoftwareVentureEntity)

    @Query("SELECT * FROM mm_content_pipeline ORDER BY updatedAt DESC")
    fun observeContentPipeline(): Flow<List<com.example.moneymatrix.data.ContentPipelineEntity>>

    @Query("SELECT * FROM mm_content_pipeline ORDER BY updatedAt DESC")
    suspend fun getContentPipelineOnce(): List<com.example.moneymatrix.data.ContentPipelineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContentPipelineItem(item: com.example.moneymatrix.data.ContentPipelineEntity)

    @Query("SELECT * FROM mm_daily_operations ORDER BY executedAt DESC LIMIT 90")
    fun observeDailyOperations(): Flow<List<com.example.moneymatrix.data.DailyOperationRunEntity>>

    @Query("SELECT * FROM mm_daily_operations ORDER BY executedAt DESC")
    suspend fun getDailyOperationsOnce(): List<com.example.moneymatrix.data.DailyOperationRunEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyOperationRun(run: com.example.moneymatrix.data.DailyOperationRunEntity)

    // --- ADVANCED REVENUE EXPANSION V2 ---
    @Query("SELECT * FROM mm_physical_ai_contracts ORDER BY updatedAt DESC")
    fun observePhysicalAiContracts(): Flow<List<com.example.moneymatrix.data.PhysicalAiCollectionEntity>>

    @Query("SELECT * FROM mm_physical_ai_contracts ORDER BY updatedAt DESC")
    suspend fun getPhysicalAiContractsOnce(): List<com.example.moneymatrix.data.PhysicalAiCollectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPhysicalAiContract(item: com.example.moneymatrix.data.PhysicalAiCollectionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPhysicalAiContracts(items: List<com.example.moneymatrix.data.PhysicalAiCollectionEntity>)

    @Query("SELECT * FROM mm_security_programs ORDER BY verifiedRewardCapUsd DESC, lastVerifiedAt DESC")
    fun observeSecurityPrograms(): Flow<List<com.example.moneymatrix.data.SecurityBountyProgramEntity>>

    @Query("SELECT * FROM mm_security_programs ORDER BY verifiedRewardCapUsd DESC, lastVerifiedAt DESC")
    suspend fun getSecurityProgramsOnce(): List<com.example.moneymatrix.data.SecurityBountyProgramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSecurityProgram(program: com.example.moneymatrix.data.SecurityBountyProgramEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSecurityPrograms(programs: List<com.example.moneymatrix.data.SecurityBountyProgramEntity>)

    @Query("SELECT * FROM mm_agent_market_listings ORDER BY updatedAt DESC")
    fun observeAgentMarketListings(): Flow<List<com.example.moneymatrix.data.AgentMarketplaceListingEntity>>

    @Query("SELECT * FROM mm_agent_market_listings ORDER BY updatedAt DESC")
    suspend fun getAgentMarketListingsOnce(): List<com.example.moneymatrix.data.AgentMarketplaceListingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgentMarketListing(listing: com.example.moneymatrix.data.AgentMarketplaceListingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgentMarketListings(listings: List<com.example.moneymatrix.data.AgentMarketplaceListingEntity>)

    @Query("SELECT * FROM mm_compute_gpu_nodes ORDER BY estimatedNetMonthlyUsd DESC")
    fun observeComputeGpuNodes(): Flow<List<com.example.moneymatrix.data.ComputeGpuNodeEntity>>

    @Query("SELECT * FROM mm_compute_gpu_nodes ORDER BY estimatedNetMonthlyUsd DESC")
    suspend fun getComputeGpuNodesOnce(): List<com.example.moneymatrix.data.ComputeGpuNodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertComputeGpuNode(node: com.example.moneymatrix.data.ComputeGpuNodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertComputeGpuNodes(nodes: List<com.example.moneymatrix.data.ComputeGpuNodeEntity>)

    @Query("SELECT * FROM mm_game_testing_projects ORDER BY updatedAt DESC")
    fun observeGameTestingProjects(): Flow<List<com.example.moneymatrix.data.GameTestingProjectEntity>>

    @Query("SELECT * FROM mm_game_testing_projects ORDER BY updatedAt DESC")
    suspend fun getGameTestingProjectsOnce(): List<com.example.moneymatrix.data.GameTestingProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGameTestingProject(project: com.example.moneymatrix.data.GameTestingProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGameTestingProjects(projects: List<com.example.moneymatrix.data.GameTestingProjectEntity>)

    @Query("SELECT * FROM mm_opensource_bounties ORDER BY rewardAmountUsd DESC, lastVerifiedAt DESC")
    fun observeOpenSourceBounties(): Flow<List<com.example.moneymatrix.data.OpenSourceBountyEntity>>

    @Query("SELECT * FROM mm_opensource_bounties ORDER BY rewardAmountUsd DESC, lastVerifiedAt DESC")
    suspend fun getOpenSourceBountiesOnce(): List<com.example.moneymatrix.data.OpenSourceBountyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOpenSourceBounty(bounty: com.example.moneymatrix.data.OpenSourceBountyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOpenSourceBounties(bounties: List<com.example.moneymatrix.data.OpenSourceBountyEntity>)

    @Query("SELECT * FROM mm_grants_credits ORDER BY awardValueUsd DESC, lastVerifiedAt DESC")
    fun observeGrantsAndCredits(): Flow<List<com.example.moneymatrix.data.GrantAndCreditEntity>>

    @Query("SELECT * FROM mm_grants_credits ORDER BY awardValueUsd DESC, lastVerifiedAt DESC")
    suspend fun getGrantsAndCreditsOnce(): List<com.example.moneymatrix.data.GrantAndCreditEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGrantAndCredit(grant: com.example.moneymatrix.data.GrantAndCreditEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGrantsAndCredits(grants: List<com.example.moneymatrix.data.GrantAndCreditEntity>)

    @Query("SELECT * FROM mm_social_monetization ORDER BY officiallyEligibleInCountry DESC, lastVerifiedAt DESC")
    fun observeSocialMonetizationPrograms(): Flow<List<com.example.moneymatrix.data.SocialMonetizationProgramEntity>>

    @Query("SELECT * FROM mm_social_monetization ORDER BY officiallyEligibleInCountry DESC, lastVerifiedAt DESC")
    suspend fun getSocialMonetizationProgramsOnce(): List<com.example.moneymatrix.data.SocialMonetizationProgramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSocialMonetizationProgram(program: com.example.moneymatrix.data.SocialMonetizationProgramEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSocialMonetizationPrograms(programs: List<com.example.moneymatrix.data.SocialMonetizationProgramEntity>)

    // --- BUSINESS EXPANSION V3: AUTONOMOUS GLOBAL DIGITAL COMPANY ---
    @Query("SELECT * FROM mm_v3_agent_marketplace_jobs ORDER BY updatedAt DESC")
    fun observeV3AgentMarketJobs(): Flow<List<com.example.moneymatrix.data.V3AgentMarketplaceJobEntity>>

    @Query("SELECT * FROM mm_v3_agent_marketplace_jobs ORDER BY updatedAt DESC")
    suspend fun getV3AgentMarketJobsOnce(): List<com.example.moneymatrix.data.V3AgentMarketplaceJobEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3AgentMarketJob(job: com.example.moneymatrix.data.V3AgentMarketplaceJobEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3AgentMarketJobs(jobs: List<com.example.moneymatrix.data.V3AgentMarketplaceJobEntity>)

    @Query("SELECT * FROM mm_v3_crypto_ledger ORDER BY recordedAt DESC")
    fun observeV3CryptoLedger(): Flow<List<com.example.moneymatrix.data.V3CryptoLedgerEntity>>

    @Query("SELECT * FROM mm_v3_crypto_ledger ORDER BY recordedAt DESC")
    suspend fun getV3CryptoLedgerOnce(): List<com.example.moneymatrix.data.V3CryptoLedgerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3CryptoLedgerEntry(entry: com.example.moneymatrix.data.V3CryptoLedgerEntity)

    @Query("SELECT * FROM mm_v3_api_products ORDER BY updatedAt DESC")
    fun observeV3ApiProducts(): Flow<List<com.example.moneymatrix.data.V3ApiProductEntity>>

    @Query("SELECT * FROM mm_v3_api_products ORDER BY updatedAt DESC")
    suspend fun getV3ApiProductsOnce(): List<com.example.moneymatrix.data.V3ApiProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3ApiProduct(product: com.example.moneymatrix.data.V3ApiProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3ApiProducts(products: List<com.example.moneymatrix.data.V3ApiProductEntity>)

    @Query("SELECT * FROM mm_v3_api_customer_keys ORDER BY createdAt DESC")
    fun observeV3ApiCustomerKeys(): Flow<List<com.example.moneymatrix.data.V3ApiCustomerKeyEntity>>

    @Query("SELECT * FROM mm_v3_api_customer_keys ORDER BY createdAt DESC")
    suspend fun getV3ApiCustomerKeysOnce(): List<com.example.moneymatrix.data.V3ApiCustomerKeyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3ApiCustomerKey(key: com.example.moneymatrix.data.V3ApiCustomerKeyEntity)

    @Query("SELECT * FROM mm_v3_software_products ORDER BY updatedAt DESC")
    fun observeV3SoftwareProducts(): Flow<List<com.example.moneymatrix.data.V3SoftwareProductEntity>>

    @Query("SELECT * FROM mm_v3_software_products ORDER BY updatedAt DESC")
    suspend fun getV3SoftwareProductsOnce(): List<com.example.moneymatrix.data.V3SoftwareProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3SoftwareProduct(product: com.example.moneymatrix.data.V3SoftwareProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3SoftwareProducts(products: List<com.example.moneymatrix.data.V3SoftwareProductEntity>)

    @Query("SELECT * FROM mm_v3_agency_projects ORDER BY updatedAt DESC")
    fun observeV3AgencyProjects(): Flow<List<com.example.moneymatrix.data.V3AgencyProjectEntity>>

    @Query("SELECT * FROM mm_v3_agency_projects ORDER BY updatedAt DESC")
    suspend fun getV3AgencyProjectsOnce(): List<com.example.moneymatrix.data.V3AgencyProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3AgencyProject(project: com.example.moneymatrix.data.V3AgencyProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3AgencyProjects(projects: List<com.example.moneymatrix.data.V3AgencyProjectEntity>)

    @Query("SELECT * FROM mm_v3_media_licensing ORDER BY updatedAt DESC")
    fun observeV3MediaLicensing(): Flow<List<com.example.moneymatrix.data.V3MediaLicensingAssetEntity>>

    @Query("SELECT * FROM mm_v3_media_licensing ORDER BY updatedAt DESC")
    suspend fun getV3MediaLicensingOnce(): List<com.example.moneymatrix.data.V3MediaLicensingAssetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3MediaAsset(asset: com.example.moneymatrix.data.V3MediaLicensingAssetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3MediaAssets(assets: List<com.example.moneymatrix.data.V3MediaLicensingAssetEntity>)

    @Query("SELECT * FROM mm_v3_support_desks ORDER BY updatedAt DESC")
    fun observeV3SupportDesks(): Flow<List<com.example.moneymatrix.data.V3SupportDeskAccountEntity>>

    @Query("SELECT * FROM mm_v3_support_desks ORDER BY updatedAt DESC")
    suspend fun getV3SupportDesksOnce(): List<com.example.moneymatrix.data.V3SupportDeskAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3SupportDesk(desk: com.example.moneymatrix.data.V3SupportDeskAccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3SupportDesks(desks: List<com.example.moneymatrix.data.V3SupportDeskAccountEntity>)

    @Query("SELECT * FROM mm_v3_crm_deals ORDER BY updatedAt DESC")
    fun observeV3CrmDeals(): Flow<List<com.example.moneymatrix.data.V3CrmDealEntity>>

    @Query("SELECT * FROM mm_v3_crm_deals ORDER BY updatedAt DESC")
    suspend fun getV3CrmDealsOnce(): List<com.example.moneymatrix.data.V3CrmDealEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3CrmDeal(deal: com.example.moneymatrix.data.V3CrmDealEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3CrmDeals(deals: List<com.example.moneymatrix.data.V3CrmDealEntity>)

    @Query("SELECT * FROM mm_v3_financial_legal ORDER BY createdAt DESC")
    fun observeV3FinancialLegal(): Flow<List<com.example.moneymatrix.data.V3FinancialLegalRecordEntity>>

    @Query("SELECT * FROM mm_v3_financial_legal ORDER BY createdAt DESC")
    suspend fun getV3FinancialLegalOnce(): List<com.example.moneymatrix.data.V3FinancialLegalRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3FinancialLegalRecord(record: com.example.moneymatrix.data.V3FinancialLegalRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3FinancialLegalRecords(records: List<com.example.moneymatrix.data.V3FinancialLegalRecordEntity>)

    @Query("SELECT * FROM mm_v3_opportunity_hunts ORDER BY discoveredAt DESC")
    fun observeV3OpportunityHunts(): Flow<List<com.example.moneymatrix.data.V3OpportunityHuntEntity>>

    @Query("SELECT * FROM mm_v3_opportunity_hunts ORDER BY discoveredAt DESC")
    suspend fun getV3OpportunityHuntsOnce(): List<com.example.moneymatrix.data.V3OpportunityHuntEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3OpportunityHunt(item: com.example.moneymatrix.data.V3OpportunityHuntEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertV3OpportunityHunts(items: List<com.example.moneymatrix.data.V3OpportunityHuntEntity>)

    // --- AUTONOMOUS EMPIRE CONTROL & COMMAND CENTER (v13) ---
    @Query("SELECT * FROM mm_v4_autonomous_state WHERE id = 'singleton_autonomy_state' LIMIT 1")
    fun observeAutonomousState(): Flow<com.example.moneymatrix.data.AutonomousEmpireStateEntity?>

    @Query("SELECT * FROM mm_v4_autonomous_state WHERE id = 'singleton_autonomy_state' LIMIT 1")
    suspend fun getAutonomousStateOnce(): com.example.moneymatrix.data.AutonomousEmpireStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAutonomousState(state: com.example.moneymatrix.data.AutonomousEmpireStateEntity)

    @Query("SELECT * FROM mm_v4_skill_registry ORDER BY updatedAt DESC")
    fun observeSkillRegistries(): Flow<List<com.example.moneymatrix.data.SkillRegistryEntity>>

    @Query("SELECT * FROM mm_v4_skill_registry ORDER BY updatedAt DESC")
    suspend fun getSkillRegistriesOnce(): List<com.example.moneymatrix.data.SkillRegistryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSkillRegistry(skill: com.example.moneymatrix.data.SkillRegistryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSkillRegistries(skills: List<com.example.moneymatrix.data.SkillRegistryEntity>)

    @Query("SELECT * FROM mm_v4_upgrade_releases ORDER BY releaseDate DESC")
    fun observeUpgradeReleases(): Flow<List<com.example.moneymatrix.data.UpgradeReleaseEntity>>

    @Query("SELECT * FROM mm_v4_upgrade_releases ORDER BY releaseDate DESC")
    suspend fun getUpgradeReleasesOnce(): List<com.example.moneymatrix.data.UpgradeReleaseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUpgradeRelease(release: com.example.moneymatrix.data.UpgradeReleaseEntity)
}

