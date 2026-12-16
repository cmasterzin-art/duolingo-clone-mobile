# Gamificação 2.0 · 1.4.1

## Missões e baú

A 1.4 local sorteava missões de estudo e de consumo alimentar para o mesmo baú. A 1.4.1 monta três missões educacionais por data local. Duas trabalham lições, XP, acertos ou a melhor série de acertos no dia. Uma propõe revisar cartões distintos, terminar uma história ou completar uma atividade de escuta, conforme o conteúdo dos dois cursos. A escolha usa a data e o catálogo embarcado, por isso trocar o idioma ou reiniciar o app preserva as metas do dia.

A contagem utiliza tentativas, conclusões, cartões avaliados no FSRS e o último registro de conclusão de cada história ou escuta. A missão de imersão pede uma conclusão porque a base guarda o instante mais recente por item. O progresso de um dia antigo de imersão não pode ser reconstruído com precisão a partir desses campos. A consulta de dicionário não rende acertos. O diário alimentar fica fora da consulta de missões.

O baú continua opcional. A verificação, o registro único por data e o incremento de protetores ocorrem na mesma transação. A marca de resgate da 1.4 continua válida e o app mantém seus 15 XP. O estoque comporta dois protetores. A falta de protetores ou de recompensas nunca impede a prática.

## Sequência

Os dias de estudo mantêm a data local das tentativas ou conclusões. Revisões e imersão usam o intervalo entre duas meias-noites no fuso selecionado para a consulta. A apuração de protetores considera apenas dias encerrados, preserva coberturas já usadas e mantém a maior data apurada mesmo se o relógio ou o fuso voltar ao dia anterior.

## Estilo do cachorrinho

Em **Perfil → Estilo do cachorrinho**, o usuário pode experimentar qualquer opção. A ação **Usar** verifica a conquista e salva a escolha localmente. As ilustrações vetoriais acompanham a inclinação da cabeça, as poses e a preferência de movimento reduzido.

| Acessório | Conquista |
| --- | --- |
| Lenço clássico | Disponível desde o início |
| Lenço de coral | Um exercício correto |
| Óculos de leitura | Três cartões distintos avaliados manualmente |
| Boné do céu | Uma lição concluída |
| Medalha de ouro | Vinte exercícios corretos |
| Mochila de viagem | Duas histórias diferentes concluídas |
| Coroa de estrelas | Tentativas em sete dias distintos |

A escolha usa a chave `puppy_style` da tabela `learn_pref`. O histórico existente determina as conquistas. O backup transporta as preferências, os resgates, os protetores e o histórico que fundamenta os desbloqueios.

## Verificação

`EngagementRulesTest` avalia 400 datas de missões, limites de progresso e lacunas de sequência. `Engagement141Test` verifica resgate repetido, restauração, bloqueio e uso de acessórios, meia-noite em fusos distintos e preservação dos protetores após retrocesso de data. O relatório integrado registra os resultados efetivos.
