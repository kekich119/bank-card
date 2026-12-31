package com.example.bankcards.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class DtoValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void signUpRejectsMalformedEmail() {
        SignUp signUp = new SignUp();
        signUp.setName("ivan");
        signUp.setEmail("not-an-email");
        signUp.setPassword("secret");

        Set<ConstraintViolation<SignUp>> violations = validator.validate(signUp);

        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getPropertyPath().toString()).isEqualTo("email");
    }

    @Test
    void signUpAcceptsValidData() {
        SignUp signUp = new SignUp();
        signUp.setName("ivan");
        signUp.setEmail("ivan@example.com");
        signUp.setPassword("secret");

        assertThat(validator.validate(signUp)).isEmpty();
    }

    @Test
    void cardResponseDtoKeepsConstructorValues() {
        LocalDate added = LocalDate.of(2026, 1, 1);
        LocalDate expires = LocalDate.of(2028, 1, 1);

        CardResponseDto dto = new CardResponseDto(1L, "**** **** **** 5678", "ivan",
                "ACTIVE", 500, added, expires);

        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getCardNumber()).isEqualTo("**** **** **** 5678");
        assertThat(dto.getOwner()).isEqualTo("ivan");
        assertThat(dto.getStatus()).isEqualTo("ACTIVE");
        assertThat(dto.getBalance()).isEqualTo(500);
        assertThat(dto.getDateAdd()).isEqualTo(added);
        assertThat(dto.getDateExpire()).isEqualTo(expires);
    }
}
