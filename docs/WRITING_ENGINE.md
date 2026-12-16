# Writing Engine — Lingo Mobile 1.5.2

## Arquitetura e Filosofia
O **Writing Engine** (`app/src/main/java/br/app/lingo/domain/writing/WritingEngine.kt`) estende a filosofia conservadora e determinística do `PedagogicalGrader` e do Explain My Answer 1.1 para textos livres, operando 100% offline sem LLM embarcado ou APIs remotas.

## Classificação Tripartida de Feedback
1. **`CONFIRMED_ERROR` (Erro confirmado):** violação demonstrável de uma regra gramatical ou ortográfica determinística (ex.: concordância sujeito-verbo em fronteira de oração como `"my bus are delayed"` → `"is"`, artigos indefinidos `a/an` em palavras de som inicial conhecido, dupla negação, formas irregulares como `goed`/`buyed`/`eated`, acentuação e `ser`/`estar` em espanhol).
2. **`SUGGESTION` (Sugestão):** critérios comunicativos ou de extensão da atividade ainda não atendidos (ex.: número mínimo de palavras ou palavras-chave de objetivo), sem afirmar que a construção do estudante esteja gramaticalmente errada.
3. **`INCONCLUSIVE` (Avaliação inconclusiva):** exibido honestamente quando não há erros confirmados pelas regras locais, mas o texto não coincide exatamente com exemplos de referência — deixando claro que as regras locais têm cobertura limitada e não avaliam semântica livre.

## Exemplo Verificado
- **Entrada:** `"Hi! I will arrive late because my bus are delayed."`
- **Diagnóstico:** `CONFIRMED_ERROR` · *Concordância verbal* · Trecho destacado: `"my bus are"` · Explicação: *Concordância verbal: como “my bus” está no singular, utilize “is” em vez de “are”.*
- **Construção sugerida (comparativa, sem alterar o texto automaticamente):** `"Hi! I will arrive late because my bus is delayed."`

## Salvaguardas contra Falsos Positivos e Regressões
- Fronteiras de oração explícitas para evitar falsos positivos em sujeitos compostos ou orações relativas (`"the people on my bus are"`).
- Normalização NFC preservando diacríticos ao chamar `PedagogicalGrader.equivalent(...)`, mantendo ativo o contraste de acentos em espanhol (ex.: `leí` vs `lei`).
- Proteção contra sobreposição de ranges (`fix.target.range.first < start`) ao montar a sugestão comparativa.
- Cobertura de testes automatizados em `WritingEngineTest.kt` e `Lingo152ImmersionTest.kt`.
