package com.example.pocket_tamer.repository;

import com.example.pocket_tamer.model.TestEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestEntityRepository extends JpaRepository<TestEntity, Long> {
}