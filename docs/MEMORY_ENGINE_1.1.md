# Motor de memória 1.1

A aba de idiomas abre **Vocabulário e revisão**. São 228 cartões no catálogo inicial, 144 de inglês e 84 de espanhol. O dicionário oferece pesquisa por expressão, tradução ou exemplo, filtros de pendências, favoritos e entradas pessoais, pronúncia quando disponível e histórico de avaliações. Inglês e espanhol têm catálogos e estados separados. O usuário pode adicionar uma expressão própria ou duplicar uma ficha do catálogo mantendo o original.

A sessão adaptativa prioriza cartões vencidos, expressões ligadas a erros pendentes anteriores e cartões novos, nessa ordem. Há uma ação para antecipar revisões. Qualquer cartão pode ser aberto manualmente. Os modos incluem tradução direta, tradução inversa, reconhecimento em contexto e escuta com o mesmo mecanismo de áudio local do curso. A transcrição substitui a escuta quando o áudio não está disponível.

## Implementação e fontes

O motor matemático é derivado de `bee-fsrs v0.1.0`, commit `1ed708aa0bf4a68d4eb5af1d317385a469d66134`, Kotlin, MIT. O projeto FSRS-Kotlin indicado tem declaração MIT no README e vem acoplado à interface e aos modelos de outro aplicativo. O módulo adotado é independente de interface, persistência e rede. A versão implementa FSRS-6.x com 21 parâmetros, retenção desejada de 0,90 e intervalo máximo de 36.500 dias. O app usa passos curtos de 1 e 10 minutos e reaprendizado de 10 minutos. A pequena variação aleatória de intervalo foi desativada para reprodução determinística. [Versão do bee-fsrs](https://github.com/bee-san/bee-fsrs/releases/tag/v0.1.0) · [Implementação FSRS-Kotlin](https://github.com/open-spaced-repetition/FSRS-Kotlin) · [Implementação de referência](https://github.com/open-spaced-repetition/py-fsrs/tree/v6.3.1)

A conferência executou o `py-fsrs v6.3.1`, commit `3abe686e9c058d3f3c00bbeb92e68b71211b2b31`. Nos intervalos de pelo menos um dia, o port Kotlin usava a dificuldade já atualizada no cálculo de estabilidade. O Python usa a dificuldade anterior. Em uma revisão **Errei** após sete dias, partindo de estabilidade 5 e dificuldade 6, o port resultava em estabilidade aproximada de 0,960159 e a referência em 0,982111. O cálculo Kotlin agora usa a dificuldade anterior. O arredondamento de dias em empate também segue a referência, com 2,5 dias arredondados para 2. As três classes de dados foram compiladas sem `@JvmRecord` para compatibilidade com Android 8. Os avisos MIT originais estão em `app/src/main/assets/licenses/fsrs`. [Código do agendador de referência](https://github.com/open-spaced-repetition/py-fsrs/blob/v6.3.1/fsrs/scheduler.py)

## Registro de revisões

Uma expressão tem um identificador estável por idioma. Exercícios objetivos ligados a essa expressão registram **Bom** quando corretos e **Errei** quando incorretos. A origem da nota aparece no histórico. Uma atividade de associação com várias expressões não vira uma nota única de vocabulário. Em flashcards, o usuário pode escolher **Errei**, **Difícil**, **Bom** ou **Fácil**.

SQLite grava a situação do cartão e seu histórico na mesma transação. O cartão armazena estágio, passo, dificuldade, estabilidade, última avaliação, próxima recomendação, número de revisões e lapsos. A interface evita gravações duplicadas quando um botão é acionado novamente com a mesma versão do estado. Uma avaliação **Errei** em cartão na fase de revisão conta como lapso e inicia reaprendizado. Datas sugeridas orientam a ordem das sessões e o acesso aos cartões permanece livre.

Na primeira abertura da 1.1, o histórico educacional anterior continua disponível. A fila pode priorizar cartões novos associados a erros ainda pendentes da 1.0. Uma tentativa antiga binária não permite reconstruir a confiança do usuário nem os estágios de revisão. Os estados FSRS começam no primeiro evento novo.

## Verificação

A suíte FSRS tem 39 casos com entradas do port e saídas recalculadas pelo `py-fsrs`, incluindo um empate de arredondamento. O gerador em `app/src/test/resources/memory/MemoryGenerateReferences.py` registra o procedimento. Os oito testes JVM passaram em execução isolada com Kotlin 2.0.21 e JUnit 4.13.2. Eles cobrem estágios iniciais, revisão antecipada, lapso, reaprendizado e relógio atrasado. Os testes Android exercitam persistência após reabertura, favoritos, separação por idioma, histórico, prevenção de duplicações e manutenção dos erros legados sem avaliações fabricadas. Consulte o relatório de testes para o resultado integrado.
