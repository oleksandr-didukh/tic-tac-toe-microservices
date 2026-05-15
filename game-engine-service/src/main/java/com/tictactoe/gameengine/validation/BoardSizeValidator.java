package com.tictactoe.gameengine.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class BoardSizeValidator implements ConstraintValidator<ValidBoardSize, Integer> {

    @Value("${game.rules.min-board-size:3}")
    private int minSize;

    @Value("${game.rules.max-board-size:6}")
    private int maxSize;

    @Override
    public boolean isValid(Integer value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        
        if (value < minSize || value > maxSize) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(
                    "Board size must be between " + minSize + " and " + maxSize)
                    .addConstraintViolation();
            return false;
        }
        return true;
    }
}
