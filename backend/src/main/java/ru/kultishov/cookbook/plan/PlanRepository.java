package ru.kultishov.cookbook.plan;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

interface PlanRepository extends JpaRepository<PlanEntry, Integer> {
    @Query("select p from PlanEntry p order by p.createdAt, p.recipeId")
    List<PlanEntry> findAllInCreationOrder();
}
