package pe.test.exchange.infrastructure.persistence;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import pe.test.exchange.domain.model.Conversion;
import pe.test.exchange.domain.model.CurrencyCode;
import pe.test.exchange.domain.model.Money;
import pe.test.exchange.domain.repository.ConversionRepository;

import java.util.List;

/** Implementación del repositorio de dominio sobre Spring Data JPA (H2). */
@Repository
@RequiredArgsConstructor
public class ConversionRepositoryAdapter implements ConversionRepository {

    private final SpringDataConversionRepository jpaRepository;

    @Override
    public Conversion save(Conversion conversion) {
        return toDomain(jpaRepository.save(toEntity(conversion)));
    }

    @Override
    public List<Conversion> findAll() {
        return jpaRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .map(ConversionRepositoryAdapter::toDomain)
                .toList();
    }

    private static ConversionEntity toEntity(Conversion c) {
        return new ConversionEntity(
                c.getId(),
                c.getSource().amount(),
                c.getSource().currency().value(),
                c.getTargetCurrency().value(),
                c.getExchangeRate(),
                c.getConvertedAmount(),
                c.getCreatedAt());
    }

    private static Conversion toDomain(ConversionEntity e) {
        return Conversion.restore(
                e.getId(),
                Money.of(e.getAmount(), e.getSourceCurrency()),
                CurrencyCode.of(e.getTargetCurrency()),
                e.getExchangeRate(),
                e.getConvertedAmount(),
                e.getCreatedAt());
    }
}
