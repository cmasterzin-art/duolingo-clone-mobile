# Mascote do Lingo Mobile 1.3

O cachorrinho tem uma orelha mais comprida que a outra, uma mancha cor de canela e uma faixa de pelo creme que se alarga no focinho. O lenço ameixa liga o personagem à paleta do Lingo. O contorno em marrom escuro preserva os detalhes no tema claro e o pelo quente mantém a silhueta legível em superfícies escuras.

| Pose | Expressão e uso |
| --- | --- |
| `HAPPY` | Sorriso de boas-vindas para o início. |
| `CELEBRATE` | Patas erguidas e brilhos para a conclusão. |
| `ENCOURAGE` | Piscadela de incentivo durante o estudo. |
| `STUDY` | Livro aberto para lições e leitura. |
| `POINT` | Pata estendida para destacar a próxima ação. |
| `REVIEW` | Lupa para revisão e prática de memória. |
| `OOPS` | Sobrancelhas inclinadas para acompanhar uma correção. |
| `PROUD` | Medalha para uma unidade ou meta concluída. |
| `SLEEP` | Cabeça inclinada e lua para estados de descanso. |
| `WAVE` | Aceno para acolher o aluno na prática oral. |

O componente `LingoPuppy` desenha as dez poses no Canvas do Compose. As poses compartilham a mesma geometria e as expressões variam pelo traçado, postura e objetos de cena. As curvas são preparadas uma vez e preservam a proporção em qualquer área de desenho. O aceno e a comemoração têm uma animação curta executada uma vez ao entrar na tela. As demais poses são estáticas.

As ilustrações são decorativas. Mensagens, instruções e ações ao redor do personagem carregam o significado e ficam disponíveis à leitura por TalkBack.
