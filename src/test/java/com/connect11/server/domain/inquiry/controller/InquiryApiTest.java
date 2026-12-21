package com.connect11.server.domain.inquiry.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.connect11.server.domain.auth.repository.RefreshSessionStore;
import com.connect11.server.domain.inquiry.entity.Inquiry;
import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.user.entity.Role;
import com.connect11.server.domain.user.entity.User;
import com.connect11.server.global.security.JwtProvider;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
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
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InquiryApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private RefreshSessionStore sessionStore;

    private Long studentId;
    private Long otherStudentId;
    private Long adminId;
    private Long itemId;
    private Long hiddenItemId;

    @BeforeEach
    void seed() {
        when(sessionStore.isActive(any(), any())).thenReturn(true);
        jdbcTemplate.update("delete from inquiry_messages");
        jdbcTemplate.update("delete from inquiries");
        jdbcTemplate.update("delete from items");
        jdbcTemplate.update("delete from users");
        studentId = insertUser("student@dgsw.hs.kr", "학생", "1101", "STUDENT");
        otherStudentId = insertUser("other@dgsw.hs.kr", "다른학생", "1102", "STUDENT");
        adminId = insertUser("admin@dgsw.hs.kr", "관리자", "ADMIN-1", "ADMIN");
        itemId = insertItem("ITEM-001", "공학용 계산기", "전자기기", "ACTIVE");
        hiddenItemId = insertItem("ITEM-002", "수리 중 계산기", "전자기기", "INSPECTION");
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("delete from inquiry_messages");
        jdbcTemplate.update("delete from inquiries");
    }

    @Test
    void 학생이_문의를_생성하면_201과_첫_메시지를_포함한_상세를_반환한다() throws Exception {
        mockMvc.perform(post("/api/v1/inquiries")
                        .header("Authorization", student())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":%d,\"title\":\" 수령 시간 문의 \",\"content\":\"언제 받을 수 있나요?\"}"
                                .formatted(itemId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.api.featureCode").value("INQUIRY_CREATE"))
                .andExpect(jsonPath("$.data.inquiryId").isString())
                .andExpect(jsonPath("$.data.itemId").value(itemId))
                .andExpect(jsonPath("$.data.rentalId").doesNotExist())
                .andExpect(jsonPath("$.data.title").value("수령 시간 문의"))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.messages", hasSize(1)))
                .andExpect(jsonPath("$.data.messages[0].senderId").value(studentId))
                .andExpect(jsonPath("$.data.messages[0].content").value("언제 받을 수 있나요?"));
    }

    @Test
    void 생성_요청_검증() throws Exception {
        createRequest(student(), "{\"itemId\":%d}".formatted(itemId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        createRequest(student(), "{\"itemId\":%d,\"rentalId\":1,\"content\":\"질문\"}".formatted(itemId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        createRequest(student(), "{\"itemId\":%d,\"content\":\"%s\"}".formatted(itemId, "가".repeat(5001)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 없거나_공개되지_않은_물품이면_404_ITEM_NOT_FOUND() throws Exception {
        createRequest(student(), "{\"itemId\":999999,\"content\":\"질문\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("ITEM_NOT_FOUND"));
        createRequest(student(), "{\"itemId\":%d,\"content\":\"질문\"}".formatted(hiddenItemId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("ITEM_NOT_FOUND"));
    }

    @Test
    void 문의_생성은_학생만_할_수_있다() throws Exception {
        createRequest(admin(), "{\"itemId\":%d,\"content\":\"질문\"}".formatted(itemId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        mockMvc.perform(post("/api/v1/inquiries").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 내_목록은_본인_문의만_최신순으로_상태_필터와_함께_반환한다() throws Exception {
        String first = createInquiry(student(), "첫 문의");
        String second = createInquiry(student(), "두 번째 문의");
        createInquiry(other(), "다른 학생 문의");
        changeStatus(student(), first, "CLOSED");

        mockMvc.perform(get("/api/v1/inquiries/me").header("Authorization", student()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api.featureCode").value("MY_INQUIRY_LIST"))
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.items[0].inquiryId").value(second))
                .andExpect(jsonPath("$.data.items[1].inquiryId").value(first))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(20));

        mockMvc.perform(get("/api/v1/inquiries/me").param("status", "CLOSED").header("Authorization", student()))
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].inquiryId").value(first));
    }

    @Test
    void 내_목록_쿼리_검증() throws Exception {
        mockMvc.perform(get("/api/v1/inquiries/me").param("status", "WAITING").header("Authorization", student()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INQUIRY_STATUS_INVALID"));
        mockMvc.perform(get("/api/v1/inquiries/me").param("size", "101").header("Authorization", student()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/inquiries/me").param("page", "-1").header("Authorization", student()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/inquiries/me").header("Authorization", admin()))
                .andExpect(status().isForbidden());
    }

    @Test
    void 상세는_작성자와_관리자만_볼_수_있다() throws Exception {
        String id = createInquiry(student(), "문의");

        mockMvc.perform(get("/api/v1/inquiries/" + id).header("Authorization", student()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api.featureCode").value("INQUIRY_DETAIL"))
                .andExpect(jsonPath("$.data.messages", hasSize(1)));
        mockMvc.perform(get("/api/v1/inquiries/" + id).header("Authorization", admin()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/inquiries/" + id).header("Authorization", other()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.api.featureCode").value("INQUIRY_DETAIL"))
                .andExpect(jsonPath("$.error.code").value("INQUIRY_ACCESS_DENIED"));
    }

    @Test
    void 상세_조회_오류() throws Exception {
        mockMvc.perform(get("/api/v1/inquiries/550e8400-e29b-41d4-a716-446655440000").header("Authorization", admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("INQUIRY_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/inquiries/not-a-uuid").header("Authorization", admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 작성자와_관리자는_메시지를_주고받는다() throws Exception {
        String id = createInquiry(student(), "문의");

        addMessage(admin(), id, "{\"content\":\"3시에 오세요.\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.api.featureCode").value("INQUIRY_MESSAGE_CREATE"))
                .andExpect(jsonPath("$.data.inquiryId").value(id))
                .andExpect(jsonPath("$.data.senderId").value(adminId))
                .andExpect(jsonPath("$.data.messageId").isNumber());
        addMessage(student(), id, "{\"content\":\"감사합니다.\"}")
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/inquiries/" + id).header("Authorization", student()))
                .andExpect(jsonPath("$.data.messages", hasSize(3)))
                .andExpect(jsonPath("$.data.messages[1].content").value("3시에 오세요."))
                .andExpect(jsonPath("$.data.messages[2].senderId").value(studentId));
    }

    @Test
    void 메시지_등록_오류() throws Exception {
        String id = createInquiry(student(), "문의");

        addMessage(other(), id, "{\"content\":\"끼어들기\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        addMessage(student(), id, "{\"content\":\"   \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INQUIRY_CONTENT_INVALID"));
        addMessage(student(), id, "{\"content\":\"%s\"}".formatted("a".repeat(5001)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INQUIRY_CONTENT_INVALID"));
        addMessage(student(), id, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        addMessage(student(), "550e8400-e29b-41d4-a716-446655440000", "{\"content\":\"질문\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("INQUIRY_NOT_FOUND"));

        changeStatus(admin(), id, "CLOSED");
        addMessage(admin(), id, "{\"content\":\"추가 답변\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INQUIRY_CLOSED"));
    }

    @Test
    void 상태는_작성자와_관리자가_양방향으로_바꿀_수_있다() throws Exception {
        String id = createInquiry(student(), "문의");

        mockMvc.perform(patch("/api/v1/inquiries/" + id + "/status")
                        .header("Authorization", student())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api.featureCode").value("INQUIRY_STATUS_UPDATE"))
                .andExpect(jsonPath("$.data.inquiryId").value(id))
                .andExpect(jsonPath("$.data.status").value("CLOSED"))
                .andExpect(jsonPath("$.data.updatedAt").isString());
        changeStatus(admin(), id, "OPEN");
        changeStatus(student(), id, "CLOSED");
        changeStatus(student(), id, "OPEN");
    }

    @Test
    void 상태_변경_오류() throws Exception {
        String id = createInquiry(student(), "문의");

        statusRequest(other(), id, "{\"status\":\"CLOSED\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("INQUIRY_ACCESS_DENIED"));
        statusRequest(student(), id, "{\"status\":\"OPEN\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INQUIRY_STATUS_CONFLICT"));
        statusRequest(student(), id, "{\"status\":\"DONE\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        statusRequest(student(), id, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 관리자_목록은_OPEN을_먼저_최근_대화순으로_작성자_정보와_함께_반환한다() throws Exception {
        String closed = createInquiry(student(), "종료될 문의");
        String older = createInquiry(student(), "오래된 문의");
        String newer = createInquiry(other(), "새 문의");
        changeStatus(admin(), closed, "CLOSED");
        addMessage(student(), older, "{\"content\":\"추가 질문\"}").andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/admin/inquiries").header("Authorization", admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api.featureCode").value("ADMIN_INQUIRY_LIST"))
                .andExpect(jsonPath("$.data.items", hasSize(3)))
                .andExpect(jsonPath("$.data.items[0].inquiryId").value(older))
                .andExpect(jsonPath("$.data.items[1].inquiryId").value(newer))
                .andExpect(jsonPath("$.data.items[2].inquiryId").value(closed))
                .andExpect(jsonPath("$.data.items[0].authorName").value("학생"))
                .andExpect(jsonPath("$.data.items[0].studentNumber").value("1101"))
                .andExpect(jsonPath("$.data.items[0].email").doesNotExist());

        mockMvc.perform(get("/api/v1/admin/inquiries").param("status", "CLOSED").param("itemCategory", "전자기기")
                        .header("Authorization", admin()))
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].inquiryId").value(closed));

        mockMvc.perform(get("/api/v1/admin/inquiries").param("itemCategory", "기타")
                        .header("Authorization", admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)));
    }

    @Test
    @Transactional
    void 관리자_목록은_시작일이나_종료일만_지정해도_경계일과_전체_건수를_반영한다() throws Exception {
        LocalDate boundary = LocalDate.of(2026, 12, 10);
        User author = entityManager.getReference(User.class, studentId);
        Item item = entityManager.getReference(Item.class, itemId);
        // JVM 시간대와 무관하게 조회 조건과 같은 Hibernate 시간대 설정으로 자정 데이터를 저장한다.
        for (int offset = -1; offset <= 1; offset++) {
            LocalDate date = boundary.plusDays(offset);
            entityManager.persist(Inquiry.open(author, item, date.toString(), date.atStartOfDay()));
        }
        entityManager.flush();
        entityManager.clear();

        // 첫 페이지를 채워 목록 쿼리와 count 쿼리가 모두 실행되도록 한다.
        mockMvc.perform(get("/api/v1/admin/inquiries").header("Authorization", admin())
                        .param("from", boundary.toString()).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].title").value("2026-12-11"))
                .andExpect(jsonPath("$.data.totalElements").value(2));
        mockMvc.perform(get("/api/v1/admin/inquiries").header("Authorization", admin())
                        .param("to", boundary.toString()).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].title").value("2026-12-10"))
                .andExpect(jsonPath("$.data.totalElements").value(2));
    }

    @Test
    void 관리자_목록_필터_검증() throws Exception {
        createInquiry(student(), "문의");
        String today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).toString();

        mockMvc.perform(get("/api/v1/admin/inquiries").param("from", today).param("to", today)
                        .header("Authorization", admin()))
                .andExpect(jsonPath("$.data.items", hasSize(1)));
        mockMvc.perform(get("/api/v1/admin/inquiries").param("from", "2026-12-10").param("to", "2026-12-01")
                        .header("Authorization", admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("DATE_RANGE_INVALID"));
        mockMvc.perform(get("/api/v1/admin/inquiries").param("itemCategory", "없는분류")
                        .header("Authorization", admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INQUIRY_CATEGORY_INVALID"));
        mockMvc.perform(get("/api/v1/admin/inquiries").param("status", "open")
                        .header("Authorization", admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INQUIRY_STATUS_INVALID"));
        mockMvc.perform(get("/api/v1/admin/inquiries").param("from", "12-10")
                        .header("Authorization", admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/admin/inquiries").header("Authorization", student()))
                .andExpect(status().isForbidden());
    }

    private org.springframework.test.web.servlet.ResultActions createRequest(String token, String body)
            throws Exception {
        return mockMvc.perform(post("/api/v1/inquiries")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String createInquiry(String token, String title) throws Exception {
        String body = createRequest(token, "{\"itemId\":%d,\"title\":\"%s\",\"content\":\"질문\"}".formatted(itemId, title))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Thread.sleep(5);
        return JsonPath.read(body, "$.data.inquiryId");
    }

    private org.springframework.test.web.servlet.ResultActions addMessage(String token, String id, String body)
            throws Exception {
        org.springframework.test.web.servlet.ResultActions result = mockMvc.perform(
                post("/api/v1/inquiries/" + id + "/messages")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body));
        Thread.sleep(5);
        return result;
    }

    private org.springframework.test.web.servlet.ResultActions statusRequest(String token, String id, String body)
            throws Exception {
        return mockMvc.perform(patch("/api/v1/inquiries/" + id + "/status")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private void changeStatus(String token, String id, String status) throws Exception {
        statusRequest(token, id, "{\"status\":\"%s\"}".formatted(status)).andExpect(status().isOk());
        Thread.sleep(5);
    }

    private Long insertUser(String email, String name, String studentNumber, String role) {
        jdbcTemplate.update("insert into users (email, password_hash, name, student_number, role, status, created_at, updated_at) "
                        + "values (?, 'hash', ?, ?, ?, 'ACTIVE', current_timestamp, current_timestamp)",
                email, name, studentNumber, role);
        return jdbcTemplate.queryForObject("select user_id from users where email = ?", Long.class, email);
    }

    private Long insertItem(String assetCode, String name, String category, String status) {
        jdbcTemplate.update("insert into items (asset_code, name, category, operation_status) values (?, ?, ?, ?)",
                assetCode, name, category, status);
        return jdbcTemplate.queryForObject("select item_id from items where asset_code = ?", Long.class, assetCode);
    }

    private String student() {
        return "Bearer " + jwtProvider.createAccessToken(studentId, Role.STUDENT, "student-session");
    }

    private String other() {
        return "Bearer " + jwtProvider.createAccessToken(otherStudentId, Role.STUDENT, "other-session");
    }

    private String admin() {
        return "Bearer " + jwtProvider.createAccessToken(adminId, Role.ADMIN, "admin-session");
    }
}
