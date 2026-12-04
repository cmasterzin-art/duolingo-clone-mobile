# Relatório de Testes e Verificações — Lingo Mobile 1.2

**Comando final executado após a última alteração de código:**
```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug connectedDebugAndroidTest --console=plain
```
**Resultado geral:** `BUILD SUCCESSFUL` (código de saída `0`) — **0 falhas, 0 erros, 0 testes ignorados (`skip=0`)**.

---

## 1. Testes Unitários JVM (`testDebugUnitTest` — 66/66 aprovados)

| Suíte | Casos | Status | Cobertura principal |
|---|---:|---|---|
| `CatalogAcceptanceTest` | 5 | Aprovado | Integridade do catálogo alimentar base |
| `Curriculum11Test` | 6 | Aprovado | Preservação dos invariantes da 1.1 compatíveis com a 1.2 |
| `Curriculum12Test` | 5 | Aprovado | 100 EN, 50 ES, 1.864 exercícios, 962 seeds de vocabulário, 24 histórias, 30 diálogos, 45 notas, 40 listening, 60 speaking |
| `LearningDomainTest` | 3 | Aprovado | Domínio de lições e sessões de estudo |
| `LearningEngine2Test` | 3 | Aprovado | Diagnóstico, novas modalidades e Central de Imersão |
| `MemoryFsrsReferenceTest` | 1 | Aprovado | Paridade do `DefaultFsrsEngine` contra referência FSRS-6 |
| `MemoryScheduleTest` | 4 | Aprovado | Agendamento FSRS e filas de revisão |
| `MemoryVocabularyTest` | 3 | Aprovado | 1.183 termos únicos, SHA-256 determinístico e filtros por unidade/conceito |
| `Nutrition11DomainTest` | 5 | Aprovado | Invariantes nutricionais da 1.1 |
| `NutritionEngine3Test` | 7 | Aprovado | Validador do catálogo, 146 medidas IBGE/USDA, calibração pessoal, 10 nutrientes estendidos e comparação |
| `NutritionEngineTest` | 9 | Aprovado | Aritmética `BigDecimal` de macronutrientes e porções |
| `PedagogicalGraderTest` | 5 | Aprovado | 13 categorias de erro, 6 veredictos e casos de regressão da auditoria |
| `PerformanceBenchmarkTest` | 1 | Aprovado | Latência de busca alimentar e indexação de vocabulário |
| `PlannerRulesTest` | 5 | Aprovado | Regras do planejador semanal inteligente |
| `SpeakingLabTest` | 4 | Aprovado | `TextComparison` determinístico e utilitários do Laboratório de Fala |
| **Total JVM** | **66** | **66/66** | **0 falhas, 0 erros, 0 ignorados** |

---

## 2. Testes Instrumentados Android (`connectedDebugAndroidTest` — 40/40 aprovados)

**Ambiente:** Emulador `Lingo_Offline_API35(AVD) - 15` (Android 15 / API 35 x86_64, modo avião / offline).

| Suíte | Casos | Status | Cobertura principal |
|---|---:|---|---|
| `Accessibility12Test` | 1 | Aprovado | Cabeçalhos semânticos (`Heading`) e navegação pelas abas e módulos principais |
| `Backup11Test` | 7 | Aprovado | Compatibilidade retroativa e integridade SHA-256 de backups 1.1 (`version=1, schema=2`) |
| `Backup12Test` | 2 | Aprovado | Exportação/restauração `version=2, schema=3` e restauração de backup 1.1 em schema 3 |
| `MemoryStorageTest` | 3 | Aprovado | Persistência FSRS no SQLite |
| `Migration11Test` | 2 | Aprovado | Migração `1 → 3` preservando registros da 1.0 |
| `Migration12Test` | 1 | Aprovado | Migração `2 → 3` preservando FSRS, receitas, planejador, tema e criando tabelas v3 |
| `Nutrition11StoreTest` | 1 | Aprovado | Receitas e metadados nutricionais da 1.1 |
| `Nutrition12StoreTest` | 2 | Aprovado | `PersonalMeasureStore`, `QuickPortionStore` e modelos semanais |
| `OfflineAudio11Test` | 2 | Aprovado | Contrato base de áudio offline |
| `OfflineAudio12Test` | 2 | Aprovado | Manifesto, existência dos 1.093 `.m4a` e reprodução real via `MediaPlayer` |
| `OfflineStorageTest` | 9 | Aprovado | Persistência offline completa do banco `lingo-local.db` |
| `PlannerAcceptanceTest` | 5 | Aprovado | Despensa, favoritos e lista de compras |
| `SpeakingLabInstrumentedTest` | 3 | Aprovado | `SpeakingPreferences`, limpeza automática em `cacheDir/speaking_tmp/` e fluxo local |
| **Total Instrumentado** | **40** | **40/40** | **0 falhas, 0 erros, 0 ignorados** |

---

## 3. Lint, Assinatura, Permissões e Upgrade Real

- **Android Lint (`lintDebug`):** **0 erros**, 10 avisos (`ObsoleteGradleDependency` x8, `MutableCollectionMutableState` x1 e 1 aviso menor).
- **Assinatura (`apksigner verify --verbose --print-certs`):** verificada na APK final `Lingo-Mobile-1.2-debug.apk` com certificado SHA-256 **`022154f1885ef0867943b7f0d96e2abbda194a6f48ef2b1f5725419343fc2f42`** (idêntico à 1.1).
- **Permissões (`aapt2 dump permissions`):**
  - `android.permission.RECORD_AUDIO`
  - `br.app.lingo.mobile.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`
  - **Ausência confirmada de `android.permission.INTERNET`**.
- **Atualização in-place real (`1.1 → 1.2` via `adb install -r`):** executada no emulador `Lingo_Offline_API35` sobre dados pré-existentes da 1.1, confirmando `user_version = 3`, `foreign_key_check = 0` erros e preservação de `learn_session`, `meal_plan` e `app_preference`.
- **Inspeção visual final:** 9 capturas de tela em temas claro e escuro revisadas após o build final.

---

## 4. Lacunas e Condições Não Cobertas

- Nenhum teste foi executado em dispositivo físico Android (apenas emulador AVD x86_64 API 35).
- Nenhuma avaliação humana auditiva subjetiva foi realizada nos 1.093 áudios do Kokoro-82M.
- Não foi configurado módulo `:baselineprofile` / Macrobenchmark em build `release` não-debugável (justificado em [`PERFORMANCE_1.2.md`](PERFORMANCE_1.2.md)).
