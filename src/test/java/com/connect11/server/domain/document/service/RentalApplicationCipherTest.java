package com.connect11.server.domain.document.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.connect11.server.domain.document.exception.DocumentErrorCode;
import com.connect11.server.global.exception.BusinessException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class RentalApplicationCipherTest {

    private static final byte[] PDF = "%PDF-1.7\n기자재 대여 신청서".getBytes(StandardCharsets.UTF_8);
    private final String key = newKey();
    private final RentalApplicationCipher cipher = new RentalApplicationCipher(key);

    @Test
    void 같은_신청서도_매번_다른_IV를_사용하고_재시작_후에도_원본을_복원한다() {
        byte[] first = cipher.encrypt(10L, PDF);
        byte[] second = cipher.encrypt(10L, PDF);
        assertThat(first).hasSize(PDF.length + 1 + 12 + 16);
        assertThat(Arrays.copyOfRange(first, 1, 13)).isNotEqualTo(Arrays.copyOfRange(second, 1, 13));
        assertThat(new RentalApplicationCipher(key).decrypt(10L, first)).isEqualTo(PDF);
        assertThat(cipher.decrypt(10L, second)).isEqualTo(PDF);
    }

    @Test
    void 서명은_신청서와_다른_용도로_인증하고_서명_ID가_맞아야_복호화한다() {
        byte[] png = {1, 2, 3, 4};
        byte[] stored = cipher.encryptSignature(10L, png);
        assertThat(stored).hasSize(cipher.encryptedSize(png.length));
        assertThat(new RentalApplicationCipher(key).decryptSignature(10L, stored)).isEqualTo(png);
        assertThat(cipher.encryptSignature(10L, png)).isNotEqualTo(stored);
        assertUnreadable(cipher, 10L, stored);
        assertThatThrownBy(() -> cipher.decryptSignature(10L, cipher.encrypt(10L, PDF)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> cipher.decryptSignature(11L, stored))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> new RentalApplicationCipher(newKey()).decryptSignature(10L, stored))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 버전_IV_본문_인증태그가_손상되거나_파일이_잘리면_복호화하지_않는다() {
        byte[] encrypted = cipher.encrypt(10L, PDF);
        for (int offset : new int[]{0, 1, 13, encrypted.length - 1}) {
            byte[] corrupted = encrypted.clone();
            corrupted[offset] ^= 1;
            assertUnreadable(cipher, 10L, corrupted);
        }
        assertUnreadable(cipher, 10L, new byte[0]);
        assertUnreadable(cipher, 10L, Arrays.copyOf(encrypted, 20));
        assertUnreadable(cipher, 10L, PDF);
    }

    @Test
    void 키나_신청서의_서명_ID가_다르면_복호화하지_않는다() {
        byte[] encrypted = cipher.encrypt(10L, PDF);
        assertUnreadable(new RentalApplicationCipher(newKey()), 10L, encrypted);
        assertUnreadable(cipher, 11L, encrypted);
    }

    @Test
    void 설정값이_없거나_Base64_형식_또는_키_길이가_틀리면_초기화에_실패한다() {
        for (String invalid : new String[]{"", "not-base64!", Base64.getEncoder().encodeToString(new byte[16]),
                Base64.getEncoder().encodeToString(new byte[33])}) {
            assertThatThrownBy(() -> new RentalApplicationCipher(invalid))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("DOCUMENT_ENCRYPTION_KEY");
        }
    }

    private static void assertUnreadable(RentalApplicationCipher cipher, long id, byte[] stored) {
        assertThatThrownBy(() -> cipher.decrypt(id, stored))
                .isInstanceOfSatisfying(BusinessException.class, exception ->
                        assertThat(exception.getErrorCode()).isEqualTo(DocumentErrorCode.DOCUMENT_DECRYPTION_FAILED));
    }

    private static String newKey() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
