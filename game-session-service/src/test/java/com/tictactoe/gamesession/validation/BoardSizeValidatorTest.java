package com.tictactoe.gamesession.validation;

import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class BoardSizeValidatorTest {

    private BoardSizeValidator validator;
    private ConstraintValidatorContext context;
    private ConstraintValidatorContext.ConstraintViolationBuilder builder;

    @BeforeEach
    void setUp() {
        validator = new BoardSizeValidator();
        ReflectionTestUtils.setField(validator, "minSize", 3);
        ReflectionTestUtils.setField(validator, "maxSize", 6);

        context = mock(ConstraintValidatorContext.class);
        builder = mock(ConstraintValidatorContext.ConstraintViolationBuilder.class);

        when(context.buildConstraintViolationWithTemplate(anyString())).thenReturn(builder);
    }

    @Test
    void isValid_Null() {
        assertTrue(validator.isValid(null, context));
    }

    @Test
    void isValid_Valid() {
        assertTrue(validator.isValid(3, context));
        assertTrue(validator.isValid(6, context));
    }

    @Test
    void isValid_TooSmall() {
        assertFalse(validator.isValid(2, context));
        verify(context).disableDefaultConstraintViolation();
        verify(context).buildConstraintViolationWithTemplate(anyString());
        verify(builder).addConstraintViolation();
    }

    @Test
    void isValid_TooLarge() {
        assertFalse(validator.isValid(7, context));
        verify(context).disableDefaultConstraintViolation();
        verify(context).buildConstraintViolationWithTemplate(anyString());
        verify(builder).addConstraintViolation();
    }
}
