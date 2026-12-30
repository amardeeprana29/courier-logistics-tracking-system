package com.courier.logistics.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.crypto.factory
        .PasswordEncoderFactories;

import org.springframework.security.crypto.password
        .PasswordEncoder;

import com.courier.logistics.exception
        .InvalidAccountRequestException;

class PasswordPolicyTest {

    private PasswordPolicy passwordPolicy;

    private PasswordEncoder passwordEncoder;


    @BeforeEach
    void setUp() {

        passwordEncoder = PasswordEncoderFactories
                .createDelegatingPasswordEncoder();

        passwordPolicy = new PasswordPolicy(
                passwordEncoder);
    }


    // 1. Reject Null Password

    @Test
    void shouldRejectNullPassword() {

        assertThrows(
                InvalidAccountRequestException.class,
                () -> passwordPolicy.validateNewPassword(null));
    }


    // 2. Reject Empty Password

    @Test
    void shouldRejectEmptyPassword() {

        assertThrows(
                InvalidAccountRequestException.class,
                () -> passwordPolicy.validateNewPassword(""));
    }


    // 3. Reject Whitespace-Only Password

    @Test
    void shouldRejectWhitespaceOnlyPassword() {

        assertThrows(
                InvalidAccountRequestException.class,
                () -> passwordPolicy.validateNewPassword(
                        " ".repeat(20)));
    }


    // 4. Reject Short Password

    @Test
    void shouldRejectShortPassword() {

        assertThrows(
                InvalidAccountRequestException.class,
                () -> passwordPolicy.validateNewPassword(
                        "a".repeat(14)));
    }


    // 5. Accept Minimum Length Password

    @Test
    void shouldAcceptMinimumLengthPassword() {

        assertDoesNotThrow(
                () -> passwordPolicy.validateNewPassword(
                        "a".repeat(15)));
    }


    // 6. Accept Exactly 72 ASCII Bytes

    @Test
    void shouldAcceptExactly72Bytes() {

        assertDoesNotThrow(
                () -> passwordPolicy.validateNewPassword(
                        "a".repeat(72)));
    }


    // 7. Reject More Than 72 ASCII Bytes

    @Test
    void shouldRejectMoreThan72Bytes() {

        assertThrows(
                InvalidAccountRequestException.class,
                () -> passwordPolicy.validateNewPassword(
                        "a".repeat(73)));
    }


    // 8. Accept Valid Unicode Password

    @Test
    void shouldAcceptValidUnicodePassword() {

        assertDoesNotThrow(
                () -> passwordPolicy.validateNewPassword(
                        "\u00E9".repeat(36)));
    }


    // 9. Reject Unicode Password Exceeding Byte Limit

    @Test
    void shouldRejectUnicodePasswordExceedingByteLimit() {

        assertThrows(
                InvalidAccountRequestException.class,
                () -> passwordPolicy.validateNewPassword(
                        "\u00E9".repeat(37)));
    }


    // 10. Reject Invalid Unicode

    @Test
    void shouldRejectMalformedUnicode() {

        assertThrows(
                InvalidAccountRequestException.class,
                () -> passwordPolicy.validateNewPassword(
                        "a".repeat(15) + "\uD800"));
    }


    // 11. Count Unicode Code Points Correctly

    @Test
    void shouldCountUnicodeCharactersCorrectly() {

        String emoji = new String(
                Character.toChars(0x1F600));

        assertThrows(
                InvalidAccountRequestException.class,
                () -> passwordPolicy.validateNewPassword(
                        emoji.repeat(14)));

        assertDoesNotThrow(
                () -> passwordPolicy.validateNewPassword(
                        emoji.repeat(15)));
    }


    // 12. Accept Matching Password Confirmation

    @Test
    void shouldAcceptMatchingConfirmation() {

        String password = "Courier Test Password";

        assertDoesNotThrow(
                () -> passwordPolicy.validateNewPassword(
                        password,
                        password));
    }


    // 13. Reject Password Confirmation Mismatch

    @Test
    void shouldRejectConfirmationMismatch() {

        assertThrows(
                InvalidAccountRequestException.class,
                () -> passwordPolicy.validateNewPassword(
                        "Courier Test Password",
                        "Different Test Password"));
    }


    // 14. Encode Password Securely

    @Test
    void shouldEncodePasswordSecurely() {

        String password = "Courier Test Password";

        String encodedPassword =
                passwordPolicy.encodePassword(password);

        assertNotEquals(password, encodedPassword);

        assertTrue(encodedPassword.startsWith("{bcrypt}"));

        assertTrue(passwordEncoder.matches(
                password,
                encodedPassword));
    }


    // 15. Verify Correct Password

    @Test
    void shouldVerifyCorrectPassword() {

        String password = "Courier Test Password";

        String encodedPassword =
                passwordPolicy.encodePassword(password);

        assertTrue(passwordPolicy.matches(
                password,
                encodedPassword));
    }


    // 16. Reject Incorrect Password

    @Test
    void shouldRejectIncorrectPassword() {

        String encodedPassword =
                passwordPolicy.encodePassword(
                        "Courier Test Password");

        assertFalse(passwordPolicy.matches(
                "Incorrect Test Password",
                encodedPassword));
    }


    // 17. Reject Current Password Reuse

    @Test
    void shouldRejectCurrentPasswordReuse() {

        String password = "Courier Test Password";

        String encodedPassword =
                passwordPolicy.encodePassword(password);

        assertThrows(
                InvalidAccountRequestException.class,
                () -> passwordPolicy.validatePasswordReuse(
                        password,
                        encodedPassword));
    }


    // 18. Accept Different New Password

    @Test
    void shouldAcceptDifferentNewPassword() {

        String encodedPassword =
                passwordPolicy.encodePassword(
                        "Courier Test Password");

        assertDoesNotThrow(
                () -> passwordPolicy.validatePasswordReuse(
                        "New Courier Test Password",
                        encodedPassword));
    }


    // 19. Reject Oversized Authentication Password

    @Test
    void shouldRejectOversizedAuthenticationPassword() {

        String encodedPassword =
                passwordPolicy.encodePassword(
                        "Courier Test Password");

        assertThrows(
                InvalidAccountRequestException.class,
                () -> passwordPolicy.matches(
                        "a".repeat(73),
                        encodedPassword));
    }


    // 20. Preserve Password Whitespace

    @Test
    void shouldPreservePasswordWhitespace() {

        String password = " Courier Test Password ";

        String encodedPassword =
                passwordPolicy.encodePassword(password);

        assertTrue(passwordPolicy.matches(
                password,
                encodedPassword));

        assertFalse(passwordPolicy.matches(
                password.trim(),
                encodedPassword));
    }
}