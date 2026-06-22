package com.company.boilerplate.common.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.function.Supplier;

/**
 * Static guard-clause helpers that throw a caller-supplied exception when a precondition fails.
 *
 * <p>Guard is a foundation utility — it carries no knowledge of domain or application exceptions.
 * The caller provides the exception via a {@link Supplier}, keeping Guard usable from any layer.
 *
 * <pre>{@code
 * Guard.notBlank(command.name(), () -> new BadRequestException(ProductErrorCode.INVALID_NAME));
 * }</pre>
 */
public final class Guard {

    private static final int ZERO = 0;

    private Guard() {}

    /**
     * Throws if {@code value} is null or blank.
     *
     * @param value the string to check
     * @param ex supplier that produces the exception to throw on violation
     */
    public static void notBlank(String value, Supplier<? extends RuntimeException> ex) {
        if (value == null || value.isBlank()) {
            throw ex.get();
        }
    }

    /**
     * Throws if {@code value} is null or empty.
     *
     * @param value the collection to check
     * @param ex supplier that produces the exception to throw on violation
     */
    public static void notEmpty(Collection<?> value, Supplier<? extends RuntimeException> ex) {
        if (value == null || value.isEmpty()) {
            throw ex.get();
        }
    }

    /**
     * Throws if {@code value} is null.
     *
     * @param value the object to check
     * @param ex supplier that produces the exception to throw on violation
     */
    public static void notNull(Object value, Supplier<? extends RuntimeException> ex) {
        if (value == null) {
            throw ex.get();
        }
    }

    /**
     * Throws if {@code value} is {@code <= 0}.
     *
     * @param value the int to check
     * @param ex supplier that produces the exception to throw on violation
     */
    public static void positive(int value, Supplier<? extends RuntimeException> ex) {
        if (value <= ZERO) {
            throw ex.get();
        }
    }

    /**
     * Throws if {@code value} is null or {@code <= 0}.
     *
     * @param value the decimal to check
     * @param ex supplier that produces the exception to throw on violation
     */
    public static void positive(BigDecimal value, Supplier<? extends RuntimeException> ex) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= ZERO) {
            throw ex.get();
        }
    }

    /**
     * Throws if {@code value} is present (non-null) and {@code < 0}.
     *
     * @param value the decimal to check; {@code null} is treated as absent and passes
     * @param ex supplier that produces the exception to throw on violation
     */
    public static void notNegativeIfPresent(BigDecimal value, Supplier<? extends RuntimeException> ex) {
        if (value != null && value.compareTo(BigDecimal.ZERO) < ZERO) {
            throw ex.get();
        }
    }

    /**
     * Throws if {@code value} is null or not strictly in the future.
     *
     * @param value the date to check
     * @param ex supplier that produces the exception to throw on violation
     */
    public static void future(LocalDate value, Supplier<? extends RuntimeException> ex) {
        if (value == null || !value.isAfter(LocalDate.now())) {
            throw ex.get();
        }
    }

    /**
     * Throws if {@code value} is null or before now.
     *
     * @param value the datetime to check
     * @param ex supplier that produces the exception to throw on violation
     */
    public static void futureOrPresent(LocalDateTime value, Supplier<? extends RuntimeException> ex) {
        if (value == null || value.isBefore(LocalDateTime.now())) {
            throw ex.get();
        }
    }
}
