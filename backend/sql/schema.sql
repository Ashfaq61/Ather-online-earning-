-- Aether AI Cloud Autonomous Engine — PostgreSQL Schema
CREATE TABLE IF NOT EXISTS agents (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    department TEXT NOT NULL,
    role_title TEXT NOT NULL,
    model_provider TEXT NOT NULL,
    model_id TEXT NOT NULL,
    permissions_csv TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'IDLE',
    tasks_completed INTEGER NOT NULL DEFAULT 0,
    tasks_failed INTEGER NOT NULL DEFAULT 0,
    quality_score DOUBLE PRECISION NOT NULL DEFAULT 1.0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS tasks (
    id UUID PRIMARY KEY,
    title TEXT NOT NULL,
    description TEXT NOT NULL,
    department TEXT NOT NULL,
    assigned_agent_id TEXT REFERENCES agents(id),
    status TEXT NOT NULL DEFAULT 'QUEUED',
    priority INTEGER NOT NULL DEFAULT 2,
    verification_evidence TEXT DEFAULT '',
    error_message TEXT DEFAULT '',
    requires_approval BOOLEAN NOT NULL DEFAULT FALSE,
    approval_category TEXT NOT NULL DEFAULT 'NONE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS platforms (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    official_url TEXT NOT NULL,
    category TEXT NOT NULL,
    accepts_pakistan BOOLEAN NOT NULL DEFAULT TRUE,
    payment_methods TEXT NOT NULL,
    fees_description TEXT NOT NULL,
    automation_policy TEXT NOT NULL,
    verification_status TEXT NOT NULL DEFAULT 'UNVERIFIED',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS finance_entries (
    id UUID PRIMARY KEY,
    entry_type TEXT NOT NULL CHECK (entry_type IN ('INCOME_VERIFIED', 'INCOME_PENDING', 'EXPENSE')),
    amount_usd NUMERIC(12, 2) NOT NULL CHECK (amount_usd >= 0),
    source_platform TEXT NOT NULL,
    description TEXT NOT NULL,
    evidence_ref TEXT NOT NULL,
    is_approved BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS approval_requests (
    id UUID PRIMARY KEY,
    action_type TEXT NOT NULL,
    title TEXT NOT NULL,
    summary TEXT NOT NULL,
    requested_by_agent TEXT NOT NULL,
    payload_preview TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS memory_entries (
    id UUID PRIMARY KEY,
    category TEXT NOT NULL,
    title TEXT NOT NULL,
    content TEXT NOT NULL,
    confidence_score DOUBLE PRECISION NOT NULL,
    evidence_summary TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS audit_logs (
    id UUID PRIMARY KEY,
    actor TEXT NOT NULL,
    action TEXT NOT NULL,
    target TEXT NOT NULL,
    policy_result TEXT NOT NULL,
    details TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Extension tables (Parts 20 - 32)

CREATE TABLE IF NOT EXISTS agent_messages (
    id UUID PRIMARY KEY,
    from_agent TEXT NOT NULL,
    to_agent TEXT NOT NULL,
    protocol TEXT NOT NULL CHECK (protocol IN ('MCP', 'A2A')),
    message_type TEXT NOT NULL,
    payload TEXT NOT NULL,
    permission_checked BOOLEAN NOT NULL DEFAULT TRUE,
    allowed BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS trace_spans (
    id TEXT PRIMARY KEY,
    trace_id TEXT NOT NULL,
    agent_name TEXT NOT NULL,
    stage TEXT NOT NULL,
    model_used TEXT NOT NULL,
    tokens_in INTEGER NOT NULL DEFAULT 0,
    tokens_out INTEGER NOT NULL DEFAULT 0,
    cost_usd DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    duration_ms INTEGER NOT NULL DEFAULT 0,
    status TEXT NOT NULL,
    error_detail TEXT DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS sandbox_projects (
    id UUID PRIMARY KEY,
    name TEXT NOT NULL,
    branch_name TEXT NOT NULL,
    static_check_result TEXT NOT NULL,
    vulnerability_check TEXT NOT NULL,
    test_result TEXT NOT NULL,
    status TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS backups (
    id UUID PRIMARY KEY,
    file_name TEXT NOT NULL,
    sha256_checksum TEXT NOT NULL,
    record_count INTEGER NOT NULL,
    encrypted BOOLEAN NOT NULL DEFAULT TRUE,
    verified_restore BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Paperclip Control Plane Orchestration Tables (PostgreSQL, zero Firebase)

CREATE TABLE IF NOT EXISTS paperclip_companies (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    issue_prefix TEXT NOT NULL,
    budget_monthly_cents INTEGER NOT NULL DEFAULT 5000,
    spent_monthly_cents INTEGER NOT NULL DEFAULT 0,
    upstream_company_id TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS paperclip_org_agents (
    id TEXT PRIMARY KEY,
    company_id TEXT NOT NULL REFERENCES paperclip_companies(id),
    name TEXT NOT NULL,
    role TEXT NOT NULL,
    department TEXT NOT NULL,
    reports_to_id TEXT,
    adapter_type TEXT NOT NULL,
    model_provider TEXT NOT NULL,
    model_id TEXT NOT NULL,
    permissions_csv TEXT NOT NULL,
    budget_monthly_cents INTEGER NOT NULL DEFAULT 500,
    spent_monthly_cents INTEGER NOT NULL DEFAULT 0,
    status TEXT NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS paperclip_goals (
    id TEXT PRIMARY KEY,
    company_id TEXT NOT NULL REFERENCES paperclip_companies(id),
    title TEXT NOT NULL,
    description TEXT NOT NULL,
    department TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS paperclip_issues (
    id UUID PRIMARY KEY,
    company_id TEXT NOT NULL REFERENCES paperclip_companies(id),
    goal_id TEXT REFERENCES paperclip_goals(id),
    identifier TEXT NOT NULL,
    title TEXT NOT NULL,
    description TEXT NOT NULL,
    department TEXT NOT NULL,
    workflow_type TEXT NOT NULL,
    assignee_agent_id TEXT REFERENCES paperclip_org_agents(id),
    checked_out_by_agent_id TEXT,
    status TEXT NOT NULL DEFAULT 'TODO',
    priority TEXT NOT NULL DEFAULT 'MEDIUM',
    requires_approval BOOLEAN NOT NULL DEFAULT FALSE,
    verification_evidence TEXT DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS paperclip_heartbeats (
    id UUID PRIMARY KEY,
    agent_id TEXT NOT NULL REFERENCES paperclip_org_agents(id),
    issue_id UUID REFERENCES paperclip_issues(id),
    adapter_type TEXT NOT NULL,
    status TEXT NOT NULL,
    cost_cents INTEGER NOT NULL DEFAULT 0,
    summary TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Real Payment Empire Server-Side Ledger & Reconciliation Schema

CREATE TABLE IF NOT EXISTS payment_accounts (
    id TEXT PRIMARY KEY,
    provider_type TEXT NOT NULL,
    account_label TEXT NOT NULL,
    encrypted_account_number TEXT NOT NULL,
    masked_identifier TEXT NOT NULL,
    bank_or_provider_name TEXT NOT NULL,
    currency TEXT NOT NULL DEFAULT 'USD',
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS earning_records (
    id TEXT PRIMARY KEY,
    platform_name TEXT NOT NULL,
    payer_name TEXT NOT NULL DEFAULT '',
    earning_category TEXT NOT NULL DEFAULT '',
    responsible_agent_id TEXT NOT NULL DEFAULT '',
    task_id TEXT NOT NULL DEFAULT '',
    transaction_id TEXT NOT NULL UNIQUE,
    gross_amount NUMERIC(12, 2) NOT NULL CHECK (gross_amount >= 0),
    platform_fees NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (platform_fees >= 0),
    net_amount NUMERIC(12, 2) NOT NULL CHECK (net_amount >= 0),
    currency TEXT NOT NULL DEFAULT 'USD',
    exchange_rate_to_pkr NUMERIC(12, 4) NOT NULL DEFAULT 278.50,
    status TEXT NOT NULL,
    settlement_status TEXT NOT NULL DEFAULT 'PENDING',
    evidence_ref TEXT NOT NULL DEFAULT '',
    idempotency_key TEXT UNIQUE,
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS withdrawal_requests (
    id TEXT PRIMARY KEY,
    platform_name TEXT NOT NULL,
    receiving_account_id TEXT NOT NULL REFERENCES payment_accounts(id),
    receiving_provider TEXT NOT NULL,
    gross_amount_usd NUMERIC(12, 2) NOT NULL CHECK (gross_amount_usd > 0),
    fee_amount_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    tax_amount_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    net_amount_usd NUMERIC(12, 2) NOT NULL CHECK (net_amount_usd >= 0),
    net_amount_pkr NUMERIC(14, 2) NOT NULL DEFAULT 0,
    status TEXT NOT NULL,
    request_reference TEXT NOT NULL UNIQUE,
    idempotency_key TEXT NOT NULL UNIQUE,
    provider_transaction_id TEXT DEFAULT '',
    receipt_ref TEXT DEFAULT '',
    failure_reason TEXT DEFAULT '',
    approved_by TEXT DEFAULT '',
    requested_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    confirmed_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS reconciliation_records (
    id TEXT PRIMARY KEY,
    item_type TEXT NOT NULL,
    reference_id TEXT NOT NULL,
    platform_or_provider TEXT NOT NULL,
    external_reference TEXT NOT NULL,
    reported_amount NUMERIC(12, 2) NOT NULL,
    actual_received_amount NUMERIC(12, 2) NOT NULL,
    discrepancy_amount NUMERIC(12, 2) NOT NULL,
    reconciliation_status TEXT NOT NULL,
    discrepancy_reason TEXT NOT NULL DEFAULT '',
    audited_by_agent TEXT NOT NULL,
    reconciled_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS double_entry_ledger (
    id TEXT PRIMARY KEY,
    transaction_ref TEXT NOT NULL,
    debit_account TEXT NOT NULL,
    credit_account TEXT NOT NULL,
    amount NUMERIC(12, 2) NOT NULL CHECK (amount >= 0),
    currency TEXT NOT NULL DEFAULT 'USD',
    description TEXT NOT NULL,
    source_id TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS financial_alerts (
    id TEXT PRIMARY KEY,
    alert_type TEXT NOT NULL,
    title TEXT NOT NULL,
    message TEXT NOT NULL,
    severity TEXT NOT NULL,
    related_entity_id TEXT DEFAULT '',
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Global Autonomous Earning Empire 2026 Tables

CREATE TABLE IF NOT EXISTS global_earning_categories (
    id TEXT PRIMARY KEY,
    group_code TEXT NOT NULL,
    display_name TEXT NOT NULL,
    subcategories_csv TEXT NOT NULL,
    primary_agent_role_id TEXT NOT NULL,
    is_legacy_canonical BOOLEAN NOT NULL DEFAULT FALSE,
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS global_opportunities (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    platform_name TEXT NOT NULL,
    source_url TEXT NOT NULL,
    source_channel TEXT NOT NULL,
    category_group TEXT NOT NULL,
    subcategory TEXT NOT NULL,
    region_bucket TEXT NOT NULL,
    country_codes_csv TEXT NOT NULL,
    accepts_pakistan BOOLEAN NOT NULL DEFAULT TRUE,
    confidence_level TEXT NOT NULL,
    eligibility_evidence TEXT NOT NULL,
    assigned_agent_role_id TEXT NOT NULL,
    required_skills_summary TEXT NOT NULL DEFAULT '',
    payment_methods_csv TEXT NOT NULL DEFAULT '',
    min_payout_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    payment_schedule TEXT NOT NULL DEFAULT '',
    expected_revenue_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    actual_revenue_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    net_profit_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    rank_score DOUBLE PRECISION NOT NULL DEFAULT 0,
    discovery_date TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    verification_date TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS platform_verifications (
    platform_id TEXT PRIMARY KEY,
    platform_name TEXT NOT NULL,
    official_url TEXT NOT NULL,
    is_genuine BOOLEAN NOT NULL,
    accepts_selected_country BOOLEAN NOT NULL,
    registration_open BOOLEAN NOT NULL,
    actual_payment_methods_csv TEXT NOT NULL,
    pakistan_payment_rails_csv TEXT NOT NULL,
    global_payment_rails_csv TEXT NOT NULL,
    min_payout_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    confidence_level TEXT NOT NULL,
    last_verified_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS execution_jobs (
    id TEXT PRIMARY KEY,
    opportunity_id TEXT NOT NULL,
    platform_name TEXT NOT NULL,
    category_group TEXT NOT NULL,
    job_title TEXT NOT NULL,
    matched_agent_role_id TEXT NOT NULL,
    stage TEXT NOT NULL,
    expected_net_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    actual_net_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    requires_human_approval BOOLEAN NOT NULL DEFAULT TRUE,
    external_reference TEXT DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS ai_software_ventures (
    id TEXT PRIMARY KEY,
    product_name TEXT NOT NULL,
    revenue_model TEXT NOT NULL,
    build_status TEXT NOT NULL,
    price_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    verified_revenue_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    active_customers_count INTEGER NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS content_pipeline_items (
    id TEXT PRIMARY KEY,
    channel_platform TEXT NOT NULL,
    niche TEXT NOT NULL,
    original_topic TEXT NOT NULL,
    production_stage TEXT NOT NULL,
    copyright_check_status TEXT NOT NULL DEFAULT 'PENDING',
    youtube_policy_status TEXT NOT NULL DEFAULT 'PENDING',
    verified_revenue_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS daily_operation_runs (
    id TEXT PRIMARY KEY,
    run_date_label TEXT NOT NULL,
    opportunities_discovered INTEGER NOT NULL DEFAULT 0,
    platforms_reverified INTEGER NOT NULL DEFAULT 0,
    tasks_discovered INTEGER NOT NULL DEFAULT 0,
    active_jobs_monitored INTEGER NOT NULL DEFAULT 0,
    rejected_work_detected INTEGER NOT NULL DEFAULT 0,
    earnings_reconciled_count INTEGER NOT NULL DEFAULT 0,
    recommended_next_actions TEXT NOT NULL,
    status TEXT NOT NULL,
    executed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Advanced Revenue Expansion V2 Tables

CREATE TABLE IF NOT EXISTS physical_ai_contracts (
    id TEXT PRIMARY KEY,
    provider_name TEXT NOT NULL,
    official_url TEXT NOT NULL,
    domain_track TEXT NOT NULL,
    task_title TEXT NOT NULL,
    country_eligible_pk BOOLEAN NOT NULL DEFAULT TRUE,
    rate_per_hour_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    submitted_footage_hours DOUBLE PRECISION NOT NULL DEFAULT 0,
    accepted_footage_hours DOUBLE PRECISION NOT NULL DEFAULT 0,
    quality_approval_rate DOUBLE PRECISION NOT NULL DEFAULT 0,
    actual_settled_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    payment_rails_csv TEXT NOT NULL DEFAULT '',
    consent_signed BOOLEAN NOT NULL DEFAULT FALSE,
    pii_redacted BOOLEAN NOT NULL DEFAULT FALSE,
    verification_status TEXT NOT NULL,
    stage TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS security_bounty_programs (
    id TEXT PRIMARY KEY,
    platform_name TEXT NOT NULL,
    program_type TEXT NOT NULL,
    program_name TEXT NOT NULL,
    official_url TEXT NOT NULL,
    authorized_scope_domains_csv TEXT NOT NULL,
    out_of_scope_restrictions TEXT NOT NULL,
    min_bounty_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    verified_reward_cap_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    actual_reward_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    authorization_evidence_ref TEXT NOT NULL DEFAULT '',
    submission_severity TEXT NOT NULL DEFAULT '',
    submission_title TEXT NOT NULL DEFAULT '',
    stage TEXT NOT NULL,
    requires_human_approval BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS agent_marketplace_listings (
    id TEXT PRIMARY KEY,
    marketplace_name TEXT NOT NULL,
    service_category TEXT NOT NULL,
    listing_title TEXT NOT NULL,
    assigned_agent_role_id TEXT NOT NULL,
    pricing_model TEXT NOT NULL,
    price_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    marketplace_fee_pct DOUBLE PRECISION NOT NULL DEFAULT 10.0,
    active_clients_count INTEGER NOT NULL DEFAULT 0,
    actual_settled_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    api_connection_mode TEXT NOT NULL DEFAULT 'APPROVAL_GATED',
    listing_status TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS compute_gpu_nodes (
    id TEXT PRIMARY KEY,
    marketplace_name TEXT NOT NULL,
    official_url TEXT NOT NULL,
    node_label TEXT NOT NULL,
    device_class TEXT NOT NULL,
    gpu_model TEXT NOT NULL,
    vram_gb INTEGER NOT NULL DEFAULT 0,
    power_draw_watts INTEGER NOT NULL DEFAULT 0,
    electricity_rate_per_kwh_usd DOUBLE PRECISION NOT NULL DEFAULT 0,
    gross_hourly_rate_usd DOUBLE PRECISION NOT NULL DEFAULT 0,
    platform_fee_pct DOUBLE PRECISION NOT NULL DEFAULT 25.0,
    estimated_uptime_pct DOUBLE PRECISION NOT NULL DEFAULT 0.75,
    country_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    estimated_net_monthly_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    recommendation_verdict TEXT NOT NULL,
    diagnostic_reason TEXT NOT NULL,
    evaluated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS game_testing_projects (
    id TEXT PRIMARY KEY,
    platform_name TEXT NOT NULL,
    official_url TEXT NOT NULL,
    project_title TEXT NOT NULL,
    target_device TEXT NOT NULL,
    country_eligible_pk BOOLEAN NOT NULL DEFAULT TRUE,
    nda_required BOOLEAN NOT NULL DEFAULT TRUE,
    payout_per_test_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    actual_paid_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    estimated_duration_minutes INTEGER NOT NULL DEFAULT 15,
    payment_method TEXT NOT NULL,
    invitation_status TEXT NOT NULL,
    feedback_summary TEXT NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS opensource_bounties (
    id TEXT PRIMARY KEY,
    source_platform TEXT NOT NULL,
    repository_or_org TEXT NOT NULL,
    issue_url TEXT NOT NULL,
    title TEXT NOT NULL,
    issue_number INTEGER NOT NULL DEFAULT 0,
    is_issue_still_open BOOLEAN NOT NULL DEFAULT TRUE,
    funding_verified BOOLEAN NOT NULL DEFAULT FALSE,
    reward_amount_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    assigned_agent_role_id TEXT NOT NULL,
    pr_url TEXT NOT NULL DEFAULT '',
    unit_tests_passed BOOLEAN NOT NULL DEFAULT FALSE,
    originality_plagiarism_clean BOOLEAN NOT NULL DEFAULT FALSE,
    stage TEXT NOT NULL,
    requires_human_pr_approval BOOLEAN NOT NULL DEFAULT TRUE,
    actual_paid_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS grants_and_credits (
    id TEXT PRIMARY KEY,
    provider_name TEXT NOT NULL,
    program_title TEXT NOT NULL,
    official_url TEXT NOT NULL,
    funding_category TEXT NOT NULL,
    award_value_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    actual_cash_received_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    counts_as_withdrawable_cash BOOLEAN NOT NULL DEFAULT FALSE,
    country_eligible_pk BOOLEAN NOT NULL DEFAULT TRUE,
    eligibility_criteria TEXT NOT NULL,
    application_status TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS social_monetization_programs (
    id TEXT PRIMARY KEY,
    platform_name TEXT NOT NULL,
    program_name TEXT NOT NULL,
    monitored_country_code TEXT NOT NULL,
    officially_eligible_in_country BOOLEAN NOT NULL DEFAULT FALSE,
    payout_rail_for_country TEXT NOT NULL,
    required_followers_or_subs INTEGER NOT NULL DEFAULT 0,
    required_watch_or_views INTEGER NOT NULL DEFAULT 0,
    current_account_followers INTEGER NOT NULL DEFAULT 0,
    current_account_watch_or_views INTEGER NOT NULL DEFAULT 0,
    account_compliance_status TEXT NOT NULL,
    eligibility_summary TEXT NOT NULL,
    official_docs_url TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Business Expansion V3 Tables (Autonomous Global Digital Company)

CREATE TABLE IF NOT EXISTS v3_agent_marketplace_jobs (
    id TEXT PRIMARY KEY,
    marketplace_name TEXT NOT NULL,
    official_url TEXT NOT NULL,
    job_title TEXT NOT NULL,
    category TEXT NOT NULL,
    assigned_agent_role_id TEXT NOT NULL,
    settlement_asset TEXT NOT NULL DEFAULT 'USD_FIAT',
    is_crypto_settlement BOOLEAN NOT NULL DEFAULT FALSE,
    separate_crypto_wallet_ref TEXT NOT NULL DEFAULT '',
    budget_amount NUMERIC(12, 2) NOT NULL DEFAULT 0,
    estimated_fee_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    risk_control_status TEXT NOT NULL,
    deliverable_status TEXT NOT NULL,
    converted_pkr_settled NUMERIC(14, 2) NOT NULL DEFAULT 0,
    counts_as_settled_pkr_income BOOLEAN NOT NULL DEFAULT FALSE,
    requires_human_approval BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS v3_crypto_ledger (
    id TEXT PRIMARY KEY,
    wallet_label TEXT NOT NULL,
    network_chain TEXT NOT NULL,
    asset_symbol TEXT NOT NULL,
    marketplace_job_id TEXT NOT NULL,
    tx_hash TEXT NOT NULL,
    token_amount DOUBLE PRECISION NOT NULL DEFAULT 0,
    estimated_usd_at_receipt NUMERIC(12, 2) NOT NULL DEFAULT 0,
    risk_flag TEXT NOT NULL,
    converted_fiat_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    converted_settled_pkr NUMERIC(14, 2) NOT NULL DEFAULT 0,
    counts_as_settled_cash_income BOOLEAN NOT NULL DEFAULT FALSE,
    bank_settlement_ref TEXT NOT NULL DEFAULT '',
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS v3_api_products (
    id TEXT PRIMARY KEY,
    api_name TEXT NOT NULL,
    capability_type TEXT NOT NULL,
    endpoint_slug TEXT NOT NULL,
    pricing_tier_name TEXT NOT NULL,
    monthly_subscription_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    per_call_cost_usd NUMERIC(12, 6) NOT NULL DEFAULT 0,
    rate_limit_per_minute INTEGER NOT NULL DEFAULT 60,
    monthly_quota_calls INTEGER NOT NULL DEFAULT 50000,
    calls_metered_this_cycle INTEGER NOT NULL DEFAULT 0,
    billed_revenue_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    api_status TEXT NOT NULL DEFAULT 'DRAFT',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS v3_api_customer_keys (
    id TEXT PRIMARY KEY,
    api_product_id TEXT NOT NULL REFERENCES v3_api_products(id),
    customer_name TEXT NOT NULL,
    key_preview_masked TEXT NOT NULL,
    subscription_plan TEXT NOT NULL,
    rate_limit_rpm INTEGER NOT NULL DEFAULT 60,
    calls_used INTEGER NOT NULL DEFAULT 0,
    invoice_amount_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    invoice_status TEXT NOT NULL DEFAULT 'OPEN',
    is_revoked BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS v3_software_products (
    id TEXT PRIMARY KEY,
    product_name TEXT NOT NULL,
    product_form_factor TEXT NOT NULL,
    version_semver TEXT NOT NULL DEFAULT '1.0.0',
    automated_tests_passed BOOLEAN NOT NULL DEFAULT FALSE,
    documentation_ready BOOLEAN NOT NULL DEFAULT FALSE,
    active_licenses_count INTEGER NOT NULL DEFAULT 0,
    verified_sales_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    release_stage TEXT NOT NULL DEFAULT 'BUILDING',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS v3_agency_projects (
    id TEXT PRIMARY KEY,
    client_name TEXT NOT NULL,
    market_region TEXT NOT NULL DEFAULT 'PK',
    service_offering TEXT NOT NULL,
    quotation_number TEXT NOT NULL,
    quoted_amount_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    contract_signed BOOLEAN NOT NULL DEFAULT FALSE,
    maintenance_plan_monthly_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    project_stage TEXT NOT NULL DEFAULT 'QUOTED',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS v3_media_licensing (
    id TEXT PRIMARY KEY,
    asset_title TEXT NOT NULL,
    media_type TEXT NOT NULL,
    creator_origin_note TEXT NOT NULL,
    license_terms TEXT NOT NULL,
    provenance_record_hash TEXT NOT NULL,
    copyright_clear_verified BOOLEAN NOT NULL DEFAULT FALSE,
    contains_no_unauthorized_pii BOOLEAN NOT NULL DEFAULT FALSE,
    consent_signed BOOLEAN NOT NULL DEFAULT FALSE,
    price_per_license_usd NUMERIC(12, 2) NOT NULL DEFAULT 15,
    catalog_status TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS v3_support_desks (
    id TEXT PRIMARY KEY,
    client_business_name TEXT NOT NULL,
    supported_languages_csv TEXT NOT NULL,
    channels_csv TEXT NOT NULL,
    monthly_retainer_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    privacy_consent_verified BOOLEAN NOT NULL DEFAULT FALSE,
    pii_access_scoped_only BOOLEAN NOT NULL DEFAULT TRUE,
    service_status TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS v3_crm_deals (
    id TEXT PRIMARY KEY,
    client_name TEXT NOT NULL,
    contact_channel TEXT NOT NULL,
    deal_title TEXT NOT NULL,
    pipeline_stage TEXT NOT NULL DEFAULT 'LEAD',
    quotation_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    invoice_number TEXT NOT NULL DEFAULT '',
    contract_approved_by_human BOOLEAN NOT NULL DEFAULT FALSE,
    refund_or_dispute_amount_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS v3_financial_legal (
    id TEXT PRIMARY KEY,
    record_category TEXT NOT NULL,
    country_code TEXT NOT NULL DEFAULT 'PK',
    title TEXT NOT NULL,
    reference_number TEXT NOT NULL,
    source_asset_type TEXT NOT NULL,
    original_currency TEXT NOT NULL DEFAULT 'USD',
    original_amount NUMERIC(12, 2) NOT NULL DEFAULT 0,
    settled_pkr_amount NUMERIC(14, 2) NOT NULL DEFAULT 0,
    counts_as_settled_pkr_income BOOLEAN NOT NULL DEFAULT FALSE,
    tax_rate_pct DOUBLE PRECISION NOT NULL DEFAULT 0,
    tax_due_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    status TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS v3_opportunity_hunts (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    opportunity_type TEXT NOT NULL,
    platform_or_source TEXT NOT NULL,
    source_url TEXT NOT NULL,
    hunter_channel TEXT NOT NULL,
    country_eligibility TEXT NOT NULL,
    payment_evidence TEXT NOT NULL,
    integration_status TEXT NOT NULL,
    verified_authentic BOOLEAN NOT NULL DEFAULT FALSE,
    estimated_margin_usd NUMERIC(12, 2) NOT NULL DEFAULT 0,
    discovered_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

