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

Requisito: **JDK 17** (no hace falta instalar Maven).

```bash
./mvnw spring-boot:run
```

La aplicación levanta en `http://localhost:8080`.

La API key se lee de la variable de entorno `EXCHANGE_RATE_API_KEY`; si no existe se usa la key proporcionada para el reto (ver `application.yaml`):

```bash
EXCHANGE_RATE_API_KEY=tu_key ./mvnw spring-boot:run
```

### Ejecutar los tests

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
| Error inesperado | 500 (sin exponer detalles internos) |

Casos borde:
- Los códigos de moneda se normalizan (`" usd "` → `USD`).
- Si origen y destino son la misma moneda, se aplica tipo de cambio `1` **sin llamar** a la API externa.
- El monto convertido se redondea a 2 decimales (`HALF_UP`); los cálculos usan `BigDecimal`, nunca `double`.
- Si la API externa falla, **no se guarda** nada en la base de datos.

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
│   ├── service                   ConversionApplicationService (caso de uso, transaccional)
│   ├── dto                       Request / Response
│   ├── mapper                    ConversionMapper (dominio → DTO)
│   └── exception                 GlobalExceptionHandler (excepción → HTTP)
└── infrastructure
    ├── external                  Cliente Feign + ExchangeRateApiAdapter (implementa el puerto)
    ├── persistence               Entidad JPA + ConversionRepositoryAdapter (implementa el repositorio)
    └── config                    Registro de beans de dominio y Clock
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
| API key configurable por variable de entorno | Se puede sobreescribir con `EXCHANGE_RATE_API_KEY`; se deja la key del reto por defecto para que el proyecto corra sin configuración |
| La API key no se escribe en los logs | Evitar fugas de credenciales |
| Misma moneda → tipo de cambio 1 sin llamar a la API | Evitar una llamada externa innecesaria |
| Si la API externa falla, no se guarda nada | Evitar registros inconsistentes en la base de datos |
| `Clock` inyectado | Poder probar la fecha de la operación |
| Pruebas unitarias | Validar las reglas de negocio |
| Pruebas de integración | Comprobar el endpoint y la persistencia de punta a punta |

## Tests

33 tests (unitarios + integración):

| Test | Qué cubre |
|---|---|
| `CurrencyCodeTest`, `MoneyTest`, `ConversionTest` | Reglas de los Value Objects y de la entidad (validación, cálculo, redondeo) |
| `CurrencyConversionServiceTest` | Servicio de dominio, caso misma moneda |
| `ExchangeRateApiAdapterTest` | Traducción de respuestas/errores de la API externa |
| `ConversionApplicationServiceTest` | Orquestación; no se guarda si falla la validación o el proveedor |
| `ConversionControllerTest` | Contrato HTTP y códigos de error (`@WebMvcTest`) |
| `ConversionIntegrationTest` | Flujo completo controller → dominio → H2 con proveedor simulado |
