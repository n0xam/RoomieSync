-- Existing duplicates keep their data and receive an explicit ID suffix.
DO $$
DECLARE item RECORD; candidate TEXT;
BEGIN
  FOR item IN SELECT id, name FROM (
    SELECT id, name, row_number() OVER (PARTITION BY lower(btrim(name)) ORDER BY id) AS position
    FROM households
  ) duplicates WHERE position > 1 ORDER BY id LOOP
    candidate := left(btrim(item.name), 170) || ' #' || item.id;
    WHILE EXISTS (SELECT 1 FROM households WHERE lower(btrim(name)) = lower(candidate)) LOOP
      candidate := candidate || '_';
    END LOOP;
    UPDATE households SET name = candidate WHERE id = item.id;
  END LOOP;
END $$;
CREATE UNIQUE INDEX households_unique_name ON households (lower(btrim(name)));
