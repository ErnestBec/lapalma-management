-- Impedir categorías duplicadas sin distinguir mayúsculas
-- ni espacios al inicio o al final.

CREATE UNIQUE INDEX ux_category_name_normalized
ON lapalma.category (LOWER(BTRIM(name)));