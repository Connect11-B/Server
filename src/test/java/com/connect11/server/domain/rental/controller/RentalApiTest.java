package com.connect11.server.domain.rental.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.connect11.server.domain.auth.repository.RefreshSessionStore;
import com.connect11.server.domain.file.entity.FileType;
import com.connect11.server.domain.file.entity.StoredFile;
import com.connect11.server.domain.file.repository.StoredFileRepository;
import com.connect11.server.domain.item.entity.Item;
import com.connect11.server.domain.item.repository.ItemRepository;
import com.connect11.server.domain.rental.dto.RentalCreateRequest;
import com.connect11.server.domain.rental.repository.RentalRepository;
import com.connect11.server.domain.rental.service.RentalService;
import com.connect11.server.domain.user.entity.Role;
import com.connect11.server.domain.user.entity.User;
import com.connect11.server.domain.user.repository.UserRepository;
import com.connect11.server.global.security.JwtProvider;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:rental;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RentalApiTest {

    private static final String RENTALS = "/api/v1/rentals";
    private static final String ADMIN = "/api/v1/admin/rentals";
    private static final String AUTH = "Authorization";

    @TempDir
    static Path storageDir;

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("app.files.storage-dir", () -> storageDir.toString());
    }

    @Autowired private MockMvc mvc;
    @Autowired private JwtProvider jwt;
    @Autowired private UserRepository users;
    @Autowired private ItemRepository items;
    @Autowired private RentalRepository rentals;
    @Autowired private StoredFileRepository files;
    @Autowired private RentalService rentalService;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private RefreshSessionStore sessions;

    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
    private User student;
    private User other;
    private long itemId;
    private String token;
    private String otherToken;
    private String admin;
    private byte[] png;

    @BeforeEach
    void setUp() throws Exception {
        when(sessions.isActive(any(), any())).thenReturn(true);
        student = users.save(User.createStudent("rental1@example.edu", "test", "신청자", "8311"));
        other = users.save(User.createStudent("rental2@example.edu", "test", "다른 학생", "8312"));
        token = bearer(student.getId(), Role.STUDENT);
        otherToken = bearer(other.getId(), Role.STUDENT);
        admin = bearer(98765L, Role.ADMIN);
        itemId = items.save(Item.create("R-001", "노트북", "전자기기", null, "도서관", null)).getId();
        png = signature(true);
    }

    @AfterEach
    void cleanUp() throws IOException {
        rentals.deleteAllInBatch();
        files.deleteAllInBatch();
        Path directory = storageDir.resolve("signatures");
        if (Files.isDirectory(directory)) {
            try (var paths = Files.list(directory)) {
                for (var path : paths.toList()) Files.delete(path);
            }
        }
        Files.deleteIfExists(directory);
        items.deleteById(itemId);
        users.deleteAll(List.of(student, other));
    }

    @Test
    void 학생이_서명과_신청서를_함께_저장하고_제출_당시_정보를_조회한다() throws Exception {
        mvc.perform(signed().param("userId", other.getId().toString()).header(AUTH, token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.api.featureCode").value("RENTAL_CREATE"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.applicantName").value("신청자"))
                .andExpect(jsonPath("$.data.purpose").value("발표 준비"))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.data.signature").doesNotExist())
                .andExpect(jsonPath("$.data.signatureFileId").doesNotExist());
        long id = onlyId();
        jdbc.update("update items set name = '바뀐 이름' where item_id = ?", itemId);
        jdbc.update("update users set name = '바뀐 학생' where user_id = ?", student.getId());
        mvc.perform(get(RENTALS + "/me/{id}", id).header(AUTH, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemName").value("노트북"))
                .andExpect(jsonPath("$.data.applicantName").value("신청자"));
        for (String authorized : List.of(token, admin)) {
            mvc.perform(get(RENTALS + "/{id}/signature", id).header(AUTH, authorized))
                    .andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                    .andExpect(header().string("Cache-Control", "no-store"))
                    .andExpect(content().bytes(png));
        }
    }

    @Test
    void 신청은_비공개_파일을_참조하고_공개_이미지_API는_기본_이미지만_반환한다() throws Exception {
        long id = apply();
        StoredFile stored = signatureFile(id);
        assertThat(stored.getType()).isEqualTo(FileType.RENTAL_SIGNATURE);
        assertThat(stored.getStorageFilename()).matches("[0-9a-f-]{36}\\.png");
        assertThat(stored.getSizeBytes()).isEqualTo(png.length);
        assertThat(storageDir.resolve(stored.getStorageFilename())).doesNotExist();
        assertThat(signaturePath(stored)).hasBinaryContent(png);

        mvc.perform(get("/api/v1/files/images/{id}", stored.getId()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(new ClassPathResource("static/default-item-image.png").getContentAsByteArray()));

        Files.delete(signaturePath(stored));
        mvc.perform(get(RENTALS + "/{id}/signature", id).header(AUTH, token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("FILE_NOT_FOUND"));
    }

    @Test
    void 물품_이미지로_잘못_연결된_파일은_서명으로_제공하지_않는다() throws Exception {
        long id = apply();
        StoredFile stored = signatureFile(id);
        Files.move(signaturePath(stored), storageDir.resolve(stored.getStorageFilename()));
        jdbc.update("update stored_files set file_type = 'ITEM_IMAGE' where file_id = ?", stored.getId());
        mvc.perform(get(RENTALS + "/{id}/signature", id).header(AUTH, admin))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("FILE_NOT_FOUND"));
    }

    @Test
    void 신청_트랜잭션이_롤백되면_메타데이터와_실제_서명을_모두_삭제한다() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            rentalService.apply(student.getId(), new RentalCreateRequest(itemId, today, today.plusDays(1), "수업", file(png)));
            assertThat(signaturePath(signatureFile(onlyId()))).isRegularFile();
            status.setRollbackOnly();
        });
        assertThat(rentals.count()).isZero();
        assertThat(files.count()).isZero();
        assertThat(storageDir.resolve("signatures")).isEmptyDirectory();
    }

    @Test
    void 서명_파일을_쓸_수_없으면_신청과_메타데이터를_저장하지_않는다() throws Exception {
        Files.createFile(storageDir.resolve("signatures"));
        mvc.perform(signed().header(AUTH, token)).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("FILE_STORAGE_FAILED"));
        assertThat(rentals.count()).isZero();
        assertThat(files.count()).isZero();
    }

    @Test
    void 누락되거나_비어있거나_손상된_서명은_저장되지_않는다() throws Exception {
        mvc.perform(form().header(AUTH, token)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_SIGNATURE"));
        for (byte[] invalid : List.of(new byte[0], signature(false), new byte[]{1, 2, 3}, new byte[128])) {
            mvc.perform(form().file(file(invalid)).header(AUTH, token)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("INVALID_SIGNATURE"));
        }
        mvc.perform(form().file(file(new byte[1024 * 1024 + 1])).header(AUTH, token))
                .andExpect(status().isContentTooLarge());
        assertThat(rentals.count()).isZero();
        assertThat(files.count()).isZero();
    }

    @Test
    void 인증과_역할을_검증하고_다른_학생의_신청과_서명은_노출하지_않는다() throws Exception {
        mvc.perform(signed()).andExpect(status().isUnauthorized());
        mvc.perform(signed().header(AUTH, admin)).andExpect(status().isForbidden());
        mvc.perform(get(ADMIN).header(AUTH, token)).andExpect(status().isForbidden());
        long id = apply();
        mvc.perform(get(RENTALS + "/me").header(AUTH, otherToken))
                .andExpect(jsonPath("$.data.totalElements").value(0));
        mvc.perform(get(RENTALS + "/me/{id}", id).header(AUTH, otherToken)).andExpect(status().isNotFound());
        mvc.perform(get(RENTALS + "/{id}/signature", id)).andExpect(status().isUnauthorized());
        mvc.perform(get(RENTALS + "/{id}/signature", id).header(AUTH, otherToken))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("RENTAL_NOT_FOUND"));
        mvc.perform(post(RENTALS + "/{id}/cancel", id).header(AUTH, otherToken)).andExpect(status().isNotFound());
        mvc.perform(post(ADMIN + "/{id}/approve", id).header(AUTH, token)).andExpect(status().isForbidden());
    }

    @Test
    void 잘못된_신청_입력과_기간을_거절한다() throws Exception {
        mvc.perform(multipart(RENTALS).file(file(png)).header(AUTH, token)).andExpect(status().isBadRequest());
        for (String invalid : List.of(" ", "가".repeat(501))) {
            mvc.perform(request(itemId, today, today.plusDays(1), invalid).file(file(png)).header(AUTH, token))
                    .andExpect(status().isBadRequest());
        }
        for (LocalDate pickup : List.of(today.minusDays(1), today.plusDays(1), today.plusDays(2))) {
            mvc.perform(request(itemId, pickup, today.plusDays(1), "수업").file(file(png)).header(AUTH, token))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("INVALID_RENTAL_PERIOD"));
        }
        mvc.perform(request(0, today, today.plusDays(1), "수업").file(file(png)).header(AUTH, token))
                .andExpect(status().isBadRequest());
        mvc.perform(request(Long.MAX_VALUE, today, today.plusDays(1), "수업").file(file(png)).header(AUTH, token))
                .andExpect(status().isNotFound());
        jdbc.update("update items set operation_status = 'STOPPED' where item_id = ?", itemId);
        mvc.perform(signed().header(AUTH, token)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ITEM_NOT_RENTABLE"));
        assertThat(rentals.count()).isZero();
        assertThat(files.count()).isZero();
    }

    @Test
    void 반납일과_수령일이_겹치면_거절하고_다음날은_허용한다() throws Exception {
        apply();
        mvc.perform(request(itemId, today.plusDays(1), today.plusDays(3), "수업").file(file(png)).header(AUTH, otherToken))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("RENTAL_PERIOD_CONFLICT"));
        mvc.perform(request(itemId, today.plusDays(2), today.plusDays(3), "수업").file(file(png)).header(AUTH, otherToken))
                .andExpect(status().isCreated());
        mvc.perform(get(ADMIN).header(AUTH, admin).param("size", "1"))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.totalElements").value(2));
        mvc.perform(get(RENTALS + "/me").header(AUTH, token).param("status", "APPROVED"))
                .andExpect(jsonPath("$.data.items").isEmpty());
        for (String query : List.of("page=-1", "size=101", "size=0", "status=UNKNOWN")) {
            mvc.perform(get(RENTALS + "/me?" + query).header(AUTH, token)).andExpect(status().isBadRequest());
        }
        assertThat(files.count()).isEqualTo(2);
    }

    @Test
    void 승인_지급_반납_순서로만_처리하고_반납하면_다시_신청할_수_있다() throws Exception {
        long id = apply();
        mvc.perform(post(ADMIN + "/{id}/checkout", id).header(AUTH, admin)).andExpect(status().isConflict());
        transition(id, "approve", "APPROVED");
        mvc.perform(post(RENTALS + "/{id}/cancel", id).header(AUTH, token)).andExpect(status().isConflict());
        transition(id, "checkout", "RENTED");
        mvc.perform(request(itemId, today.plusDays(5), today.plusDays(6), "수업").file(file(png)).header(AUTH, token))
                .andExpect(status().isConflict());
        transition(id, "return", "RETURNED");
        mvc.perform(get(ADMIN + "/{id}", id).header(AUTH, admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.actualCheckoutAt").isNotEmpty())
                .andExpect(jsonPath("$.data.actualReturnAt").isNotEmpty());
        mvc.perform(post(ADMIN + "/{id}/return", id).header(AUTH, admin)).andExpect(status().isConflict());
        mvc.perform(signed().header(AUTH, otherToken)).andExpect(status().isCreated());
    }

    @Test
    void 취소와_반려_후_재신청이_가능하고_반려_사유는_필수이다() throws Exception {
        long id = apply();
        mvc.perform(post(RENTALS + "/{id}/cancel", id).header(AUTH, token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("CANCELLED"));
        mvc.perform(signed().header(AUTH, token)).andExpect(status().isCreated());
        long pending = jdbc.queryForObject("select rental_id from rentals where status = 'PENDING'", Long.class);
        mvc.perform(post(ADMIN + "/{id}/reject", pending).header(AUTH, admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\" \"}")).andExpect(status().isBadRequest());
        mvc.perform(post(ADMIN + "/{id}/reject", pending).header(AUTH, admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"점검 예정\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectionReason").value("점검 예정"));
        mvc.perform(signed().header(AUTH, otherToken)).andExpect(status().isCreated());
    }

    @Test
    void 동시_신청은_한_건의_신청과_서명만_저장한다() throws Exception {
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var results = List.of(token, otherToken).stream().map(auth -> pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return mvc.perform(signed().header(AUTH, auth)).andReturn().getResponse().getStatus();
            })).toList();
            assertThat(List.of(results.getFirst().get(10, TimeUnit.SECONDS), results.getLast().get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        }
        assertThat(rentals.count()).isOne();
        assertThat(files.count()).isOne();
        try (var paths = Files.list(storageDir.resolve("signatures"))) {
            assertThat(paths).hasSize(1);
        }
    }

    private StoredFile signatureFile(long rentalId) {
        Long fileId = jdbc.queryForObject("select signature_file_id from rentals where rental_id = ?", Long.class, rentalId);
        return files.findById(fileId).orElseThrow();
    }

    private Path signaturePath(StoredFile file) {
        return storageDir.resolve("signatures").resolve(file.getStorageFilename());
    }

    private String bearer(long id, Role role) {
        return "Bearer " + jwt.createAccessToken(id, role, "test-session-" + id);
    }

    private long apply() throws Exception {
        mvc.perform(signed().header(AUTH, token)).andExpect(status().isCreated());
        return onlyId();
    }

    private long onlyId() {
        return jdbc.queryForObject("select rental_id from rentals", Long.class);
    }

    private void transition(long id, String action, String expected) throws Exception {
        mvc.perform(post(ADMIN + "/{id}/{action}", id, action).header(AUTH, admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value(expected));
    }

    private MockMultipartHttpServletRequestBuilder signed() {
        return form().file(file(png));
    }

    private MockMultipartHttpServletRequestBuilder form() {
        return request(itemId, today, today.plusDays(1), " 발표 준비 ");
    }

    private MockMultipartHttpServletRequestBuilder request(long id, LocalDate pickup, LocalDate due, String purpose) {
        var form = multipart(RENTALS);
        form.param("itemId", Long.toString(id)).param("purpose", purpose)
                .param("desiredPickupDate", pickup.toString()).param("expectedReturnDate", due.toString());
        return form;
    }

    private static MockMultipartFile file(byte[] data) {
        return new MockMultipartFile("signature", "signature.png", "image/png", data);
    }

    private static byte[] signature(boolean signed) throws IOException {
        BufferedImage image = new BufferedImage(100, 50, BufferedImage.TYPE_INT_ARGB);
        if (signed) {
            for (int i = 0; i < 40; i++) image.setRGB(10 + i, 5 + i, 0xff111111);
        }
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
