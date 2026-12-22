package com.connect11.server.domain.user.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.connect11.server.domain.auth.repository.RefreshSessionStore;
import com.connect11.server.domain.user.entity.Role;
import com.connect11.server.domain.user.entity.User;
import com.connect11.server.domain.user.repository.UserRepository;
import com.connect11.server.global.security.JwtProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:users-me;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserApiTest {

    private static final String ME = "/api/v1/users/me";

    @Autowired private MockMvc mvc;
    @Autowired private JwtProvider jwt;
    @Autowired private UserRepository users;
    @MockitoBean private RefreshSessionStore sessions;

    private User student;

    @BeforeEach
    void setUp() {
        when(sessions.isActive(any(), any())).thenReturn(true);
        student = users.save(User.createStudent("me@school.kr", "hash", "1218황호철", "1218"));
    }

    @AfterEach
    void tearDown() {
        users.deleteAll();
    }

    @Test
    void 로그인한_학생은_가입할_때_적은_학번을_조회한다() throws Exception {
        mvc.perform(get(ME).header("Authorization", bearer(student.getId(), Role.STUDENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api.featureCode").value("MY_INFO"))
                .andExpect(jsonPath("$.data.studentNumber").value("1218"))
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mvc.perform(get(ME))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }

    @Test
    void 토큰의_회원이_없으면_401() throws Exception {
        mvc.perform(get(ME).header("Authorization", bearer(999_999L, Role.STUDENT)))
                .andExpect(status().isUnauthorized());
    }

    private String bearer(long id, Role role) {
        return "Bearer " + jwt.createAccessToken(id, role, "test-session-" + id);
    }
}
