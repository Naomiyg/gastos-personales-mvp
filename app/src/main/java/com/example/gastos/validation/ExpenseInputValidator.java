package com.example.gastos.validation;

public final class ExpenseInputValidator {
    private ExpenseInputValidator() {}

    public static double parseAmount(String input) {
        String value = input == null ? "" : input.trim();
        int comma = value.indexOf(',');
        if (comma >= 0) {
            if (value.indexOf('.') >= 0 || comma != value.lastIndexOf(',')) {
                throw new IllegalArgumentException("Usa un solo separador decimal: punto o coma.");
            }
            value = value.replace(',', '.');
        }

        final double amount;
        try {
            amount = Double.parseDouble(value);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("El importe debe ser un número válido.");
        }
        if (!Double.isFinite(amount) || amount <= 0 || amount > 10_000_000) {
            throw new IllegalArgumentException(
                    "El importe debe ser mayor que cero y menor o igual a 10,000,000.");
        }
        return amount;
    }

    public static String validateDescription(String input) {
        String description = input == null ? "" : input.trim();
        if (description.isEmpty() || description.length() > 120) {
            throw new IllegalArgumentException(
                    "La descripción es obligatoria y debe tener hasta 120 caracteres.");
        }
        return description;
    }
}
