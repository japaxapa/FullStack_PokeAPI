package com.example.pocket_tamer;

import com.example.pocket_tamer.model.TestEntity;
import com.example.pocket_tamer.repository.TestEntityRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class TestEntityRepositoryTest {

    @Autowired
    private TestEntityRepository repository;

    @Test
    void canSaveAndRetrieveAnEntity() {
        TestEntity entity = new TestEntity();
        entity.setName("hello");
        TestEntity saved = repository.save(entity);

        assertThat(saved.getId()).isNotNull();
        assertThat(repository.findById(saved.getId()))
                .isPresent()
                .get()
                .extracting(TestEntity::getName)
                .isEqualTo("hello");
    }
}