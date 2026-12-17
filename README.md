# Desafío Técnico – API de Tipo de Cambio

Microservicio en Java 17 + Spring Boot que consume **ExchangeRate-API** mediante **OpenFeign**, expone un endpoint REST para convertir montos entre monedas y registra cada conversión en **H2** (en memoria).

## Stack

| Tecnología | Versión |
|---|---|
| Java | 17 |
| Spring Boot | 4.0.6 |
| Spring Cloud OpenFeign | 2025.1.1 |
| H2 + Spring Data JPA | runtime |
| JUnit 5, Mockito, AssertJ, MockMvc | tests |
| Maven | wrapper incluido (`mvnw`) |

## Cómo ejecutar

Requisitos: **JDK 17** (no hace falta instalar Maven) y la **API key de ExchangeRate-API** (la indicada en el documento del reto).

La API key **no está en el repositorio**: se lee únicamente de la variable de entorno `EXCHANGE_RATE_API_KEY`. Si no está definida, la aplicación no arranca e indica qué variable falta.

```bash
export EXCHANGE_RATE_API_KEY=<tu_api_key>
./mvnw spring-boot:run
```

La aplicación levanta en `http://localhost:8080`.

### Ejecutar los tests

Los tests **no necesitan la API key** ni conexión a internet: usan un valor falso (`src/test/resources/application.properties`) y un proveedor simulado.

```bash
./mvnw test
```

## Endpoints

### `POST /api/conversion` — convertir un monto

**Request**
```bash
curl -X POST http://localhost:8080/api/conversion \
  -H "Content-Type: application/json" \
  -d '{"monto": 100, "monedaOrigen": "USD", "monedaDestino": "PEN"}'
```

**Response `200 OK`**
```json
{
  "monto": 100,
  "montoConvertido": 347.90,
  "monedaOrigen": "USD",
  "monedaDestino": "PEN",
  "tipoCambio": 3.4790
}
```

> El tipo de cambio es el real del día, devuelto por ExchangeRate-API.

### `GET /api/conversion` — historial de conversiones guardadas

**Response `200 OK`** (más recientes primero)
```json
[
  {
    "id": 1,
    "monto": 100.0000,
    "montoConvertido": 347.90,
    "monedaOrigen": "USD",
    "monedaDestino": "PEN",
    "tipoCambio": 3.479000,
    "fecha": "2026-12-16T06:15:56.652878"
  }
]
```

### Consola H2

`http://localhost:8080/h2-console` — JDBC URL `jdbc:h2:mem:testdb`, usuario `sa`, password `password`. Tabla: `CONVERSIONS`.

## Manejo de errores

Los errores siguen el formato estándar **RFC 7807 (`ProblemDetail`)**:

```json
{
  "type": "about:blank",
  "title": "Moneda no soportada",
  "status": 422,
  "detail": "Moneda no soportada: XYZ",
  "instance": "/api/conversion"
}
```

| Caso | HTTP |
|---|---|
| Monto nulo, cero o negativo | 400 |
| Moneda vacía o con formato inválido (no son 3 letras) | 400 |
| JSON malformado | 400 |
| Moneda con formato válido pero no soportada (ej. `XYZ`) | 422 |
| ExchangeRate-API caída, sin respuesta (timeout), key inválida o cuota agotada | 503 |
| Circuit breaker abierto (el proveedor viene fallando) | 503 inmediato, sin llamar al proveedor |
| No se pudo guardar la conversión en la base de datos | 500 "Error de persistencia" |
| Error inesperado | 500 (sin exponer detalles internos) |

Casos borde:
- Los códigos de moneda se normalizan (`" usd "` → `USD`).
- Si origen y destino son la misma moneda, se aplica tipo de cambio `1` **sin llamar** a la API externa.
- El monto convertido se redondea a 2 decimales (`HALF_UP`); los cálculos usan `BigDecimal`, nunca `double`.
- Si la API externa falla, **no se guarda** nada en la base de datos.

## Resiliencia frente al proveedor externo

La llamada a ExchangeRate-API está protegida con **Resilience4j** (`infrastructure/config/ResilienceConfig.java`, valores en `application.yaml` → `exchange-rate.resilience`):

| Mecanismo | Configuración | Comportamiento |
|---|---|---|
| Timeouts (OpenFeign) | conexión 3 s, lectura 5 s | Una llamada colgada no bloquea el hilo indefinidamente |
| Reintento | 3 intentos, backoff exponencial (300 ms, 600 ms) | Solo ante fallos **transitorios**: timeout/error de red, HTTP 5xx y 429 |
| Circuit breaker | se abre con ≥ 50 % de fallos en las últimas 10 llamadas (mín. 5); permanece abierto 30 s | Con el circuito abierto se responde 503 al instante, sin llamar al proveedor |

Los errores de cliente (404 moneda no soportada, 403 key inválida) **no se reintentan ni abren el circuito**: repetirlos no cambia el resultado y no indican que el proveedor esté caído.

## Transacciones

La llamada al proveedor externo se hace **fuera de cualquier transacción**. Solo el guardado abre una transacción corta (`JpaRepository.save`), de modo que no se retiene una conexión de base de datos mientras se espera la red (incluidos los reintentos). `ConversionIntegrationTest` verifica que no haya transacción activa durante la llamada al proveedor.

## Arquitectura (DDD)

```
pe.test.exchange
├── domain                        ← Java puro, sin Spring ni JPA
│   ├── model
│   │   ├── Conversion            Entidad / aggregate root (calcula el monto convertido)
│   │   ├── Money                 Value Object (monto > 0 + moneda)
│   │   └── CurrencyCode          Value Object (ISO 4217, 3 letras)
│   ├── service
│   │   ├── CurrencyConversionService   Servicio de dominio
│   │   └── ExchangeRateProvider        Puerto hacia el proveedor de tipos de cambio
│   ├── repository
│   │   └── ConversionRepository        Interfaz de repositorio
│   └── exception                 Excepciones de dominio
├── application
│   ├── controller                ConversionController (REST)
│   ├── service                   ConversionApplicationService (caso de uso; la llamada externa va fuera de la transacción)
│   ├── dto                       Request / Response
│   ├── mapper                    ConversionMapper (dominio → DTO)
│   └── exception                 GlobalExceptionHandler (excepción → HTTP)
└── infrastructure
    ├── external                  Cliente Feign + ExchangeRateApiAdapter (implementa el puerto)
    ├── persistence               Entidad JPA + ConversionRepositoryAdapter (implementa el repositorio)
    └── config                    Beans de dominio y Clock; reintento y circuit breaker (Resilience4j)
```

## Decisiones de diseño

| Implementación | Justificación |
|---|---|
| Entidades JPA separadas del dominio | El dominio no depende de la infraestructura; cambiar H2 por otra base de datos no toca el dominio |
| Value Objects (`Money`, `CurrencyCode`) | Un monto o una moneda inválidos no pueden existir; la validación está en un solo lugar |
| Puertos y adaptadores (`ExchangeRateProvider`, `ConversionRepository`) | El dominio define las interfaces y la infraestructura las implementa; cambiar de proveedor de tipo de cambio no toca el dominio |
| Adaptador de la API externa (anti-corruption layer) | Traduce las respuestas y errores HTTP del proveedor (ej. 404 `unsupported-code`) a excepciones de dominio |
| `BigDecimal` en lugar de `double` | Evitar errores de precisión en montos monetarios |
| DTOs independientes | No exponer las entidades internas en la API |
| Inyección por constructor | Facilitar el testing y reducir el acoplamiento |
| `@RestControllerAdvice` | Centralizar el manejo de excepciones |
| Errores en formato `ProblemDetail` (RFC 7807) | Respuestas de error estándar y consistentes |
| Timeouts de OpenFeign (conexión 3 s, lectura 5 s) | Evitar esperas indefinidas si la API externa no responde; se devuelve 503 |
| API key solo por variable de entorno (sin valor por defecto) | No exponer credenciales en el repositorio; la app no arranca si falta |
| La API key no se escribe en los logs | Evitar fugas de credenciales |
| Misma moneda → tipo de cambio 1 sin llamar a la API | Evitar una llamada externa innecesaria |
| Si la API externa falla, no se guarda nada | Evitar registros inconsistentes en la base de datos |
| `Clock` inyectado | Poder probar la fecha de la operación |
| Llamada externa fuera de la transacción | No retener conexiones de BD mientras se espera la red o se reintenta |
| Reintento solo para fallos transitorios + circuit breaker | Recuperarse de fallos momentáneos sin saturar un proveedor caído; los errores de cliente fallan rápido |
| Pruebas unitarias | Validar las reglas de negocio |
| Pruebas de integración | Comprobar el endpoint y la persistencia de punta a punta |

## Tests

45 tests (unitarios + integración). Ninguno llama a la API real.

| Test | Qué cubre |
|---|---|
| `CurrencyCodeTest`, `MoneyTest`, `ConversionTest` | Reglas de los Value Objects y de la entidad (validación, cálculo, redondeo) |
| `CurrencyConversionServiceTest` | Servicio de dominio, caso misma moneda |
| `ExchangeRateApiAdapterTest` | Traducción de respuestas/errores; reintento solo en fallos transitorios; apertura del circuit breaker |
| `ConversionApplicationServiceTest` | Orquestación; no se guarda si falla la validación o el proveedor |
| `ConversionControllerTest` | Contrato HTTP y códigos de error (`@WebMvcTest`) |
| `ConversionIntegrationTest` | Flujo completo controller → dominio → H2; verifica que no hay transacción abierta durante la llamada al proveedor |
| `ExternalProviderIntegrationTest` | Flujo completo con **Feign real contra WireMock**: éxito, error 500 con reintentos, timeout, recuperación tras un fallo, 404 sin reintento y circuit breaker abierto. En cada fallo verifica el código HTTP y que **no se guarda nada** |
| `PersistenceFailureIntegrationTest` | La base de datos falla al guardar → 500 "Error de persistencia" sin devolver un resultado de conversión |
