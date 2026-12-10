package com.gymstore.branch;

import com.gymstore.branch.config.SecurityConfig;
import com.gymstore.branch.controller.BranchController;
import com.gymstore.branch.service.IBranchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.*;

@WebMvcTest(BranchController.class)
@Import(SecurityConfig.class)
class BranchControllerTest {
    @Autowired MockMvc mvc;
    @MockBean IBranchService service;
    @MockBean JwtDecoder decoder;

    @Test void adminCanViewDetails() throws Exception {
        mvc.perform(get("/api/branches/12").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
        verify(service).get(12L);
    }

    @Test void adminCanDelete() throws Exception {
        mvc.perform(delete("/api/branches/12").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNoContent());
        verify(service).delete(12L);
    }

    @Test void staffAndCustomerCannotDelete() throws Exception {
        for (String role : new String[]{"ROLE_STAFF", "ROLE_CUSTOMER"}) {
            mvc.perform(delete("/api/branches/12").with(jwt().authorities(new SimpleGrantedAuthority(role))))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);
    }

    @Test void missingBranchReturnsNotFound() throws Exception {
        doThrow(new com.gymstore.common.exception.ResourceNotFoundException("Branch", 12L)).when(service).delete(12L);
        mvc.perform(delete("/api/branches/12").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNotFound());
    }

    @Test void anonymousCannotList() throws Exception {
        mvc.perform(get("/api/branches")).andExpect(status().isUnauthorized());
    }
    @Test void staffCannotManageBranches() throws Exception {
        mvc.perform(get("/api/branches").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }
    @Test void adminCanList() throws Exception {
        mvc.perform(get("/api/branches").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
        verify(service).list();
    }
    @Test void invalidCreateIsRejected() throws Exception {
        mvc.perform(post("/api/branches").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
    @Test void adminCanChangeStatus() throws Exception {
        mvc.perform(patch("/api/branches/12/status").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .contentType("application/json").content("{\"active\":false}"))
                .andExpect(status().isOk());
        verify(service).setActive(12L, false);
    }
}
