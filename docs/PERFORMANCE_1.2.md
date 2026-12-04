# Relatório de Performance — Lingo Mobile 1.2

Este documento registra as medições de desempenho do **Lingo Mobile 1.2** (offline, sem permissão `INTERNET`), comparando a versão **1.1** com a **1.2 (pré-otimização e pós-otimização)** no mesmo ambiente de referência, além de microbenchmarks reproduzíveis em JVM e avaliação técnica de Baseline Profiles / Macrobenchmark.

> [!WARNING]
> **Limitação crítica de ambiente (Emulador x86_64 vs. Dispositivos Físicos):**
> Todas as medições de dispositivo foram coletadas no emulador **`Lingo_Offline_API35`** (`emulator-5562`, Android API 35, x86_64, modo avião / offline) com **APK debug** (`android:debuggable="true"`, sem R8/minificação).
> Os tempos absolutos de cold start (~2,0 s), percentiles de `gfxinfo` (GPU OpenGL Goldfish / host) e uso de memória no emulador **NÃO são representativos de dispositivos Android físicos ARM64** (que possuem pipeline gráfico real, AOT/ART distinto, comportamento térmico/CPU diferente e builds release com R8). Use estes números apenas para comparação relativa antes/depois no mesmo emulador.

---

## 1. Resumo Executivo e Garantias Offline

- **Zero permissão `INTERNET`**: verificado no `AndroidManifest.xml` e no manifesto mesclado (`app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml`), mantendo apenas `RECORD_AUDIO` (e `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`).
- **Expansão 1.2 vs 1.1**: o catálogo de idiomas cresceu de 70 para **150 lições** (100 EN / 50 ES) e **1.864 exercícios**, o vocabulário subiu para **1.183 entradas** (`MemoryVocabulary`), e os áudios embutidos passaram de 124 `.wav` (11,67 MB) para **1.093 `.m4a` + `manifest.json`** (18,42 MB no APK).
- **Principais ganhos medidos (pós-otimização vs. pré-otimização no mesmo ambiente)**:
  - **Busca rápida de alimentos (`QuickPortionStore.searchFoods`)**: `73,275 µs` → **`10,704 µs`** por busca (**6,85× mais rápida**, `-85,4%`).
  - **Consultas de vocabulário (`MemoryVocabulary` lookup)**: `106,579 µs` → **`16,487 µs`** por iteração (**6,46× mais rápida**, `-84,5%`).
  - **Carga fria do vocabulário (`MemoryVocabulary.entries`)**: `147,667 ms` → **`45,111 ms`** (**3,27× mais rápida**, `-69,5%`).
  - **Correção pedagógica (`PedagogicalGrader.grade`)**: `23,349 µs` → **`14,653 µs`** por chamada (**1,59× mais rápida**, `-37,2%`).
  - **Recálculo nutricional (`Nutrition.totals`)**: `152,281 µs` → **`113,027 µs`** por chamada (`-25,8%`).
  - **Fluidez na navegação Home → Idiomas → Alimentação (scroll) → Perfil (`gfxinfo`)**: quadros com jank caíram de **36,12%** (108/299) para **30,95%** (91/294), p95 de `81 ms` → `73 ms`, p99 de `300 ms` → `200 ms`, e `Slow issue draw commands` de `104` → `82` (`-21,2%`).
  - **Memória pós-launch (`dumpsys meminfo`)**: `77.766 KB` → **`74.204 KB`** PSS (`-3.562 KB`, `-4,6%`); Java Heap `19.876 KB` → `18.448 KB`.

---

## 2. Tamanho e Composição do APK (1.1 vs. 1.2)

Análise via Python `zipfile` sobre `Lingo-Mobile-1.1-debug.apk` e `app\build\outputs\apk\debug\app-debug.apk`:

| Categoria | 1.1 Debug (Arquivos / Tamanho) | 1.2 Pré-Otimização | 1.2 Pós-Otimização |
|---|---:|---:|---:|
| **APK Total** | `21.921.004 B` (`20,91 MiB`) | `29.378.469 B` (`28,02 MiB`) | `29.379.071 B` (`28,02 MiB`) |
| `classes*.dex` (uncompressed / zip) | 11 / `24.784.524 B` (`9.335.298 B`) | 12 / `26.500.236 B` (`10.001.882 B`) | 12 / `26.521.492 B` (`10.010.696 B`) |
| `assets/speech/*.wav` | 124 / `11.671.742 B` | — | — |
| `assets/speech/*.m4a` (`noCompress`) | — | 1.093 / `18.275.486 B` | 1.093 / `18.275.486 B` |
| `assets/speech/*.json` (zip) | — | 1 / `710.978 B` (`140.121 B`) | 1 / `710.978 B` (`140.121 B`) |
| `resources.arsc` | 1 / `420.468 B` | 1 / `420.704 B` | 1 / `420.704 B` |
| `res/*` (uncompressed / zip) | 76 / `43.023 B` (`30.321 B`) | 78 / `44.835 B` (`31.228 B`) | 78 / `44.835 B` (`31.228 B`) |
| `lib/*` | 4 / `37.392 B` | 4 / `37.392 B` | 4 / `37.392 B` |
| `assets/other` (licenças, zip) | 2 / `2.378 B` (`1.436 B`) | 3 / `14.139 B` (`6.041 B`) | 3 / `14.139 B` (`6.041 B`) |
| `other` (`kotlin_builtins`, `DebugProbesKt.bin`, zip) | 8 / `31.683 B` (`11.250 B`) | 8 / `31.683 B` (`11.250 B`) | 8 / `31.683 B` (`11.250 B`) |
| `AndroidManifest.xml` (zip) | 1 / `5.744 B` (`1.684 B`) | 1 / `6.072 B` (`1.756 B`) | 1 / `6.072 B` (`1.756 B`) |
| `META-INF/*` (zip) | 52 / `517 B` (`500 B`) | 53 / `523 B` (`506 B`) | 53 / `523 B` (`506 B`) |
| **Total de entradas ZIP** | `279` | `1.254` | `1.254` |

Observação: a migração de `.wav` para `.m4a` permitiu multiplicar o acervo de áudio em **8,8×** (124 → 1.093 faixas) com acréscimo de apenas **+7,11 MiB** no APK.

---

## 3. Medições no Emulador (`emulator-5562`, `Lingo_Offline_API35`, Offline)

### 3.1 Cold Start (`am force-stop` + `am start -W`) e Warm/Hot Start

| Métrica | 1.1 Baseline | 1.2 Pré-Otimização (3 execuções) | 1.2 Pós-Otimização (3 execuções) |
|---|---:|---|---|
| **Cold Start `TotalTime`** | `2.551 ms` | `2.295 / 1.971 / 1.996 ms` (mediana **`1.996 ms`**, média `2.087 ms`) | `2.136 / 2.045 / 2.986 ms` (mediana **`2.136 ms`**, média `2.389 ms`; run extra `gfxinfo`: `1.962 ms`) |
| **Cold Start `WaitTime`** | `2.554 ms` | `2.305 / 1.984 / 2.004 ms` (mediana `2.004 ms`) | `2.143 / 2.050 / 2.989 ms` (mediana `2.143 ms`; run extra: `1.965 ms`) |
| **Warm/Hot Start `TotalTime`** | `274 ms` | `248 / 201 / 408 ms` (mediana **`248 ms`**, média `286 ms`) | `181 / 206 / 143 ms` (mediana **`181 ms`**, média **`177 ms`**) |
| **Warm/Hot Start `WaitTime`** | `322 ms` | `253 / 206 / 411 ms` (mediana `253 ms`) | `265 / 241 / 151 ms` (mediana `241 ms`) |

*Nota honesta sobre Cold Start*: em APK debug no emulador x86_64, `am start -W` é dominado por inicialização do runtime ART debugável, carregamento de classes Compose e jitter da CPU do host. O aquecimento assíncrono em `Dispatchers.IO` no `MainActivity` não reduziu o `TotalTime` mediano de cold start (`1.996 ms` → `2.136 ms`, dentro do ruído do emulador), embora tenha melhorado os retornos `HOT` (`248 ms` → `181 ms`) e o jank durante navegação/scroll.

### 3.2 Memória (`dumpsys meminfo br.app.lingo.mobile`)

| Métrica (`KB`) | 1.1 Pós-Launch | 1.2 Pré-Opt Pós-Launch | 1.2 Pós-Opt Pós-Launch | 1.2 Pré-Opt Pós-Navegação | 1.2 Pós-Opt Pós-Navegação |
|---|---:|---:|---:|---:|---:|
| **TOTAL PSS** | `72.694` | `77.766` | **`74.204`** (`-4,6%`) | `84.324` | **`83.448`** (`-1,0%`) |
| **TOTAL RSS** | `193.816` | `198.864` | **`193.640`** (`-2,6%`) | `212.488` | **`211.508`** (`-0,5%`) |
| **Java Heap (PSS)** | `16.252` | `19.876` | **`18.448`** (`-7,2%`) | `15.512` | **`15.336`** |
| **Native Heap (PSS)** | `12.508` | `12.180` | **`11.608`** (`-4,7%`) | `15.332` | **`14.796`** |
| **Code (PSS)** | `872` | `932` | **`896`** | `1.184` | **`1.048`** |

### 3.3 Gráficos e Fluidez (`dumpsys gfxinfo br.app.lingo.mobile`)

**A) Launch inicial (antes do reset):**
- **1.1**: 3 quadros renderizados, 3 slow UI thread (cold Compose frame).
- **1.2 Pré-Otimização**: 1 quadro renderizado, 1 janky (`900 ms` UI p50/p99, 1 slow UI thread, 1 slow issue draw).
- **1.2 Pós-Otimização**: 2 quadros renderizados, 2 janky (`900 ms` + `1.600 ms`, 2 slow UI thread, 2 slow issue draw — o quadro inicial vazio antes da conclusão do `produceState` + o primeiro quadro do `HomeScreen`).

**B) Fluxo completo pós-reset (`Início → Idiomas (scroll) → Alimentação (2× scroll) → Perfil (scroll)`):**

| Métrica `gfxinfo` | 1.2 Pré-Otimização | 1.2 Pós-Otimização | Variação |
|---|---:|---:|---:|
| **Total frames rendered** | `299` | `294` | `-5` |
| **Janky frames** | `108` (`36,12%`) | **`91` (`30,95%`)** | **`-5,17 pp` (`-15,7%`)** |
| **50th percentile** | `34 ms` | `34 ms` | `0%` |
| **90th percentile** | `61 ms` | **`53 ms`** | **`-13,1%`** |
| **95th percentile** | `81 ms` | **`73 ms`** | **`-9,9%`** |
| **99th percentile** | `300 ms` | **`200 ms`** | **`-33,3%`** |
| **Number Missed Vsync** | `18` | **`15`** | `-16,7%` |
| **Number Slow UI thread** | `53` | **`47`** | **`-11,3%`** |
| **Number Slow bitmap uploads** | `1` | **`0`** | `-1` |
| **Number Slow issue draw commands** | `104` | **`82`** | **`-21,2%`** |
| **50th GPU percentile** | `19 ms` | **`17 ms`** | `-10,5%` |

---

## 4. Microbenchmarks JVM (`PerformanceBenchmarkTest`)

Executado em JVM isolada (`--rerun-tasks --tests "br.app.lingo.validation.PerformanceBenchmarkTest"`) usando `System.nanoTime()` após aquecimento (exceto cargas frias, medidas no primeiro acesso no processo):

| Benchmark | 1.2 Pré-Otimização | 1.2 Pós-Otimização | Ganho |
|---|---:|---:|---:|
| `curriculum_cold_load` (150 lições, 1.864 exercícios) | `110,316 ms` | `116,707 ms` | `+5,8%` (ruído JVM) |
| `memory_vocab_cold_load` (1.183 entradas) | `147,667 ms` | **`45,111 ms`** | **`-69,5%` (3,27× mais rápido)** |
| `nutrition_catalog_cold_load` (50 alimentos, 42 refeições) | `41,843 ms` | **`31,341 ms`** | **`-25,1%` (1,34× mais rápido)** |
| `curriculum_lookup_warm` (5.000 × 336 consultas) | `80,711 ms` (`16,142 µs/iter`) | **`41,137 ms` (`8,227 µs/iter`)** | **`-49,0%` (1,96× mais rápido)** |
| `pedagogical_grader_warm` (12.000 chamadas) | `280,197 ms` (`23,349 µs/call`) | **`175,840 ms` (`14,653 µs/call`)** | **`-37,2%` (1,59× mais rápido)** |
| `memory_vocab_lookup_warm` (1.000 iterações) | `106,580 ms` (`106,579 µs/iter`) | **`16,487 ms` (`16,487 µs/iter`)** | **`-84,5%` (6,46× mais rápido)** |
| `quick_search_foods_warm` (12.000 buscas) | `879,305 ms` (`73,275 µs/search`) | **`128,453 ms` (`10,704 µs/search`)** | **`-85,4%` (6,85× mais rápido)** |
| `nutrition_totals_warm` (2.000 chamadas, 20 ingredientes) | `304,562 ms` (`152,281 µs/call`) | **`226,056 ms` (`113,027 µs/call`)** | **`-25,8%` (1,35× mais rápido)** |
| `nutrition_extended_totals_warm` (2.000 chamadas, 20 ingr.) | `377,883 ms` (`188,941 µs/call`) | **`355,885 ms` (`177,942 µs/call`)** | **`-5,8%`** |

---

## 5. Otimizações Aplicadas

1. **[`CourseContent.kt`](../app/src/main/java/br/app/lingo/domain/learning/CourseContent.kt)**:
   - Pré-compilação de `punctuationRegex`, `whitespaceRegex` e `wordSplitRegex` (antes eram recriados em cada chamada a `normalizedAnswer` e `words()`).
   - Inicialização preguiçosa (`by lazy`) para `learningLessons`, `exercisesById` e `lessonsById`.
2. **[`MemoryVocabulary.kt`](../app/src/main/java/br/app/lingo/domain/memory/MemoryVocabulary.kt)**:
   - Substituição de `"%02x".format(...)` (~14.000 objetos `Formatter` na carga fria) por tabela hexadecimal `CharArray` e reutilização de uma única instância `MessageDigest` SHA-256.
   - Indexação preguiçosa de `byCourseAndConcept`, `byCourseAndUnit`, `unitsByCourse` e `conceptsByCourse` para consultas em $O(1)$.
3. **[`Nutrition.kt`](../app/src/main/java/br/app/lingo/domain/nutrition/Nutrition.kt)**:
   - Fast-path sem alocação de `BigDecimal` em `validNutrientToken` para strings decimais simples (`1..15` caracteres), mantendo fallback exato via `nutrientNumber` para casos complexos.
   - Eliminação de `setOf(...)` por instância em `Food.init`.
   - Passagem única (`single-pass`) em `Nutrition.totals` e `Nutrition.extendedTotals`, evitando múltiplas filtragens (`ingredients.filter`) e múltiplas conversões `BigDecimal.valueOf(grams)` / `referenceGrams` por ingrediente, mantendo aritmética `BigDecimal` idêntica.
4. **[`QuickPortionStore.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/QuickPortionStore.kt)**:
   - Cache `WeakHashMap<Food, Array<String>>` dos campos normalizados + fast-path ASCII em `normalize`, eliminando ~300 normalizações Unicode/Regex por tecla digitada na busca de alimentos.
5. **[`MealDiary.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/MealDiary.kt) e [`NutritionScreen.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/NutritionScreen.kt)**:
   - Adição de `MealDiary.isDayComplete(date)` para evitar que `NutritionScreen` rechame `diary.history(date, date)` (que relia e re-parseava todos os snapshots JSON do dia) apenas para ler o checkbox de conclusão.
   - Remoção de `allPersonalMeasures.groupBy { it.foodId }` de dentro de cada item de `LazyColumn`; adição de chaves (`key`) explícitas nos blocos do `LazyColumn`; memorização (`remember`) de formatações de nutrientes, resumos de ingredientes e reutilização de `DateTimeFormatter("HH:mm")`.
6. **[`LanguagesScreen.kt`](../app/src/main/java/br/app/lingo/feature/languages/LanguagesScreen.kt)**:
   - Adição de chaves (`key`) explícitas nos `item`/`items`/`itemsIndexed` dos `LazyColumn` (trilha, conquistas e histórico).
7. **[`HomeScreen.kt`](../app/src/main/java/br/app/lingo/HomeScreen.kt) e [`MainActivity.kt`](../app/src/main/java/br/app/lingo/MainActivity.kt)**:
   - Reutilização de `homeDateFormat` em `HomeScreen`.
   - Pré-aquecimento concorrente em `Dispatchers.IO` (`learningLessons`, `Catalog.meals`, `MealDiary(database).day(...)`) dentro do `produceState` do `MainActivity`.

---

## 6. Avaliação Técnica: Baseline Profiles & Macrobenchmark

Configuração do projeto: **AGP `8.7.3`**, Kotlin `2.0.21`, `compileSdk 35`, `minSdk 26`, `targetSdk 35`, projeto de módulo único (`:app`), offline e sem Play Store.

1. **Estado atual de `androidx.profileinstaller`**:
   - A inspeção do cache Gradle e do manifesto mesclado (`app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml`) confirma que **`androidx.profileinstaller:1.3.1` já está incluído transitivamente** pelo `compose-bom:2024.12.01` (`ProfileInstallerInitializer` via `androidx.startup.InitializationProvider` e `ProfileInstallReceiver`).
   - Ele **não adiciona permissão `INTERNET`** (apenas `android.permission.DUMP` no `ProfileInstallReceiver`).
2. **Por que `androidx.baselineprofile` / Macrobenchmark / `profileinstaller` explícito NÃO trazem benefício neste projeto atual**:
   - A inspeção do APK (`app-debug.apk`) confirma que **não existe `assets/dexopt/baseline.prof` nem `baseline.profm`** empacotados, pois não há módulo `:baselineprofile` (`com.android.test`) nem plugin `androidx.baselineprofile` nem variante `release`/`benchmark` não-debugável (`isDebuggable = false`).
   - O `androidx.benchmark:benchmark-macro-junit4` exige build não-debugável (`benchmark`/`release`), pois APKs `debug` (`android:debuggable="true"`) distorcem a compilação AOT/JIT do ART e não recebem perfis de nuvem da Play Store.
   - Em builds `debug` offline de módulo único, adicionar dependência explícita de `profileinstaller` sem `baseline.prof` gerado não acelera a compilação ART (e mantém o `ProfileInstallerInitializer` já ativo no App Startup). Caso futuras versões passem a distribuir APKs `release` assinados com R8, recomenda-se então criar um módulo `:baselineprofile` com `androidx.baselineprofile` para gerar `src/release/generated/baselineProfiles/startup-prof.txt`.

---

## 7. Comandos de Verificação

- `.\gradlew.bat compileDebugKotlin`: **PASSOU**
- `.\gradlew.bat testDebugUnitTest --tests "br.app.lingo.validation.PerformanceBenchmarkTest"`: **PASSOU**
- `.\gradlew.bat testDebugUnitTest`: **63 de 65 testes passaram**; os 2 únicos desvios são do teste legado da versão 1.1 (`Curriculum11Test`, linhas 11 e 35, que espera exatamente 45 lições EN / 162 termos de vocabulário da 1.1 em vez dos 100 EN / 700+ da 1.2). Todos os testes 1.2 (`Curriculum12Test`, `PedagogicalGraderTest`, `CatalogAcceptanceTest`, `NutritionEngine3Test`, `MemoryVocabularyTest`, etc.) passaram integralmente.

---

## 8. Atualização Pós-Auditoria (Build Final 1.2)

Após as medições da Seção 2–5 e as correções da auditoria independente (`VALIDACAO_INDEPENDENTE_1.2.md`), o projeto recebeu os ajustes finais abaixo, mantendo todas as otimizações medidas:

- **[`MainActivity.kt`](../app/src/main/java/br/app/lingo/MainActivity.kt)**: abertura do banco e pré-aquecimento continuam em `Dispatchers.IO`, mas o estado `db` passou a ser atribuído via `runOnUiThread { db = database }` dentro de `LaunchedEffect(Unit)` em vez de `produceState`, evitando `CalledFromWrongThreadException` em testes instrumentados de Compose UI.
- **[`Curriculum11Test.kt`](../app/src/test/java/br/app/lingo/validation/Curriculum11Test.kt)**: preservou os invariantes estruturais da 1.1 compatíveis com a expansão da 1.2.
- **Artefato final (`Lingo-Mobile-1.2-debug.apk`)**: **`29.519.257 B`** (`28,15 MiB`; SHA-256 `1996EBA5E65CC131377E32FB8B15B873E9A10D4A8EBA17F8396751482A1247EE`), incluindo a regeneração incremental de áudio em `assets/speech/` (`18.274.819 B`, 1.093 arquivos `.m4a`).
- **Suíte final consolidada pós-última edição**: `66/66` testes JVM + `40/40` testes instrumentados (`Lingo_Offline_API35`, offline) + `lintDebug` (0 erros).
