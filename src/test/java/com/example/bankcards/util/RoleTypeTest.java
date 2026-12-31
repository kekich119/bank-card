package com.example.bankcards.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoleTypeTest {

    @Test
    void fromCodeResolvesEveryKnownRole() {
        assertThat(RoleType.fromCode(0)).isEqualTo(RoleType.BANNED);
        assertThat(RoleType.fromCode(1)).isEqualTo(RoleType.USER);
        assertThat(RoleType.fromCode(2)).isEqualTo(RoleType.ADMIN);
    }

    @Test
    void getCodeReturnsNumericCode() {
        assertThat(RoleType.BANNED.getCode()).isZero();
        assertThat(RoleType.USER.getCode()).isEqualTo(1);
        assertThat(RoleType.ADMIN.getCode()).isEqualTo(2);
    }

    @Test
    void fromCodeRejectsUnknownCode() {
        assertThatThrownBy(() -> RoleType.fromCode(99))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("99");
    }
}
