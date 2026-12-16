package ru.kultishov.cookbook.stock;

import org.springframework.data.jpa.repository.JpaRepository;

interface StockRepository extends JpaRepository<Stock, Integer> {}
