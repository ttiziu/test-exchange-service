package pe.test.exchange.application.mapper;

import pe.test.exchange.application.dto.ConversionHistoryResponse;
import pe.test.exchange.application.dto.ConversionResponse;
import pe.test.exchange.domain.model.Conversion;

public final class ConversionMapper {

    private ConversionMapper() {
    }

    public static ConversionResponse toResponse(Conversion c) {
        return new ConversionResponse(
                c.getSource().amount(),
                c.getConvertedAmount(),
                c.getSource().currency().value(),
                c.getTargetCurrency().value(),
                c.getExchangeRate());
    }

    public static ConversionHistoryResponse toHistoryResponse(Conversion c) {
        return new ConversionHistoryResponse(
                c.getId(),
                c.getSource().amount(),
                c.getConvertedAmount(),
                c.getSource().currency().value(),
                c.getTargetCurrency().value(),
                c.getExchangeRate(),
                c.getCreatedAt());
    }
}
