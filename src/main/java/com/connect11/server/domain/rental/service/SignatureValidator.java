package com.connect11.server.domain.rental.service;

import com.connect11.server.domain.rental.exception.RentalErrorCode;
import com.connect11.server.global.exception.BusinessException;
import com.connect11.server.global.exception.ErrorCode;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class SignatureValidator {

    private static final int MAX_BYTES = 1024 * 1024;
    private static final int MAX_DIMENSION = 2048;

    public byte[] readPng(MultipartFile file) {
        if (file == null || file.isEmpty() || !"image/png".equalsIgnoreCase(file.getContentType())) {
            throw new BusinessException(RentalErrorCode.INVALID_SIGNATURE);
        }
        checkSize(file.getSize());
        ImageReader reader = ImageIO.getImageReadersByFormatName("PNG").next();
        try (var stream = file.getInputStream(); var input = new MemoryCacheImageInputStream(stream)) {
            reader.setInput(input, true, true);
            // 압축 해제 전에 실제 캔버스 크기를 제한한다.
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if (width < 1 || width > MAX_DIMENSION || height < 1 || height > MAX_DIMENSION) {
                throw new BusinessException(RentalErrorCode.INVALID_SIGNATURE);
            }
            BufferedImage image = reader.read(0);
            if (!hasInk(image)) {
                throw new BusinessException(RentalErrorCode.INVALID_SIGNATURE);
            }
            // 제출한 파일의 메타데이터와 뒤에 붙은 데이터는 보관하지 않는다.
            var output = new ByteArrayOutputStream();
            ImageIO.write(image, "png", output);
            checkSize(output.size());
            return output.toByteArray();
        } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException exception) {
            throw new BusinessException(RentalErrorCode.INVALID_SIGNATURE);
        } finally {
            reader.dispose();
        }
    }

    private static void checkSize(long size) {
        if (size > MAX_BYTES) {
            throw new BusinessException(ErrorCode.PAYLOAD_TOO_LARGE);
        }
    }

    private static boolean hasInk(BufferedImage image) {
        int ink = 0;
        int background = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                int alpha = argb >>> 24;
                int brightness = (((argb >> 16) & 255) + ((argb >> 8) & 255) + (argb & 255)) / 3;
                // 투명 픽셀은 흰 종이 위에 합성했을 때의 밝기로 판단한다.
                int darkness = (255 - brightness) * alpha / 255;
                if (darkness >= 64) ink++;
                if (darkness <= 16) background++;
                if (ink >= 16 && background >= 16) return true;
            }
        }
        return false;
    }
}
