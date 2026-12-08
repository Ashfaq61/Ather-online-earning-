-- AETHER business operations foundation (additive; safe for existing records)
CREATE TABLE IF NOT EXISTS business_products (
  id UUID PRIMARY KEY,
  title TEXT NOT NULL,
  description TEXT NOT NULL,
  price_cents INTEGER NOT NULL CHECK (price_cents BETWEEN 100 AND 1000000),
  currency CHAR(3) NOT NULL DEFAULT 'USD',
  checkout_url TEXT,
  status TEXT NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','APPROVED_READY','PUBLISHED','ARCHIVED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE IF NOT EXISTS business_leads (
  id UUID PRIMARY KEY,
  name TEXT NOT NULL,
  email TEXT NOT NULL,
  company TEXT NOT NULL DEFAULT '',
  source TEXT NOT NULL DEFAULT 'MANUAL',
  notes TEXT NOT NULL DEFAULT '',
  status TEXT NOT NULL DEFAULT 'NEW' CHECK (status IN ('NEW','CONTACTED','QUALIFIED','WON','LOST')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE IF NOT EXISTS marketing_drafts (
  id UUID PRIMARY KEY,
  platform TEXT NOT NULL CHECK (platform IN ('FACEBOOK','INSTAGRAM','LINKEDIN','X','PINTEREST','TIKTOK')),
  body TEXT NOT NULL,
  scheduled_at TIMESTAMPTZ,
  status TEXT NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','APPROVED_READY','PUBLISHED','REJECTED')),
  provider_post_id TEXT,
  published_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE IF NOT EXISTS business_orders (
  id UUID PRIMARY KEY,
  provider TEXT NOT NULL,
  provider_order_id TEXT NOT NULL,
  product_id UUID REFERENCES business_products(id),
  buyer_email TEXT NOT NULL,
  amount_cents INTEGER NOT NULL CHECK (amount_cents >= 0),
  currency CHAR(3) NOT NULL,
  payment_status TEXT NOT NULL DEFAULT 'PENDING' CHECK (payment_status IN ('PENDING','VERIFIED','REFUNDED','DISPUTED')),
  delivery_status TEXT NOT NULL DEFAULT 'NOT_DELIVERED' CHECK (delivery_status IN ('NOT_DELIVERED','READY','DELIVERED','FAILED')),
  verified_at TIMESTAMPTZ,
  delivered_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE(provider, provider_order_id)
);
CREATE INDEX IF NOT EXISTS idx_business_products_status ON business_products(status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_business_leads_status ON business_leads(status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_marketing_drafts_status ON marketing_drafts(status, scheduled_at);
CREATE INDEX IF NOT EXISTS idx_business_orders_payment ON business_orders(payment_status, created_at DESC);
