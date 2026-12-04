CREATE TABLE IF NOT EXISTS sale_line_cost_basis(line TEXT PRIMARY KEY REFERENCES sale_lines(id), unit_numerator TEXT NOT NULL, unit_denominator TEXT NOT NULL);
CREATE TRIGGER IF NOT EXISTS sale_line_cost_immutable_update BEFORE UPDATE ON sale_line_cost_basis BEGIN SELECT RAISE(ABORT,'IMMUTABLE_VALIDATED_DATA'); END;
CREATE TRIGGER IF NOT EXISTS sale_line_cost_immutable_delete BEFORE DELETE ON sale_line_cost_basis BEGIN SELECT RAISE(ABORT,'IMMUTABLE_VALIDATED_DATA'); END;
CREATE INDEX IF NOT EXISTS sale_credit_daily ON sale_credit_notes(store,at);
