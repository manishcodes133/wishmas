-- V1: Baseline.
-- Establishes shared database conventions only; business tables arrive in later phases
-- (see docs/DATABASE_DESIGN.md). NEVER edit this file once applied: add V2__..., V3__... instead.

-- Keeps updated_at correct for writes that bypass JPA (manual SQL, bulk updates, other services).
-- Attach to a table with:
--   CREATE TRIGGER trg_<table>_updated_at BEFORE UPDATE ON <table>
--       FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE OR REPLACE FUNCTION set_updated_at()
    RETURNS TRIGGER
    LANGUAGE plpgsql
AS
$$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

COMMENT ON FUNCTION set_updated_at() IS 'Trigger function: sets updated_at to now() on UPDATE.';
