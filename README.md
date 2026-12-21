# Prueba técnica – Líder Técnico Java

Solución a la prueba técnica de catálogo de productos financieros y solicitudes de apertura.

Son dos microservicios en Java 21 con Spring Boot 3.4, cada uno con su propia base de datos PostgreSQL:

- **productos-service** (puerto 8081): es el dueño del catálogo. Permite registrar, consultar, listar con filtros, actualizar, desactivar y reactivar productos.
- **solicitudes-service** (puerto 8082): recibe las solicitudes de apertura de los clientes y permite que el asesor las apruebe.

Entre ellos hay dos tipos de comunicación:

- **REST:** al crear o aprobar una solicitud, solicitudes le pregunta a productos si el producto existe, si está activo, si la moneda coincide y si el monto cubre el mínimo.
- **Kafka:** cuando se desactiva un producto, productos publica un evento y solicitudes rechaza las pendientes de ese producto con el motivo "producto desactivado".

## 1. Solución y decisiones técnicas

### Cómo está organizado el código

Cada servicio sigue una arquitectura hexagonal, aunque sin llevarla al extremo:

- `domain`: entidades, reglas de negocio y excepciones.
- `application`: casos de uso y puertos (interfaces).
- `infrastructure`: controladores, cliente REST, Kafka y configuración.

Las reglas de negocio las puse en el dominio y no en los servicios. Por ejemplo, `Producto.actualizar()` no deja modificar un producto inactivo y `ReglasApertura` decide si una solicitud queda pendiente o rechazada. Así se prueban sin levantar Spring.

Usé interfaces solo donde hay integración con otro sistema: `ProductoClient` para llamar a productos y `ProductoEventPublisher` para publicar en Kafka.

Dejé las entidades JPA dentro del dominio en lugar de tener un modelo de persistencia aparte. Para este tamaño, separar duplica clases y mapeos sin ganar mucho.

### Kafka en vez de RabbitMQ

"Producto desactivado" es un evento de negocio que más adelante le puede interesar a otros (notificaciones, auditoría, analítica). Con Kafka cada consumidor lee con su propio consumer group sin que productos tenga que enterarse.

Uso el código del producto como clave del mensaje, para que los eventos de un mismo producto se procesen en orden. Además, si solicitudes está abajo, los mensajes quedan en el tópico y los procesa cuando vuelve.

RabbitMQ también servía, pero lo veo más para colas de trabajo que para eventos de dominio.

### Qué pasa cuando algo falla

- **Productos no responde al crear una solicitud.** La llamada tiene timeout de 1 s para conectar y 2 s para leer, 3 reintentos con backoff y un circuit breaker de Resilience4j. Si aun así falla, la API responde 503 con `Retry-After` y no guarda nada. Así el cliente sabe que debe intentar más tarde y no queda nada a medias.
- **Productos no responde al aprobar.** Mismo manejo: 503, y la solicitud sigue pendiente. Nunca se aprueba sin confirmar que el producto sigue activo.
- **Un rollback después de publicar el evento.** No puede pasar: el evento se publica después del commit.
- **El mismo evento llega dos veces.** Kafka es at-least-once, así que guardo el `eventId` en la tabla `evento_procesado`. Registrar el evento y rechazar las solicitudes ocurre en la misma transacción.
- **Un evento que no se puede procesar.** Se reintenta y, si sigue fallando, va a la DLT (`<tópico>-dlt`). Un JSON inválido va directo a la DLT.
- **El asesor aprueba justo cuando llega el evento.** Las tablas tienen `@Version` (bloqueo optimista), así que la aprobación falla con 409.
- **Dos solicitudes iguales al mismo tiempo.** Además de validarlo en el servicio, hay un índice único parcial en PostgreSQL (`WHERE estado = 'PENDIENTE'`).

### Otras decisiones

- **Caché Caffeine en la consulta por código**, que es la más usada. Se actualiza con `@CachePut` cuando el producto cambia, y solo si la transacción hace commit. Con varias réplicas la cambiaría por Redis.
- **La llamada HTTP a productos queda fuera de la transacción**, para no tener una conexión de base de datos ocupada mientras se espera la red.
- **Errores en formato `application/problem+json`**, con el `correlationId` en cada respuesta: 400 si los datos son inválidos, 404 si no existe, 409 por conflicto de estado o duplicado, 422 si se viola una regla de negocio y 503 si productos no está disponible.
- **El id de la solicitud es un UUID**, para que no se pueda adivinar el de otro cliente.
- **Las reglas críticas también están como `CHECK` en la base de datos.**
- **El esquema lo maneja Flyway**; Hibernate solo valida (`ddl-auto: validate`).

## 2. Requisitos previos

- Git
- Docker con Docker Compose v2 (el comando `docker compose`)

No hace falta tener Java ni Maven instalados: las imágenes se compilan dentro de Docker. Java 21 y Maven 3.9 solo se necesitan para correr las pruebas por fuera de Docker.

Los puertos `8081`, `8082`, `5432`, `5433`, `29092` y `8090` deben estar libres.

## 3. Instalación

```bash
git clone https://github.com/Lau-Are/prueba-tecnica-lider-java.git
cd prueba-tecnica-lider-java

cp .env.example .env          # en Windows: copy .env.example .env

docker compose up --build -d
docker compose ps             # esperar a que los servicios queden "healthy"
```

La primera vez tarda unos minutos mientras descarga dependencias. Flyway crea las tablas y carga cinco productos de prueba: `AHO-001`, `AHO-USD-01`, `CDT-360`, `TC-ORO` y `CC-PYME` (este último inactivo).

- Logs: `docker compose logs -f productos-service solicitudes-service`
- Apagar: `docker compose down` (con `-v` también borra los datos).

## 4. Direcciones

| | URL |
|---|---|
| Productos | http://localhost:8081/api/v1/productos |
| Swagger productos | http://localhost:8081/swagger-ui.html |
| Solicitudes | http://localhost:8082/api/v1/solicitudes |
| Swagger solicitudes | http://localhost:8082/swagger-ui.html |
| Health | http://localhost:8081/actuator/health · http://localhost:8082/actuator/health |
| Circuit breaker | http://localhost:8082/actuator/circuitbreakers |
| Kafka UI | http://localhost:8090 |
| PostgreSQL | productos `localhost:5432`, solicitudes `localhost:5433` |
| Kafka desde el host | `localhost:29092` |

No implementé seguridad, así que no hay usuarios de prueba.

## 5. Pruebas

Con Java 21 y Maven:

```bash
cd productos-service && mvn verify
cd ../solicitudes-service && mvn verify
```

O solo con Docker:

```bash
docker run --rm -v "$PWD/productos-service":/app -w /app maven:3.9-eclipse-temurin-21 mvn -B verify
docker run --rm -v "$PWD/solicitudes-service":/app -w /app maven:3.9-eclipse-temurin-21 mvn -B verify
```

El reporte de cobertura queda en `target/site/jacoco/index.html`. GitHub Actions corre las pruebas y construye las imágenes en cada push.

Qué se prueba (JUnit 5, Mockito y AssertJ):

- **Reglas de negocio de los dos dominios:** tasa, monto, USD, producto inactivo y reglas de apertura.
- **`SolicitudService`** con un mock de `ProductoClient` que simula al otro microservicio: producto activo, inactivo, inexistente y caído.
- **El cliente REST con `MockRestServiceServer`**, simulando respuestas HTTP reales de productos (200, 404 y 500).
- **El consumidor de Kafka:** mensaje válido, JSON inválido y evento duplicado.
- **La caché:** que la segunda consulta no vaya a la base de datos y que se refresque al actualizar.
- **Los controladores con `@WebMvcTest`**: códigos 201, 400, 404, 409 y 503 con `Retry-After`.

## 6. Ejemplos de uso

Hay una colección de Postman en `postman/banco-productos.postman_collection.json`. Con curl:

```bash
# crear producto
curl -i -X POST http://localhost:8081/api/v1/productos -H "Content-Type: application/json" -d '{
  "codigo":"CDT-180","nombre":"CDT 180 días","tipo":"CDT","descripcion":"CDT a seis meses",
  "tasaInteres":10.5,"montoMinimo":500000,"moneda":"COP"}'

# USD en una tarjeta -> 422
curl -i -X POST http://localhost:8081/api/v1/productos -H "Content-Type: application/json" -d '{
  "codigo":"TC-USD","nombre":"Tarjeta USD","tipo":"TARJETA_CREDITO","tasaInteres":25,"montoMinimo":0,"moneda":"USD"}'

# consultar, listar con filtros y catálogo (solo activos)
curl http://localhost:8081/api/v1/productos/CDT-360
curl "http://localhost:8081/api/v1/productos?tipo=CDT&estado=ACTIVO&tasaMin=5&tasaMax=15&page=0&size=10"
curl http://localhost:8081/api/v1/catalogo

# actualizar (el código va en la URL y no cambia)
curl -X PUT http://localhost:8081/api/v1/productos/CDT-360 -H "Content-Type: application/json" -d '{
  "nombre":"CDT 360 días","tipo":"CDT","tasaInteres":11.8,"montoMinimo":1000000,"moneda":"COP"}'

# desactivar (publica el evento) y reactivar
curl -X PATCH http://localhost:8081/api/v1/productos/CDT-360/desactivar
curl -X PATCH http://localhost:8081/api/v1/productos/CDT-360/activar
```

```bash
# solicitud que queda PENDIENTE
curl -i -X POST http://localhost:8082/api/v1/solicitudes -H "Content-Type: application/json" \
  -H "X-Correlation-Id: demo-123" -d '{
  "documentoCliente":"1020304050","codigoProducto":"CDT-360","montoInicial":2000000,"moneda":"COP"}'

# solicitud que queda RECHAZADA por monto
curl -X POST http://localhost:8082/api/v1/solicitudes -H "Content-Type: application/json" -d '{
  "documentoCliente":"1020304050","codigoProducto":"CDT-360","montoInicial":1000,"moneda":"COP"}'

# aprobar, consultar y listar por cliente
curl -X PATCH http://localhost:8082/api/v1/solicitudes/<id>/aprobar
curl http://localhost:8082/api/v1/solicitudes/<id>
curl "http://localhost:8082/api/v1/solicitudes?documentoCliente=1020304050"
```

Para ver el flujo por eventos: crear una solicitud pendiente de `CDT-360`, desactivar `CDT-360` y consultar la solicitud de nuevo. Debe aparecer `RECHAZADA` con el motivo `producto desactivado`. El mensaje se ve en Kafka UI.

Para ver la resiliencia: `docker compose stop productos-service` y crear una solicitud. Responde 503 y no se guarda nada; después de varios fallos el circuito se abre. Para volver: `docker compose start productos-service`.

El `X-Correlation-Id` viaja de solicitudes a productos por HTTP y de productos a solicitudes como header de Kafka, y sale en los logs: `docker compose logs | grep demo-123`.

## 7. Puntos adicionales

Implementé:

- Arquitectura hexagonal, con los patrones Specification para los filtros y Ports & Adapters.
- Caché con Caffeine que se actualiza cuando cambia el producto.
- Resiliencia con Resilience4j: timeout, reintentos y circuit breaker.
- Consumidor idempotente, más una DLT para los mensajes que no se pueden procesar.
- Correlation ID entre los dos servicios.
- Swagger/OpenAPI.
- Cobertura con JaCoCo.
- Pipeline en GitHub Actions.

No implementé API Gateway, Spring Security con JWT, Testcontainers ni el frontend en Angular. Preferí dedicar el tiempo a que la comunicación entre servicios fuera confiable.

## 8. Supuestos y mejoras

### Supuestos

1. **Duplicado = 409.** Si el cliente ya tiene una solicitud pendiente del mismo producto, la nueva no se crea y se responde 409. Lo tomé como protección contra doble envío, no como una solicitud que haya que registrar.
2. **Productos caído = 503.** Si productos no responde, no se guarda la solicitud y el cliente recibe un mensaje claro para reintentar. Otra opción era guardarla como "por validar" y validarla después; la dejé como mejora.
3. **Al aprobar solo revalido que el producto exista y siga activo, no el monto.** Si el banco sube el mínimo después de que el cliente aplicó, no me parece justo rechazarlo. Si el producto ya no está activo, la solicitud queda rechazada con motivo "producto desactivado".
4. **Agregué un endpoint para reactivar productos.** La regla dice que un producto inactivo no se actualiza "hasta que se reactive", así que hacía falta. Reactivar no revive las solicitudes que ya se rechazaron.
5. **Separé dos listados.** `GET /productos` es interno y lista todo, con filtro opcional de estado. `GET /catalogo` es el de la app de clientes y solo trae productos activos.
6. **Formato de los datos.** Los montos son `BigDecimal` con 2 decimales y la tasa es efectiva anual en porcentaje.
7. **El documento del cliente es solo numérico**, de 5 a 15 dígitos, sin tipo de documento.

### Lo que mejoraría con más tiempo

1. **Patrón Outbox para el evento.** Hoy, si Kafka falla justo después del commit, el evento se pierde (queda en el log). Con Outbox quedaría guardado en la misma transacción. Mientras tanto, la revalidación al aprobar evita aprobar una solicitud de un producto desactivado.
2. **Seguridad con Spring Security y JWT**, con un rol ADMIN para productos y otro ASESOR para aprobar. El documento del cliente saldría del token.
3. **Pruebas de integración con Testcontainers**, con PostgreSQL y Kafka reales.
4. **API Gateway** con rate limiting.
5. **Redis para la caché** si hay varias réplicas.
6. **Trazabilidad con OpenTelemetry** en lugar del correlation ID manual, y logs en JSON.
7. **Contratos entre servicios** con Pact o Spring Cloud Contract, y el evento versionado con Avro.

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

### Secuencia: desactivación de un producto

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
