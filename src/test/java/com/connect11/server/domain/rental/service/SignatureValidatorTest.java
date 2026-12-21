package com.connect11.server.domain.rental.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.connect11.server.domain.rental.exception.RentalErrorCode;
import com.connect11.server.global.exception.BusinessException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockMultipartFile;

class SignatureValidatorTest {

    private final SignatureValidator validator = new SignatureValidator();

    @ParameterizedTest
    @CsvSource({"2049,32", "32,2049"})
    void 가로나_세로가_제한을_넘으면_작은_파일도_거절한다(int width, int height) throws IOException {
        assertInvalid(png(width, height), "image/png");
    }

    @Test
    void 서명과_무관한_추가_데이터는_제거하고_이미지만_보존한다() throws IOException {
        byte[] original = png(2048, 32);
        var upload = new ByteArrayOutputStream();
        upload.write(original);
        upload.write(new byte[] {1, 2, 3, 4});

        byte[] validated = validator.readPng(new MockMultipartFile(
                "signature", "student.png", "image/png", upload.toByteArray()));

        assertThat(validated).containsExactly(original);
    }

    @Test
    void PNG와_다른_콘텐츠_타입을_거절한다() throws IOException {
        assertInvalid(png(32, 32), "image/jpeg");
    }

    private void assertInvalid(byte[] bytes, String type) {
        var file = new MockMultipartFile("signature", "signature.png", type, bytes);
        assertThatThrownBy(() -> validator.readPng(file))
                .isInstanceOfSatisfying(BusinessException.class, exception ->
                        assertThat(exception.getErrorCode()).isEqualTo(RentalErrorCode.INVALID_SIGNATURE));
    }

    private static byte[] png(int width, int height) throws IOException {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 32; i++) image.setRGB(i, i, 0xff111111);
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
