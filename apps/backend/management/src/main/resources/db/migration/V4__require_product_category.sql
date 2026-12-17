-- S0-02: Todo producto debe pertenecer a una categoría.
-- Impide resgistrar productos sin category_id.

ALTER TABLE lapalma.product
    ALTER COLUMN category_id SET NOT NULL;
    