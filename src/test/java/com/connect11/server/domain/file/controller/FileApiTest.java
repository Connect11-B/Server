package com.connect11.server.domain.file.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.connect11.server.domain.auth.repository.RefreshSessionStore;
import com.connect11.server.domain.user.entity.Role;
import com.connect11.server.global.security.JwtProvider;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FileApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtProvider jwtProvider;

    @Value("${app.files.storage-dir}")
    private String storageDir;

    @MockitoBean
    private RefreshSessionStore sessionStore;

    @BeforeEach
    void cleanFiles() throws Exception {
        when(sessionStore.isActive(any(), any())).thenReturn(true);
        jdbcTemplate.update("delete from stored_files");
        Path root = Path.of(storageDir);
        if (Files.exists(root)) {
            try (var files = Files.list(root)) {
                files.forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (Exception exception) {
                        throw new IllegalStateException(exception);
                    }
                });
            }
        }
    }

    @Test
    void 관리자는_물품이미지를_업로드하고_UUID_URL을_인라인으로_조회한다() throws Exception {
        byte[] png = png();
        MvcResult upload = mockMvc.perform(multipart("/api/v1/admin/files/images")
                        .file(new MockMultipartFile("file", "../original.png", "image/png", png))
                        .header("Authorization", token(Role.ADMIN)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.api.featureCode").value("ITEM_IMAGE_UPLOAD"))
                .andExpect(jsonPath("$.data.url").isNotEmpty())
                .andReturn();

        long fileId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(upload.getResponse().getContentAsString()).path("data").path("fileId").asLong();
        String storedName = jdbcTemplate.queryForObject(
                "select storage_filename from stored_files where file_id = ?", String.class, fileId);
        String originalName = jdbcTemplate.queryForObject(
                "select original_filename from stored_files where file_id = ?", String.class, fileId);
        org.assertj.core.api.Assertions.assertThat(storedName).matches("[0-9a-f-]{36}\\.png");
        org.assertj.core.api.Assertions.assertThat(originalName).isEqualTo("original.png");
        org.assertj.core.api.Assertions.assertThat(Files.exists(Path.of(storageDir, storedName))).isTrue();

        mockMvc.perform(get("/api/v1/files/images/{fileId}", fileId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("inline")))
                .andExpect(header().string("Cache-Control", "public, max-age=86400, s-maxage=31536000, immutable"))
                .andExpect(content().bytes(png));

        Files.delete(Path.of(storageDir, storedName));
        mockMvc.perform(get("/api/v1/files/images/{fileId}", fileId))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "public, max-age=60, s-maxage=300"))
                .andExpect(content().bytes(png()));
    }

    @Test
    void 이미지_업로드는_관리자만_할_수_있다() throws Exception {
        mockMvc.perform(multipart("/api/v1/admin/files/images").file(imageFile()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        mockMvc.perform(multipart("/api/v1/admin/files/images").file(imageFile())
                        .header("Authorization", token(Role.STUDENT)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void 전자서명은_학생만_업로드하고_공개_이미지_경로에서는_숨긴다() throws Exception {
        MvcResult upload = mockMvc.perform(multipart("/api/v1/files/signatures")
                        .file(imageFile())
                        .header("Authorization", token(Role.STUDENT)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.api.featureCode").value("SIGNATURE_UPLOAD"))
                .andExpect(jsonPath("$.data.url").doesNotExist())
                .andReturn();

        long fileId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(upload.getResponse().getContentAsString()).path("data").path("fileId").asLong();
        mockMvc.perform(get("/api/v1/files/images/{fileId}", fileId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("FILE_NOT_FOUND"));

        mockMvc.perform(multipart("/api/v1/files/signatures").file(imageFile())
                        .header("Authorization", token(Role.ADMIN)))
                .andExpect(status().isForbidden());
    }

    @Test
    void PNG가_아닌_파일은_거부하고_파일이_없으면_기본이미지를_반환한다() throws Exception {
        mockMvc.perform(multipart("/api/v1/admin/files/images")
                        .file(new MockMultipartFile("file", "fake.png", "image/png", "not png".getBytes()))
                        .header("Authorization", token(Role.ADMIN)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_FILE"));

        byte[] fallback = png();
        mockMvc.perform(get("/api/v1/files/images/999999"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string("Cache-Control", "public, max-age=60, s-maxage=300"))
                .andExpect(content().bytes(fallback));
    }

    @Test
    void 크기가_5MiB를_초과하면_거부한다() throws Exception {
        byte[] png = new byte[5 * 1024 * 1024 + 1];
        byte[] signature = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
        System.arraycopy(signature, 0, png, 0, signature.length);
        mockMvc.perform(multipart("/api/v1/admin/files/images")
                        .file(new MockMultipartFile("file", "large.png", "image/png", png))
                        .header("Authorization", token(Role.ADMIN)))
                .andExpect(status().isPayloadTooLarge());
    }

    private MockMultipartFile imageFile() throws Exception {
        return new MockMultipartFile("file", "signature.png", "image/png", png());
    }

    private byte[] png() throws Exception {
        try (InputStream input = new ClassPathResource("static/default-item-image.png").getInputStream()) {
            return input.readAllBytes();
        }
    }

    private String token(Role role) {
        return "Bearer " + jwtProvider.createAccessToken(2L, role, role.name().toLowerCase() + "-session");
    }
}
