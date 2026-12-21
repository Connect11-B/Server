package com.connect11.server.domain.item.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.connect11.server.domain.auth.repository.RefreshSessionStore;
import com.connect11.server.domain.item.dto.ItemOperationStatusUpdateRequest;
import com.connect11.server.domain.item.dto.ItemUpdateRequest;
import com.connect11.server.domain.item.entity.ItemOperationStatus;
import com.connect11.server.domain.item.service.ItemService;
import com.connect11.server.domain.user.entity.Role;
import com.connect11.server.domain.user.entity.User;
import com.connect11.server.domain.user.repository.UserRepository;
import com.connect11.server.global.security.AuthUser;
import com.connect11.server.global.security.JwtProvider;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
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
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminItemStatusApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ItemService itemService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private RefreshSessionStore sessionStore;

    private long itemId;
    private User admin;

    @BeforeEach
    void seed() {
        when(sessionStore.isActive(any(), any())).thenReturn(true);
        jdbcTemplate.update("delete from item_operation_status_histories");
        jdbcTemplate.update("delete from items");
        String unique = UUID.randomUUID().toString();
        admin = userRepository.saveAndFlush(User.createAdmin("status-" + unique + "@example.org", "hash",
                "운영자", "A" + unique.substring(0, 19)));
        jdbcTemplate.update("insert into items (asset_code, name, category, operation_status) values (?, ?, ?, ?)",
                "STATUS-001", "상태 변경 물품", "전자기기", "ACTIVE");
        itemId = jdbcTemplate.queryForObject("select item_id from items where asset_code = ?", Long.class,
                "STATUS-001");
    }

    @Test
    void 관리자가_유효한_상태를_변경하면_상태와_사유_변경자_이력을_함께_저장한다() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/items/{itemId}/status", itemId)
                        .header("Authorization", adminToken(admin.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operationStatus\":\"INSPECTION\",\"reason\":\"정기 점검\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api.featureCode").value("ITEM_STATUS_UPDATE"))
                .andExpect(jsonPath("$.data.previousStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.operationStatus").value("INSPECTION"))
                .andExpect(jsonPath("$.data.reason").value("정기 점검"))
                .andExpect(jsonPath("$.data.updatedAt").exists());

        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                "select operation_status from items where item_id = ?", String.class, itemId))
                .isEqualTo(ItemOperationStatus.INSPECTION.name());
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                "select count(*) from item_operation_status_histories where item_id = ? and changed_by = ? "
                        + "and previous_status = 'ACTIVE' and new_status = 'INSPECTION' and reason = ?",
                Integer.class, itemId, admin.getId(), "정기 점검"))
                .isEqualTo(1);
    }

    @Test
    void 정보_수정과_퇴역이_겹쳐도_이름과_퇴역_상태가_함께_유지된다() throws Exception {
        AuthUser operator = new AuthUser(admin.getId(), Role.ADMIN, "admin-session");
        var retire = new ItemOperationStatusUpdateRequest(ItemOperationStatus.RETIRED, "폐기");
        var started = new CompletableFuture<Void>();

        try (var executor = Executors.newSingleThreadExecutor()) {
            var retirement = transactionTemplate.execute(edit -> {
                itemService.update(itemId, new ItemUpdateRequest("수정한 이름", null, null, null));
                var pending = CompletableFuture.runAsync(() -> transactionTemplate.executeWithoutResult(status -> {
                    started.complete(null);
                    itemService.changeStatus(itemId, retire, operator);
                }), executor);

                // 정보 수정이 커밋되기 전에는 퇴역 처리가 먼저 완료될 수 없다.
                started.orTimeout(5, TimeUnit.SECONDS).join();
                assertThatThrownBy(() -> pending.get(300, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
                return pending;
            });
            retirement.get(5, TimeUnit.SECONDS);
        }

        assertThat(jdbcTemplate.queryForObject("select name from items where item_id = ?", String.class, itemId))
                .isEqualTo("수정한 이름");
        assertThat(jdbcTemplate.queryForObject("select operation_status from items where item_id = ?", String.class, itemId))
                .isEqualTo("RETIRED");
        assertThat(jdbcTemplate.queryForList(
                "select new_status from item_operation_status_histories where item_id = ?", String.class, itemId))
                .containsExactly("RETIRED");
        mockMvc.perform(get("/api/v1/items/{itemId}", itemId)).andExpect(status().isNotFound());
    }

    @Test
    void 같은_상태나_퇴역_후_상태변경은_409이고_이력은_추가하지_않는다() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/items/{itemId}/status", itemId)
                        .header("Authorization", adminToken(admin.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operationStatus\":\"ACTIVE\",\"reason\":\"중복 상태\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));

        jdbcTemplate.update("update items set operation_status = 'RETIRED' where item_id = ?", itemId);
        mockMvc.perform(patch("/api/v1/admin/items/{itemId}/status", itemId)
                        .header("Authorization", adminToken(admin.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operationStatus\":\"ACTIVE\",\"reason\":\"퇴역 복구\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                "select count(*) from item_operation_status_histories where item_id = ?", Integer.class, itemId))
                .isZero();
    }

    @Test
    void 사유가_없거나_공백이거나_500자를_초과하면_400이다() throws Exception {
        for (String body : new String[] {
                "{\"operationStatus\":\"INSPECTION\"}",
                "{\"operationStatus\":\"INSPECTION\",\"reason\":\"   \"}",
                "{\"operationStatus\":\"INSPECTION\",\"reason\":\"" + "가".repeat(501) + "\"}"
        }) {
            mockMvc.perform(patch("/api/v1/admin/items/{itemId}/status", itemId)
                            .header("Authorization", adminToken(admin.getId()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    void 없는_물품은_404이고_잘못된_상태값은_400이다() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/items/999999/status")
                        .header("Authorization", adminToken(admin.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operationStatus\":\"INSPECTION\",\"reason\":\"점검\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("ITEM_NOT_FOUND"));

        mockMvc.perform(patch("/api/v1/admin/items/{itemId}/status", itemId)
                        .header("Authorization", adminToken(admin.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operationStatus\":\"RENTED\",\"reason\":\"잘못된 상태\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 상태변경은_관리자만_할_수_있다() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/items/{itemId}/status", itemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operationStatus\":\"INSPECTION\",\"reason\":\"점검\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        mockMvc.perform(patch("/api/v1/admin/items/{itemId}/status", itemId)
                        .header("Authorization", "Bearer " + jwtProvider.createAccessToken(
                                123L, Role.STUDENT, "student-session"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operationStatus\":\"INSPECTION\",\"reason\":\"점검\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void 이력저장이_실패하면_상태변경도_롤백된다() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/items/{itemId}/status", itemId)
                        .header("Authorization", adminToken(Long.MAX_VALUE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operationStatus\":\"INSPECTION\",\"reason\":\"FK 실패 유도\"}"))
                .andExpect(status().isInternalServerError());

        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                "select operation_status from items where item_id = ?", String.class, itemId))
                .isEqualTo(ItemOperationStatus.ACTIVE.name());
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                "select count(*) from item_operation_status_histories where item_id = ?", Integer.class, itemId))
                .isZero();
    }

    private String adminToken(long userId) {
        return "Bearer " + jwtProvider.createAccessToken(userId, Role.ADMIN, "admin-session");
    }
}
