package com.tictactoe.gameengine.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = BoardSizeValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidBoardSize {
    String message() default "Invalid board size";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
