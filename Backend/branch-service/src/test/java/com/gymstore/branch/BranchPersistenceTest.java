package com.gymstore.branch;

import com.gymstore.branch.dto.request.BranchRequest;
import com.gymstore.branch.service.IBranchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
@Transactional
class BranchPersistenceTest {
    @Container @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");
    @Autowired IBranchService service;

    @Test void migratedSchemaSupportsBranchLifecycle() {
        var created = service.create(new BranchRequest(" hcm01 ", " HCM ", "Address", "0123456789", null, null, true));
        assertThat(created.id()).isPositive();
        assertThat(created.code()).isEqualTo("HCM01");
        assertThat(created.name()).isEqualTo("HCM");
        service.update(created.id(), new BranchRequest("HCM01", "Updated", "New address", "0123456789", "Manager", "manager@example.com", true));
        service.setActive(created.id(), false);
        assertThat(service.list()).singleElement().satisfies(branch -> {
            assertThat(branch.name()).isEqualTo("Updated");
            assertThat(branch.active()).isFalse();
            assertThat(branch.managerName()).isEqualTo("Manager");
        });
        assertThat(service.get(created.id()).address()).isEqualTo("New address");
        service.delete(created.id());
        assertThat(service.list()).isEmpty();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.get(created.id()))
                .isInstanceOf(com.gymstore.common.exception.ResourceNotFoundException.class);
    }
}
