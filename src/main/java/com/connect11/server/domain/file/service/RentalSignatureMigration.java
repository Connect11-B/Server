package com.connect11.server.domain.file.service;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.files.migrate-rental-signatures", havingValue = "true")
public class RentalSignatureMigration implements ApplicationRunner {

    private final FileService fileService;

    @Override
    public void run(ApplicationArguments args) {
        long cursor = 0;
        int migrated = 0;
        // 건별로 커밋해 중단 후 다시 실행하면 아직 PNG인 행부터 처리한다.
        while (true) {
            Optional<Long> next = fileService.encryptNextLegacySignature(cursor);
            if (next.isEmpty()) {
                log.info("기존 대여 서명 암호화 완료 count={}", migrated);
                return;
            }
            cursor = next.get();
            migrated++;
        }
    }
}
