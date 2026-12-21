package com.connect11.server.domain.item.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.connect11.server.domain.auth.repository.RefreshSessionStore;
import com.connect11.server.domain.user.entity.Role;
import com.connect11.server.global.security.JwtProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminItemApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private RefreshSessionStore sessionStore;

    private Long seedItemId;
    private Long hiddenItemId;

    @BeforeEach
    void seedItems() {
        when(sessionStore.isActive(any(), any())).thenReturn(true);
        jdbcTemplate.update("delete from items");
        jdbcTemplate.update("insert into items (asset_code, name, category, operation_status, description, storage_location, image_url) values (?, ?, ?, ?, ?, ?, ?)",
                "SEED-001", "기존 계산기", "전자기기", "ACTIVE", "기존 설명", "본관 1층", "https://example.edu/old.jpg");
        seedItemId = jdbcTemplate.queryForObject("select item_id from items where asset_code = ?", Long.class, "SEED-001");
        jdbcTemplate.update("insert into items (asset_code, name, category, operation_status) values (?, ?, ?, ?)",
                "HIDDEN-001", "수리 중 계산기", "전자기기", "INSPECTION");
        hiddenItemId = jdbcTemplate.queryForObject("select item_id from items where asset_code = ?", Long.class, "HIDDEN-001");
    }

    @Test
    void 관리자가_물품을_등록하면_201과_ACTIVE_상태를_반환한다() throws Exception {
        mockMvc.perform(post("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assetCode":"NEW-001","name":"공학용 계산기","category":"전자기기",
                                 "description":"공학용","storageLocation":"본관 2층","imageUrl":"https://example.edu/new.jpg"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.api.featureCode").value("ITEM_CREATE"))
                .andExpect(jsonPath("$.data.itemId").isNumber())
                .andExpect(jsonPath("$.data.assetCode").value("NEW-001"))
                .andExpect(jsonPath("$.data.operationStatus").value("ACTIVE"));
    }

    @Test
    void 등록은_관리자만_할_수_있다() throws Exception {
        mockMvc.perform(post("/api/v1/admin/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        mockMvc.perform(post("/api/v1/admin/items")
                        .header("Authorization", "Bearer " + jwtProvider.createAccessToken(1L, Role.STUDENT, "student-session"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void 등록_필수값이_없거나_분류가_등록되지_않으면_400이다() throws Exception {
        mockMvc.perform(post("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(post("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assetCode":"NEW-002","name":"계산기","category":"미등록 분류","storageLocation":"본관"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_CATEGORY"));
    }

    @Test
    void 물품이_하나도_없어도_등록된_카테고리면_첫_물품을_등록할_수_있다() throws Exception {
        jdbcTemplate.update("delete from items");

        mockMvc.perform(post("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assetCode":"FIRST-001","name":"카메라","category":"촬영·음향","storageLocation":"본관"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.category").value("촬영·음향"));
    }

    @Test
    void 관리번호가_중복되면_409를_반환한다() throws Exception {
        mockMvc.perform(post("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assetCode":"SEED-001","name":"중복 물품","category":"전자기기","storageLocation":"본관"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.api.featureCode").value("ITEM_CREATE"))
                .andExpect(jsonPath("$.error.code").value("ASSET_CODE_DUPLICATE"));
    }

    @Test
    void 관리자가_수정하면_허용된_필드와_수정_시각을_반환한다() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/items/{itemId}", seedItemId)
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"새 계산기","description":"상태 양호","storageLocation":"본관 3층",
                                 "imageUrl":"https://example.edu/updated.jpg"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api.featureCode").value("ITEM_UPDATE"))
                .andExpect(jsonPath("$.data.itemId").value(seedItemId.intValue()))
                .andExpect(jsonPath("$.data.name").value("새 계산기"))
                .andExpect(jsonPath("$.data.updatedAt").exists());

        mockMvc.perform(get("/api/v1/items/{itemId}", seedItemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").value("상태 양호"))
                .andExpect(jsonPath("$.data.storageLocation").value("본관 3층"))
                .andExpect(jsonPath("$.data.imageUrl").value("https://example.edu/updated.jpg"));
    }

    @Test
    void 존재하지_않는_물품을_수정하면_404를_반환한다() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/items/999999")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"없는 물품\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.api.featureCode").value("ITEM_UPDATE"))
                .andExpect(jsonPath("$.error.code").value("ITEM_NOT_FOUND"));
    }

    @Test
    void 이름과_보관위치에_공백만_입력하면_400을_반환한다() throws Exception {
        for (String body : new String[] {"{\"name\":\"   \"}", "{\"storageLocation\":\" \\t \"}"}) {
            mockMvc.perform(patch("/api/v1/admin/items/{itemId}", seedItemId)
                            .header("Authorization", adminToken())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    void 관리자는_숨김_물품까지_목록을_커서로_조회한다() throws Exception {
        MvcResult firstPage = mockMvc.perform(get("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api.featureCode").value("ADMIN_ITEM_LIST"))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].itemId").value(seedItemId.intValue()))
                .andExpect(jsonPath("$.data.items[0].operationStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.nextCursor").isNotEmpty())
                .andReturn();
        String cursor = new ObjectMapper().readTree(firstPage.getResponse().getContentAsString())
                .path("data").path("nextCursor").asText();

        mockMvc.perform(get("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .param("pageSize", "1")
                        .param("cursor", cursor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].itemId").value(hiddenItemId.intValue()))
                .andExpect(jsonPath("$.data.items[0].operationStatus").value("INSPECTION"))
                .andExpect(jsonPath("$.data.nextCursor").doesNotExist());
    }

    @Test
    void 관리자_목록은_검색과_상태_필터를_적용하고_빈결과는_빈목록을_반환한다() throws Exception {
        mockMvc.perform(get("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .param("query", "수리 중")
                        .param("category", "전자기기")
                        .param("operationStatus", "INSPECTION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].itemId").value(hiddenItemId.intValue()));

        mockMvc.perform(get("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .param("query", "없는 물품"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty())
                .andExpect(jsonPath("$.data.nextCursor").doesNotExist());
    }

    @Test
    void 관리자_목록은_잘못된_검색_필터_페이지값과_cursor를_거부한다() throws Exception {
        mockMvc.perform(get("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .param("query", "a".repeat(101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .param("pageSize", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .param("category", "없는 분류"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_FILTER"));

        mockMvc.perform(get("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .param("operationStatus", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_FILTER"));

        mockMvc.perform(get("/api/v1/admin/items")
                        .header("Authorization", adminToken())
                        .param("cursor", "invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_CURSOR"));
    }

    @Test
    void 관리자_목록은_관리자만_접근할_수_있다() throws Exception {
        mockMvc.perform(get("/api/v1/admin/items"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        mockMvc.perform(get("/api/v1/admin/items")
                        .header("Authorization", "Bearer " + jwtProvider.createAccessToken(
                                1L, Role.STUDENT, "student-session")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void 공개_상세는_ACTIVE_물품만_반환하고_나머지는_404로_숨긴다() throws Exception {
        mockMvc.perform(get("/api/v1/items/{itemId}", seedItemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api.featureCode").value("ITEM_DETAIL"))
                .andExpect(jsonPath("$.data.assetCode").value("SEED-001"))
                .andExpect(jsonPath("$.data.operationStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.isRentable").value(true));

        mockMvc.perform(get("/api/v1/items/{itemId}", hiddenItemId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.api.featureCode").value("ITEM_DETAIL"))
                .andExpect(jsonPath("$.error.code").value("ITEM_NOT_FOUND"));
    }

    private String adminToken() {
        return "Bearer " + jwtProvider.createAccessToken(2L, Role.ADMIN, "admin-session");
    }
}
