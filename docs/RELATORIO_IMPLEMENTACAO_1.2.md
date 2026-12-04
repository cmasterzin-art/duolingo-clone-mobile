# Relatório de Implementação — Lingo Mobile 1.2

**Projeto:** `br.app.lingo.mobile` · **Branch:** `feat/lingo-mobile-1.2` · **Versão:** `1.2` (`versionCode = 3`, `LINGO_SCHEMA = 3`)  
**Artefato final gerado:** `Lingo-Mobile-1.2-debug.apk`  
**Tamanho final:** `29.519.257` bytes (`28,15 MiB`)  
**SHA-256 da APK:** `1996EBA5E65CC131377E32FB8B15B873E9A10D4A8EBA17F8396751482A1247EE`  
**Certificado debug SHA-256:** `022154f1885ef0867943b7f0d96e2abbda194a6f48ef2b1f5725419343fc2f42` (preservado da 1.1)  
**Permissões no manifesto final:** `android.permission.RECORD_AUDIO` e `br.app.lingo.mobile.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (**zero `INTERNET`**)

---

## 1. Resumo Comparativo 1.1 → 1.2

| Indicador | Versão 1.1 (confirmado no código/APK) | Versão 1.2 (entregue e validada) | Observação / Meta |
|---|---:|---:|---|
| Lições de inglês | 45 | **100** | Meta `>= 100` atingida |
| Lições de espanhol | 25 | **50** | Meta `>= 50` atingida |
| Exercícios totais | 744 | **1.864** | Meta `>= 1.800` atingida |
| Cartões de vocabulário | 228 | **962** seeds (`1.183` entradas únicas no `MemoryVocabulary`) | Meta `>= 700` atingida |
| Histórias | 6 | **24** (`14` EN + `10` ES) | Meta `24` atingida |
| Diálogos | 6 | **30** (`18` EN + `12` ES) | Meta `30` atingida |
| Notas gramaticais | 13 | **45** (`28` EN + `17` ES) | Meta `45` atingida |
| Sessões auditivas | 0 | **40** (`24` EN + `16` ES) | Meta `40` atingida |
| Atividades de prática oral | 0 | **60** (`36` EN + `24` ES) | Meta `60` atingida |
| Áudios embarcados | 124 WAVs (`11.671.742 B`) | **1.093 `.m4a` AAC-LC (`18.274.819 B`)** | Substituição integral dos 124 WAVs eSpeak |
| Alimentos / Combinações / Bebidas | 50 / 33 / 9 | **50 / 33 / 9** | Catálogo base 1.1 preservado + 10 nutrientes estendidos |
| Medidas caseiras oficiais | — | **146** (`39` alimentos) | `144` IBGE POF 2008–2009 + `2` USDA; `11` sem medida seguem em `g`/`mL` |
| Testes JVM aprovados | 41 | **66 / 66** | 15 suítes, 0 falhas |
| Testes instrumentados aprovados | 29 | **40 / 40** | 13 suítes em emulador offline API 35, 0 falhas |
| Tamanho da APK debug | `21.921.004 B` | `29.519.257 B` | +7,25 MiB líquidos mesmo multiplicando o acervo de áudio por ~8,8x |

---

## 2. Parte I — Learning Engine 2.0 & Currículo

- **Auditoria linguística e expansão curricular ([`CURRICULUM_EXPANSION_1.2.md`](CURRICULUM_EXPANSION_1.2.md)):**
  - Ampliação de conteúdos Pré-A1 e A1 e introdução progressiva de A2 com foco explícito nas dificuldades reais de falantes de português brasileiro em inglês (`do`/`make`, `in`/`on`/`at`, auxiliares, perguntas/negações, irregulares, present perfect contextualizado, falsos cognatos, expressões idiomáticas) e em espanhol sem espelhamento literal do curso de inglês (falsos cognatos, gênero/número, acentuação, pronomes, preposições, variações).
  - Inclusão de **36** exercícios `ERROR_FIX`, **36** `TRANSFORM`, **28** `GUIDED_WRITING` e **28** `MINIMAL_PAIR`, além de compreensão textual, diálogo com lacunas (`gapAlternatives()`), ditado contextualizado e simulações.
- **Motor pedagógico determinístico ([`LEARNING_ENGINE_2.0.md`](LEARNING_ENGINE_2.0.md)):**
  - `PedagogicalGrader` sem IA generativa classificando **13 categorias de erro** e **6 veredictos** (`CORRECT`, `VALID_VARIANT`, `MINOR_TYPO` com bloqueio de falsos positivos por `knownRealWordsByCourse` e `esVerbAgreementGroups`, erro gramatical, erro semântico e indeterminado).
  - Diagnóstico opcional de entrada (12 itens por curso em `learn_diagnostic`), Central de Imersão em 6 seções (`immersion_progress`) e integração de `learn_error_log` ao agendador `DefaultFsrsEngine.kt` para revisão FSRS-6 por conceito/unidade.

---

## 3. Parte II — Motor de Voz Neural, Qualidade Acústica e Prática Oral

- **Auditoria da 1.1 e síntese Kokoro-82M ([`NEURAL_VOICE_ENGINE_1.2.md`](NEURAL_VOICE_ENGINE_1.2.md)):**
  - Na 1.1, os 124 WAVs de eSpeak (`22050 Hz`) apresentavam `7` arquivos ES com `23` amostras clippadas (`>= 0,99`) e média de `382,19 ms` de silêncio final.
  - Em desenvolvimento offline, `hexgrad/Kokoro-82M` (**Apache-2.0**, `torch 2.15.0+cpu`, `24 kHz`, licença preservada em [`LICENSE-Apache-2.0.txt`](../app/src/main/assets/licenses/kokoro/LICENSE-Apache-2.0.txt) e [`THIRD_PARTY_NOTICES.md`](../THIRD_PARTY_NOTICES.md)) gerou **1.093 arquivos AAC-LC `.m4a`** (`697` EN, `396` ES, `18.274.819 B`), com **0 amostras clippadas**, margem fixa de `90 ms`, normalização a `-19 dBFS` RMS e pico limitado a `-1,5 dBFS` (`0,841395`).
  - Controles no app oferecem velocidade `1,0x` e `0,75x` e fallback para Android TTS offline e texto quando necessário.
- **Laboratório de Fala e Viabilidade de ASR Offline ([`SPEAKING_LAB_1.2.md`](SPEAKING_LAB_1.2.md)):**
  - Estúdio privado em `feature/speaking/` com gravação PCM `16 kHz` mono em `cacheDir/speaking_tmp/`, permissão `RECORD_AUDIO` pedida somente sob demanda no toque (recusa não bloqueante), limpeza automática ao sair (a menos que o usuário habilite retenção em `speaking_pref`), comparação determinística palavra a palavra (`TextComparison`) e ausência total de notas falsas de pronúncia.
  - Benchmark empírico local (`tools/speech/benchmark_asr.py`, 20 clipes Kokoro):
    - **Vosk** (`vosk-model-small-en-us-0.15` / `vosk-model-small-es-0.42`, Apache-2.0): WER EN **`3,03%` (2/66)**, RTF `0,729`; WER ES **`5,80%` (4/69)**, RTF `0,206`; disco `67,61 MB` + `57,49 MB`; RAM delta `115,2 MB` / `93,6 MB`.
    - **`whisper.cpp`** (`ggml-tiny` via `pywhispercpp`, MIT): WER EN **`7,58%` (5/66)**, RTF `0,262`; WER ES **`7,25%` (5/69)**, RTF `0,205`; disco único multilíngue `74,09 MB`; carga em cache `121,1 ms`; RAM delta `119,1 MB`.
  - Decisão arquitetural: manter o adaptador [`OfflineAsrEngine.kt`](../app/src/main/java/br/app/lingo/feature/speaking/OfflineAsrEngine.kt) **experimental e isolado** via importação local SAF pelo usuário, sem embutir ~74–125 MB de modelos nem ~13 MB de biblioteca nativa na APK padrão.

---

## 4. Parte III — Nutrition Engine 3.0

- **Fontes, medidas e precisão ([`NUTRITION_ENGINE_3.0.md`](NUTRITION_ENGINE_3.0.md)):**
  - Extração reproduzível (`tools/nutrition/extract_verified_data.py`) a partir de **TACO 4ª Edição** (`Taco-4a-Edicao.xlsx`), **USDA SR Legacy 2018-04** (`FoodData_Central_sr_legacy_food_csv_2018-04.zip`) e **IBGE POF 2008–2009** (`liv50000.pdf`).
  - **146 medidas caseiras** por alimento/preparo/utensílio cobrindo **39 alimentos** (`11` sem entrada verificada seguem em `g`/`mL`), mais calibração pessoal em `personal_measure` (vazia por padrão, sem alterar valores oficiais).
  - **10 nutrientes estendidos** com lacunas transparentes (`"?"`) sempre que não publicados na origem: `ADDED_SUGARS` (`50/50 "?"`, nunca auto-derivado de `TOTAL_SUGARS`), `TOTAL_SUGARS` (`40/50 "?"`), `VITAMIN_B12` (`39/50 "?"`), `SATURATED_FAT` (`19/50 "?"`), `VITAMIN_C` (`14/50 "?"`).
  - Fluxos entregues: registro/ajuste rápido (`QuickPortionStore`), comparação lado a lado (`FoodComparisonScreen`), modelos semanais (`planner_week_template`) e exportação CSV local via SAF (`CsvExport`).

---

## 5. Parte IV — Design System 2.0, Desempenho, Migração e Auditoria

- **Design System 2.0 ([`DESIGN_SYSTEM_2.0.md`](DESIGN_SYSTEM_2.0.md)):** tokens claros/escuros em `Theme.kt`, componentes acessíveis em `DesignSystem.kt` (`LingoCard`, `LingoSectionHeader`, `LingoBadge`, `LingoFeedbackBanner`, `LingoMetricRow`), correção da sobreposição em `NutritionScreen` (`DailyTotals`), teste `Accessibility12Test` e 9 capturas visuais em claro/escuro aprovadas.
- **Desempenho e Profiling ([`PERFORMANCE_1.2.md`](PERFORMANCE_1.2.md)):** busca alimentar `-85,4%`, consulta de vocabulário `-84,5%`, quadros lentos (janky frames) `36,12% → 30,95%`, PSS em repouso `77.766 KB → 74.204 KB`, warm start `248 ms → 181 ms`, avaliação fundamentada de `androidx.profileinstaller` e Baseline Profiles.
- **Migração e Backup ([`MIGRACAO_1.1_1.2.md`](MIGRACAO_1.1_1.2.md)):** schema SQLite `2 → 3` (7 novas tabelas), suporte `1 → 3` e `2 → 3`, compatibilidade retroativa com backups `version=1, schema=2`, e atualização in-place `adb install -r` da 1.1 para a 1.2 verificada no emulador offline.
- **Validação Independente e Bateria de Testes ([`VALIDACAO_INDEPENDENTE_1.2.md`](VALIDACAO_INDEPENDENTE_1.2.md), [`TESTES_1.2.md`](TESTES_1.2.md)):** 1 achado crítico, 4 graves e ajustes menores apontados pelo auditor independente foram corrigidos e revalidados na bateria final (`66/66` JVM + `40/40` instrumentados + `lintDebug` 0 erros).

---

## 6. Orquestração de Subagentes e Divisão de Trabalho

| Subagente | Escopo executado | Integração |
|---|---|---|
| `curriculum-engineer` | Auditoria da 1.1, expansão EN/ES, histórias, diálogos, notas gramaticais, listening/speaking e validadores | Integrado e corrigido após auditoria independente |
| `learning-engine` | `PedagogicalGrader`, diagnóstico, 8 novas modalidades, `ImmersionScreen`, integração FSRS-6 | Integrado e endurecido pós-auditoria (regressões em `PedagogicalGraderTest`) |
| `speech-engineer` | Auditoria WAV 1.1, pipeline Kokoro-82M `.m4a`, `SpeechControls`, `feature/speaking/`, benchmark Vosk | Integrado com benchmark complementar de `whisper.cpp` em host |
| `nutrition-engineer` | Extração TACO/USDA/IBGE POF 2008–2009, 10 nutrientes estendidos, 146 medidas, calibração, comparação, modelos semanais e CSV | Integrado com 0 erros no `NutritionCatalogValidator` |
| `ui-designer` | Auditoria visual da 1.1, `Theme.kt`, `DesignSystem.kt`, drawables, `HomeScreen`, `NutritionScreen` (`DailyTotals`) e `ProfileScreen` | Integrado em `MainActivity` e `LanguagesScreen` pelo agente principal |
| `performance-engineer` | Otimizações em `Nutrition`, `MemoryVocabulary`, `QuickPortionStore`, `MealDiary`, chaves `LazyColumn`, benchmarks JVM/emulador e `PERFORMANCE_1.2.md` | Integrado e atualizado com a nota pós-auditoria em `MainActivity.kt` |
| `independent-auditor` | Auditoria crítica somente leitura identificando 1 crítico, 4 graves e ajustes menores | Todos os apontamentos corrigidos e revalidados na build final |
| **Agente principal** | Arquitetura, `LingoDb` v3, `LocalBackup` v2, navegação, `AndroidManifest`, correções pós-auditoria, `whisper.cpp`, upgrade real `1.1→1.2`, inspeção visual, relatórios e APK final | Build, assinatura e testes finais executados após última edição |

---

## 7. Limitações Explicitamente Documentadas

1. **Sem teste em dispositivo físico:** todas as medições Android, testes instrumentados, reprodução `MediaPlayer` e atualização `1.1 → 1.2` ocorreram em emulador (`Lingo_Offline_API35`, API 35 x86_64) em modo offline.
2. **Sem avaliação auditiva humana subjetiva:** os 1.093 áudios do Kokoro-82M foram validados por métricas acústicas automatizadas e testes instrumentados de decodificação, sem audição humana sistemática.
3. **ASR offline experimental fora da APK padrão:** exige importação opcional de modelo local pelo usuário via SAF, decisão fundamentada no impacto em tamanho e memória medido no benchmark.
4. **Lacunas de origem nutricional mantidas como `"?"`:** `ADDED_SUGARS` (`50/50`), `TOTAL_SUGARS` (`40/50`), `VITAMIN_B12` (`39/50`), `SATURATED_FAT` (`19/50`), `VITAMIN_C` (`14/50`) e ausência de medidas caseiras em `11` alimentos não publicados na IBGE POF 2008–2009.
