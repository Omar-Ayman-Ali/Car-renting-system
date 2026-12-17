-- V3: controlled schema update on a table that already has data.
-- Adds car.mileage. Existing rows get the default (0), so nothing is lost,
-- and the CHECK stops negative values. Car.java has the matching field.

-- IF NOT EXISTS: a database first built by Hibernate (-Dschema.mode=hibernate) may already have it.
ALTER TABLE car
    ADD COLUMN IF NOT EXISTS mileage INTEGER NOT NULL DEFAULT 0;

ALTER TABLE car
    ADD CONSTRAINT ck_car_mileage CHECK (mileage >= 0);
