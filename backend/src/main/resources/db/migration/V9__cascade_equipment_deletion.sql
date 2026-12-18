ALTER TABLE recipe_equipment
    DROP CONSTRAINT recipe_equipment_equipment_id_fkey,
    ADD CONSTRAINT recipe_equipment_equipment_id_fkey
        FOREIGN KEY (equipment_id) REFERENCES equipment(id) ON DELETE CASCADE;
