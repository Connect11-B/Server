package com.connect11.server.domain.item.controller;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.connect11.server.domain.file.entity.FileType;
import com.connect11.server.domain.file.entity.StoredFile;
import com.connect11.server.domain.file.repository.StoredFileRepository;
import com.connect11.server.domain.user.entity.User;
import com.connect11.server.domain.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PublicItemApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private StoredFileRepository fileRepository;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private Long publicItemId;
    private Long hiddenItemId;
    private User applicant;

    @BeforeEach
    void seedItems() {
        jdbcTemplate.update("delete from rentals");
        jdbcTemplate.update("delete from items");
        insertItem("ST-001", "Blue Vest", "기타", "ACTIVE");
        insertItem("ST-002", "Science Kit", "실습장비", "ACTIVE");
        insertItem("ST-003", "Blue Notebook", "실습장비", "ACTIVE");
        insertItem("ST-004", "Hidden Chair", "주변기기", "STOPPED");
        publicItemId = jdbcTemplate.queryForObject("select item_id from items where asset_code = ?", Long.class, "ST-001");
        hiddenItemId = jdbcTemplate.queryForObject("select item_id from items where asset_code = ?", Long.class, "ST-004");
    }

    @Test
    void 카테고리는_물품_유무와_관계없이_미리_정한_목록을_순서대로_공개한다() throws Exception {
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api.name").value("공개 물품 카테고리 조회"))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data", contains("전자기기", "주변기기", "촬영·음향", "실습장비", "기타")));
    }

    @Test
    void 비회원은_ACTIVE_물품의_공개_상세_계약을_조회할_수_있다() throws Exception {
        mockMvc.perform(get("/api/v1/items/{itemId}", publicItemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api.featureCode").value("ITEM_DETAIL"))
                .andExpect(jsonPath("$.data.itemId").value(publicItemId.intValue()))
                .andExpect(jsonPath("$.data.assetCode").value("ST-001"))
                .andExpect(jsonPath("$.data.name").value("Blue Vest"))
                .andExpect(jsonPath("$.data.category").value("기타"))
                .andExpect(jsonPath("$.data.operationStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.isRentable").value(true));
    }

    @Test
    void 예약기간은_수령일과_반납일을_포함해_대여불가로_판정한다() throws Exception {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        insertRental(publicItemId, today, today.plusDays(2), "PENDING");

        mockMvc.perform(get("/api/v1/items/{itemId}", publicItemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isRentable").value(false));

        jdbcTemplate.update("delete from rentals");
        insertRental(publicItemId, today.minusDays(2), today, "APPROVED");
        mockMvc.perform(get("/api/v1/items/{itemId}", publicItemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isRentable").value(false));
    }

    @Test
    void 예약기간과_오늘이_겹치지_않거나_종료된_대여상태이면_대여가능하다() throws Exception {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        insertRental(publicItemId, today.minusDays(2), today.minusDays(1), "APPROVED");
        mockMvc.perform(get("/api/v1/items/{itemId}", publicItemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isRentable").value(true));

        jdbcTemplate.update("delete from rentals");
        insertRental(publicItemId, today.plusDays(1), today.plusDays(2), "PENDING");
        mockMvc.perform(get("/api/v1/items/{itemId}", publicItemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isRentable").value(true));

        for (String terminalStatus : List.of("RETURNED", "REJECTED", "CANCELLED")) {
            jdbcTemplate.update("delete from rentals");
            insertRental(publicItemId, today, today, terminalStatus);
            mockMvc.perform(get("/api/v1/items/{itemId}", publicItemId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.isRentable").value(true));
        }
    }

    @Test
    void 대여중인_물품은_예정_반납일이_지나도_반납처리_전까지_대여불가하다() throws Exception {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        insertRental(publicItemId, today.minusDays(5), today.minusDays(1), "RENTED");

        mockMvc.perform(get("/api/v1/items/{itemId}", publicItemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isRentable").value(false));
    }

    @Test
    void 상세_조회는_잘못된_ID를_400으로_없는_물품과_비공개_물품을_같은_404로_숨긴다() throws Exception {
        mockMvc.perform(get("/api/v1/items/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/items/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.api.featureCode").value("ITEM_DETAIL"))
                .andExpect(jsonPath("$.error.code").value("ITEM_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/items/{itemId}", hiddenItemId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.api.featureCode").value("ITEM_DETAIL"))
                .andExpect(jsonPath("$.error.code").value("ITEM_NOT_FOUND"));
    }

    @Test
    void 공개_물품_검색은_이름과_자산코드를_대소문자_구분없이_찾는다() throws Exception {
        mockMvc.perform(get("/api/v1/items").param("query", " bLuE "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api.name").value("공개 물품 목록 조회"))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].name").value("Blue Vest"))
                .andExpect(jsonPath("$.data.items[1].name").value("Blue Notebook"));

        mockMvc.perform(get("/api/v1/items").param("query", "st-003"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].assetCode").value("ST-003"));
    }

    @Test
    void 물품_목록은_분류와_상태를_필터하고_cursor로_다음_페이지를_이어간다() throws Exception {
        MvcResult firstPage = mockMvc.perform(get("/api/v1/items")
                        .param("category", "실습장비")
                        .param("operationStatus", "ACTIVE")
                        .param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].name").value("Science Kit"))
                .andExpect(jsonPath("$.data.items[0].operationStatus").value("ACTIVE"))
                .andReturn();

        String cursor = OBJECT_MAPPER.readTree(firstPage.getResponse().getContentAsString())
                .path("data").path("nextCursor").asText();
        mockMvc.perform(get("/api/v1/items").param("category", "실습장비").param("pageSize", "1").param("cursor", cursor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].name").value("Blue Notebook"))
                .andExpect(jsonPath("$.data.nextCursor").isEmpty());

        mockMvc.perform(get("/api/v1/items").param("operationStatus", "INSPECTION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(0));
    }

    @Test
    void 등록된_카테고리에_공개_물품이_없으면_빈_목록을_반환한다() throws Exception {
        mockMvc.perform(get("/api/v1/items").param("category", "주변기기"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(0));
    }

    @Test
    void 목록에_없는_카테고리로_조회하면_400_INVALID_FILTER를_반환한다() throws Exception {
        mockMvc.perform(get("/api/v1/items").param("category", "미등록 분류"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_FILTER"));
    }

    @Test
    void 범위를_벗어난_요청_값은_명세된_400_오류를_반환한다() throws Exception {
        for (String pageSize : new String[]{"0", "101"}) {
            mockMvc.perform(get("/api/v1/items").param("pageSize", pageSize))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
        mockMvc.perform(get("/api/v1/items").param("query", "a".repeat(101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/items").param("operationStatus", "AVAILABLE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_FILTER"));
    }

    @Test
    void 잘못된_cursor는_400_INVALID_CURSOR를_반환한다() throws Exception {
        for (String cursor : new String[]{"invalid!", "AAAAAAAAAAA"}) {
            mockMvc.perform(get("/api/v1/items").param("cursor", cursor))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("INVALID_CURSOR"));
        }
    }

    private void insertItem(String assetCode, String name, String category, String status) {
        jdbcTemplate.update("insert into items (asset_code, name, category, operation_status) values (?, ?, ?, ?)",
                assetCode, name, category, status);
    }

    private void insertRental(long itemId, LocalDate pickupDate, LocalDate returnDate, String status) {
        if (applicant == null) {
            applicant = userRepository.saveAndFlush(
                    User.createStudent("item-test@example.edu", "test", "테스트", "8101"));
        }
        StoredFile signature = fileRepository.saveAndFlush(StoredFile.create(
                FileType.RENTAL_SIGNATURE, "signature.png", UUID.randomUUID() + ".png", 1L));
        jdbcTemplate.update("""
                insert into rentals (item_id, desired_pickup_date, expected_return_date, status, user_id,
                                     applicant_name, student_number, item_name, asset_code, purpose, created_at,
                                     signature_file_id)
                select item_id, ?, ?, ?, ?, ?, ?, name, asset_code, '수업', current_timestamp, ?
                from items where item_id = ?
                """, pickupDate, returnDate, status, applicant.getId(), applicant.getName(),
                applicant.getStudentNumber(), signature.getId(), itemId);
    }
}
