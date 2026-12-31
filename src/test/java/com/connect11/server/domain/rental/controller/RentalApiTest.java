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
import com.connect11.server.domain.file.service.FileService;
import com.connect11.server.domain.file.service.RentalSignatureMigration;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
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
    private static final String APPLICATION = RENTALS + "/{id}/application.pdf";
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
    @Autowired private FileService fileService;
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
        student = users.save(User.createStudent("rental1@example.edu", "test", "신청자"));
        other = users.save(User.createStudent("rental2@example.edu", "test", "다른 학생"));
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
        for (String name : List.of("signatures", "applications")) {
            Path directory = storageDir.resolve(name);
            if (Files.isDirectory(directory)) {
                try (var paths = Files.list(directory)) {
                    for (var path : paths.toList()) Files.delete(path);
                }
            }
            Files.deleteIfExists(directory);
        }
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
                .andExpect(jsonPath("$.data.applicationFileId").doesNotExist())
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
        assertThat(stored.getStorageFilename()).matches("[0-9a-f-]{36}\\.enc");
        assertThat(stored.getContentType()).isEqualTo("image/png");
        assertThat(stored.getOriginalFilename()).isEqualTo("signature.png");
        byte[] encrypted = Files.readAllBytes(signaturePath(stored));
        assertThat(stored.getSizeBytes()).isEqualTo(encrypted.length);
        assertThat(encrypted).isNotEqualTo(png).hasSize(png.length + 29);
        assertThat(storageDir.resolve(stored.getStorageFilename())).doesNotExist();
        try (var paths = Files.list(storageDir.resolve("signatures"))) {
            assertThat(paths).containsExactly(signaturePath(stored));
        }

        mvc.perform(get("/api/v1/files/images/{id}", stored.getId()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(new ClassPathResource("static/default-item-image.png").getContentAsByteArray()));

        Files.delete(signaturePath(stored));
        mvc.perform(get(RENTALS + "/{id}/signature", id).header(AUTH, token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("FILE_NOT_FOUND"));
    }

    @Test
    void 손상된_서명이나_암호문_대신_넣은_PNG는_반환하지_않는다() throws Exception {
        long id = apply();
        Path path = signaturePath(signatureFile(id));
        byte[] encrypted = Files.readAllBytes(path);
        encrypted[encrypted.length - 1] ^= 1;
        for (byte[] invalid : List.of(encrypted, png)) {
            Files.write(path, invalid);
            mvc.perform(get(RENTALS + "/{id}/signature", id).header(AUTH, otherToken))
                    .andExpect(status().isNotFound());
            mvc.perform(get(RENTALS + "/{id}/signature", id).header(AUTH, token))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.error.code").value("DOCUMENT_DECRYPTION_FAILED"));
        }
    }

    @Test
    void 기존_PNG_이관은_서명_ID와_PDF를_보존하고_재실행해도_중복_저장하지_않는다() throws Exception {
        long id = apply();
        StoredFile legacy = restoreLegacySignature(id);
        Path original = signaturePath(legacy);
        byte[] originalPdf = Files.readAllBytes(applicationPath(id));
        mvc.perform(get(RENTALS + "/{id}/signature", id).header(AUTH, token))
                .andExpect(status().isOk()).andExpect(content().bytes(png));

        var migration = new RentalSignatureMigration(fileService);
        migration.run(null);
        StoredFile updated = signatureFile(id);
        assertThat(updated.getId()).isEqualTo(legacy.getId());
        assertThat(updated.getStorageFilename()).endsWith(".enc");
        assertThat(original).doesNotExist();
        assertThat(updated.getSizeBytes()).isEqualTo(Files.size(signaturePath(updated)));
        migration.run(null);
        assertThat(signatureFile(id).getStorageFilename()).isEqualTo(updated.getStorageFilename());
        assertThat(files.count()).isEqualTo(2);
        assertThat(applicationPath(id)).hasBinaryContent(originalPdf);
        mvc.perform(get(RENTALS + "/{id}/signature", id).header(AUTH, admin))
                .andExpect(status().isOk()).andExpect(content().bytes(png));
        mvc.perform(get(APPLICATION, id).header(AUTH, token))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF));
    }

    @Test
    void 이관이_롤백되면_기존_PNG와_파일명을_유지하고_암호문만_제거한다() throws Exception {
        long id = apply();
        StoredFile legacy = restoreLegacySignature(id);
        Path original = signaturePath(legacy);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            assertThat(fileService.encryptNextLegacySignature(0)).contains(legacy.getId());
            assertThat(original).isRegularFile();
            assertThat(signaturePath(signatureFile(id))).isNotEqualTo(original).isRegularFile();
            status.setRollbackOnly();
        });
        assertThat(signaturePath(signatureFile(id))).isEqualTo(original).hasBinaryContent(png);
        try (var paths = Files.list(storageDir.resolve("signatures"))) {
            assertThat(paths).containsExactly(original);
        }
    }

    @Test
    void API_명세에_신청서_다운로드를_PDF_응답으로_표시한다() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/rentals/{rentalId}/application.pdf'].get"
                        + ".responses['200'].content['application/pdf'].schema.format").value("binary"));
    }

    @Test
    void 본인과_관리자만_저장된_신청서_원본을_내려받는다() throws Exception {
        long id = apply();
        long fileId = rentals.findById(id).orElseThrow().getApplicationFileId();
        StoredFile file = files.findById(fileId).orElseThrow();
        assertThat(file.getContentType()).isEqualTo("application/pdf");
        assertThat(file.getStorageFilename()).matches("[0-9a-f-]{36}\\.enc");
        byte[] encrypted = Files.readAllBytes(applicationPath(id));
        assertThat(file.getSizeBytes()).isEqualTo(encrypted.length);
        assertThat(new String(encrypted, 0, 5, StandardCharsets.US_ASCII)).isNotEqualTo("%PDF-");

        mvc.perform(get(APPLICATION, id)).andExpect(status().isUnauthorized());
        mvc.perform(get(APPLICATION, id).header(AUTH, otherToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.api.featureCode").value("RENTAL_APPLICATION"))
                .andExpect(jsonPath("$.error.code").value("RENTAL_NOT_FOUND"));
        mvc.perform(get("/api/v1/files/images/{id}", fileId))
                .andExpect(content().bytes(new ClassPathResource("static/default-item-image.png").getContentAsByteArray()));

        // 보관된 신청서는 다운로드할 때 서명이나 현재 계정 정보로 다시 만들지 않는다.
        Files.delete(signaturePath(signatureFile(id)));
        byte[] pdf = mvc.perform(get(APPLICATION, id).header(AUTH, token).accept(MediaType.APPLICATION_PDF))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"rental-" + id + "-application.pdf\""))
                .andReturn().getResponse().getContentAsByteArray();
        try (var document = Loader.loadPDF(pdf)) {
            assertThat(document.isEncrypted()).isFalse();
            assertThat(new PDFTextStripper().getText(document)).contains("신청자", "노트북", "R-001", "발표 준비");
        }
        mvc.perform(get(APPLICATION, id).header(AUTH, admin)).andExpect(status().isOk())
                .andExpect(content().bytes(pdf));
        assertThat(applicationPath(id)).hasBinaryContent(encrypted);
        try (var paths = Files.list(storageDir.resolve("applications"))) {
            assertThat(paths).containsExactly(applicationPath(id));
        }
    }

    @Test
    void 다른_신청서로_교체된_파일은_권한_확인_후에도_반환하지_않는다() throws Exception {
        long id = apply();
        mvc.perform(request(itemId, today.plusDays(2), today.plusDays(3), "실습")
                        .file(file(png)).header(AUTH, otherToken))
                .andExpect(status().isCreated());
        long otherId = jdbc.queryForObject("select rental_id from rentals where user_id = ?", Long.class, other.getId());
        Files.write(applicationPath(id), Files.readAllBytes(applicationPath(otherId)));

        mvc.perform(get(APPLICATION, id).header(AUTH, otherToken)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RENTAL_NOT_FOUND"));
        mvc.perform(get(APPLICATION, id).header(AUTH, token)).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("DOCUMENT_DECRYPTION_FAILED"));
    }

    @Test
    void 기존_신청은_보존된_정보로_PDF를_생성하고_파일을_추가하지_않는다() throws Exception {
        long id = apply();
        long fileId = rentals.findById(id).orElseThrow().getApplicationFileId();
        Files.delete(applicationPath(id));
        jdbc.update("update rentals set application_file_id = null where rental_id = ?", id);
        files.deleteById(fileId);
        jdbc.update("update users set name = '변경된 이름' where user_id = ?", student.getId());
        jdbc.update("update items set name = '변경된 물품' where item_id = ?", itemId);
        byte[] pdf = mvc.perform(get(APPLICATION, id).header(AUTH, token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (var document = Loader.loadPDF(pdf)) {
            assertThat(new PDFTextStripper().getText(document))
                    .contains("신청자", "노트북", "발표 준비").doesNotContain("변경된");
        }
        assertThat(files.count()).isOne();
        assertThat(storageDir.resolve("applications")).isEmptyDirectory();
    }

    @Test
    void 보관한_PDF가_유실되거나_다른_유형이면_재생성하지_않는다() throws Exception {
        long id = apply();
        Files.delete(applicationPath(id));
        mvc.perform(get(APPLICATION, id).header(AUTH, token)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("FILE_NOT_FOUND"));
        jdbc.update("update rentals set application_file_id = signature_file_id where rental_id = ?", id);
        mvc.perform(get(APPLICATION, id).header(AUTH, admin)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("FILE_NOT_FOUND"));
    }

    @Test
    void PDF_저장에_실패하면_신청과_서명을_남기지_않는다() throws Exception {
        Files.createFile(storageDir.resolve("applications"));
        mvc.perform(signed().header(AUTH, token)).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("FILE_STORAGE_FAILED"));
        assertThat(rentals.count()).isZero();
        assertThat(files.count()).isZero();
        assertThat(storageDir.resolve("signatures")).isEmptyDirectory();
    }

    @Test
    void 신청서에_표시할_수_없는_문자가_있으면_신청과_서명을_남기지_않는다() throws Exception {
        mvc.perform(request(itemId, today, today.plusDays(1), "실습 🎥").file(file(png)).header(AUTH, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("DOCUMENT_UNSUPPORTED_CHARACTER"));
        assertThat(rentals.count()).isZero();
        assertThat(files.count()).isZero();
        assertThat(storageDir.resolve("signatures")).isEmptyDirectory();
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
    void 신청_트랜잭션이_롤백되면_서명과_PDF를_함께_삭제한다() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            rentalService.apply(student.getId(), new RentalCreateRequest(itemId, today, today.plusDays(1), "수업", file(png)));
            assertThat(signaturePath(signatureFile(onlyId()))).isRegularFile();
            assertThat(applicationPath(onlyId())).isRegularFile();
            status.setRollbackOnly();
        });
        assertThat(rentals.count()).isZero();
        assertThat(files.count()).isZero();
        assertThat(storageDir.resolve("signatures")).isEmptyDirectory();
        assertThat(storageDir.resolve("applications")).isEmptyDirectory();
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
        assertThat(files.count()).isEqualTo(4);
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
    void 동시_신청은_한_건의_신청과_서명과_PDF만_저장한다() throws Exception {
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
        assertThat(files.findAll()).extracting(StoredFile::getType)
                .containsExactlyInAnyOrder(FileType.RENTAL_SIGNATURE, FileType.RENTAL_APPLICATION);
        try (var paths = Files.list(storageDir.resolve("applications"))) {
            assertThat(paths).hasSize(1);
        }
        try (var paths = Files.list(storageDir.resolve("signatures"))) {
            assertThat(paths).hasSize(1);
        }
    }

    private Path applicationPath(long rentalId) {
        Long fileId = rentals.findById(rentalId).orElseThrow().getApplicationFileId();
        StoredFile file = files.findByIdAndType(fileId, FileType.RENTAL_APPLICATION).orElseThrow();
        return storageDir.resolve("applications").resolve(file.getStorageFilename());
    }

    private StoredFile restoreLegacySignature(long rentalId) throws IOException {
        StoredFile file = signatureFile(rentalId);
        Files.delete(signaturePath(file));
        String name = UUID.randomUUID() + ".png";
        Files.write(storageDir.resolve("signatures").resolve(name), png);
        jdbc.update("update stored_files set storage_filename = ?, size_bytes = ? where file_id = ?",
                name, png.length, file.getId());
        return signatureFile(rentalId);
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
