# Writing Lab — Lingo Mobile 1.5.3

## Visão Geral
O **Writing Lab** (`WritingLabScreen.kt` + `WritingCatalog.kt`) oferece um ambiente offline dedicado à produção escrita independente, permitindo que o estudante formule suas próprias frases em vez de apenas traduzir respostas fixas.

## Cobertura Pedagógica (40 atividades originais)
- **Inglês:** 28 atividades nos níveis **Pré-A1**, **A1** e **A2**.
- **Espanhol:** 12 atividades nos níveis **Pré-A1**, **A1** e **A2**.
- **Situações comunicativas:** apresentação pessoal, rotina, mensagens para amigos, solicitação de informações, convites, pequenos e-mails, relatos de acontecimentos, experiências e opiniões simples.
- Cada atividade contém objetivo comunicativo, instruções claras, nível, critérios verificáveis, vocabulário de apoio clicável e exemplos revisados (sempre exibidos apenas sob demanda).

## Quatro Modalidades de Escrita
1. **Guiada (`GUIDED`):** vocabulário de apoio clicável e botão opcional para inserir o início da frase sem sobrescrever texto existente.
2. **Semiguiada (`SEMI_GUIDED`):** objetivos comunicativos e expressões de apoio sem frase pronta.
3. **Livre (`FREE`):** produção independente com foco máximo e feedback limitado ao que pode ser verificado localmente.
4. **Reescrita (`REWRITE`):** ciclo de revisão após receber feedback, incrementando `revisionCount` sem alterar automaticamente o texto do aluno.

## Rascunho e histórico

O editor salva o rascunho após 650 ms sem digitação, ao sair da tela ou ao colocar o aplicativo em segundo plano. **Salvar** permite gravar imediatamente. A contagem reconhece pontuação e contrações. A análise identifica os critérios atendidos e sinaliza quando o texto mudou depois da última avaliação.

**Criar versão com as correções** só fica disponível quando há uma construção sugerida para o texto atual. A ação depende de um toque do estudante. **Comparar versões** permite retomar até cinco textos anteriores por atividade. Retomar também guarda o texto que estava aberto. A primeira conclusão entra no histórico uma única vez.

O banco usa `writing_draft` e `writing_revision`, incluídas no backup v6. O arquivo de backup é legível e deve ser guardado em ambiente privado. O motor local cobre regras específicas e pode apresentar avaliação inconclusiva. [Limites da correção](WRITING_ENGINE.md)
