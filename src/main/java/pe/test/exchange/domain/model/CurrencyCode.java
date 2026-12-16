package pe.test.exchange.domain.model;

import pe.test.exchange.domain.exception.InvalidConversionException;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Value Object: código de moneda ISO 4217 (3 letras). Inmutable y auto-validado.
 */
public record CurrencyCode(String value) {

    private static final Pattern ISO_4217 = Pattern.compile("^[A-Z]{3}$");

    public CurrencyCode {
        if (value == null || value.isBlank()) {
            throw new InvalidConversionException("La moneda es obligatoria");
        }
        value = value.trim().toUpperCase(Locale.ROOT);
        if (!ISO_4217.matcher(value).matches()) {
            throw new InvalidConversionException("Código de moneda inválido: " + value + " (se esperan 3 letras, ej. USD)");
        }
    }

    public static CurrencyCode of(String value) {
        return new CurrencyCode(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
