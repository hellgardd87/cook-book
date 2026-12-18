package ru.kultishov.cookbook.equipment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface EquipmentRepository extends JpaRepository<Equipment, Integer> {
    boolean existsByName(String name);

    @Modifying
    @Query("delete from Equipment equipment where equipment.id = :id")
    void deleteEntryById(@Param("id") int id);
}
