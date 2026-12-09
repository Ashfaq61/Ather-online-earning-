-- AETHER product research + buyer CRM + draft pipeline (additive only: no drops, no deletes, no type changes).
CREATE TABLE IF NOT EXISTS research_records (
  id UUID PRIMARY KEY,
  title TEXT NOT NULL,
  source_url TEXT NOT NULL,
  source_url_key TEXT NOT NULL UNIQUE,
  source_name TEXT NOT NULL DEFAULT '',
  captured_at TIMESTAMPTZ NOT NULL,
  trend_evidence TEXT NOT NULL DEFAULT '',
  demand_signal TEXT NOT NULL DEFAULT 'UNKNOWN' CHECK (demand_signal IN ('UNKNOWN','LOW','MEDIUM','HIGH')),
  competition_level TEXT NOT NULL DEFAULT 'UNKNOWN' CHECK (competition_level IN ('UNKNOWN','LOW','MEDIUM','HIGH')),
  competition_notes TEXT NOT NULL DEFAULT '',
  est_cost_cents INTEGER CHECK (est_cost_cents IS NULL OR est_cost_cents >= 0),
  est_price_cents INTEGER CHECK (est_price_cents IS NULL OR est_price_cents BETWEEN 100 AND 1000000),
  currency CHAR(3) NOT NULL DEFAULT 'USD',
  margin_pct NUMERIC(6,2),
  figures_are_estimates BOOLEAN NOT NULL DEFAULT TRUE,
  estimate_basis TEXT NOT NULL DEFAULT '',
  country_availability TEXT[] NOT NULL DEFAULT '{}',
  fulfillment_effort TEXT NOT NULL DEFAULT 'UNKNOWN' CHECK (fulfillment_effort IN ('UNKNOWN','LOW','MEDIUM','HIGH')),
  policy_risk TEXT NOT NULL DEFAULT 'UNKNOWN' CHECK (policy_risk IN ('UNKNOWN','LOW','MEDIUM','HIGH')),
  confidence TEXT NOT NULL DEFAULT 'LOW' CHECK (confidence IN ('LOW','MEDIUM','HIGH')),
  status TEXT NOT NULL DEFAULT 'NEW' CHECK (status IN ('NEW','APPROVED','REJECTED','CONVERTED')),
  provenance TEXT NOT NULL CHECK (provenance IN ('MANUAL_ENTRY','PUBLIC_SOURCE','PROVIDER_API')),
  provenance_detail TEXT NOT NULL DEFAULT '',
  score INTEGER,
  score_breakdown JSONB,
  product_id UUID REFERENCES business_products(id),
  reviewed_at TIMESTAMPTZ,
  review_note TEXT NOT NULL DEFAULT '',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_research_records_status ON research_records(status, score DESC NULLS LAST);

ALTER TABLE business_products ADD COLUMN IF NOT EXISTS research_id UUID;
ALTER TABLE business_products ADD COLUMN IF NOT EXISTS license_terms TEXT NOT NULL DEFAULT '';
ALTER TABLE business_products ADD COLUMN IF NOT EXISTS asset_checklist JSONB NOT NULL DEFAULT '[]'::jsonb;

CREATE TABLE IF NOT EXISTS buyer_leads (
  id UUID PRIMARY KEY,
  display_name TEXT NOT NULL,
  company TEXT NOT NULL DEFAULT '',
  source_url TEXT NOT NULL,
  source_type TEXT NOT NULL DEFAULT 'PUBLIC_WEB',
  captured_at TIMESTAMPTZ NOT NULL,
  relevance_reason TEXT NOT NULL,
  relevance TEXT NOT NULL DEFAULT 'MEDIUM' CHECK (relevance IN ('LOW','MEDIUM','HIGH')),
  contact_channel TEXT NOT NULL DEFAULT 'NONE' CHECK (contact_channel IN ('NONE','EMAIL','WEBSITE_FORM','PLATFORM_MESSAGE','OTHER')),
  contact_value TEXT NOT NULL DEFAULT '',
  consent_status TEXT NOT NULL DEFAULT 'UNKNOWN' CHECK (consent_status IN ('UNKNOWN','PUBLIC_BUSINESS_CONTACT','OPTED_IN','OPTED_OUT')),
  contact_constraints TEXT NOT NULL DEFAULT '',
  status TEXT NOT NULL DEFAULT 'NEW' CHECK (status IN ('NEW','QUALIFIED','FOLLOW_UP','WON','LOST','SUPPRESSED')),
  follow_up_at TIMESTAMPTZ,
  notes TEXT NOT NULL DEFAULT '',
  dedupe_key TEXT NOT NULL UNIQUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_buyer_leads_followup ON buyer_leads(status, follow_up_at);

CREATE TABLE IF NOT EXISTS outreach_drafts (
  id UUID PRIMARY KEY,
  lead_id UUID NOT NULL REFERENCES buyer_leads(id),
  product_id UUID REFERENCES business_products(id),
  kind TEXT NOT NULL CHECK (kind IN ('OUTREACH','PROPOSAL')),
  body TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','APPROVED_READY','REJECTED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_outreach_drafts_lead ON outreach_drafts(lead_id, status);
