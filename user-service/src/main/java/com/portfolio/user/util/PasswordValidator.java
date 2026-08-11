package com.portfolio.user.util;

import lombok.extern.slf4j.Slf4j;

import java.util.function.Predicate;

@Slf4j
public class PasswordValidator {

    private static final Predicate<String> hasMinLength =
            pwd -> pwd != null && pwd.length() >= 8;

    private static final Predicate<String> hasUpperCase =
            pwd -> pwd != null && pwd.chars().anyMatch(Character::isUpperCase);

    private static final Predicate<String> hasLowerCase =
            pwd -> pwd != null && pwd.chars().anyMatch(Character::isLowerCase);

    private static final Predicate<String> hasDigit =
            pwd -> pwd != null && pwd.chars().anyMatch(Character::isDigit);

    private static final Predicate<String> hasSpecialChar =
            pwd -> pwd != null && pwd.chars()
                    .mapToObj(c -> (char) c)
                    .anyMatch(c -> "@#$%^*-_".indexOf(c) >= 0);

    private static final Predicate<String> isValidPassword =
            hasMinLength
                    .and(hasUpperCase)
                    .and(hasLowerCase)
                    .and(hasDigit)
                    .and(hasSpecialChar);

    public static boolean isValid(String password) {
        return isValidPassword.test(password);
    }

    public static String getFailureReason(String password) {
        if (!hasMinLength.test(password))    return "Password must be at least 8 characters";
        if (!hasUpperCase.test(password))    return "Password must contain at least one uppercase letter";
        if (!hasLowerCase.test(password))    return "Password must contain at least one lowercase letter";
        if (!hasDigit.test(password))        return "Password must contain at least one digit";
        if (!hasSpecialChar.test(password))  return "Password must contain at least one special character (@#$%^*-_)";
        return "Valid";
    }
}
