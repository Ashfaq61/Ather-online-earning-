-- AETHER activity, marketplace ledger, and website analytics v1
-- Additive migration: does not modify existing finance or identity tables.

CREATE TABLE IF NOT EXISTS aether_activity_log (
  id UUID PRIMARY KEY,
  account_key TEXT NOT NULL CHECK (account_key IN ('AETHER','UPWORK','FIVERR','FREELANCER','FLOWAI_GUIDES','BRIGHTNEST_ENERGY')),
  activity_type TEXT NOT NULL,
  title TEXT NOT NULL,
  summary TEXT NOT NULL DEFAULT '',
  status TEXT NOT NULL CHECK (status IN ('QUEUED','RUNNING','COMPLETED','FAILED','AWAITING_APPROVAL','CANCELLED')),
  source_ref TEXT NOT NULL DEFAULT '',
  approval_required BOOLEAN NOT NULL DEFAULT FALSE,
  metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  completed_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_aether_activity_account_created
  ON aether_activity_log(account_key, created_at DESC);

CREATE TABLE IF NOT EXISTS aether_marketplace_earnings (
  id UUID PRIMARY KEY,
  platform TEXT NOT NULL CHECK (platform IN ('UPWORK','FIVERR','FREELANCER')),
  earning_type TEXT NOT NULL CHECK (earning_type IN ('EARNED','PENDING','AVAILABLE','WITHDRAWN','FEE','ADJUSTMENT')),
  amount NUMERIC(14,2) NOT NULL CHECK (amount >= 0),
  currency TEXT NOT NULL DEFAULT 'USD',
  external_reference TEXT NOT NULL DEFAULT '',
  evidence_ref TEXT NOT NULL DEFAULT '',
  verification_status TEXT NOT NULL DEFAULT 'UNVERIFIED'
    CHECK (verification_status IN ('UNVERIFIED','USER_REPORTED','VERIFIED')),
  recorded_by TEXT NOT NULL DEFAULT 'USER',
  recorded_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE(platform, external_reference, earning_type)
);
CREATE INDEX IF NOT EXISTS idx_aether_marketplace_earnings_platform
  ON aether_marketplace_earnings(platform, recorded_at DESC);

CREATE TABLE IF NOT EXISTS aether_website_daily_metrics (
  id UUID PRIMARY KEY,
  site_key TEXT NOT NULL CHECK (site_key IN ('FLOWAI_GUIDES','BRIGHTNEST_ENERGY')),
  metric_date DATE NOT NULL,
  visitors BIGINT NOT NULL DEFAULT 0 CHECK (visitors >= 0),
  page_views BIGINT NOT NULL DEFAULT 0 CHECK (page_views >= 0),
  sessions BIGINT NOT NULL DEFAULT 0 CHECK (sessions >= 0),
  source TEXT NOT NULL,
  verification_status TEXT NOT NULL DEFAULT 'UNVERIFIED'
    CHECK (verification_status IN ('UNVERIFIED','IMPORTED','VERIFIED')),
  imported_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE(site_key, metric_date, source)
);
CREATE INDEX IF NOT EXISTS idx_aether_website_metrics_date
  ON aether_website_daily_metrics(site_key, metric_date DESC);
