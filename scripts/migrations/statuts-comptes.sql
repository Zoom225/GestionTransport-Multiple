-- Migration additive. Les comptes existants conservent leurs identifiants et droits.
ALTER TABLE public.administrateurs
  ADD COLUMN IF NOT EXISTS statut_compte varchar(32) NOT NULL DEFAULT 'ACTIF'
    CHECK (statut_compte IN ('ACTIF', 'DESACTIVE', 'EN_ATTENTE_ACTIVATION')),
  ADD COLUMN IF NOT EXISTS version_session bigint NOT NULL DEFAULT 0;
ALTER TABLE public.voyageurs
  ADD COLUMN IF NOT EXISTS statut_compte varchar(32) NOT NULL DEFAULT 'ACTIF'
    CHECK (statut_compte IN ('ACTIF', 'DESACTIVE', 'EN_ATTENTE_ACTIVATION')),
  ADD COLUMN IF NOT EXISTS version_session bigint NOT NULL DEFAULT 0;
