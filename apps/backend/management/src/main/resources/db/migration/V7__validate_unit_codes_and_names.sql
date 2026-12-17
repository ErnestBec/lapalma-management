-- S0-02: impedir códigos y nombres de unidades vacíos.

ALTER TABLE lapalma.unit
    ADD CONSTRAINT ck_unit_code_not_blank
        CHECK (LENGTH(BTRIM(code)) > 0),
    ADD CONSTRAINT ck_unit_name_not_blank
        CHECK (LENGTH(BTRIM(name)) > 0);

-- S0-02: Impedir códigos duplicados sin distinguir
-- mayúsculas, minúsculas o espacios extremos

CREATE UNIQUE INDEX ux_unit_code_normalized
ON lapalma.unit (LOWER(BTRIM(code)));