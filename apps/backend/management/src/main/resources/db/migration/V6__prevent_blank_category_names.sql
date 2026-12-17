-- S0-02: impedir categorías con nombres vacíos
-- o formados únicamente por espacios 

ALTER TABLE lapalma.category
ADD CONSTRAINT ck_category_name_not_blank
CHECK (LENGTH(BTRIM(name))>0);