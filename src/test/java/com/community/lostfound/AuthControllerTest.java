package com.community.lostfound;

import com.community.lostfound.config.SecurityConfig;
import com.community.lostfound.controller.AuthController;
import com.community.lostfound.entity.AppUser;
import com.community.lostfound.repository.AppUserRepository;
import com.community.lostfound.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Optional;
import com.community.lostfound.controller.LostReportController;
import com.community.lostfound.entity.LostReport;
import com.community.lostfound.repository.LostReportRepository;
import com.community.lostfound.service.LostReportService;
import org.springframework.data.domain.Sort;
import java.util.List;
import com.community.lostfound.controller.FoundItemController;
import com.community.lostfound.security.CustomUserDetailsService;
import com.community.lostfound.service.FoundItemService;
import org.springframework.mock.web.MockHttpSession;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {AuthController.class, FoundItemController.class, LostReportController.class}, properties = {
        "spring.config.name=signup-test", "logging.level.root=ERROR"
})
@Import({AuthService.class, SecurityConfig.class, CustomUserDetailsService.class, LostReportService.class})
class AuthControllerTest {
    private static final String BODY = """
            {"name":" Sam ","email":" Sam@Example.COM ","password":"test-only-123"}
            """;
    private static final String EMAIL = "sam@example.com";

    @Autowired MockMvc mvc;
    @Autowired PasswordEncoder encoder;
    @MockitoBean AppUserRepository users;

    @MockitoBean FoundItemService items;
    @MockitoBean LostReportRepository reports;

    @Test
    void bothFormsRejectUnknownCategoriesAndLocationsBeforeSaving() throws Exception {
        String lost = """
                {"category":"Keys","location":"Lobby","lostDate":"2024-01-01","privateDetail":"blue tag"}
                """;
        String found = lost.replace("lostDate", "foundDate").replace("privateDetail", "description");
        for (String field : List.of("Keys", "Lobby")) {
            mvc.perform(post("/api/lost-reports").with(user(EMAIL).roles("RESIDENT")).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content(lost.replace(field, "Unknown")))
                    .andExpect(status().isBadRequest());
            mvc.perform(post("/api/found-items").with(user("desk").roles("FRONT_DESK")).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content(found.replace(field, "Unknown")))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(reports, items);
    }

    @Test
    void reportOwnershipComesFromSessionAndStaysPrivate() throws Exception {
        var resident = new AppUser("Sam", EMAIL, "unused", AppUser.Role.RESIDENT);
        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(resident));
        when(reports.save(any(LostReport.class))).thenAnswer(call -> {
            LostReport report = call.getArgument(0);
            assertEquals(resident, report.getResident());
            return report;
        });
        String body = """
                {"category":"Keys","location":"Lobby","lostDate":"2024-01-01","privateDetail":"blue tag"}
                """;
        mvc.perform(post("/api/lost-reports").with(user(EMAIL).roles("RESIDENT")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("Keys"))
                .andExpect(jsonPath("$.privateDetail").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.resident").doesNotHaveJsonPath());
        mvc.perform(post("/api/lost-reports").with(user(EMAIL).roles("RESIDENT")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body.replace("}", ",\"resident_id\":99}")))
                .andExpect(status().isBadRequest());
        verify(reports).save(any());
    }

    @Test
    void staffCanListLegacyReportsButCannotCreateForResidents() throws Exception {
        var legacy = mock(LostReport.class);
        when(legacy.getCategory()).thenReturn("Legacy");
        when(reports.findAll(Sort.by(Sort.Direction.DESC, "id"))).thenReturn(List.of(legacy));
        mvc.perform(get("/api/lost-reports").with(user("desk").roles("FRONT_DESK")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("Legacy"));
        mvc.perform(post("/api/lost-reports").with(user("desk").roles("FRONT_DESK")).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void residentsCannotUseStaffOperations() throws Exception {
        var resident = user(EMAIL).roles("RESIDENT");
        mvc.perform(get("/api/found-items").with(resident)).andExpect(status().isForbidden());
        mvc.perform(post("/api/lost-reports/1/matches/approve").with(resident).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/lost-reports/1/pickup").with(resident).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/lost-reports").with(resident)).andExpect(status().isForbidden());
    }


    @Test
    void requiresCsrfForAllAuthPosts() throws Exception {
        for (String endpoint : new String[]{"signup", "login", "logout"}) {
            mvc.perform(post("/api/auth/" + endpoint)).andExpect(status().isForbidden());
        }
        verifyNoInteractions(users);
    }

    @Test
    void loginFailureReturnsUnauthorized() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf())
                        .param("email", EMAIL).param("password", "invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginAndLogoutUseSessionTokens() throws Exception {
        var resident = new AppUser("Sam", EMAIL, encoder.encode("test-only-123"), AppUser.Role.RESIDENT);
        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(resident));
        var session = new MockHttpSession();
        var before = sessionInfo(session, false);
        assertNull(before.name());
        mvc.perform(post("/api/auth/login").session(session)
                        .header(before.csrfHeaderName(), before.csrfToken())
                        .param("email", EMAIL).param("password", "test-only-123"))
                .andExpect(status().isNoContent());

        var after = sessionInfo(session, true);
        assertEquals("Sam", after.name());
        assertEquals(EMAIL, after.email());
        assertEquals("RESIDENT", after.role());
        mvc.perform(get("/api/lost-reports").session(session)).andExpect(status().isOk());
        verify(reports).findByResidentOrderByIdDesc(resident);
        verify(reports, never()).findAll(any(Sort.class));
        mvc.perform(post("/api/auth/logout").session(session)
                        .header(after.csrfHeaderName(), after.csrfToken()))
                .andExpect(status().isNoContent());
        assertTrue(session.isInvalid());
    }

    private AuthController.SessionResponse sessionInfo(MockHttpSession session, boolean authenticated)
            throws Exception {
        var response = mvc.perform(get("/api/auth/session").session(session))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.authenticated").value(authenticated))
                .andExpect(jsonPath("$.csrfToken").isNotEmpty())
                .andReturn().getResponse();
        return new tools.jackson.databind.ObjectMapper().readValue(
                response.getContentAsByteArray(), AuthController.SessionResponse.class);
    }

    @Test
    void protectsBusinessRoutesAndDeniesUnknownPaths() throws Exception {
        mvc.perform(get("/api/found-items")).andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(header().doesNotExist("WWW-Authenticate"));
        mvc.perform(get("/api/lost-reports/1/matches").with(user("resident").roles("RESIDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/unknown").with(user("desk").roles("FRONT_DESK")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/found-items").with(user("desk").roles("FRONT_DESK")))
                .andExpect(status().isOk());
    }

    private ResultActions signup(String body) throws Exception {
        return mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void createsResidentAndReturnsOnlyPublicFields() throws Exception {
        when(users.saveAndFlush(any(AppUser.class))).thenAnswer(call -> {
            AppUser user = call.getArgument(0);
            assertTrue(encoder.matches("test-only-123", user.getPasswordHash()));
            return user;
        });
        signup(BODY).andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Sam"))
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.role").value("RESIDENT"))
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.passwordHash").doesNotHaveJsonPath());
    }

    @Test
    void rejectsInvalidInputAndClientRoles() throws Exception {
        signup(BODY.replace(" Sam ", " ")).andExpect(status().isBadRequest());
        signup(BODY.replace("@", "")).andExpect(status().isBadRequest());
        signup(BODY.replace("test-only-123", "short")).andExpect(status().isBadRequest());
        signup(BODY.replace("test-only-123", "\u00e9".repeat(37))).andExpect(status().isBadRequest());
        signup(BODY.replace("}", ",\"role\":\"FRONT_DESK\"}")).andExpect(status().isBadRequest());
        verifyNoInteractions(users);
    }

    @Test
    void rejectsExistingEmail() throws Exception {
        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(mock(AppUser.class)));
        signup(BODY).andExpect(status().isConflict());
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void handlesConcurrentDuplicate() throws Exception {
        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty())
                .thenReturn(Optional.of(mock(AppUser.class)));
        when(users.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));
        signup(BODY).andExpect(status().isConflict());
    }
}



