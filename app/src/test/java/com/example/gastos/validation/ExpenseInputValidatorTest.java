package com.example.gastos.validation;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public class ExpenseInputValidatorTest {
    @Test
    public void acceptsPointAndCommaDecimalSeparators() {
        assertEquals(12.5, ExpenseInputValidator.parseAmount("12.5"), 0.0001);
        assertEquals(12.5, ExpenseInputValidator.parseAmount("12,5"), 0.0001);
    }

    @Test
    public void rejectsInvalidAndOutOfRangeAmounts() {
        assertInvalidAmount("");
        assertInvalidAmount("0");
        assertInvalidAmount("NaN");
        assertInvalidAmount("10000000.01");
        assertInvalidAmount("1,2.3");
        assertInvalidAmount("1,2,3");
    }

    @Test
    public void trimsAndValidatesDescription() {
        assertEquals("Comida", ExpenseInputValidator.validateDescription("  Comida "));
        StringBuilder tooLong = new StringBuilder();
        for (int i = 0; i < 121; i++) tooLong.append('x');
        try {
            ExpenseInputValidator.validateDescription(" ");
            fail("La descripción vacía debe rechazarse.");
        } catch (IllegalArgumentException expected) {
            assertEquals("La descripción es obligatoria y debe tener hasta 120 caracteres.",
                    expected.getMessage());
        }
        try {
            ExpenseInputValidator.validateDescription(tooLong.toString());
            fail("La descripción demasiado larga debe rechazarse.");
        } catch (IllegalArgumentException expected) {
            assertEquals("La descripción es obligatoria y debe tener hasta 120 caracteres.",
                    expected.getMessage());
        }
    }

    private void assertInvalidAmount(String value) {
        try {
            ExpenseInputValidator.parseAmount(value);
            fail("Importe inválido aceptado: " + value);
        } catch (IllegalArgumentException expected) {
        }
    }
}
