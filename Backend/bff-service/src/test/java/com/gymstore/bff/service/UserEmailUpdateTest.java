package com.gymstore.bff.service;

import com.gymstore.bff.dao.AppUserDao;
import com.gymstore.bff.dto.request.AdminUpdateUserRequest;
import com.gymstore.bff.dto.request.UpdateProfileRequest;
import com.gymstore.bff.dto.response.UserAccountDto;
import com.gymstore.bff.enums.UserRole;
import com.gymstore.bff.mapper.UserMapper;
import com.gymstore.bff.service.impl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.Map;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class UserEmailUpdateTest {
    final AppUserDao dao = mock(AppUserDao.class);
    final KeycloakUserService keycloak = mock(KeycloakUserService.class);
    final UserServiceImpl service = new UserServiceImpl(keycloak, dao, mock(UserMapper.class));
    final UserAccountDto existing = new UserAccountDto("owner", "owner", "owner@example.com", "Owner", "123", UserRole.CUSTOMER, "ACTIVE", null, "Address", null);
    @BeforeEach void setup() { when(dao.findById("owner")).thenReturn(Optional.of(existing)); }
    void allowUpdate() { when(dao.update(eq("owner"), any(), any(), any(), any(), any(), any())).thenReturn(true); }

    @Test void profileKeepsOwnEmailIncludingCaseAndWhitespaceVariants() {
        allowUpdate();
        var result = service.updateProfile("owner", Map.of(), new UpdateProfileRequest("Updated", " OWNER@EXAMPLE.COM ", null, null, null));
        assertThat(result.email()).isEqualTo(existing.email());
        verify(dao, never()).existsByEmailExcludingId(any(), any());
        verify(dao).update("owner", "Updated", existing.email(), "123", "CUSTOMER", "Address", null);
    }
    @Test void adminCanSaveWithoutChangingEmail() {
        allowUpdate();
        service.update("owner", new AdminUpdateUserRequest("Updated", existing.email(), "123", UserRole.CUSTOMER, "Address"));
        verify(dao, never()).existsByEmailExcludingId(any(), any());
    }
    @Test void anotherAccountsEmailIsStillRejected() {
        when(dao.existsByEmailExcludingId("other@example.com", "owner")).thenReturn(true);
        assertThatThrownBy(() -> service.updateProfile("owner", Map.of(), new UpdateProfileRequest("Updated", "other@example.com", null, null, null)))
                .isInstanceOf(IllegalStateException.class);
        verify(dao, never()).update(any(), any(), any(), any(), any(), any(), any());
        verifyNoInteractions(keycloak);
    }
    @Test void changedAvailableEmailIsCheckedAndSaved() {
        allowUpdate();
        var result = service.updateProfile("owner", Map.of(), new UpdateProfileRequest("Updated", "new@example.com", null, null, null));
        verify(dao).existsByEmailExcludingId("new@example.com", "owner");
        assertThat(result.email()).isEqualTo("new@example.com");
    }
}
