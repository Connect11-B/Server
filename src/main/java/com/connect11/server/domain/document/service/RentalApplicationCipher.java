package com.connect11.server.domain.document.service;

import com.connect11.server.domain.document.exception.DocumentErrorCode;
import com.connect11.server.global.exception.BusinessException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RentalApplicationCipher {

    private static final byte VERSION = 1;
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int HEADER_BYTES = 1 + IV_BYTES;
    private static final String APPLICATION = "rental-application";
    private static final String SIGNATURE = "rental-signature";
    private static final String KEY_ERROR = "DOCUMENT_ENCRYPTION_KEY에 Base64로 인코딩한 32바이트 키를 설정하세요.";

    private final SecureRandom random = new SecureRandom();
    private final SecretKey key;

    public RentalApplicationCipher(@Value("${app.document.encryption-key}") String encodedKey) {
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(KEY_ERROR);
        }
        try {
            if (decoded.length != KEY_BYTES) {
                throw new IllegalStateException(KEY_ERROR);
            }
            key = new SecretKeySpec(decoded, "AES");
        } finally {
            Arrays.fill(decoded, (byte) 0);
        }
    }

    public byte[] encrypt(long signatureFileId, byte[] pdf) {
        return encrypt(APPLICATION, signatureFileId, pdf);
    }

    public byte[] decrypt(long signatureFileId, byte[] stored) {
        return decrypt(APPLICATION, signatureFileId, stored);
    }

    public byte[] encryptSignature(long signatureFileId, byte[] png) {
        return encrypt(SIGNATURE, signatureFileId, png);
    }

    public byte[] decryptSignature(long signatureFileId, byte[] stored) {
        return decrypt(SIGNATURE, signatureFileId, stored);
    }

    public int encryptedSize(int plaintextBytes) {
        return HEADER_BYTES + plaintextBytes + TAG_BITS / 8;
    }

    private byte[] encrypt(String purpose, long signatureFileId, byte[] plaintext) {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        try {
            Cipher cipher = cipher(Cipher.ENCRYPT_MODE, iv, purpose, signatureFileId);
            // 저장 형식은 버전 1바이트, IV 12바이트, 암호문, GCM 인증 태그 16바이트 순서다.
            byte[] result = new byte[encryptedSize(plaintext.length)];
            ByteBuffer.wrap(result).put(VERSION).put(iv);
            cipher.doFinal(plaintext, 0, plaintext.length, result, HEADER_BYTES);
            return result;
        } catch (GeneralSecurityException exception) {
            throw new BusinessException(DocumentErrorCode.DOCUMENT_ENCRYPTION_FAILED);
        }
    }

    private byte[] decrypt(String purpose, long signatureFileId, byte[] stored) {
        if (stored.length <= HEADER_BYTES + TAG_BITS / 8 || stored[0] != VERSION) {
            throw new BusinessException(DocumentErrorCode.DOCUMENT_DECRYPTION_FAILED);
        }
        byte[] iv = Arrays.copyOfRange(stored, 1, HEADER_BYTES);
        try {
            Cipher cipher = cipher(Cipher.DECRYPT_MODE, iv, purpose, signatureFileId);
            return cipher.doFinal(stored, HEADER_BYTES, stored.length - HEADER_BYTES);
        } catch (GeneralSecurityException exception) {
            throw new BusinessException(DocumentErrorCode.DOCUMENT_DECRYPTION_FAILED);
        }
    }

    private Cipher cipher(int mode, byte[] iv, String purpose, long signatureFileId) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, iv));
        // 같은 신청의 서명과 PDF도 바꿔 넣을 수 없도록 파일 용도와 서명 ID를 함께 검증한다.
        cipher.updateAAD((purpose + ":" + VERSION + ":" + signatureFileId).getBytes(StandardCharsets.US_ASCII));
        return cipher;
    }
}
