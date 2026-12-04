# Validação Independente — Lingo Mobile 1.2

**Agente auditor:** `independent-auditor` (atuação somente leitura, separada da implementação)  
**Escopo auditado:** Correção pedagógica (`PedagogicalGrader`), conteúdo linguístico EN/ES, integração FSRS-6 ↔ diagnóstico de erros, navegação entre cursos na Imersão, nutrição (`FoodLibrary`, `FoodComparisonScreen`, `PersonalMeasureStore`), ciclo de gravação privada (`SpeakingLabScreen`), inicialização (`LingoApplication`) e consistência geral offline.

---

## 1. Achados Críticos e Graves Identificados na Auditoria

### 1.1 Achado Crítico (1)
- **Falsa aceitação como `MINOR_TYPO` para tempos verbais errados, infinitivos e opostos semânticos no [`PedagogicalGrader.kt`](../app/src/main/java/br/app/lingo/domain/learning/PedagogicalGrader.kt)**:
  - **Problema:** palavras reais de outro tempo verbal, infinitivo ou classe lexical distinta com distância de edição de 1–2 caracteres podiam cair na heurística de erro leve de digitação (`MINOR_TYPO`), aceitando respostas pedagogicamente inválidas.
  - **Correção aplicada:** introdução de `knownRealWordsByCourse` e `esVerbAgreementGroups` no [`PedagogicalGrader.kt`](../app/src/main/java/br/app/lingo/domain/learning/PedagogicalGrader.kt), bloqueando reclassificação como `MINOR_TYPO` quando a palavra alterada forma outra palavra válida do curso ou outra conjugação/tempo verbal, e adição de testes de regressão em [`PedagogicalGraderTest.kt`](../app/src/test/java/br/app/lingo/validation/PedagogicalGraderTest.kt).

### 1.2 Achados Graves / Major (4)
1. **Descasamento de `conceptId` entre `learn_error_log` e `MemoryVocabulary`**:
   - **Problema:** erros persistidos em `learn_error_log` nem sempre mapeavam diretamente para os identificadores de vocabulário da fila FSRS-6 ao filtrar revisões por dificuldade.
   - **Correção aplicada:** [`MemoryStore.kt`](../app/src/main/java/br/app/lingo/feature/memory/MemoryStore.kt) passou a resolver `weakConceptIds` considerando unidade e exercício associados ao erro registrado, mantendo a integridade do agendador `DefaultFsrsEngine.kt`.
2. **Curso errado ao acionar `"Praticar conceito"` na `ImmersionScreen`**:
   - **Problema:** ao alternar o chip de curso dentro da Central de Imersão e tocar em `"Praticar conceito"`, a sessão de revisão podia abrir usando o curso anteriormente ativo na aba principal.
   - **Correção aplicada:** [`MainActivity.kt`](../app/src/main/java/br/app/lingo/MainActivity.kt) passou a invocar `selectCourse(course)` explicitamente dentro do callback `onStartConceptReview`.
3. **Falsos diagnósticos em `NEGATION`, `SVA` (concordância verbal) e `CONJUGATION`, além de alternativas em diálogos com lacunas**:
   - **Problema:** regras de diagnóstico podiam disparar `NEGATION`/`SVA`/`CONJUGATION` em casos fora do escopo esperado, e exercícios `DIALOGUE_GAP` dependiam de correspondência estrita sem variantes validadas auxiliares.
   - **Correção aplicada:** reforço das guardas determinísticas em [`PedagogicalGrader.kt`](../app/src/main/java/br/app/lingo/domain/learning/PedagogicalGrader.kt), suporte explícito a `gapAlternatives()` em [`CourseContent.kt`](../app/src/main/java/br/app/lingo/domain/learning/CourseContent.kt) e novos casos de regressão em [`PedagogicalGraderTest.kt`](../app/src/test/java/br/app/lingo/validation/PedagogicalGraderTest.kt).
4. **Cinco falhas linguísticas e de conteúdo no currículo expandido**:
   - **Problema:** inconsistências pontuais identificadas pelo auditor em [`Spanish12Core.kt`](../app/src/main/java/br/app/lingo/domain/learning/Spanish12Core.kt), [`English12A1Plus.kt`](../app/src/main/java/br/app/lingo/domain/learning/English12A1Plus.kt), [`English12A2Daily.kt`](../app/src/main/java/br/app/lingo/domain/learning/English12A2Daily.kt), [`LearningScenarios.kt`](../app/src/main/java/br/app/lingo/domain/learning/LearningScenarios.kt) e [`ImmersionCatalog.kt`](../app/src/main/java/br/app/lingo/domain/learning/ImmersionCatalog.kt).
   - **Correção aplicada:** todos os 5 trechos corrigidos nos arquivos-fonte citados e o clipe `.m4a` correspondente regenerado de forma incremental pelo pipeline Kokoro-82M (`1.093` clipes validados).

---

## 2. Achados Menores Corrigidos

Ajustes de acabamento e robustez também solicitados pela auditoria e corrigidos antes da bateria final:

- [`FoodLibrary.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/FoodLibrary.kt) e [`FoodComparisonScreen.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/FoodComparisonScreen.kt): refinamento de exibição de comparação nutricional e valores ausentes `"?"`.
- [`PersonalMeasureStore.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/PersonalMeasureStore.kt): validação e persistência de medidas pessoais sem interferência na tabela oficial.
- [`LingoApplication.kt`](../app/src/main/java/br/app/lingo/LingoApplication.kt) e [`SpeakingLabScreen.kt`](../app/src/main/java/br/app/lingo/feature/speaking/SpeakingLabScreen.kt): ajuste de ciclo de vida e tratamento local privado das gravações no Laboratório de Fala.

---

## 3. Verificação Pós-Correções

Após a última edição de código que endereçou **todos** os achados acima:

- Toda a suíte JVM (**66/66**), toda a suíte instrumentada offline (**40/40** no emulador `Lingo_Offline_API35`), o `lintDebug` (**0 erros**), o `apksigner` e o `aapt2 dump permissions` foram reexecutados com `BUILD SUCCESSFUL`.
- **Limitações mantidas explicitamente:** não houve execução em aparelho físico Android nem avaliação auditiva subjetiva por ouvido humano dos clipes gerados pelo Kokoro-82M (apenas validação acústica objetiva e testes instrumentados de reprodução com `MediaPlayer`).
