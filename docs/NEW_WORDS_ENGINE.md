# Palavras novas · 1.4.1

## Durante a atividade

O usuário pode tocar nos termos sublinhados ou nos já conhecidos. A folha de consulta mostra a tradução principal, classe, forma de base quando diferente e a origem. O comando de áudio aparece quando há reprodução local. Na ausência de clipe avulso, pode usar a frase visível ou uma voz local do sistema. Exemplos e alternativas ficam em **Mais detalhes** quando disponíveis e liberados. Uma palavra desconhecida recebe aviso de indisponibilidade e fica fora da geração de cartões.

[WordText](../app/src/main/java/br/app/lingo/feature/languages/PersonalWords.kt) mantém os intervalos do texto e oferece ações de acessibilidade por palavra. O aviso textual e o sublinhado complementam a cor. A folha tem estado local, independente do rascunho da resposta. Em ordenação, a consulta é separada dos botões que montam a frase. Em escuta, o texto oculto permanece oculto. No cartão direto, o destaque aparece na frente, mas a consulta só é liberada ao revelar a resposta. O cartão inverso e o de áudio registram o termo ao exibi-lo.

## Identidade e persistência

[Lexicon](../app/src/main/java/br/app/lingo/domain/lexical/Lexicon.kt) mantém um índice por idioma. O identificador inclui curso, lema e, quando necessário, sentido. A análise preserva a forma de superfície e os deslocamentos. [Dados e cobertura](LEXICAL_DATABASE.md).

[LexicalStore](../app/src/main/java/br/app/lingo/feature/languages/LexicalStore.kt) opera em transação. A primeira apresentação insere o termo em `lexical_word`. A chave de `lexical_view` combina idioma, atividade e identificador. Ela guarda o destaque de estreia, inclusive quando a mesma palavra aparece novamente no feedback. O calendário e o relógio não determinam a novidade. Uma etapa de estudo usa o token persistido da sessão e sua posição. Ao avançar ou iniciar outra sessão, gatilhos liberam as marcações antigas. A Imersão e os cartões usam uma visita salva no Compose. Reabrir o mesmo item como nova visita conta outra exposição.

O registro lexical conserva a primeira grafia, o primeiro e o último instante observados, contagens de apresentações e consultas e a referência disponível ao exercício, conceito e cartão. A tabela `lexical_unit` registra as unidades por onde o termo passou. Uma ocorrência repetida na mesma etapa conta uma vez. A apresentação é observada na composição da interface. Em listas com pré-composição, um trecho próximo à área visível pode ser registrado antes da leitura.

Na migração do esquema 3 para o 4, o histórico usa tentativas datadas de atividades cujo enunciado é recuperável e termos de cartões efetivamente avaliados na revisão manual. Os instantes legados correspondem aos registros de resposta ou avaliação. A migração não atribui contatos anteriores por simples conclusão de unidade, respostas ocultas, itens do catálogo ou datas estimadas. Exportações no formato v3 preservam os registros. As versões v1 e v2 passam pela reconstrução após validação.

## Vocabulário e revisão

**Idiomas → Palavras** filtra por idioma, unidade, recentes, ausência de revisão, expressões e dificuldades (ao menos dois lapsos). A fila prioriza vencidos e itens ainda sem nota. Cada rodada oferece até 15 cartões e pode ser repetida. Adicionar pela consulta favorita o cartão. Iniciar uma rodada não favorita seus itens.

O vínculo tenta o cartão já associado, o vocabulário do curso e os cartões pessoais por idioma, termo ou lema e tradução compatível. Se necessário, cria um cartão pessoal. Uma edição de termo ou tradução de um cartão ainda sem notas rompe o vínculo anterior. Sinônimos livres não são deduplicados por similaridade. A avaliação continua sob responsabilidade do FSRS-6. Abrir a consulta aumenta apenas o contador de consultas.

Os estados são calculados com o histórico atual. **Encontrada** marca contato, **Em aprendizado** indica cartão iniciado, **Em revisão** acompanha os estados de revisão e reaprendizado. **Familiar** requer fase de revisão, ao menos quatro avaliações e menos de um lapso por quatro avaliações. É uma indicação de retenção observada no cartão.

Os testes `LexiconTest` e `LexicalPersistenceTest` exercitam sentidos, idiomas, primeira apresentação, abertura repetida, retomada, vínculo, nota, edição e restauração.
