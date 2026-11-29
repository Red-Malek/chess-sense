package com.chesssense.backend.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** The value must be a structurally valid 6-field FEN string. */
@Documented
@Constraint(validatedBy = FenValidator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidFen {
    String message() default "must be a valid FEN string";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
