-- ============================================================================
-- Payment Tracker (Egypt) - Complete Supabase / PostgreSQL Schema
-- Run this script inside the Supabase SQL Editor.
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ----------------------------------------------------------------------------
-- 1. Devices Table (stores linked merchant / cashier Android devices)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.devices (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    device_name text NOT NULL,
    device_identifier text NOT NULL,
    last_seen_at timestamptz NOT NULL DEFAULT now(),
    is_online boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT devices_user_identifier_unique UNIQUE (user_id, device_identifier)
);

-- ----------------------------------------------------------------------------
-- 2. Source Apps Table (dynamic registry of wallets, banks, and InstaPay)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.source_apps (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    package_name text NOT NULL UNIQUE,
    display_name text NOT NULL,
    display_name_ar text NOT NULL DEFAULT '',
    type text NOT NULL CHECK (type IN ('wallet', 'bank', 'instapay')),
    parser_strategy text NOT NULL DEFAULT 'generic',
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now()
);

-- Seed initial Egyptian wallets, banks, and InstaPay
INSERT INTO public.source_apps (package_name, display_name, display_name_ar, type, parser_strategy, is_active)
VALUES
    ('com.vodafone.vodafonecash', 'Vodafone Cash', 'فودافون كاش', 'wallet', 'vodafone_cash', true),
    ('com.emeint.android.myservices', 'Ana Vodafone (Cash)', 'أنا فودافون كاش', 'wallet', 'vodafone_cash', true),
    ('com.egyptianbanks.instapay', 'InstaPay', 'إنستاباي', 'instapay', 'instapay', true),
    ('com.nbe.alahlionline', 'NBE AlAhly Mobile', 'الأهلي موبايل', 'bank', 'nbe_phonecash', true),
    ('com.nbe.phonecash', 'NBE PhoneCash', 'فون كاش الأهلي', 'wallet', 'nbe_phonecash', true),
    ('com.alahly.phonecash', 'AlAhly PhoneCash', 'فون كاش الأهلي', 'wallet', 'nbe_phonecash', true),
    ('com.cibeg.cibmobile', 'CIB Mobile Banking', 'البنك التجاري الدولي CIB', 'bank', 'generic', true),
    ('com.banquemisr.bmOnline', 'BM Online', 'بنك مصر', 'bank', 'generic', true),
    ('com.etisalat.etisalatcash', 'e& money / Etisalat Cash', 'اتصالات كاش', 'wallet', 'generic', true),
    ('com.orange.orangecash', 'Orange Cash', 'أورانج كاش', 'wallet', 'generic', true),
    ('com.te.we.wePay', 'WE Pay', 'وي باي', 'wallet', 'generic', true)
ON CONFLICT (package_name) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    display_name_ar = EXCLUDED.display_name_ar,
    type = EXCLUDED.type,
    parser_strategy = EXCLUDED.parser_strategy,
    is_active = EXCLUDED.is_active;

-- ----------------------------------------------------------------------------
-- 3. Transactions Table
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.transactions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    device_id uuid REFERENCES public.devices(id) ON DELETE SET NULL,
    source_app_id uuid REFERENCES public.source_apps(id) ON DELETE SET NULL,
    source_name text NOT NULL,
    amount numeric(14, 2) NOT NULL CHECK (amount >= 0),
    direction text NOT NULL CHECK (direction IN ('in', 'out')),
    currency text NOT NULL DEFAULT 'EGP',
    counterparty_name text,
    counterparty_phone text,
    reference_no text,
    balance_after numeric(14, 2),
    status text NOT NULL DEFAULT 'received' CHECK (status IN ('received', 'review', 'confirmed', 'ignored')),
    occurred_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    raw_text text NOT NULL,
    dedup_hash text NOT NULL UNIQUE
);

-- ----------------------------------------------------------------------------
-- 4. Team Members Table (Manager / Cashier access management)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.team_members (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    member_email text NOT NULL,
    member_name text NOT NULL,
    role text NOT NULL CHECK (role IN ('manager', 'cashier')),
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT team_owner_email_unique UNIQUE (owner_id, member_email)
);

-- ----------------------------------------------------------------------------
-- 5. Indexes
-- ----------------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_transactions_user_occurred
    ON public.transactions (user_id, occurred_at DESC);

CREATE INDEX IF NOT EXISTS idx_transactions_source_name
    ON public.transactions (source_name);

CREATE INDEX IF NOT EXISTS idx_transactions_user_status
    ON public.transactions (user_id, status);

CREATE INDEX IF NOT EXISTS idx_devices_user_id
    ON public.devices (user_id);

-- ----------------------------------------------------------------------------
-- 6. Daily Summary View (Africa/Cairo timezone)
-- ----------------------------------------------------------------------------
CREATE OR REPLACE VIEW public.daily_summary
WITH (security_invoker = true) AS
SELECT
    user_id,
    (occurred_at AT TIME ZONE 'Africa/Cairo')::date AS summary_date,
    source_name,
    COALESCE(SUM(CASE WHEN direction = 'in' AND status <> 'ignored' THEN amount ELSE 0 END), 0)::numeric(14, 2) AS total_in,
    COALESCE(SUM(CASE WHEN direction = 'out' AND status <> 'ignored' THEN amount ELSE 0 END), 0)::numeric(14, 2) AS total_out,
    COALESCE(SUM(
        CASE
            WHEN status = 'ignored' THEN 0
            WHEN direction = 'in' THEN amount
            ELSE -amount
        END
    ), 0)::numeric(14, 2) AS net_amount,
    COUNT(*) FILTER (WHERE status <> 'ignored') AS tx_count
FROM public.transactions
GROUP BY user_id, (occurred_at AT TIME ZONE 'Africa/Cairo')::date, source_name;

-- ----------------------------------------------------------------------------
-- 7. Row Level Security (RLS)
-- ----------------------------------------------------------------------------
ALTER TABLE public.devices ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.source_apps ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.team_members ENABLE ROW LEVEL SECURITY;

-- Devices policies
DROP POLICY IF EXISTS "Users can view own devices" ON public.devices;
CREATE POLICY "Users can view own devices"
    ON public.devices FOR SELECT
    USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can insert own devices" ON public.devices;
CREATE POLICY "Users can insert own devices"
    ON public.devices FOR INSERT
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can update own devices" ON public.devices;
CREATE POLICY "Users can update own devices"
    ON public.devices FOR UPDATE
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can delete own devices" ON public.devices;
CREATE POLICY "Users can delete own devices"
    ON public.devices FOR DELETE
    USING (auth.uid() = user_id);

-- Source apps policies (read-only for authenticated users; manage from Supabase Dashboard)
DROP POLICY IF EXISTS "Authenticated users can read active source apps" ON public.source_apps;
CREATE POLICY "Authenticated users can read active source apps"
    ON public.source_apps FOR SELECT
    TO authenticated
    USING (is_active = true);

-- Transactions policies
DROP POLICY IF EXISTS "Users can view own transactions" ON public.transactions;
CREATE POLICY "Users can view own transactions"
    ON public.transactions FOR SELECT
    USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can insert own transactions" ON public.transactions;
CREATE POLICY "Users can insert own transactions"
    ON public.transactions FOR INSERT
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can update own transactions" ON public.transactions;
CREATE POLICY "Users can update own transactions"
    ON public.transactions FOR UPDATE
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Users can delete own transactions" ON public.transactions;
CREATE POLICY "Users can delete own transactions"
    ON public.transactions FOR DELETE
    USING (auth.uid() = user_id);

-- Team members policies
DROP POLICY IF EXISTS "Owners manage own team" ON public.team_members;
CREATE POLICY "Owners manage own team"
    ON public.team_members FOR ALL
    USING (auth.uid() = owner_id)
    WITH CHECK (auth.uid() = owner_id);

-- ----------------------------------------------------------------------------
-- 8. Enable Supabase Realtime
-- ----------------------------------------------------------------------------
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_publication_tables
        WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'transactions'
    ) THEN
        ALTER PUBLICATION supabase_realtime ADD TABLE public.transactions;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_publication_tables
        WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'devices'
    ) THEN
        ALTER PUBLICATION supabase_realtime ADD TABLE public.devices;
    END IF;
END $$;
