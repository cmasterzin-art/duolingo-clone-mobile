# Learning Engine 2.0 — Lingo Mobile 1.2

O **Learning Engine 2.0** aprofunda o motor pedagógico mantendo execução **100% offline e determinística**, sem inteligência artificial generativa, sem bloqueios por erros e sem perda dos estados legados de estudo ou do agendador **FSRS-6**.

## 1. Motor de Correção Determinística (`PedagogicalGrader`)

Implementado em [`PedagogicalGrader.kt`](../app/src/main/java/br/app/lingo/domain/learning/PedagogicalGrader.kt), o avaliador classifica respostas digitadas, lacunas, transformações, correções de erros, ditados e escrita guiada em **6 vereditos** e **13 categorias determinísticas de erro**.

### Vereditos (`GradeVerdict`)
- `CORRECT`: correspondência exata normalizada com a resposta principal.
- `VALID_VARIANT`: correspondência com uma alternativa revisada (`alternativesTarget` / `alternativesPt`, incluindo extração segura de variantes de lacuna via `Exercise.gapAlternatives()`).
- `MINOR_TYPO`: aceito apenas quando há distância de edição 1 em uma única palavra com 5+ caracteres **que não é** palavra funcional/artigo/preposição/pronome/auxiliar, **não é** par mínimo acentual do espanhol (`esta/está`, `tu/tú`, `el/él`, `si/sí`, `como/cómo`, `que/qué`, etc.), **não é** flexão verbal/nominal/gênero (`-s`, `-d`, `-r`, trocas `o/a/e/s/é/ó/í/á`, grupos de conjugação) e **não existe** no vocabulário real do idioma (`knownRealWordsByCourse`).
- `GRAMMAR_ERROR`: erro gramatical diagnosticado deterministicamente e ligado a uma nota/conceito (`conceptId`).
- `SEMANTIC_ERROR`: substituição lexical ou contraste semântico conhecido (`VOCABULARY`).
- `UNDETERMINED`: quando o texto foge do padrão diagnosticável com segurança (por exemplo, frases não relacionadas), devolvendo as respostas esperadas e a explicação pedagógica da lição **sem inventar diagnóstico**.

### As 13 Categorias de Erro (`ErrorCategory`)
1. `SUBJECT_VERB_AGREEMENT` (Concordância verbal — ex.: `"She go to school every day."` → `"She goes to school every day."`)
2. `CONJUGATION` (Conjugação e tempo verbal — ex.: `goed/went`, `ser/estar`, pretéritos e infinitivos)
3. `PREPOSITION` (Preposição — `in/on/at`, `en/a/de/por/para`)
4. `WORD_ORDER` (Ordem das palavras)
5. `ARTICLES` (Artigos — `a/an/the`, `el/la/un/una`)
6. `PRONOUNS` (Pronomes e possessivos)
7. `VOCABULARY` (Vocabulário / contraste semântico)
8. `SPELLING` (Ortografia)
9. `ACCENTUATION` (Acentuação gráfica e diacríticos)
10. `MISSING_WORDS` (Omissão de palavras)
11. `EXTRA_WORDS` (Palavras adicionais)
12. `INTERROGATIVE` (Construção interrogativa e inversão/auxiliares)
13. `NEGATION` (Negação — `don't/doesn't/didn't`, `no`)

## 2. Novas Modalidades de Exercício (`Kind`)

O enum [`Kind`](../app/src/main/java/br/app/lingo/domain/learning/CourseContent.kt) foi estendido dos 7 tipos da 1.1 para **15 modalidades**:
- Legadas preservadas: `CHOICE`, `TYPE`, `ORDER`, `GAP`, `PAIR`, `LISTEN`, `DICTATION`.
- Novas na 1.2:
  1. `READING` — compreensão textual com pergunta interpretativa.
  2. `DIALOGUE_GAP` — diálogo contextualizado com lacuna.
  3. `ERROR_FIX` — identificação e correção de construção incorreta.
  4. `TRANSFORM` — transformação estrutural (afirmativa/negativa/interrogativa/tempo/variedade).
  5. `CONTEXT_DICTATION` — ditado contextualizado com áudio neural.
  6. `GUIDED_WRITING` — produção escrita guiada com variantes validadas.
  7. `MINIMAL_PAIR` — distinção auditiva de pares mínimos.
  8. `SIMULATION` — simulações cotidianas estruturadas (restaurante, hotel, loja, transporte, saúde).

## 3. Central de Imersão e Diagnóstico Opcional

- [`ImmersionScreen.kt`](../app/src/main/java/br/app/lingo/feature/languages/ImmersionScreen.kt) organiza a imersão offline em 6 abas: **Histórias** (24), **Diálogos** (30), **Escuta** (40 sessões), **Prática oral** (60 atividades com atalho ao Speaking Lab), **Gramática** (45 notas com revisão e botão `"Praticar conceito"`) e **Revisões contextualizadas** (correção de erros, transformações, escrita guiada e pares mínimos).
- [`DiagnosticQuiz.kt`](../app/src/main/java/br/app/lingo/domain/learning/DiagnosticQuiz.kt) oferece um teste diagnóstico opcional de 12 itens por idioma (Pré-A1, A1, A2) persistido em `learn_diagnostic`. Ele sugere uma unidade inicial sem jamais bloquear nenhuma lição.

## 4. Evolução do FSRS-6 e Diagnóstico de Dificuldades

- A implementação de referência [`DefaultFsrsEngine.kt`](../app/src/main/java/br/app/lingo/domain/memory/vendor/DefaultFsrsEngine.kt) e os 39 vetores `py-fsrs` permanecem intactos e validados (`MemoryFsrsReferenceTest`).
- Os erros classificados pelo `PedagogicalGrader` são gravados em `learn_error_log` (com `category` e `concept_id`).
- [`MemoryVocabulary.kt`](../app/src/main/java/br/app/lingo/domain/memory/MemoryVocabulary.kt) integra vocabulário de lições, histórias e diálogos (**1.183 cartões únicos**) com índices por unidade e conceito, mantendo todos os IDs da 1.1.
- [`MemoryStore.kt`](../app/src/main/java/br/app/lingo/feature/memory/MemoryStore.kt) mapeia erros de `learn_error_log` (tanto por `exercise` quanto pela unidade da `GrammarNote` ligada ao `concept_id`) para priorizar cartões relacionados na fila FSRS e alimentar os filtros **Com erros**, **Unidade** e **Conceito** em [`MemoryScreen.kt`](../app/src/main/java/br/app/lingo/feature/memory/MemoryScreen.kt), sem fabricar histórico retroativo em migrações.
