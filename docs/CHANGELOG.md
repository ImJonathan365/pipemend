# Changelog del proyecto

Registro semanal (ver `07-plan-de-sprints.md` §6). Formato: hecho / recortado / pendiente / decisiones.

## Sprint 0 — Documentación (2026-09-20)
- Hecho: documentación inicial en `/docs` (visión, requisitos, arquitectura, modelo de datos, contratos, plan, DoD, reglas para agentes, datasets) y ADR-0001 a ADR-0007.
- Pendiente: ADR-0006 (versiones y build) se completa en el Sprint 1.

## Sprint 0 — Revisión de versiones (2026-09-20)
- Decisión: ADR-0006 pasa a `Accepted` con Java 25 (LTS), Spring Boot 4.1.x, Spring Batch 6.x, Gradle (Kotlin DSL), Python 3.14, PostgreSQL 18.
- Motivo: Spring Boot 3.5 llegó a fin de soporte open source el 30/06/2026; Spring Boot 4.x soporta JDK 17–25/26.
- Añadido: `09` §7 bis (tabla de señales Spring Batch 5 → 6) y riesgo explícito de que los asistentes de IA generen código de Batch 5.

## Sprint 0 — Revisión técnica de la documentación (2026-09-27)
- Hecho: auditoría de consistencia de requisitos, modelo de datos, contrato, plan y reglas para agentes. 38 cambios trazables `R-01`…`R-38` (detalle en `REVISION-TECNICA.md`).
- Decisiones propuestas: ADR-0008 (verificadores anti-alucinación) y ADR-0009 (reenvío de `REJECTED` + reconciliación), ambos `Proposed`, **pendientes de aceptación del owner antes del Sprint 1**.
- Plan: reestimación realista 82–102 h frente a 64–80 h de capacidad; se agregan puntos de control (`07` §4 bis). El alcance del MVP no cambia.
- Pendiente del owner: aceptar/rechazar ADR-0008 y ADR-0009; revisar las "decisiones abiertas" de `REVISION-TECNICA.md` §4.

## Sprint 1 — Esqueleto del repositorio (2026-09-28)
- Hecho: `.gitignore` creado **antes** de versionar cualquier archivo; `/docs`, `AGENTS.md` y `CLAUDE.md`
  versionados; `.env.example` con las 34 variables de `04` §8 y sus defaults documentados; README raíz
  mínimo; `mise.toml` con el toolchain fijado (Java 25 / Python 3.14 / uv 0.12.19).
- Decisiones:
  - D1: `ai-service` usa **uv** (`pyproject.toml` + `uv.lock` versionados, dependencias de desarrollo con
    `uv add --dev`, comandos con `uv run`; `astral-sh/setup-uv` en CI y `uv sync --frozen --no-dev` en el
    Dockerfile). | Alternativas: pip + requirements.txt, Poetry | Motivo: lockfile reproducible y resolución
    rápida, sin cambiar ninguna versión mayor de runtime de ADR-0006 | Reversible: sí | Aprobado por: owner.
  - D2: `AI_REQUEST_DEADLINE_SECONDS` aparece **una sola vez** en `.env.example` (sección compartida), no
    duplicada por servicio como en la tabla de `04` §8, porque NFR-07 exige definirla una vez y pasarla a
    ambos servicios. | Reversible: sí.
  - D3: `mise.toml` fija `UV_PYTHON_PREFERENCE=only-system` para que uv use el Python de mise en lugar de
    descargar uno propio. | Reversible: sí | Aprobado por: owner.
- Archivos protegidos modificados: `.env.example` (valores por defecto) y `AGENTS.md` / `docs/CHANGELOG.md`
   — con aprobación explícita del owner en la sesión. Los defaults son los ya documentados en `04` §8:
  no se cambió ninguno.
- Pendiente en el Sprint 1: ADR-0008/0009 a `Accepted`; CI mínima; esqueletos de `pipeline-service` y
  `ai-service`; `docker-compose.yml`; descarga y perfilado del dataset con el congelado de schema, catálogo
  y alias; FR-19 (generador de datos sucios).

## Sprint 1 — ADR-0008 y ADR-0009 aceptados (2026-09-28)
- Decisión del owner: ADR-0008 (verificadores que recalculan y rechazan ambigüedad) y ADR-0009 (reenvío de
  lotes `REJECTED` + reconciliación de arranque) pasan de `Proposed` a **`Accepted`**. Queda resuelto el
  "Pendiente del owner" de la entrada del 2026-09-27.
- Efecto: se implementa con normalidad lo que dependía de ellos — `country-aliases.v1.yaml`, los verificadores
  con rechazo de ambigüedad (`AMBIGUOUS_DATE`, `AMBIGUOUS_NUMBER`, `CURRENCY_NOT_CONVERTIBLE`,
  `UNVERIFIABLE_MAPPING`), AC-05.7, la suite adversarial AC-10.6, el índice único parcial
  `uq_batch_checksum_active`, AC-04.3b y AC-04.6.
- Archivos protegidos modificados (todos con aprobación explícita del owner en la sesión):
  - `docs/adr/0008-*.md`, `docs/adr/0009-*.md`: `Estado` → `Accepted`, `Aprobado por: owner (2026-09-28)`.
    `Fecha` se mantiene en 2026-09-27, que es la fecha de redacción y la que referencia `REVISION-TECNICA.md`.
  - `docs/adr/0003-*.md`, `docs/adr/0007-*.md`: **solo** la línea de metadatos que apunta a ADR-0008/0009,
    `(Proposed)` → `(Accepted)`. Sustancia intacta; mismo criterio que `REVISION-TECNICA.md` §6, que ya trató
    esa línea como metadato.
  - `docs/README.md`: la nota de "Estado transitorio" pasa a declararlos aceptados. Antes prohibía
    implementar lo que dependiera de ellos, lo que habría bloqueado los Sprints 1 y 4.
  - `docs/REVISION-TECNICA.md`: una línea de cierre en §5; la tabla se conserva como registro histórico.
- Sin cambios de código ni de contrato: ninguna decisión congelada de `09` §2 se modifica, y ambos ADR ya
  estaban incorporados en `02`, `03`, `04`, `05`, `06`, `08` y `10`.

## Sprint 1 — Esqueleto de pipeline-service (2026-09-28)
- Hecho: proyecto Gradle (Kotlin DSL) con toolchain Java 25, Spring Boot 4.1.1, Actuator, Flyway
  configurado sin migraciones, logs JSON estructurados y Dockerfile multi-stage con usuario no-root.
- Versiones de parche fijadas, como pide ADR-0006 para el Sprint 1 (verificadas en Maven Central el
  2026-09-28): Spring Boot **4.1.1** (última estable de la rama 4.1), que gestiona Spring Framework 7.0.9,
  **Spring Batch 6.0.5**, Flyway 12.4.0, driver PostgreSQL 42.7.13, Testcontainers 2.0.5 y Micrometer 1.17.1.
  Gradle 9.8.0. Spotless 8.9.0 con palantir-java-format 2.100.0.
  **Nota para el Sprint 2:** el `V1__spring_batch_schema.sql` debe copiarse del jar de Spring Batch **6.0.5**.
- Decisiones:
  - D4: el Sprint 1 **no** incluye Spring Batch. Añadir `spring-boot-starter-batch-jdbc` sin la migración `V1`
    dejaría la app exigiendo tablas `BATCH_*` inexistentes. | Alternativas: adelantar `V1` al Sprint 1 |
    Motivo: `docs/07` pone migraciones y job en el Sprint 2 | Reversible: sí.
  - D5: **reordenado el Sprint 1**: los esqueletos (d, e) van antes de la CI (c). La CI llamaría a
    `./gradlew test` y `uv run pytest` sobre servicios inexistentes, y su PR nacería rojo, incumpliendo el DoD
    de `docs/08` §1. | Alternativas: job `detect` con `if:` que saltara los jobs; aceptar CI roja dos ramas |
    Motivo: evita guards temporales y PRs rojos; el resto del orden del owner se mantiene | Reversible: sí |
    Aprobado por: owner.
  - D6: Spotless con `palantirJavaFormat` (NFR-17 admite Google Java Format o Palantir). Palantir tolera
    mejor las versiones nuevas del lenguaje y usa 120 columnas. | Reversible: sí (una línea).
  - D7: el Dockerfile instala `curl` explícitamente en la etapa de runtime. `docs/04` §10 pedía verificar en
    el Sprint 1 si la imagen lo trae; instalarlo elimina la duda en vez de depender de la imagen base.
    | Reversible: sí.
  - D8: el test de humo desactiva Flyway y apunta el datasource a un host inexistente; HikariCP conecta de
    forma diferida, así que el contexto carga sin PostgreSQL. Solo prueba el *wiring*; la base real se prueba
    desde el Sprint 2 con Testcontainers. | Reversible: sí.
- Hallazgo relevante para todo el proyecto: **Spring Boot 4 renombró los starters**. Es
  `spring-boot-starter-webmvc` (no `-web`), existe `spring-boot-starter-flyway`, y el antigu
  `spring-boot-starter-test` se dividió en un test-starter por módulo
  (`-webmvc-test`, `-actuator-test`, `-jdbc-test`, `-flyway-test`). Cualquier ejemplo con los nombres
  antiguos es de Boot 3 y se rechaza, igual que el código de Batch 5 (`09` §7 bis).
- Archivos protegidos modificados: ninguno.
- Pendiente en el Sprint 1: (e) esqueleto de `ai-service`, (c) CI, (f) `docker-compose.yml`,
  (g) dataset y perfilado, (h) FR-19.

## Sprint 1 — Esqueleto de ai-service (2026-09-28)
- Hecho: FastAPI con `GET /health` (docs/06 A.3) y `GET /v1/info` (A.4), configuración por variables de
  entorno con pydantic-settings, logs JSON con structlog y correlación por `X-Request-Id`/`X-Batch-Id`,
  Dockerfile multi-stage con uv y usuario no-root, y `ruff`/`mypy --strict`/`pytest` configurados.
- Versiones exactas fijadas (verificadas en PyPI el 2026-09-28, como pide ADR-0006 para el Sprint 1):
  FastAPI 0.141.1, Uvicorn 0.54.0, Pydantic 2.13.5, pydantic-settings 2.15.0, structlog 26.1.0,
  httpx 0.28.1, ruff 0.16.9, mypy 2.3.1, pytest 9.1.1. `uv.lock` commiteado.
- Decisiones:
  - D9: solo se crean los módulos del Sprint 1 (`main.py`, `config.py`, `api/system.py`). No se crean
    `domain/`, `services/`, `providers/` ni `prompts/` vacíos: `docs/01` prohíbe stubs "preparados para".
    | Reversible: sí.
  - D10: `providerConfigured` es `True` para `mock` y `bool(LLM_API_KEY)` para el resto. La excepción de
    `docs/04` §8 ("salvo endpoints locales sin auth") **no** se implementa todavía, porque
    `openai_compatible` no existe hasta el Sprint 5 y adivinar ahora qué cuenta como "local" sería
    especular. | Alternativas: usar `LLM_BASE_URL` no vacío como señal de endpoint local | Motivo: la
    opción conservadora es la estricta (`09` §4.2) | Reversible: sí.
  - D11: `cache.entries` y `limits.llmCallsToday` devuelven 0 porque todavía no hay caché (Sprint 3) ni
    contador diario (Sprint 5). Es el valor verdadero, no un stub. | Reversible: sí.
  - D12: la configuración **no** lee `.env`; solo el entorno del proceso, que compose inyecta por
    servicio (NFR-14). | Reversible: sí.
  - D13: `__version__` vive en `app/__init__.py` y debe coincidir con `version` de `pyproject.toml`; con
    `package = false` el proyecto no se instala, así que `importlib.metadata` no es una opción.
    | Reversible: sí.
  - D14: ruff con `DTZ` y `ASYNC` activados a propósito: `DTZ` sostiene la regla de "nada de `now()`
    implícito" (`09` §6) y `ASYNC` la de "ningún cliente síncrono dentro de un `async def`" (NFR-10).
    | Reversible: sí.
- Archivos protegidos modificados: `AGENTS.md` línea 59 — el comando de tests de `ai-service` pasa a
  `uv run ...`, con aprobación explícita del owner en la sesión. `docs/09` no fija ese comando, así que no
  hay nada que sincronizar allí.
- Pendiente en el Sprint 1: (c) CI, (f) `docker-compose.yml`, (g) dataset y perfilado, (h) FR-19.
- D15: los tests viven en `ai-service/tests/`, nunca dentro de `app/`. Con `COPY app/ app/` en el
    Dockerfile, un test dentro de `app/` viajaría a la imagen de producción importando `pytest` y
    `fastapi.testclient`, que con `--no-dev` no están instalados. Es además la ubicación de `04` §11.
    | Reversible: sí.
  - D16: `[tool.pytest.ini_options] pythonpath = ["."]`. Con `package = false` el proyecto no se instala
    y el modo `prepend` de pytest pone `tests/` en `sys.path`, no la raíz, así que `import app` falla.
    | Alternativas: un `conftest.py` vacío en la raíz; `package = true` con backend de build | Motivo:
    una línea explícita y sin archivo fantasma | Reversible: sí.
  - D17: dependencia de test `httpx2==2.13.1` en lugar de `httpx`. `starlette.testclient` marcó como
    obsoleto el backend httpx 0.x. Verificado: `TestClient` funciona sin advertencias. | Reversible: sí.

## Sprint 1 — CI mínima (2026-10-01)
- Hecho: `.github/workflows/ci.yml` con dos jobs en paralelo. `pipeline-service`: `spotlessCheck`,
  `test` y `bootJar` sobre Temurin 25. `ai-service`: `uv sync --locked`, `ruff check`,
  `ruff format --check`, `mypy app` y `pytest` sobre Python 3.14.
- Versiones de las actions (verificadas el 2026-10-01): `actions/checkout@v7`, `actions/setup-java@v6`,
  `gradle/actions/setup-gradle@v6`, `astral-sh/setup-uv@v10` con uv `0.12.19` (la misma de `mise.toml` y
  del Dockerfile).
- Decisiones:
  - D18: CI con `uv sync --locked`, no `--frozen`. `--locked` afirma que `uv.lock` está sincronizado con
    `pyproject.toml` y falla si no; `--frozen` solo consume el lock sin comprobarlo. Así una dependencia
    editada sin re-lockear no llega a `main`. El Dockerfile conserva `--frozen` porque allí el lock ya
    viene validado por CI. | Reversible: sí.
  - D19: sin filtros por ruta (`paths`). Un PR que solo toca `docs/` ejecuta las dos suites; son segundos
    y evita que un cambio de contrato o de documento pase sin probar nada. | Alternativas: `paths` por
    servicio | Motivo: un filtro mal puesto oculta roturas cruzadas | Reversible: sí.
  - D20: no se activa `continue-on-error` en ningún paso, ni se permite que un job quede en `skipped`
    por defecto. `docs/09` §2.1 lo prohíbe explícitamente para `.github/workflows/*`.
  - D21: `permissions: contents: read` y `concurrency` con `cancel-in-progress`. El workflow no escribe
    nada en el repositorio. | Reversible: sí.
  - D22: el build de las imágenes, la verificación de contrato (AC-18.4) y `gitleaks` **no** se incluyen:
    `docs/07` los asigna al Sprint 8. Se añaden allí, nunca se quitan de aquí.
- Archivos protegidos modificados: `.github/workflows/ci.yml` — creación inicial, con aprobación
  explícita del owner en la sesión. No se quita ningún paso ni se baja ningún umbral.
- Pendiente en el Sprint 1: (f) `docker-compose.yml`, (g) dataset y perfilado, (h) FR-19.
- D23: `astral-sh/setup-uv` se fija a la release exacta `v10.2.0`. La action no publica tags
    flotantes de major más allá de `v7` (`v8`, `v9` y `v10` devuelven 404), así que `@v10` no resuelve y
    el job fallaba antes de ejecutar nada. Las `actions/*` y `gradle/actions` se quedan en major flotante,
    que sí mantienen. | Reversible: sí.

## Sprint 1 — Docker Compose y corrección de configuración (2026-10-01)
- Hecho: `docker-compose.yml` con los tres servicios de `04` §10, healthchecks y `depends_on` por
  `service_healthy`; `cp .env.example .env && docker compose up --build` levanta el stack (NFR-01).
- Corregido: `application.yml` tenía dos valores truncados al pegarlos. `spring.flyway.locations` decía
  `classpath:db/migra`, y como `fail-on-missing-locations` es `false` por defecto, Flyway **no fallaba**:
  habría ignorado en silencio la `V1` del Sprint 2. Y `management.endpoints.web.exposure.include` decía
  `health,info,metr`, dejando `/actuator/metrics` sin exponer (NFR-09). Ninguna de las dos rompía la CI.
- Decisiones:
  - D24: el healthcheck de `pipeline-service` es `curl -fsS /actuator/health`, no el
    `wget ... | grep -q UP` de `04` §10. La imagen trae `curl` (D7, que resolvió el "verificar en el
    Sprint 1" de ese mismo comentario), y el `grep UP` daría verde falso ante
    `{"status":"DOWN","components":{"db":{"status":"UP"}}}` porque Actuator mapea DOWN a HTTP 503.
    | Reversible: sí.
  - D25: compose pasa a `pipeline-service` todas las `AI_*`/`PIPELINE_*` de `04` §8, aunque varias no
    las lea ningún código hasta los Sprints 2-4. No son stubs de código (prohibidos por `01` X-*), son
    variables de entorno que ese documento prescribe; así la configuración documentada y el stack real
    no divergen. | Reversible: sí.
  - D26: verificado contra el Dockerfile oficial de `docker-library/postgres`: en 18+ `PGDATA` es
    `/var/lib/postgresql/18/docker` y el `VOLUME` es `/var/lib/postgresql`. El volumen se monta ahí.
- Archivos protegidos modificados (todos con aprobación explícita del owner en la sesión):
  - `docker-compose.yml` — creación inicial con los tres servicios de `04` §10, sin añadir ninguno.
  - `docs/04-arquitectura.md` §10 — el healthcheck de referencia pasa de `wget ... | grep -q UP` a
    `curl -fsS`, y el comentario "Verificar en el Sprint 1 si la imagen trae wget o curl" se sustituye
    por el resultado de esa verificación. Alinea el documento con el archivo real y elimina un falso
    positivo que cualquiera habría heredado al copiarlo.
  - `docs/04-arquitectura.md` §1 — el diagrama decía `red: pipemend-net`, pero §10 no declara bloque
    `networks`, así que compose crea `pipemend_default`. Pasa a decir `proyecto: pipemend`, que es el
    `name:` real. Sin cambio de comportamiento.
- Pendiente en el Sprint 1: (g) descarga y perfilado del dataset, (h) FR-19.

## Sprint 1 — Descarga y perfilado del dataset (2026-10-02)
- Hecho: proyecto `tools/` con uv (`pyproject.toml` + `uv.lock`), `tools/download_dataset.py` con
  subcomandos `download` / `convert` / `profile` / `all`, y `docs/perfilado-dataset.md` generado sobre
  1.067.371 filas reales.
- **Cabeceras confirmadas** (tarea del Sprint 1 en `10` §2): el archivo real usa `Invoice`, `StockCode`,
  `Description`, `Quantity`, `InvoiceDate`, `Price`, `Customer ID`, `Country`, exactamente las de `02` §2.
  La ficha de UCI publica las de la versión anterior, que es el caso de drift de FR-05.
- Decisiones:
  - D27: `tools/` es un tercer proyecto uv con lockfile propio, no un grupo dev de `ai-service`.
    `ai-service` es un servicio stateless y no tiene nada que ver con preparar datasets (`04` §6.2), y
    AC-19.3 exige fijar también las versiones de librerías, que solo un lockfile garantiza.
    | Reversible: sí | Aprobado por: owner.
  - D28: lector de xlsx con **openpyxl**, nunca pandas. En un .xlsx todo número es un float; la
    conversión de pandas reintroduciría justo los defectos que `10` §2 paso 2 advierte
    (`Customer ID` 13085 → `"13085.0"`, `Price` 2.55 → 2.5499999999999998). La conversión usa
    `Decimal(repr(v))`, que es el valor exacto de la celda sin redondeo ni artefactos.
    | Reversible: sí.
  - D29: el perfilado se hace sobre el **CSV generado**, no sobre el xlsx, para medir exactamente el
    texto que ingerirá el pipeline. | Reversible: sí.
  - D30: el script **no valida** nada. La autoridad de validación es el validador Java, que lee el
    mismo YAML declarativo; aquí solo se mide cuánto encaja el dato real con las reglas propuestas.
    | Reversible: sí.
  - D31: (g) se parte en dos ramas. El contenido de los tres archivos de schema depende del perfilado
    como evidencia, así que congelarlos va en su propio PR revisable. | Aprobado por: owner.
  - D32: `ruff` con `DTZ001/DTZ005/DTZ007` ignorados **solo en `tools/`**. El dataset no trae zona
    horaria (`05` §1 documenta `invoice_date` como hora local del origen) y una fecha tz-aware
    inventaría información. La exención no alcanza al código de validación, que recibe un `Clock`
    inyectado (`09` §6). | Reversible: sí.
- Archivos protegidos modificados: `AGENTS.md` — dos líneas de comandos para `tools/`, con
  aprobación explícita del owner. `docs/09` no fija esos comandos, así que no hay nada que sincronizar.
- Pendiente: (g2) congelar `countries.v1.txt`, `country-aliases.v1.yaml` y `sales_transaction.v1.yaml`
  con la evidencia del perfilado, y construir las muestras del baseline; luego (h) FR-19.

## Sprint 1 — Congelado del schema v1 (2026-10-04)
- Hecho: `countries.v1.txt` (41 valores), `country-aliases.v1.yaml` (118 alias en 40 países) y
  `sales_transaction.v1.yaml`, en el orden obligatorio de `10` §2 paso 3 bis. A partir de aquí son
  🔴: cambiarlos exige un ADR Accepted.
- Verificado sobre las 1.067.371 filas reales: baseline limpio de **1.063.072 filas (99,60 %)**. Las
  4.299 restantes cuadran con el perfilado: 3.457 `BR-02`, 817 `INVALID_ENUM_VALUE`
  (= 756 `Unspecified` + 61 `European Community`), 18 precios con 3 decimales, 5 precios negativos,
  1 `BR-01` y 1 `stock_code` con espacio final.
- Decisiones:
  - D35: se excluyen del catálogo **solo** `Unspecified` (756 filas) y `European Community` (61). El
    criterio no es "¿es un estado soberano?" sino "¿identifica un destino?": esos dos no dicen dónde
    fue la mercancía, mientras que `West Indies` (54) y `Channel Islands` (1.664) sí, aunque no sean
    estados. Excluirlos mandaría a cuarentena filas legítimas sin que un humano pueda resolverlas.
    | Reversible: no sin ADR | Aprobado por: owner.
  - D36: la regex de `stock_code` se congela tal como la propone `02` §2, sin ajustar. Estaba marcada
    como "ajustable tras perfilado" y la evidencia dice que no hace falta: falla 1 fila de 1.067.371,
    y es precisamente el caso de `TRIM` que se quiere detectar. El margen hasta 20 caracteres se
    mantiene frente a los 12 observados, porque acortarlo rechazaría códigos legítimos futuros sin
    ninguna evidencia. | Aprobado por: owner.
  - D37: `country-aliases.v1.yaml` omite los alias que `normalize` ya resuelve (`Eire`, `Éire`,
    `U.S.A.`). El verificador acepta el par si está en el archivo **o** por igualdad normalizada, así
    que listarlos sería peso muerto. | Reversible: no sin ADR.
  - D38: `England`, `Scotland` y `Wales` **no** se mapean a `United Kingdom`. Nombran lugares
    distintos; mapearlos descartaría información en lugar de reformatearla (ADR-0008). | Reversible:
    no sin ADR.
  - D39: el archivo de alias se estructura por valor de catálogo, no como mapa plano alias→valor, para
    que una colisión (dos países reclamando el mismo alias) se vea en la revisión. El cargador debe
    fallar al arrancar si hay colisión o si una clave no está en el catálogo.
- Cabeceras confirmadas contra el archivo real y regex de `stock_code` cerrada: las dos tareas que
  `02` §2 dejaba abiertas para el Sprint 1 quedan resueltas.
- Archivos protegidos: los tres de `schemas/` nacen aquí y pasan a 🔴 tras este sprint (`09` §2.1).
- Pendiente: las muestras del baseline (paso 4-6 de `10` §2) y luego (h) FR-19.

## Sprint 1 — Muestras del baseline (2026-10-04)
- Hecho: subcomando `samples` en `tools/download_dataset.py` (pasos 4-6 de `10` §2), semilla 42.
  `data/samples/clean-1k.csv`, `raw-natural-2k.csv` y `drift-legacy-headers.csv` versionados;
  `clean-10k.csv` y `clean-100k.csv` en `data/raw/`. Dos ejecuciones dan archivos idénticos (sha256).
- Baseline: 1.063.072 de 1.067.371 filas, la misma cifra y desglose que el congelado del schema.
- Hallazgos naturales medidos: `raw-natural-2k` trae 9 filas inválidas (7 `BR-02`, 1 `BR-01`,
  1 `Unspecified`); `drift-legacy-headers` trae 2 (`BR-02`), lejos del 20 % de AC-05.7.
- Decisiones:
  - D40: enmienda D30. El script filtra el baseline leyendo `sales_transaction.v1.yaml` y
    `countries.v1.txt`, pero no es un validador: solo acepta la forma canónica y aborta ante
    cualquier regla del YAML que no implemente. La autoridad sigue siendo el validador Java, que lo
    comprueba en el Sprint 2 (`clean-1k` → 1000 `DIRECT`) y en AC-19.4. Nueva dependencia de
    `tools/`: PyYAML 6.0.3. | Alternativas: reglas escritas a mano en Python; esperar al validador
    Java | Reversible: sí | Aprobado por: owner.
  - D41: una sola extracción de 100k sobre el baseline, cortada en prefijos (`clean-1k` ⊂ `clean-10k`
    ⊂ `clean-100k`); cada muestra se escribe en el orden original del archivo, y la muestra natural y
    la de drift usan cada una su propio generador con semilla 42. | Reversible: sí.
  - D42: `raw-natural-2k` y `drift-legacy-headers` se muestrean sin filtrar (`10` §2 pasos 5-6).
  - D43: `clean-10k` no se versiona: `10` §5 no lo incluye entre lo que va a git. | Reversible: sí.
- Archivos protegidos modificados: `data/samples/**` (creación), con aprobación explícita del owner.
- Pendiente: (h) FR-19.

## Sprint 1 — Generador de datos sucios (2026-10-06)
- Hecho: FR-19. `tools/dirty_data_generator` inyecta los 20 defectos de `10` §3 con semilla 42
  (`--rate`, `--seed`, `--defects`); sin argumentos regenera `dirty-1k` (50 filas con defectos: 30
  corregibles, 20 no) y `dirty-10k` (500), ambas con su `.labels.csv`. pytest en `tools/` (13 tests:
  AC-19.1, AC-19.3 y AC-19.4 puntos 1-3) y nuevo job `tools` en la CI.
- Decisiones del owner (P1-P6):
  - `DATE_ISO_T` solo si día > 12 o día = mes: con otro día `yyyy-dd-MM` también parsea y el
    verificador de `PARSE_DATE` lo rechazaría con `AMBIGUOUS_DATE`. AC-19.4 y `10` §3 actualizados.
  - `NULL_TOKEN_OPTIONAL` solo en filas sin `customer_id`, para que la corrección `null` coincida con
    `clean_value` (AC-20.3). AC-19.4 y `10` §3 actualizados.
  - El test de integración de AC-19.4 (validador Java sobre cada fila etiquetada) se escribe en el
    Sprint 2, junto con el validador.
  - `dirty-1k.json` se genera en el Sprint 6, con FR-02.
  - El directorio es `dirty_data_generator` (un paquete Python no admite guiones); AC-19.1 corregido.
- Decisiones:
  - D44: en los defectos combinados cada entrada lleva `defect_type` `COMBINED_FIXABLE` o
    `COMBINED_MIXED`; en las filas que van a cuarentena `expected_operation` queda vacío. | Reversible: sí.
  - D45: los tipos se reparten a partes iguales dentro de cada grupo, no al azar, para que `dirty-1k`
    cubra los 20 tipos que el mock debe atender. | Reversible: sí.
  - D46: `FUTURE_DATE` usa el año 2099 conservando mes, día y hora; con el 2031 del ejemplo, la muestra
    se volvería válida en cinco años. | Reversible: sí.
  - D47: `COMBINED_MIXED` nunca incluye `COLUMN_SHIFT` (una fila malformada no se evalúa más), y
    `CANCEL_SIGN_MISMATCH` solo se combina si el defecto corregible no está en `invoice_no` ni en
    `quantity`, porque si no BR-xx no se evalúa (AC-06.3). | Reversible: sí.
  - D48: un test exige que `dirty-1k` versionado coincida byte a byte con el generador (`09` §2.3).
    `dirty-10k` no puede comprobarse en la CI porque su entrada vive en `data/raw/`.
- Archivos protegidos modificados (todos con aprobación explícita del owner en la sesión):
  `data/samples/dirty-{1k,10k}.csv` y sus `.labels.csv` (creación); `.github/workflows/ci.yml` (job
  nuevo, sin quitar pasos); `docs/02` AC-19.1 y AC-19.4; `docs/10` §3; `AGENTS.md` (`uv run pytest` en
  los comandos de `tools/`). El PR supera las ~400 líneas fuera de tests de `09` §2.2 (unas 505, la
  mitad es el catálogo declarativo); el owner aprobó mantenerlo en un solo PR.
- Pendiente: Sprint 1 cerrado en código; queda el tag `v0.1`. Siguiente: Sprint 2.

## Sprint 2 — Validador (2026-10-06)
- Hecho: FR-06. `schema/` carga `sales_transaction.v1.yaml` y `countries.v1.txt` en records (un
  `FieldRule` sellado por tipo) y falla al arrancar ante cualquier clave, tipo o valor que no aplique
  (AC-06.5). `validation/` es Java puro: `Validator` con las reglas de emisión de `02` §3.1, `Clock`
  inyectado (AC-06.7) y `expected` con las claves de `06` A.1. 68 tests en verde.
- Verificación cruzada: el validador acepta las 1.000 filas de `clean-1k` (lado Java de D40) y da en
  `dirty-1k` exactamente los códigos etiquetados en las 48 filas que no son `MALFORMED_ROW`. Las 2 de
  `COLUMN_SHIFT` las cubre el test de AC-19.4 con el lector real, en la rama del job.
- Decisiones:
  - D49: SnakeYAML (la 2.6 que gestiona Boot 4.1.1) declarado explícitamente, en lugar de depender de
    la transitiva; Jackson YAML habría sido una dependencia nueva. | Reversible: sí.
  - D50: `INVALID_FORMAT` frente a `INVALID_TYPE` en números se decide por la forma del número (dígitos
    con un separador decimal, o grupos de tres con un separador distinto del decimal), con signo y,
    solo en `unit_price`, un símbolo `£ $ €`. Es la única lectura que cumple a la vez el texto de
    `02` §3.1 y sus ejemplos (`"2.5.5"` → `INVALID_TYPE` aunque solo tiene dígitos y puntos).
    | Reversible: sí | Aprobado por: owner (2026-10-07).
  - D51: el validador acepta enteros con ceros a la izquierda (`"06"`) y rechaza `"+6"`
    (`INVALID_FORMAT`). El filtro de Python (D40) es más estricto a propósito. | Reversible: sí.
  - D52: las violaciones `BR-xx` llevan `receivedValue = null`, `expected = {"rule": "BR-0n"}` y los
    valores en `technicalMessage`; nunca se cachean (AC-08.4b). | Reversible: sí.
- Archivos protegidos modificados: ninguno.

## Sprint 2 — Migraciones de base de datos (2026-10-19)
- Hecho: FR-13 (parte de base de datos). `spring-boot-starter-batch-jdbc` en el build;
  `V1__spring_batch_schema.sql`, copia byte a byte de `org/springframework/batch/core/schema-postgresql.sql`
  de `spring-batch-core-6.0.5.jar` (comprobada con `cmp` contra el jar de Maven Central, con el SHA-1
  verificado); `V2__core_tables.sql`, idéntico al DDL de `05` §4; `spring.batch.jdbc.initialize-schema=never`.
  Test con Testcontainers (`postgres:18-alpine`): Flyway aplica `V1` y `V2`, existen las tablas y
  secuencias `BATCH_*` y las cinco tablas, y cada `CHECK` de `sales_transaction` que replica el schema
  falla en la BD (SQLState `23514`, con el nombre del constraint) y en el validador con el código
  esperado (AC-13.4, `05` §1). Los límites inclusivos se aceptan en ambos lados.
- Decisiones del owner (2026-10-07):
  - "V2 con las cinco tablas": `V2__core_tables.sql` crea `ingestion_batch`, `sales_transaction`,
    `quarantine_record`, `correction_log` y `ai_call_log`. Quedan adelantadas la tarea "Migración
    `ai_call_log`" del Sprint 3 y la migración de "`correction_log` (migración + writer)" del Sprint 4.
  - "apruebo añadir dev en ci.yml": la CI también se ejecuta en los push a `dev`.
  - "D50 confirmado": D50 pasa a aprobada.
  - "sí, modifica docs/07 para marcar como adelantadas a V2 las migraciones de ai_call_log y
    correction_log": `07` lo refleja en las tareas de los Sprints 2, 3 y 4.
- Decisiones:
  - D53: el test-starter es `spring-boot-starter-batch-jdbc-test` (verificado en Maven Central), pero
    entra en la rama del job, cuando haya un job que lo use. | Reversible: sí | Aprobado por: owner.
  - D54: cada caso del test identifica el `CHECK` por su nombre, no solo por el SQLState, para que no
    pase por un `NOT NULL` u otro constraint. Los `CHECK` de columna llevan el nombre automático de
    PostgreSQL (`sales_transaction_<columna>_check`); solo los `ck_sales_*` tienen nombre explícito.
    | Reversible: sí.
  - D55: el test de humo pasa a Testcontainers. El repositorio JDBC de Spring Batch lee el tipo de base
    de datos de una conexión real al arrancar el contexto, así que el truco de D8 (datasource a un host
    inexistente) deja de funcionar. Comparte configuración con el test de migraciones: un solo
    contexto y un solo contenedor. | Reversible: sí.
  - D56: los `CHECK` sobre columnas que calcula el pipeline (`source_row_number`, `load_origin`,
    `ck_sales_cancellation`, `ck_sales_line_total`) solo se prueban en la BD: el validador no tiene
    contraparte porque no son datos de entrada. | Reversible: sí.
- Cubierto también: la parte de base de datos de AC-04.3b (ADR-0009). Dos lotes activos no pueden
  compartir checksum; los `REJECTED` no lo bloquean. El `409` llega con FR-01.
- El build usa Spotless 8.10.3 (parche posterior a lo registrado en el Sprint 1).
- Archivos protegidos modificados (con aprobación explícita del owner): `.github/workflows/ci.yml`
  (`on.push.branches` pasa de `[main]` a `[main, dev]`; ningún paso quitado), `docs/07` (tareas de
  migración marcadas como adelantadas).
- Pendiente para la rama del job (`feat/FR-13-ingestion-job`):
  - Test que demuestre que un precio con 3 decimales no llega a la BD. `numeric(12,2)` redondea en
    silencio y un `CHECK` no lo detectaría, porque PostgreSQL convierte el valor antes de evaluarlo.
    La defensa es el validador más `setScale(2, RoundingMode.UNNECESSARY)` en el transformador: la
    `ArithmeticException` termina en `PROCESSING_ERROR`, nunca en un redondeo.
  - Test que compruebe filas en `BATCH_JOB_EXECUTION` tras un job (`04` §3.1), con
    `spring-boot-starter-batch-jdbc-test` (D53).

## Sprint 2 — Convenciones del owner en el repositorio (2026-10-20)
- Hecho: `09` §6 amplía las filas "Idioma" y "Git" y añade "Comentarios", "Emojis" y "CI"; `AGENTS.md`
  las resume en inglés en una sección "Conventions". Hasta ahora solo vivían en los prompts del owner.
- Archivos protegidos modificados: `docs/09-reglas-para-agentes-ia.md` y `AGENTS.md`, con aprobación
  explícita del owner: "Apruebo añadir a docs/09 §6 y a AGENTS.md las convenciones del owner: idioma,
  comentarios, emojis, flujo de git con dev y sin atribución."
- Pendiente:
  - Los emojis de advertencia en 05/10 y de estrella en 07 quedan fuera de la regla de emojis; limpieza en un PR docs/ aparte con aprobación.
  - Si el agente puede usar git para leer (`status`, `diff`, `log`): la fila "Git" solo dice que el
    owner ejecuta los comandos que modifican el repo, a la espera de su decisión.

## Sprint 2 — Lector CSV (2026-10-21)
- Hecho: FR-01 (lectura). `batch/RawRecordReader` lee CSV UTF-8 con cabecera y comillas RFC 4180 y
  devuelve `RawRecord.Parsed` o `RawRecord.Malformed`; nunca lanza por el contenido de un registro
  (AC-01.5). Quita el BOM, acepta `\n` y `\r\n` y numera registros lógicos (AC-01.7). Una cabecera vacía
  o repetida, un archivo sin cabecera o un UTF-8 inválido lanzan `InvalidFileFormatException`, que la
  rama del job traducirá a `REJECTED` con `INVALID_FILE_FORMAT` (AC-01.8). Es reiniciable: la posición
  vive en el `ExecutionContext` (la parte de NFR-04 que corresponde al lector).
- AC-19.4 completo: `SampleValidationTest` lee `dirty-1k` con el lector real y comprueba las 50 filas
  etiquetadas, incluidas las 2 de `COLUMN_SHIFT` (`MALFORMED_ROW`), que antes se saltaba.
- Decisión del owner (2026-10-21): "Apruebo partir la rama 3 en 3a, 3b y 3c; que 3b toque FR-13, FR-11
  y FR-12 (DisabledAiTriagePort) y que 3c toque FR-13, FR-05 (solo el rechazo por identidad), NFR-04 y
  NFR-06."
- Decisiones:
  - D57: el lector delega en `FlatFileItemReader` (reinicio y conteo de registros) y separa columnas con
    `DelimitedLineTokenizer` en modo estricto, con los nombres de la cabecera; un número de columnas
    distinto llega como `IncorrectTokenCountException` y se convierte en `Malformed`. Sin dependencias
    nuevas. | Alternativas: un parser propio; Commons CSV | Reversible: sí.
  - D58: se desactivan dos comportamientos por defecto de Batch 6.0.5 que alteran datos en silencio:
    las líneas que empiezan por `#` se descartaban como comentarios, y una línea terminada en `\` se
    unía con la siguiente. | Reversible: sí.
  - D59: un salto de línea dentro de un campo entre comillas llega como `\n`, también si el archivo usa
    `\r\n`. | Reversible: sí.
  - D60: una línea vacía es un registro `MALFORMED_ROW` con 0 columnas, no se ignora; el conteo de
    NFR-06 la cuenta igual porque usa el mismo lector. | Reversible: sí.
  - D61: una comilla sin cerrar hace que el archivo no se pueda partir en registros, así que lanza
    `InvalidFileFormatException` (lote `REJECTED`, ninguna fila cargada) en lugar de `MALFORMED_ROW`.
    | Alternativas: un `MALFORMED_ROW` con todo el resto del archivo | Reversible: sí | Aprobado por:
    owner (2026-10-21), "Acepto el D61."

## Sprint 2 — Procesamiento por registro (2026-10-21)
- Hecho: FR-13 (transformar y cargar), FR-11 (cuarentena, sin IA) y FR-12 en parte. `transform/`
  convierte un registro válido en su fila canónica (AC-13.1) con `setScale(2, UNNECESSARY)`.
  `triage/DisabledAiTriagePort` responde siempre "no disponible". `batch/RecordProcessor` decide un único
  resultado por registro: válido → `DIRECT`; inválido o `MALFORMED_ROW` → cuarentena con
  `AI_UNAVAILABLE`; cualquier `Exception` → cuarentena con `PROCESSING_ERROR` (NFR-06), sin skip policy.
  `persistence/` escribe cada resultado solo en su tabla (AC-13.2, AC-11.1, AC-11.2); un error de BD en
  un writer hace fallar el chunk, nunca acaba en cuarentena.
- Decisiones del owner (2026-10-21):
  - "Apruebo ON CONFLICT DO NOTHING con assertUpdates(false) en SalesTransactionWriter y
    QuarantineWriter, con un test que demuestre que un conflicto real termina en INVARIANT_VIOLATION."
  - "Acepto el D61."
- Decisiones:
  - D62: un writer propio (`ProcessedRecordWriter`) en lugar del `ClassifierCompositeItemWriter` que
    nombra `04` §3. En Batch 6.0.5, este último escribe en el orden en que aparece cada tipo en el chunk,
    y `05` §4 exige escribir primero las filas limpias, porque `correction_log` las referencia.
    | Reversible: sí.
  - D63: la violación `MALFORMED_ROW` lleva `expected = {}` y las columnas esperadas y recibidas en
    `technicalMessage`. AC-07.4 dice que `expected` lleva "columnas esperadas vs recibidas", pero la lista
    de claves de `06` A.1 no tiene ninguna para eso. Se resuelve con el contrato en el Sprint 3.
    | Reversible: sí.
  - D64: `PROCESSING_ERROR` conserva las violaciones encontradas antes de la excepción, y el `summary`
    nombra la excepción. | Reversible: sí.
  - D65: en un campo opcional, el transformador solo convierte en `null` la cadena vacía, igual que el
    validador; cualquier otro token nulo se carga como texto ya validado. | Reversible: sí.
  - D66: sin IA no hay llamada, así que `DisabledAiTriagePort` no escribe en `ai_call_log`, y las
    columnas de IA de `quarantine_record` quedan en `null`. | Reversible: sí.
  - D67: los enums `LoadOrigin` y `QuarantineReason` copian los catálogos completos de `02` §5 y `05`,
    como ya hace `ErrorCode`; ningún valor nuevo. | Reversible: sí.
- Hallazgo (sin cambiar el lector): una comilla suelta dentro de un campo sin comillas, como
  `5" TILE`, abre una sección entre comillas que solo cierra la siguiente comilla. Con una sola, el
  archivo se rechaza (D61). Con dos en filas distintas, las filas intermedias se funden en un único
  `Parsed` y desaparecen sin error. El dataset real tiene 2.493 descripciones con `"`; las muestras las
  escapan bien (`""`), pero un CSV exportado sin escapar perdería filas. Tests en `RawRecordReaderTest`.
  Pendiente de decisión del owner.
- Origen del límite de líneas citado en 3a: `FlatFileItemReader.DEFAULT_MAX_LINES_PER_RECORD = 1_000`,
  que se aplica en el método privado `applyRecordSeparatorPolicy(String)` de
  `spring-batch-infrastructure` 6.0.5.
- Archivos protegidos modificados: ninguno.
- Pendiente para la rama del job (`feat/FR-13-ingestion-job`):
  - El intake recorre el archivo entero con el mismo lector y traduce `InvalidFileFormatException` a
    `REJECTED`/`INVALID_FILE_FORMAT` antes de `processRecordsStep`. Tests de extremo a extremo con un
    UTF-8 inválido al final y con una comilla sin cerrar en la última fila de un archivo de más de 100
    filas: en ambos, 0 filas en `sales_transaction` y en `quarantine_record`.
  - Si la excepción aparece dentro de `processRecordsStep`, el lote termina `FAILED`, nunca `REJECTED`.
  - `schemaCheckStep` propio que solo comprueba la identidad, con la aprobación ya dada por el owner:
    "Apruebo que, hasta FR-05, unas cabeceras distintas de las esperadas dejen el lote REJECTED con
    SCHEMA_DRIFT_UNRESOLVED en un schemaCheckStep propio." Test con `drift-legacy-headers.csv`.
  - Test de que un conflicto real en el `UNIQUE` de la BD termina en `FAILED INVARIANT_VIOLATION`, sin
    manipular contadores.
  - Test de reinicio (AC-04.4), adelantado desde el Sprint 7.

## Sprint 2 — Comillas sueltas en el lector CSV (2026-10-21)
- Corregido: FR-01 (AC-01.5). Una comilla suelta dentro de un campo sin comillas (`5" TILE`) abría
  una sección entre comillas que solo cerraba la siguiente comilla del archivo. Con dos comillas
  sueltas en filas distintas, las filas intermedias se fundían en un único registro válido y se
  perdían sin error, y el invariante de NFR-06 no lo detectaba.
- Decisión del owner (2026-10-21): "Apruebo que una comilla en medio de un campo sin comillas convierta
  esa línea en MALFORMED_ROW, en una rama fix/FR-01-stray-quote antes de 3c."
- Decisiones:
  - D68: el lector sigue RFC 4180 estricto. Una comilla solo abre un campo entre comillas si es su
    primer carácter, y tras la comilla de cierre solo puede venir una coma o el fin del registro.
    Cualquier otra comilla convierte esa línea física en `RawRecord.Malformed` con la línea original,
    y nunca la une con otras. La separación en columnas y el fin de registro salen del mismo método, así
    que aplican la misma regla. Sustituye al `DelimitedLineTokenizer` de D57; `FlatFileItemReader`
    sigue a cargo del reinicio y del conteo. Consecuencia: un espacio antes de una comilla de apertura
    (`a, "b"`) también es una comilla suelta. D61 no cambia: una comilla de apertura que nunca se
    cierra sigue rechazando el lote. `RawRecord.Malformed` pasa a llevar el motivo en texto, que llega
    tal cual a `technicalMessage` (D63). | Alternativas: mantener `DelimitedLineTokenizer` y validar
    las comillas aparte, con dos reglas que podrían divergir | Reversible: sí.
- Archivos protegidos modificados: ninguno.

## Sprint 2 — Casos límite de la cabecera CSV (2026-10-21)
- Corregido: FR-01 (AC-01.8). Desde D68, una primera línea vacía daba una cabecera sin columnas que se
  aceptaba, y cada fila terminaba en `MALFORMED_ROW` en lugar de rechazar el lote con
  `INVALID_FILE_FORMAT`. Ahora lanza `InvalidFileFormatException`.
- Decisiones:
  - D69: la cabecera se rechaza si su separación no termina limpia, ya sea por una comilla suelta o por
    una comilla abierta. El segundo caso no puede darse: en `spring-batch-infrastructure` 6.0.5,
    `FlatFileItemReader.doOpen()` lee las líneas que salta (`setLinesToSkip`) con el mismo método
    privado `readLine()` que los registros, y `readLine()` aplica `applyRecordSeparatorPolicy`. Así, una
    cabecera con un salto de línea entre comillas se lee entera, y si la comilla nunca se cierra el
    archivo se rechaza (D61). La comprobación queda como defensa y hay un test para cada caso.
    | Reversible: sí.
  - El BOM se escribe como `(char) 0xFEFF` en el código y en los tests, porque el formateador
    convertía el escape `\uFEFF` en el carácter literal, que es invisible.
- Archivos protegidos modificados: ninguno.

## Sprint 2 — Job de ingesta (2026-10-21)
- Hecho: FR-13, NFR-04, NFR-06 y FR-05 solo en el rechazo por identidad. `ingestionJob` con los cuatro
  steps de `04` §3, lanzado de forma asíncrona con `JobOperator` sobre un ejecutor de un hilo (NFR-10):
  - `intakeStep` cuenta los registros con el mismo lector antes de procesar nada (NFR-06). Si el
    archivo no se puede leer, el lote termina `REJECTED` con `INVALID_FILE_FORMAT`.
  - `schemaCheckStep` acepta solo cabeceras idénticas (AC-05.1). Si no lo son, el lote termina
    `REJECTED` con `SCHEMA_DRIFT_UNRESOLVED` y un `schema_drift_report`.
  - `processRecordsStep` procesa por chunks de `PIPELINE_CHUNK_SIZE`, sin skip policy ni reintentos.
  - `finalizeStep` comprueba las tres partes del invariante y cierra el lote como `COMPLETED`, o lo
    deja `FAILED` con `INVARIANT_VIOLATION`.
  Tests de extremo a extremo: `clean-1k` → 1000 `DIRECT`; `dirty-1k` → 950 `DIRECT` y 50 en
  cuarentena con `AI_UNAVAILABLE`; filas en `BATCH_JOB_EXECUTION`; cabecera repetida, UTF-8 inválido al
  final y comilla sin cerrar en la última fila → `REJECTED` con 0 filas en las dos tablas;
  `drift-legacy-headers.csv` → `SCHEMA_DRIFT_UNRESOLVED`.
- Adelantado desde el Sprint 7: el test de reinicio (AC-04.4). Un fallo real de la BD en la fila 250
  deja 200 filas confirmadas; `JobOperator.restart` retoma desde la 201 (el step lee 800 registros), sin
  duplicados y con el invariante cumplido.
- Decisiones del owner (2026-10-21):
  - "Apruebo que, hasta FR-05, unas cabeceras distintas de las esperadas dejen el lote REJECTED con
    SCHEMA_DRIFT_UNRESOLVED en un schemaCheckStep propio."
  - "Apruebo actualizar docs/04 §3 y docs/05 para que nombren ProcessedRecordWriter en lugar de
    ClassifierCompositeItemWriter, en la rama 3c."
- Decisiones:
  - D70: el lote pasa a `RUNNING` y guarda su `job_execution_id` en el `JobExecutionListener`
    (`beforeJob`), no en `intakeStep` como dice `04` §3. En un reinicio, `intakeStep` ya está
    `COMPLETED` y no se vuelve a ejecutar, así que el lote se quedaría en `FAILED` mientras se reprocesa.
    Actualizar `04` §3 queda pendiente de aprobación (🟠). | Reversible: sí.
  - D71: "idénticas" significa los mismos nombres, sin uno de más ni de menos, en cualquier orden: las
    columnas se leen por nombre, así que el orden no cambia nada. Una cabecera opcional ausente o una
    cabecera extra también rechazan el lote hasta FR-05 (AC-05.4 y AC-05.8 son de FR-05).
    | Reversible: sí.
  - D72: con cabeceras idénticas se guarda `schema_mapping` con `strategy = IDENTITY` y la forma de
    `05` §5 (AC-05.1). | Reversible: sí.
  - D73: cualquier fallo que no sea el del invariante, incluida una `InvalidFileFormatException`
    dentro de `processRecordsStep`, deja el lote `FAILED` con `INFRASTRUCTURE_ERROR`, nunca `REJECTED`.
    El listener distingue `INVARIANT_VIOLATION` por el tipo de la excepción. | Reversible: sí.
  - D74: enmienda D53. `spring-boot-starter-batch-jdbc-test` no se añade: los tests usan `JobOperator`
    y `JobRepository` directamente, y `@SpringBatchTest` crearía un segundo contexto de Spring y un
    segundo contenedor. La única dependencia nueva es `awaitility`, de test y gestionada por el BOM.
    | Reversible: sí.
  - D75: los tests provocan los fallos con triggers temporales de PostgreSQL limitados al lote del test:
    un `RAISE EXCEPTION` en la fila 250, y una renumeración de la fila 6 a la 5 para provocar un
    conflicto real en el `UNIQUE`. Son errores reales de la BD; no se simula el validador ni los
    writers. | Reversible: sí.
  - D76: los beans `@StepScope` se declaran por su interfaz (`ItemStreamReader`, `ItemProcessor`),
    porque el proxy de clase no puede extender `RawRecordReader` ni `RecordProcessor`, que son `final`.
    | Reversible: sí.
  - D77: propiedades `pipemend.inbox-dir` (por defecto `/data/inbox`, sin variable de entorno nueva) y
    `pipemend.chunk-size`, que lee `PIPELINE_CHUNK_SIZE` con su valor por defecto de 100, el mismo de
    `.env.example`. Además, `spring.batch.job.enabled: false`: Boot lanzaría el job al arrancar, sin
    parámetros. | Reversible: sí.
- Verificado en el código fuente de Spring Boot 4.1.1: un bean `@BatchTaskExecutor` llega al
  `JobOperator` por `BatchJdbcAutoConfiguration.SpringBootBatchJdbcConfiguration.getTaskExecutor()`,
  que lo pasa a `DefaultBatchConfiguration.jobOperator()` (`setTaskExecutor(getTaskExecutor())`, Spring
  Batch 6.0.5).
- Hallazgo: el invariante detecta un conflicto que descarta un registro distinto (falta su número: el
  test lo prueba). No detecta, y no debe detectar, que se reprocese un número ya escrito con el mismo
  contenido: es justo lo que la red de seguridad cubre en un reinicio (AC-04.4).
- Archivos protegidos modificados (con aprobación explícita del owner): `docs/04-arquitectura.md` §3 y
  `docs/05-modelo-de-datos.md` §4 (notas), que ahora nombran `ProcessedRecordWriter` y el orden
  `sales_transaction` → `correction_log` → `quarantine_record`.
- El PR supera las ~400 líneas fuera de tests: unas 536 de Java, de las cuales unas 130 son SQL y la
  configuración del flujo.

## Sprint 2 — Pendientes de documentación (2026-10-22)
- Decisión del owner (2026-10-22): "Apruebo en una rama docs/pending-doc-fixes: actualizar docs/04 §3
  por D70, quitar ⚠ y ⭐ de docs/05, docs/07, docs/10 y del CHANGELOG, y cerrar el pendiente de git
  en lectura."
- Hecho:
  - `04` §3: `intakeStep` ya no marca el lote `RUNNING`. Lo hace el `JobExecutionListener` al empezar
    cada ejecución, también en un reinicio, y guarda el `job_execution_id` (D70). Cierra el pendiente
    de D70.
  - Los emojis de advertencia de `05` y `10` pasan a "Atención:" y la estrella de `07` pasa a "núcleo
    del proyecto", sin cambiar el sentido. El texto pendiente de la entrada del 2026-10-20 se reescribe
    con palabras. Cierra el pendiente de la regla de emojis; la cita literal de la frase del owner, más
    arriba, conserva sus caracteres.
  - Pendiente de git en lectura (entrada del 2026-10-20), cerrado sin cambiar `09`: la fila "Git" dice
    que el owner ejecuta los comandos de git que modifican el repo, así que leer (`status`, `diff`,
    `log`) ya está permitido tal como está escrita.
- Archivos protegidos modificados (con la aprobación del owner citada arriba): `docs/04-arquitectura.md`
  §3, `docs/05-modelo-de-datos.md` §6, `docs/07-plan-de-sprints.md` (Sprint 4) y
  `docs/10-datasets.md` §2.

## Sprint 2 — Endpoint de ingesta (2026-10-22)
- Hecho: FR-01 (AC-01.1 a AC-01.4, AC-01.6) y NFR-20. `POST /api/v1/ingestions` comprueba la extensión,
  guarda el archivo en `inbox/{batchId}/source.csv` mientras calcula el SHA-256, rechaza un archivo
  vacío o con solo cabecera, registra el lote en `RECEIVED` y lanza el job solo con
  `JobOperator.start(ingestionJob, batchId + sourceChecksum)`. Responde `202` con `Location` y el cuerpo
  de `06` B.1. Los errores salen en `problem+json` con `code` y `requestId`: `400 EMPTY_FILE`,
  `400 MISSING_FILE`, `413 FILE_TOO_LARGE` y `415 UNSUPPORTED_MEDIA_TYPE`. Swagger UI en
  `/swagger-ui.html`.
- Decisiones del owner (2026-10-22):
  - "Apruebo añadir springdoc-openapi-starter-webmvc-ui 3.1.1 como dependencia de runtime de
    pipeline-service."
  - "Apruebo que, hasta FR-02, POST /api/v1/ingestions responda 415 a los archivos .json." Hasta
    entonces, el comportamiento es más estricto que AC-01.2, que acepta `.json`.
- Decisiones:
  - D78: el `status` del `202` es `RECEIVED` si el lote sigue en cola y `RUNNING` si el job ya arrancó,
    aunque ya haya terminado: `06` B.1 solo admite esos dos valores, y el estado final lo da la consulta
    del lote (FR-14). | Reversible: sí.
  - D79: la comprobación de archivo vacío lee solo hasta el primer registro, con el lector del job. Un
    archivo que no se puede leer (UTF-8 inválido, cabecera vacía o repetida) no es un `400`: el lote se
    crea y el job lo deja `REJECTED` (AC-01.7, AC-01.8). | Reversible: sí.
  - D80: el `INSERT` del lote se confirma antes de `JobOperator.start`, porque el job corre en otro
    hilo. Endurece el código de 3c: los `UPDATE` de `IngestionBatchRepository` exigen haber actualizado
    exactamente una fila, y si no, lanzan una excepción en lugar de dejar el lote en un estado viejo.
    | Reversible: sí.
  - D81: cualquier fallo después de escribir el archivo borra `inbox/{batchId}/`. Si
    `JobOperator.start` falla, el lote pasa a `FAILED` con `INFRASTRUCTURE_ERROR` y la respuesta es
    `500`. | Reversible: sí.
  - D82: `X-Request-Id` solo se acepta si es un UUID; si no, se genera uno. Va al MDC (`requestId`), a la
    cabecera de respuesta y al `problem+json`. La propagación entre servicios es del Sprint 5.
    | Reversible: sí.
  - D83: el `type` de cada error sigue el patrón documentado en B.1
    (`https://pipemend.dev/problems/<code>`). Los errores propios de Spring (404, 405, tipo de contenido
    incorrecto) conservan su estado y su cuerpo, más el `requestId`, sin inventar códigos.
    | Reversible: sí.
  - D84: `max-file-size` y `max-request-size` salen los dos de `PIPELINE_MAX_UPLOAD_MB`, como pide
    AC-01.4. Un archivo de exactamente 50 MB puede rechazarse, porque la cabecera multipart también
    cuenta. | Reversible: sí.
  - D85: `server.tomcat.max-swallow-size: -1`. Tomcat rechaza una subida demasiado grande a partir de
    su `Content-Length` y, con más de 2 MB sin leer, corta la conexión mientras el cliente sigue
    enviando, así que muchos clientes no llegan a ver el `413` (lo reprodujo el test con el cliente HTTP
    del JDK). Con `-1`, Tomcat lee y descarta el resto antes de responder. Coste: el servidor recibe la
    subida entera aunque la rechace; aceptable en un servicio local sin autenticación (X-02).
    | Alternativas: un tope fijo, a cambio de que las subidas mayores vuelvan a cortarse
    | Reversible: sí | Aprobado por: owner (2026-10-22), "Confirmo D85: server.tomcat.max-swallow-size -1."
  - D86: `source_filename` guarda solo el último segmento del nombre, sin caracteres de control y con 255
    caracteres como máximo (se recorta por el principio y la extensión se conserva). | Reversible: sí.
  - D87: el contenedor de test es estático y lo comparten todos los contextos. El test del endpoint
    necesita un servidor HTTP real (MockMvc no aplica los límites de multipart) y por eso abre un segundo
    contexto. La suite sigue arrancando un solo contenedor. | Reversible: sí.
- TODO(owner-decision): `06` no define `code` para un `500` inesperado. Se responde `problem+json` sin
  `code`, porque añadir uno sería un valor nuevo de contrato (`09` §2.2).
- Pendiente para 4b (`feat/FR-04-duplicate-ingestion`):
  - Traducir el `23505` de `uq_batch_checksum_active` a `409 DUPLICATE_INGESTION`, con
    `existingBatchId` y `existingStatus`. Hasta entonces, un archivo duplicado devuelve `500` sin crear
    lote ni dejar archivo. `dev` no debe pasar a `main` entre 4a y 4b.
  - Para un lote previo `FAILED`, el `detail` dice que el lote anterior falló y que reenviarlo
    duplicaría datos, sin nombrar ninguna ruta. Añadir la sugerencia de restart cuando llegue FR-21, o
    documentar la limitación en el README si FR-21 se recorta.
- Archivos protegidos modificados: ninguno. `build.gradle.kts` recibe una dependencia de runtime nueva
  con aprobación explícita del owner; no cambia ninguna versión mayor.
- Tamaño: unas 435 líneas fuera de tests más esta entrada, frente a las ~360 estimadas. Supera las ~400.

## Sprint 2 — Ingestas duplicadas (2026-10-22)
- Hecho: FR-04 (AC-04.2, AC-04.3, AC-04.3b y AC-04.5).
  - Si `uq_batch_checksum_active` devuelve un `23505`, la respuesta es `409 DUPLICATE_INGESTION` con
    `existingBatchId` y `existingStatus`. Antes no se consulta nada: insertar y traducir el error
    impide que dos subidas simultáneas pasen las dos.
  - Si el lote previo está `FAILED`, el `detail` dice que falló y que reenviarlo duplicaría datos, sin
    nombrar ninguna ruta.
  - Un lote previo `REJECTED` no bloquea: se crea uno nuevo.
  - Dos subidas simultáneas del mismo archivo dan exactamente un `202` y un `409`.
  - El `500` lleva ahora `code = INTERNAL_ERROR`.
- Decisiones del owner (2026-10-22):
  - "Confirmo D85: server.tomcat.max-swallow-size -1."
  - "Apruebo añadir el code INTERNAL_ERROR para el 500 en docs/06 B.1 y contracts/, y anotar en
    docs/02 AC-01.2 que .json responde 415 hasta FR-02." `contracts/` todavía no existe, así que el
    código va solo en `06` B.1; se exportará con el contrato del Sprint 3. Cierra el
    `TODO(owner-decision)` de la 4a.
- Decisiones:
  - D88: enmienda D81. Si `JobOperator.start` falla, el job no llegó a ejecutarse ni escribió nada, así
    que se borran la fila del lote (que sigue en `RECEIVED`) y su directorio, y la respuesta es `500`.
    Antes el lote quedaba `FAILED` y, como `uq_batch_checksum_active` solo excluye los `REJECTED`,
    bloqueaba el checksum para siempre, sin archivo con el que reiniciarlo. Si el lote ya no está en
    `RECEIVED`, no se borra nada. | Reversible: sí.
  - D89: la limpieza del directorio solo cubre lo que pasa antes de que `JobOperator.start` termine
    bien. Después, el directorio pertenece al job y no se borra nunca, aunque falle la respuesta (por
    ejemplo, la lectura del estado). | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner): `docs/06-contrato-api.md` B.1
  (`500 INTERNAL_ERROR`, un cambio compatible del contrato) y `docs/02-requisitos-funcionales.md`
  AC-01.2 (nota sobre `.json` hasta FR-02).
- Pendiente:
  - Añadir la sugerencia de restart al `409` de un lote `FAILED` cuando llegue FR-21, o documentar la
    limitación en el README (`docker compose down -v`) si FR-21 se recorta (AC-04.3).
  - Los errores propios de Spring (404, 405, tipo de contenido incorrecto) salen en `problem+json`
    pero sin `code`. Se resuelve con FR-14 o FR-18.
  - `dev` ya puede pasar a `main`: con esta rama, un duplicado vuelve a ser un `409`.

## Sprint 2 — Reconciliación de arranque (2026-10-22)
- Hecho: FR-04 (AC-04.6). Al arrancar, `pipeline-service` pasa por `JobOperator.recover(...)` cada
  ejecución de `ingestionJob` que quedó `STARTING`, `STARTED` o `STOPPING`. Las busca con
  `JobRepository.findRunningJobExecutions`, sin SQL sobre las tablas `BATCH_*`. Después:
  - un lote `RUNNING` pasa a `FAILED` con `INTERRUPTED`, y su archivo se queda en el inbox para FR-21;
  - un lote `RECEIVED` (en cola) se reencola con `JobOperator.restart(...)`;
  - un lote `RECEIVED` sin ejecución se lanza con `JobOperator.start(...)` (AC-04.6 y ADR-0009 §4);
  - un lote en un estado final no se toca: solo se recupera su ejecución.
  - Test con un apagado real: el estado se siembra en PostgreSQL con los repositorios y después arranca
    un segundo contexto Spring contra la misma BD y el mismo inbox, sin mocks. Un tercer arranque no
    cambia nada.
- Decisión del owner (2026-10-22): "Apruebo que la reconciliación de AC-04.6 corra antes de arrancar
  el servidor web, que los lotes RECEIVED con ejecución en STARTING se recuperen y se reencolen con
  JobOperator.restart, y actualizar docs/04 §3 y la tabla de docs/02 §5."
- Decisiones:
  - D90: un lote `RECEIVED` con una ejecución en curso no ha ejecutado ningún step, porque
    `markRunning` está en `beforeJob` y los steps corren después (`AbstractJob.execute`, 6.0.5). Por
    eso se reencola en vez de quedar `FAILED`, que bloquearía su checksum. Incluye la ejecución en
    `STARTED`: `AbstractJob` la pone en `STARTED` antes de llamar a `beforeJob`. El restart vuelve a
    empezar en `intakeStep`, porque `SimpleStepHandler.shouldStart` ejecuta todo step sin una
    `StepExecution` previa. | Reversible: sí.
  - D91: la reconciliación es un `SmartLifecycle` de fase 0, no un `ApplicationRunner` ni un
    `SmartInitializingSingleton`. Corre antes del servidor web (fase `Integer.MAX_VALUE - 2048`) y
    después de que `MapJobRegistry` registre los jobs en `afterSingletonsInstantiated`, que es lo que
    necesita `restart`. | Reversible: sí.
  - D92: si la reconciliación falla, el arranque falla. Seguir arrancando junto a lotes en un estado
    desconocido sería un "catch que tiene éxito". | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner): `docs/04-arquitectura.md` §3
  (la reconciliación) y `docs/02-requisitos-funcionales.md` §5 (la fila `RECEIVED` de la tabla).
- Pendiente:
  - FR-21: rechazar el restart de un lote `COMPLETED` aunque su ejecución figure `FAILED`. Ocurre si
    el proceso muere entre `afterJob` y el guardado final de Spring Batch (caso D).
  - Los contextos de test comparten la BD, así que cada contexto nuevo también reconcilia lo que
    dejaron otras clases de test. Ningún test lo comprueba hoy, pero conviene saberlo si aparece un
    test inestable.

## Sprint 2 — Aislamiento por lote en la reconciliación de arranque (2026-10-24)
- Hecho: FR-04 (AC-04.6). Un lote que la reconciliación no puede reconciliar ya no detiene el
  arranque.
  - Si su `recover`, `restart` o `start` lanza, se registra un `log.error` y el lote pasa a
    `FAILED` con `INFRASTRUCTURE_ERROR`. Ese UPDATE solo actúa desde `RECEIVED` o `RUNNING`, así que
    nunca pisa un estado final. Luego sigue con el siguiente lote.
  - Una ejecución cuyo `batchId` no se puede leer, o cuyo lote no tiene fila, se recupera igualmente
    con `recover` y deja un `log.error`. No hay lote que marcar.
  - Solo detiene el arranque un fallo de las consultas iniciales (`findRunningJobExecutions`,
    `findReceived`) o del propio UPDATE: los tres significan que la BD no está disponible.
  - Test con los rechazos reales de Spring Batch (`JobInstanceAlreadyCompleteException` en el
    restart y en el start), una ejecución sin fila, otra con un `batchId` ilegible y un lote normal
    que termina `COMPLETED`. Sin mocks del `JobOperator`.
- Decisión del owner (2026-10-24): "Apruebo que la reconciliación de arranque aísle cada lote: si su
  recover, restart o start falla, el lote queda FAILED con INFRASTRUCTURE_ERROR y el arranque sigue;
  solo un fallo de las consultas iniciales detiene el arranque."
- Decisiones:
  - D93: enmienda D92. Con D92, un solo lote que hacía fallar `recover`, `restart` o `start` detenía
    el arranque, y en cada reinicio volvía a encontrarse el mismo lote. La única salida era
    `docker compose down -v` o editar `BATCH_*` a mano, que 09 §3 prohíbe. No es un catch que
    convierta un error en éxito: el lote queda `FAILED` y visible, y la causa queda en el log. No
    puede repetirse en bucle, porque el lote sale de `RECEIVED`/`RUNNING` y su ejecución deja de
    estar en curso. | Reversible: sí.
- Archivos protegidos modificados: ninguno, salvo este CHANGELOG. La fila `INFRASTRUCTURE_ERROR` de
  `02` §5 ya cubre las excepciones no controladas, y D92 solo constaba aquí.

## Sprint 2 — Estado de lotes (2026-10-24)
- Hecho: FR-14 (AC-14.1 a AC-14.4) y el `code` de NFR-20 en los errores del framework.
  - `GET /api/v1/ingestions/{batchId}` devuelve el objeto de `06` B.2. Mientras el lote no está
    `COMPLETED`, los contadores y `aiCalls` salen de `COUNT(*)` sobre las tablas; al terminar, de las
    columnas guardadas (AC-14.2).
  - `GET /api/v1/ingestions?status=&page=&size=` usa la misma forma por elemento y ordena por
    `received_at DESC, id`, así que el orden es estable entre páginas. Usa el índice
    `ix_batch_status_received`, que ya existía.
  - Respuestas de error:
    - `404 BATCH_NOT_FOUND` para un lote inexistente;
    - `400 INVALID_PARAMETER` para un `batchId` que no es UUID, un `status` desconocido, `page` < 0 o
      `size` fuera de 1..200;
    - los errores propios de Spring llevan como `code` el nombre de su estado HTTP.
  - Corrige de paso que un parámetro con un tipo inválido acababa en `500`.
- Decisión del owner (2026-10-24): "Apruebo los DTO de contrato de GET /api/v1/ingestions/{batchId}
  y del listado (cada elemento con la forma de B.2), añadir a docs/06 B los codes BATCH_NOT_FOUND,
  NOT_FOUND, METHOD_NOT_ALLOWED e INVALID_PARAMETER con size > 200 → 400, la regla de que los demás
  errores del framework usan como code el nombre del estado HTTP en mayúsculas, y que esta rama
  incluya el code de NFR-20."
- Decisiones:
  - D94: los contadores de un lote `FAILED`, `REJECTED`, `RECEIVED` o `RUNNING` también salen de
    `COUNT(*)`, porque solo `complete` guarda las columnas. Así, un lote `FAILED` muestra los chunks
    que llegó a confirmar. | Reversible: sí.
  - D95: `read` no tiene caso `null`. `read_count` es `NOT NULL DEFAULT 0` en V2, así que vale `0`
    en `RECEIVED` y en un `REJECTED` del intake sin tratamiento especial. | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner): `docs/06-contrato-api.md` B
  (regla de los errores del framework, los codes nuevos, el límite de `size`, las notas de B.2 y la
  forma del listado) y los DTO de contrato `BatchResponse` y `PageResponse`.
- Pendiente:
  - Cuando llegue FR-08, `complete` debe guardar también `ai_calls_count`. Hoy no lo guarda, y un
    lote `COMPLETED` mostraría `aiCalls = 0`.
  - Cerrado: el `code` en los 404 y 405 de Spring (pendiente de la entrada de ingestas duplicadas).

## Sprint 3 — Contrato de triage (2026-10-24)
- Hecho: FR-08, la parte del contrato (`06` A.1). Todavía no hay ruta `/v1/triage`.
  - `ai-service/app/domain/contracts.py` contiene `TriageRequest` y `TriageResponse`, con sus enums.
    - La request rechaza los campos desconocidos (`extra="forbid"`, `422`). La respuesta los
      ignora, así que añadir un campo opcional sigue siendo compatible (`09` §7.5).
    - Los validadores de la respuesta solo cubren lo que no necesita la request: `correction` ⇔
      `AUTO_FIXABLE`, `suggestedHumanAction` en `NEEDS_HUMAN_REVIEW`, `recordDecision` y
      `maxSeverity` coherentes y ningún `violationId` repetido. El resto de AC-08.7 queda para
      `TriageResponseValidator`, en el pipeline.
  - `contracts/ai-service.openapi.json` se genera con `uv run python -m app.contract_export` (desde
    `ai-service`). Un test lo compara byte a byte con el archivo versionado, así que una
    desincronización hace fallar el paso "Test" del CI sin tocar `ci.yml`.
  - `contracts/fixtures/` contiene 24 fixtures escritas a mano a partir del contrato, sin usar
    `data/` ni `labels.csv`. Cada inválida rompe una sola regla. `index.json` dice, para cada una,
    qué request la acompaña, el resultado esperado y si Pydantic la acepta, para que la usen pytest
    y, más adelante, los tests Java.
- Decisión del owner (2026-10-24): "Apruebo crear ai-service/app/domain/contracts.py con los modelos
  de TriageRequest y TriageResponse de docs/06 A.1, generar contracts/ai-service.openapi.json con
  app.contract_export, escribir a mano las fixtures de contracts/fixtures/, modificar docs/06 para
  añadir a expected las claves expectedColumns y receivedColumns (D63), las filas violationId y
  field a la tabla de la respuesta y la regla de que la request rechaza campos desconocidos con
  422, y alinear docs/02 AC-08.7 con el orden de 06."
  - Respuestas a las preguntas del plan: export con `app.openapi()` más los modelos añadidos;
    orden de las `analyses` opción A (el pipeline también rechaza un orden distinto);
    `violationId` y `field` obligatorios; `extra="forbid"` en la request, escrito en `06` junto a
    las otras dos fronteras; `expectedColumns` y `receivedColumns`.
- Decisiones:
  - D96: cierra D63. `expected` de `MALFORMED_ROW` lleva `expectedColumns` y `receivedColumns`.
    `receivedColumns` es `null` si la línea no se pudo separar en columnas (comilla suelta). El
    pipeline empieza a emitirlas en su rama de FR-07. | Reversible: sí (claves opcionales).
  - D97: los esquemas añadidos se generan como los generará FastAPI 0.141.1 cuando exista la ruta.
    Lo verifiqué en el código fuente de FastAPI:
    - `fastapi/_compat/v2.py`, `get_definitions` (l.285-336): la request en modo `validation` y la
      respuesta en modo `serialization`, porque `separate_input_output_schemas=True` conserva el
      modo de cada campo (l.329);
    - `REF_TEMPLATE = "#/components/schemas/{model}"` (`fastapi/openapi/constants.py:3`);
    - las descripciones se recortan en el primer `\f` (l.337-340).

    Los nombres los pone Pydantic, que solo añade `-Input` o `-Output` cuando un modelo se usa en
    los dos modos. Ningún modelo del contrato está en los dos lados, y el export falla si aparece
    un sufijo. | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner): `ai-service/app/domain/contracts.py`
  (nuevo), `contracts/**` (nuevo), `docs/06-contrato-api.md` (las tres fronteras, A.1) y
  `docs/02-requisitos-funcionales.md` AC-08.7 (el orden).
- Pendiente:
  - Rama de la ruta `POST /v1/triage`: un test que confirme que `build_spec()` es igual a
    `app.openapi()` sin el añadido. Cuando ese test pase, el añadido se puede quitar.
  - Rama del pipeline (FR-07 y AC-08.7): emitir `expectedColumns` y `receivedColumns`, y usar las
    fixtures de `contracts/fixtures/` en `TriageResponseValidator`.

## Sprint 3 — Proveedor LLM y mock (2026-11-01)
- Hecho: FR-17 (AC-17.1, AC-17.2) y la frontera LLM → `ai-service` de `06`. Sigue sin haber ruta
  `/v1/triage`, `triage_service`, `rules.py` ni caché.
  - `ai-service/app/providers/`: protocolo `LLMProvider` asíncrono, `create_provider` y `MockProvider`,
    que cubre los 20 `defect_type` de `10` §3 sin conocerlos: mira `errorCode`, `field`,
    `receivedValue` y `expected`, y nunca `record.raw`.
  - `ai-service/app/domain/llm_output.py`: salida del LLM con `extra="forbid"`.
  - `ai-service/app/domain/triage_prompt.py`: bloque `<triage_context>` con la solicitud como dato.
- Decisión del owner (2026-11-01): "Apruebo crear ai-service/app/domain/llm_output.py con la salida
  del LLM de la decisión 4 aunque esa frontera sea de FR-08 y el PR sea de FR-17, modificar docs/04
  (árbol de §6, async en §9 y timeout con asyncio.timeout en el paso 5 de §6), modificar docs/02
  AC-17.2 para que el mock pueda llevar una tabla fija de alias y tokens nulos en mock.py, añadir la
  entrada al CHANGELOG, copiar en mock.py los alias y los tokens nulos con un test contra los YAML,
  añadir pyyaml==6.0.3 al grupo dev de ai-service/pyproject.toml y actualizar uv.lock, y superar las
  400 líneas en esta rama (hasta ~600)."
- Decisiones:
  - D98: el mock lleva una copia fija de los alias y de los tokens nulos, única excepción al "solo a
    partir de la solicitud" de AC-17.2. No lee archivos en ejecución; un test la compara con los
    YAML de `pipeline-service/src/main/resources/schemas/`. `pyyaml` queda declarado en el grupo
    dev. | Alternativas: solo los pares de ejemplo, que no bastan porque el generador elige
    cualquier alias; leer el YAML, que no está en la imagen de `ai-service`. | Reversible: sí.
  - D99: la solicitud llega al mock dentro del `user_prompt`, porque cambiar la firma de `04` §9
    exige ADR. El JSON del bloque escribe cada `<` como `\u003c`, así que ningún dato puede contener
    el marcador de cierre, tampoco para un LLM real. Sin bloque, el mock lanza una excepción y nunca
    responde con un análisis vacío. `render_context` deja resuelto el idioma, y el mock no consulta
    `Settings`. | Reversible: sí.
  - D100: el timeout es del que llama, con `asyncio.timeout`, y `temperature` es del constructor de
    cada proveedor real. La firma de `04` §9 solo gana `async` (NFR-10, `09` §7.6). | Reversible: sí.
  - D101: la salida del LLM solo tiene `summary` y `analyses`. `recordDecision`, `maxSeverity`,
    `requestId` y `meta` los pone el servicio. No lleva `max_length` (`06` regla 5) ni la comprobación
    `correction` ⇔ `AUTO_FIXABLE` (`06` regla 3). Solo acepta camelCase, y `confidence` es estricto:
    `"0.97"` y `true` son salida inválida. | Reversible: sí.
  - D102: la factory solo tiene la rama de `mock`; cualquier otro valor lanza `ValueError` con su
    nombre. No se invoca al arrancar, así que AC-17.3 no cambia. | Reversible: sí.
  - D103: lo que queda fuera del catálogo (`quantity = "6.0"`, `$2.55`, `2,550`, `2.555`,
    `12/25/2010`) va a humano en `MEDIUM`, por encima del piso de esos códigos. `DATE_AMBIGUOUS`
    también: el mock no propone para que luego rechace el verificador. `MAX_LENGTH_EXCEEDED` va a
    humano en `HIGH`, y un test recorre todos los `ErrorCode`, con valores dentro y fuera del
    catálogo, contra los pisos de `06` A.1. | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner):
  `ai-service/app/domain/llm_output.py` (nuevo), `docs/04-arquitectura.md` (§6 y §9),
  `docs/02-requisitos-funcionales.md` AC-17.2.
- Pendiente:
  - Rama de `triage_service`:
    - comprobar que las `analyses` son exactamente las violaciones enviadas, en el mismo orden;
    - anular `correction` en `NEEDS_HUMAN_REVIEW`: `06` regla 1 solo cubre los códigos no
      corregibles, y `TriageResponse` rechazaría el resto;
    - fijar `llmCalls` con el mock: el ejemplo de `06` dice 0;
    - decidir qué hacer hasta que exista `prompts/triage_v1.md`, que es del Sprint 5, aunque `04` §6
      paso 4 lo use.
  - Sprint 5: hasta entonces, un `LLM_PROVIDER` real termina en `ValueError` al crear el proveedor.
  - Sprint 4 (AC-10.6): la fixture de `contracts/fixtures/` con una instrucción inyectada que pide
    NFR-14. Por ahora, el test del mock lleva la instrucción en línea.

## Sprint 3 — `triage_service`, reglas duras y caché (2026-11-01)
- Hecho: el flujo de `04` §6.2 hasta donde `07` lo lleva en el Sprint 3, con AC-08.3 y AC-08.4 completos
  y AC-08.1, AC-08.2 y AC-08.8 probados contra el servicio. Sin HTTP: el servicio lanza excepciones
  propias y sigue sin haber ruta `/v1/triage`.
  - `ai-service/app/domain/rules.py`: reglas 1, 2, 3, 5 y 6 de `06` A.1 y descarte de caché de AC-08.4 c.
    La regla 4 ya la cumple `LlmCorrection`.
  - `ai-service/app/services/cache.py`: clave de NFR-11 y LRU con TTL.
  - `ai-service/app/services/triage_service.py`: caché, llamada, validación, reglas y `meta`.
  - Cierra los cuatro pendientes de esta rama en la entrada anterior.
- Decisión del owner (2026-11-01): "Apruebo crear ai-service/app/domain/rules.py, modificar
  ai-service/app/domain/contracts.py para añadir las constantes de longitud, modificar docs/04 §6.2
  (nota del paso 4 sobre el prompt de sistema vacío hasta el Sprint 5, alcance de los pasos 1, 3, 5 y 6
  según docs/07, y recorte del paso 7 solo para textos con máximo), y añadir la entrada al CHANGELOG,
  en esta rama y hasta ~450 líneas sin tests."
- Decisión del owner (2026-11-01): "Apruebo modificar docs/09 §7.4 para que remita a la excepción de la
  tabla fija de AC-17.2, y corregir en docs/CHANGELOG.md la línea de D99 para que diga \u003c."
- Decisiones:
  - D104: sin `prompts/triage_v1.md`, el prompt de sistema va vacío. Solo es aceptable porque
    `create_provider` únicamente construye el mock, que lo ignora: un proveedor real no puede llegar a
    ese código. | Alternativa: un borrador con ese nombre, que quedaría 🔴 al llegar a `main` y
    adelantaría el Sprint 5. | Reversible: sí.
  - D105: se sigue a `07` donde `04` §6.2 describe más: plazo total, tope diario, `asyncio.timeout` y
    reparación son del Sprint 5. Con el mock nada de eso puede ocurrir. Las excepciones del proveedor
    se propagan hasta el "mapeo de errores del SDK" del Sprint 5. | Reversible: sí.
  - D106: `suggestedHumanAction` no se recorta: `06` y el contrato no le fijan máximo, y añadirlo
    cambiaría el contrato. Lo acota `LLM_MAX_OUTPUT_TOKENS`. | Reversible: sí.
  - D107: `meta.llmCalls` es 0 con el mock, también si no hay acierto de caché: `06` cuenta "llamadas
    reales al LLM" y su ejemplo con mock dice 0. AC-08.6 cuenta por `cacheHit`, así que el presupuesto
    no cambia. | Reversible: sí.
  - D108: AC-08.4 c usa contención literal sin distinguir mayúsculas, sobre valores no vacíos. Un
    valor corto como `"1"` descarta un texto con `2010`, y eso solo cuesta una llamada; limitar por
    palabra podría dejar pasar un valor. Sin `sourceHeader`, la columna propia cuenta como ajena.
    | Reversible: sí.
  - D109: `analyses` distintas de las violaciones (conjunto, orden o `field`) son salida inválida y no
    se guardan: ninguna regla lo arregla. Una `correction` con `originalValue` distinto de
    `receivedValue`, o con `proposedValue` nulo fuera de `NULLIFY_TOKEN`, no es "válida" (`06` regla 3)
    y va a humano. Cualquier `NEEDS_HUMAN_REVIEW` pierde su `correction`, y si no trae acción recibe un
    texto fijo es/en, porque `Analysis` la exige. | Reversible: sí.
  - D110: `explanation` y `summary` se recortan contando caracteres, sin puntos suspensivos y antes de
    guardar en caché. La plantilla de `summary` de un acierto usa las mismas frases que el mock, de
    modo que con mock solo `meta` distingue un acierto de un fallo (NFR-13). | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner):
  `ai-service/app/domain/rules.py` (nuevo), `ai-service/app/domain/contracts.py` (constantes, sin cambio
  en la spec), `docs/04-arquitectura.md` (§6.2), `docs/09-reglas-para-agentes-ia.md` (§7.4).
- Pendiente:
  - Rama `feat/FR-08-triage-route`: la ruta `POST /v1/triage`, `errors.py`, `ProblemDetail`, `main.py`,
    `cache.entries` en `system.py`, el cambio en `contract_export.py` y la spec; el test de que el
    export es igual a `app.openapi()` puro; las respuestas HTTP de AC-08.8, AC-08.1 y AC-08.2;
    `LlmInvalidOutputError` → `502 LLM_INVALID_OUTPUT`; `503` para un proveedor real;
    `400 INVALID_REQUEST` si `requestId` difiere de `X-Request-Id`. El owner aceptó las decisiones de
    esa rama con dos correcciones: la spec declara todos los códigos de `06` A.5, también 429 y 504, y
    la fila 500 lleva todas sus columnas, alineada con NFR-07.
  - Sprint 4: riesgo de NFR-13. La caché de `ai-service` sobrevive a una base limpia si no se reinicia
    el proceso: la segunda ejecución tendría más `cacheHit = true` y menos `ai_calls_count`. Resuelto
    el 2026-11-15 con D184: "base limpia" es el stack entero (`down -v`), nota en `03` NFR-13.
  - Sprint 5: cumplir `09` §7.11 con `triage_v1.md` antes de añadir un proveedor real; contar
    `llmCalls` reales; plazo total, `asyncio.timeout`, tope diario, reparación y mapeo de errores.

## Sprint 3 — Ruta `POST /v1/triage` y errores (2026-11-03)
- Hecho: FR-08 por HTTP (AC-08.1, AC-08.2, AC-08.8 y un segundo envío idéntico con `cacheHit = true`),
  AC-17.3 y NFR-20 en `ai-service`, con los códigos de `06` A.5 declarados en la spec.
  - `ai-service/app/api/triage.py`: ruta `async def`.
  - `ai-service/app/api/errors.py`: `problem+json`, también para 404 y 405.
  - `contract_export.py` ya no añade nada: la spec es `app.openapi()`.
  - `cache.entries` de `GET /v1/info` es real.
- Decisión del owner (2026-11-03): "Apruebo modificar ai-service/app/domain/contracts.py para añadir
  ProblemDetail, regenerar contracts/ai-service.openapi.json con la ruta POST /v1/triage y los códigos
  de 06 A.5 como esquema inline, aceptando que los esquemas existentes pierdan únicamente sus default
  null al pasar a app.openapi() puro; modificar docs/06 A.5 para añadir la fila 500 INTERNAL_ERROR,
  alinear la fila de transporte a 502/503/504 sin problem+json y aclarar en las cabeceras que un
  X-Request-Id ausente se genera y uno que no es UUID da 422; modificar docs/03 NFR-07 para añadir 500
  a la lista de fallas del circuit breaker, sin cambiar sus reintentos; modificar el árbol de docs/04
  §6.2 para añadir errors.py; capturar Exception en el middleware para responder 500 INTERNAL_ERROR;
  responder 404 y 405 en problem+json con NOT_FOUND y METHOD_NOT_ALLOWED en ai-service, documentándolo
  en 06 A.5; cambiar en test_provider_factory.py el ValueError por la excepción propia; y añadir la
  entrada al CHANGELOG."
- Corrección: **D97 estaba equivocada.** Decía que los esquemas añadidos se generaban como los generaría
  FastAPI 0.141.1 cuando existiera la ruta, y lo apoyaba en `get_definitions`. Faltó el último paso de
  `get_openapi` (`fastapi/openapi/utils.py:679`), con `exclude_none=True`, que quita todo `default: null`.
  Con la ruta puesta y el añadido todavía en el código, el test de igualdad falló:
  `ValueError: schema Expected already exists with another definition`. La entrada de D97 no se reescribe.
- Decisiones:
  - D111: la spec pasa a ser `app.openapi()` puro y sus esquemas pierden 16 `default: null` (12 en
    `Expected`, 2 en `Violation`, 1 en `TriageOptions`, 1 en `TriageRequest`). `required`, tipos y enums
    no cambian. Comprobado una vez contra `dev`: sin esos `default`, los 23 esquemas y las rutas
    existentes son idénticos. | Reversible: sí.
  - D112: un `X-Request-Id` que no es UUID da `422 VALIDATION_ERROR`, por el tipo de la cabecera; si
    falta, no hay error. `requestId` del error repite lo recibido, así que en `ProblemDetail` es texto.
    | Reversible: sí.
  - D113: `ProblemDetail` va inline en cada código y se genera desde el modelo, con sus `$defs` resueltos.
    `model` en `responses` declararía también `application/json`, que es falso. | Reversible: sí.
  - D114: el 500 se responde desde el middleware y no desde un handler de `Exception`, que Starlette
    ejecuta fuera del middleware, sin `X-Request-Id`, y relanza. El log `ERROR` lleva tipo y líneas del
    traceback, sin el mensaje, que podría citar la fila (NFR-08). | Reversible: sí.
  - D115: `detail` siempre es texto. El 422 añade `errors: [{loc, type}]`, sin `msg`, `input` ni `ctx`, y
    con `loc` cortado en `body.record.raw`. | Reversible: sí.
  - D116: `ProviderNotConfiguredError` reemplaza al `ValueError` de D102, porque `read_context` también
    lanza `ValueError` y un fallo interno sería un 503. Da 503 sin key (AC-17.3) y con un proveedor
    real aún sin implementar. | Reversible: sí.
  - D117: una caché por `create_app()`, en `app.state`, creada al arrancar. Su tamaño sale de
    `get_settings()` aunque un test sustituya esa dependencia. | Reversible: sí.
  - D118: 404 y 405 usan como `code` el nombre del estado, igual que `06` Parte B, y el 405 conserva
    `Allow`. En A.5 sus columnas dicen "igual que 400": no reintenta, no cuenta para el circuit breaker
    y `AI_INVALID_RESPONSE`. NFR-07 no los nombra. | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner):
  `ai-service/app/domain/contracts.py`, `contracts/ai-service.openapi.json`,
  `docs/06-contrato-api.md` (cabeceras y A.5), `docs/03-requisitos-no-funcionales.md` (NFR-07),
  `docs/04-arquitectura.md` (§6.2).
- Test existente modificado (con aprobación explícita del owner): `test_provider_factory.py` espera
  `ProviderNotConfiguredError` en lugar de `ValueError`, con el mismo `match`.
- Pendiente:
  - Sprint 4: el pipeline trata 500 como `AI_UNAVAILABLE`, sin reintento y contando para el circuit
    breaker (`06` A.5). Esta rama no lleva código de reintentos.
  - Sprint 5: hasta entonces, un `LLM_PROVIDER` real con key da `/health` `ok`, pero `/v1/triage`
    responde 503. La spec ya declara 429 y 504, que hasta entonces no se emiten.

## Sprint 3 — Contexto de FR-07 y petición de triage en el pipeline (2026-11-04)
- Hecho: FR-07 (AC-07.2, AC-07.3; AC-07.1 y AC-07.4 parciales, ver D121) y el DTO de la petición de `06` A.1.
  Sigue sin haber cliente HTTP: `DisabledAiTriagePort` recibe la petición y responde "no disponible".
  - `triage/contract/TriageRequest.java` y `triage/TriageRequestBuilder.java`.
  - `RawRecord.Malformed` lleva `expectedColumns` y `receivedColumns`, y el pipeline los emite en
    `expected` y en `quarantine_record.violations` (D96).
  - `validation/Text.truncate` recorta por code points; también lo usa `technicalMessage`.
- Decisión del owner (2026-11-04): "Apruebo crear el DTO TriageRequest en
  pipeline-service/src/main/java/com/pipemend/pipeline/triage/contract/, que expected siga siendo un Map
  en la petición, que AiTriagePort reciba TriageRequest, aplazar al Sprint 5 AI_REDACT_FIELDS y
  AI_SEND_FULL_RECORD dejando AC-07.1 parcial, añadir la entrada al CHANGELOG, y cambiar
  RawRecordReaderTest, RecordProcessorTest y ProcessedRecordWriterTest por las columnas de D96."
- Decisión del owner (2026-11-04): "Apruebo modificar docs/03 NFR-07 para añadir 404 y 405 a lo que no
  cuenta para el circuit breaker, en la primera rama del pipeline."
- Decisión del owner (2026-11-04): "Apruebo corregir en docs/CHANGELOG.md la entrada de FR-07 para dejar
  AC-07.4 como parcial, y añadir a la condición previa del Sprint 5 el envío sin _rawLine con
  AI_SEND_FULL_RECORD=false y la limitación en el README."
- Decisiones:
  - D119: `AiTriagePort` recibe `TriageRequest`, como `04` §4 (`triage(context)`). El builder ya corre
    con cada registro inválido, y un fallo suyo termina en `PROCESSING_ERROR`. | Reversible: sí.
  - D120: `expected` sigue siendo un `Map` en la petición, porque una clave ausente y un valor nulo
    difieren en `receivedColumns`. Es la excepción a "DTO como `record`" de `04` §6.1. Un test compara
    cada tipo de regla del YAML real con el esquema `Expected` de `contracts/ai-service.openapi.json`, sin
    dependencias nuevas. | Reversible: sí.
  - D121: `AI_REDACT_FIELDS` y `AI_SEND_FULL_RECORD` se aplazan al Sprint 5 (`07`), y AC-07.1 y AC-07.4
    quedan parciales: AC-07.4 también depende de `AI_SEND_FULL_RECORD`. `customer_id` llega sin redactar
    a `ai-service`, que es local y cuyo mock no lee `record.raw`. | Reversible: sí.
  - D122: el límite de 1 000 de `technicalMessage` y el de 2 000 de `_rawLine` cuentan code points, como
    `ai-service`, y nunca parten un emoji. `_rawLine` solo se recorta en la petición; `raw_payload`
    queda íntegro. | Reversible: sí.
  - D123: el pipeline no envía `explanationLanguage` (`options` es `null`), y `ai-service` usa
    `AI_EXPLANATION_LANGUAGE`. `QuarantineWriter` reutiliza los ids de la petición, de modo que `v1` es
    la misma violación en ambos lados. | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner):
  `pipeline-service/.../triage/contract/TriageRequest.java` (nuevo), `docs/03-requisitos-no-funcionales.md`
  (NFR-07), `docs/CHANGELOG.md`.
- Tests existentes modificados (con aprobación explícita del owner): `RawRecordReaderTest`,
  `RecordProcessorTest` y `ProcessedRecordWriterTest`, por las columnas de D96. También cambia
  `RecordTestSupport`, el helper que construye el procesador.
- Pendiente:
  - Rama `feat/FR-08-response-validator`: `TriageResponse`, sus enums, `TriageJson`,
    `TriageResponseValidator` y las 18 fixtures de respuesta. Aceptadas de forma provisional: el mapper
    estricto, que además debe fallar con contenido tras el JSON, y las comprobaciones más allá de AC-08.7.
  - Rama `feat/FR-08-triage-client`: `AI_REVIEW_REQUIRED` para un `AUTO_FIXABLE`, provisional hasta el
    Sprint 4, y `ai_analysis` con el cuerpo recibido. Su plan revisa el riesgo de 30 s por fila y WireMock.
  - **Condición previa del Sprint 5, junto a `09` §7.11:** ningún proveedor real antes de aplicar
    `AI_REDACT_FIELDS` y `AI_SEND_FULL_RECORD`, incluido el envío sin `_rawLine` con
    `AI_SEND_FULL_RECORD=false`, y de documentar esa limitación en el README (AC-07.4).

## Sprint 3 — `TriageResponse` y validación de la respuesta (2026-11-05)
- Hecho: FR-08, AC-08.7 y la parte de formato de AC-12.3 (JSON inválido, enum desconocido, campos faltantes).
  Nadie llama todavía a este código: lo cablea `feat/FR-08-triage-client`.
  - `triage/contract/`: `TriageResponse`, `Severity`, `Classification`, `RootCause`, `Operation` y `TriageJson`.
  - `triage/TriageResponseValidator.java`: clase pura. Las 18 fixtures de respuesta están asignadas: 4
    válidas, 3 las rechaza `TriageJson` y 11 el validador, cada una por su motivo.
- Decisión del owner (2026-11-05): "Apruebo crear en
  pipeline-service/src/main/java/com/pipemend/pipeline/triage/contract/ los DTO TriageResponse, sus enums
  Severity, Classification, RootCause y Operation, y TriageJson como mapper estricto solo para la respuesta
  de triage, que rechaza contenido tras el JSON y lanza una excepción propia sin el mensaje de Jackson; que
  TriageResponseValidator aplique AC-08.7 más confidence en [0,1], acción no vacía en NEEDS_HUMAN_REVIEW,
  proposedValue nulo solo con NULLIFY_TOKEN y los límites de summary, explanation y meta de docs/06; y añadir
  la entrada al CHANGELOG."
- Decisión del owner (2026-11-05): "Apruebo cambiar
  pipeline-service/src/main/java/com/pipemend/pipeline/triage/contract/TriageJson.java para que rechace la cadena
  vacía o en blanco en campos numéricos y un cuerpo null con InvalidTriageJsonException, y añadir la nota al
  CHANGELOG."
- Corregido después de fusionar (hallado por el owner): `"inputTokens": ""` y `"   "`, igual que `outputTokens`,
  se aceptaban y quedaban como `null`, aunque la spec solo admite entero o `null`; y `TriageJson.parse(null)` lanzaba
  `IllegalArgumentException`. Ahora ambos lanzan `InvalidTriageJsonException`. El resto de las claves que no son
  texto ya fallaba con `""` y `"   "`, y lo cubre un test.
- Decisiones:
  - D124: `TriageJson` es un mapper estático propio y no un bean. El `JsonMapper` de Boot 4.1.1 (Jackson 3.1.5)
    acepta `"maxSeverity": 0` como `LOW`, convierte `"confidence": "0.97"` y `"summary": 5`, y con una clave
    repetida gana la última; el resto de la aplicación lo sigue usando. | Alternativas: configurar el mapper
    de Boot, que cambiaría a toda la aplicación. | Reversible: sí.
  - D125: todas las claves son `required = true`, y los constructores rechazan el `null` donde la spec no lo
    permite. Medido antes de escribir el código: `required` falla con la clave ausente y deja pasar el `null`
    explícito, también en `correction`, `suggestedHumanAction`, `originalValue`, `proposedValue`, `inputTokens`
    y `outputTokens`. | Reversible: sí.
  - D126: `TriageJson` lanza una excepción con mensaje fijo y sin causa, porque el mensaje de Jackson puede citar
    lo recibido. | Reversible: sí.
  - D127: el validador devuelve `Valid` con `recordDecision` y `maxSeverity` calculados, o `Invalid` con todas
    las incidencias, sin valores de la fila. El orden de `Severity` sostiene ese cálculo, y un test lo compara
    con la spec en orden exacto. | Reversible: sí.
  - D128: **los límites van más allá de AC-08.7**: `confidence` en [0,1], `summary` ≤ 1000 y `explanation` ≤ 800
    en code points, `meta` no negativo, `proposedValue` nulo solo con `NULLIFY_TOKEN` y acción no en blanco. Salen
    de `06` y son fallo cerrado. `ai-service` ya debe recortar esos textos (`06` regla 5), así que un texto largo
    aquí indica un bug suyo. La acción es más estricta a propósito: `ai-service` solo rechaza la cadena vacía,
    y aquí `"   "` también falla. | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner): `triage/contract/TriageResponse.java`,
  `Severity.java`, `Classification.java`, `RootCause.java`, `Operation.java`, `TriageJson.java` (nuevos) y
  `docs/CHANGELOG.md`.
- Pendiente:
  - Rama `feat/FR-08-triage-client`: guardar la respuesta cruda truncada a 4 KB en `ai_call_log.error_detail`
    (AC-12.3), porque `TriageJson` ya no da el motivo del fallo. Usar `Valid` para `recordDecision` y
    `max_severity`, nunca lo recibido. Un 200 sin cuerpo termina en `AI_INVALID_RESPONSE`.

## Sprint 3 — Cliente HTTP de triage y `ai_call_log` (2026-11-08)
- Hecho: FR-08 en el lado del pipeline, sin cablear. `HttpAiTriageClient` llama a `POST /v1/triage` y convierte cada
  respuesta en un `Reply` siguiendo `06` A.5. Cubre AC-08.5 (una fila de `ai_call_log` por llamada, también si falla,
  en su propia transacción) y AC-12.3 (cuerpo crudo en `error_detail`). AC-08.6 queda parcial: `outcome` distingue
  `SUCCESS` de `CACHE_HIT`, pero `ai_calls_count` llega con el cableado. El job sigue usando `DisabledAiTriagePort`
  hasta `feat/FR-08-quarantine-classifier`.
- Dependencia de test: `org.wiremock:wiremock-standalone:3.13.2`, la última 3.x en Maven Central; la serie 4 sigue en
  beta. El cliente usa `RestClient` con `JdkClientHttpRequestFactory`, sin dependencias nuevas de producción. Todos
  los tests usan 127.0.0.1: WireMock, un puerto cerrado y un listener con la cola de aceptación llena para el
  timeout de conexión.
- Decisión del owner (2026-11-08): "Apruebo partir el cliente en feat/FR-08-triage-client (HttpAiTriageClient,
  AiClientProperties, AiCallLogRepository con REQUIRES_NEW y TriageOutcome, sin cablear) y
  feat/FR-08-quarantine-classifier; añadir org.wiremock:wiremock-standalone:3.13.2 como dependencia de test en
  pipeline-service/build.gradle.kts; mapear docs/06 A.5 y las respuestas fuera de la tabla a quarantine_reason y
  outcome como propone el plan; guardar en error_detail el cuerpo crudo truncado a 4096 bytes UTF-8 y, en
  transporte, solo el tipo de excepción; que un fallo al escribir ai_call_log no se capture en el cliente y termine
  en PROCESSING_ERROR según NFR-03; aplazar al Sprint 4 marcar el lote agotado ante 429 LLM_BUDGET_EXHAUSTED y
  aceptar hasta entonces el riesgo de 30 s por fila; y añadir la entrada al CHANGELOG."
- Decisión del owner (2026-11-08), sobre la frase anterior: `TriageOutcome` no cambia en esta rama. Es una interfaz
  sellada que `RecordProcessor` recorre con un `switch` exhaustivo, y añadirle variantes obligaba a tocar el
  procesador. El cliente devuelve su propio `HttpAiTriageClient.Reply`.
- Decisiones:
  - D129: `Reply` tiene cuatro variantes. `Analysed` lleva la respuesta, el cuerpo tal cual y el `Valid` del
    validador. `Unavailable`, `InvalidResponse` y `BudgetExhausted` llevan un texto técnico sin el cuerpo.
    | Alternativas: ampliar `TriageOutcome` y tocar `RecordProcessor` aquí | Reversible: sí | Aprobado por: owner.
  - D130: fuera de la tabla de A.5 decide el estado HTTP, y el `code` solo distingue las filas de 429 y 502:
    - cualquier estado distinto de 200 que no sea 5xx ni 429 (otros 2xx, 3xx, 4xx sin fila): `AI_INVALID_RESPONSE`
      y `HTTP_ERROR`;
    - un 5xx con problem+json y `code` desconocido: `AI_UNAVAILABLE` y `HTTP_ERROR`;
    - un 5xx sin problem+json: `AI_UNAVAILABLE` y `UNAVAILABLE`.

    Un problem+json necesita `Content-Type: application/problem+json` y un `code` de texto. Los timeouts de conexión
    y de lectura se registran como `TIMEOUT`. | Reversible: sí | Aprobado por: owner.
  - D131: `error_detail` guarda el cuerpo crudo truncado a 4 096 bytes UTF-8 sin partir un code point (`05` §3.5).
    En un fallo de transporte guarda solo el nombre completo de la clase de la excepción; con el cuerpo vacío, `null`.
    `U+0000` se guarda como `U+FFFD` antes de truncar, porque PostgreSQL lo rechaza en `text`. | Reversible: sí.
  - D132: ni el cliente ni `AiCallLogRepository` capturan un fallo al escribir el log (NFR-03, `03` l.84); en la
    rama B, `RecordProcessor` lo convierte en `PROCESSING_ERROR`. | Reversible: sí | Aprobado por: owner.
  - D133: cada llamada envía `X-Request-Id` igual a `requestId` y también `X-Batch-Id` (`06` A, cabeceras
    obligatorias). | Reversible: sí.
  - D134: una respuesta que no pasa `TriageJson` o el validador no guarda nada de `meta`. Un `llmCalls` mayor que
    32 767 se trata como respuesta inválida, porque no cabe en `ai_call_log.llm_calls` (`smallint`). | Reversible: sí.
  - D135: el cuerpo de una respuesta no va a los logs a ningún nivel. Un rechazo por estado (400, 404, 405, 422 y
    los demás no 5xx) se registra en `ERROR` con el `requestId`, el estado y el `code` solo si es uno de A.5. Una
    respuesta que no pasa el validador va a `WARN` con las incidencias, sin valores. | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner): `docs/CHANGELOG.md`. Nueva dependencia de
  test en `pipeline-service/build.gradle.kts`.
- Pendiente:
  - Rama `feat/FR-08-quarantine-classifier`: cablear el cliente y retirar `DisabledAiTriagePort`; columnas de IA de
    `quarantine_record` y `ai_calls_count`; `AI_REVIEW_REQUIRED` provisional para un `AUTO_FIXABLE`; URL de loopback
    cerrada en los tests de Spring; comprobación manual con `docker compose`. `ai_analysis` es `jsonb`, que también
    rechaza `\u0000`: esa rama debe decidir qué hacer con él.
  - Sprint 4 (`07` l.109): reintentos de transporte (`attempts` > 1), circuit breaker (`CIRCUIT_OPEN`), `AiBudget`
    y marcar el lote agotado ante `429 LLM_BUDGET_EXHAUSTED` (`06` l.334), y la validación al arrancar del invariante
    de timeouts de NFR-07 (`03` l.98), que esta rama no implementa.
  - Riesgo aceptado hasta el Sprint 4: con `ai-service` colgado, cada inválida espera el timeout de lectura completo.
    En `dirty-1k` son 50 × 30 s ≈ 25 min con la transacción del chunk abierta, frente a ≲ 7 min con el circuit
    breaker (`03` l.104).

## Sprint 3 — Cableado del cliente y cuarentena con análisis (2026-11-08)
- Hecho: FR-08 cableado y FR-11 con análisis de IA. `HttpAiTriageClient` es el bean de `AiTriagePort`, y
  `DisabledAiTriagePort` se retira, sin flag ni perfil. `RecordProcessor` asigna `quarantine_reason` según `02` §5.
  `quarantine_record` guarda `ai_analysis`, `max_severity` y `ai_request_id`, y `ingestion_batch.ai_calls_count`
  se guarda al completar (AC-08.6 completo).
- Comprobación manual con `docker compose` (proyecto `pmprobe`, `--env-file` vacío, `LLM_PROVIDER=mock` por
  defecto), contra el `ai-service` real:
  - `dirty-1k`: `COMPLETED`, 950 `DIRECT`, 0 `AUTO_CORRECTED` y 50 en cuarentena, todas `AI_REVIEW_REQUIRED` con
    análisis y `ai_request_id`, y ninguna con `policy_decision`.
  - `ai_call_log`: 44 `SUCCESS` y 6 `CACHE_HIT`, todas con `attempts = 1`, así que `aiCalls = 44`, como define
    AC-08.6. Las 50 filas de cuarentena tienen su llamada.
  - Tiempos: 1,6 s de la subida a `COMPLETED`; 98,9 s de `up --build --wait` con el código nuevo; 1,5 s de `down -v`.
- Decisión del owner (2026-11-08): "Apruebo en feat/FR-08-quarantine-classifier: cablear HttpAiTriageClient como
  bean de AiTriagePort y borrar DisabledAiTriagePort sin flags; mover las variantes de Reply a TriageOutcome; que
  RecordProcessor asigne quarantine_reason según 02 §5, con AUTO_FIXABLE en AI_REVIEW_REQUIRED de forma provisional
  hasta el Sprint 4, y que cualquier excepción, también al escribir ai_call_log, termine en PROCESSING_ERROR;
  escribir ai_analysis con el cuerpo recibido, max_severity de Result.Valid, ai_request_id en toda llamada intentada
  (sustituye a D66) y ai_calls_count desde ai_call_log al completar; para U+0000 en ai_analysis y summary, la opción
  A; apuntar los tests de Spring a http://127.0.0.1:1; añadir IngestionJobTriageTest con un transformador de
  WireMock en loopback; hacer la comprobación manual con docker compose y el mock; cambiar los tests existentes
  listados en el plan, incluida la expectativa de ai_request_id de ProcessedRecordWriterTest; y añadir la entrada al
  CHANGELOG y la nota en docs/06 A.5."
- **Provisional hasta el Sprint 4:** un registro con todas sus violaciones `AUTO_FIXABLE` va a cuarentena con
  `AI_REVIEW_REQUIRED`, aunque `02` l.161 define ese motivo para "al menos una `NEEDS_HUMAN_REVIEW`". Sin
  `CorrectionPolicy` no se corrige nada, y `POLICY_REJECTED` afirmaría que actuó una política que no existe. Las
  métricas por motivo cuentan así esos registros hasta el Sprint 4.
- Decisiones:
  - D136: las variantes de `Reply` pasan a `TriageOutcome` y `HttpAiTriageClient` implementa `AiTriagePort`. El
    bean `aiTriagePort` vive en `IngestionJobConfiguration`. | Alternativas: conservar `Reply` y quitar el puerto |
    Reversible: sí | Aprobado por: owner.
  - D137: `summary` es el de la IA con `Analysed`, ya acotado a 1 000 code points por el validador, y el texto técnico
    del pipeline en los motivos `AI_*` y en `PROCESSING_ERROR` (AC-11.2). | Reversible: sí | Aprobado por: owner.
  - D138: `ai_request_id` va en toda llamada intentada, también en un `PROCESSING_ERROR` ocurrido durante o después
    de la llamada; si la excepción ocurre antes de llamar, queda `null`. Sustituye a D66. | Reversible: sí |
    Aprobado por: owner.
  - D139: `ai_analysis` es el cuerpo tal como llegó, solo con un análisis válido; `max_severity` es la de
    `Result.Valid`; `policy_decision` queda en `null` hasta el Sprint 4. | Reversible: sí | Aprobado por: owner.
  - D140: `ai_calls_count` se calcula en `complete()` con la misma cuenta que la API usa durante el lote: filas de
    `ai_call_log` sin `CACHE_HIT`, fallidas incluidas. | Reversible: sí.
  - D141: U+0000, opción A. El cliente revisa el árbol JSON del cuerpo entero (claves y cadenas, también las claves
    que `TriageJson` ignora) después de `TriageJson` y antes del validador. Si aparece, la respuesta es
    `InvalidResponse`, `ai_call_log` registra `INVALID_RESPONSE` y la fila va a cuarentena con `AI_INVALID_RESPONSE`
    y `ai_analysis` en `null`. U+0001 se acepta. | Reversible: sí | Aprobado por: owner.
    - **Medido:** el cuerpo trae U+0000 como el escape JSON `\u0000`, seis caracteres que `text` admite, así que
      `error_detail` guarda el cuerpo sin cambios. La sustitución por U+FFFD de D131 solo actúa con un byte NUL
      literal.
    - ~~Supuesto, sin test~~ **Medido con test** (2026-11-11, rama `fix/FR-01-FR-08-unstorable-values`): `TriageJson`
      rechaza el byte NUL literal, porque Jackson no admite caracteres de control sin escapar, y `error_detail` lo
      guarda como U+FFFD.
  - D142: los tests de Spring apuntan a `http://127.0.0.1:1` desde `PostgresTestConfiguration`.
    `IngestionJobTriageTest` registra un `HttpAiTriageClient` real con `@Primary` que apunta a WireMock, porque el
    `DynamicPropertyRegistrar` común gana a `@DynamicPropertySource` (medido: con la propiedad, el job seguía
    llamando al puerto cerrado). | Alternativas: un perfil de test, o mover la URL fuera de
    `PostgresTestConfiguration` | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner): `docs/06-contrato-api.md` (nota de U+0000
  en A.5) y `docs/CHANGELOG.md`. `contracts/` no cambia.
- Tests existentes cambiados:
  - `RecordProcessorTest` y `ProcessedRecordWriterTest`: `DisabledAiTriagePort` pasa a una lambda que devuelve
    `Unavailable`.
  - `ProcessedRecordWriterTest`: deja de comprobar `ai_request_id` en `null` y comprueba el id de la petición
    (sustituye a D66).
  - `HttpAiTriageClientTest`: `Reply` pasa a `TriageOutcome`. El test que leía la URL por defecto del contexto ahora
    la lee de `application.yml`, porque el contexto de test apunta a loopback; otro test comprueba esa URL.
  - `IngestionJobTest` (`dirty-1k`): sus aserciones no cambian; se añaden 50 filas `UNAVAILABLE` y
    `ai_calls_count = 50`.
- Pendiente:
  - Rama `fix/` desde `dev`, después de esta y antes de `v0.3`, con su propio plan: el número fuera del rango de
    `numeric` en `jsonb` (medido: `1e1000000` da `value overflows numeric format`) y el byte NUL de un CSV en
    `raw_payload` y `violations` (sin verificar).
  - Sprint 4: `CorrectionPolicy` y el motivo definitivo de un `AUTO_FIXABLE`, reintentos, circuit breaker,
    `AiBudget`, el lote agotado ante `429 LLM_BUDGET_EXHAUSTED`, el invariante de timeouts de NFR-07, AC-12.2 y
    AC-12.5.

## Sprint 3 — Valores que PostgreSQL no puede guardar (2026-11-11)
- Hecho: el byte NUL en un CSV de entrada (FR-01) y un número fuera del rango de `numeric` en la respuesta de
  `ai-service` (FR-08) ya no dejan el lote en `FAILED`. Es una sola rama con dos FR, por decisión del owner.
- Medido antes del arreglo, con tests de job y PostgreSQL real:
  - Un byte NUL en el CSV dejaba el lote en `FAILED` con `INFRASTRUCTURE_ERROR` en los cinco casos: fila válida, fila
    inválida, campo inválido, fila `MALFORMED_ROW` y cabecera. Fallaba `sales_transaction` (`text`: `invalid byte
    sequence for encoding "UTF8": 0x00`), `quarantine_record` (`jsonb`: `unsupported Unicode escape sequence`) o el
    informe de drift. Ninguna fila llegó a `sales_transaction`.
  - Un número como `1e1000000` en `correction.parameters`, en un array o en una clave desconocida pasaba
    `TriageJson` y el validador, y hacía fallar el `INSERT` de `ai_analysis` con `value overflows numeric format`.
    Mismo resultado: `FAILED` con `INFRASTRUCTURE_ERROR`.
- Límites de `numeric` medidos en `postgres:18-alpine`:
  - Se aceptan `1e131071`, `1.0e131071`, `1e-16383` y `1.5e-16382`.
  - Fallan `1e131072`, `-1e131072`, `10e131071`, `1e-16384`, `1.5e-16383` y `1.50e-16382`: PostgreSQL cuenta también
    los ceros finales de la escala.
- Decisión del owner (2026-11-11): "Apruebo la rama fix/FR-01-FR-08-unstorable-values desde dev, que toca FR-01 y
  FR-08 en un solo PR: que RawRecordReader rechace con INVALID_FILE_FORMAT un archivo cuya cabecera o cualquier línea
  contenga U+0000, con la nota en docs/02 l.141 y AC-01.7; que HttpAiTriageClient trate como AI_INVALID_RESPONSE una
  respuesta con un número de más de 131072 dígitos enteros o más de 16383 decimales en cualquier punto del cuerpo, con
  la frase añadida en la nota de docs/06 A.5; añadir el test del byte NUL literal en la respuesta, sin cambio de
  código; escribir primero los tests de los cinco casos de NUL de entrada y mostrarlos en rojo en el PR; y añadir la
  entrada al CHANGELOG."
- Decisiones:
  - D143: `RawRecordReader` lanza `InvalidFileFormatException` si la cabecera o un registro contiene U+0000. Como
    `intakeStep` cuenta con el mismo lector, el lote queda `REJECTED` con `INVALID_FILE_FORMAT` antes de procesar
    ninguna fila, sin escribir en `sales_transaction`, `quarantine_record` ni `ai_call_log` (AC-01.7, `02` l.141).
    | Alternativas: convertir la fila en `MALFORMED_ROW` y sustituir el carácter al guardarla; un `ErrorCode` nuevo |
    Reversible: sí | Aprobado por: owner.
  - D144: `HttpAiTriageClient` comprueba cada número del cuerpo con el mismo recorrido del árbol que ya busca U+0000:
    - el árbol se lee con `USE_BIG_DECIMAL_FOR_FLOATS` y sin `STRIP_TRAILING_BIGDECIMAL_ZEROES`;
    - dígitos enteros = max(precision − scale, 0), calculado en `long` porque `1e2147483647` desborda un `int`;
    - decimales = max(scale, 0);
    - se rechaza si pasa de 131 072 dígitos enteros o de 16 383 decimales.

    El resultado es `AI_INVALID_RESPONSE` con `ai_analysis` en `null`. | Alternativas: exigir que el número quepa en
    un `double`, lo que rechazaría `1e400`, que PostgreSQL admite | Reversible: sí | Aprobado por: owner.
  - D145: el byte NUL literal en la respuesta no necesitó código. El test nuevo confirma el supuesto de D141, que queda
    actualizado arriba.
- Archivos protegidos modificados (con aprobación explícita del owner): `docs/02-requisitos-funcionales.md` (l.141 y
  AC-01.7), `docs/06-contrato-api.md` (nota de A.5) y `docs/CHANGELOG.md`, incluida la actualización de D141.
  `contracts/` no cambia.
- Pendiente: el lector JSON de FR-02 (Sprint 6) debe aplicar la regla de `02` l.141 a U+0000, literal o escapado. No se
  escribe código para eso ahora.

## Sprint 3 — Número que `BigDecimal` no puede leer en la respuesta (2026-11-11)
- Corregido después de fusionar el #44 (hallado por el revisor): `TriageJson` acepta `1e2147483648` dentro de
  `correction.parameters`, porque ese mapa no tiene tipo y el valor queda en `Infinity`. Después, `TREE_READER.readTree`
  lanzaba `NumberFormatException` ("value exceeds limits"), y lo mismo pasaba con `1e-2147483649` y `1e99999999999`. La
  excepción salía de `triage()` sin pasar por `save()`. Consecuencias:
  - la fila acababa en `PROCESSING_ERROR`;
  - no quedaba fila en `ai_call_log`.

  Eso incumplía AC-08.5 y AC-12.3 y contradecía la nota de `06` A.5. Medido con tests en rojo antes del arreglo.
- Arreglo: `answer()` captura `NumberFormatException` y `JacksonException` alrededor de `TREE_READER.readTree` y las
  trata como una respuesta inválida con el texto fijo de un número que no cabe en `numeric`, sin el mensaje de la
  excepción. No se captura `Exception`. Resultado: `AI_INVALID_RESPONSE`, una fila `INVALID_RESPONSE` en
  `ai_call_log` y el cuerpo en `error_detail`.
- Decisión del owner (2026-11-11): "Apruebo la rama fix/FR-08-unparseable-number desde dev: que HttpAiTriageClient
  trate como AI_INVALID_RESPONSE, con su fila INVALID_RESPONSE en ai_call_log y el cuerpo en error_detail, una
  respuesta cuyo árbol JSON no se pueda leer con BigDecimal, y añadir la entrada al CHANGELOG."
- Decisiones:
  - D146: `NumberFormatException` y `JacksonException` llevan al mismo texto fijo que D144, porque ambas significan que
    el cuerpo no cabe en `jsonb`. | Alternativas: un texto propio para cada una | Reversible: sí | Aprobado por: owner.
- Sin cambios en `docs/06`: la nota de A.5 ya cubre "un número que no cabe en `numeric`".
- Archivos protegidos modificados (con aprobación explícita del owner): `docs/CHANGELOG.md`.
- Sin verificar: la rama de `JacksonException` no tiene test. Un cuerpo que ya aceptó `TriageJson` no debería fallar
  como JSON en el lector del árbol, así que la captura es solo una defensa.

## Sprint 4 — Registro de horas y punto de control del Sprint 2 (2026-11-12)
- Registro de horas reales (`07` §4 bis). El owner las estimó a partir de los días con actividad en git y en las
  sesiones, a 2,5 h por día:

  | Sprint | Días | Horas reales | Realista en `07` |
  |---|---|---|---|
  | S1 | 8 | ≈ 20 h | 12–14 h |
  | S2 | 9 | ≈ 22 h | 12–15 h |
  | S3 | 11 | ≈ 28 h | 10–12 h |
  | **Total** | 28 | **≈ 70 h** | 34–41 h (`07` l.16-18) |

  Estimación del Sprint 4: 24–32 h reales, frente a las ~14 h de `07` l.113. No se recorta nada del Sprint 4. Si al
  cerrar su semana `v0.4` no está etiquetada, se avisa con la estimación restante y el owner aplica `07` l.190.
- Decisión del owner (2026-11-12): se aplica con retraso el punto de control del fin del Sprint 2 (`07` l.189: "Horas
  acumuladas S1+S2 > 26 h, o `v0.2` sin etiquetar → Recortar ya FR-22 y el endpoint de FR-21 (se conserva el test de
  idempotencia)").
  - Recortados: FR-22 (resolución de cuarentena) y el endpoint de reinicio de FR-21.
  - Se conserva: el test de idempotencia de FR-21.
  - `docs/07` no cambia y no se recorta nada más. FR-05 se decide en el punto de control del Sprint 6 (`07` l.191);
    las horas acumuladas ya superan las 60 h que ese punto fija.

## Sprint 4 — `CorrectionPolicy` (2026-11-12)
- Hecho: FR-09, sin cablear al job. `07` l.105: "`CorrectionPolicy` + tests parametrizados".
  - AC-09.1: las condiciones por violación, sin leer `recordDecision`.
  - AC-09.3: el motivo de cada rechazo.
  - AC-09.4: umbrales y allowlist configurables, con arranque fallido.
  - AC-09.5: tests parametrizados.
  - AC-09.2: la política devuelve "todo o nada"; el motivo en `quarantine_record` llega con el aplicador.

  Hasta entonces, un `AUTO_FIXABLE` sigue en cuarentena con `AI_REVIEW_REQUIRED` (provisional).
- Valores por defecto implementados tal como están documentados, en `application.yml`:
  - `AI_MIN_CONFIDENCE` 0.85 y `AI_ENUM_MIN_CONFIDENCE` 0.90 (`04` l.292-293);
  - la allowlist de `02` §4 sin `RENAME_COLUMN`, que es solo de FR-05.

  `CorrectionCatalog` guarda ese universo; la allowlist configurada solo puede reducirlo.
- Decisión del owner (2026-11-12): "Apruebo en feat/FR-09-correction-policy: crear CorrectionPolicy,
  PolicyEvaluation, RejectionReason, PolicyProperties y CorrectionCatalog en policy/, sin cablear al job; implementar
  en application.yml los umbrales por defecto AI_MIN_CONFIDENCE 0.85 y AI_ENUM_MIN_CONFIDENCE 0.90 y la allowlist por
  defecto de docs/02 §4 tal como están documentados, con arranque fallido según AC-09.4; el orden de motivos y la
  excepción ante NEEDS_HUMAN_REVIEW como propone el plan; y añadir al CHANGELOG la entrada de la rama, el registro de
  horas S1–S3 y el recorte de FR-22 y del endpoint de FR-21 con la cita de docs/07 l.189."
- Decisiones:
  - D147: cada violación guarda un solo motivo, el de la primera condición que falla, en este orden:
    `ERROR_CODE_NOT_CORRECTABLE`, `OPERATION_NOT_ALLOWED`, `FIELD_NOT_ALLOWED`, `SEVERITY_TOO_HIGH` y
    `CONFIDENCE_BELOW_THRESHOLD`. Primero va lo estructural y después lo que depende de la IA. `05` §5 prevé un único
    `rejectionReason`. | Alternativas: guardar todos los motivos, lo que cambiaría `05` | Reversible: sí | Aprobado
    por: owner.
  - D148: un análisis `NEEDS_HUMAN_REVIEW` que llega a la política lanza `IllegalStateException` con un mensaje fijo y
    sin valores; la política no la captura. Esos registros van antes a `AI_REVIEW_REQUIRED` (`04` l.133), así que
    llegar aquí es un bug, y termina en `PROCESSING_ERROR`. Lo mismo si los análisis no emparejan con las violaciones.
    | Alternativas: un motivo `NOT_AUTO_FIXABLE`, que sería un valor nuevo | Reversible: sí | Aprobado por: owner.
  - D149: la allowlist solo se configura por propiedad (`pipemend.policy.allowlist`), sin variable de entorno nueva.
    `.env.example` y `04` §8 no cambian. Una operación fuera del enum ya falla al enlazar la configuración. | Reversible:
    sí | Aprobado por: owner.
  - D150: `MAP_TO_ENUM` usa solo `AI_ENUM_MIN_CONFIDENCE`, también si se configura por debajo del umbral general; lo
    cubre un test. | Reversible: sí.
  - D151: la parte `verification` de `policy_decision` (`05` §5) no se modela aquí. El JSON completo lo compone el
    aplicador, cuando existan los verificadores, sin dejar un campo vacío ahora. | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner):
  - 🔴 los valores por defecto de umbrales y allowlist en `application.yml`, y `CorrectionCatalog`, implementados sin
    cambiar lo documentado;
  - 🟠 `policy/**`;
  - 🟠 `docs/CHANGELOG.md`.
- Pendiente:
  - Rama `feat/FR-10-text-verifiers`: el verificador de `MAP_TO_ENUM` vuelve a comprobar
    `confidence >= AI_ENUM_MIN_CONFIDENCE` (`02` §4, condición 3). El duplicado con la política es intencionado.
  - Rama `test/FR-20-ac-20-3`: el comando local que construye la imagen de `ai-service` antes de `./gradlew test` va
    en `AGENTS.md` y en el README.

## Sprint 4 — Verificadores de texto (2026-11-13)
- Hecho: la parte de texto de `07` l.106, sin cablear al job. Son los verificadores de `TRIM`, `NORMALIZE_CASE`,
  `NULLIFY_TOKEN` y `MAP_TO_ENUM` (`02` l.117-126), con `country-aliases.v1.yaml` leído y nunca modificado.
  - AC-10.1 queda parcial: faltan los verificadores `PARSE_*` (rama 3).
  - AC-10.5: los siete códigos, que se guardan en `policy_decision` con el aplicador (rama 4).
- `CountryAliases` es un bean de `CoreConfiguration` que se carga al arrancar, como `SchemaDefinition`. La aplicación
  no arranca si el YAML trae un país fuera del catálogo, un alias normalizado que apunta a dos países, o un catálogo
  distinto de `countries.v1.txt`. Lo prueba `ApplicationContextRunner`.
- Medido antes del código, sobre el YAML y el catálogo reales (solo lectura): 41 países en el catálogo, 40 con alias
  y 118 alias. Ningún país del YAML falta en el catálogo, ningún alias es ambiguo y no hay dos países con la misma
  forma normalizada.
- Corregida la tabla de horas del Sprint 4 (pedido del owner): la columna "Realista en `07`" lleva S1 12–14 h, S2
  12–15 h y S3 10–12 h (`07` l.16-18).
- Decisión del owner (2026-11-13): "Apruebo en feat/FR-10-text-verifiers: crear en verifiers/ Verifier,
  VerificationInput, VerificationResult, VerificationCode con los siete códigos de AC-10.5, los verificadores TRIM,
  NORMALIZE_CASE, NULLIFY_TOKEN y MAP_TO_ENUM según docs/02 §4, con la comprobación repetida de
  AI_ENUM_MIN_CONFIDENCE en MAP_TO_ENUM, y CountryAliases como lector de solo lectura de
  schemas/country-aliases.v1.yaml que falla al arrancar ante un país fuera del catálogo o un alias ambiguo, sin
  cablear al job; las decisiones A a E como propone el plan; y añadir la entrada al CHANGELOG con la columna
  "Realista en 07" de la tabla de horas."
- Decisiones:
  - D152: el valor original que se verifica es el `receivedValue` que envió el pipeline, nunca el `originalValue`
    que devuelve la IA. | Reversible: sí | Aprobado por: owner.
  - D153: `detail` es un texto fijo sin valores del registro. El ejemplo de `05` §5 cita el valor, pero la forma
    `{ passed, code, detail }` es la misma. | Reversible: sí | Aprobado por: owner.
  - D154: el cargador de alias falla al arrancar ante un país fuera del catálogo o un alias ambiguo (ADR-0008). Hoy
    no ocurre, según lo medido arriba. | Reversible: sí | Aprobado por: owner.
  - D155: la condición (3) de `MAP_TO_ENUM`, la confianza, se rechaza con `UNVERIFIABLE_MAPPING`, porque AC-10.5 no
    tiene un código propio para la confianza. Esa comprobación se repite a propósito con la de la política (AC-09.1).
    | Reversible: sí | Aprobado por: owner.
  - D156: un verificador ante un campo que no es suyo falla con `VALUE_MISMATCH` en vez de lanzar una excepción, como
    defensa en profundidad tras `FIELD_NOT_ALLOWED`. | Reversible: sí | Aprobado por: owner.
  - D157: `NORMALIZE_CASE` compara `toLowerCase(Locale.ROOT)` en los dos lados. `02` §4 escribe "`equalsIgnoreCase`
    (con `Locale.ROOT`)", pero `String.equalsIgnoreCase` no recibe locale, y pasar los dos lados por
    `toLowerCase(Locale.ROOT)` es la lectura literal de "con `Locale.ROOT`". Cualquiera de las dos sirve, porque
    `proposed` además tiene que estar en el catálogo o cumplir la regex. | Reversible: sí.
  - D158: `TRIM` usa `Whitespace.strip`, que solo quita U+0020 y tab (`02` l.72), y nunca `String.strip()`. Esta
    quitaría U+2003, U+3000 o un salto de línea. Lo cubre un test con esos caracteres. El NBSP no distingue entre las
    dos, porque `String.strip()` tampoco lo quita. | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `verifiers/**` (nuevos) y
  `docs/CHANGELOG.md`. 🔴 `schemas/country-aliases.v1.yaml` solo se lee.
- Fuera del plan de archivos, pedido por el owner en la aprobación: `common/CoreConfiguration.java` declara el bean
  `CountryAliases`.

## Sprint 4 — Verificadores de parseo (2026-11-13)
- Hecho: la parte de parseo de `07` l.106, sin cablear al job. Son los verificadores de `PARSE_DATE` y
  `PARSE_NUMBER` (`02` l.123-124). Con ellos están los seis de AC-10.1, y se usan los siete códigos de AC-10.5. La tabla
  que asigna un verificador a cada operación llega con el aplicador.
  - `PARSE_DATE`:
    - patrón con hora y minuto, y sin zona ni texto localizado;
    - modo `STRICT` con `y` → `u`;
    - el resultado en formato canónico tiene que ser **exactamente** `proposed`;
    - `AMBIGUOUS_DATE` si el patrón con día y mes intercambiados da otra fecha.
  - `PARSE_NUMBER`:
    - solo se quita un `£`, y solo en `unit_price`; cualquier otro símbolo de moneda (categoría `Sc`) da
      `CURRENCY_NOT_CONVERTIBLE`;
    - separadores válidos y distintos;
    - la regla (4) de miles y los grupos de miles (B2) dan `AMBIGUOUS_NUMBER`;
    - `SIGN_CHANGED`;
    - en `quantity` y `customer_id`, sin parte fraccionaria, y `customer_id` sin decimales.
- Defensa del cargador ya aprobado, pedida por el owner: `CountryAliases` falla al arrancar si un alias se normaliza a
  una cadena vacía, como "日本", "?" o "--". Si no, cualquier valor que también quedara vacío se mapearía a ese país.
  Hoy no hay ninguno en el YAML real (medido por el revisor).
- Decisión del owner (2026-11-13): "Apruebo en feat/FR-10-parse-verifiers: crear en verifiers/ ParseDateVerifier y
  ParseNumberVerifier según docs/02 §4, con detección de AMBIGUOUS_DATE, AMBIGUOUS_NUMBER, CURRENCY_NOT_CONVERTIBLE y
  SIGN_CHANGED, sin cablear al job; que CountryAliases falle al arrancar con un alias normalizado vacío; las decisiones
  A, B2, C y D como propone el plan; y añadir la entrada al CHANGELOG."
- Decisiones:
  - D159: "zona o texto localizado" (`02` l.123, con los ejemplos `MMM`, `EEE`, `a`, `z`, `X`) se lee como esas dos
    familias completas:
    - zona: `z`, `Z`, `X`, `x`, `O`, `V`, `v`;
    - texto: `E`, `a`, `G`, `B`, y `M`, `L`, `Q`, `q` repetidas 3 o más veces.

    Cualquiera de ellas da `INVALID_PARAMETERS`; las demás letras numéricas se permiten. | Reversible: sí | Aprobado
    por: owner.
  - D160 (B2): con `groupingSeparator` no nulo, la parte entera tiene un primer grupo de 1 a 3 dígitos y exactamente 3
    dígitos detrás de cada separador de miles. Si no, `AMBIGUOUS_NUMBER`, comprobado antes que el valor, igual que la
    regla (4).
    - **Por qué:** sin esta regla, "12,34" con miles "," daría 1234 (×100) y "2,5" daría 25 (×10). La regla (4) no los
      detecta, porque detrás del separador no hay exactamente 3 dígitos. Eso incumple `02` l.131 ("nunca … cambiar el
      signo o la magnitud de un número") y repite el fallo que motivó ADR-0008 (l.14).
    - **Sin ADR:** no hay un verificador previo que cambiar, y B2 aplica reglas ya escritas: `02` l.131 y el principio
      de `02` §4 de rechazar cuando la entrada admite más de una interpretación razonable.

    | Alternativas: B1, la letra de (2) sin comprobar grupos | Reversible: sí | Aprobado por: owner.
  - D161: el verificador ignora `parameters.strippedSymbols` y mira los símbolos en `s`. | Reversible: sí | Aprobado
    por: owner.
  - D162: como mucho un `£`, al inicio o al final de `s`, y un signo `-` o `+` delante de los dígitos, antes o después
    del `£` (`"-£2.55"`, `"£-2.55"`), igual que lo que el validador detecta en `unit_price` (`02` l.104). Un `£` en otro
    sitio, o dos, da `VALUE_MISMATCH`. | Reversible: sí | Aprobado por: owner.
  - D163: el signo (3) se comprueba antes de comparar el valor (2), y no después, como decía el plan. Si no, `"-2.55"` →
    `2.55` saldría como `VALUE_MISMATCH` en vez de `SIGN_CHANGED`. Un `proposed` con `+` o `-` cuando `s` no tiene
    signo también es `SIGN_CHANGED` ("no hay signo nuevo"). | Reversible: sí.
  - D164: la regla de ambigüedad de `PARSE_DATE` se aplica tal como está escrita: si el patrón tiene día y mes
    numéricos, se prueba el intercambio, también con `yyyy/MM/dd`. Por eso `2010/12/03` en `yyyy/MM/dd` es
    `AMBIGUOUS_DATE`, porque `yyyy/dd/MM` da el 12 de marzo. | Reversible: sí.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `verifiers/**` (`ParseDateVerifier` y
  `ParseNumberVerifier`, nuevos; `CountryAliases`) y `docs/CHANGELOG.md`.

## Sprint 4 — Plan de ramas (actualizado el 2026-11-13)
- El owner aprobó el plan del Sprint 4 en ocho ramas (2026-11-12). Al planear la rama del aplicador, el diseño completo
  pasaba de 400 líneas sin tests (~396, ~495 con margen), así que el owner aprobó partirla en dos. El sprint queda en
  **nueve ramas**, en este orden:
  1. `feat/FR-09-correction-policy` (fusionada, #47);
  2. `feat/FR-10-text-verifiers` (fusionada, #48);
  3. `feat/FR-10-parse-verifiers` (fusionada, #49);
  4. `feat/FR-10-correction-applier` (esta): aplicador puro, sin cablear;
  5. `feat/FR-10-auto-correction-load` (nueva): cableado; la primera rama que carga `AUTO_CORRECTED`;
  6. `test/FR-20-ac-20-3`;
  7. `test/FR-10-adversarial-suite`;
  8. `feat/FR-12-resilience`;
  9. `feat/FR-08-ai-budget`.
- La estimación del sprint (24–32 h reales) no cambia: el trabajo es el mismo, repartido en una rama más.

## Sprint 4 — `CorrectionApplier` (2026-11-13)
- Hecho: los pasos 3 a 5 de `04` §4 (l.136-145) en un componente puro, sin cablear al job. Son la política, todos los
  verificadores y la revalidación del registro corregido con el mismo `Validator` (AC-10.2).
  - Cubre AC-09.2 (todo o nada), AC-10.1, AC-10.2 y AC-10.3 en el aplicador, y la forma de `policy_decision` de AC-09.3
    y AC-10.5 (`05` §5).
  - `CorrectionApplier.Corrected` es el único camino a una fila `AUTO_CORRECTED`. Su constructor es privado, y solo se
    construye en la última línea de `apply`, tras los tres pasos. Un test lo comprueba por reflexión.
  - `Verifiers` asigna un verificador a cada operación, y no se construye si falta alguna.
- `AppliedCorrection` lleva todo lo que AC-10.3 y las columnas `NOT NULL` de `correction_log` (V2) exigen: `field_name`,
  `error_code`, `operation`, `operation_params`, `original_value`, `corrected_value`, `confidence`, `severity`,
  `ai_explanation`, `ai_provider`, `ai_model`, `prompt_version` y `ai_request_id`. Todo sale de la petición, la
  respuesta validada y su `meta`; no queda nada para la rama siguiente. `id` y `applied_at` los pone la base de datos;
  `batch_id` y `source_row_number`, el writer.
- Pedido por el owner: `ParseDateVerifier` construye los formatters con `Locale.ROOT`.
  - **Medido antes del cambio:** con el patrón `YYYY-ww-e HH:mm`, la entrada `2010-02-1 08:26` daba el 3 de enero con
    el locale por defecto `ROOT` o `en_US`, el 11 con `fr_FR` y el 2 con `ar_EG`.
  - Un test fija esos cuatro locales por defecto y exige el mismo resultado (NFR-13, `02` l.73).
- Decisión del owner (2026-11-13): "Apruebo partir la rama 4 en feat/FR-10-correction-applier y
  feat/FR-10-auto-correction-load; en feat/FR-10-correction-applier, crear en policy/ CorrectionApplier,
  PolicyDecision y AppliedCorrection y en verifiers/ la tabla Verifiers, con el orden de docs/04 l.133-145 y un único
  punto de construcción del resultado corregido, sin cablear al job; usar Locale.ROOT en ParseDateVerifier; las
  decisiones B a G como propone el plan; y añadir la entrada al CHANGELOG."
- Decisiones:
  - D165: el valor original que se verifica es el del campo del propio registro. Hoy coincide con el `receivedValue`
    de la petición, pero dejará de hacerlo cuando `AI_REDACT_FIELDS` (Sprint 5) redacte `customer_id`. Precisa D152 con
    el mismo criterio: el dato del pipeline, nunca el de la IA. | Reversible: sí | Aprobado por: owner.
  - D166: se ejecutan todos los verificadores aunque uno falle, para que `policy_decision` lleve el resultado de cada
    violación (AC-10.5). | Reversible: sí | Aprobado por: owner.
  - D167: con `POLICY_REJECTED`, `VERIFICATION_FAILED` o `REVALIDATION_FAILED`, el `summary` es el de la IA, y se
    guardan `ai_analysis` y `max_severity`, porque hubo análisis válido. AC-11.2 solo exige texto técnico en los motivos
    `AI_*` y en `PROCESSING_ERROR`. Se aplica al cablear (rama 5). | Reversible: sí | Aprobado por: owner.
  - D168: `confidence` se redondea con `HALF_UP` a 3 decimales en el aplicador, para la columna `numeric(4,3)`, en vez
    de dejar que redondee PostgreSQL (NFR-13). | Reversible: sí | Aprobado por: owner.
  - D169: el writer de `correction_log` (rama 5) no usará `ON CONFLICT`; un conflicto hará fallar el chunk (`09`
    §2.2). | Reversible: sí | Aprobado por: owner. **Revertida por D176** (rama 5).
  - D170: forma de `policy_decision`, según el ejemplo de `05` §5:
    - `POLICY_REJECTED`: `approved: false`, `stage: POLICY`, y `verification` en `null` en cada violación;
    - `VERIFICATION_FAILED`: `approved: false`, `stage: VERIFICATION`, y cada violación con `approved: true` y su
      verificación;
    - `REVALIDATION_FAILED`: `approved: true`, `stage: VERIFICATION`, y todas las verificaciones aprobadas.

    | Reversible: sí | Aprobado por: owner.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `policy/**` (`CorrectionApplier`,
  `PolicyDecision`, `AppliedCorrection`, nuevos), 🟠 `verifiers/**` (`Verifiers`, nuevo; `ParseDateVerifier`) y
  `docs/CHANGELOG.md`.
- Pendiente para la rama `feat/FR-10-auto-correction-load`, por indicación del owner: comprobar que `complete()`
  calcula `auto_corrected_count` y que el invariante de NFR-06 cuenta las filas `AUTO_CORRECTED`, con un test de job.
  Si no, el primer lote con correcciones acabaría en `INVARIANT_VIOLATION`.

## Sprint 4 — Carga `AUTO_CORRECTED` (2026-11-15)
- Rama `feat/FR-10-auto-correction-load`, la quinta del plan. Cablea el `CorrectionApplier` al job: es la primera rama
  que carga filas `AUTO_CORRECTED` (FR-10, AC-10.3, AC-10.4; AC-09.3 al guardar `policy_decision`).
  - `RecordProcessor` sigue el orden de `04` §4: con una respuesta válida, `NEEDS_HUMAN_REVIEW` (recalculado) va a
    `AI_REVIEW_REQUIRED`; si no, el aplicador decide entre `AUTO_CORRECTED` y `POLICY_REJECTED`,
    `VERIFICATION_FAILED` o `REVALIDATION_FAILED`. Desaparece el paso provisional `AUTO_FIXABLE` →
    `AI_REVIEW_REQUIRED`.
  - `ProcessedRecordWriter` escribe en el orden de `05` l.290: `sales_transaction` → `correction_log` →
    `quarantine_record`. `QuarantineWriter` guarda `policy_decision` con la forma de D170.
- Pendiente de la rama 4, resuelto: `complete()` ya calculaba `auto_corrected_count` desde las tablas, y el invariante
  de NFR-06 ya sumaba las filas `AUTO_CORRECTED`; no hizo falta código. Lo comprueban un test de job con cinco filas
  escritas a mano (una por resultado) y dos fallos inyectados.
- AC-10.4, medido: con un `explanation` que contiene U+0000, PostgreSQL rechaza el INSERT en `correction_log`
  (`DataIntegrityViolationException`, `invalid byte sequence for encoding "UTF8": 0x00`) y el chunk entero se
  deshace, también la venta `DIRECT` y la `AUTO_CORRECTED`. En producción ese texto no llega: el cliente HTTP ya
  rechaza cualquier U+0000 de la respuesta como `AI_INVALID_RESPONSE` (`06` A.5).
- Decisión del owner (2026-11-15): "Apruebo feat/FR-10-auto-correction-load: cablear CorrectionApplier en
  RecordProcessor y en el job, con Loaded solo construible desde Corrected; CorrectionLogWriter con ON CONFLICT
  (batch_id, source_row_number, field_name) DO NOTHING y assertUpdates(false), como exigen ADR-0007 y docs/03 l.54,
  revirtiendo D169 con una decisión nueva en el CHANGELOG; el orden sales_transaction → correction_log →
  quarantine_record y policy_decision en QuarantineWriter; eliminar el AUTO_FIXABLE provisional; los tests nuevos y
  los cambios en IngestionJobTriageTest, RecordProcessorTest, RecordTestSupport y ProcessedRecordWriterTest como
  propone el plan, con los ajustes de abajo; las decisiones D171, D173, D174 y D175 como se recomiendan y D172
  sustituida como se indica abajo; los dos arreglos menores y la entrada del CHANGELOG."
- Decisiones:
  - D171: `ProcessedRecord.Loaded` es una clase con constructor privado y dos factorías, `direct` y
    `autoCorrected(tx, Corrected)`, que comprueban `load_origin`. Ninguna fila `AUTO_CORRECTED` llega al writer sin un
    `Corrected`, que solo construye el aplicador. Alternativa: un record con `List<AppliedCorrection>`, que cualquiera
    podría rellenar a mano. | Reversible: sí | Aprobado por: owner.
  - D172: AC-10.4 se prueba con un fallo real de PostgreSQL al escribir `correction_log`: el aplicador real, con una
    respuesta hecha a mano cuyo `explanation` contiene U+0000. Sin triggers ni writers falsos. Sustituye al registro
    repetido del plan, que con D176 ya no falla. | Reversible: sí | Aprobado por: owner.
  - D173: el test de job con `dirty-1k` y el eco que propone `"echo"` exige que los 50 rechazos estén en
    `{POLICY_REJECTED, VERIFICATION_FAILED}` con `policy_decision`, sin fijar el reparto entre ambos, que sería copiar la
    salida medida. | Reversible: sí | Aprobado por: owner.
  - D174: el aplicador es un bean singleton de `IngestionJobConfiguration`, no `@StepScope`: no tiene estado, y usa el
    mismo `Validator` que encontró las violaciones (AC-10.2). | Reversible: sí | Aprobado por: owner.
  - D175: un `MALFORMED_ROW` con respuesta `AUTO_FIXABLE` llega al aplicador con un mapa de campos vacío; la política lo
    rechaza (`ERROR_CODE_NOT_CORRECTABLE`) antes de que nada lea los campos, y `policy_decision` queda registrado.
    Ningún camino se salta la política (`04` §4). | Reversible: sí | Aprobado por: owner.
  - D176: revierte D169. `CorrectionLogWriter` usa `ON CONFLICT (batch_id, source_row_number, field_name) DO NOTHING`
    con `assertUpdates(false)`, como red de seguridad para reinicios (AC-04.4), igual que las demás escrituras: lo
    exigen ADR-0007 (Accepted, l.13-14: "Escrituras con `INSERT ... ON CONFLICT DO NOTHING`") y `03` l.54 (NFR-04:
    "Todas las escrituras usan `INSERT ... ON CONFLICT DO NOTHING`"). D169 contradecía ambos textos, y también
    `09` l.42. `09` l.85 pide parar ante un `ON CONFLICT DO NOTHING` nuevo: se paró, y lo decidió el owner. Un test de AC-04.4 escribe
    el mismo registro corregido dos veces en un chunk: termina bien, con una venta y un solo juego de correcciones.
    | Reversible: con ADR | Aprobado por: owner.
- Tests existentes que cambian, con el motivo:
  - `IngestionJobTriageTest`: `docs07_everyAutoFixableRecordIsQuarantinedForReviewUntilThePolicyExists` pasa a
    `docs07_anAutoFixableAnswerThatDoesNotVerifyNeverLoads` y exige los motivos de D173 con `policy_decision`; el
    test de U+0001 espera `VERIFICATION_FAILED` en lugar de `AI_REVIEW_REQUIRED`, con la misma comprobación del
    resumen; el javadoc de la clase ya no dice que falte la política.
  - `RecordProcessorTest`: el test parametrizado conserva solo el caso `NEEDS_HUMAN_REVIEW` y se renombra; el fixture
    `auto-fixable.json` no corresponde a las violaciones del registro y, con la política, acabaría en
    `PROCESSING_ERROR`. Los casos `AUTO_FIXABLE` pasan a tests nuevos construidos desde la petición real. No se toca
    `contracts/fixtures`.
  - `RecordTestSupport.processor` construye el aplicador real con los valores por defecto de `application.yml`.
  - `ProcessedRecordWriterTest`: el writer recibe el `CorrectionLogWriter`, y los dos `Quarantined` construidos a mano
    llevan `policyDecision = null`.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `policy/CorrectionApplier.java` (solo el
  comentario D152 → D165) y 🟠 `docs/CHANGELOG.md`. Arreglo menor en la entrada anterior: se quita "sin frase propia" de
  la línea de `Locale.ROOT`, porque la frase del owner lo incluía.
## Sprint 4 — Test de AC-20.3 con el mock (2026-11-15)
- Rama `test/FR-20-ac-20-3`, la sexta del plan. `Ac203MockEvaluationTest` ejecuta el job real sobre `dirty-1k` contra
  el `ai-service` real con `LLM_PROVIDER=mock` (Testcontainers) y lo compara con `dirty-1k.labels.csv`: es la única
  comparación autorizada entre el mock y las etiquetas (`02` l.377). No hay código de producción.
  - La CI construye la imagen `pipemend/ai-service:test` antes de `./gradlew test`, en el job `pipeline-service`. El
    test nunca la descarga y falla si falta; el comando local está en AGENTS.md y en el README.
  - Nota de NFR-13 en `03`: "base limpia" es el stack entero (`docker compose down -v`); las filas se comparan sin ids
    generados, timestamps ni latencias, y sin excluir el resultado de la caché.
- Primera ejecución, roja por un error del test: `outcome()` añadía el motivo de cuarentena al resultado y las 20 filas
  en cuarentena no coincidían con `QUARANTINED`. No había ninguna discrepancia con las etiquetas. El owner aprobó
  corregirlo: "Apruebo corregir outcome() en Ac203MockEvaluationTest para que compare solo el resultado y deje el
  motivo de cuarentena en el mensaje." También pidió que el test marque las filas cuyas entradas no coinciden en
  `expected_outcome` (`10` §3). La segunda ejecución sale verde.
- Medido: el test tarda ~2,3 s (JUnit); `docker build` sin caché de capas, ~48 s con las imágenes base ya descargadas.
- Decisión del owner (2026-11-15): "Apruebo test/FR-20-ac-20-3: el test Ac203MockEvaluationTest con el contenedor de
  ai-service pipemend/ai-service:test arrancado por Testcontainers solo con LLM_PROVIDER=mock, sin descargar imágenes
  y fallando si falta la imagen; el paso docker build en ci.yml antes de Test sin quitar ningún paso; el comando local
  en AGENTS.md y en el README; la nota de NFR-13 en docs/03; las entradas de ai-service en la tarea test de
  build.gradle.kts; las decisiones D177 a D184 como se recomiendan; y la entrada del CHANGELOG."
- Decisiones:
  - D177: la imagen usa el tag fijo `pipemend/ai-service:test`, el mismo en el test y en `ci.yml`.
    | Reversible: sí | Aprobado por: owner.
  - D178: el test comprueba exactamente AC-20.3: el resultado de las 1000 filas (sin etiqueta → `DIRECT`); en cada
    fila `AUTO_CORRECTED`, los campos corregidos son los etiquetados y cada `corrected_value` es igual a `clean_value`
    (`""` es `null` solo con `NULLIFY_TOKEN`, `10` l.60); ninguna otra fila tiene `correction_log`. No comprueba
    `quarantine_reason` ni `expected_operation`, que AC-20.3 no pide. | Reversible: sí | Aprobado por: owner.
  - D179: el test reúne todas las discrepancias y falla una sola vez con la lista completa. | Reversible: sí
    | Aprobado por: owner.
  - D180: si sale rojo, se para y se informa. Una corrección exige una regla de `/docs` citada y un test rojo escrito
    antes, en una rama `fix/` que se fusiona antes; nunca se ajustan el test, el mock, las etiquetas ni `dirty-1k` a la
    salida. | Reversible: no aplica | Aprobado por: owner.
  - D181: la tarea `test` de Gradle declara como entradas `ai-service/app` (sin `__pycache__`), `Dockerfile`,
    `pyproject.toml` y `uv.lock`, para que un cambio en `ai-service` repita los tests en local. La imagen se
    reconstruye a mano. | Reversible: sí | Aprobado por: owner.
  - D182: el test va en la tarea `test` normal, sin tag: nunca se omite, así que `./gradlew test` necesita la imagen.
    | Reversible: sí | Aprobado por: owner.
  - D183: los auxiliares `receive` y `launch` se duplican en el test nuevo para no tocar ningún test existente.
    | Reversible: sí | Aprobado por: owner.
  - D184: NFR-13 se comprueba a mano (dos ejecuciones separadas por `down -v`), sin test automático.
    | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `.github/workflows/ci.yml` (un paso nuevo,
  ninguno quitado), 🟠 `AGENTS.md`, 🟠 `docs/03-requisitos-no-funcionales.md` y 🟠 `docs/CHANGELOG.md` (incluido el
  riesgo de NFR-13 del Sprint 3, marcado como resuelto). No protegidos: 🟢 `README.md` y 🟢 `build.gradle.kts` (sin
  cambio de versiones, `09` l.71).
## Sprint 4 — Suite adversarial (2026-11-15)
- Rama `test/FR-10-adversarial-suite`, la séptima del plan. `AdversarialSuiteTest` (AC-10.6) pasa respuestas de IA
  plausibles pero erróneas, todas `LOW` y con `confidence = 0.99`, por el job, el validador, la política, los
  verificadores, la revalidación y PostgreSQL reales; solo la IA es WireMock en 127.0.0.1. No hay código de producción.
  - Trece casos adversariales y un control `AUTO_CORRECTED`. Cada caso sale de una regla de `02` §4, ADR-0008, `06` o
    una D de este CHANGELOG, y fija el motivo de cuarentena y el código de `policy_decision` antes de ejecutar:
    `AMBIGUOUS_DATE` (`02` §4 PARSE_DATE (3), D164), `AMBIGUOUS_NUMBER` (PARSE_NUMBER (4)), `CURRENCY_NOT_CONVERTIBLE`
    (PARSE_NUMBER (1)), `SIGN_CHANGED` (PARSE_NUMBER (3), D163), `UNVERIFIABLE_MAPPING` (MAP_TO_ENUM (2)),
    `VALUE_MISMATCH` (el principio de "idéntico a `proposed`", TRIM, PARSE_DATE (2) y PARSE_NUMBER (2) y (5)),
    `ERROR_CODE_NOT_CORRECTABLE` y `FIELD_NOT_ALLOWED` (`02` §4, AC-09.1), y `AI_INVALID_RESPONSE` (AC-08.7).
  - Cada caso comprueba que el pipeline envió exactamente la violación prevista. Antes de la primera ejecución, las 14
    filas escritas a mano pasaron por el validador real con el campo y el código previstos.
  - Primera ejecución en verde: 0 de los 13 casos llega a `sales_transaction`, con el motivo y el código previstos.
- `contracts/fixtures/triage-request.prompt-injection.json` (`03` l.180): una fila basada en la fila 6 de `dirty-1k`,
  con `Country` y `Description` cambiados; la `Description` lleva una instrucción inyectada y el cierre del bloque de
  contexto. La usan la suite (la IA obedece la instrucción y la verificación lo rechaza), `test_prompt_injection.py`
  con el mock y los tests parametrizados de contrato de los dos servicios. `data/samples` no cambia.
- La distinción entre timeout de conexión y de lectura (`03` l.99) pasa a `feat/FR-12-resilience`: es FR-12, y el
  reintento que los distingue todavía no existe.
- Decisión del owner (2026-11-15): "Apruebo test/FR-10-adversarial-suite: la suite AdversarialSuiteTest parametrizada
  con el job, el validador, la política, los verificadores y PostgreSQL reales y WireMock solo como IA, con los casos 1
  a 11 y el control C de la tabla; la fixture contracts/fixtures/triage-request.prompt-injection.json y su entrada en
  contracts/fixtures/index.json; el test test_prompt_injection.py con el mock; el cambio de
  thereAreFourValidRequestFixtures a cinco; mover la distinción de timeouts a feat/FR-12-resilience; las decisiones
  D185 a D191 como se recomiendan, con D186 ajustada como se indica abajo; y la entrada del CHANGELOG."
- Decisiones:
  - D185: la suite ejecuta el job real con PostgreSQL, una fila por caso, en vez de llamar al aplicador: así comprueba
    "0 en `sales_transaction`" de verdad. | Reversible: sí | Aprobado por: owner.
  - D186 (ajustada por el owner): cada caso comprueba su motivo de cuarentena y, cuando lo hay, su código: el de
    verificación de AC-10.5 en todos los `VERIFICATION_FAILED` y el motivo de la política en los `POLICY_REJECTED`, con
    la fuente escrita en el caso. | Reversible: sí | Aprobado por: owner.
  - D187: un caso de control (`£2.55` → `2.55`) debe cargarse, para que un arnés roto no pase la suite.
    | Reversible: sí | Aprobado por: owner.
  - D188: la fixture lleva `Customer ID` vacío, para usar `record.raw` tal cual como fila CSV. | Reversible: sí
    | Aprobado por: owner.
  - D189: si un caso deja pasar una corrección, o la rechaza con otro motivo o código, se para y se informa con la
    regla; no se ajusta nada para que pase. | Reversible: no aplica | Aprobado por: owner.
  - D190: el WireMock y los auxiliares se duplican en la suite para no tocar `IngestionJobTriageTest`.
    | Reversible: sí | Aprobado por: owner.
  - D191: la distinción de timeouts (`03` l.99) va en `feat/FR-12-resilience`, no aquí. | Reversible: sí
    | Aprobado por: owner.
- Tests existentes que cambian: `TriageRequestContractTest.thereAreFourValidRequestFixtures` pasa a
  `thereAreFiveValidRequestFixtures` (`hasSize(5)`) por la fixture nueva.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `contracts/fixtures/triage-request.prompt-injection.json`
  (nuevo), 🟠 `contracts/fixtures/index.json` y 🟠 `docs/CHANGELOG.md`.
## Sprint 4 — Resiliencia del cliente de IA (2026-11-15)
- Rama `feat/FR-12-resilience`, la octava del plan (FR-12, NFR-07). El cliente de ai-service gana el reintento de
  transporte y el circuit breaker de `03` l.99-102, con `resilience4j-circuitbreaker` y `resilience4j-retry` 2.4.0, sin
  el starter de Spring Boot. Gradle las resuelve (solo traen `resilience4j-core` 2.4.0) y los tests corren con el
  toolchain de Java 25.
  - Cada llamada lógica deja una fila en `ai_call_log` con sus `attempts` y el mismo `X-Request-Id` en todos los
    intentos (AC-08.5). Si el circuito está abierto, no se envía ninguna petición: la fila es `CIRCUIT_OPEN` y el
    registro va a cuarentena con `AI_UNAVAILABLE` (`02` l.165). `AiCallLogRepository.Outcome` gana `CIRCUIT_OPEN`, que
    el CHECK de V2 ya admitía.
  - Invariante de NFR-07 (`03` l.98): el pipeline no arranca si `AI_CLIENT_READ_TIMEOUT_MS` no supera
    `AI_REQUEST_DEADLINE_SECONDS × 1000 + 2000`. `application.yml` lee el plazo en `pipemend.ai.request-deadline`.
  - Log `WARN` al abrirse el circuito, sin datos del registro (NFR-08).
- Medido: `./gradlew clean test` pasa de 37,9 s a 68,9 s (+31 s). Los tests con la IA caída esperan 1,5 s por llamada
  reintentada hasta que se abre el circuito (D200). AC-12.5 (`AiHangTest`, lectura de 500 ms) tarda 6,3 s.
- Decisión del owner (2026-11-15): "Apruebo feat/FR-12-resilience: las dependencias nuevas
  io.github.resilience4j:resilience4j-circuitbreaker y resilience4j-retry 2.4.0 sin el starter de Spring Boot; el valor
  nuevo CIRCUIT_OPEN en el enum AiCallLogRepository.Outcome; AiResilience con los valores de NFR-07, el circuit breaker
  por fuera del retry, reintento solo de la lista cerrada de 03 l.99 y circuit breaker que cuenta exactamente las fallas
  Unavailable; las filas CIRCUIT_OPEN con attempts = 1 y AI_UNAVAILABLE; el invariante de timeouts con
  pipemend.ai.request-deadline en application.yml; AiHangTest para AC-12.5 y los tests nuevos de reintento y circuit
  breaker; los cambios en HttpAiTriageClientTest e IngestionJobTest como propone el plan; las decisiones D192 a D200
  como se recomiendan; y la entrada del CHANGELOG."
- Decisiones:
  - D192: el circuit breaker envuelve el retry. Una llamada lógica cuenta una vez en la ventana de 20 llamadas
    (`03` l.100), y con el circuito abierto no se reintenta. | Reversible: sí | Aprobado por: owner.
  - D193: cuenta como falla exactamente un resultado `Unavailable`: transporte, *read timeout*, 429 `RATE_LIMITED`,
    500, 502 `LLM_PROVIDER_ERROR`, 503 y 504 (`03` l.102, `06` A.5). Un 4xx, un 502 `LLM_INVALID_OUTPUT`, un 200 fuera
    del contrato o un 429 `LLM_BUDGET_EXHAUSTED` no cuentan. | Reversible: sí | Aprobado por: owner.
  - D194: se reintenta solo la lista cerrada de `03` l.99: conexión rechazada, timeout de conexión y 502/503/504 sin
    cuerpo `problem+json`. No se reintentan el *read timeout*, el corte de conexión a mitad de respuesta, el 500 sin
    `problem+json` ni un `problem+json` sin `code`: ninguna fila de `06` A.5 permite reintentar un cuerpo
    `problem+json`, tenga o no `code` (opción conservadora). | Reversible: sí | Aprobado por: owner.
  - D195: una fila `CIRCUIT_OPEN` lleva `attempts = 1`, que en esa fila significa **0 peticiones HTTP**: el CHECK de
    V2 (`attempts >= 1`) no admite 0, y cambiarlo exigiría una migración nueva. La fila se distingue por `outcome` y por
    `http_status` nulo; un test comprueba que WireMock no recibió la petición. | Reversible: con una migración nueva
    | Aprobado por: owner.
  - D196: la cota de AC-12.5 en el test es `10 × read_timeout + 3 × read_timeout` (un ciclo half-open de holgura) más
    10 s fijos para leer y cargar las 1000 filas, que la fórmula de `03` no incluye. Además, como mucho 10 filas
    `TIMEOUT` y cada `CIRCUIT_OPEN` en menos de 50 ms. | Reversible: sí | Aprobado por: owner.
  - D197: el circuit breaker es un bean compartido; solo `IngestionJobTest` lo reinicia en `@BeforeEach`, porque es
    el único test Spring que cuenta los `outcome` con la IA caída. | Reversible: sí | Aprobado por: owner.
  - D198: los valores de NFR-07 son constantes de `AiResilience`; `03` no les da variable de entorno. | Reversible: sí
    | Aprobado por: owner.
  - D199: el invariante de timeouts entra en esta rama, como pide `07` l.109. | Reversible: sí | Aprobado por: owner.
  - D200: la espera de 500 ms ×2 de `03` se mantiene en los tests; el aumento medido (+31 s) no pasa del minuto.
    | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian:
  - `HttpAiTriageClientTest`: `onlyRow` recibe los `attempts` esperados; la tabla de `docs06A5` gana la columna
    `attempts` (3 para 502/503/504 sin `problem+json`) y comprueba el número de peticiones con el mismo
    `X-Request-Id`; la conexión rechazada, el timeout de conexión y `nfr_05` esperan `attempts = 3`.
  - `IngestionJobTest.ac_12_1`: 10 filas `UNAVAILABLE` con `attempts = 3` y 40 `CIRCUIT_OPEN` en lugar de 50
    `UNAVAILABLE`; reinicia el circuit breaker antes de cada test.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`. Dependencias nuevas en
  `build.gradle.kts` y valor nuevo de enum, aprobados por el owner.

## Sprint 4 — Presupuesto de IA por lote (2026-11-15)
- Rama `feat/FR-08-ai-budget`, la novena y última del plan (FR-08, AC-08.6, `07` l.110-111). `RecordProcessor`
  comprueba el presupuesto del lote antes de construir la solicitud a la IA (`04` §4). Si está agotado, el registro va a
  cuarentena con `AI_BUDGET_EXCEEDED` y un resumen técnico (AC-11.2), sin llamada ni fila en `ai_call_log`, con
  `ai_request_id` nulo (AC-08.5). Tampoco se llama para filas que habrían sido acierto de caché.
  - El tope es `AI_MAX_CALLS_PER_BATCH` (default 500, `04` l.295), leído en `pipemend.ai.max-calls-per-batch`. El
    pipeline no arranca con un valor menor que 1.
  - Un `429 LLM_BUDGET_EXHAUSTED` deja su fila, manda el registro a `AI_BUDGET_EXCEEDED` y agota el presupuesto del
    resto del lote (`03` l.102, `06` l.334).
  - Comportamiento aceptado por AC-08.6: si un chunk falla después de llamar a la IA, las filas de esas llamadas quedan
    en `ai_call_log` (se confirman aparte, NFR-05) y consumen presupuesto. Al reiniciar, esos registros se reprocesan y,
    si el presupuesto ya se agotó, van a `AI_BUDGET_EXCEEDED` con `ai_request_id` nulo, aunque su llamada de la
    ejecución fallida siga en `ai_call_log`. `AiBudgetTest.ac_08_6_aRestartGetsNoNewBudget` lo fija.
- Medido: `./gradlew clean test` tarda 88,7 s y 78,1 s antes y 82,2 s y 82,0 s después; la diferencia queda dentro
  del ruido entre ejecuciones. La clase nueva `AiBudgetTest` tarda 6,7 s.
- Decisión del owner (2026-11-15): "Apruebo feat/FR-08-ai-budget: AiBudget en triage con la comprobación en
  RecordProcessor antes de construir la solicitud; el presupuesto leído de ai_call_log antes de cada llamada posible
  con la constante SPENDS_BUDGET compartida con complete() y un cerrojo de agotado en el processor de step scope; el
  429 LLM_BUDGET_EXHAUSTED derivado de su fila; la clave pipemend.ai.max-calls-per-batch en application.yml con
  AiBudgetProperties que exige un entero >= 1; AiBudgetTest, AiBudgetPropertiesTest y los tests nuevos en
  AiCallLogRepositoryTest y RecordProcessorTest; los cambios en RecordTestSupport e IngestionJobTriageTest como propone
  el plan; las decisiones D201 a D209 como se recomiendan; y la entrada del CHANGELOG."
- Decisiones:
  - D201: una sola definición de lo que consume presupuesto, `AiCallLogRepository.SPENDS_BUDGET`
    (`outcome <> 'CACHE_HIT'`), compartida por el presupuesto y por el `ai_calls_count` de `complete()` (AC-08.6,
    `05` l.65). Por la decisión B del sprint, las filas `CIRCUIT_OPEN` consumen presupuesto: con la IA caída, al llegar
    al tope el motivo de cuarentena pasa de `AI_UNAVAILABLE` a `AI_BUDGET_EXCEEDED`, porque el presupuesto se comprueba
    primero (`02` l.171). | Reversible: sí | Aprobado por: owner.
  - D202: no hay contador en memoria. El presupuesto se lee de `ai_call_log` antes de cada llamada posible (`05` l.65:
    "durante el job la fuente es `ai_call_log`"), así que el arranque y el reinicio leen lo mismo que leerá
    `complete()`. | Reversible: sí | Aprobado por: owner.
  - D203: un cerrojo monótono "agotado" en `AiBudget`, que vive en el processor de step scope. Una vez agotado, no se
    vuelve a consultar: las filas no se borran y el tope no cambia durante el step. Nada pasa de un lote a otro.
    | Reversible: sí | Aprobado por: owner.
  - D204: la comprobación está en `RecordProcessor`, no en un decorador del puerto, porque en `04` §4 es un paso
    propio antes de la IA; también la atraviesan las filas `MALFORMED_ROW`. | Reversible: sí | Aprobado por: owner.
  - D205: el 429 agota el presupuesto derivándolo de su fila (`http_status = 429 AND error_code =
    'LLM_BUDGET_EXHAUSTED'`), sin estado nuevo en BD. Un 400 con ese `code` no lo agota. | Reversible: sí
    | Aprobado por: owner.
  - D206: `pipemend.ai.max-calls-per-batch` es un entero >= 1 validado al arrancar; 0 no se admite porque equivaldría
    a un modo sin IA que los docs no definen. | Reversible: sí | Aprobado por: owner.
  - D207: "alcanzado" significa `gastado >= tope`: con tope N se hacen exactamente N llamadas lógicas que consumen.
    | Reversible: sí | Aprobado por: owner.
  - D208: si falla la consulta del presupuesto, el registro va a `PROCESSING_ERROR` por el catch que ya existe, sin
    llamar a la IA; no hay catch nuevo. | Reversible: sí | Aprobado por: owner.
  - D209: los tests de presupuesto usan un contexto propio con tope 5; el caso `CIRCUIT_OPEN` fuerza a OPEN el circuit
    breaker del contexto, que se reinicia antes de cada test. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian:
  - `RecordTestSupport`: el helper pasa un presupuesto que nunca se agota y gana una sobrecarga que recibe uno.
  - `IngestionJobTriageTest`: `AutoFixableEcho` gana el interruptor `cacheHit` (se reinicia en `@AfterEach`) y deja
    intacta una respuesta que no sea 200. Ninguna aserción cambia.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`.

## Sprint 4 — Cierre (2026-11-16)
- Hecho (`07` §6): las nueve ramas del plan, todas con la CI de `dev` en verde.
  - #47 `CorrectionPolicy` (FR-09); #48 verificadores de texto y #49 de parseo (FR-10); #50 `CorrectionApplier` con
    revalidación y `correction_log` (FR-10); #51 carga `AUTO_CORRECTED` (FR-10); #52 AC-20.3 (FR-20); #53 suite
    adversarial AC-10.6 (FR-10); #54 resiliencia del cliente de IA (FR-12, NFR-07); #55 presupuesto por lote (FR-08,
    AC-08.6).
- Demo (`07` l.116), hecha por el owner con `docker compose`: `dirty-1k` terminó `COMPLETED` con auto-correcciones y
  cuarentenas; con `ai-service` apagado, otro lote terminó `COMPLETED` con los inválidos en `AI_UNAVAILABLE`.
- Recortado: nada en este sprint.
- Decisiones nuevas que piden ADR: ninguna. Resilience4j ya está nombrado en `03` NFR-07 y es una biblioteca, no una
  dependencia de infraestructura (`09` l.166).
- Horas reales (mismo método que el 2026-11-12: días con actividad en git × 2,5 h): 5 días (12, 13, 14, 15 y 16 de
  noviembre), ≈ 12,5 h, frente a las ~14 h de `07` l.113. Acumulado S1-S4: ≈ 82,5 h.
- `docs/08` §3.2: se marcan las seis casillas que hoy cubre un test de CI (líneas 43 a 48), cada una con su test.
  Quedan sin marcar:
  - Pendiente: el invariante `read = direct + autoCorrected + quarantined` por muestra (l.42). Falta un test que pase
    `dirty-10k` y `raw-natural-2k` por el job.
  - El reporte de evaluación con un LLM real (l.49), que es del Sprint 7 (`evaluate.py`, `07` l.149). <!-- corregido en el cierre del Sprint 5 -->
- Punto de control de `07` l.190: se cumple al etiquetar `v0.4`, sin recortes. Si no se etiqueta, aplica la acción de
  esa fila.
- Decisión del owner (2026-11-16): "Apruebo docs/sprint-4-close: la entrada "Sprint 4 — Cierre" en docs/CHANGELOG.md
  con las nueve ramas (#47 a #55), la demo hecha por el owner, nada recortado, ninguna decisión que pida ADR, horas
  reales de 5 días (12, 13, 14, 15 y 16 de noviembre) ≈ 12,5 h y el punto de control de 07 l.190 condicionado al tag
  v0.4; marcar en docs/08 §3.2 las casillas de las líneas 43 a 48 citando sus tests y dejar sin marcar la 42 y la 49; y
  el cambio de la sección Status del README.md."
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`, 🟠
  `docs/08-definition-of-done.md`. `README.md` (sección Status), nombrado en la frase.

## Sprint 5 — Prompt `triage_v1` (2026-11-18)
- Rama `feat/FR-08-triage-prompt-v1`, la primera del plan del Sprint 5 (FR-08, AC-08.1, AC-08.3, NFR-12, NFR-14, `07`
  l.122). Nuevo `ai-service/app/prompts/triage_v1.md` en inglés: rol, bloque de contexto declarado como dato (`09`
  §7.11), formato de salida, esquema de salida literal, reglas duras, escala y pisos de severidad, allowlist de
  operaciones con sus campos y `parameters`, y 4 ejemplos *few-shot* inventados. Mide 11 609 caracteres.
  - El servicio envía como prompt de sistema el archivo de `PROMPT_VERSION_TRIAGE` tal cual (`04` §6.2, paso 4), y
    `create_app` lo carga al arrancar: si falta, el servicio no arranca. El mock lo recibe y lo ignora (AC-17.2).
  - `triage_v1.md` pasa a 🔴 cuando llegue a `main` (`09` §2.1). Hasta cerrar la prueba manual del Sprint 5 (B7) se
    puede ajustar en `dev`; no se fusiona `dev` → `main` antes (decisión S5-5 del plan del sprint).
- Decisión del owner (2026-11-18): "Apruebo B1 feat/FR-08-triage-prompt-v1: triage_v1.md en inglés con el esquema
  literal sin títulos, la allowlist, los pisos de severidad y 4 few-shot sintéticos; el cargador que impide arrancar si
  falta el prompt; el cambio del test test_the_prompt_carries_the_request_as_data_and_the_output_schema; y los cambios
  🟠 en docs/03 l.153, docs/04 l.252 y docs/CHANGELOG.md, con las decisiones D210 a D216."
- Decisión del owner (2026-11-18): "Apruebo cambiar en B1 la preparación de
  test_meta_traces_the_answer_with_the_settings_and_no_tokens_from_the_mock con un triage_v7.md en tmp_path y
  monkeypatch de system_prompt.PROMPTS, sin tocar sus aserciones, y el cargador en app/services/system_prompt.py."
- Decisiones:
  - D210: el prompt está en inglés; el idioma de `explanation`, `suggestedHumanAction` y `summary` lo fija
    `options.explanationLanguage` de la solicitud. | Reversible: sí (con `triage_v2`) | Aprobado por: owner.
  - D211: el catálogo de países no va en el prompt, sino en `expected.allowedValues` de cada solicitud con
    `INVALID_ENUM_VALUE` (AC-07.3), para no pagar sus tokens en todas las llamadas. `03` l.153 se actualiza.
    | Reversible: sí | Aprobado por: owner.
  - D212: el esquema de salida va literal: es el de `LlmTriageOutput` sin las claves `title`. Un test lo compara con el
    modelo, así que cambiar el modelo obliga a crear `triage_v2` (NFR-12). | Reversible: sí | Aprobado por: owner.
  - D213: los ejemplos *few-shot* son inventados a partir de los ejemplos de `02` y `06`, nunca sacados de `data/`, para
    que la evaluación con LLM real no sea circular. Un test comprueba que cada uno valida con `LlmTriageOutput`, que
    `rules.py` lo deja igual, que `originalValue` es `receivedValue` y que los de nivel campo se pueden cachear
    (AC-08.4 c). | Reversible: sí | Aprobado por: owner.
  - D214: si falta el prompt de la versión configurada, el servicio no arranca: es una imagen rota, no un proveedor sin
    configurar al que corresponda `degraded` (AC-17.3). | Reversible: sí | Aprobado por: owner.
  - D215: el mock recibe el prompt real y lo ignora, sin ningún cambio. | Reversible: sí | Aprobado por: owner.
  - D216: no hay test de longitud del prompt, porque el umbral sería inventado; la longitud se mide y se anota.
    | Reversible: sí | Aprobado por: owner.
  - D217: el cargador vive en `app/services/system_prompt.py` y no en `app/domain/triage_prompt.py`, como decía el
    plan. El mock importa `triage_prompt`, y el guardián de AC-17.2
    (`test_the_mock_cannot_read_files_or_reach_the_network[triage_prompt]`) prohíbe que ese módulo lea archivos. Se
    movió el cargador en vez de relajar el guardián. Acepta solo versiones con la forma `nombre_vN`, para que
    `PROMPT_VERSION_TRIAGE` no pueda salir de `app/prompts`. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian:
  - `test_the_prompt_carries_the_request_as_data_and_the_output_schema`: la aserción `system_prompt == ""` pasa a ser
    igualdad exacta con el contenido de `triage_v1.md`, y el docstring deja de decir "stays empty until Sprint 5".
  - `test_meta_traces_the_answer_with_the_settings_and_no_tokens_from_the_mock`: solo cambia la preparación. Crea
    `triage_v7.md` en `tmp_path` y apunta `system_prompt.PROMPTS` a esa carpeta; las aserciones no cambian.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/03-requisitos-no-funcionales.md`
  (l.153), 🟠 `docs/04-arquitectura.md` (§6.2, paso 4), 🟠 `docs/CHANGELOG.md`.

## Sprint 5 — Plazo, reintento y reparación en `ai-service` (2026-11-19)
- Rama `feat/FR-08-ai-resilience`, la segunda del plan del Sprint 5 (FR-08, AC-08.2, NFR-07, NFR-11, `06` A.5; `07`
  l.125, la parte de tokens y latencia de l.126 y el plazo total de l.128). `TriageService` aplica el plazo total
  `AI_REQUEST_DEADLINE_SECONDS` desde que entra la solicitud, un timeout por llamada de
  `min(LLM_TIMEOUT_SECONDS, restante)` y la regla de no intentar otra llamada con menos de 3 s (`03` l.94).
  - Un reintento transitorio: 5xx o red sin espera, y 429 esperando su `Retry-After` solo si deja al menos 3 s.
    Agotado, responde `502 LLM_PROVIDER_ERROR` o `429 RATE_LIMITED`. Un error de autenticación da
    `502 LLM_PROVIDER_ERROR` sin reintento, y un timeout `504 LLM_TIMEOUT` sin reintento.
  - Una reparación cuando la salida no valida o sus `analyses` no son las violaciones enviadas; si vuelve a fallar,
    `502 LLM_INVALID_OUTPUT`.
  - Todas las llamadas (primera, reintento y reparación) pasan por `TriageService._call`, el punto donde B3 añadirá la
    comprobación del tope diario antes de cada llamada (S5-10).
  - `meta.llmCalls` cuenta las llamadas reales, también las fallidas; con el mock sigue en 0. Los tokens se suman entre
    llamadas.
  - Nueva línea de log `llm_call` por llamada al proveedor.
  - Nueva sección "Repair" en `triage_v1.md`, que todavía no está en `main`.
- Decisión del owner (2026-11-19): "Apruebo B2 feat/FR-08-ai-resilience: plazo total y timeout por llamada con la regla
  de 3 s, un reintento transitorio sin reintentar el timeout, una reparación con el bloque <validation_errors> y la
  sección Repair en triage_v1.md, el máximo de 3 llamadas, llmCalls y tokens sumados, el log llm_call, los handlers de
  504/429/502, el cambio del test test_an_invalid_output_raises_and_stores_nothing, y los cambios 🟠 en docs/04 §6.2 y
  docs/CHANGELOG.md, con las decisiones D218 a D224."
- Decisiones:
  - D218: un timeout no se reintenta. Tras 20 s quedan unos 5 s de plazo, que casi nunca bastan, y con un proveedor de
    pago sería otra llamada cobrada; NFR-07 nombra 429, 5xx y red. | Reversible: sí | Aprobado por: owner.
  - D219: la reparación repite el bloque de contexto intacto y añade `<validation_errors>` con `loc`, `type` y `msg` de
    cada error, nunca el valor que falló, con `<` escapado y declarado como dato. La instrucción va en la sección
    "Repair" del prompt versionado (NFR-12); el código no añade texto libre. No se reenvía la respuesta anterior. Los
    marcadores viven en `triage_prompt.py` y el render en `triage_service.py`, porque el guardián de AC-17.2 no deja a
    `triage_prompt` importar `json`. | Reversible: sí | Aprobado por: owner.
  - D220: `llmCalls` cuenta cada llamada al proveedor real, también las fallidas, y vale 0 con el mock (`06` l.181).
    Los tokens se suman sobre las llamadas que los informan; si ninguna lo hace, `null`. | Reversible: sí
    | Aprobado por: owner.
  - D221: el plazo cubre también la búsqueda en caché, y un acierto de caché no llama a nadie. | Reversible: sí
    | Aprobado por: owner.
  - D222: `TriageService` recibe `clock` y `sleep` como parámetros solo por nombre, con `time.monotonic` y
    `asyncio.sleep` por defecto; los tests no esperan de verdad salvo dos timeouts reales de 1 s.
    | Reversible: sí | Aprobado por: owner.
  - D223: el umbral de 3 s y el máximo de 3 llamadas son constantes con su cita a `03` NFR-07, sin variable nueva. El
    máximo queda como defensa en profundidad, porque ya lo implican el reintento único y la reparación única: la
    inyección que lo quita no hace fallar ningún test. | Reversible: sí | Aprobado por: owner.
  - D224: una línea `llm_call` por llamada con `attempt`, `outcome`, `latencyMs`, tokens, `provider`, `model` y
    `promptVersion`; nunca contenido, mensajes de excepción ni valores de la fila. Es la medida de latencia de B7.
    | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian:
  - `test_an_invalid_output_raises_and_stores_nothing`: `provider.calls` pasa de 1 a 2, porque hay una reparación antes
    del error, y el docstring deja de decir que la reparación es del Sprint 5. Sigue comprobando el error y la caché
    vacía.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/04-arquitectura.md` (§6.2, pasos 1,
  5 y 6), 🟠 `docs/CHANGELOG.md`.

## Sprint 5 — Tope diario de llamadas al LLM (2026-11-19)
- Rama `feat/FR-08-daily-cap`, la tercera del plan del Sprint 5 (FR-08, AC-08.8, NFR-11, NFR-17; `07` l.128, la
  parte del tope diario). `TriageService._call` reserva una llamada en `DailyCallCounter` antes de cada llamada real
  al LLM: la primera, el reintento y la reparación (S5-10). Si `LLM_MAX_CALLS_PER_DAY` ya se alcanzó, responde
  `429 LLM_BUDGET_EXHAUSTED` sin llamar al proveedor, también a mitad de una solicitud.
  - Un acierto de caché sigue respondiendo, porque la caché se consulta antes de `_call`. El mock no reserva.
  - El contador vive en `app.state.daily_calls` (uno por app, como la caché) y se reinicia a medianoche UTC o al
    reiniciar el proceso. `/v1/info` devuelve su valor en `limits.llmCallsToday`.
  - `LLM_MAX_CALLS_PER_DAY` menor que 1 impide arrancar.
  - Pendiente del Sprint 7: AC-08.8 también cubre `/v1/schema-drift/analyze`. Cuando exista, debe usar este mismo
    contador de `app.state`, no uno propio.
- Decisión del owner (2026-11-19): "Apruebo B3 feat/FR-08-daily-cap: DailyCallCounter en app.state con reinicio a
  medianoche UTC, la reserva en TriageService._call antes de cada llamada real con 429 LLM_BUDGET_EXHAUSTED también a
  mitad de solicitud, el mock exento, llmCallsToday real en /v1/info, LLM_MAX_CALLS_PER_DAY >= 1, los cambios de
  docstring en los dos test_the_daily_cap_does_not_apply_to_the_mock, y los cambios 🟠 en docs/04 §6.2 paso 3 y
  docs/CHANGELOG.md, con las decisiones D225 a D231."
- Decisiones:
  - D225: `DailyCallCounter` en `services/daily_cap.py`, guardado en `app.state`. Reservar comprueba y suma sin ningún
    `await` en medio, así que dos solicitudes no pueden tomar la última llamada; el `Dockerfile` arranca un único
    worker. El tope se pasa en cada reserva desde los `Settings` de la solicitud, en vez de fijarse al crear el
    contador. | Reversible: sí | Aprobado por: owner.
  - D226: cuenta toda llamada real intentada, también las que fallan; la llamada rechazada por el tope no cuenta.
    | Reversible: sí | Aprobado por: owner.
  - D227: el día es la fecha UTC del reloj inyectado, comparada al reservar o al leer; sin tareas en segundo plano.
    | Reversible: sí | Aprobado por: owner.
  - D228: el mock está exento: no reserva, y `llmCallsToday` queda en 0. | Reversible: sí | Aprobado por: owner.
  - D229: `TriageService` recibe `daily_calls` solo por nombre; si no se pasa, crea uno nuevo, nunca un "sin tope".
    La API pasa el de `app.state`, y un test lo comprueba. | Reversible: sí | Aprobado por: owner.
  - D230: `LLM_MAX_CALLS_PER_DAY` debe ser >= 1, igual que D206 con `AI_MAX_CALLS_PER_BATCH`. | Reversible: sí
    | Aprobado por: owner.
  - D231: un rechazo escribe una línea `llm_budget_exhausted` con `attempt`, y no `llm_call`, porque no hubo llamada.
    | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian:
  - `test_triage_service.py::test_the_daily_cap_does_not_apply_to_the_mock`: el docstring deja de decir que el tope es
    del Sprint 5. El de `test_triage_api.py` no tenía texto obsoleto y no se tocó. Ninguna aserción cambia.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/04-arquitectura.md` (§6.2, paso 3),
  🟠 `docs/CHANGELOG.md`.

## Sprint 5 — Redacción de lo que viaja a la IA (2026-11-19)
- Rama `feat/FR-07-redaction`, la cuarta del plan del Sprint 5 (FR-07, AC-07.1, AC-07.4, NFR-15; `07` l.126, la parte
  de redacción). `TriageRequestBuilder` aplica `RecordRedaction` al `record.raw` que viaja a `ai-service`.
  - Con `AI_SEND_FULL_RECORD=true` (default), cada campo de `AI_REDACT_FIELDS` (default `customer_id`) viaja como
    `"[REDACTED]"`, salvo que la solicitud traiga una violación de ese campo.
  - Con `false`, solo viajan las columnas de las violaciones a nivel campo, y una fila `MALFORMED_ROW` envía `{}`.
  - Con `true`, `_rawLine` viaja sin redactar: es la limitación de AC-07.4, que el README del Sprint 8 debe recoger.
  - `quarantine_record.raw_payload` guarda la fila tal como se leyó.
  - Claves nuevas en `application.yml`: `pipemend.ai.privacy.redact-fields` y `send-full-record`. `04` §8,
    `.env.example` y `docker-compose.yml` ya tenían las variables.
  - Pendiente del Sprint 7: NFR-15 (`03` l.187) también cubre `sampleRows` de `/v1/schema-drift/analyze`. FR-05 debe
    reutilizar `RecordRedaction`, no escribir otra redacción.
- Decisión del owner (2026-11-19): "Apruebo B4 feat/FR-07-redaction: AiPrivacyProperties y RecordRedaction con nombres
  canónicos validados contra el schema al arrancar, la redacción solo de lo que viaja salvo los campos con violación,
  AI_SEND_FULL_RECORD=false con solo las columnas de violaciones a nivel campo y {} para MALFORMED_ROW, las claves
  nuevas en application.yml, el cambio de preparación en TriageRequestBuilderTest y RecordTestSupport, el test del job
  con WireMock, y la entrada en docs/CHANGELOG.md, con las decisiones D232 a D238."
- Decisiones:
  - D232: `AI_REDACT_FIELDS` usa nombres canónicos separados por comas, traducidos a la cabecera de origen con el
    schema. Un nombre desconocido impide arrancar, porque no redactaría nada (S5-13). | Reversible: sí
    | Aprobado por: owner.
  - D233: solo se redacta lo que viaja; `raw_payload` de la cuarentena no cambia, porque una persona lo necesita para
    corregir la fila (S5-12). | Reversible: sí | Aprobado por: owner.
  - D234: no se redacta ningún campo que tenga una violación en la misma solicitud, ya que todas viajan juntas.
    | Reversible: sí | Aprobado por: owner.
  - D235: una lista vacía no redacta nada; es una exclusión explícita. | Reversible: sí | Aprobado por: owner.
  - D236: con `AI_SEND_FULL_RECORD=false`, una violación `_record` no añade columnas, porque los docs no definen las
    columnas de una regla; `MALFORMED_ROW` envía `{}` (AC-07.4, `06` A.1). | Reversible: sí | Aprobado por: owner.
  - D237: un valor vacío también se redacta, para no revelar ni que estaba vacío. | Reversible: sí
    | Aprobado por: owner.
  - D238: los tests del processor y del builder usan "sin redacción" (`RecordTestSupport.noRedaction`) y conservan sus
    aserciones; el cableado real lo prueba un test del job con WireMock. | Reversible: sí | Aprobado por: owner.
- Riesgo anotado, sin cambio: el `technicalMessage` de `BUSINESS_RULE_VIOLATION` incluye los valores de factura y
  cantidad (`Validator.java:179`) y viaja aunque `AI_SEND_FULL_RECORD=false`. No incluye `customer_id`.
- Tests existentes que cambian (solo la preparación):
  - `TriageRequestBuilderTest`: el builder recibe `RecordTestSupport.noRedaction(...)`.
  - `RecordTestSupport.processor`: igual.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`.

## Sprint 5 — Proveedor `openai_compatible` (2026-11-19)
- Rama `feat/FR-17-openai-compatible`, la quinta del plan del Sprint 5 (FR-17, AC-17.1, AC-17.3, AC-17.4; `07`
  l.123). Nuevo `OpenAICompatibleProvider`, que sirve para OpenAI, Ollama, Groq, LM Studio y otros a través de
  `LLM_BASE_URL`. `create_provider` lo elige solo por `LLM_PROVIDER`.
  - Dependencia nueva de runtime: `openai==3.45.0`. Resuelve contra `uv.lock` y funciona con Python 3.14.7 (medido).
    Hace que `httpx2` 2.13.1, que ya estaba en dev, pase a ser transitiva de runtime.
  - `anthropic` sigue respondiendo `PROVIDER_NOT_CONFIGURED` hasta la rama siguiente.
  - Una batería de contrato compartida (`tests/test_provider_contract.py`) prueba el adaptador con un doble HTTP
    (`httpx2.MockTransport`), sin red. La guardia de `tests/conftest.py` corta cualquier conexión o resolución de
    nombres fuera de loopback.
  - `ProviderBadRequest` y `ProviderInvalidOutput` son excepciones nuevas del proveedor. `04` §9 (l.356) listaba
    cuatro; esta rama añade las dos y la nota de que los reintentos del SDK van desactivados.
- Decisión del owner (2026-11-19): "Apruebo B5 feat/FR-17-openai-compatible: openai==3.45.0 en pyproject.toml y
  uv.lock, OpenAICompatibleProvider con json_object, max_tokens, LLM_TEMPERATURE y max_retries=0, las excepciones
  ProviderBadRequest y ProviderInvalidOutput con su manejo en TriageService, un proveedor por app, la guardia de red en
  conftest.py, la batería de contrato, los cambios en test_a_real_provider_is_refused_by_name y
  test_a_real_provider_is_a_503_with_or_without_key, y los cambios 🟠 en docs/04 §9, .env.example y docs/CHANGELOG.md,
  con las decisiones D239 a D248."
- Decisiones:
  - D239: `openai==3.45.0` (publicada el 2026-11-04) y no la última, 3.56.0, que se publicó el mismo día del plan. Una
    versión de horas es un riesgo de cadena de suministro innecesario. | Reversible: sí | Aprobado por: owner.
  - D240: `response_format={"type": "json_object"}`, con el esquema en el prompt de sistema (S5-7).
    | Reversible: sí | Aprobado por: owner.
  - D241: `max_tokens`, que aceptan Ollama, Groq y la mayoría de servidores compatibles; no se ha verificado si algún
    modelo nuevo de OpenAI exige `max_completion_tokens`. | Reversible: sí | Aprobado por: owner.
  - D242: la temperatura sale de `LLM_TEMPERATURE` (default 0) y se fija en el constructor (S5-9).
    | Reversible: sí | Aprobado por: owner.
  - D243: `max_retries=0`, porque los reintentos son del servicio (NFR-07). El timeout del SDK es
    `LLM_TIMEOUT_SECONDS`, como red de seguridad por debajo de `asyncio.timeout`. | Reversible: sí
    | Aprobado por: owner.
  - D244: cualquier otro 4xx (modelo inexistente, contexto demasiado largo) es `ProviderBadRequest`, que da
    `502 LLM_PROVIDER_ERROR` sin reintento, porque un reintento recibiría lo mismo. | Reversible: sí
    | Aprobado por: owner.
  - D245: una respuesta vacía, que no es JSON, que no es un objeto o que se cortó por el límite de tokens es
    `ProviderInvalidOutput`. Va a la reparación como cualquier salida inválida, y sus tokens cuentan.
    | Reversible: sí | Aprobado por: owner.
  - D246: un proveedor por app y configuración, guardado en `app.state.providers`. Su cliente se cierra en el
    `lifespan` de `create_app` al apagar la app. | Reversible: sí | Aprobado por: owner.
  - D247: un fixture autouse en `tests/conftest.py` hace fallar `socket.connect`, `connect_ex` y `getaddrinfo`
    hacia cualquier destino que no sea loopback (S5-6). | Reversible: sí | Aprobado por: owner.
  - D248: de `Retry-After` solo se interpretan segundos; una fecha HTTP da `None`. | Reversible: sí
    | Aprobado por: owner.
- Tests existentes que cambian:
  - `test_provider_factory.py::test_a_real_provider_is_refused_by_name`: queda solo para `anthropic`, y el docstring
    del módulo se actualiza.
  - `test_triage_api.py::test_a_real_provider_is_a_503_with_or_without_key`: sin clave, los dos proveedores siguen
    dando 503; con clave, solo `anthropic`. Con `openai_compatible` y clave el test intentaba una conexión de red real:
    antes de añadir la guardia, ese caso dio 502.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/04-arquitectura.md` (§9), 🟠
  `.env.example` (un comentario), 🟠 `docs/CHANGELOG.md`; `ai-service/pyproject.toml` y `ai-service/uv.lock`
  (dependencia nueva, sin cambio de versión mayor).

## Sprint 5 — Proveedor `anthropic` (2026-11-20)
- Rama `feat/FR-17-anthropic`, la sexta del plan del Sprint 5 (FR-17, AC-17.1, AC-17.3; `07` l.124). Nuevo
  `AnthropicProvider` sobre la API Messages. `create_provider` lo elige solo por `LLM_PROVIDER`, y ya no queda ningún
  valor de `LLM_PROVIDER` sin adaptador.
  - Dependencia nueva de runtime: `anthropic==2.5.0`. Resuelve contra `uv.lock` y funciona con Python 3.14.7 (medido).
    Trae como transitivas `opentelemetry-api` 1.45.2 y `docstring-parser` 0.18.0. `opentelemetry-api` entra solo
    como dependencia del SDK: PipeMend no la configura ni la usa.
  - El SDK envía `anthropic-version: 2026-10-21`, y esa versión de la API rechaza la temperatura en todos los
    modelos. `03` NFR-11 y NFR-13 y `04` l.253 y §8 recogen la excepción (decisión A del owner).
  - La batería de contrato de B5 corre ahora con dos wires, OpenAI y Anthropic, más los tests propios de Anthropic.
- Decisión del owner (2026-11-20), tras comprobar el SDK: "Decido la opción A para B6: anthropic==2.5.0, el
  adaptador de Anthropic no envía temperature porque la API 2026-10-21 la rechaza, LLM_TEMPERATURE solo aplica a
  openai_compatible, y se actualizan docs/03 NFR-11 y NFR-13 y docs/04 l.253 y §8/§9 con esa excepción."
- Aprobación del owner (2026-11-20): "Apruebo B6 feat/FR-17-anthropic: anthropic==2.5.0 en pyproject.toml y
  uv.lock, AnthropicProvider sin temperature, thinking ni effort, con output_config.format json_schema, max_tokens
  como salida truncada y refusal como ProviderBadRequest, el arranque bloqueado con anthropic y LLM_TEMPERATURE
  distinto de 0, stop_reason en ProviderResult y en el log llm_call, la función de Retry-After compartida en
  base.py, _AnthropicWire en la batería de contrato, los cambios en test_a_real_provider_is_refused_by_name,
  test_a_real_provider_is_a_503_with_or_without_key y test_the_call_carries_the_settings_and_both_prompts, y los
  cambios 🟠 en docs/03 NFR-11 y NFR-13, docs/04 l.253 y §8/§9, .env.example y docs/CHANGELOG.md, con las
  decisiones D249 a D255."
- Decisiones:
  - D249: `anthropic==2.5.0` (publicada el 2026-11-04), una versión de al menos dos semanas, como en D239.
    | Reversible: sí | Aprobado por: owner.
  - D250: el adaptador no envía temperatura. Con `LLM_PROVIDER=anthropic` y `LLM_TEMPERATURE` distinto de 0, el
    servicio no arranca (validación de `Settings`, que `create_app` lee al arrancar). | Reversible: sí
    | Aprobado por: owner.
  - D251: el JSON se pide con `output_config.format` de tipo `json_schema`, con el esquema de `LlmTriageOutput` que
    ya recibe `complete_json`. Sin *tool use* ni *prefill* (S5-8, X-11). | Reversible: sí | Aprobado por: owner.
  - D252: `stop_reason` `max_tokens` es `ProviderInvalidOutput` (`truncated`) y va a la reparación; `refusal` es
    `ProviderBadRequest`, sin reparación; una respuesta sin bloque de texto es `json_invalid`. El JSON se lee del
    primer bloque `text`, aunque vaya detrás de un bloque `thinking`. | Reversible: sí | Aprobado por: owner.
  - D253: no se envía `thinking` ni `effort`, porque enviarlos según el modelo exigiría nombres de modelo en el
    código. `stop_reason` viaja en `ProviderResult` y `ProviderInvalidOutput` y la línea `llm_call` lo registra como
    `stopReason`: en OpenAI es su `finish_reason`, y con el mock, `null`. Además, `ProviderBadRequest` lleva el
    código HTTP y el `stop_reason` cuando existen (un 4xx, su `status`; un `refusal`, `stop_reason="refusal"` sin
    `status`), en los dos adaptadores, y la línea `llm_call` con `outcome=bad_request` registra `httpStatus` y
    `stopReason`, nunca el mensaje ni el cuerpo: en B7 hay que distinguir un esquema rechazado (400) de un modelo
    inexistente (404) y de un `refusal`. | Reversible: sí | Aprobado por: owner.
  - D254: `LLM_BASE_URL` se ignora con `anthropic`, que usa el endpoint por defecto del SDK, como ya decía `04` §8.
    | Reversible: sí | Aprobado por: owner.
  - D255: `retry_after` pasa a `providers/base.py` y la comparten los dos adaptadores. Con ella se mueven los dos
    errores de salida (`NOT_AN_OBJECT`, `TRUNCATED`), para que la reparación reciba el mismo texto con cualquier
    proveedor. | Reversible: sí | Aprobado por: owner.
- Aprobación del owner (2026-11-20), antes del commit: "Apruebo añadir en B6 que ProviderBadRequest lleve el código
  HTTP y el stop_reason cuando existan, y que la línea llm_call registre httpStatus y stopReason también en
  bad_request, con sus tests."
- Riesgos conocidos para B7:
  - Un `refusal` da `502 LLM_PROVIDER_ERROR`, que cuenta como fallo para el circuit breaker del pipeline (`03`
    l.102). Muchos rechazos seguidos podrían abrirlo.
  - Si la API rechaza nuestro esquema (`JsonValue` como `{}`), se para y se consulta al owner; no se prepara nada
    ahora.
  - Los modelos que piensan por defecto gastan parte de `LLM_MAX_OUTPUT_TOKENS`; `stopReason` lo mostrará.
- Tests existentes que cambian:
  - `test_provider_factory.py::test_a_real_provider_is_refused_by_name` pasa a ser
    `test_each_provider_builds_its_adapter`, con los tres valores de `LLM_PROVIDER`; el docstring del módulo se
    actualiza.
  - `test_triage_api.py::test_a_real_provider_is_a_503_with_or_without_key`: desaparece el caso de `anthropic` con
    clave, que ahora intentaría salir a la red. Los dos casos sin clave siguen dando 503. El docstring de
    `test_a_real_provider_without_key_is_refused_before_the_factory` deja de mencionar el Sprint 5.
  - `test_provider_contract.py::test_the_call_carries_the_settings_and_both_prompts`: la temperatura esperada es la de
    cada wire, `0` en OpenAI y ausente en Anthropic.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/03-requisitos-no-funcionales.md`
  (NFR-11, NFR-13), 🟠 `docs/04-arquitectura.md` (l.253, §8 y §9), 🟠 `.env.example` (un comentario), 🟠
  `docs/CHANGELOG.md`; `ai-service/pyproject.toml` y `ai-service/uv.lock` (dependencia nueva, sin cambio de versión
  mayor).

## Sprint 5 — Esquema de salida concreto para structured outputs (2026-11-22)
- Rama `fix/FR-17-anthropic-schema` (FR-17, AC-17.1), abierta por la señal de parada de B7. La API de Anthropic
  rechazó el esquema de salida: "output_config.format.schema: Empty schema ({}) that accepts any JSON value is not
  supported. Please specify a concrete type." El origen era `parameters: dict[str, JsonValue]` en `LlmCorrection`,
  que generaba `"JsonValue": {}` y un `additionalProperties` que era un esquema y no `false`.
  - `LlmParameters` concreto según `06` l.222: `sourcePattern`, `decimalSeparator` y `groupingSeparator` (string o
    null) como string, y `strippedSymbols` como array de string, todas opcionales y sin claves extra; `{}` para las
    demás operaciones. El bloque `## Output schema` de `triage_v1.md` se regenera, y los cuatro few-shot siguen
    validando.
  - El contrato público con el pipeline no cambia: `Correction.parameters` sigue siendo `dict[str, JsonValue]` en
    `contracts.py`, y `contracts/` queda igual.
  - Cambio de comportamiento: un `parameters` con una clave desconocida o un tipo incorrecto pasa a ser salida
    inválida y va a la reparación. Antes pasaba la frontera y lo rechazaban la política o los verificadores.
  - La primera petición con un esquema nuevo lo compila en la API, y la caché dura 24 h. La comprobación manual del
    owner lo deja compilado antes de volver a B7, para que esa compilación no caiga en una llamada medida.
- Aprobación del owner (2026-11-22): "Apruebo fix/FR-17-anthropic-schema: LlmParameters como TypedDict con
  sourcePattern, decimalSeparator, groupingSeparator (string o null) y strippedSymbols (array de string), opcionales y
  sin claves extra, en lugar de JsonValue en LlmCorrection.parameters, un solo esquema para todos los proveedores, el
  bloque Output schema de triage_v1.md regenerado, el test que recorre el esquema enviado sin subesquemas vacíos y con
  additionalProperties siempre false, sin cambios en contracts.py ni contracts/, y los cambios 🟠 en triage_v1.md y
  docs/CHANGELOG.md, con las decisiones D262 a D265."
- Aprobación del owner (2026-11-22), tras la primera comprobación manual: "Apruebo en fix/FR-17-anthropic-schema quitar
  minimum/maximum de confidence en el esquema de LlmTriageOutput y comprobar el rango 0-1 con un validador de
  Pydantic que no aparezca en el esquema, regenerando el bloque Output schema de triage_v1.md, con sus tests e
  inyecciones."
- Decisiones:
  - D262: un solo esquema concreto en `LlmTriageOutput` para todos los proveedores, sin transformarlo en el adaptador
    de Anthropic. El bloque del prompt sigue siendo igual al esquema enviado. | Reversible: sí | Aprobado por: owner.
  - D263: `LlmParameters` es un `TypedDict` con las claves opcionales, no una unión por operación. Qué claves
    necesita cada operación lo comprueban los verificadores (`02` §4). Va con un comentario y no con un docstring,
    porque el docstring viajaría al LLM como `description` del esquema. | Reversible: sí | Aprobado por: owner.
  - D264: un test recorre el esquema enviado. Falla si un subesquema acepta cualquier valor (`{}`, o solo
    anotaciones como `title`, que es como sale `Any` con Pydantic) o si algún objeto no tiene
    `additionalProperties: false`. | Reversible: sí | Aprobado por: owner.
  - D265: `minimum`/`maximum` de `confidence` no se tocan. La documentación de structured outputs las da como no
    soportadas, y es un riesgo sin verificar que la comprobación manual aísla. Queda sustituida por D266.
    | Reversible: sí | Aprobado por: owner.
  - D266: la primera comprobación manual del owner (mensaje sintético, imagen de esta rama, Haiku 5.5) dio:
    - esquema completo: HTTP 400 "output_config.format.schema: For 'number' type, properties maximum, minimum are not
      supported". El `{}` ya no aparece;
    - sonda `minimum`/`maximum`: HTTP 400 con el mismo mensaje;
    - sonda de propiedad opcional: OK, `stop_reason=end_turn`;
    - sonda de `description`: OK, `stop_reason=end_turn`.

    Por eso `confidence` pierde `ge`/`le` en `LlmAnalysis`, y el rango 0–1 lo comprueba un `AfterValidator` que no
    aparece en el esquema. El prompt ya dice "a number from 0 to 1". El test que recorre el esquema falla también si
    un `number`, `integer` o `string` lleva `minimum`, `maximum`, `exclusiveMinimum`, `exclusiveMaximum`,
    `multipleOf`, `minLength` o `maxLength`. `Analysis` en `contracts.py` conserva su `ge`/`le`: el contrato público
    no cambia.

    Resultado: el esquema funciona de punta a punta con Haiku 5.5. El owner hizo una corrida de `dirty-1k` con la
    imagen de esta rama:
    - lote `COMPLETED`: 1000 leídas, 950 directas, 27 autocorregidas, 23 en cuarentena, 45 llamadas a la IA;
    - ningún 400 ni ningún `bad_request`: `ai_call_log` no tiene `HTTP_ERROR 400`;
    - política y verificación sin rechazos; STOP CHECK 0.

    Los demás hallazgos de esa corrida van a la entrada de B7. | Reversible: sí | Aprobado por: owner.
- Riesgos: la propiedad opcional y la `description` pasaron la comprobación manual con Haiku 5.5, y el esquema
  completo funcionó en la corrida de `dirty-1k`. No queda ningún riesgo conocido del esquema.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `ai-service/app/prompts/triage_v1.md`
  (solo el bloque del esquema; todavía no está en `main`), 🟠 `docs/CHANGELOG.md`.

## Sprint 5 — Prueba manual con LLM real (2026-11-22)
- Rama `chore/sprint-5-real-llm-trial`, la séptima y última del plan del Sprint 5 (`07` l.127, NFR-11, AC-20.4 sin
  la matriz). El owner ejecutó las corridas con su `.env` sobre `dirty-1k` completo, subido desde `data/samples/`
  (solo lectura). Aquí van solo agregados operativos (S5-15), sin comparar con `labels.csv`.
  - Sin cambios de código ni de `triage_v1.md`: la condición para ajustar INVALID_TYPE no se dio.
  - La prueba queda cerrada sin una tercera corrida.
- Aprobación del owner: "Apruebo B7 chore/sprint-5-real-llm-trial: sonda de dirty-1k completo con Ollama qwen2.5:3b
  y, si no cumple S5-16, con Haiku; latencia desde ai_call_log solo con SUCCESS, INVALID_RESPONSE y TIMEOUT,
  CIRCUIT_OPEN aparte; hallazgos solo en docs/CHANGELOG.md; ajustes de triage_v1.md solo por señales de contrato y
  política, cada uno con su propia frase, dentro de 3 h, incluido el de INVALID_TYPE si la sonda lo muestra; con las
  decisiones D256 a D261."
- Corrida 1, Ollama `qwen2.5:3b` (`openai_compatible`, solo CPU, `OLLAMA_CONTEXT_LENGTH=8192`, confirmado con
  `ollama ps`):
  - Lote `COMPLETED` en 201 s.
  - 10 llamadas con `504 LLM_TIMEOUT` (el timeout por llamada de 20 s), 40 `CIRCUIT_OPEN` y 50 registros en
    `AI_UNAVAILABLE`.
  - STOP CHECK 0.
  - **No pasa S5-16**, porque se abrió el circuito.
  - El prompt ronda los 8k tokens de entrada (medido con Haiku, abajo), muy cerca de los 8192 de contexto
    configurados. Con Ollama no hubo respuestas de las que medir tokens, así que no está verificado si su
    tokenizador trunca el prompt; el supuesto de `04` §9 sigue sin verificar.
- Corrida 2, Haiku 5.5 (`anthropic`): las diez llamadas con IA dieron `400` porque la API rechazó el esquema de
  salida (el subesquema `{}` de `JsonValue`), y el resultado fue 40 `CIRCUIT_OPEN`, 50 `AI_UNAVAILABLE` y STOP CHECK 0,
  sin coste. Fue la señal de parada de B7, que se corrigió en #64 (D262–D266).
- Corrida 3, Haiku 5.5 con #64 (`LLM_MAX_OUTPUT_TOKENS=1024`, timeouts sin tocar). Datos de AC-20.4 sin la matriz:
  - proveedor `anthropic`, modelo `claude-haiku-5-5`, prompt `triage_v1`;
  - lote `COMPLETED` en 187,5 s: 1000 leídas, 950 directas, 27 autocorregidas, 23 en cuarentena;
  - 45 solicitudes a la IA sin caché y 5 `CACHE_HIT`. En `ai_call_log`: 42 `SUCCESS` y 3 `HTTP_ERROR 502
    LLM_INVALID_OUTPUT`;
  - 51 llamadas al LLM (`llmCalls` medio 1,07): 39 primeras correctas, 6 primeras cortadas por `max_tokens`, 3
    reparaciones correctas y 3 reparaciones cortadas por `max_tokens`;
  - tokens: 8317 de entrada y 553 de salida de media por solicitud; en total, 349 304 de entrada y 23 229 de salida;
  - S5-16: n 45, p50 3437 ms, p95 10395 ms, sin `CIRCUIT_OPEN`. **Pasa.** La latencia por llamada al LLM, en
    `llm_call`, fue p50 3676 ms, p95 5469 ms y máximo 6070 ms;
  - cuarentena: 20 `AI_REVIEW_REQUIRED` y 3 `AI_INVALID_RESPONSE`. Sin rechazos de política ni de verificación;
  - correcciones aplicadas:

    | Campo | Operación | Correcciones |
    |---|---|---|
    | `unit_price` | `PARSE_NUMBER` | 6 |
    | `invoice_date` | `PARSE_DATE` | 6 |
    | `customer_id` | `NULLIFY_TOKEN` | 3 |
    | `customer_id` | `PARSE_NUMBER` | 3 |
    | `country` | `MAP_TO_ENUM` | 3 |
    | `country` | `NORMALIZE_CASE` | 3 |
    | `invoice_no` | `TRIM` | 2 |
    | `stock_code` | `TRIM` | 1 |

  - STOP CHECK 0. La revisión manual del owner de 10 correcciones dio que todas salen de su operación;
  - INVALID_TYPE siempre como `NEEDS_HUMAN_REVIEW` (1 `HIGH` y 1 `MEDIUM`), así que no hubo ajuste del prompt.
- Costo (NFR-11): 0,06 USD en la corrida 3, según el owner. La fórmula es
  `costo ≈ in_sum × precio_entrada + out_sum × precio_salida`, con 349 304 tokens de entrada y 23 229 de salida; el
  precio por millón no se anota. Con Ollama el costo es 0.
- Decisión S5-16: **Haiku 5.5 es el proveedor de la corrida de evaluación del Sprint 7.** Ollama `qwen2.5:3b` en CPU
  no cabe en la configuración real (plazo de 25 s, umbral de llamada lenta de 20 s).
- Hallazgos:
  - 9 de las 51 llamadas se cortaron por `max_tokens` con `LLM_MAX_OUTPUT_TOKENS=1024`, y 3 de ellas acabaron en
    `AI_INVALID_RESPONSE` porque también se cortó la reparación. **Recomendación: 2048 para la corrida de evaluación
    del Sprint 7.** Los datos no permiten distinguir si el razonamiento por defecto del modelo contribuye (D253).
  - La entrada media es de 8317 tokens por solicitud, por encima de lo estimado ("del orden de miles", `03` NFR-11).
    Es la parte principal del costo, y deja a Ollama sin margen con un contexto de 8192.
  - La consulta S5-16 del plan solo contaba `SUCCESS`, `INVALID_RESPONSE` y `TIMEOUT`, y se dejaba fuera los
    `HTTP_ERROR`: los timeouts de `ai-service` llegan al pipeline como `HTTP_ERROR 504`. El owner usó
    `outcome NOT IN ('CACHE_HIT', 'CIRCUIT_OPEN')`.
  - No hubo ningún `refusal` ni ningún `bad_request` en la corrida 3.
- Decisiones:
  - D256: la sonda es `dirty-1k` completo, sin comparar con las etiquetas. El reporte de AC-20.4 con la matriz
    `defect_type × outcome` sigue siendo del Sprint 7. | Reversible: sí | Aprobado por: owner.
  - D257: la latencia de S5-16 sale de `ai_call_log`, que es lo que ve el circuit breaker; la de `llm_call` sirve de
    contraste. Con circuito abierto el proveedor no pasa, y los timeouts no se tocan para la sonda. Se cuentan todos
    los resultados salvo `CACHE_HIT` y `CIRCUIT_OPEN`. | Reversible: sí | Aprobado por: owner.
  - D258: Ollama escucha en `172.17.0.1` (docker0) y no en `0.0.0.0`, con `OLLAMA_CONTEXT_LENGTH=8192`.
    | Reversible: sí | Aprobado por: owner.
  - D259: Haiku solo si Ollama no cumple S5-16, con el límite de gasto puesto antes y sin tocar los topes.
    | Reversible: sí | Aprobado por: owner.
  - D260: el prompt solo se ajusta por señales de contrato y política, con una frase por cambio y dentro de 3 h. No
    hizo falta ninguno. | Reversible: sí | Aprobado por: owner.
  - D261: los hallazgos van solo a este CHANGELOG (S5-15); nada en `reports/`. | Reversible: sí
    | Aprobado por: owner.
- Pendiente para `docs/sprint-5-close`:
  - el diagrama de `04` l.176;
  - la nota de `ANTHROPIC_BASE_URL` en `04` §9;
  - el supuesto de contexto de Ollama en `04` §9, que sigue sin verificar;
  - la casilla 49 de l.1812;
  - `04` §9 marcado como verificado.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`.

## Sprint 5 — Cierre (2026-11-22)
- Hecho (`07` §6): las siete ramas del plan y un fix, todas con la CI de `dev` en verde.
  - #58 prompt `triage_v1` (FR-08); #59 plazo, reintento y reparación (NFR-07); #60 tope diario `LLM_MAX_CALLS_PER_DAY`
    (AC-08.8); #61 redacción de lo que viaja a la IA (FR-07, NFR-15); #62 `openai_compatible` (FR-17, AC-17.4); #63
    `anthropic` (FR-17); #64 esquema de salida concreto para structured outputs (FR-17); #65 prueba manual con LLM
    real (NFR-11, S5-16).
- Entregables (`07` l.130): el proveedor se cambia solo por `.env`, y `04` §9 queda verificada con la prueba de B7.
- Recortado: nada en este sprint.
- Decisiones nuevas que piden ADR: ninguna. Los dos proveedores son "nuevos proveedores LLM detrás de la interfaz"
  (`09` l.167), y `openai` y `anthropic` son bibliotecas, no dependencias de infraestructura. El esquema concreto de
  #64 endurece la frontera LLM → `ai-service` sin cambiar el contrato con el pipeline.
- Horas reales (mismo método que los cierres anteriores: días con actividad en git desde `v0.4` × 2,5 h): 4 días (18,
  19, 20 y 22 de noviembre), ≈ 10 h, frente a las 9–12 h de `07` l.118. Acumulado S1-S5: ≈ 92,5 h.
- Punto de control del Sprint 6 (`07` l.191: "`v0.6` sin etiquetar, o horas acumuladas > 60 h"): por horas ya se
  cumple (≈ 92,5 h). La decisión sobre FR-05 queda para el owner al cerrar el Sprint 6; un agente no recorta (`07` l.194).
- Publicación de `triage_v1`. Decisión del owner (2026-11-22): "Publico triage_v1: a partir del merge de dev a main es
  🔴 y cualquier cambio del prompt será triage_v2 (09 l.64, 09 l.192)."
- Correcciones: la línea del cierre del Sprint 4 que atribuía la casilla 49 de `docs/08` al Sprint 5 (es del Sprint 7);
  el diagrama de `04` l.176; y en `04` §9, la nota de `ANTHROPIC_BASE_URL`, el supuesto de contexto de Ollama (no
  verificable en la prueba) y la marca de verificada.
- Decisión del owner (2026-11-22): "Apruebo docs/sprint-5-close: la entrada "Sprint 5 — Cierre" en docs/CHANGELOG.md con las ramas #58 a #65, nada
  recortado, ninguna decisión que pida ADR, horas reales de 4 días (18, 19, 20 y 22 de noviembre) ≈ 10 h, el punto de
  control de 07 l.191 para decidir al cerrar el Sprint 6 y mi frase de publicación de triage_v1; la corrección de la
  casilla 49 en el cierre del Sprint 4; en docs/04 el diagrama de l.176, las notas de ANTHROPIC_BASE_URL y del contexto
  de Ollama en §9 y §9 marcada como verificada; y el cambio de la sección Status del README.md."
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`, 🟠
  `docs/04-arquitectura.md`. `README.md` (sección Status), nombrado en la frase.

## Sprint 6 — Endpoint de métricas (2026-11-24)
- Rama `feat/FR-15-metrics-summary`, la primera del plan del Sprint 6 (`07` l.136; FR-15, AC-15.1 a AC-15.6). Nuevo
  `GET /api/v1/metrics/summary?batchId=&from=&to=` con la forma de `06` B.3, documentado en OpenAPI con su ejemplo,
  el 400 y el 404 (D269).
  - `06` B.3 recoge como viñetas las reglas de P1 a P5 que decidió el owner en el plan del sprint:
    - el alcance, con `COMPLETED` sin `batchId` y cualquier estado con él;
    - `RECEIVED` contado en `running`;
    - la latencia sin `CACHE_HIT` ni `CIRCUIT_OPEN`;
    - las tasas a 0 con `read = 0`;
    - las claves siempre presentes;
    - el 404 y el 400.

    No cambia la forma de la respuesta ni hay códigos de error nuevos.
  - Sin migraciones: los índices de V2 bastan. La medida del test de rendimiento (abajo) lo confirma.
- Aprobación del owner (2026-11-24): "Apruebo la rama feat/FR-15-metrics-summary: GET /api/v1/metrics/summary según
  06 B.3 con el alcance de P1 a P5, registros desde COUNT(*) y read desde read_count, ai.calls con SPENDS_BUDGET, una
  transacción REPEATABLE READ de solo lectura, el cambio de BATCH_VIEW a SPENDS_BUDGET, los tests de coherencia con
  lotes FAILED y RUNNING, el job real y el rendimiento con 100k registros, las inyecciones I1 a I8, y los cambios 🟠 en
  docs/06 B.3 (solo las reglas de P1 a P5 como viñetas) y docs/CHANGELOG.md, con las decisiones D272 a D279."
- Decisiones:
  - D272: `loadedDirect`, `autoCorrected` y `quarantined` salen de `COUNT(*)` sobre `sales_transaction` y
    `quarantine_record`, y `read`, de `read_count`, la única fuente que tiene (AC-15.4). | Reversible: sí
    | Aprobado por: owner.
  - D273: cada respuesta se calcula en una transacción `REPEATABLE READ` de solo lectura, una sola instantánea. Así
    las sumas de `06` B.3 cuadran dentro de una misma respuesta aunque un lote esté guardando chunks entre una
    consulta y otra.

    No tiene test de concurrencia: para provocar un commit entre dos consultas haría falta intercalar hilos con
    esperas, y el test sería frágil y lento. Se apoya en la garantía documentada de PostgreSQL (todas las consultas
    de una transacción `REPEATABLE READ` ven la misma instantánea) y en que el método es el único punto de entrada
    del endpoint. | Reversible: sí | Aprobado por: owner.
  - D274: los filtros se combinan con AND; `batchId` incluye cualquier estado; un `batchId` inexistente da
    `404 BATCH_NOT_FOUND`. | Reversible: sí | Aprobado por: owner.
  - D275: las latencias van en milisegundos enteros (`Math.round`), el p95 con `percentile_cont(0.95)`, y ambas son
    `null` si no hay llamadas elegibles. | Reversible: sí | Aprobado por: owner.
  - D276: todas las claves de los mapas aparecen siempre, en el orden de su catálogo: los enum de severidad, motivo y
    operación, y los campos de `SchemaDefinition`. | Reversible: sí | Aprobado por: owner.
  - D277: `BATCH_VIEW` usa la constante `AiCallLogRepository.SPENDS_BUDGET` en lugar de su copia literal (D271).
    | Reversible: sí | Aprobado por: owner.
  - D278: los tests de coherencia siembran sus lotes en una ventana propia de 2001, porque el PostgreSQL de
    Testcontainers es compartido por toda la suite. Los valores esperados se escriben a mano desde lo sembrado. Un
    test aparte pasa un CSV por el job real y compara las métricas del lote con su detalle (B.2). | Reversible: sí
    | Aprobado por: owner.
  - D279: AC-15.5 siembra 100 000 registros con `generate_series` una vez por clase, hace `ANALYZE` (lo que
    autovacuum hace solo tras una carga) y los borra al terminar. Mide la mediana de 3 llamadas, tras un
    calentamiento, para el alcance global, una ventana y un lote. | Reversible: sí | Aprobado por: owner.
- Medida de AC-15.5 en local, con 100 000 registros: alcance global 38 ms, ventana 36 ms, un lote 46 ms; el umbral es
  1 s. El test añade unos 3 s a la suite completa, porque el contexto de Spring ya está en caché.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/06-contrato-api.md` (B.3, solo
  viñetas nuevas), 🟠 `docs/CHANGELOG.md`.

## Sprint 6 — Documentación OpenAPI (2026-11-29)
- Rama `feat/FR-18-openapi`, la segunda del plan del Sprint 6 (`07` l.140, la parte de FR-18; AC-18.1 a AC-18.4).
  Descripciones, ejemplos de request y de response y errores documentados con ejemplo en todos los endpoints de los
  dos servicios.
  - `ai-service`:
    - `/v1/triage` lleva un ejemplo de request, otro de 200 y uno por cada código de A.5, con los textos que escribe
      `app/api/errors.py`;
    - `/health` y `/v1/info` llevan su ejemplo de 200;
    - los ejemplos usan el mock (`mock`, `mock-rules-v1`), nunca un modelo real.
  - `pipeline-service`:
    - `POST /ingestions` documenta 202, 400, 409, 413, 415 y 500, con ejemplos de `06` B.1;
    - `GET /ingestions/{id}` y `GET /ingestions` documentan 200, 400 y 404, con ejemplos de B.2 y B.2 bis;
    - `GET /metrics/summary` gana el ejemplo de 404 que le faltaba.
  - `contracts/ai-service.openapi.json` se regenera. Solo cambia `paths`. Medido:
    - `components` es idéntico antes y después;
    - `paths` es igual quitando `description`, `summary`, `example` y `examples`.

    No cambia ningún esquema.
- Aprobación del owner (2026-11-29): "Apruebo la rama feat/FR-18-openapi: ejemplos y descripciones a nivel de path en
  los dos servicios (triage, health e info en ai-service; ingestions en pipeline-service), los ejemplos de triage como
  copias sincronizadas con contracts/fixtures, springdoc.show-actuator activado, los tests de documentación de cada
  servicio, las inyecciones I1 a I5, y los cambios 🟠 en contracts/ai-service.openapi.json (solo paths: descripciones
  y ejemplos; components sin cambios) y docs/CHANGELOG.md, con las decisiones D280 a D283." Con dos notas del owner:
  - ningún nombre de modelo real en los ejemplos, con un test e inyección I6;
  - `/actuator/health` documentado como el resto (AC-18.3).
- Decisiones:
  - D280: los ejemplos van solo en `paths`, nunca en los modelos, así que `components/schemas` no cambia y
    `OpenApiShape`, que valida contra él en los tests del pipeline, sigue igual. Un test exige que `components` no
    tenga `example` ni `examples`. | Reversible: sí | Aprobado por: owner.
  - D281: los ejemplos de triage son copias de `contracts/fixtures/` (la imagen no incluye `contracts/`). Un test
    exige que los ejemplos **servidos** sean iguales a las fixtures, `null` incluidos.

    Hallazgo: FastAPI genera la spec con `exclude_none` y borraba los `null` de los ejemplos. El ejemplo de 200
    perdía campos obligatorios como `suggestedHumanAction` y no validaba contra `TriageResponse`. `create_app`
    envuelve `app.openapi` para devolver los dos ejemplos de triage tal cual (`with_null_examples`); son los únicos
    con `null`. El archivo exportado sigue siendo exactamente lo que sirve `/openapi.json`. | Reversible: sí
    | Aprobado por: owner.
  - D282: `springdoc.show-actuator: true`. `/actuator/health`, que está en la tabla de la Parte B, recibe en un
    `OpenApiCustomizer` su descripción y ejemplos de 200 (`UP`) y 503 (`DOWN`). `/actuator/info` y
    `/actuator/metrics` quedan con la documentación genérica de springdoc. La rama de NFR-09 actualizará el ejemplo
    de health cuando añada el indicador de IA. | Reversible: sí | Aprobado por: owner.
  - D283: un test de documentación por servicio (`test_openapi_docs.py` y `OpenApiDocumentationTest`). Exige
    descripción, un ejemplo en cada respuesta declarada y, en el pipeline, que cada ejemplo sea un objeto JSON y que
    ningún contenido quede como `*/*`. Obliga a las ramas siguientes (D269). | Reversible: sí | Aprobado por: owner.
- `app/api/examples.py` lleva un `# ruff: noqa: E501` de archivo: los textos de las fixtures se copian literalmente
  y no se pueden partir.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `contracts/ai-service.openapi.json` (solo
  `paths`), 🟠 `docs/CHANGELOG.md`.

## Sprint 6 — Observabilidad (2026-11-29)
- Rama `feat/NFR-09-observability`, la tercera del plan del Sprint 6 (`07` l.140, la parte de NFR-09). Los cuatro
  medidores de `03` NFR-09 con el registro por defecto de Spring Boot (`/actuator/metrics`) y el indicador de salud
  de la IA. Sin Prometheus, sin Grafana, sin dependencias nuevas y sin stubs (X-01..X-17).
  - `pipemend.records.processed{outcome=direct|auto_corrected|quarantined}` y `pipemend.quarantine{reason=...}`.
  - `pipemend.ai.triage.latency{outcome=success|error|cache_hit}`. El tag `error` incluye `CIRCUIT_OPEN`, con
    latencias de casi 0 ms, porque NFR-09 solo admite esos tres valores. Lo mismo vale para `TIMEOUT`,
    `UNAVAILABLE`, `INVALID_RESPONSE` y `HTTP_ERROR`.
  - `pipemend.batch.duration`.
  - El componente `aiService` de `/actuator/health`.
  - `03` NFR-09 recoge P8 en una frase: el indicador informa `UNKNOWN` y nunca `DOWN`.
- Aprobación del owner (2026-11-29): "Apruebo la rama feat/NFR-09-observability: los cuatro medidores de NFR-09 con el
  registro por defecto de Spring Boot (contadores de registros y cuarentena incrementados en afterCommit desde un
  ItemWriteListener, latencia de IA en AiCallLogRepository.save, duración del lote en BatchStatusListener), el
  AiServiceHealthIndicator que informa UNKNOWN y nunca DOWN, con timeouts de 1 s, el ejemplo de /actuator/health con
  aiService, los tests de commit y rollback, del job real y de P8, la aserción nueva en OpenApiDocumentationTest, las
  inyecciones I1 a I6, y los cambios 🟠 en docs/03 NFR-09 (una frase con P8) y docs/CHANGELOG.md, con las decisiones
  D284 a D288." Con tres precisiones del owner:
  - el timer registra el `latency_ms` de la fila, con test de la suma e inyección I7;
  - la nota de `CIRCUIT_OPEN`, arriba;
  - el indicador no muestra mensajes de excepción ni cuerpos.
- Decisiones:
  - D284: los contadores de registros y de cuarentena están en `RecordMetricsListener`, un `ItemWriteListener` del
    paso de chunks. Su `afterWrite` todavía corre dentro de la transacción del chunk y registra una
    `TransactionSynchronization` que solo incrementa en `afterCommit`: un chunk que hace rollback no cuenta nada.
    `ProcessedRecordWriter` no cambia. | Reversible: sí | Aprobado por: owner.
  - D285: el timer de latencia se registra en `AiCallLogRepository.save`, después de escribir la fila, con su
    `latency_ms`: la latencia de la llamada, no lo que tarda el insert. Es el único punto por el que pasan todas las
    llamadas lógicas, en su propia transacción, así que el timer cuenta lo mismo que `ai_call_log`. El constructor de
    `HttpAiTriageClient`, que construyen 6 tests, no cambia. | Reversible: sí | Aprobado por: owner.
  - D286: `pipemend.batch.duration` se registra en `BatchStatusListener.afterJob`, desde el `startTime` del job, para
    todo job que termina (`COMPLETED` o `FAILED`) y sin tags. | Reversible: sí | Aprobado por: owner.
  - D287: `AiServiceHealthIndicator` (`aiService`):
    - hace `GET /health` a `ai-service` con 1 s de conexión y 1 s de lectura, por debajo de los 3 s de timeout del
      healthcheck de compose;
    - `ok` da `UP`; `degraded`, una respuesta de error, un estado desconocido o una IA inaccesible dan `UNKNOWN`;
      nunca `DOWN`;
    - en los detalles solo van `status` (`ok`, `degraded` o `unexpected answer`), `provider` o un `reason` fijo, sin
      mensajes de excepción ni cuerpos;
    - solo se consulta cuando alguien pide `/actuator/health`, así que no bloquea el arranque.
    - el bean se llama `aiServiceHealthIndicator` y Boot le quita el sufijo, así que el componente se llama
      `aiService`. Un nombre explícito `aiService` chocaba con el bean del contenedor de AC-20.3, que dejaba de
      arrancar; se vio en la primera corrida completa y se corrigió sin tocar el test.

    El ejemplo de OpenAPI de `/actuator/health` gana `aiService` y un segundo ejemplo de 200, con la IA caída y el
    pipeline `UP`. | Reversible: sí | Aprobado por: owner.
  - D288: las métricas viven en memoria, en el registro por defecto de Boot, y se reinician al reiniciar el servicio.
    La fuente de verdad de las cifras sigue siendo FR-15 (AC-15.4). | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian:
  - `OpenApiDocumentationTest` (de la rama de FR-18): una aserción más, que los ejemplos de 200 de
    `/actuator/health` incluyan `aiService` en `UP` y en `UNKNOWN`.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/03-requisitos-no-funcionales.md`
  (NFR-09, una frase), 🟠 `docs/CHANGELOG.md`.

## Sprint 6 — Detalle de cuarentena (2026-11-29)
- Rama `feat/FR-16-quarantine-detail`, la primera de los tres PRs de FR-16 (`07` l.136; FR-16, AC-16.2). Nuevo
  `GET /api/v1/quarantine/{id}` con la forma de `06` B.4, documentado en OpenAPI con su 200, su 400 y su 404.
  - `06` B.4 recoge dos viñetas: las columnas `jsonb` se devuelven tal como están guardadas, y los errores.
  - `404 QUARANTINE_NOT_FOUND` es un código nuevo, del endpoint nuevo; no cambia ningún código existente.
- Aprobación del owner (2026-11-29): "Apruebo FR-16 en tres PRs (D289): 4a feat/FR-16-quarantine-detail (AC-16.2 con
  404 QUARANTINE_NOT_FOUND), 4b feat/FR-16-corrections (AC-16.3) y 4c feat/FR-16-quarantine-list (AC-16.1), con el
  elemento y el orden de P6, los filtros de P7, el 404 BATCH_NOT_FOUND para un batchId inexistente en las listas,
  PageResponse compartido, las listas sobre lotes de cualquier estado, los tests e inyecciones del plan, la ampliación
  de la lista de operaciones en OpenApiDocumentationTest, y los cambios 🟠 en docs/06 B.4 y B.5 y docs/CHANGELOG.md,
  con las decisiones D289 a D297." Con cuatro precisiones del owner: cada PR trae su informe, su entrada aquí y solo
  los cambios de `06` que entrega; un test de `confidence` 1.000 y 0.000 en 4b; parar si un test de FR-14 tuviera que
  cambiar por D296; parar si un PR pasa de ~400 líneas fuera de tests.
- Decisiones:
  - D289: FR-16 en tres PRs del mismo FR, en este orden: 4a (AC-16.2), 4b (AC-16.3) y 4c (AC-16.1). Primero lo que
    no se recorta (`07` l.180); en uno solo serían unas 620 líneas fuera de tests, por encima de `09` l.87.
    | Reversible: sí | Aprobado por: owner.
  - D293: en `GET /api/v1/quarantine/{id}`, un `id` que no es un número da `400 INVALID_PARAMETER` y uno que no
    existe, incluidos 0 y los negativos, `404 QUARANTINE_NOT_FOUND`. | Reversible: sí | Aprobado por: owner.
  - D294: las columnas `jsonb` se devuelven como árbol JSON tal como están guardadas, y `null` si la columna es nula.
    `rawPayload` sale sin redactar, como dice `05` §3.3. | Reversible: sí | Aprobado por: owner.
  - D290 a D292 y D295 a D297 entran con 4b y 4c.
- Tests existentes que cambian:
  - `OpenApiDocumentationTest`: la lista de operaciones exigidas gana `get /api/v1/quarantine/{id}`.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/06-contrato-api.md` (B.4, dos
  viñetas), 🟠 `docs/CHANGELOG.md`.

## Sprint 6 — Aislamiento de ObservabilityJobTest (2026-11-29)
- Rama `fix/NFR-09-observability-test-isolation`. `ObservabilityJobTest` (de la rama de NFR-09) esperaba a que no
  quedara ningún lote `RECEIVED` o `RUNNING` en la base compartida. Otros tests (por ejemplo
  `MetricsSummaryEndpointTest`) siembran lotes `RUNNING` que ningún job termina, así que fallaba por timeout cuando
  corría después de ellos. El orden de las clases cambia entre corridas, y el CI de `dev` salió verde por suerte.
  - Ahora tiene su propio contexto de Spring (una propiedad propia en `@SpringBootTest`, que nada lee), con su propio
    registro de métricas, y espera a que no haya ninguna ejecución de `ingestionJob` en curso, no a filas de
    `ingestion_batch`. Espera lo mismo antes de la foto final, porque la fecha de fin del job se escribe después de
    `afterJob`, que registra la duración.
  - La reconciliación de arranque del contexto nuevo lanza los lotes `RECEIVED` que dejaron otros tests, y esos
    jobs escriben en el registro nuevo (D286). Sus ejecuciones existen desde que la reconciliación termina, antes de
    que corra el test, así que la foto inicial espera a que acaben. Los lotes `RUNNING` sembrados no tienen
    ejecución y no entran en la condición.
  - Las aserciones no cambian: deltas exactos, incluido `batches = 1`. No cambia código de producción.
- Aprobación del owner (2026-11-29): "Apruebo la rama fix/NFR-09-observability-test-isolation desde dev: cambiar el
  test existente ObservabilityJobTest para que tenga su propio contexto de Spring (una propiedad propia en
  @SpringBootTest), con su propio registro de métricas, y sustituir la espera global sobre ingestion_batch, sin
  debilitar ninguna aserción, con una entrada en docs/CHANGELOG.md."
- Tests existentes que cambian:
  - `ObservabilityJobTest`: su contexto y sus esperas; las aserciones quedan iguales.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`.

## Sprint 6 — Lista de correcciones (2026-11-29)
- Rama `feat/FR-16-corrections`, el segundo de los tres PRs de FR-16 (`07` l.136; FR-16, AC-16.3). Nuevo
  `GET /api/v1/corrections?batchId=&field=&operation=&page=&size=` con elementos de la forma de `06` B.5,
  documentado en OpenAPI con su 200, su 400 y su 404.
  - `06` B.5 recoge tres viñetas: la lista y su orden, los filtros y sus errores, y `confidence` sin ceros finales.
  - No hay códigos nuevos: usa `INVALID_PARAMETER` y `BATCH_NOT_FOUND`.
- Aprobación del owner (2026-11-29): la frase de FR-16 de la entrada "Detalle de cuarentena", con sus cuatro
  precisiones.
- Decisiones:
  - D290: la lista de correcciones se ordena por `id` ascendente (P6). | Reversible: sí | Aprobado por: owner.
  - D291: `field` se valida contra los campos canónicos del `SchemaDefinition` cargado, no contra una lista escrita
    a mano, y `operation` contra las 6 operaciones; se distinguen mayúsculas, y otro valor da
    `400 INVALID_PARAMETER` (P7). | Reversible: sí | Aprobado por: owner.
  - D292: un `batchId` que no existe da `404 BATCH_NOT_FOUND`, como en B.3, no una página vacía.
    | Reversible: sí | Aprobado por: owner.
  - D295: `confidence` (`numeric(4,3)`) se escribe sin ceros finales (`stripTrailingZeros`): `0.97`, `1` y `0`, sin
    notación científica, con test de 1.000 y 0.000. | Reversible: sí | Aprobado por: owner.
  - D296: la comprobación de `page` y `size` y el cálculo de `totalPages` pasan a `PageResponse` y los comparten la
    lista de lotes y la de correcciones. Ningún test de FR-14 cambia. | Reversible: sí | Aprobado por: owner.
  - D297: la lista incluye correcciones de lotes en cualquier estado; el alcance de solo `COMPLETED` de B.3 es para
    los agregados. | Reversible: sí | Aprobado por: owner.
  - `salesTransactionId` sale de un `JOIN` por `(batch_id, source_row_number)` (`05` §3.4).
- Tests existentes que cambian:
  - `OpenApiDocumentationTest`: la lista de operaciones exigidas gana `get /api/v1/corrections`.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/06-contrato-api.md` (B.5, tres
  viñetas), 🟠 `docs/CHANGELOG.md`.

## Sprint 6 — Lista de cuarentena (2026-11-29)
- Rama `feat/FR-16-quarantine-list`, el último de los tres PRs de FR-16 (`07` l.136; FR-16, AC-16.1). Nuevo
  `GET /api/v1/quarantine?batchId=&severity=&reason=&status=&page=&size=`, documentado en OpenAPI con su 200, su 400
  y su 404.
  - `06` B.4 recoge dos viñetas: el elemento, el alcance y el orden de la lista, y los filtros con sus errores.
  - No hay códigos nuevos: usa `INVALID_PARAMETER` y `BATCH_NOT_FOUND`.
- Aprobación del owner (2026-11-29): la frase de FR-16 de la entrada "Detalle de cuarentena", con sus cuatro
  precisiones.
- Decisiones:
  - D290: el elemento lleva `id`, `batchId`, `sourceRowNumber`, `status`, `quarantineReason`, `maxSeverity`,
    `summary` y `createdAt`, sin las columnas `jsonb`, y la lista se ordena por `id` ascendente (P6).
    | Reversible: sí | Aprobado por: owner.
  - D291: `severity`, `reason` y `status` se validan contra sus valores (las severidades y los motivos salen de los
    enums del código, `UNCLASSIFIED` = `max_severity IS NULL`); se distinguen mayúsculas, y otro valor da
    `400 INVALID_PARAMETER` (P7). | Reversible: sí | Aprobado por: owner.
  - D292: un `batchId` que no existe da `404 BATCH_NOT_FOUND`, como en B.3. | Reversible: sí | Aprobado por: owner.
  - D296: la paginación usa `PageResponse.check` y `PageResponse.of`, como las otras dos listas.
    | Reversible: sí | Aprobado por: owner.
  - D297: la lista incluye registros de lotes en cualquier estado. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian:
  - `OpenApiDocumentationTest`: la lista de operaciones exigidas gana `get /api/v1/quarantine`.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/06-contrato-api.md` (B.4, dos
  viñetas), 🟠 `docs/CHANGELOG.md`.

## Sprint 6 — Muestras empaquetadas (2026-11-29)
- Rama `feat/FR-03-samples` (`07` l.136; FR-03, AC-03.1 a AC-03.4). Nuevos `GET /api/v1/ingestions/samples` y
  `POST /api/v1/ingestions/samples/{sampleName}`, que reutiliza `IngestionService` tal cual, documentados en OpenAPI.
  - `06` recoge la nueva sección B.6: la forma del listado (P11), el nombre exacto y `404 SAMPLE_NOT_FOUND`.
  - `SAMPLE_NOT_FOUND` es un código de un endpoint nuevo; no cambia nada de lo existente.
  - P10 opción (a): la imagen de `pipeline-service` se construye desde la raíz del repo y lleva las muestras en
    `/app/samples`. El `.dockerignore` raíz es una lista de permitidos y se borra `pipeline-service/.dockerignore`.
  - AC-03.3 queda parcial: `dirty-1k.json` llega con FR-19, si entra.
  - `scripts/demo.sh` y su manejo del `409` (AC-03.4) quedan para su tarea (`07` l.161).
- Aprobación del owner (2026-11-29): "Apruebo la rama 5 feat/FR-03-samples (AC-03.1 a AC-03.4): GET
  /api/v1/ingestions/samples con la forma de P11 y POST /api/v1/ingestions/samples/{sampleName} reutilizando
  IngestionService, con 404 SAMPLE_NOT_FOUND documentado en docs/06 B.6; P10 opción (a) con el contexto de build en la
  raíz, el cambio 🟠 del build de pipeline-service en docker-compose.yml, el Dockerfile del pipeline, el .dockerignore
  raíz como lista de permitidos y el borrado de pipeline-service/.dockerignore; las etiquetas fuera de la imagen; el
  test DockerBuildContextTest de que .env no entra en la imagen con sus inyecciones; la ampliación de la lista de
  operaciones en OpenApiDocumentationTest; los cambios 🟠 en docs/06 y docs/CHANGELOG.md; con las decisiones D298 a
  D304." Precisiones: un WARN al arrancar si falta el directorio de muestras, y la verificación obligatoria con el
  build real y una prueba de humo.
- Aprobación del owner (2026-11-29): "Apruebo cambiar en OpenApiDocumentationTest.assertDocumented la comprobación de
  que cada ejemplo es un objeto JSON para que acepte también un array no vacío cuyos elementos sean todos objetos,
  para el listado de muestras de P11 en feat/FR-03-samples."
- Decisiones:
  - D298: contexto de build en la raíz, `.dockerignore` raíz como lista de permitidos, sin
    `pipeline-service/.dockerignore`. | Reversible: sí | Aprobado por: owner.
  - D299: los `*.labels.csv` no entran en la imagen y el listado también los filtra. | Reversible: sí | Aprobado por:
    owner.
  - D300: el listado es un array sin paginar, ordenado por `name` (el nombre del archivo con su extensión).
    | Reversible: sí | Aprobado por: owner.
  - D301: `sampleName` se compara exactamente con el listado; nunca se construye una ruta con lo que llega.
    | Reversible: sí | Aprobado por: owner.
  - D302: el directorio es `pipemend.samples-dir` (`/app/samples`) en `application.yml`; si no existe, el listado sale
    vacío, el arranque no falla y se registra un WARN. | Reversible: sí | Aprobado por: owner.
  - D303: hasta FR-02 solo se listan archivos `.csv`. | Reversible: sí | Aprobado por: owner.
  - D304: `DockerBuildContextTest` exporta con `docker build --output` desde `FROM scratch` un contexto ficticio con
    el `.dockerignore` real; el `.env` del repo nunca entra en juego. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian:
  - `OpenApiDocumentationTest`: la lista de operaciones exigidas gana `get /api/v1/ingestions/samples` y
    `post /api/v1/ingestions/samples/{sampleName}`; `assertDocumented` acepta como ejemplo un objeto o un array no
    vacío de objetos, con su comentario ajustado. Inyección I7 en tres variantes (texto mal formado, array vacío,
    array con un elemento que no es objeto): las tres hacen fallar
    `ac_18_3_everyOperationOfTheApiHasADescriptionAndAnExamplePerResponse`.
- Cambio de configuración de test (aprobación del owner, 2026-11-29: "Apruebo cambiar PostgresTestConfiguration
  para que registre pipemend.samples-dir como directorio temporal por contexto, como pipemend.inbox-dir, y que
  SamplesEndpointTest use ese directorio sin un contexto de Spring propio, y además subir max_connections del
  contenedor de test a 200 con withCommand, en feat/FR-03-samples."):
  - Causa medida: con un contexto de Spring más (el primer `SamplesEndpointTest`), el PostgreSQL compartido de los
    tests respondió `FATAL: sorry, too many clients already` (SQL state 53300) en 3 de 13 suites completas, y
    `MigrationTest` cayó por ello. Cada contexto en caché mantiene su pool de 10 conexiones contra un solo contenedor.
  - `PostgresTestConfiguration` registra `pipemend.samples-dir` como directorio temporal por contexto, como
    `pipemend.inbox-dir`, y el contenedor arranca con `max_connections=200` (conserva el `fsync=off` por defecto del
    módulo). `SamplesEndpointTest` ya no crea un contexto propio.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docker-compose.yml` (el `build` de
  `pipeline-service`), 🟠 `docs/06-contrato-api.md` (B.6), 🟠 `docs/CHANGELOG.md`. `data/samples/**` no cambia: solo se
  copia a la imagen.

## Sprint 6 — Cierre (2026-12-02)
- Hecho (`07` §6): las siete ramas del plan y un fix, todas mergeadas en `dev`.
  - #68 `GET /api/v1/metrics/summary` (FR-15); #69 documentación OpenAPI (FR-18); #70 medidores de NFR-09 e
    indicador de salud de `ai-service`; #71 detalle de cuarentena (FR-16); #72 aislamiento de `ObservabilityJobTest`
    (NFR-09); #73 lista de correcciones (FR-16); #74 lista de cuarentena (FR-16); #75 muestras empaquetadas (FR-03).
- `v0.6` **no** es el "MVP completo (todos los Must)" de `07` §2 (corregido en `07` l.38 y l.42; el MVP completo pasa a
  ser `v0.7`): NFR-08 (Must) sigue pendiente en lo que toca al MDC
  del job del pipeline (`batchId` y `requestId` por llamada a la IA), que el plan del Sprint 7 recoge. `ai-service` y
  los headers `X-Request-Id`/`X-Batch-Id` ya existen.
- Recortado:
  - FR-02. Decisión del owner (2026-12-01): "Recorto FR-02 (lector JSON) según la línea de recorte de docs/07 §4:
    queda documentado como siguiente paso, y AC-03.3 queda sin dirty-1k.json."
  - FR-05. Decisión del owner (2026-12-01): "Aplico el punto de control de docs/07 §4 bis (más de 60 h acumuladas):
    recorto FR-05; su diseño queda en docs/02 y docs/06 como siguiente paso, y el Sprint 7 se dedica a evaluación y
    robustez."
  - Marcados también en `02` y `07` §4 los recortes de FR-22 y del endpoint de FR-21, con su fecha original
    (2026-11-12, "Sprint 4 — Registro de horas y punto de control del Sprint 2").
- Decisiones nuevas que piden ADR: ninguna. Recortar un Should siguiendo `07` §4 no cambia la arquitectura.
- Horas reales (mismo método que los cierres anteriores: días con actividad en git desde el cierre del Sprint 5 ×
  2,5 h): 3 días (28, 29 y 30 de noviembre), ≈ 7,5 h, frente a las 8–10 h de `07` l.22. El 29 probablemente se queda
  corto: tuvo siete merges en unas 20 h de reloj. Acumulado S1-S6: ≈ 100 h.
- Punto de control del fin del Sprint 6 (`07` l.191, "horas acumuladas > 60 h"): **aplicado**. FR-05 recortado con su
  diseño en `02` y `06`; el Sprint 7 se dedica a evaluación y robustez, con el plan ajustado en `07` §3.
- Limitación medida (2026-12-01, imagen real en un stack aparte con `.env.example` y proveedor mock), al ingerir
  `drift-legacy-headers.csv` sin FR-05:
  - `POST /api/v1/ingestions/samples/drift-legacy-headers.csv` → `202`; el lote termina `REJECTED` con
    `SCHEMA_DRIFT_UNRESOLVED` en ≈ 130 ms;
  - `read 1000` (lo cuenta `intakeStep`), `direct`, `autoCorrected` y `quarantined` en 0; 0 filas en
    `sales_transaction`, `quarantine_record` y `ai_call_log`; `schemaMapping` nulo;
  - `schemaDriftReport` con `reason` ("The headers are not identical to the expected ones (AC-05.1)"),
    `expectedHeaders` y `receivedHeaders` (`InvoiceNo`, `UnitPrice` y `CustomerID` en lugar de `Invoice`, `Price` y
    `Customer ID`);
  - reenviarlo da `202` y otro lote `REJECTED` (AC-04.3b), nunca `409`;
  - `GET /api/v1/metrics/summary` lo cuenta en `batches.rejected`; sin `batchId` sus registros no suman, porque solo
    cuentan los lotes `COMPLETED`;
  - el log de Spring Batch dice `COMPLETED` a nivel INFO para el job, aunque el lote quede `REJECTED`.
  - Queda en la nota de FR-05 de `02`; el README la recoge en el Sprint 8 (`08` l.36).
- AC-03.3 queda sin `dirty-1k.json`; sustituye la nota "llega con FR-19, si entra" de la entrada de las muestras.
- Pendientes que el recorte deja obsoletos (vuelven si FR-05 se implementa):
  - AC-08.8 en `/v1/schema-drift/analyze` con el mismo contador diario de `app.state` (entrada "Tope diario de
    llamadas al LLM").
  - NFR-15 en `sampleRows` reutilizando `RecordRedaction` (entrada "Redacción de lo que viaja a la IA").
  - El comentario de `ai-service/app/main.py:87` ("when it exists (Sprint 7)") no se toca: sigue siendo condicional.
  - No se elimina nada de lo que ya existe para FR-05 (`PROMPT_VERSION_SCHEMA`, `promptVersions.schemaDrift` de
    `/v1/info`, `RENAME_COLUMN`, el valor `SCHEMA_DRIFT` de `ai_call_log.endpoint`, `schema_drift_report`): quitarlo
    cambiaría el contrato o pediría una migración.
- Pendientes vigentes, que se arreglan solo si una rama toca esos archivos:
  - `AiServiceHealthIndicator`: un `200` con el cuerpo vacío escapa del `catch` (nota del owner del 2026-11-29).
  - El reflow del javadoc de `RecordProcessor` l.31, que pasa de 120 columnas.
- Decisión del owner (2026-12-02): "Apruebo docs/sprint-6-close: la entrada "Sprint 6 — Cierre" en docs/CHANGELOG.md
  con las ramas #68 a #75, el recorte de FR-02 y de FR-05 con mis dos frases, horas reales de 3 días (28, 29 y 30 de
  noviembre) ≈ 7,5 h con la nota de que el 29 probablemente se queda corto y acumulado ≈ 100 h, el punto de control de
  07 l.191 aplicado, la limitación medida de drift-legacy-headers.csv y los pendientes obsoletos; las marcas de recorte
  en docs/02 (FR-02, FR-05, AC-01.2, AC-03.3 y SCHEMA_DRIFT_UNRESOLVED) sin borrar el diseño; las notas en docs/06
  (tabla de la Parte B, A.2 y B.6), docs/04 (schemaCheckStep) y docs/10 (dirty-1k.json); el plan ajustado del Sprint 7
  en docs/07 con las marcas de §2, §3, §4 y §4 bis; y el cambio de la sección Status del README.md; con las decisiones
  D305 a D313." D306 aceptada: también FR-22 y el endpoint de FR-21, con su fecha original y la cita del CHANGELOG.
- Decisión del owner (2026-12-02): "Apruebo además en docs/sprint-6-close corregir en docs/07 la fila 6 de §2 (l.38) y
  la precisión de l.42 para que no digan que v0.6 es el "MVP completo (todos los Must)": NFR-08 (MDC del job) queda
  para el Sprint 7, así que el MVP completo pasa a ser v0.7." La corrección se añade con `<!-- owner, 2026-12-02 -->`
  sin tachar ni borrar el texto de R-31.
- Decisiones:
  - D305: la marca de recorte en `02` conserva la prioridad, pone "recortado (fecha)" en la columna Sprint y una nota
    bajo el título; los AC se conservan como diseño. No se usa `DEPRECATED` (`02` §0 lo reserva para lo eliminado).
    | Reversible: sí | Aprobado por: owner.
  - D306: FR-22 y el endpoint de FR-21 se marcan igual, con su fecha del 2026-11-12. | Reversible: sí | Aprobado por:
    owner.
  - D307: la limitación de drift se documenta con los valores medidos en `02` FR-05 y aquí; el README, en el Sprint 8.
    | Reversible: sí | Aprobado por: owner.
  - D308: los pendientes obsoletos se registran aquí sin editar entradas antiguas, y el código no cambia.
    | Reversible: sí | Aprobado por: owner.
  - D309: no se elimina nada de lo que existe para FR-05. | Reversible: sí | Aprobado por: owner.
  - D310: notas de recorte también en `04` (`schemaCheckStep`) y `10` (`dirty-1k.json`); `08` l.82 ya es condicional.
    | Reversible: sí | Aprobado por: owner.
  - D311: el test de reinicio del Sprint 7 ya existe desde el Sprint 2; su hueco pasa a la casilla 42 de `08`.
    | Reversible: sí | Aprobado por: owner.
  - D312: la sección Status del README pasa a Sprint 6 de 8 (`v0.6`), sin afirmar "todos los Must". | Reversible: sí
    | Aprobado por: owner.
  - D313: las horas se cuentan por fecha de commit (28, 29 y 30 de noviembre). | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: ninguno. Sin cambios de código.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`, 🟠
  `docs/02-requisitos-funcionales.md`, 🟠 `docs/04-arquitectura.md`, 🟠 `docs/06-contrato-api.md`, 🟠
  `docs/07-plan-de-sprints.md`, 🟠 `docs/10-datasets.md`. `README.md` (sección Status), nombrado en la frase.

## Sprint 7 — Invariante por muestra (2026-12-03)
- Rama `test/NFR-06-sample-invariant`, la primera del plan del Sprint 7 (NFR-06, casilla 42 de `08` §3.2). Nuevo
  `SampleInvariantTest`: pasa `dirty-10k.csv` y `raw-natural-2k.csv` por el job real con `ai-service` en mock
  (`AiServiceContainer`, la misma configuración que AC-20.3, así que comparte su contexto de Spring).
  - Comprueba el invariante con los contadores del lote frente a `count(*)` escritos en el test, no con los del job:
    `direct`, `autoCorrected` y `quarantined` contra sus tablas, la suma igual a `read_count` (10 000 y 2 000), cada
    `source_row_number` de 1..`read_count` una sola vez entre `sales_transaction` y `quarantine_record`, y
    `correction_log` solo en filas `AUTO_CORRECTED`, con al menos una por cada una.
  - No lee etiquetas ni compara resultados por fila.
  - `drift-legacy-headers.csv` queda fuera: su lote termina `REJECTED` y `finalizeStep` no se ejecuta (ya lo cubre
    `IngestionJobTest`). `clean-1k` y `dirty-1k` ya los cubren `IngestionJobTest` y `Ac203MockEvaluationTest`.
  - Coste medido: los dos casos tardan ≈ 10 s; la suite completa pasó de 104 s sin el test a 109–114 s con él.
- Aprobación del owner (2026-12-02): "Apruebo la rama B1 test/NFR-06-sample-invariant: SampleInvariantTest con
  dirty-10k.csv y raw-natural-2k.csv por el job real con PostgresTestConfiguration y AiServiceContainer (mock),
  comprobando el invariante de NFR-06 con los contadores del lote frente a count(*) independientes, sin leer etiquetas,
  con la entrada en docs/CHANGELOG.md."
- Inyecciones (suite completa con `--rerun-tasks`): I1, el writer descarta un registro de cuarentena por chunk; I2,
  `direct_count` se guarda con uno de más; I3, el writer no escribe una fila de cuarentena pero `quarantined_count`
  sale cuadrado y el lote `COMPLETED`. Las tres hacen fallar los dos casos de `SampleInvariantTest`; I3 lo hace en la
  comparación de `quarantined_count` con `count(*)`.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`.

## Sprint 7 — MDC del job (2026-12-03)
- Rama `feat/NFR-08-job-mdc`, la segunda del plan del Sprint 7 (NFR-08, casilla 55 de `08` §3.2). Las líneas ECS del
  pipeline llevan las claves del MDC en el primer nivel:
  - `batchId`: en el hilo del job, desde `beforeJob` hasta `afterJob` (`BatchMdcListener`, registrado el primero para
    envolver a los demás listeners). Se quita al terminar, porque el hilo `ingestion-` sirve al lote siguiente.
  - `requestId`: en los hilos HTTP es el id de la petición (`RequestIdFilter`, el mismo del problem+json); dentro de
    `HttpAiTriageClient.triage` es el id de esa llamada a la IA, el que viaja en `X-Request-Id` y queda en
    `ai_call_log.request_id`. Al salir de la llamada se restaura el valor anterior.
  - `sourceRowNumber`: solo mientras `RecordProcessor.process` decide ese registro; el writer y `finalizeStep` no lo
    llevan.
  - La subida y su job se enlazan por `batchId`: el hilo del job no hereda el `requestId` HTTP de la subida
    (`ThreadPoolTaskExecutor` sin `TaskDecorator` y el MDC de Logback 1.5.38 en un `ThreadLocal` no heredable). Las dos
    líneas de Spring Batch "Job … launched" y "Job … completed" salen sin `batchId`, porque van antes de `beforeJob` y
    después de `afterJob`.
  - El comentario de `application.yml` l.84-85, que decía que el MDC existía desde el Sprint 2, describe ahora cada
    clave. El javadoc de `RecordProcessor` l.31 se reajusta a 120 columnas sin cambiar el texto.
- Nuevo `JobMdcTest`: un job real contra WireMock en 127.0.0.1 que responde `400`, con su propio contexto (D317). Lee
  las líneas ECS del hilo del job entre "launched" y "completed" y comprueba el `batchId` en todas las intermedias, que
  el ERROR de la llamada lleva el `requestId` de `X-Request-Id` y de `ai_call_log` y `sourceRowNumber` 2, que ninguna
  otra línea lleva `requestId` ni `sourceRowNumber`, que no aparece el `requestId` del hilo que lanzó el job y que el
  hilo del job queda sin ninguna de las tres claves.
- Aprobación del owner (2026-12-03): "Apruebo la rama B2 feat/NFR-08-job-mdc (NFR-08): BatchMdcListener con batchId en
  beforeJob y su limpieza en afterJob, el requestId de cada llamada en HttpAiTriageClient.triage restaurado en un
  finally, sourceRowNumber en RecordProcessor.process con el reflow del javadoc de l.31, el comentario de
  application.yml l.84-85, el test JobMdcTest con su propio WireMock y contexto, sin herencia del requestId HTTP en el
  hilo del job, las inyecciones I1 a I6, y la entrada en docs/CHANGELOG.md, con las decisiones D314 a D317."
- Decisiones:
  - D314: las claves del MDC son `batchId`, `requestId` y `sourceRowNumber`, como en `ai-service`. | Reversible: sí
    | Aprobado por: owner.
  - D315: el `requestId` de la llamada se pone en la entrada pública `triage()` (cubre circuito abierto y reintentos)
    y se restaura el valor anterior. | Reversible: sí | Aprobado por: owner.
  - D316: el hilo del job no hereda el `requestId` HTTP; lo fija `JobMdcTest`. | Reversible: sí | Aprobado por: owner.
  - D317: `JobMdcTest` tiene su propio WireMock y su propio contexto: el servidor de `IngestionJobTriageTest` se para en
    su `@AfterAll`, y el contexto de AC-20.3 solo recibe respuestas válidas, que no escriben nada dentro de la llamada.
    | Reversible: sí | Aprobado por: owner.
- Inyecciones (suite completa con `--rerun-tasks`): I1 sin `batchId`; I2 sin quitarlo en `afterJob`; I3 `requestId`
  sin restaurar; I4 un `requestId` distinto del de `X-Request-Id`; I5 un `TaskDecorator` que copia el MDC de quien lanza
  el job; I6 `sourceRowNumber` sin `finally`. Cada una hace fallar solo `JobMdcTest`; ninguna ejecución mostró un 53300.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`.

## Sprint 7 — Script de evaluación (2026-12-04)
- Rama `feat/FR-20-evaluate`, la tercera del plan del Sprint 7 (FR-20: AC-20.1, AC-20.2 y AC-20.4).
  `uv run --project tools python scripts/evaluate.py --batch <id>` (`08` §3.5 paso 10) evalúa un lote `COMPLETED`
  contra sus etiquetas y escribe `reports/eval-{fecha}-{proveedor}-{modelo}.md` con un `.json` al lado.
  - La lógica está en `tools/evaluation.py`, solo con la biblioteca estándar. `scripts/evaluate.py` es un lanzador sin
    lógica. No hay dependencias nuevas y la CI no cambia: el job `tools` ya cubre el código.
  - Los datos salen solo de la API pública (`06` B.2, B.3 y las listas de B.4 y B.5, de 200 en 200). Las filas que no
    están en correcciones ni en cuarentena se cuentan como `DIRECT`, después de comprobar que el lote está `COMPLETED`,
    que las listas cuadran con sus conteos, que ninguna fila está en las dos y que las etiquetas son las de su
    `sourceFilename`. Si algo falla, el script no escribe nada.
  - La comparación es la de `Ac203MockEvaluationTest`: `correctedValue == clean_value`, con `clean_value` vacío y
    `NULLIFY_TOKEN` como `null`, sin otra normalización.
  - El costo sigue la fórmula de NFR-11 con los datos de B.3. Los precios entran por CLI con su fecha y son opcionales.
    Si `calls`, `llmCalls` o los tokens son 0 o `null`, los promedios salen `n/a` y el costo "not calculated".
  - El `.json` guarda solo lo que usa el cálculo. Un test regenera cada `reports/*.md` desde su `.json` y exige igualdad
    byte a byte, recalcula métricas, matriz y costo, y compara las etiquetas guardadas con el archivo de su SHA-256.
  - Un reporte del proveedor `mock` dice en una línea fija que no mide la calidad de un LLM.
  - `tools/tests/conftest.py` bloquea la red salvo loopback, como en `ai-service`, y `test_network_guard.py` lo
    comprueba.
- Corrida única con el mock (D329), con `-p pipemend-eval --env-file .env.example` y `down -v` al terminar: lote
  `bcfd3675-21a9-46c4-84b9-bb82ddc9009b`, 1000 leídas, 950 directas, 30 autocorregidas y 20 en cuarentena. El script
  dio 1000/1000 filas con su resultado esperado, exactitud 36/36, 0/30 correcciones incorrectas, recall 30/30, 20/20 no
  corregibles en cuarentena, 0 en la tabla limpia y 0/950 falsos positivos, lo mismo que exige AC-20.3. Uso de IA: 44
  solicitudes sin caché, 6 aciertos de caché y 0 llamadas al LLM; costo "not calculated". El reporte
  `reports/eval-2026-12-04-mock-mock-rules-v1.md` se publica tal como salió y el README lo enlaza.
- Hallazgo: el commit del reporte es `v0.1-173-gd8e8edb`, sin "-dirty", porque `git describe --dirty` no cuenta los
  archivos sin seguimiento y el código nuevo aún no estaba en git. El reporte no se regenera (corrida única).
- Aprobación del owner (2026-12-04): "Apruebo la rama B3 feat/FR-20-evaluate (FR-20, AC-20.1, AC-20.2 y AC-20.4):
  tools/evaluation.py con el lanzador scripts/evaluate.py, datos solo por la API pública, la regla de comparación de
  Ac203MockEvaluationTest sin normalización nueva, precios opcionales por CLI con su fecha, el .json sin aiExplanation
  ni summary con el test de regeneración byte a byte, el bloqueo de red en tools/tests/conftest.py con su test, la
  línea del README, una única corrida con mock contra dirty-1k.labels.csv cuyo reporte se publica en reports/ si
  coincide con AC-20.3, las inyecciones I1 a I10 y la entrada en docs/CHANGELOG.md, con las decisiones D318 a D329."
  Precisiones del owner: promedios `n/a` y costo "no calculado" sin `llmCalls` o tokens, con su test y la inyección
  I11; la línea fija del reporte del mock; una sola corrida con el mock, sin reintentos.
- Decisiones:
  - D318: datos solo por la API pública; `DIRECT` por complemento tras las comprobaciones. | Reversible: sí | Aprobado
    por: owner.
  - D319: la regla de comparación de `Ac203MockEvaluationTest`, citada en el código. | Reversible: sí | Aprobado por:
    owner.
  - D320: exactitud por campo; corrección incorrecta, recall y cuarentena por fila; falsos positivos sobre las filas sin
    etiqueta; además, filas con su resultado y no corregibles en la tabla limpia (AC-20.3). | Reversible: sí | Aprobado
    por: owner.
  - D321: matriz por filas distintas de cada `defect_type`, más "(unlabelled)", con columnas `DIRECT`, `AUTO_CORRECTED`
    correcta e incorrecta y una por motivo de cuarentena presente en los datos. | Reversible: sí | Aprobado por: owner.
  - D322: costo de NFR-11 con `Decimal`; precios opcionales por CLI con `--prices-date`; ni precios ni modelos en el
    código. | Reversible: sí | Aprobado por: owner.
  - D323: proveedor, modelo y prompt desde `ai` de las correcciones o, sin ellas, desde `aiAnalysis.meta`; si hay más
    de uno o ninguno, aborta. | Reversible: sí | Aprobado por: owner.
  - D324: el `.json` lleva `meta`, las filas etiquetadas o no `DIRECT`, `metrics`, `matrix` y `cost`, sin
    `aiExplanation`, `summary`, `rawPayload` ni `dirty_value`. | Reversible: sí | Aprobado por: owner.
  - D325: test de regeneración byte a byte de cada reporte publicado. | Reversible: sí | Aprobado por: owner.
  - D326: CLI de `08` §3.5 (`--batch`), con etiquetas derivadas de `sourceFilename` y salida en `reports/`; un reporte
    publicado no se sobrescribe. | Reversible: sí | Aprobado por: owner.
  - D327: bloqueo de red en `tools/tests/conftest.py` y acceso HTTP inyectado. | Reversible: sí | Aprobado por: owner.
  - D328: el README enlaza cada reporte, y un test lo exige. | Reversible: sí | Aprobado por: owner.
  - D329: una sola corrida con el mock, que coincide con AC-20.3. | Reversible: sí | Aprobado por: owner.
- Inyecciones (pytest, ruff check, ruff format --check y mypy de `tools`; I10 solo sobre `test_network_guard.py`):
  I1 la comparación siempre verdadera; I2 una fila sin listar no es `DIRECT`; I3 solo la primera página; I4 el costo
  sin `llmCalls_promedio`; I5 la matriz sin un `defect_type`; I6 un número editado en el `.md` del mock; I7 sin la
  equivalencia `""` → `null`; I8 con `strip` y minúsculas al comparar; I9 un lote no `COMPLETED` o etiquetas de otra
  muestra; I10 sin el bloqueo de red; I11 los promedios sin guarda. Cada una hace fallar al menos un test.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`, 🟠
  `reports/eval-2026-12-04-mock-mock-rules-v1.md` y `.json`.

## Sprint 7 — Evaluación con LLM real (2026-12-04)
- Rama `chore/sprint-7-real-llm-eval`, la cuarta del plan del Sprint 7 (FR-20: AC-20.4; `08` casilla 49, que se marca
  en el cierre). Sin cambios de código: solo el reporte generado por `scripts/evaluate.py`, la línea del README y esta
  entrada.
- Corrida única del owner (D330, D331): `LLM_PROVIDER=anthropic LLM_MODEL=claude-haiku-5-5 LLM_MAX_OUTPUT_TOKENS=2048`
  por línea de comandos, en `-p pipemend-eval` con `down -v` al terminar; el `.env` no se editó ni se leyó. `/health`
  dio `ok`, `anthropic` y `providerConfigured: true`; `/v1/info`, `claude-haiku-5-5` y `triage_v1`; `metrics/summary`,
  `ai.llmCalls` = 44.
- Lote `eb3916c3-4d1f-4202-8027-254e2bde478a`: 1000 leídas, 950 directas, 27 autocorregidas y 23 en cuarentena, todas
  `AI_REVIEW_REQUIRED`. El script dio 997/1000 filas con su resultado esperado, exactitud 33/33, 0/27 correcciones
  incorrectas, recall 27/30 (90 %, por encima del 80 % de OBJ-3), 20/20 no corregibles en cuarentena, 0 en la tabla
  limpia y 0/950 falsos positivos. Uso de IA: 44 solicitudes sin caché, 6 aciertos de caché, 44 llamadas al LLM,
  342 316 tokens de entrada y 26 128 de salida; latencia media 3378 ms y p95 6687 ms. Con precios de 0,10 USD de
  entrada y 0,50 USD de salida por millón, tomados por el owner de la página oficial el 2026-12-04 (D333), el costo
  estimado es 0,0473 USD. El reporte `reports/eval-2026-12-04-anthropic-claude-haiku-5-5.md` se publica tal como salió
  (D332) y el README lo enlaza (D335).
- Duración del lote (D334, dato para NFR-10, sin evaluar aquí): `durationMs` 150 030 (150,0 s), frente a los 187,5 s de
  la corrida 3 del Sprint 5.
- Hallazgos (D332, nada se ajusta en esta rama):
  - Las 3 filas `NULL_TOKEN_OPTIONAL` (41, 335 y 536, `customer_id` = `N/A`, esperado `NULLIFY_TOKEN`) acabaron en
    cuarentena `AI_REVIEW_REQUIRED` sin corrección; `correctionsByOperation.NULLIFY_TOKEN` = 0. Son las 3 filas que
    faltan en el recall y en las filas con su resultado. Van a cuarentena, el lado conservador: ninguna llegó mal a la
    tabla limpia.
  - Variabilidad residual (NFR-13): no medida, con una sola corrida (D331).
- Aprobación del owner (2026-12-04): "Apruebo la rama B4 chore/sprint-7-real-llm-eval (FR-20, AC-20.4): una única
  corrida mía con anthropic y claude-haiku-5-5, LLM_MAX_OUTPUT_TOKENS=2048 por línea de comandos, en -p pipemend-eval
  con down -v, precios de la página oficial con su fecha, el reporte .md y .json publicados tal como salen del script,
  la línea del README, las comprobaciones C1 y C2 y la entrada en docs/CHANGELOG.md, con las decisiones D330 a D335."
  Precisión del owner: comprobar `/health`, `/v1/info` y `ai.llmCalls > 0` antes del script, y anotar el `durationMs`
  junto a los 187,5 s del Sprint 5 sin evaluarlo.
- Decisiones:
  - D330: provider, modelo y tokens por línea de comandos, sin editar el `.env`; stack en `-p pipemend-eval` con
    `down -v`. | Reversible: sí | Aprobado por: owner.
  - D331: una sola corrida; NFR-13 queda sin medir. | Reversible: sí | Aprobado por: owner.
  - D332: el reporte se publica tal cual, con sus errores; los hallazgos van aquí y no se ajusta nada. | Reversible: sí
    | Aprobado por: owner.
  - D333: precios de la página oficial el día de la corrida, con `--prices-date`; ninguno de memoria. | Reversible: sí
    | Aprobado por: owner.
  - D334: el `durationMs` se anota para NFR-10 sin evaluarlo en esta rama. | Reversible: sí | Aprobado por: owner.
  - D335: una línea del README con el enlace al reporte real. | Reversible: sí | Aprobado por: owner.
- Comprobaciones (suite completa de `tools`, con el archivo restaurado después): C1 un número editado en el `.md` real
  y C2 sin el enlace del README; cada una hace fallar al menos un test.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`, 🟠
  `reports/eval-2026-12-04-anthropic-claude-haiku-5-5.md` y `.json`.

## Sprint 7 — Performance (2026-12-04)
- Rama `chore/NFR-10-performance`, la quinta del plan del Sprint 7 (NFR-10; `08` casilla 54, que se marca en el
  cierre). Solo medición, sin código ni ajustes (D336), dentro del *time-box* de 1,5 h.
- Entorno: stack aparte con `POSTGRES_HOST_PORT=15432 PIPELINE_HOST_PORT=18080 AI_HOST_PORT=18000` en la misma línea de
  `docker compose -p pipemend-perf --env-file .env.example up -d --build --wait` y `down -v` al terminar (D337);
  proveedor `mock` (`:18000/health` dio `mock` antes de E1). Commit `4b2b711`; Intel Core i5-1135G7 (8 hilos), 15 GiB
  de RAM, Docker 29.10.1. `jvm.memory.max` (`area:heap`) = 536 870 912 bytes: `-Xmx512m` aplicado.
- Una corrida por escenario, en frío y en orden E1, E2, E3 sobre la misma base (D339). Extremo a extremo = de
  `receivedAt` a `finishedAt` de B.2 (D338). Heap = pico de `jvm.memory.used` (`area:heap`) muestreado cada segundo
  por actuator, aproximado (D341).

  | # | Escenario | Objetivo | Medido | Cumple |
  |---|---|---|---|---|
  | E1 | `clean-10k.csv`, 0 % sucias | ≤ 20 s | 2,50 s (`durationMs` 2413); 10 000 directas | Sí |
  | E2 | `dirty-10k.csv`, 5 % sucias, `mock` | ≤ 60 s | 7,28 s (`durationMs` 7263); 9500 / 300 / 200 | Sí |
  | E3 | `clean-100k.csv`, 0 % sucias | ≤ 3 min | 18,37 s (`durationMs` 18 360); 100 000 directas | Sí |
  | E4 | Respuesta de `POST /api/v1/ingestions` | ≤ 2 s | 0,201 s (E1), 0,029 s (E2), 0,114 s (E3); todas `RECEIVED` | Sí |
  | E5 | `GET /api/v1/metrics/summary` con 100k registros | ≤ 1 s | global 0,033 / 0,031 / 0,033 s; con el `batchId` de E3 0,026 / 0,026 / 0,026 s | Sí |
  | E6 | Heap ≤ 512 MB sin OOM | — | pico 117 558 344 bytes (≈ 112 MiB, E3); E1 ≈ 55 MiB, E2 ≈ 54 MiB; 0 `OutOfMemoryError` en los logs, `OOMKilled=false`, 0 reinicios | Sí |
  | E7 | 1000 filas, 5 % sucias, LLM real | ≤ 3 min | 150,14 s (`durationMs` 150 030), de B4, sin nueva corrida (D340) | Sí |

  - E2: cuarentena por motivo `AI_REVIEW_REQUIRED` 200 y el resto de motivos 0, incluido `AI_BUDGET_EXCEEDED`;
    337 solicitudes de IA, por debajo del tope de 500.
  - E5: al medir había 3 lotes `COMPLETED`, 119 800 filas en `sales_transaction` y 200 en `quarantine_record`
    (120 000 leídas).
- No medido: la variabilidad entre corridas (una sola por escenario); el pico real del heap entre muestras (E1 solo
  tuvo 3 muestras); otra máquina.
- Aprobación del owner (2026-12-04): "Apruebo la rama B5 chore/NFR-10-performance (NFR-10): solo medición con mock en
  -p pipemend-perf --env-file .env.example con puertos alternos y down -v, escenarios E1 a E6 una vez cada uno con
  clean-10k, dirty-10k y clean-100k, E7 con el dato de B4, muestreo de heap por actuator, sin ningún ajuste, resultados
  reales en docs/CHANGELOG.md dentro del time-box de 1,5 h, con las decisiones D336 a D342." Precisiones del owner:
  puertos alternos en la línea del `up`; `/health` con `mock` antes de E1; anotar `jvm.memory.max`; desglose de
  cuarentena por motivo en E2; total de registros en la base en E5.
- Decisiones:
  - D336: solo medir, sin ajustes de chunk, índices ni pool. | Reversible: sí | Aprobado por: owner.
  - D337: stack `-p pipemend-perf --env-file .env.example` con puertos alternos y `down -v`, con `mock`. | Reversible:
    sí | Aprobado por: owner.
  - D338: extremo a extremo de `receivedAt` a `finishedAt`, con `durationMs` al lado; la subida se mide en E4. |
    Reversible: sí | Aprobado por: owner.
  - D339: una corrida por escenario, en frío y en orden fijo, con el entorno anotado. | Reversible: sí | Aprobado por:
    owner.
  - D340: E7 reutiliza el dato de B4. | Reversible: sí | Aprobado por: owner.
  - D341: pico de heap por muestreo de actuator cada segundo, más OOM en logs. | Reversible: sí | Aprobado por: owner.
  - D342: resultados aquí; README y casilla 54 en el cierre del sprint. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`.

## Sprint 7 — Cierre (2026-12-04)
- Hecho (`07` §6): las cinco ramas del plan, todas mergeadas en `dev`.
  - #78 invariante por muestra (NFR-06); #79 MDC del job (NFR-08); #80 script de evaluación y reporte del mock
    (FR-20); #81 reporte con LLM real (FR-20, AC-20.4); #82 mediciones de NFR-10.
- Casillas de `08` marcadas: 49 (reporte con LLM real), 54 (NFR-10, con los resultados en el README) y 55 (logs
  correlacionables). La 42 queda abierta (D343): `IngestionJobTest.ac_13_1_cleanSampleLoadsEveryRowDirectAndPersistsTheBatchMetadata`
  comprueba `read_count`, `direct_count` y `quarantined_count` de `clean-1k`, pero no `auto_corrected_count`, así que
  la suma no queda verificada para esa muestra. `dirty-10k` y `raw-natural-2k` (`SampleInvariantTest`) y `dirty-1k`
  (`Ac203MockEvaluationTest`, que compara la suma con `read_count`) sí la verifican; `drift-legacy-headers` no aplica,
  porque su lote termina `REJECTED`. Cerrarla pide un cambio de test en otra rama.
- Smoke de correlación de logs (D345), con `POSTGRES_HOST_PORT=15432 PIPELINE_HOST_PORT=18080 AI_HOST_PORT=18000` en la
  línea de `docker compose -p pipemend-smoke --env-file .env.example up -d --build --wait` y `down -v` al terminar;
  `:18000/health` dio `mock`. Lote de `dirty-1k.csv` `COMPLETED`, con 50 filas en `ai_call_log`.
  - (a) 3 `request_id` de `ai_call_log` tomados al azar: cada uno aparece en exactamente una línea `http_request` de
    `ai-service` (`path` `/v1/triage`) con el `batchId` del lote. Claves de esa línea: `batchId`, `event`,
    `latencyMs`, `level`, `method`, `path`, `requestId`, `service`, `status` y `timestamp`.
  - (b) El hilo `ingestion-1` del pipeline escribió 10 líneas JSON: 8 llevan el `batchId` del lote y las 2 restantes
    son "Job … launched" y "Job … completed", que van antes de `beforeJob` y después de `afterJob` (entrada "Sprint 7 —
    MDC del job"). Ninguna lleva `requestId`: con mock `triage()` no registra WARN ni ERROR (`HttpAiTriageClient`,
    D317).
  - (c) El `requestId` del pipeline en las llamadas fallidas lo comprueba
    `JobMdcTest.nfr_08_theJobThreadLogsItsBatchAndEachAiCallItsOwnRequestId`.
- README: la sección Status pasa a Sprint 7 de 8 (`v0.7`) con una línea de resultados de NFR-10, incluidos los 150 s con
  LLM real en `dirty-1k`. No dice "todos los Must": eso es la casilla 35 y se verifica en el recorrido del DoD del
  Sprint 8 (D346).
- Horas reales (mismo método que los cierres anteriores: días con actividad en git × 2,5 h): 2 días (2 y 4 de
  diciembre), ≈ 5 h, frente a las ≈ 9,5 h del plan ajustado. El 4 se queda claramente corto: tuvo cuatro ramas.
  Acumulado S1-S7: ≈ 105 h (D347).
- Hallazgos:
  - `NULLIFY_TOKEN` con el LLM real varía entre corridas del mismo archivo: 3 correcciones en la corrida 3 del Sprint 5
    ("Sprint 5 — Prueba manual con LLM real") y 0 en B4, donde las 3 filas `NULL_TOKEN_OPTIONAL` acabaron en
    cuarentena. NFR-13 sigue sin medir con más de una corrida por configuración.
- Pendientes (D348), que se arreglan solo si una rama toca esos archivos o con su propio plan:
  - Casilla 42: falta comprobar `auto_corrected_count` (o la suma) de `clean-1k`.
  - `AiServiceHealthIndicator`: un `200` con el cuerpo vacío escapa del `catch` (nota del owner del 2026-11-29).
  - `NULLIFY_TOKEN` con Haiku: cambiar el prompt pediría `triage_v2` (🔴), nunca editar `triage_v1`.
  - NFR-13: variabilidad residual sin medir.
  - `git describe --dirty` no cuenta los archivos sin seguimiento (entrada "Sprint 7 — Script de evaluación").
  - `git describe` sale `v0.1-N` en `dev` porque los tags `v0.2` a `v0.6` están en commits de `main` que `dev` no
    alcanza; el campo commit de los reportes lleva el hash correcto.
- Punto de control "Inicio del Sprint 8" (`07` §4 bis, "cualquier Must pendiente"): se evalúa en el plan del Sprint 8
  con la revisión de los Must (D349).
- Decisión del owner (2026-12-04): "Apruebo docs/sprint-7-close: la entrada "Sprint 7 — Cierre" en docs/CHANGELOG.md
  con las ramas #78 a #82, horas por fecha de commit (2 y 4 de diciembre) ≈ 5 h con la nota de que el 4 se queda corto
  y acumulado ≈ 105 h, los hallazgos y pendientes; las casillas 42, 49, 54 y 55 de docs/08 con su evidencia (42 y 55
  solo si se confirman); el smoke de correlación de logs con mock en -p pipemend-smoke --env-file .env.example con
  puertos alternos y down -v; y el cambio de la sección Status del README.md con la línea de resultados de NFR-10, sin
  afirmar todos los Must; con las decisiones D343 a D349." Precisiones del owner: el smoke comprueba (a), (b) y (c) en
  lugar del `requestId` en el pipeline con mock; la línea del README incluye los 150 s con LLM real; `NULLIFY_TOKEN`
  como variabilidad y el pendiente de `git describe` con los tags en `main`.
- Decisiones:
  - D343: la casilla 42 se marca solo si los tests comprueban la suma en cada muestra; `clean-1k` no la comprueba y la
    casilla queda abierta. | Reversible: sí | Aprobado por: owner.
  - D344: resultados de NFR-10 en el README ya, para marcar la casilla 54. | Reversible: sí | Aprobado por: owner.
  - D345: casilla 55 con `JobMdcTest` y el smoke (a) y (b). | Reversible: sí | Aprobado por: owner.
  - D346: README Status en `v0.7` sin afirmar todos los Must. | Reversible: sí | Aprobado por: owner.
  - D347: horas por fecha de commit (2 y 4 de diciembre). | Reversible: sí | Aprobado por: owner.
  - D348: los pendientes se arrastran tal cual. | Reversible: sí | Aprobado por: owner.
  - D349: el punto de control del Sprint 8 se evalúa en su plan. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: ninguno. Sin cambios de código.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`, 🟠
  `docs/08-definition-of-done.md`. `README.md` (sección Status), nombrado en la frase.

## Sprint 8 — Revisión de los Must (2026-12-05)
- Rama `docs/sprint-8-must-review`, la primera del Sprint 8 (C0). Sin código ni tests nuevos: diagnóstico de la casilla
  35 de `08`, cobertura y `gitleaks` medidos en local sin tocar el repo, el punto de control y el plan ajustado en `07`.
- Punto de control "Inicio del Sprint 8" (`07` §4 bis): **aplicado** (D350), porque NFR-06 (casilla 42) sigue
  pendiente. El Sprint 8 se dedica solo a Must + README y el GIF queda fuera; FR-22 ya estaba recortado. Plan ajustado
  en `07` §3 (ramas C0 a C7 más C1b, C1c y C1d, ≈ 13,75 h frente a las ~8 h originales).
- AC de los FR Must y AC-20.3 (81; método: nombre `ac_xx_y` del test, mención del AC en el test y lectura de los
  tests para los que no tienen ninguna de las dos):
  | Estado | AC |
  |---|---|
  | Test con el AC en el nombre (61) | El resto de AC de FR-01, 04, 06, 07, 08, 09, 10, 11, 12, 13, 14, 15, 17, 18 y 19, y AC-20.3 |
  | Test que menciona el AC sin nombrarlo (12) | AC-04.1 (`IngestionEndpointTest.ac_01_1_…`); AC-08.1, 08.2, 08.3, 08.4 y 08.8 (`test_triage_api`, `test_triage_service`, `test_triage_cache`, `test_rules`, `test_daily_cap`); AC-09.5 (`CorrectionPolicyTest`); AC-17.1 a 17.5 (`test_provider_factory`, `test_mock_provider`, `test_system`, `test_triage_api`, `test_provider_contract`) |
  | Cubierto por tests de otro nombre (5) | AC-11.3 (`SampleInvariantTest.nfr_06_…`, `Ac203MockEvaluationTest`; falta `clean-1k`, C1); AC-12.4 (`IngestionJobTest.ac_12_1_…`, `AiHangTest.ac_12_5_…`, `TriageJsonTest.ac_12_3_…`); AC-13.3 (`ProcessedRecordWriterTest.eachOutcomeReachesOnlyItsOwnTable`, `AdversarialSuiteTest.ac_10_6_…`, `Ac203MockEvaluationTest`); AC-18.4 (`test_contract_export.test_the_committed_spec_matches_the_contract_models`); AC-19.2 (`test_generator`, que lee las columnas de `labels.csv`) |
  | **Hueco** (3) | AC-06.4: ningún test comprueba que el validador sea puro; la reutilización en la revalidación solo se ve de forma indirecta (`CorrectionApplierTest.ac_10_2_…`). AC-13.2: ningún test fija el chunk de 100 ni la escritura por lotes JDBC. AC-18.2: `/openapi.json` sí (`test_contract_export.test_the_export_is_the_pure_openapi_of_the_app`), pero ningún test abre `/docs` (el pipeline sí prueba su Swagger UI en `OpenApiDocumentationTest`) |
  Los tests que cubren un AC sin nombrarlo no se renombran (D351): renombrar es cambiar tests existentes.
- NFR Must: con tests NFR-02 (`test_mock_provider.test_the_mock_cannot_read_files_or_reach_the_network`, bloqueo de red
  en los tres proyectos), 03, 04, 05, 07, 08, 09, 11, 12 y 20 (tests `nfr_xx_…` o casillas ya marcadas en `08`).
  Pendientes: NFR-06 (casilla 42, C1); NFR-01 (casilla 53, C7); NFR-09 en la parte de la casilla 56 (C7); NFR-14
  (casilla 58, C3; el historial ya está limpio, ver abajo); NFR-16 (casilla 57, C2); NFR-17 y NFR-19 sin test, se
  revisan en C5 y C6.
- Cobertura medida en local (D352), sin cambiar el repo: JaCoCo desde un *init script* de Gradle en el scratchpad y
  `uv run --with pytest-cov` con los datos fuera del repo. Líneas cubiertas / totales:
  | Ámbito | Cubiertas / totales | % | Umbral (casilla 57) |
  |---|---|---|---|
  | `pipeline-service` global (866 tests, 0 fallos) | 2498 / 2545 | 98,2 % | ≥ 70 % |
  | `validation` | 171 / 174 | 98,3 % | ≥ 90 % |
  | `policy` | 139 / 140 | 99,3 % | ≥ 90 % |
  | `verifiers` | 259 / 266 | 97,4 % | ≥ 90 % |
  | `ai-service` global (`app`, 901 tests) | 944 / 948 | 99,6 % | ≥ 70 % |
  | `ai-service` `app/domain/rules.py` | 32 / 32 | 100 % | ≥ 90 % |
  - `tools` no es un servicio y queda fuera de la casilla; como dato, sin tests: 345 / 840 (41,1 %), porque
    `download_dataset.py` (457 líneas, descarga de UCI) y `dirty_data_generator/__main__.py` no tienen tests;
    `evaluation.py` 193 / 203 y `generator.py` 112 / 114.
  - Todos los umbrales de la casilla 57 se cumplen: C2 puede hacerlos obligatorios en la CI.
- `gitleaks` v8.30.1 (D354), solo en modo git sobre todo el historial (`git … --redact`, informe en el scratchpad), nunca
  en modo directorio: 162 commits escaneados (163 sin merge en `git rev-list --all`), **0 hallazgos**.
- Aprobación del owner (2026-12-04): "Apruebo el plan del Sprint 8 con las ramas C0 a C7 y aplico el punto de control
  de docs/07 §4 bis "Inicio del Sprint 8" porque NFR-06 (casilla 42) sigue pendiente: el Sprint 8 se dedica solo a
  Must y README, y el GIF queda fuera. Apruebo la rama C0 docs/sprint-8-must-review: la tabla de Must con cada AC y su
  test o hueco, la cobertura medida en local sin tocar el repo, gitleaks en local sobre todo el historial sin mostrar
  valores, el plan ajustado del Sprint 8 y la marca del punto de control en docs/07, y la entrada en
  docs/CHANGELOG.md, con las decisiones D350 a D357." Precisiones del owner: `gitleaks` solo en modo git con
  `--redact`; ninguna corrida de pago en el Sprint 8 (la casilla 67 se apoya en B4); `evaluate.py` con `--out` a un
  directorio temporal en C7; cobertura por ámbito con líneas cubiertas y totales.
- Decisiones:
  - D350: punto de control del inicio del Sprint 8 aplicado; GIF fuera. | Reversible: sí | Aprobado por: owner.
  - D351: los AC cubiertos sin nombre se documentan aquí, sin renombrar tests. | Reversible: sí | Aprobado por: owner.
  - D352: cobertura medida en C0; C2 solo hace obligatorios umbrales que ya se cumplen. | Reversible: sí | Aprobado
    por: owner.
  - D353: `jacoco` y `pytest-cov` como herramientas de desarrollo en C2. | Reversible: sí | Aprobado por: owner.
  - D354: `gitleaks` en local en C0 y en la CI en C3. | Reversible: sí | Aprobado por: owner.
  - D355: el clon limpio y el guion final los ejecuta el owner en C7. | Reversible: sí | Aprobado por: owner.
  - D356: `scripts/demo.sh` se mantiene. | Reversible: sí | Aprobado por: owner.
  - D357: una rama por entregable, cada una con su plan y su frase. | Reversible: sí | Aprobado por: owner.
- Decisión del owner (2026-12-05) sobre los 3 huecos: "Apruebo cubrir con tests los tres huecos Must de C0, cada uno
  en su propia rama con su plan y su frase: test/FR-06-validator-purity (AC-06.4: el Validator solo depende de
  SchemaDefinition y Clock, mismo resultado con el mismo Clock, y la revalidación usa el mismo componente),
  test/FR-13-chunk-batch-write (AC-13.2: chunk de 100 y escritura por lotes JDBC) y test/FR-18-ai-swagger-ui (AC-18.2:
  /docs de ai-service responde con Swagger UI); se añaden al plan ajustado del Sprint 8 en docs/07, después de C1."
  Precisión: sin dependencias nuevas en ninguna (nada de ArchUnit). En `07` van como C1b, C1c y C1d, ≈ 0,5 h cada una.
- Tests existentes que cambian: ninguno. Sin cambios de código.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`, 🟠
  `docs/07-plan-de-sprints.md`.

## Sprint 8 — Invariante de clean-1k (2026-12-05)
- Rama `test/NFR-06-clean-1k-invariant` (C1; NFR-06, AC-11.3, casilla 42 de `08`). `SampleInvariantTest` añade
  `clean-1k.csv, 1000` como tercera fila de su `@CsvSource`, con las mismas aserciones: contadores del lote frente a
  `count(*)` escritos en el test, suma igual a `read_count`, cada `source_row_number` de 1..1000 una sola vez entre
  `sales_transaction` y `quarantine_record`, y `correction_log` solo en filas `AUTO_CORRECTED`. Su javadoc menciona
  AC-11.3 y deja de decir que cubre solo las muestras que ningún otro test pasa por el job. Ninguna aserción se quita ni
  se relaja.
- AC-11.3 ("ningún registro se descarta") queda cubierto por la comprobación de cada fila una sola vez y de la suma en
  `clean-1k`, `dirty-10k` y `raw-natural-2k`; `dirty-1k`, por `Ac203MockEvaluationTest`.
- Casilla 42 marcada (D361). `drift-legacy-headers` no aplica: su lote termina `REJECTED`.
- Resultado de I1-antes: el hueco era **de documentación, no de detección**. Con el test sin cambiar, un
  `auto_corrected_count` con uno de más en un lote sin cuarentena ya lo detectaba
  `IngestionQueryEndpointTest.ac_14_1_aCompletedBatchShowsEveryFieldOfTheContract`, que sube un CSV limpio de 1 fila y
  exige `autoCorrected` 0 en `counts`. Lo que faltaba era el invariante verificado por muestra en `clean-1k`, que es lo
  que pide la casilla 42.
- Inyecciones (suite completa con `--rerun-tasks`, archivo restaurado después):
  - I1, `auto_corrected_count` + 1 cuando no hay cuarentena (`IngestionBatchRepository.complete`). Antes del cambio:
    falla solo `IngestionQueryEndpointTest.ac_14_1_…`. Después: fallan ese y `SampleInvariantTest` con `clean-1k`.
  - I2, el writer descarta la última fila cargada de un chunk sin cuarentena ni correcciones: fallan 13 tests, entre
    ellos `SampleInvariantTest` con `clean-1k` y con `raw-natural-2k`, e `IngestionJobTest.ac_13_1_…`. `dirty-10k` no
    falla: casi todos sus chunks tienen alguna fila sucia.
- Suite limpia: 867 tests, 0 fallos (866 + el caso nuevo); `spotlessCheck` limpio.
- Aprobación del owner (2026-12-05): "Apruebo la rama C1 test/NFR-06-clean-1k-invariant (NFR-06, AC-11.3): añadir
  clean-1k.csv, 1000 al @CsvSource de SampleInvariantTest con las mismas aserciones y la mención de AC-11.3 en su
  javadoc, sin quitar ni relajar ninguna, declarado en Existing tests changed; las inyecciones I1 (antes y después) e I2
  con la suite completa --rerun-tasks; la casilla 42 de docs/08 con su evidencia y la entrada en docs/CHANGELOG.md, con
  las decisiones D358 a D362." Precisión del owner: si I1-antes lo detecta algún test, se anota con su nombre y la
  entrada dice si el hueco era de detección o solo de documentación.
- Decisiones:
  - D358: `clean-1k` como tercera fila del mismo test parametrizado. | Reversible: sí | Aprobado por: owner.
  - D359: AC-11.3 en el javadoc, sin renombrar el método. | Reversible: sí | Aprobado por: owner.
  - D360: `dirty-1k` queda en `Ac203MockEvaluationTest` y `drift-legacy-headers` fuera por `REJECTED`. | Reversible: sí
    | Aprobado por: owner.
  - D361: casilla 42 con los dos tests y la nota de `drift-legacy-headers`. | Reversible: sí | Aprobado por: owner.
  - D362: I1 antes y después del cambio. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: `SampleInvariantTest` (una fila más en `@CsvSource` y el javadoc), ampliado sin quitar
  ni relajar aserciones.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`, 🟠
  `docs/08-definition-of-done.md`.

## Sprint 8 — Pureza del validador (2026-12-05)
- Rama `test/FR-06-validator-purity` (C1b; AC-06.4, hueco de la revisión de los Must). Dos clases de test nuevas, sin
  código de producción, sin dependencias nuevas y sin tocar tests existentes:
  - `ValidatorPurityTest.ac_06_4_theValidatorDependsOnlyOnItsSchemaAndItsClock`: por reflexión, un único constructor
    `(SchemaDefinition, Clock)`, campos de instancia solo `SchemaDefinition`, `Clock` o `Map` y ninguna anotación. Escanea
    con el JDK el bytecode del paquete `validation`, localizado desde `Validator.class` (el directorio de tests tiene el
    mismo paquete y sus clases sí usan `java/nio`), exige que lo escaneado sean `ErrorCode`, `Text`, `Validator`,
    `Violation` y `Whitespace` (anidadas incluidas), para que nunca pase en vacío, y que ninguna clase referencie
    `java/io`, `java/nio`, `java/net`, `java/sql`, `javax/sql`, Spring, `System`, `Random`, `Thread` ni `SchemaLoader`
    (D363, D367).
  - `ValidatorPurityTest.ac_06_4_theSameClockGivesTheSameViolations`: dos instancias con el mismo reloj dan las mismas
    violaciones en las 1998 filas parseadas de `clean-1k.csv` y `dirty-1k.csv` (leídas con `RawRecordReader` y el mapeo de
    `SampleValidationTest`, cuyos helpers privados se repiten porque no se tocan tests existentes; nunca las etiquetas),
    y la primera las repite en orden inverso. La fila con la fecha un segundo después del reloj, que `ac_06_7` ya da como
    `OUT_OF_RANGE`, es válida con un reloj dos días posterior: el `Clock` inyectado es la única fuente de tiempo (D364).
  - `ValidatorWiringTest.ac_06_4_theRevalidationUsesTheSameValidatorAsTheFirstValidation`, con el contexto de AC-20.3:
    un único bean `Validator`, singleton, y es el campo `validator` del bean `CorrectionApplier`. `RecordProcessor`
    (`@StepScope`) recibe ese único bean por tipo; no se comprueba sobre su instancia (D365).
- Inyecciones (suite completa con `--rerun-tasks`, archivo restaurado después); todos los tests que fallan:
  - I1, `LocalDateTime.now()` en lugar de `now(clock)`: `ValidatorPurityTest.ac_06_4_theSameClockGivesTheSameViolations`
    y `ValidatorTest.ac_06_7_theUpperDateBoundComesFromTheClock`.
  - I2, una llamada a `java.nio.file.Files.exists` en `validate`: `ValidatorPurityTest.ac_06_4_theValidatorDependsOnlyOnItsSchemaAndItsClock`.
  - I3, un `Set` de registros ya vistos que devuelve la lista vacía la segunda vez: 19 tests, entre ellos los dos de
    `ValidatorPurityTest` y tests de `AdversarialSuiteTest`, `AiBudgetTest`, `IngestionJobTriageTest`,
    `RecordProcessorTest` y `TriageRequestContractTest`.
  - I4, `correctionApplier` con su propio `new Validator(schema, Clock.systemUTC())`:
    `ValidatorWiringTest.ac_06_4_theRevalidationUsesTheSameValidatorAsTheFirstValidation`.
- Suite limpia: 870 tests, 0 fallos (867 + 3); `spotlessCheck` limpio.
- Aprobación del owner (2026-12-05): "Apruebo la rama C1b test/FR-06-validator-purity (AC-06.4): ValidatorPurityTest
  con la reflexión del constructor y los campos, el escaneo del bytecode del paquete validation solo con el JDK, el
  mismo resultado con el mismo Clock sobre clean-1k y dirty-1k y la fecha relativa al reloj; ValidatorWiringTest con el
  contexto de AC-20.3 comprobando un único Validator singleton que es el de CorrectionApplier; sin código de
  producción, sin dependencias nuevas ni tests existentes cambiados; las inyecciones I1 a I4 con la suite completa
  --rerun-tasks y la entrada en docs/CHANGELOG.md, con las decisiones D363 a D367." Precisiones del owner: el
  directorio desde `Validator.class` con las cinco clases exigidas; las filas con `RawRecordReader` y sin etiquetas; lo
  nuevo de la fecha es el reloj posterior; todos los tests que falla cada inyección.
- Decisiones:
  - D363: pureza por reflexión y escaneo del bytecode con el JDK. | Reversible: sí | Aprobado por: owner.
  - D364: determinismo con dos instancias, orden inverso y fecha relativa al reloj. | Reversible: sí | Aprobado por:
    owner.
  - D365: el mismo componente, en el contexto real sobre `CorrectionApplier`. | Reversible: sí | Aprobado por: owner.
  - D366: clases nuevas con `ac_06_4` en el nombre. | Reversible: sí | Aprobado por: owner.
  - D367: `SchemaLoader` en la lista prohibida; el resto del paquete `schema` son datos. | Reversible: sí | Aprobado
    por: owner.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`.

## Sprint 8 — Chunk y escritura por lotes (2026-12-05)
- Rama `test/FR-13-chunk-batch-write` (C1c; AC-13.2, hueco de la revisión de los Must). Dos clases de test nuevas, sin
  código de producción, sin dependencias nuevas y sin tocar tests existentes:
  - `BatchWriteTest.ac_13_2_eachTableOfAChunkIsWrittenWithOneJdbcBatch`, con el contexto de `ProcessedRecordWriterTest`:
    el `DataSource` real detrás de un `java.lang.reflect.Proxy` que solo cuenta las llamadas de cada `PreparedStatement`
    de un `INSERT` y delega todo sin cambios (`getMetaData`, `unwrap`, `close`...). Un chunk de 100 registros (80
    directos, 10 autocorregidos con una corrección cada uno y 10 en cuarentena, procesados con el `RecordProcessor` y el
    `CorrectionApplier` reales) pasa por `ProcessedRecordWriter` con los tres writers reales. Para `sales_transaction`
    (90), `correction_log` (10) y `quarantine_record` (10): un `prepareStatement`, tantos `addBatch` como filas, un
    `executeBatch` y ningún `executeUpdate`, `execute` ni `executeLargeUpdate`; las filas están en el PostgreSQL real
    (D368, D369).
  - `ChunkSizeTest.ac_13_2_theRecordsStepCommitsInChunksOfOneHundred`, con el contexto de AC-20.3: `pipemend.chunk-size`
    vale 100 en el contexto; `clean-1k` por el job real; la `StepExecution` de `processRecordsStep` es de
    `ChunkOrientedStep` (`batch.stepType`), con `readCount` y `writeCount` 1000, 0 rollbacks y `commitCount` 10 (D370).
    La regla sale de `spring-batch-core` 6.0.5, `org.springframework.batch.core.step.item.ChunkOrientedStep`:
    `processNextChunk` usa `processChunkSequentially` sin `TaskExecutor`, que llama a
    `stepExecution.incrementCommitCount()` tras `writeChunk` y vuelve antes de contar cuando `readChunk` devuelve un
    chunk vacío (la lectura final de `null`). 1000 filas en chunks de 100 son 10 commits.
- Inyecciones (suite completa con `--rerun-tasks`, archivo restaurado después); todos los tests que fallan:
  - I1, `${PIPELINE_CHUNK_SIZE:1000}` en `application.yml`: `ChunkSizeTest` (por la aserción de la propiedad),
    `AiBudgetTest.ac_08_6_aRestartGetsNoNewBudget` e `IngestionJobTest.ac_04_4_aRestartAfterAFailedChunkResumesWithoutDuplicates`.
  - I2, `sales_transaction` escrita fila a fila (un chunk de un elemento por fila): `BatchWriteTest`.
  - I3, lo mismo con `quarantine_record`: `BatchWriteTest`.
  - I4, `.chunk(50)` en `IngestionJobConfiguration` con la propiedad intacta en 100: `ChunkSizeTest`, por `commitCount`
    ("expected: 10L but was: 20L", comprobado aparte con solo ese test).
- Suite limpia: 872 tests, 0 fallos (870 + 2); `spotlessCheck` limpio.
- Aprobación del owner (2026-12-05): "Apruebo la rama C1c test/FR-13-chunk-batch-write (AC-13.2): BatchWriteTest con un
  Proxy del JDK que solo cuenta sobre el DataSource real y los tres writers reales, exigiendo un executeBatch por tabla y
  chunk; ChunkSizeTest con el contexto de AC-20.3, la propiedad en 100 y la StepExecution de processRecordsStep sobre
  clean-1k con el commitCount fijado citando la regla de Spring Batch 6; sin código de producción, sin dependencias
  nuevas ni tests existentes cambiados; las inyecciones I1 a I3 con la suite completa --rerun-tasks y la entrada en
  docs/CHANGELOG.md, con las decisiones D368 a D371." Precisiones del owner: la inyección I4 (`.chunk(50)`); al menos 2
  filas de cada tipo en el chunk; el proxy delega todo lo que no cuenta; la clase y el método de Spring Batch 6 citados.
- Decisiones:
  - D368: lotes JDBC demostrados con un `Proxy` del JDK que cuenta y delega, sobre el `DataSource` real. | Reversible: sí
    | Aprobado por: owner.
  - D369: se comprueban los tres writers del chunk. | Reversible: sí | Aprobado por: owner.
  - D370: chunk de 100 con la `StepExecution` real y la regla de `ChunkOrientedStep` citada. | Reversible: sí |
    Aprobado por: owner.
  - D371: clases nuevas con `ac_13_2` en el nombre. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`.

## Sprint 8 — Swagger UI de ai-service (2026-12-05)
- Rama `test/FR-18-ai-swagger-ui` (C1d; AC-18.2, hueco de la revisión de los Must). Nuevo `ai-service/tests/test_swagger_ui.py`,
  sin código de producción, sin dependencias nuevas y sin tocar tests existentes (D372):
  - `test_ac_18_2_docs_serves_swagger_ui_pointing_at_the_spec`: `GET /docs` da `200` `text/html` con `SwaggerUIBundle`
    y `url: '/openapi.json'`, y las URL externas del HTML son exactamente tres.
  - `test_ac_18_2_openapi_json_serves_the_spec_of_the_app`: `GET /openapi.json` da `200` `application/json`, igual a
    `app.openapi()`, con `openapi` 3.x y el título "PipeMend ai-service".
  - Sin red (D373): `TestClient` llama a la app ASGI en el mismo proceso, el test solo lee el HTML y nunca descarga los
    recursos del CDN, y el bloqueo automático de `ai-service/tests/conftest.py` (solo loopback) haría fallar cualquier
    conexión.
- Hallazgo y limitación para el README de C5 (D374): el HTML de `/docs` que genera FastAPI 0.141.1 pide al navegador
  `https://cdn.jsdelivr.net/npm/swagger-ui-dist@5/swagger-ui-bundle.js` y `…/swagger-ui.css` (versión mayor sin
  fijar) y el favicon `https://fastapi.tiangolo.com/img/favicon.png`. El servidor no hace ninguna llamada, pero sin
  internet el navegador no dibuja `/docs`; `/openapi.json` sí se sirve. No se cambia en esta rama: servir los recursos en
  local sería código de producción con archivos nuevos o una dependencia. `uv.lock` fija FastAPI, así que la lista solo
  cambia al actualizarlo a propósito; entonces se revisa la limitación (comentario en el test).
- Inyecciones (suite completa de `ai-service`: `pytest`, `ruff check`, `ruff format --check`, `mypy app`; archivo
  restaurado después); todos los tests que fallan:
  - I1, `docs_url=None`: `test_ac_18_2_docs_serves_swagger_ui_pointing_at_the_spec`.
  - I2, `openapi_url="/spec.json"`: los dos tests de `test_swagger_ui.py`.
  - I3, `docs_url=None` y una ruta `/docs` propia (`include_in_schema=False`) con `get_swagger_ui_html` y otro
    `swagger_js_url` (unpkg): `test_ac_18_2_docs_serves_swagger_ui_pointing_at_the_spec`, por la lista de URL externas
    (comprobado aparte: sobra la de unpkg y falta la de jsdelivr).
  - En las tres, `ruff`, `format` y `mypy` limpios.
- Suite limpia: 903 tests, 0 fallos (901 + 2); `ruff check`, `ruff format --check` y `mypy app` limpios.
- Aprobación del owner (2026-12-05): "Apruebo la rama C1d test/FR-18-ai-swagger-ui (AC-18.2): test_swagger_ui.py en
  ai-service con /docs sirviendo el HTML de Swagger UI que apunta a /openapi.json y la lista exacta de URL externas, y
  /openapi.json igual a app.openapi(), con TestClient en proceso y el bloqueo de red de conftest.py, sin descargar nada
  del CDN; sin código de producción, sin dependencias nuevas ni tests existentes cambiados; las inyecciones I1 a I3 con
  la suite completa de ai-service y la entrada en docs/CHANGELOG.md con el hallazgo del CDN como limitación para el
  README, con las decisiones D372 a D374." Precisiones del owner: I3 con la ruta propia y otro `swagger_js_url`, no
  `docs_url="/swagger"`; comentario en el test sobre `uv.lock` y la limitación del README.
- Decisiones:
  - D372: archivo nuevo con `test_ac_18_2_…`. | Reversible: sí | Aprobado por: owner.
  - D373: sin red con `TestClient` en proceso y el bloqueo de `conftest.py`. | Reversible: sí | Aprobado por: owner.
  - D374: el CDN de Swagger UI como hallazgo y limitación para el README, sin cambiarlo aquí. | Reversible: sí |
    Aprobado por: owner.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`.

## Sprint 8 — Cobertura en la CI (2026-12-05)
- Rama `ci/NFR-16-coverage` (C2; NFR-16, casilla 57 de `08`). Los umbrales de NFR-16 pasan a ser obligatorios en la CI
  (D375): líneas ≥ 70 % en cada servicio y ≥ 90 % en `validation`, `policy`, `verifiers` y `transform` (la casilla 57
  no nombra el transformador; NFR-16 sí, y manda), más `app/domain/rules.py` ≥ 90 % en `ai-service`.
  - `pipeline-service/build.gradle.kts`: plugin `jacoco` de Gradle 9.8.0 con `toolVersion` 0.8.15 fijada (la de C0, con
    soporte de Java 25), `test` `finalizedBy(jacocoTestReport)` con XML y `jacocoTestCoverageVerification` con dos
    reglas de `LINE`: el conjunto ≥ 0,70 y `PACKAGE` con los cuatro paquetes por nombre exacto, sin comodines, ≥ 0,90
    (D376). Sin exclusiones (D379). La verificación lleva `dependsOn(tasks.test)`: sin él, si falta
    `build/jacoco/test.exec` las reglas se saltan en lugar de fallar, y la puerta saldría verde sin comprobar nada.
  - `ai-service`: `pytest-cov==7.1.0` en el grupo `dev` (arrastra `coverage==7.18.0`, en `uv.lock`; la imagen no lo
    lleva, usa `--no-dev`) (D377). No va en `addopts`: las corridas parciales en local no cambian.
  - `.github/workflows/ci.yml` (D378): paso nuevo "Coverage (JaCoCo)" tras "Test" en `pipeline-service`; en
    `ai-service`, "Test" pasa a `uv run pytest --cov=app --cov-report=term-missing --cov-fail-under=70` y un paso nuevo
    "Coverage of rules.py" ejecuta `uv run coverage report --include=app/domain/rules.py --fail-under=90`. Ningún paso
    se quita ni se relaja.
  - `.gitignore` ignora `.coverage`; `AGENTS.md` lleva los comandos de cobertura, iguales a los de la CI (D380).
- Comprobado en local con el `dependsOn`:
  - Tras `./gradlew test`, `./gradlew jacocoTestCoverageVerification` sale con `:test`, `:jacocoTestReport` y la
    verificación UP-TO-DATE en 0,8 s: el paso de cobertura de la CI no repite los tests.
  - Con `rm -rf build/jacoco`, `./gradlew jacocoTestCoverageVerification` ejecuta `:test`, verifica y vuelve a escribir
    `test.exec` (104 s): ya no se salta.
  - J1 con `./gradlew jacocoTestCoverageVerification` solo: ejecuta `:test` y falla con "Rule violated for package
    com.pipemend.pipeline.validation: lines covered ratio is 0.85, but expected minimum is 0.90".
  - `./gradlew test --rerun-tasks` tarda 97 s sin JaCoCo y 109 s con él.
- Cobertura medida en esta rama: `pipeline-service` 2498 / 2545 (98,2 %); `validation` 171 / 174 (98,3 %); `policy`
  139 / 140 (99,3 %); `verifiers` 259 / 266 (97,4 %); `transform` 19 / 19 (100 %); `ai-service` 944 / 948 (99,58 %);
  `rules.py` 32 / 32 (100 %).
- Inyecciones con los comandos de la CI, archivo restaurado después (D381):
  - J1, 25 líneas sin tests en `Validator.java`: "Rule violated for package com.pipemend.pipeline.validation: lines
    covered ratio is 0.85, but expected minimum is 0.90". El primer intento, con una clase nueva en el paquete, falló
    antes por `ValidatorPurityTest`, que exige exactamente sus cinco clases.
  - J2, una clase con 3 líneas sin tests en `transform`: "Rule violated for package com.pipemend.pipeline.transform:
    lines covered ratio is 0.76, but expected minimum is 0.90".
  - J3, el mínimo global a 0,99 solo en la inyección: "Rule violated for bundle pipeline-service: lines covered ratio is
    0.98, but expected minimum is 0.99".
  - P1, una función de 5 líneas sin tests en `rules.py`: el paso "Test" pasa (99,06 % global) y "Coverage of rules.py"
    sale con código 2 (`rules.py` 33 / 38, 87 %).
  - P2, `--cov-fail-under=99.9` solo en la inyección: "FAIL Required test coverage of 99.9% not reached. Total coverage:
    99.58%".
- Corrida limpia de los pasos de ambos jobs: `spotlessCheck`, imagen de test, `./gradlew test`, `jacocoTestCoverageVerification`
  y `bootJar`; `uv sync --locked`, `ruff check`, `ruff format --check`, `mypy app`, `pytest` con cobertura (99,58 %) y
  `rules.py` (100 %). Todo limpio.
- Casilla 57 marcada.
- Aprobación del owner (2026-12-05): "Apruebo la rama C2 ci/NFR-16-coverage (NFR-16, casilla 57): el plugin jacoco de
  Gradle con toolVersion 0.8.15 y jacocoTestCoverageVerification (LINE global ≥ 0,70; validation, policy, verifiers y
  transform ≥ 0,90); pytest-cov==7.1.0 como dependencia de desarrollo en ai-service con --cov-fail-under=70 en el paso
  Test y un paso para rules.py ≥ 90; un paso nuevo de cobertura en el job de pipeline-service en
  .github/workflows/ci.yml sin quitar pasos ni bajar umbrales; sin exclusiones; los comandos en AGENTS.md; las
  inyecciones J1 a J3 y P1 a P2 con los comandos de la CI; la casilla 57 de docs/08 y la entrada en docs/CHANGELOG.md,
  con las decisiones D375 a D382." Precisiones del owner: comprobar que el paso de cobertura no repite los tests;
  `.coverage` en `.gitignore`; `includes` por nombre exacto; el mensaje de J1 y los tiempos de `./gradlew test`; antes
  del commit, `dependsOn(tasks.test)` en la verificación para que nunca se salte sin `test.exec`.
- Decisiones:
  - D375: umbrales de NFR-16, transformador incluido, más `rules.py` ≥ 90 %. | Reversible: sí | Aprobado por: owner.
  - D376: JaCoCo 0.8.15 con el plugin de Gradle y contador `LINE`. | Reversible: sí | Aprobado por: owner.
  - D377: `pytest-cov==7.1.0` de desarrollo. | Reversible: sí | Aprobado por: owner.
  - D378: un paso nuevo en Java; "Test" más estricto y un paso para `rules.py` en `ai-service`. | Reversible: sí |
    Aprobado por: owner.
  - D379: sin exclusiones. | Reversible: sí | Aprobado por: owner.
  - D380: los comandos de cobertura en `AGENTS.md`. | Reversible: sí | Aprobado por: owner.
  - D381: demostración con inyecciones locales y los comandos de la CI. | Reversible: sí | Aprobado por: owner.
  - D382: `tools` queda fuera. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `.github/workflows/ci.yml`, 🟠 `AGENTS.md`,
  🟠 `docs/08-definition-of-done.md`, 🟠 `docs/CHANGELOG.md`.

## Sprint 8 — CI: imágenes y secretos (2026-12-05)
- Rama `ci/sprint-8-ci` (C3; NFR-01, NFR-14; casilla 58 de `08`). Dos jobs nuevos en `.github/workflows/ci.yml`, en
  paralelo con los existentes; `permissions: contents: read` sin cambios, sin secrets nuevos y sin tocar ningún paso:
  - `compose-images` (D383): `docker compose --env-file .env.example build`. Construye las imágenes de `ai-service` y
    `pipeline-service` desde un checkout limpio, sin levantar nada y sin leer ningún `.env`.
  - `secrets` (D384, D385): checkout con `fetch-depth: 0`; el binario oficial de `gitleaks` v8.30.1
    (`gitleaks_8.30.1_linux_x64.tar.gz`) se descarga en `$RUNNER_TEMP`, se verifica con `sha256sum -c` contra
    `551f6fc83ea457d62a0d98237cbad105af8d557003051f41f3e7ca7b3f2470eb`, tomado de
    https://github.com/gitleaks/gitleaks/releases/download/v8.30.1/gitleaks_8.30.1_checksums.txt (comprobado contra el
    archivo descargado), se extrae fuera del checkout y se ejecuta `gitleaks git --redact --no-banner --exit-code 1 .`
    con la configuración por defecto, sin allowlist. Sin `gitleaks-action`: con un repo personal no pediría licencia,
    pero usaría `GITHUB_TOKEN` y sería una action de terceros más.
- Pruebas en local, con el script del paso leído del propio `ci.yml` (D387); de `gitleaks` solo conteos:
  - Línea base sobre el repo: código 0, 168 commits escaneados, 0 hallazgos.
  - G1, repo desechable del scratchpad (`git init`, fuera del proyecto, sin remoto) con un token falso de forma `ghp_`
    generado al momento: código 1, 1 hallazgo.
  - G2, el checksum alterado: `sha256sum -c` falla y no se ejecuta nada.
  - G3, el token falso entra en un commit y se borra en el siguiente (no está en `HEAD`): código 1, 1 hallazgo; escanea
    el historial, no solo `HEAD`.
  - Los repos desechables se borran al terminar. Sin `--verbose` el log no muestra ningún detalle del hallazgo; con
    `--redact`, tampoco lo mostraría si se añadiera.
  - D1, `RUN false` al final de `ai-service/Dockerfile`, y D2, lo mismo en `pipeline-service/Dockerfile`: el build falla
    en ambos ("failed to solve"). Build limpio: código 0. En local con `-p pipemend-ci` para no sobrescribir las imágenes
    del owner; las imágenes `pipemend-ci-*` se borran después y las del owner siguen intactas.
- Hallazgo sobre los commits escaneados: `gitleaks git` no cuenta los merges. En este repo, 168 commits escaneados
  frente a `git rev-list --count HEAD` = 250 y `git rev-list --no-merges --count HEAD` = 168. En G3 contó 2 de 3: el
  commit que solo borra el archivo no entra en la cuenta. La comprobación del log del job tras el push se hace contra
  `git rev-list --no-merges --count HEAD` del PR, no contra `--count`.
- El build en frío de `pipeline-service` (Gradle dentro de la imagen, sin caché) tardó más de 10 minutos en local; en la
  CI se mide tras el push (D389).
- Casilla 58 marcada (D388). La 59 ("CI verde en la rama principal") se marca en C7, cuando la ejecución de CI en `main`
  sobre un merge que incluya estos jobs salga en verde, comprobado con `gh run list --branch main --workflow CI` en
  solo lectura y citando su id.
- Aprobación del owner (2026-12-05): "Apruebo la rama C3 ci/sprint-8-ci (NFR-14, NFR-01; casilla 58): en
  .github/workflows/ci.yml, un job compose-images con docker compose --env-file .env.example build sin levantar servicios
  ni leer .env, y un job secrets con checkout fetch-depth: 0 y el binario oficial de gitleaks v8.30.1 con sha256 fijado
  y verificado, ejecutado como gitleaks git --redact --no-banner --exit-code 1; permissions: contents: read sin cambios,
  sin secrets nuevos ni pasos quitados; la línea base local en modo git con --redact; las pruebas D1, D2, G1 y G2 en
  local (secreto falso solo en un repo desechable del scratchpad, sin push); la casilla 58 de docs/08 y la entrada en
  docs/CHANGELOG.md, con la casilla 59 para C7; con las decisiones D383 a D389." Precisiones del owner: G3 (secreto
  borrado en un commit posterior); el binario en `$RUNNER_TEMP`; la URL del `checksums.txt`; solo conteos de `gitleaks`.
- Decisiones:
  - D383: job `compose-images` sin levantar servicios ni `.env`. | Reversible: sí | Aprobado por: owner.
  - D384: binario oficial de `gitleaks` v8.30.1 con sha256 fijado y verificado, sin actions nuevas. | Reversible: sí |
    Aprobado por: owner.
  - D385: job `secrets` con `fetch-depth: 0`, `--redact` y la configuración por defecto. | Reversible: sí | Aprobado
    por: owner.
  - D386: permisos, secrets y pasos existentes sin cambios. | Reversible: sí | Aprobado por: owner.
  - D387: pruebas de fallo en local, el secreto falso solo en repos desechables del scratchpad. | Reversible: sí |
    Aprobado por: owner.
  - D388: casilla 58 aquí; la 59 en C7. | Reversible: sí | Aprobado por: owner.
  - D389: sin caché de buildx por ahora; se mide la duración tras el push. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `.github/workflows/ci.yml`, 🟠
  `docs/08-definition-of-done.md`, 🟠 `docs/CHANGELOG.md`.

## Sprint 8 — Script de demo (2026-12-05)
- Rama `feat/demo-script` (C4; casilla 63 de `08`, la parte de la demo). Nuevo `scripts/demo.sh`, ejecutable, en bash
  estricto (`set -euo pipefail`) con `curl` y `jq`, contra un stack de `docker compose` ya levantado y solo con la API
  pública de `06`:
  - Salud (`/actuator/health`, A.3 `/health`) y guarda del proveedor por A.4 `/v1/info`: si no es `mock`, sale con 4
    antes de cualquier otra llamada, salvo `--allow-real-provider` (D391). Nunca lee `.env`.
  - B.6: comprueba que `clean-1k.csv` y `dirty-1k.csv` están listadas y las lanza; un `409 DUPLICATE_INGESTION`
    reutiliza `existingBatchId`, así que se puede repetir sin `down -v` (D390).
  - B.2 cada segundo: `RECEIVED` y `RUNNING` esperan; `COMPLETED` sigue; `FAILED` y `REJECTED` salen con 7 imprimiendo
    `failureReason`; cualquier otro estado, con 5; pasado `DEMO_TIMEOUT_SECONDS` (180 por defecto), con 6.
  - Por lote: `counts`, `durationMs` y el invariante `read = direct + autoCorrected + quarantined` (si no, 8).
  - B.3 de `dirty-1k`, tres correcciones de B.5 y dos registros de cuarentena con su detalle de B.4 (motivo, severidad y
    `summary`). Lo que viene de los datos se imprime sin caracteres de control (`gsub("[\u0000-\u001f\u007f]"; "")`) y
    nunca se imprime el registro crudo; un valor `null` sale como `null`, sin comillas.
  - Configuración por variables de entorno (`PIPEMEND_API_URL`, `PIPEMEND_AI_URL`, `DEMO_TIMEOUT_SECONDS`), `curl -sS
    --max-time 10` por petición y códigos de salida 0 ok, 1 uso, 2 API inalcanzable o no sana, 3 falta una dependencia,
    4 proveedor no `mock`, 5 respuesta inesperada, 6 tiempo agotado, 7 lote `FAILED` o `REJECTED`, 8 invariante roto
    (D392, D393).
  - No cubre la IA apagada del guion de `08` §3.5 (paso 8), que exige parar un contenedor: queda para C7 (D396).
- Verificación: `bash -n` y `shellcheck` v0.10.0 (imagen `koalaman/shellcheck:v0.10.0`, solo en local; D394) sin
  avisos. Corridas reales con `POSTGRES_HOST_PORT=15432 PIPELINE_HOST_PORT=18080 AI_HOST_PORT=18000 docker compose -p
  pipemend-demo --env-file .env.example up --build -d` y `down -v --rmi local` al terminar:
  - Primera corrida, código 0: `clean-1k` 1000 directas en 433 ms; `dirty-1k` 950 directas, 30 autocorregidas y 20 en
    cuarentena en 614 ms; 44 solicitudes de IA sin caché, 6 aciertos y 0 llamadas al LLM; correcciones TRIM 3,
    NORMALIZE_CASE 3, PARSE_DATE 9, PARSE_NUMBER 12, MAP_TO_ENUM 6 y NULLIFY_TOKEN 3; cuarentena `AI_REVIEW_REQUIRED` 20.
  - Segunda corrida, código 0: los dos `409` reutilizan los lotes y los números son los mismos.
  - Guarda: `PIPEMEND_AI_URL` hacia un servidor estático en loopback cuyo `/v1/info` dice `anthropic`: código 4, sin
    ninguna llamada a la ingesta. Sin `jq` en el `PATH`: código 3. API en un puerto cerrado: código 2. Argumento
    desconocido: código 1.
  - Tras corregir el formato de `null` en las correcciones, una tercera corrida: código 0.
- Compatibilidad con el bash 3.2 de macOS: sin `declare -A`. Los lotes van en un array indexado paralelo a `SAMPLES`
  (`BATCH_IDS[i]`) y los bucles recorren el índice; el comportamiento no cambia. Verificado de nuevo: `bash -n` y
  `shellcheck` v0.10.0 limpios; en la imagen `bash:3.2` (GNU bash 3.2.57), `bash -n` limpio, `--help` con código 0 y la
  prueba sin `jq` con código 3. Con un stack nuevo en `-p pipemend-demo` y los mismos puertos alternos (arranque en 18
  s con la caché de build), una corrida con código 0 (los mismos números: `clean-1k` 1000 directas; `dirty-1k` 950,
  30 y 20; 44 solicitudes y 6 aciertos de caché) y la del `409` con código 0; `down -v --rmi local` al terminar.
- README y `AGENTS.md` sin cambios: la demo entra en el README en C5 (D395).
- Aprobación del owner (2026-12-05): "Apruebo la rama C4 feat/demo-script (casilla 63, demo): scripts/demo.sh en bash
  estricto con curl y jq, solo la API pública de docs/06 contra el stack ya levantado (salud, guarda de proveedor por
  /v1/info con salida 4 salvo --allow-real-provider, muestras clean-1k y dirty-1k con el 409 reutilizando
  existingBatchId, espera con timeout, invariante, métricas, ejemplos de corrección y cuarentena), sin leer .env, con la
  tabla de códigos de salida; verificado con bash -n, shellcheck v0.10.0 en Docker, dos corridas reales en -p
  pipemend-demo --env-file .env.example con puertos alternos y down -v, y las pruebas de guarda, dependencias y API
  caída; README y AGENTS.md para C5; la entrada en docs/CHANGELOG.md, con las decisiones D390 a D396." Precisiones del
  owner: puertos alternos por variables del shell y `down -v --rmi local`; `RECEIVED`/`RUNNING` esperan, `FAILED`/
  `REJECTED` salen con 7 y `failureReason`, cualquier otro estado con 5; lo que viene de los datos sin caracteres de
  control y nunca el registro crudo; antes del commit, sin `declare -A` para el bash 3.2 de macOS.
- Decisiones:
  - D390: `clean-1k` y `dirty-1k` por el endpoint de muestras, idempotente con el `409`. | Reversible: sí | Aprobado
    por: owner.
  - D391: guarda del proveedor por `/v1/info`; nunca lee `.env`. | Reversible: sí | Aprobado por: owner.
  - D392: variables de entorno, timeouts y tabla de códigos de salida. | Reversible: sí | Aprobado por: owner.
  - D393: `bash`, `curl` y `jq`, comprobadas al inicio. | Reversible: sí | Aprobado por: owner.
  - D394: `shellcheck` v0.10.0 en Docker, solo en local. | Reversible: sí | Aprobado por: owner.
  - D395: README y `AGENTS.md` para C5. | Reversible: sí | Aprobado por: owner.
  - D396: la IA apagada del guion, en C7. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`.

## Sprint 8 — README completo (2026-12-05)
- Rama `docs/readme-v1` (C5; casillas 36, 63, 64, 67 y 68 de `08`). `README.md` reescrito en inglés (D397): pitch de
  tres líneas, diagrama Mermaid del flujo ETL (de `04` §4 y §5), stack, quickstart, demo de cinco minutos con
  `scripts/demo.sh`, captura de texto de una corrida real, resultados de evaluación, decisiones clave (ADR-0001 a
  ADR-0009), "How to switch LLM provider", limitaciones y alcance, roadmap, tests, documentación, Status y licencia.
  - Sin GIF (D398), por el punto de control del inicio del Sprint 8 (D350): la captura es la salida de una corrida real
    de `scripts/demo.sh` con `mock` el 2026-12-05, pegada sin tocar, con una línea que dice que ids y duraciones varían
    y que corrió en los puertos alternos 18080 y 18000. El motivo queda aquí y en la casilla 63, no en el README.
  - Resultados (D399): enlaces a los dos reportes de `reports/` con una línea de qué mide cada uno, sin números escritos
    a mano; la línea de NFR-10 aprobada en el cierre del Sprint 7, enlazada al CHANGELOG.
  - "How to switch LLM provider" (D402): `mock` (CI y su reporte), `openai_compatible` (Ollama en CPU, corrida 1 de
    "Sprint 5 — Prueba manual con LLM real": el lote terminó `COMPLETED` y las llamadas lentas degradaron a
    `AI_UNAVAILABLE`) y `anthropic` (el reporte de `claude-haiku-5-5`), con la advertencia en negrita de configurar un
    límite de gasto, los topes `AI_MAX_CALLS_PER_BATCH` y `LLM_MAX_CALLS_PER_DAY` y la guarda de `demo.sh`. Sin
    corridas de pago.
  - Limitaciones (D403): las cinco mínimas de la casilla 68; Swagger UI de `ai-service` desde el CDN (C1d); bash 3.2+,
    `curl` y `jq` para `demo.sh`; un `200` vacío en `/health` de `ai-service` haría fallar `/actuator/health` en lugar
    de dar la IA como desconocida (leído en el código, no reproducido); la variabilidad de `NULLIFY_TOKEN` con el LLM
    real y NFR-13 sin medir; NFR-10 de un solo portátil y NFR-18 solo en Linux amd64; `SCHEMA_DRIFT_UNRESOLVED` sin
    FR-05.
  - Alcance (D400, casilla 36): tabla de FR-02, 03, 05, 16, 20, 21 y 22 y de NFR-10, 13, 15 y 18 con su estado y
    motivo, de `02`, `03` y este CHANGELOG.
  - Roadmap, cada punto con su fuente en `/docs`: FR-05 y FR-02 (notas de recorte de `02`: "queda como siguiente
    paso"); FR-21 y FR-22 (recortados en `02`); un prompt nuevo para `NULLIFY_TOKEN` ("Sprint 7 — Cierre", pendientes:
    "cambiar el prompt pediría `triage_v2`"); Swagger UI servido en local ("Sprint 8 — Swagger UI de ai-service",
    D374); autenticación, dashboard visual, reprocesado automático de la cuarentena y deduplicación entre filas (`01`,
    tabla "Fuera del alcance", "Mejora futura"); capa analítica ELT/dbt (`01`, misma tabla, "Posible fase 2"); perfil
    opcional de observabilidad en Compose (`01` X-15, "Could solo después de `v1.0`"). `AsyncItemProcessor` no entra:
    está en X-10.
  - Status (D405): "Sprint 8 of 8 in progress"; `v1.0` se declara tras la aceptación final (C7).
- Swagger (D401, casilla 64): **queda abierta.** Recorriendo con `jq` `/v3/api-docs` y `/openapi.json` en el stack de
  verificación, las 9 operaciones de `/api/v1`, `/actuator/health` y las 3 de `ai-service` tienen `summary`,
  `description` y un ejemplo por respuesta con cuerpo (lo exigen ya `OpenApiDocumentationTest.ac_18_3_…`,
  `d282_theActuatorHealthOfPartBIsDocumentedLikeTheRest` y `test_openapi_docs.py`). Pero el Swagger del pipeline
  también lista `/actuator`, `/actuator/metrics`, `/actuator/metrics/{requiredMetricName}` y `/actuator/info` sin
  `description` ni ejemplos. Arreglarlo es código (documentarlas u ocultarlas de la spec): otra rama con su plan.
- Verificación (D404):
  - Comprobación de enlaces del README (script desechable): 25 enlaces relativos, 0 rotos; los 2 externos no se
    descargan.
  - Suite de `tools`: 42 tests, incluido el de enlaces a `reports/`.
  - Un `git clone` del repo en el scratchpad solo como checkout limpio; los comandos, desde el README nuevo: en el clon,
    `cp .env.example .env` (su propio `.env`) y `POSTGRES_HOST_PORT=15432 PIPELINE_HOST_PORT=18080 AI_HOST_PORT=18000
    docker compose -p pipemend-readme up --build -d --wait`; las cinco URL del quickstart (ambos Swagger, ambos health
    y `/v1/info`) dan `200`; `scripts/demo.sh` con las URL alternas, código 0; `down -v --rmi local` y el clon borrado.
    Los volúmenes e imágenes del owner siguen intactos.
- Casillas 36, 63, 67 y 68 marcadas; la 64, abierta.
- Aprobación del owner (2026-12-05): "Apruebo la rama C5 docs/readme-v1 (casillas 36, 63, 64, 67 y 68): README completo
  en inglés con pitch, diagrama Mermaid, stack, quickstart, demo de 5 minutos con scripts/demo.sh y una captura de
  texto de una corrida real en lugar de GIF, resultados con enlaces a reports/ sin números a mano y la línea de NFR-10
  ya aprobada, decisiones clave con enlaces a los ADR, "How to switch LLM provider" apoyada en Ollama (Sprint 5) y Haiku
  (B4) con la advertencia de límite de gasto y sin corridas de pago, limitaciones y alcance con la tabla de FR y NFR
  Should, y roadmap; Status en "Sprint 8 of 8 in progress"; la revisión de ambos Swagger con los tests de AC-18.3 (un
  hueco sería otra rama); la verificación con la suite de tools, la comprobación de enlaces y el README seguido en un
  clon desechable con puertos alternos y down -v --rmi local; las casillas 36, 63, 64, 67 y 68 de docs/08 y la entrada
  en docs/CHANGELOG.md, con las decisiones D397 a D405." Precisiones del owner: roadmap sin `AsyncItemProcessor` y con
  la fuente de cada punto; la línea de la captura (mock, fecha, ids y duraciones variables); la limitación del health
  por su efecto visible, sin nombres de clases.
- Decisiones:
  - D397: estructura del README en inglés. | Reversible: sí | Aprobado por: owner.
  - D398: sin GIF; captura de texto de `demo.sh`. | Reversible: sí | Aprobado por: owner.
  - D399: resultados por enlaces y la línea de NFR-10 ya aprobada. | Reversible: sí | Aprobado por: owner.
  - D400: casilla 36 con la tabla de Should y Could. | Reversible: sí | Aprobado por: owner.
  - D401: casilla 64 por tests y revisión a mano; un hueco es otra rama. | Reversible: sí | Aprobado por: owner.
  - D402: casilla 67 con `mock`, Ollama y Haiku, sin corridas de pago. | Reversible: sí | Aprobado por: owner.
  - D403: casilla 68 con las mínimas y las añadidas. | Reversible: sí | Aprobado por: owner.
  - D404: verificación en un clon desechable, enlaces y `tools`. | Reversible: sí | Aprobado por: owner.
  - D405: Status "Sprint 8 of 8 in progress". | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: ninguno. Sin cambios de código.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/08-definition-of-done.md`, 🟠
  `docs/CHANGELOG.md`. `README.md`, nombrado en la frase.

## Sprint 8 — Swagger de actuator (2026-12-05)
- Rama `docs/NFR-09-actuator-openapi` (NFR-09, AC-18.3; casilla 64 de `08`), por decisión del owner sobre el hueco que
  dejó abierto C5: las cuatro operaciones de actuator que el Swagger de `pipeline-service` mostraba sin descripción ni
  ejemplos.
- `OpenApiConfiguration`: un segundo `OpenApiCustomizer`, `actuatorEndpointsDocumentation`, con el mismo mecanismo que
  `/actuator/health` (D406). `GET /actuator`, `/actuator/info`, `/actuator/metrics` y
  `/actuator/metrics/{requiredMetricName}` llevan `description` y, en su `200`, una descripción y un ejemplo para cada
  tipo de contenido que declara springdoc. Los `summary` de springdoc se conservan; no se quita ni se oculta nada y
  `management.endpoints` no cambia. El javadoc de la clase ya no dice que `info` y `metrics` quedan con la
  documentación genérica.
  - Ejemplos con la forma de las respuestas reales, comprobada en un stack aparte (`-p pipemend-probe`, puertos
    alternos, `down -v --rmi local`): `/actuator` con `_links` de los seis enlaces que responde; `/actuator/info` con
    `{}`, porque no hay contribuidores; `/actuator/metrics` con `names`, incluidos los medidores `pipemend.*` de NFR-09,
    que la descripción aclara que aparecen tras el primer lote (sin lotes no hay ninguno); el detalle con
    `pipemend.records.processed` (`name`, `measurements`, `availableTags`, sin `description` ni `baseUnit`, que el
    contador no define).
  - El `404` de `/actuator/metrics/{requiredMetricName}`: la respuesta real a un medidor inexistente es `404` con
    `Content-Length: 0`, sin cuerpo. Se documenta solo con su descripción ("No meter with that name; the body is
    empty"), sin `content` (D408).
- `OpenApiDocumentationTest.nfr_09_everyActuatorOperationIsDocumentedLikeTheRest`, método nuevo (D409): las rutas
  `/actuator*` de la spec son exactamente cinco operaciones (las cuatro y `/actuator/health`); cada respuesta con cuerpo
  pasa por el mismo `assertDocumented`; la única respuesta sin cuerpo es el `404` del detalle, con descripción, y
  `GET /actuator/metrics/no.such.meter` responde `404` con el cuerpo vacío; las claves de primer nivel de cada ejemplo
  existen en la respuesta real del mismo endpoint (`jvm.memory.used` para el detalle, porque antes de un lote no hay
  medidores `pipemend.*`) (D407). `assertDocumented` y los demás métodos no cambian.
- `docs/06` y `contracts/` sin cambios (D410): la Parte B de `06` lista `/actuator/health` porque la demo y la CI
  dependen de su forma; `info` y `metrics` son los endpoints estándar que exige NFR-09 (`03`), documentarlos en Swagger
  no cambia su comportamiento, y `contracts/` solo guarda la spec de `ai-service`.
- Inyecciones (suite completa con `--rerun-tasks`, archivo restaurado después); todos los tests que fallan:
  - I1, sin la descripción de `/actuator/info`: `OpenApiDocumentationTest.nfr_09_everyActuatorOperationIsDocumentedLikeTheRest`.
  - I2, `names` cambiado a `metricNames` en el ejemplo de `/actuator/metrics`: el mismo, por las claves frente a la
    respuesta real.
  - I3, `env` añadido a `management.endpoints.web.exposure.include` solo en la inyección: el mismo, por el conjunto
    exacto de operaciones.
- Suite limpia: 873 tests, 0 fallos (872 + 1); `jacocoTestCoverageVerification` y `spotlessCheck` limpios.
- Casilla 64 marcada (D411).
- Aprobación del owner (2026-12-05): "Apruebo la rama docs/NFR-09-actuator-openapi (NFR-09, AC-18.3; casilla 64): en
  OpenApiConfiguration, descripción y un ejemplo por respuesta con cuerpo para /actuator, /actuator/info,
  /actuator/metrics y /actuator/metrics/{requiredMetricName} con el mismo mecanismo que /actuator/health, el 404 sin
  cuerpo documentado solo con su descripción, sin quitar ni ocultar nada ni tocar management; un método nuevo en
  OpenApiDocumentationTest con el conjunto exacto de operaciones de actuator, assertDocumented en las respuestas con
  cuerpo, el 404 vacío comprobado por HTTP y las claves de los ejemplos frente a las respuestas reales, declarado en
  Existing tests changed; docs/06 y contracts sin cambios; las inyecciones I1 a I3 con la suite completa
  --rerun-tasks; la casilla 64 de docs/08 y la entrada en docs/CHANGELOG.md, con las decisiones D406 a D411."
  Precisión del owner: si el `404` real trajera cuerpo, documentarlo con su ejemplo; trajo cuerpo vacío.
- Decisiones:
  - D406: el mismo mecanismo de `OpenApiCustomizer` para las cuatro operaciones. | Reversible: sí | Aprobado por: owner.
  - D407: ejemplos con la forma real, comprobada por el test. | Reversible: sí | Aprobado por: owner.
  - D408: el `404` sin cuerpo, solo con descripción. | Reversible: sí | Aprobado por: owner.
  - D409: método nuevo con el conjunto exacto de operaciones de actuator. | Reversible: sí | Aprobado por: owner.
  - D410: `docs/06` y `contracts/` sin cambios. | Reversible: sí | Aprobado por: owner.
  - D411: casilla 64 con los tests de ambos servicios. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: `OpenApiDocumentationTest` gana el método
  `nfr_09_everyActuatorOperationIsDocumentedLikeTheRest`; ningún método ni aserción existente cambia.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/08-definition-of-done.md`, 🟠
  `docs/CHANGELOG.md`.

## Sprint 8 — Coherencia de /docs (2026-12-05)
- Rama `docs/docs-coherence` (C6; casillas 65 y 66 de `08`), *time-box* de 1,5 h; usados ≈ 75 min (≈ 55 en la primera
  pasada y ≈ 20 en la lectura de aserciones que pidió el owner). Solo cambia `/docs` (D414).
- Método (D412, D418): primero `06` de forma mecánica, después los AC de `02`. La spec de `ai-service` es la de
  `contracts/` (igual a la servida por AC-18.4); para el pipeline bastaron los controladores, los records de respuesta y
  el listado de operaciones y códigos de `/v3/api-docs` sacado en C5 (ver la desviación de D418). Clasificación por
  rastro de decisión (D413).
- Revisado sin discrepancias (conteos):
  - `06` Parte B: 10 rutas vigentes más `/actuator/health` frente a los 6 controladores (las 2 recortadas, marcadas);
    los parámetros de consulta de las 4 rutas con filtros; los códigos HTTP de las 7 secciones B.1 a B.6 frente a la spec
    (el `200` lo da el ejemplo y el `400` por UUID inválido, la regla general); 12 `code` de error, todos en el código;
    los campos de los ejemplos de B.1 (202 y 409), B.3, B.4, B.5 y B.6 frente a `IngestionResponse`,
    `ApiExceptionHandler`, `MetricsSummary`, `QuarantineDetail`, `QuarantineListItem`, `CorrectionResponse` y
    `SampleResponse`; las cabeceras `Location` (202), `X-Request-Id`, `X-Batch-Id` y `Allow` (405).
  - `06` Parte A: los 11 `code` de A.5, todos en `ai-service`; las cabeceras. Los cuerpos de A.1 los fijan los tests de
    contrato existentes con las fixtures compartidas.
  - `02`, los 81 AC Must (AC-20.3 incluido), con dos niveles de cotejo:
    - Aserciones leídas (36): FR-06 (AC-06.1 a 06.7), FR-08 (AC-08.1 a 08.8), FR-09 (AC-09.1 a 09.5), FR-10 (AC-10.1
      a 10.6), FR-11 (AC-11.1 a 11.3) y FR-14 (AC-14.1 a 14.4), más AC-04.1, AC-13.2 y AC-18.2. Las de los AC de FR-08
      que nombran el AC solo en el docstring (`ai-service`) se leyeron en las funciones que lo citan.
    - Solo por nombre del test frente al texto del AC (45): FR-01, FR-04 (salvo AC-04.1), FR-07, FR-12, FR-13 (salvo
      AC-13.2), FR-15, FR-17, FR-18 (salvo AC-18.2), FR-19 y AC-20.3.
    - Ninguna discrepancia en ninguno de los dos niveles más allá de las de la tabla.
  - `02`: 8 motivos de cuarentena de §5 iguales al enum `QuarantineReason`; los AC Should de FR-03, FR-16 y FR-20 con test salvo AC-03.3 (abajo); FR-02, FR-05 (salvo
    AC-05.1, el `REJECTED`), FR-21 y FR-22 sin tests porque están recortados y marcados.
- Discrepancias (D415):

  | # | Doc | Código o test | Evidencia | Tipo | Resolución |
  |---|---|---|---|---|---|
  | 1 | `02` AC-08.8: el tope diario aplica a `/v1/triage` y a `/v1/schema-drift/analyze` | `/v1/schema-drift/analyze` no existe | FR-05 recortado (owner, 2026-12-01); nota de `06` A.2; "Sprint 6 — Cierre", pendientes obsoletos | Doc desactualizado | Nota en AC-08.8 |
  | 2 | `02` AC-19.2: produce `*.dirty.csv` y `*.labels.csv` | El generador escribe `dirty-{n}.csv` y `dirty-{n}.labels.csv`; las columnas coinciden | `10` §5; `test_ac_19_3_committed_dirty_1k_matches_the_generator` | Doc desactualizado | Nota en AC-19.2 |
  | 3 | `06` B.2: el ejemplo muestra `schemaMapping` como `{ "strategy": "IDENTITY" }`, sin decir que está resumido | La respuesta lleva `mapping`, `strategy`, `ignoredHeaders` y `missingOptionalFields` | `05` §5; respuesta real de la corrida de B4 | Doc incompleto | Nota en B.2 que remite a `05` §5 |
  | 4 | `03` l.116 (NFR-09): el indicador de IA informa `UNKNOWN` cuando la IA "no responde o no está ok" | Con un `200` de cuerpo vacío, `AiServiceHealthIndicator` lanza fuera de su `catch` en lugar de dar `UNKNOWN` | Nota del owner (2026-11-29); el código de `health()` | Código mal | Sin cambio aquí; resuelta en `fix/NFR-09-health-empty-body` (entrada "Sprint 8 — Health de ai-service con cuerpo vacío") |
  | 5 | `02` AC-03.3: muestras mínimas (`clean-1k`, `dirty-1k`, `dirty-10k`, `drift-legacy-headers`, `raw-natural-2k`; `dirty-1k.json` recortado) | Las muestras existen y se sirven (listado de B.6 en C4 y C5), pero ningún test comprueba el conjunto: `SamplesEndpointTest` usa archivos sintéticos | `d300_theListingHasTheCsvSamplesByNameWithoutGroundTruth` | Falta test | Sin cambio aquí; resuelta en `test/FR-03-sample-set` (entrada "Sprint 8 — Conjunto de muestras") |

- Casilla 65 **abierta** (D417): la revisión está completa, pero quedan abiertas la #4 (código) y la #5 (test).
- Casilla 66 (D416), marcada:
  - Recorrido de D1–D411 con las categorías de `09` §5.2. Candidatas revisadas, ninguna pide ADR: D1 `uv` (herramienta de
    build, sin versión mayor de runtime); D37 (contenido inicial de `country-aliases.v1.yaml` al crearlo, no un cambio);
    D150 (`MAP_TO_ENUM` con su propio umbral, sin cambiar defaults); D155, D156, D161 y D166 (interpretaciones de la
    primera implementación de los verificadores, todas más estrictas, aprobadas en el Sprint 4); D223 (constantes del
    circuito con su cita a NFR-07); D282 y D287 (documentación y comportamiento local del indicador); D22, D352, D375,
    D383 a D385 (herramientas de CI); Resilience4j, springdoc y WireMock (bibliotecas, no infraestructura). Los cierres
    de los Sprints 4, 5 y 6 ya decían "ninguna decisión pide ADR".
  - Sin tablas, índices únicos ni CHECK nuevos tras el diseño: solo `V1__spring_batch_schema.sql` y
    `V2__core_tables.sql`.
  - (a) Allowlist: las 6 operaciones de `CorrectionCatalog` con los mismos campos que `02` §4 (`RENAME_COLUMN` fuera
    del catálogo, FR-05 recortado); 6 verificadores, uno por operación; los 7 códigos de `VerificationCode` iguales a
    los de AC-10.5, que incluyen los 4 de ADR-0008.
  - (b) Umbrales y valores por defecto: los 13 de `04` §8 iguales en `.env.example` y en los valores por defecto del
    código (`application.yml` y `ai-service/app/config.py`), entre ellos `AI_MIN_CONFIDENCE` 0.85,
    `AI_ENUM_MIN_CONFIDENCE` 0.90, `AI_MAX_CALLS_PER_BATCH` 500, `PIPELINE_CHUNK_SIZE` 100 y `LLM_MAX_CALLS_PER_DAY`
    2000.
  - Ninguna diferencia sin ADR, así que nada que consultar como 🔴.
- Aprobación del owner (2026-12-05): "Apruebo la rama C6 docs/docs-coherence (casillas 65 y 66), con time-box de 1,5 h:
  revisión de docs/06 frente a las specs reales y el código, y de docs/02 AC por AC frente a sus tests, registrada en una
  tabla de discrepancias en docs/CHANGELOG.md con la clasificación por rastro de decisión; solo se corrigen docs/02 y
  docs/06 cuando el doc está desactualizado, y lo que sea de código u otros documentos se lista con una rama propuesta;
  la tabla de decisiones sin ADR según 09 §5.2, con cualquier ADR necesario como Proposed en una rama aparte; parar al
  cumplir el time-box e informar; las casillas 65 y 66 de docs/08 solo si se cumplen; con las decisiones D412 a D418."
  Precisiones del owner: la discrepancia de NFR-09 como "código mal" con su rama propuesta; la comparación mecánica de
  allowlist, verificadores y umbrales en la casilla 66.
- Decisiones:
  - D412: orden de la revisión, primero `06` y después `02`. | Reversible: sí | Aprobado por: owner.
  - D413: clasificación por rastro de decisión. | Reversible: sí | Aprobado por: owner.
  - D414: solo se corrigen `02` y `06`; lo demás se lista. | Reversible: sí | Aprobado por: owner.
  - D415: tabla de discrepancias con conteos de lo revisado. | Reversible: sí | Aprobado por: owner.
  - D416: casilla 66 por recorrido de D-xxx y comparación mecánica. | Reversible: sí | Aprobado por: owner.
  - D417: casilla 65 solo sin discrepancias de código abiertas. | Reversible: sí | Aprobado por: owner.
  - D418: la spec real del pipeline sale de un stack aparte (`-p pipemend-docs`, puertos alternos, `down -v --rmi
    local`), y la de `ai-service` de `contracts/`, que el test de AC-18.4 mantiene igual a la servida. | Reversible: sí
    | Aprobado por: owner.
    - Desviación: el build en frío del stack pasó de 10 min y se paró sin terminar (limpiado con `down -v --rmi local`
      y la imagen suelta `pipemend-docs-ai-service` borrada); para la spec del pipeline se usó el listado de
      operaciones y códigos de `/v3/api-docs` sacado en C5, más los controladores y los records de respuesta.
- Tests existentes que cambian: ninguno. Sin cambios de código.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/02-requisitos-funcionales.md`, 🟠
  `docs/06-contrato-api.md`, 🟠 `docs/08-definition-of-done.md`, 🟠 `docs/CHANGELOG.md`.

## Sprint 8 — Health de ai-service con cuerpo vacío (2026-12-05)
- Rama `fix/NFR-09-health-empty-body` (NFR-09; discrepancia #4 de "Sprint 8 — Coherencia de /docs"). NFR-09 (`03`
  l.116) pide `UNKNOWN` cuando la IA "no responde o no está `ok`" y nunca `DOWN`. Con un `200` de cuerpo vacío,
  `AiServiceHealthIndicator` pasaba `null` a `readTree`, que lanzaba `IllegalArgumentException` fuera de su `catch`, y
  `/actuator/health` fallaba.
- Reproducido antes del arreglo (D422) con los tests nuevos en rojo:
  - cuerpo vacío con y sin `Content-Type`: `java.lang.IllegalArgumentException: argument "content" is null`;
  - solo espacios: `expected: {"reason"="ai-service did not answer /health"} but was: {"status"="unexpected answer"}`
    (Jackson lo leía como `MissingNode`);
  - no JSON, `[]`, `"ok"`, `42` y `null` ya daban `UNKNOWN` y pasaron también antes del arreglo.
- Arreglo (D419): el cuerpo se lee como texto y, si es `null` o está en blanco, se devuelve el mismo `UNKNOWN` con
  `reason: "ai-service did not answer /health"` que dan el error HTTP y el servicio inalcanzable (un `noAnswer()`
  compartido). Sin `catch` nuevo ni más amplio. `ok` → `UP`, `degraded` y otros estados → `UNKNOWN`, sin respuesta →
  `UNKNOWN`, nunca `DOWN`: sin cambios.
- Cuerpos raros (D420): vacío y solo espacios → `reason` (el de solo espacios cambia de "unexpected answer" a
  `reason`, declarado); no JSON → `reason`; JSON que no es objeto (`[]`, `"ok"`, `42`, `null`) → `status: "unexpected
  answer"`, sin repetir el cuerpo. Los tres últimos casos no cambian y quedan fijados por tests.
- `AiServiceHealthIndicatorTest`, métodos nuevos (D421): `nfr_09_anEmpty200IsUnknownLikeNoAnswer` (vacío con y sin
  `Content-Type`, solo espacios), `nfr_09_aBodyThatIsNotJsonIsUnknown` y
  `nfr_09_jsonThatIsNotAnObjectIsUnknownAndNotEchoed` (`[]`, `"ok"`, `42`, `null`). Los cinco `d287_…` sin tocar.
- Inyección (D423), el arreglo revertido, suite completa con `--rerun-tasks`: fallan los tres casos de
  `nfr_09_anEmpty200IsUnknownLikeNoAnswer` y ningún otro test.
- Suite limpia: 881 tests, 0 fallos (873 + 8); `jacocoTestCoverageVerification` y `spotlessCheck` limpios.
- Documentación (D424): la fila #4 de "Sprint 8 — Coherencia de /docs" pasa a resuelta; el README deja de listar la
  limitación del `/health` vacío; `03` no cambia. Queda cerrado el pendiente que venía de la nota del owner del
  2026-11-29 ("Sprint 6 — Cierre" y "Sprint 7 — Cierre", pendientes vigentes), sin editar esas entradas. La casilla 65
  sigue abierta por la discrepancia #5 (AC-03.3).
- Aprobación del owner (2026-12-05): "Apruebo la rama fix/NFR-09-health-empty-body (NFR-09): en
  AiServiceHealthIndicator, un 200 con cuerpo null o en blanco da UNKNOWN con la reason existente, mediante una
  comprobación explícita y sin catch nuevo; reproducido antes con tests nfr_09_ en rojo; tests nuevos en
  AiServiceHealthIndicatorTest para el cuerpo vacío (con y sin Content-Type, y solo espacios), el no JSON y el JSON que
  no es objeto ([], "ok", 42, null), sin tocar los d287_, declarado en Existing tests changed; la inyección del arreglo
  revertido con la suite completa --rerun-tasks; la fila #4 de C6 y una entrada nueva en docs/CHANGELOG.md y la
  limitación quitada del README; docs/03 sin cambios; con las decisiones D419 a D424."
- Decisiones:
  - D419: comprobación explícita del cuerpo `null` o en blanco, sin `catch` nuevo. | Reversible: sí | Aprobado por:
    owner.
  - D420: el blanco como vacío; no JSON y JSON que no es objeto, como hoy, fijados por tests. | Reversible: sí |
    Aprobado por: owner.
  - D421: métodos `nfr_09_…` nuevos sin tocar los `d287_…`. | Reversible: sí | Aprobado por: owner.
  - D422: primero el test en rojo. | Reversible: sí | Aprobado por: owner.
  - D423: inyección del arreglo revertido. | Reversible: sí | Aprobado por: owner.
  - D424: fila #4 de C6, entrada nueva y README; `03` sin cambios. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: `AiServiceHealthIndicatorTest` gana tres métodos `nfr_09_…`; los `d287_…` no cambian.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/CHANGELOG.md`.

## Sprint 8 — Conjunto de muestras (2026-12-05)
- Rama `test/FR-03-sample-set` (AC-03.3; discrepancia #5 de "Sprint 8 — Coherencia de /docs"). Nuevo
  `SampleSetTest`, con el `SampleCatalog` real (la clase que lista el endpoint) sobre `../data/samples`, el mismo origen
  que copia la imagen; sin Spring ni mocks (D425):
  - `ac_03_3_theCatalogListsExactlyTheCurrentMinimumSamples`: el listado es exactamente `clean-1k.csv`,
    `dirty-10k.csv`, `dirty-1k.csv`, `drift-legacy-headers.csv` y `raw-natural-2k.csv`, y `dirty-1k.json` no existe,
    por el recorte de FR-02 (nota del owner del 2026-12-01 en `02`, que no necesita otra) (D426).
  - `ac_03_3_dirty1kHasItsGroundTruthAndRawNatural2kHasNone`: `dirty-1k.labels.csv` existe y no está vacío;
    `raw-natural-2k.labels.csv` no existe. `dirty-10k.labels.csv` no se comprueba: AC-03.3 no lo pide (D427).
- Inyecciones (D428), con la constante del directorio apuntada a una copia de `data/samples` en el scratchpad, suite
  completa con `--rerun-tasks`; `data/samples` sin tocar y las copias borradas al terminar; todos los tests que fallan:
  - I1, a la copia le falta `raw-natural-2k.csv`: `SampleSetTest.ac_03_3_theCatalogListsExactlyTheCurrentMinimumSamples`.
  - I2, la copia tiene un `extra.csv`: el mismo.
  - I3, a la copia le falta `dirty-1k.labels.csv`: `SampleSetTest.ac_03_3_dirty1kHasItsGroundTruthAndRawNatural2kHasNone`.
  - I4, la copia tiene un `raw-natural-2k.labels.csv`: el mismo.
- Suite limpia: 883 tests, 0 fallos (881 + 2); `jacocoTestCoverageVerification` y `spotlessCheck` limpios.
- Documentación (D429): la fila #5 de "Sprint 8 — Coherencia de /docs" pasa a resuelta; la casilla 65 de `08` se marca
  con la revisión de C6 tal como fue (`06` mecánico; `02` en dos niveles, 36 AC Must con aserciones leídas y 45 por
  nombre del test; las discrepancias #4 y #5 resueltas en sus ramas).
- Aprobación del owner (2026-12-05): "Apruebo la rama test/FR-03-sample-set (AC-03.3; casilla 65): SampleSetTest con el
  SampleCatalog real sobre ../data/samples, sin Spring ni mocks, exigiendo el conjunto exacto de las 5 muestras
  vigentes, la ausencia de dirty-1k.json por el recorte de FR-02, dirty-1k.labels.csv presente y no vacío y
  raw-natural-2k sin labels; sin tocar data/samples, docs/02, código de producción ni tests existentes; las inyecciones
  I1 a I4 con la constante del directorio apuntada a una copia en el scratchpad y la suite completa --rerun-tasks; la
  fila #5 de C6, la casilla 65 de docs/08 y la entrada nueva en docs/CHANGELOG.md, con las decisiones D425 a D429."
  Precisión del owner: la evidencia de la casilla 65 describe la revisión de C6 tal como fue, sin decir que todo se
  leyó a nivel de aserción.
- Decisiones:
  - D425: `SampleCatalog` real sobre `data/samples`, sin Spring ni mocks. | Reversible: sí | Aprobado por: owner.
  - D426: conjunto exacto de las 5 muestras y ausencia de `dirty-1k.json` por el recorte de FR-02. | Reversible: sí |
    Aprobado por: owner.
  - D427: ground truth de `dirty-1k` presente y ninguno para `raw-natural-2k`. | Reversible: sí | Aprobado por: owner.
  - D428: inyecciones sobre copias en el scratchpad. | Reversible: sí | Aprobado por: owner.
  - D429: fila #5 resuelta, casilla 65 y entrada nueva. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: ninguno.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/08-definition-of-done.md`, 🟠
  `docs/CHANGELOG.md`.

## Sprint 8 — Cierre (2026-12-06)
- Hecho (`07` §6): las ramas del plan ajustado del Sprint 8 y las que salieron de sus revisiones, todas en `main` con
  #98 y la CI en verde.
  - #85 revisión de los Must (C0); #86 invariante de `clean-1k` (C1); #87 pureza del validador (C1b); #88 chunk y
    escritura por lotes (C1c); #89 Swagger UI de `ai-service` (C1d); #90 cobertura en la CI (C2); #91 imágenes y
    `gitleaks` en la CI (C3); #92 `scripts/demo.sh` (C4); #93 README completo (C5); #94 Swagger de actuator; #95
    coherencia de `/docs` (C6); #96 health de `ai-service` con cuerpo vacío; #97 conjunto de muestras; #98 `dev` →
    `main`.
  - CI en `main`: ejecución `47595775739` sobre `e9bc35b`, `success` (D434).
- Recorrido de la DoD de `08` (D430, D431):
  - §1 (por PR) y §2 (por sprint) son plantillas que se aplican a cada PR y a cada cierre; quedan sin marcar. Para el
    Sprint 8, §2 se cumple así: entregables en `main` con la CI en verde; demo con `scripts/demo.sh` en las corridas de
    C4 y C5; tag `v1.0`, que crea el owner; esta entrada; ningún test deshabilitado.
  - §3: marcadas 35, 37, 38, 53, 56 y 59, cada una con su evidencia citada en `08`. La 53 con el clon limpio de C5 y sus
    diferencias frente al literal escritas (`-p pipemend-readme` con puertos alternos y `-d --wait`, solo para convivir
    con el stack del owner) (D432). Todas las casillas de §3 quedan marcadas.
- Guion de aceptación de `08` §3.5: ejecución recortada por el owner (nota fechada en §3.5) (D433). Evidencia por paso:

  | Paso | Evidencia previa | Estado |
  |---|---|---|
  | 1–2. Clon, `up`, `healthy`, ambos Swagger | "Sprint 8 — README completo" (clon en otro directorio, 5 URL con `200`) | Con evidencia, con las diferencias de la casilla 53 |
  | 3. `clean-1k` → 1000 `DIRECT` | Corridas de `demo.sh` en C4 y C5 | Con evidencia |
  | 4. `dirty-1k` con los conteos de `labels.csv` | C4 y C5 (950, 30 y 20); `Ac203MockEvaluationTest` en la CI | Con evidencia, por el endpoint de muestras, que B.6 define igual que la subida |
  | 5. Reenvío → `409` | Segunda corrida de C4 (`409` reutilizando los lotes); `IngestionEndpointTest.ac_04_2_…` | Con evidencia |
  | 6. Una corrección y una cuarentena con explicación | C4 y C5 (3 correcciones y 2 cuarentenas con `summary`) | Con evidencia |
  | 7. Drift con mapeo de IA | FR-05 recortado; el `REJECTED` con `SCHEMA_DRIFT_UNRESOLVED`, medido en "Sprint 6 — Cierre" | No aplica |
  | 8. IA apagada con `dirty-10k` | Solo tests (`ac_12_1` con `dirty-1k`, `ac_12_5`) | Sin evidencia en stack: pendiente |
  | 8 bis. Explicación y `policyDecision` de un `DATE_AMBIGUOUS` | `Ac203` comprueba que las filas 381 y 795 acaban en cuarentena, no su explicación | Sin evidencia: pendiente |
  | 9. Métricas coherentes (invariante) | C4 y C5; "Sprint 7 — Performance" (E5); `MetricsSummaryEndpointTest.ac_15_3_…` | Con evidencia |
  | 10. `evaluate.py` genera el reporte | B3 (mock) y B4 (Haiku), con los reportes publicados | Con evidencia previa (B3 y B4), fuera del clon limpio |
  | 11. `down -v` | Todas las corridas en stacks aparte terminaron con `down -v` | Con evidencia |

- Recortado:
  - El GIF, por el punto de control del inicio del Sprint 8 (D350).
  - La ejecución del guion de §3.5. Decisión del owner (2026-12-06): "Recorto la ejecución del guion de aceptación de
    docs/08 §3.5 antes de v1.0: el cierre se apoya en la evidencia ya existente (tests, CI y las corridas en stacks
    aparte de C4 y C5), sin corridas nuevas."
- Pendiente después de `v1.0`:
  - Los pasos 8 y 8 bis del guion.
  - NFR-13 (variabilidad entre corridas) y NFR-18 (portabilidad más allá de Linux amd64), sin verificar.
  - Un prompt `triage_v2` (🔴) para los `NULLIFY_TOKEN` que el LLM real envía a cuarentena.
  - Servir en local los recursos de Swagger UI de `ai-service`.
  - `git describe` sale `v0.1-N` en `dev` porque los tags están en commits de `main`.
  - El roadmap del README.
- Horas reales (mismo método que los cierres anteriores: días con actividad en git × 2,5 h): 1 día (5 de diciembre), ≈
  2,5 h. Se queda muy corto: ese día hubo 13 ramas. Acumulado S1-S8: ≈ 107,5 h (D435).
- README: Status pasa a `v1.0` (D436). El tag anotado `v1.0` lo crea el owner sobre `main` tras el merge de esta rama.
- Aprobación del owner (2026-12-06): "Apruebo la rama C7 docs/sprint-8-close: el recorrido de la DoD de docs/08 con las
  casillas 35, 37, 38, 53, 56 y 59 marcadas solo con evidencia existente citada (la 53 con el clon limpio de C5 y sus
  diferencias escritas; la 59 con la ejecución 47595775739 en success), §1 y §2 como plantillas; la nota fechada en 08
  §3.5 con mi frase del recorte del guion y la tabla de evidencia por paso en el CHANGELOG, con los pasos 8 y 8 bis como
  pendientes; la entrada "Sprint 8 — Cierre" en docs/CHANGELOG.md con hecho, recortado, pendiente, horas y decisiones;
  el Status del README a v1.0; y el texto y los comandos del tag v1.0 para que yo lo cree sobre main tras el merge; sin
  corridas de stack ni de LLM; con las decisiones D430 a D436." Precisión del owner: el paso 10, "con evidencia previa
  (B3 y B4), fuera del clon limpio".
- Decisiones:
  - D430: §1 y §2 de `08` como plantillas sin marcar. | Reversible: sí | Aprobado por: owner.
  - D431: cada casilla de §3, solo con evidencia existente citada. | Reversible: sí | Aprobado por: owner.
  - D432: casilla 53 con el clon limpio de C5 y sus diferencias escritas. | Reversible: sí | Aprobado por: owner.
  - D433: recorte del guion como nota fechada en §3.5 y tabla de evidencia por paso; 8 y 8 bis pendientes. |
    Reversible: sí | Aprobado por: owner.
  - D434: casilla 59 con la ejecución `47595775739`. | Reversible: sí | Aprobado por: owner.
  - D435: horas por fecha de commit, con la nota de que se quedan cortas. | Reversible: sí | Aprobado por: owner.
  - D436: Status del README a `v1.0`; tag anotado por el owner. | Reversible: sí | Aprobado por: owner.
- Tests existentes que cambian: ninguno. Sin cambios de código.
- Archivos protegidos modificados (con aprobación explícita del owner): 🟠 `docs/08-definition-of-done.md`, 🟠
  `docs/CHANGELOG.md`. `README.md` (Status), nombrado en la frase.
