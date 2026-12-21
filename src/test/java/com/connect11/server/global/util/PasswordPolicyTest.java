package com.connect11.server.global.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test
    void 영문자와_숫자를_포함한_8자_이상_20자_이하면_통과() {
        assertThat(PasswordPolicy.isValid("Example123!")).isTrue();
        assertThat(PasswordPolicy.isValid("abcdefg1")).isTrue();
    }

    @Test
    void 길이_경계값() {
        assertThat(PasswordPolicy.isValid("abcdef1")).isFalse();
        assertThat(PasswordPolicy.isValid("abcdefg1")).isTrue();
        assertThat(PasswordPolicy.isValid("a1".repeat(10))).isTrue();
        assertThat(PasswordPolicy.isValid("a1".repeat(10) + "a")).isFalse();
    }

    @Test
    void 영문자나_숫자가_없으면_거부() {
        assertThat(PasswordPolicy.isValid("abcdefghijk")).isFalse();
        assertThat(PasswordPolicy.isValid("12345678901")).isFalse();
        assertThat(PasswordPolicy.isValid("!!!!!!!!!!!!")).isFalse();
    }

    @Test
    void 한글만으로는_영문자로_인정하지_않는다() {
        assertThat(PasswordPolicy.isValid("가나다라마바사1")).isFalse();
    }

    @Test
    void null은_거부() {
        assertThat(PasswordPolicy.isValid(null)).isFalse();
    }
}
