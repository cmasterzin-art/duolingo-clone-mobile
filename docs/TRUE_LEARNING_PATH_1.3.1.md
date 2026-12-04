# Trilha de Idiomas 1.3.1

A trilha ocupa o centro da tela com estações circulares de 62 a 76 dp. A amplitude da curva acompanha a largura útil. Os conectores dos itens vizinhos compartilham um ponto de junção, inclusive quando um nó tem espaço extra para a ação recomendada. A leitura da referência orientou o ritmo vertical, a posição dos círculos e o destaque da próxima ação. As formas, a paleta e as ilustrações pertencem ao Lingo. [Referência visual](https://blog.duolingo.com/pt/nova-pagina-inicial-duolingo/)

- O percurso distingue lição concluída, próxima lição, retomada e lição disponível. O avanço de uma sessão em andamento aparece no anel do nó. O título da lição, seu objetivo e a ação ficam no painel aberto pelo nó. A próxima ação também tem um atalho visível.
- Cada capítulo mostra seu nível, o progresso na unidade e uma pequena ilustração relacionada ao tema. Revisar uma unidade abre a revisão cumulativa existente. As estações de histórias, diálogos, escuta e prática oral levam às experiências que já fazem parte do curso.
- A primeira visita ao curso começa perto da atividade em andamento ou da próxima lição. Inglês e espanhol têm âncoras próprias, preservadas ao alternar de curso. Os botões no cabeçalho levam ao início e à atividade atual.
- Imersão, laboratório de fala, prática livre, conquistas, histórico e vocabulário continuam acessíveis. Lições disponíveis e concluídas podem ser praticadas em qualquer ordem.
- O enunciado ganhou mais espaço e o progresso passou a aparecer na mesma linha do título. O retorno à trilha usa um botão com nome acessível. O feedback, o áudio, a correção pedagógica, o XP e o registro de memória usam as regras existentes.
- As consultas de progresso, sessão, revisão, diagnóstico e histórico executam em I/O. A confirmação de uma resposta usa a transação de correção existente. A trilha usa uma lista preguiçosa, identificadores estáveis e caminhos vetoriais cacheados por item.

O teste Android `LearningTrail131Test` usa SQLite em memória. Ele prepara a conclusão de uma unidade, verifica a âncora inicial da próxima, alterna os cursos e inicia outra tentativa de uma lição já concluída.
