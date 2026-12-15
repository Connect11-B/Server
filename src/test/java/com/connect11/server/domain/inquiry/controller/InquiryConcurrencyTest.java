package com.connect11.server.domain.inquiry.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.connect11.server.domain.auth.repository.RefreshSessionStore;
import com.connect11.server.domain.inquiry.entity.Inquiry;
import com.connect11.server.domain.inquiry.entity.InquiryStatus;
import com.connect11.server.domain.inquiry.repository.InquiryRepository;
import com.connect11.server.domain.user.entity.Role;
import com.connect11.server.global.security.JwtProvider;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InquiryConcurrencyTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private InquiryRepository inquiryRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private RefreshSessionStore sessionStore;

    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    private Long studentId;
    private Long itemId;

    @BeforeEach
    void seed() {
        when(sessionStore.isActive(any(), any())).thenReturn(true);
        jdbcTemplate.update("delete from inquiry_messages");
        jdbcTemplate.update("delete from inquiries");
        jdbcTemplate.update("delete from items");
        jdbcTemplate.update("delete from users");
        jdbcTemplate.update("insert into users (email, password_hash, name, student_number, role, status, created_at, updated_at) "
                + "values ('student@dgsw.hs.kr', 'hash', '학생', '1101', 'STUDENT', 'ACTIVE', current_timestamp, current_timestamp)");
        studentId = jdbcTemplate.queryForObject("select user_id from users where email = 'student@dgsw.hs.kr'", Long.class);
        jdbcTemplate.update("insert into items (asset_code, name, category, operation_status) "
                + "values ('ITEM-001', '공학용 계산기', '전자기기', 'ACTIVE')");
        itemId = jdbcTemplate.queryForObject("select item_id from items where asset_code = 'ITEM-001'", Long.class);
    }

    @AfterEach
    void cleanUp() {
        executor.shutdownNow();
        jdbcTemplate.update("delete from inquiry_messages");
        jdbcTemplate.update("delete from inquiries");
    }

    @Test
    void 상태_변경이_진행_중이면_메시지_등록은_기다렸다가_종료된_문의로_거절된다() throws Exception {
        UUID inquiryId = UUID.fromString(createInquiry());
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);

        Future<?> closing = executor.submit(() -> transactionTemplate.executeWithoutResult(status -> {
            Inquiry inquiry = inquiryRepository.findByIdForUpdate(inquiryId).orElseThrow();
            locked.countDown();
            await(release);
            inquiry.changeStatus(InquiryStatus.CLOSED, LocalDateTime.now());
        }));
        assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();

        Future<MvcResult> messaging = executor.submit(() -> mockMvc.perform(
                        post("/api/v1/inquiries/{id}/messages", inquiryId)
                                .header("Authorization", student())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"content\":\"추가 질문\"}"))
                .andReturn());

        Thread.sleep(300);
        assertThat(messaging.isDone()).isFalse();

        release.countDown();
        closing.get(5, TimeUnit.SECONDS);
        MvcResult result = messaging.get(5, TimeUnit.SECONDS);

        assertThat(result.getResponse().getStatus()).isEqualTo(409);
        assertThat(JsonPath.<String>read(result.getResponse().getContentAsString(), "$.error.code"))
                .isEqualTo("INQUIRY_CLOSED");
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from inquiry_messages", Integer.class)).isEqualTo(1);
    }

    private String createInquiry() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/inquiries")
                        .header("Authorization", student())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":%d,\"content\":\"첫 질문\"}".formatted(itemId)))
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.inquiryId");
    }

    private String student() {
        return "Bearer " + jwtProvider.createAccessToken(studentId, Role.STUDENT, "student-session");
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
