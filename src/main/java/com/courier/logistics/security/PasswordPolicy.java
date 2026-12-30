package com.courier.logistics.security;

import java.nio.charset.StandardCharsets;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.courier.logistics.exception.InvalidAccountRequestException;

@Component
public class PasswordPolicy {

    // 1. Password Policy Constants

    private static final int MIN_PASSWORD_LENGTH = 15;

    private static final int MAX_PASSWORD_BYTES = 72;


    // 2. Password Encoder

    private final PasswordEncoder passwordEncoder;


    // 3. Constructor Injection

    public PasswordPolicy(PasswordEncoder passwordEncoder) {

        this.passwordEncoder = passwordEncoder;
    }


    // 4. Validate New Password

    public void validateNewPassword(String password) {

        if (password == null || password.isBlank()) {

            throw new InvalidAccountRequestException(
                    "Password is required");
        }

        int characterCount = password.codePointCount(
                0, password.length());

        if (characterCount < MIN_PASSWORD_LENGTH) {

            throw new InvalidAccountRequestException(
                    "Password must contain at least "
                            + MIN_PASSWORD_LENGTH
                            + " characters");
        }

        validateByteLength(password);
    }


    // 5. Validate Password Confirmation

    public void validateConfirmation(
            String password,
            String confirmPassword) {

        if (password == null
                || confirmPassword == null
                || !password.equals(confirmPassword)) {

            throw new InvalidAccountRequestException(
                    "Password and confirmation do not match");
        }
    }


    // 6. Validate BCrypt Byte Length

    public void validateByteLength(String password) {

        if (password == null || password.isEmpty()) {

            throw new InvalidAccountRequestException(
                    "Password is required");
        }

        if (!StandardCharsets.UTF_8
                .newEncoder()
                .canEncode(password)) {

            throw new InvalidAccountRequestException(
                    "Password contains invalid Unicode characters");
        }

        int byteLength = password
                .getBytes(StandardCharsets.UTF_8)
                .length;

        if (byteLength > MAX_PASSWORD_BYTES) {

            throw new InvalidAccountRequestException(
                    "Password cannot exceed "
                            + MAX_PASSWORD_BYTES
                            + " UTF-8 bytes");
        }
    }


    // 7. Validate New Password and Confirmation

    public void validateNewPassword(
            String password,
            String confirmPassword) {

        validateNewPassword(password);

        validateConfirmation(
                password,
                confirmPassword);
    }


    // 8. Prevent Current Password Reuse

    public void validatePasswordReuse(
            String newPassword,
            String existingPasswordHash) {

        validateNewPassword(newPassword);

        if (passwordEncoder.matches(
                newPassword,
                existingPasswordHash)) {

            throw new InvalidAccountRequestException(
                    "New password must differ from current password");
        }
    }


    // 9. Encode Password Securely

    public String encodePassword(String password) {

        validateNewPassword(password);

        return passwordEncoder.encode(password);
    }


    // 10. Verify Existing Password

    public boolean matches(
            String rawPassword,
            String encodedPassword) {

        validateByteLength(rawPassword);

        return passwordEncoder.matches(
                rawPassword,
                encodedPassword);
    }
}