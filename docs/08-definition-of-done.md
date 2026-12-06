# 08 — Definition of Done

Tres niveles: por historia/PR, por sprint y por proyecto completo. Un ítem no marcado significa **no hecho**.

## 1. DoD por historia / Pull Request

- [ ] Referencia a los IDs afectados (`FR-xx`, `NFR-xx`, `ADR-xxxx`) en el título o descripción del PR.
- [ ] Cada criterio de aceptación (`AC-xx.y`) implementado tiene al menos un test automatizado que lo cubre; el nombre o `@DisplayName` del test menciona el AC.
- [ ] Tests pasan localmente y en CI (`./gradlew test`; `pytest`). La descripción del PR incluye los comandos ejecutados y su resultado resumido (un agente no declara "tests pasan" sin haberlos ejecutado). <!-- rev: R-33 -->
- [ ] Ningún test, aserción, umbral de cobertura, fixture, muestra o `labels.csv` fue debilitado, deshabilitado o regenerado para que un test pase (`09` §2.3).
- [ ] Sin llamadas a LLM reales en tests.
- [ ] Lint y formato sin errores (Spotless; `ruff check`, `ruff format --check`, `mypy`).
- [ ] Si cambia un contrato: modelos Pydantic, `contracts/ai-service.openapi.json`, fixtures, DTOs Java y `06-contrato-api.md` actualizados en el **mismo** PR.
- [ ] Si cambia la BD: nueva migración Flyway (nunca editar una existente) y `05-modelo-de-datos.md` actualizado.
- [ ] Si cambia comportamiento documentado: el documento de `/docs` correspondiente está actualizado.
- [ ] Si introduce una decisión de arquitectura: ADR nuevo con estado `Accepted` (aprobado por el owner) **fusionado antes** que el código que la implementa (`09` §5).
- [ ] Solo toca archivos relacionados con los FR/NFR declarados; si toca un archivo protegido (`09` §2.1), el PR lo declara en una sección "Archivos protegidos modificados" con la aprobación del owner.
- [ ] Logs: eventos relevantes a nivel correcto, sin secretos ni datos crudos en `INFO`.
- [ ] Errores HTTP nuevos en formato problem+json con `code` estable.
- [ ] Endpoints nuevos documentados en OpenAPI con ejemplos.
- [ ] `docker compose up --build` sigue funcionando.

## 2. DoD por sprint

- [ ] Entregables del sprint (ver `07-plan-de-sprints.md`) funcionando desde `docker compose up`.
- [ ] La "Demo" del sprint se ejecutó de principio a fin.
- [ ] Tag `v0.{n}` creado.
- [ ] `docs/CHANGELOG.md` actualizado: hecho, recortado, pendiente, decisiones.
- [ ] Ningún test deshabilitado sin issue que lo justifique.

## 3. DoD del proyecto completo (v1.0)

### 3.1 Funcional

- [x] Todos los FR **Must** implementados y sus AC cubiertos por tests. Evidencia: `CHANGELOG.md`, "Sprint 8 — Revisión de los Must" (78 de 81 AC Must con test) y las ramas que cubren el resto: "Invariante de clean-1k" (AC-11.3), "Pureza del validador" (AC-06.4), "Chunk y escritura por lotes" (AC-13.2) y "Swagger UI de ai-service" (AC-18.2). <!-- owner, 2026-12-06 -->
- [x] FR **Should** implementados o documentados como recortados en el README (sección "Limitaciones y siguientes pasos"), con su motivo. README, "Known limitations and scope": tabla de FR Should y Could y de NFR Should con su estado y motivo. <!-- owner, 2026-12-05 -->
- [x] Muestras de FR-03 disponibles y funcionando (las que no se hayan recortado). Evidencia: `SampleSetTest` (las 5 muestras vigentes), `SamplesEndpointTest`; `clean-1k` y `dirty-1k` `COMPLETED` en las corridas de `scripts/demo.sh` de "Sprint 8 — Script de demo" y "Sprint 8 — README completo"; `dirty-10k` en "Sprint 7 — Performance" y en `SampleInvariantTest`, que también pasa `raw-natural-2k`; `drift-legacy-headers` termina `REJECTED` (limitación medida en "Sprint 6 — Cierre"). <!-- owner, 2026-12-06 -->
- [x] Con el servicio de IA apagado, un lote con registros sucios termina `COMPLETED` y los inválidos quedan en cuarentena con `AI_UNAVAILABLE` (verificado por test). Tests: `IngestionJobTest.ac_12_1_dirtySampleLoadsTheValidRowsAndQuarantinesTheRestAsAiUnavailable`, `AiHangTest.ac_12_5_aHangingAiServiceQuarantinesEveryInvalidRecordWithinTheBoundOfNfr07`. <!-- owner, 2026-12-06 -->

### 3.2 Calidad de datos y de IA

- [x] Invariante `read = direct + autoCorrected + quarantined` verificado por test para cada muestra. Tests: `SampleInvariantTest.nfr_06_aPackagedSampleEndsCompletedWithCountersThatMatchItsTables` (`clean-1k`, `dirty-10k`, `raw-natural-2k`), `Ac203MockEvaluationTest.ac_20_3_everyRowOfDirty1kEndsWithItsLabelledOutcomeAndEveryCorrectionMatchesItsCleanValue` (`dirty-1k`). `drift-legacy-headers` no aplica: su lote termina `REJECTED` y `finalizeStep` no se ejecuta. <!-- owner, 2026-12-05 -->
- [x] Ninguna fila aparece en `sales_transaction` y `quarantine_record` a la vez (test). Tests: `Ac203MockEvaluationTest.ac_20_3_everyRowOfDirty1kEndsWithItsLabelledOutcomeAndEveryCorrectionMatchesItsCleanValue`, `ProcessedRecordWriterTest.eachOutcomeReachesOnlyItsOwnTable`.
- [x] Reenviar el mismo archivo → `409`; reenviar un archivo `REJECTED` → lote nuevo; reinicio tras falla → sin duplicados; lote zombi reconciliado a `FAILED`/`INTERRUPTED` al arrancar (tests). Tests: `IngestionEndpointTest.ac_04_2_aDuplicateOfAnActiveBatchIsAConflictThatCreatesNothing`, `IngestionEndpointTest.ac_04_3b_aFileWhoseOnlyBatchWasRejectedIsAcceptedAsANewBatch`, `IngestionJobTest.ac_04_4_aRestartAfterAFailedChunkResumesWithoutDuplicates`, `StartupReconciliationTest.ac_04_6_aRestartReconcilesTheBatchesAStoppedProcessLeftBehind`. <!-- rev: R-12 -->
- [x] Test que verifica que la metadata de Spring Batch se persiste en PostgreSQL (`BATCH_JOB_EXECUTION` con filas tras un job). Test: `IngestionJobTest.ac_13_1_cleanSampleLoadsEveryRowDirectAndPersistsTheBatchMetadata`. <!-- rev: R-16 -->
- [x] Evaluación con `mock` sobre `dirty-1k` (AC-20.3): **cada fila** termina con su `expected_outcome`, **0** auto-correcciones incorrectas, **0** defectos no corregibles en la tabla limpia (test en CI). Con mock el *recall* esperado es 100 %: el 80 % de OBJ-3 es la meta para el LLM real, no el gate del mock. Test: `Ac203MockEvaluationTest.ac_20_3_everyRowOfDirty1kEndsWithItsLabelledOutcomeAndEveryCorrectionMatchesItsCleanValue`. <!-- rev: R-26 -->
- [x] Suite adversarial (AC-10.6) en verde: ninguna corrección plausible pero incorrecta llega a `sales_transaction`. Test: `AdversarialSuiteTest.ac_10_6_aPlausibleButWrongAnswerNeverReachesSalesTransaction`. <!-- rev: R-25 -->
- [x] Test de IA colgada (AC-12.5) en verde dentro de la cota de NFR-07. Test: `AiHangTest.ac_12_5_aHangingAiServiceQuarantinesEveryInvalidRecordWithinTheBoundOfNfr07`. <!-- rev: R-11 -->
- [x] Al menos un reporte de evaluación con un LLM real publicado en `reports/` y enlazado desde el README, con números honestos (incluidos errores). Reporte: `reports/eval-2026-12-04-anthropic-claude-haiku-5-5.md` (recall 27/30, con sus 3 errores); enlace exigido por `test_ac_20_2_every_published_report_is_linked_from_the_readme`. <!-- owner, 2026-12-04 -->

### 3.3 No funcional

- [x] Clon limpio → `cp .env.example .env && docker compose up --build` → los 3 servicios `healthy` sin pasos adicionales (probado en una máquina/directorio distinto del de desarrollo). Evidencia: "Sprint 8 — README completo": `git clone` en un directorio distinto, `cp .env.example .env`, `docker compose up --build` y los 3 servicios `healthy`, con dos diferencias frente al literal puestas solo para convivir con el stack del owner, no porque el sistema las necesite: `-p pipemend-readme` con puertos alternos por variables del shell, y `-d --wait`. El job `compose-images` de la CI construye las imágenes desde un checkout limpio. <!-- owner, 2026-12-06 -->
- [x] Objetivos de NFR-10 medidos; resultados reales en el README (aunque no se alcancen todos, se documentan). Medición: `CHANGELOG.md`, "Sprint 7 — Performance" (2026-12-04); los 7 escenarios se cumplen, con 150 s para 1000 filas con LLM real. <!-- owner, 2026-12-04 -->
- [x] Logs JSON con `batchId` y `requestId` correlacionables entre ambos servicios. Test: `JobMdcTest.nfr_08_theJobThreadLogsItsBatchAndEachAiCallItsOwnRequestId` (el `requestId` de una llamada fallida en el log del pipeline es el de `X-Request-Id` y `ai_call_log`). Smoke con mock (`CHANGELOG.md`, "Sprint 7 — Cierre"): cada `request_id` de `ai_call_log` muestreado sale en la línea `http_request` de `ai-service` con el `batchId` del lote, que llevan también las líneas del job en el pipeline. Con mock la llamada no registra WARN ni ERROR, así que el pipeline no escribe el `requestId` en ese caso. <!-- owner, 2026-12-04 -->
- [x] `/actuator/health`, `/health`, `/v1/info` operativos. Evidencia: los tres dieron `200` en el stack del clon de "Sprint 8 — README completo"; tests `OpenApiDocumentationTest.d282_theActuatorHealthOfPartBIsDocumentedLikeTheRest`, `ai-service/tests/test_system.py` y `AiServiceHealthIndicatorTest`. <!-- owner, 2026-12-06 -->
- [x] Cobertura ≥ 70 % global por servicio; ≥ 90 % en validación, política y verificadores. Exigida en la CI (NFR-16, que suma el transformador): `jacocoTestCoverageVerification` en `pipeline-service` (global 98,2 %; `validation`, `policy`, `verifiers` y `transform` ≥ 97,4 %) y `pytest --cov-fail-under=70` más `rules.py` ≥ 90 % en `ai-service` (99,6 % y 100 %). <!-- owner, 2026-12-05 -->
- [x] Sin secretos en el historial de git (revisado con `gitleaks` o equivalente). `gitleaks` v8.30.1 en modo git con `--redact`: 0 hallazgos en local (C0 y C3, 168 commits sin merge) y job `secrets` de la CI sobre todo el historial (`fetch-depth: 0`). <!-- owner, 2026-12-05 -->
- [x] CI verde en la rama principal. Ejecución de CI `47595775739` en `main` sobre `e9bc35b` (merge de #98), `success`: https://github.com/ImJonathan365/pipemend/actions/runs/47595775739. <!-- owner, 2026-12-06 -->

### 3.4 Documentación y presentación

- [x] README raíz con: pitch de 3 líneas, diagrama, stack, quickstart, demo de 5 minutos (comandos `curl` o `scripts/demo.sh`), capturas/GIF, resultados de evaluación, decisiones clave (enlaces a ADRs), limitaciones conocidas, roadmap (fase 2). Sin GIF por el punto de control del inicio del Sprint 8 (D350): la captura es la salida de texto de una corrida real de `scripts/demo.sh`. <!-- owner, 2026-12-05 -->
- [x] Swagger de ambos servicios con descripciones y ejemplos. Tests: `OpenApiDocumentationTest.ac_18_3_everyOperationOfTheApiHasADescriptionAndAnExamplePerResponse`, `OpenApiDocumentationTest.d282_theActuatorHealthOfPartBIsDocumentedLikeTheRest`, `OpenApiDocumentationTest.nfr_09_everyActuatorOperationIsDocumentedLikeTheRest` y `ai-service/tests/test_openapi_docs.py`. <!-- owner, 2026-12-05 -->
- [x] `/docs` coherente con el código (revisión final punto por punto de `02` y `06`). Revisión de C6 (`CHANGELOG.md`, "Sprint 8 — Coherencia de /docs"): `06` cotejado de forma mecánica (rutas, parámetros, códigos, catálogos de error, cabeceras y campos de los ejemplos); `02` en dos niveles, 36 AC Must con las aserciones de sus tests leídas y 45 cotejados por el nombre del test; tres notas de doc corregidas, y las discrepancias #4 y #5 resueltas en `fix/NFR-09-health-empty-body` y `test/FR-03-sample-set`. <!-- owner, 2026-12-05 -->
- [x] ADRs de todas las decisiones tomadas durante el desarrollo. Revisión de D1–D411 con las categorías de `09` §5.2 y comparación mecánica de la allowlist, los verificadores y los umbrales por defecto (`CHANGELOG.md`, "Sprint 8 — Coherencia de /docs"): ninguna decisión pide un ADR nuevo. <!-- owner, 2026-12-05 -->
- [x] Sección "Cómo cambiar de proveedor LLM" verificada con al menos dos proveedores (`mock` + uno real), incluida la advertencia de configurar un límite de gasto en el proveedor. README, "How to switch LLM provider": `mock` (CI y su reporte), `openai_compatible` (Ollama, corrida manual del Sprint 5) y `anthropic` (reporte de `claude-haiku-5-5`). <!-- owner, 2026-12-05 -->
- [x] README con sección "Limitaciones conocidas" que incluya al menos: sin autenticación; la redacción no aplica a `MALFORMED_ROW`; un lote `FAILED` sin FR-21 solo se reprocesa con `down -v`; `MAP_TO_ENUM` solo auto-corrige alias presentes en `country-aliases.v1.yaml`; la confianza del LLM no está calibrada. <!-- rev: R-23, R-12, R-06 --> README, "Known limitations and scope". <!-- owner, 2026-12-05 -->

### 3.5 Prueba de aceptación final (guion)

Se ejecuta completa antes de etiquetar `v1.0`:

> *Nota (owner, 2026-12-06):* "Recorto la ejecución del guion de aceptación de docs/08 §3.5 antes de v1.0: el cierre se apoya en la evidencia ya existente (tests, CI y las corridas en stacks aparte de C4 y C5), sin corridas nuevas." Evidencia por paso en `CHANGELOG.md`, "Sprint 8 — Cierre"; los pasos 8 y 8 bis quedan pendientes. <!-- owner, 2026-12-06 -->

> Las muestras son idempotentes por checksum (AC-03.4): este guion supone una base vacía. Para repetirlo, `docker compose down -v` primero. <!-- rev: R-35 -->

1. `git clone` en un directorio nuevo → `cp .env.example .env` → `docker compose up --build -d`.
2. Esperar `healthy`; abrir ambos Swagger.
3. `POST /api/v1/ingestions/samples/clean-1k.csv` → `COMPLETED`, 1000 `DIRECT`.
4. Subir `dirty-1k.csv` → `COMPLETED`; `counts` coinciden con lo esperado por `labels.csv` (±0 con `mock`).
5. Subir de nuevo `dirty-1k.csv` → `409`.
6. Ver una corrección (`GET /api/v1/corrections?batchId=...`) y un registro en cuarentena con explicación.
7. `POST .../samples/drift-legacy-headers.csv` → procesado con mapeo AI (si FR-05 no se recortó).
8. `docker compose stop ai-service` → subir `dirty-10k.csv` → `COMPLETED` con cuarentena `AI_UNAVAILABLE`; `docker compose start ai-service`.
8 bis. Consultar el registro de un defecto `DATE_AMBIGUOUS` (fila tomada de `labels.csv`) y comprobar que está en cuarentena con una explicación de la ambigüedad día/mes y, si llegó a la política, con `policyDecision` que lo justifica. <!-- rev: R-29 -->
9. `GET /api/v1/metrics/summary` → números coherentes (invariante).
10. `python scripts/evaluate.py --batch <id>` → reporte generado.
11. `docker compose down -v` → limpio.
