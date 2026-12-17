# Desafío Técnico – API de Tipo de Cambio

[![CI](https://github.com/ttiziu/test-exchange-service/actions/workflows/ci.yml/badge.svg)](https://github.com/ttiziu/test-exchange-service/actions/workflows/ci.yml)

Microservicio en Java 17 + Spring Boot que consume **ExchangeRate-API** mediante **OpenFeign**, expone un endpoint REST para convertir montos entre monedas y registra cada conversión en **H2** (en memoria).

## Stack

| Tecnología | Versión |
|---|---|
| Java | 17 |
| Spring Boot | 4.0.6 |
| Spring Cloud OpenFeign | 2025.1.1 |
| Resilience4j (retry + circuit breaker) | 2.3.0 |
| springdoc-openapi (Swagger UI) | 3.3.0 |
| H2 + Spring Data JPA | runtime |
| JUnit 5, Mockito, AssertJ, MockMvc, WireMock | tests |
| Maven | wrapper incluido (`mvnw`) |

### Versión de Spring Boot

El proyecto usa **Spring Boot 4.0.6, Spring Cloud 2025.1.1 y Java 17 tal como venían en el repositorio base** proporcionado para el reto ([commit `6448ea4`](https://github.com/FranklinRuiz/test-exchange-service/commit/6448ea4), anterior al fork). El enunciado solicita "Java 17 o superior" y "Spring Boot" sin fijar una versión, por lo que se **respetó la base** para no introducir cambios fuera del alcance.

Las librerías añadidas se eligieron compatibles con esa versión: springdoc-openapi **3.x** (la línea para Spring Boot 4) y los módulos *core* de Resilience4j (independientes de la versión de Spring). Si el cliente requiriera Spring Boot 3.x, la migración sería acotada: el dominio no depende del framework y los cambios se concentrarían en el `pom.xml` (versiones de Spring Boot, Spring Cloud y springdoc 2.x) y en los paquetes de algunas anotaciones de test.

## Cómo ejecutar

Requisitos: **JDK 17** (no hace falta instalar Maven) y la **API key de ExchangeRate-API** (la indicada en el documento del reto).

La API key **no está en el repositorio**: se lee únicamente de la variable de entorno `EXCHANGE_RATE_API_KEY`. Si no está definida, la aplicación no arranca e indica qué variable falta.

```bash
export EXCHANGE_RATE_API_KEY=<tu_api_key>
./mvnw spring-boot:run
```

La aplicación levanta en `http://localhost:8080`, con el perfil `dev` por defecto.

### Perfiles de configuración

| Archivo | Contenido |
|---|---|
| `application.yaml` | Común a todos los entornos: proveedor externo, timeouts, reintento y circuit breaker |
| `application-dev.yaml` | **Desarrollo (por defecto)**: H2 en memoria, consola H2 habilitada, SQL visible en el log (`show-sql`), Hibernate crea el esquema |
| `application-prod.yaml` | **Producción**: consola H2 deshabilitada, sin logs SQL, conexión a BD por variables de entorno, Hibernate solo **valida** el esquema, Swagger deshabilitado por defecto |

Ejecución con el perfil de producción:

```bash
export SPRING_PROFILES_ACTIVE=prod
export EXCHANGE_RATE_API_KEY=<tu_api_key>
export DB_URL=<jdbc_url> DB_USERNAME=<usuario> DB_PASSWORD=<password>
./mvnw spring-boot:run
```

| Variable (prod) | Obligatoria | Descripción |
|---|---|---|
| `EXCHANGE_RATE_API_KEY` | Sí | API key de ExchangeRate-API |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Sí | Conexión a la base de datos |
| `DB_DDL_AUTO` | No (`validate`) | Estrategia de esquema de Hibernate; en producción el esquema se gestionaría con Flyway/Liquibase |
| `SWAGGER_ENABLED` | No (`false`) | Publica `/swagger-ui.html` y `/v3/api-docs` |

> El proyecto solo incluye el driver de H2. Para una base de datos real (p. ej. PostgreSQL) basta con añadir su driver al `pom.xml`; el código no cambia.

## Documentación de la API (OpenAPI / Swagger)

Con la aplicación levantada en el perfil `dev`:

| Recurso | URL |
|---|---|
| Swagger UI (probar los endpoints desde el navegador) | http://localhost:8080/swagger-ui.html |
| Especificación OpenAPI (JSON) | http://localhost:8080/v3/api-docs |

La especificación documenta los dos endpoints, ejemplos de request/response y todos los códigos de error (400, 422, 500, 503) con su formato `ProblemDetail`.

### Ejecutar los tests

Los tests **no necesitan la API key** ni conexión a internet: usan un valor falso (`src/test/resources/application.properties`) y un proveedor simulado.

```bash
./mvnw test
```

**Evidencia:** la batería completa se ejecuta automáticamente en **GitHub Actions** en cada push ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)). El resultado de cada ejecución, con el detalle de cada prueba, está en la pestaña [Actions](https://github.com/ttiziu/test-exchange-service/actions/workflows/ci.yml) y en el badge del inicio de este README.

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
  "montoConvertido": 347.62,
  "monedaOrigen": "USD",
  "monedaDestino": "PEN",
  "tipoCambio": 3.4762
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

### Consola H2 (solo perfil `dev`)

`http://localhost:8080/h2-console` — JDBC URL `jdbc:h2:mem:testdb`, usuario `sa`, password `password`. Tabla: `CONVERSIONS`. En el perfil `prod` está deshabilitada.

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
| Circuit breaker | se abre con ≥ 50 % de **peticiones** fallidas entre las últimas 10 (mín. 5); permanece abierto 30 s; luego deja pasar 2 peticiones de prueba | Con el circuito abierto se responde 503 al instante, sin llamar al proveedor ni reintentar |

**Cómo se contabilizan los reintentos.** El circuit breaker **envuelve** al retry: `CircuitBreaker(Retry(llamada))`. El circuito registra **peticiones**, no intentos:

| Petición | Intentos al proveedor | Registro en el circuito |
|---|---|---|
| Responde al primer intento | 1 | 1 éxito |
| Falla una vez y se recupera en el reintento | 2 | 1 éxito |
| Agota los 3 intentos | 3 | 1 fallo |
| Circuito abierto | 0 | rechazada sin llamar |

Así, los umbrales (`sliding-window-size`, `minimum-number-of-calls`) significan exactamente lo que dicen: el circuito se abre cuando, de las últimas 10 peticiones de clientes (y con al menos 5), la mitad o más agotaron sus reintentos. Con el orden inverso, cada intento contaría por separado y 2 peticiones fallidas (6 intentos) bastarían para superar el mínimo de 5 y abrir el circuito. `ExchangeRateApiAdapterTest.elCircuitoCuentaPeticionesNoIntentos` verifica este comportamiento.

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
    └── config                    Beans de dominio y Clock; reintento y circuit breaker (Resilience4j); OpenAPI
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
| Circuit breaker por fuera del retry | El circuito cuenta peticiones de clientes, no intentos, y sus umbrales son fáciles de interpretar |
| Perfiles `dev` / `prod` | H2, su consola y los logs SQL quedan solo en desarrollo; producción toma la BD de variables de entorno |
| OpenAPI con springdoc | Documentación generada desde el código, siempre sincronizada; Swagger UI para probar los endpoints |
| Integración continua (GitHub Actions) | Evidencia pública y reproducible de que todas las pruebas pasan en cada cambio |
| Spring Boot 4.0.6 (del repositorio base) | Se respetó la versión entregada; el enunciado no fija una versión |
| Pruebas unitarias | Validar las reglas de negocio |
| Pruebas de integración | Comprobar el endpoint y la persistencia de punta a punta |

## Tests

48 tests (unitarios + integración). Ninguno llama a la API real. Se ejecutan en GitHub Actions en cada push.

| Test | Qué cubre |
|---|---|
| `CurrencyCodeTest`, `MoneyTest`, `ConversionTest` | Reglas de los Value Objects y de la entidad (validación, cálculo, redondeo) |
| `CurrencyConversionServiceTest` | Servicio de dominio, caso misma moneda |
| `ExchangeRateApiAdapterTest` | Traducción de respuestas/errores; reintento solo en fallos transitorios; el circuit breaker cuenta peticiones y no intentos |
| `ConversionApplicationServiceTest` | Orquestación; no se guarda si falla la validación o el proveedor |
| `ConversionControllerTest` | Contrato HTTP y códigos de error (`@WebMvcTest`) |
| `ConversionIntegrationTest` | Flujo completo controller → dominio → H2; verifica que no hay transacción abierta durante la llamada al proveedor |
| `ExternalProviderIntegrationTest` | Flujo completo con **Feign real contra WireMock**: éxito, error 500 con reintentos, timeout, recuperación tras un fallo, 404 sin reintento y circuit breaker abierto (4 peticiones = 12 intentos). En cada fallo verifica el código HTTP y que **no se guarda nada** |
| `PersistenceFailureIntegrationTest` | La base de datos falla al guardar → 500 "Error de persistencia" sin devolver un resultado de conversión |
| `OpenApiDocumentationTest` | La especificación OpenAPI se genera con ambos endpoints y sus códigos de error |
