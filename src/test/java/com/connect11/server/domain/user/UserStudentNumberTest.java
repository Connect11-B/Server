package com.connect11.server.domain.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.connect11.server.domain.user.entity.User;
import com.connect11.server.domain.user.repository.UserRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class UserStudentNumberTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void 학번이_없는_학생을_여러_명_저장할_수_있다() {
        List<User> students = List.of(
                User.createStudent("first-null-no@school.kr", "hash", "예시학생"),
                User.createStudent("second-null-no@school.kr", "hash", "다른학생"));

        assertThatCode(() -> userRepository.saveAllAndFlush(students)).doesNotThrowAnyException();
        assertThat(students).extracting(User::getStudentNumber).containsOnlyNulls();
    }
}
