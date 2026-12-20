# Catálogo de productos financieros y solicitudes de apertura

Dos microservicios en **Java 21 + Spring Boot 3.4** que digitalizan el catálogo de productos del banco (cuentas de ahorros, corrientes, CDT, tarjetas de crédito y créditos de consumo) y las solicitudes de apertura de los clientes.

| Microservicio | Responsabilidad | Base de datos |
|---|---|---|
| `productos-service` | Dueño del catálogo: registrar, consultar, listar, actualizar, desactivar y reactivar productos | PostgreSQL `productos_db` |
| `solicitudes-service` | Crear solicitudes de apertura, aprobarlas (asesor) y consultarlas | PostgreSQL `solicitudes_db` |

Se comunican de dos formas:

- **REST (síncrona):** al crear o aprobar una solicitud, `solicitudes` consulta a `productos` para validar.
- **Kafka (asíncrona):** al desactivar un producto, `productos` publica un evento; `solicitudes` lo consume y rechaza las solicitudes pendientes de ese producto con el motivo `producto desactivado`.

---

## 1. Descripción y decisiones técnicas

### Arquitectura de cada microservicio (hexagonal pragmática)

```
domain/          → modelo y reglas de negocio (Producto, Solicitud, ReglasApertura), excepciones
application/     → casos de uso (servicios) y puertos (interfaces hacia afuera)
infrastructure/  → adaptadores: web (controladores), cliente REST, Kafka, configuración
```

- **Las reglas de negocio viven en el dominio**, no en los controladores ni en los servicios. Por ejemplo, `Producto.actualizar()` lanza error si el producto está inactivo, y `ReglasApertura.motivoRechazo()` es una función pura que decide si una solicitud queda pendiente o rechazada. Así no se pueden saltar las reglas desde ningún caso de uso y se prueban sin Spring.
- **Puertos y adaptadores donde aportan valor:** `ProductoClient` (solicitudes → productos) y `ProductoEventPublisher` (productos → broker) son interfaces. El caso de uso no sabe si detrás hay REST, Kafka o un mock; por eso se prueba fácil y se podría cambiar Kafka por RabbitMQ tocando solo el adaptador.
- **Decisión consciente:** las entidades JPA están en el dominio (con anotaciones). Separar entidad de persistencia y modelo de dominio duplicaría clases y mapeos sin beneficio real en un servicio de este tamaño. Si el dominio creciera, ese sería el siguiente paso.

### ¿Por qué Kafka y no RabbitMQ?

- **El evento es un hecho de negocio** ("el producto X se desactivó") que en un banco probablemente le interese a más consumidores en el futuro (notificaciones, analítica, auditoría). Kafka guarda el log de eventos y cada consumidor lee a su ritmo con su propio *consumer group*, sin que productos tenga que saber quién escucha.
- **Orden por producto:** la clave del mensaje es el código del producto, así todos sus eventos caen en la misma partición y se procesan en orden.
- **Reprocesamiento:** si `solicitudes` está caído, los mensajes esperan en el tópico; al volver, continúa desde su último offset.
- RabbitMQ también habría funcionado (es excelente para colas de trabajo y enrutamiento), pero para eventos de dominio publicados a múltiples interesados Kafka encaja mejor y es el estándar más común en banca.

### Garantías de la comunicación

| Riesgo | Cómo se maneja |
|---|---|
| Productos no responde al crear una solicitud | Timeout (1 s conexión / 2 s lectura) + 3 reintentos con espera exponencial + circuit breaker (Resilience4j). Si falla, responde **503 con `Retry-After: 30`** y **no guarda nada**: la solicitud no se pierde en silencio ni queda en un estado inconsistente; el cliente sabe que debe reintentar. |
| Productos no responde al aprobar | Mismo manejo: 503 y la solicitud **sigue PENDIENTE**. Nunca se aprueba sin confirmar que el producto sigue activo. |
| Evento publicado pero la transacción hizo rollback | El evento se publica **después del commit** (`TransactionSynchronization.afterCommit`). |
| Evento entregado dos veces (Kafka garantiza *at-least-once*) | Consumidor **idempotente**: tabla `evento_procesado` con el `eventId`. Registrar el evento y rechazar las solicitudes ocurre en la **misma transacción**. |
| Evento que no se puede procesar | Reintentos con espera exponencial; si sigue fallando va a la *Dead Letter Topic* `<tópico>-dlt`. Un JSON inválido va directo a la DLT (no tiene sentido reintentarlo). |
| Aprobación y evento de desactivación al mismo tiempo | **Bloqueo optimista** (`@Version`): el `UPDATE` masivo del evento sube la versión, así la aprobación concurrente falla con 409 en lugar de aprobar una solicitud de un producto desactivado. |
| Dos solicitudes iguales al mismo tiempo | Validación en el servicio **y** índice único parcial en PostgreSQL (`WHERE estado = 'PENDIENTE'`) como última defensa. |

### Otras decisiones

- **Caché Caffeine** en la consulta por código (la más usada). Se actualiza con `@CachePut` en cada cambio (actualizar, desactivar, activar) y está envuelta en `TransactionAwareCacheManagerProxy`, así que solo se escribe si la transacción hace commit. Caffeine (en memoria) basta para una instancia; con varias réplicas usaría Redis.
- **Llamada HTTP fuera de la transacción de BD:** `crear()` y `aprobar()` no abren transacción mientras esperan la red, para no retener conexiones del pool.
- **Errores en formato RFC 7807** (`application/problem+json`) con `correlationId` en cada respuesta: 400 validación, 404 no existe, 409 conflicto de estado o duplicado, 422 regla de negocio, 503 dependencia caída.
- **Identificadores:** la solicitud usa UUID (no se puede adivinar el id de la solicitud de otro cliente).
- **Defensa en profundidad:** las reglas críticas (tasa 0–100, monto ≥ 0, USD solo en ahorros/CDT, estados válidos) también están como `CHECK` en la base de datos.
- **Flyway** versiona el esquema; Hibernate solo lo valida (`ddl-auto: validate`).

---

## 2. Requisitos previos

| Herramienta | Versión | Para qué |
|---|---|---|
| Git | 2.x | Clonar el repositorio |
| Docker | 24 o superior, con **Docker Compose v2** (`docker compose`) | Levantar todo |

No hace falta instalar Java ni Maven: las imágenes se compilan dentro de Docker (build multi-etapa). Solo para correr las pruebas fuera de Docker se necesita **Java 21** y **Maven 3.9** (ver sección 5).

Puertos que deben estar libres: `8081`, `8082`, `5432`, `5433`, `29092`, `8090`.

---

## 3. Instalación paso a paso

```bash
# 1. Clonar
git clone https://github.com/Lau-Are/prueba-tecnica-lider-java.git
cd prueba-tecnica-lider-java

# 2. Configurar variables de entorno (credenciales solo para el entorno local)
cp .env.example .env
#    En Windows (PowerShell): Copy-Item .env.example .env

# 3. Levantar todo (la primera vez tarda unos minutos mientras descarga dependencias y compila)
docker compose up --build -d

# 4. Verificar que todo esté arriba (los servicios deben quedar "healthy")
docker compose ps
```

Para ver los logs: `docker compose logs -f productos-service solicitudes-service`
Para apagar: `docker compose down` (agrega `-v` para borrar también los datos).

Al arrancar, Flyway crea las tablas y carga **5 productos de ejemplo** (`AHO-001`, `AHO-USD-01`, `CDT-360`, `TC-ORO` y `CC-PYME` inactivo) para probar de inmediato.

---

## 4. Direcciones y puertos

| Componente | URL |
|---|---|
| Productos API | http://localhost:8081/api/v1/productos |
| Productos Swagger | http://localhost:8081/swagger-ui.html |
| Solicitudes API | http://localhost:8082/api/v1/solicitudes |
| Solicitudes Swagger | http://localhost:8082/swagger-ui.html |
| Health checks | http://localhost:8081/actuator/health · http://localhost:8082/actuator/health |
| Estado del circuit breaker | http://localhost:8082/actuator/circuitbreakers |
| Kafka UI (ver tópicos y mensajes) | http://localhost:8090 |
| PostgreSQL productos / solicitudes | `localhost:5432` / `localhost:5433` |
| Kafka (desde el equipo anfitrión) | `localhost:29092` |

No se implementó seguridad, así que no hay usuarios de prueba.

---

## 5. Cómo correr las pruebas

Con Java 21 y Maven instalados:

```bash
cd productos-service && mvn verify && cd ..
cd solicitudes-service && mvn verify && cd ..
```

Sin Java instalado, usando solo Docker:

```bash
docker run --rm -v "$PWD/productos-service":/app -w /app maven:3.9-eclipse-temurin-21 mvn -B verify
docker run --rm -v "$PWD/solicitudes-service":/app -w /app maven:3.9-eclipse-temurin-21 mvn -B verify
```

El reporte de cobertura queda en `target/site/jacoco/index.html` de cada servicio.

**Qué se prueba (JUnit 5 + Mockito + AssertJ):**

- *Dominio:* todas las reglas de negocio (tasa, monto, USD, producto inactivo, idempotencia de desactivar, reglas de apertura).
- *Casos de uso:* crear/aprobar solicitudes **simulando las respuestas del microservicio de productos** con un mock de `ProductoClient` (activo, inactivo, inexistente, caído).
- *Cliente REST:* `MockRestServiceServer` simula las respuestas HTTP reales de productos (JSON, 404, 500).
- *Kafka:* el consumidor delega mensajes válidos, manda a DLT los inválidos e ignora eventos duplicados.
- *Caché:* un contexto mínimo de Spring verifica que la segunda consulta no va a la BD y que la caché se refresca al actualizar.
- *Controladores:* `@WebMvcTest` verifica códigos HTTP (201, 400, 404, 409, 503 + `Retry-After`).

---

## 6. Ejemplos de uso

Hay una colección de Postman en [`postman/banco-productos.postman_collection.json`](postman/banco-productos.postman_collection.json). Los mismos flujos con `curl`:

**Productos**

```bash
# Registrar
curl -i -X POST http://localhost:8081/api/v1/productos -H "Content-Type: application/json" -d '{
  "codigo":"CDT-180","nombre":"CDT 180 días","tipo":"CDT","descripcion":"CDT a seis meses",
  "tasaInteres":10.5,"montoMinimo":500000,"moneda":"COP"}'

# Regla de negocio: USD solo en ahorros o CDT  -> 422
curl -i -X POST http://localhost:8081/api/v1/productos -H "Content-Type: application/json" -d '{
  "codigo":"TC-USD","nombre":"Tarjeta USD","tipo":"TARJETA_CREDITO","tasaInteres":25,"montoMinimo":0,"moneda":"USD"}'

# Consultar por código (sale de caché desde la segunda vez)
curl http://localhost:8081/api/v1/productos/CDT-360

# Listar con filtros y paginación
curl "http://localhost:8081/api/v1/productos?tipo=CDT&estado=ACTIVO&tasaMin=5&tasaMax=15&page=0&size=10"

# Catálogo para la app de clientes (solo activos)
curl http://localhost:8081/api/v1/catalogo

# Actualizar (el código va en la URL y no se modifica)
curl -X PUT http://localhost:8081/api/v1/productos/CDT-360 -H "Content-Type: application/json" -d '{
  "nombre":"CDT 360 días","tipo":"CDT","tasaInteres":11.8,"montoMinimo":1000000,"moneda":"COP"}'

# Desactivar (publica el evento en Kafka) y reactivar
curl -X PATCH http://localhost:8081/api/v1/productos/CDT-360/desactivar
curl -X PATCH http://localhost:8081/api/v1/productos/CDT-360/activar
```

**Solicitudes**

```bash
# Crear: queda PENDIENTE
curl -i -X POST http://localhost:8082/api/v1/solicitudes -H "Content-Type: application/json" \
  -H "X-Correlation-Id: demo-123" -d '{
  "documentoCliente":"1020304050","codigoProducto":"CDT-360","montoInicial":2000000,"moneda":"COP"}'

# Crear: queda RECHAZADA con motivo (no cubre el monto mínimo)
curl -X POST http://localhost:8082/api/v1/solicitudes -H "Content-Type: application/json" -d '{
  "documentoCliente":"1020304050","codigoProducto":"CDT-360","montoInicial":1000,"moneda":"COP"}'

# Aprobar (reemplaza <id>)
curl -X PATCH http://localhost:8082/api/v1/solicitudes/<id>/aprobar

# Consultar una y listar las de un cliente
curl http://localhost:8082/api/v1/solicitudes/<id>
curl "http://localhost:8082/api/v1/solicitudes?documentoCliente=1020304050"
```

**Demostrar el flujo por eventos:** crea una solicitud pendiente de `CDT-360`, desactiva `CDT-360` y vuelve a consultar la solicitud: estará `RECHAZADA` con motivo `producto desactivado`. El mensaje se ve en Kafka UI (http://localhost:8090).

**Demostrar la resiliencia:** `docker compose stop productos-service` y crea una solicitud: responde 503 con un mensaje claro y no se guarda nada. Tras varios fallos el circuito se abre (`/actuator/circuitbreakers`) y la respuesta es inmediata. `docker compose start productos-service` para volver.

**Correlation ID:** envía `X-Correlation-Id` (o se genera uno). Viaja de solicitudes a productos por HTTP y de productos a solicitudes como header de Kafka, y aparece en todas las líneas de log: `docker compose logs | grep demo-123`.

---

## 7. Puntos adicionales implementados

- [x] Arquitectura hexagonal (pragmática) y patrones: Ports & Adapters, Specification (filtros dinámicos), Anti-Corruption Layer (`ProductoInfo`), modelo de dominio rico.
- [x] Caché en productos con Spring Cache + Caffeine, actualizada al cambiar el producto y solo tras commit.
- [x] Resiliencia con Resilience4j: timeout, reintentos con backoff exponencial y circuit breaker.
- [x] Consumidor idempotente (tabla de eventos procesados) + Dead Letter Topic.
- [x] Identificador de correlación entre microservicios (HTTP y Kafka) en los logs.
- [x] Documentación OpenAPI/Swagger.
- [x] Reporte de cobertura con JaCoCo.
- [x] Pipeline de CI con GitHub Actions (pruebas + cobertura + build de imágenes).
- [ ] API Gateway, Spring Security + JWT, Testcontainers y frontend Angular: no implementados (ver sección 8).

---

## 8. Supuestos y mejoras con más tiempo

**Supuestos**

1. **Duplicado = 409, no "rechazada":** si el cliente ya tiene una solicitud pendiente del mismo producto, la nueva no se crea y se responde 409. Lo interpreto como protección contra doble envío, no como una solicitud que deba quedar registrada.
2. **Productos caído = 503 sin guardar:** la solicitud no se registra; el cliente recibe un mensaje claro y `Retry-After`. Alternativa evaluada: guardarla en un estado "por validar" y validar después de forma asíncrona (ver mejoras).
3. **Al aprobar se revalida solo que el producto exista y siga activo**, no el monto ni la moneda: si el banco cambió el monto mínimo después, no parece justo rechazar al cliente que ya cumplía. Si el producto ya no está activo, la solicitud pasa a `RECHAZADA` con motivo `producto desactivado` (respuesta 200 con el nuevo estado).
4. **Reactivación:** se agregó `PATCH /productos/{codigo}/activar`, porque la regla "un producto inactivo no se puede actualizar hasta que se reactive" requiere poder reactivarlo. Reactivar no revive las solicitudes ya rechazadas.
5. **Listado interno vs. catálogo de clientes:** `GET /productos` lista todo (con filtro opcional de estado) para las áreas comerciales; `GET /catalogo` solo devuelve activos, que es lo que vería la app.
6. Los montos usan `BigDecimal` con 2 decimales; la tasa es efectiva anual en porcentaje.
7. El documento del cliente es numérico de 5 a 15 dígitos (sin tipo de documento, por simplicidad).

**Mejoras**

1. **Transactional Outbox:** hoy el evento se publica después del commit; si Kafka falla justo en ese instante, el evento se pierde (queda en el log de errores). Con Outbox se guarda en una tabla en la misma transacción y un proceso (o Debezium) lo publica con garantía.
2. **Seguridad:** Spring Security + JWT (OAuth2 Resource Server) con roles `ADMIN` (productos) y `ASESOR` (aprobar); el documento del cliente saldría del token, no del cuerpo.
3. **Pruebas de integración con Testcontainers** (PostgreSQL + Kafka reales), incluyendo el índice único parcial y el flujo completo del evento, y una prueba de Resilience4j con WireMock.
4. **API Gateway** (Spring Cloud Gateway) como entrada única, con rate limiting.
5. **Redis** en lugar de Caffeine para caché compartida entre réplicas.
6. **Observabilidad:** Micrometer Tracing + OpenTelemetry (reemplazaría el correlation ID manual), métricas en Prometheus/Grafana y logs en JSON.
7. **Contratos entre servicios** (Spring Cloud Contract o Pact) y esquema del evento versionado (Avro + Schema Registry).
8. Auditoría de quién aprobó cada solicitud y cuándo.

---

## Diagramas

### Arquitectura

```mermaid
flowchart LR
    App([App de clientes / Asesor / Área comercial])

    subgraph Productos["productos-service :8081"]
        PC[REST Controller] --> PS[ProductoService]
        PS --> Cache[(Caché Caffeine)]
        PS --> PR[Repositorio JPA]
        PS --> PUB[Publicador Kafka<br/>after commit]
    end

    subgraph Solicitudes["solicitudes-service :8082"]
        SC[REST Controller] --> SS[SolicitudService]
        SS --> CLI[ProductoClient<br/>RestClient + Resilience4j]
        SS --> SR[Repositorio JPA]
        LIS[Listener Kafka<br/>idempotente] --> H[ProductoDesactivadoHandler]
        H --> SR
    end

    DBP[(PostgreSQL<br/>productos_db)]
    DBS[(PostgreSQL<br/>solicitudes_db)]
    K{{Kafka<br/>productos.producto-desactivado}}
    DLT{{DLT<br/>...-dlt}}

    App -->|HTTP| PC
    App -->|HTTP| SC
    PR --> DBP
    SR --> DBS
    CLI -->|"REST GET /api/v1/productos/{codigo}"| PC
    PUB -->|ProductoDesactivadoEvent| K
    K --> LIS
    LIS -. falla repetida .-> DLT
```

### Modelo de datos

No hay llave foránea entre las bases: `solicitud.codigo_producto` es una **referencia lógica** al otro microservicio (cada servicio es dueño de sus datos).

```mermaid
erDiagram
    PRODUCTO {
        bigserial id PK
        varchar codigo UK "inmutable"
        varchar nombre
        varchar tipo "CUENTA_AHORROS | CUENTA_CORRIENTE | CDT | TARJETA_CREDITO | CREDITO_CONSUMO"
        varchar descripcion
        numeric tasa_interes "0 a 100"
        numeric monto_minimo ">= 0"
        varchar moneda "COP | USD"
        varchar estado "ACTIVO | INACTIVO"
        timestamptz fecha_creacion
        timestamptz fecha_actualizacion
        bigint version "bloqueo optimista"
    }

    SOLICITUD {
        uuid id PK
        varchar documento_cliente
        varchar codigo_producto "referencia lógica a PRODUCTO.codigo"
        numeric monto_inicial
        varchar moneda "COP | USD"
        varchar estado "PENDIENTE | APROBADA | RECHAZADA"
        varchar motivo_rechazo
        timestamptz fecha_creacion
        timestamptz fecha_actualizacion
        bigint version "bloqueo optimista"
    }

    EVENTO_PROCESADO {
        uuid event_id PK
        varchar tipo
        timestamptz fecha_procesado
    }

    PRODUCTO ||..o{ SOLICITUD : "referencia lógica entre servicios (sin FK)"
```

Índice único parcial en `solicitud (documento_cliente, codigo_producto) WHERE estado = 'PENDIENTE'`.

### Secuencia: creación de una solicitud

```mermaid
sequenceDiagram
    autonumber
    actor C as Cliente (app)
    participant S as solicitudes-service
    participant DBS as solicitudes_db
    participant P as productos-service
    participant Ca as Caché Caffeine
    participant DBP as productos_db

    C->>S: POST /api/v1/solicitudes {documento, producto, monto, moneda}
    S->>S: Validar formato (Bean Validation) → 400 si falla
    S->>DBS: ¿Ya hay una PENDIENTE de este cliente y producto?
    alt Ya existe
        S-->>C: 409 Solicitud duplicada
    else No existe
        S->>P: GET /api/v1/productos/{codigo} (timeout, retry, circuit breaker)
        alt Productos responde
            P->>Ca: buscar por código
            alt No está en caché
                P->>DBP: SELECT producto
                P->>Ca: guardar
            end
            P-->>S: 200 producto (o 404)
            S->>S: ReglasApertura: existe, activo, moneda, monto mínimo
            alt Cumple
                S->>DBS: INSERT estado PENDIENTE
                S-->>C: 201 PENDIENTE
            else No cumple
                S->>DBS: INSERT estado RECHAZADA + motivo
                S-->>C: 201 RECHAZADA con motivo
            end
        else Productos no responde (agotó reintentos o circuito abierto)
            S-->>C: 503 + Retry-After (no se guarda nada)
        end
    end
```

### Secuencia complementaria: desactivación por eventos

```mermaid
sequenceDiagram
    autonumber
    actor A as Área comercial
    participant P as productos-service
    participant DBP as productos_db
    participant K as Kafka
    participant S as solicitudes-service
    participant DBS as solicitudes_db

    A->>P: PATCH /api/v1/productos/{codigo}/desactivar
    P->>DBP: UPDATE estado = INACTIVO (y actualiza caché)
    P-->>A: 200 INACTIVO
    Note over P,K: después del commit
    P->>K: ProductoDesactivadoEvent {eventId, codigo}
    K->>S: entrega (al menos una vez)
    S->>DBS: ¿eventId ya procesado?
    alt Nuevo
        S->>DBS: INSERT evento_procesado + UPDATE pendientes → RECHAZADA "producto desactivado" (misma transacción)
    else Duplicado
        S->>S: ignorar
    end
```
