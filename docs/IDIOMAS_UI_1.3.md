# Idiomas no Lingo Mobile 1.3

A trilha da versão 1.2 mostrava unidades e lições como uma lista de cartões numerados. As ações de prática dividiam espaço no mesmo cartão, antes do conteúdo. Nas lições, o exercício de associação distribuía frases e traduções em blocos verticais e a confirmação usava cartões estáticos. As capturas da trilha anterior (`docs/evidencias/1.3/antes/02b-unidade.png`) e da lição anterior (`docs/evidencias/1.3/antes/03-licao.png`) registram esses estados.

## Percurso

- A próxima lição ou atividade em andamento aparece no topo da aba. Os acessos à Imersão e à Prática oral ficam logo abaixo.
- Cada unidade tem cabeçalho com nível CEFR, progresso e revisão. O percurso liga os nós das lições e usa texto, ícone e cor para identificar a etapa em andamento, a próxima lição, as concluídas e as disponíveis. O nó e seu cartão formam um único alvo de toque. Todas as lições permanecem abertas para prática.
- Entre unidades, as paradas para histórias, diálogos e escuta abrem as seções correspondentes da Imersão. O painel Revisão e progresso reúne vocabulário, erros pendentes, práticas, conquistas e histórico.
- A lista monta unidades e lições conforme o usuário rola. O estado de rolagem é mantido ao alternar entre trilha e lição dentro da aba. A progressão vem da sessão ativa e das conclusões gravadas no SQLite.

## Exercícios, retorno e revisão

O enunciado e o progresso ficam acima de alternativas com seleção visível. O painel de áudio comunica a reprodução e dá acesso à transcrição e à reprodução lenta. A associação usa duas colunas quando há largura para a leitura e passa para uma coluna em telas estreitas ou com fonte ampliada.

O retorno de acerto, erro e imprecisão usa o veredicto do corretor existente, com ilustração, texto e cores semânticas. A confirmação continua mostrando a resposta, a explicação e a nota gramatical quando disponíveis. O resumo de conclusão mostra acertos, XP registrado no curso, progresso da unidade e a próxima etapa disponível. A revisão de vocabulário usa o agendamento existente e mostra os cartões avaliados na sessão.

A Imersão leva as histórias à leitura em um painel próprio e usa etapas com progresso para os cenários. O Laboratório de Fala destaca a frase de referência, a gravação local e a comparação, preservando as opções de reprodução, transcrição e armazenamento locais.

