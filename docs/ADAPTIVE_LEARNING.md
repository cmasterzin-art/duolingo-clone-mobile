# Estudo personalizado · 1.4.1

Em Idiomas, **Estudo personalizado** oferece rodadas de 10, 20 ou 30 exercícios, com estimativas de 5, 10 ou 15 minutos. A prática livre organiza rodadas de 12 exercícios. O tempo não encerra a atividade e as rodadas podem ser repetidas.

O seletor trabalha por idioma. Alterna exercícios com erro pendente ou nos últimos 30 dias, cartões vencidos associados a exercícios, palavras encontradas nos últimos sete dias com exercício identificado, a próxima lição, temas com dificuldade e itens vistos poucas vezes. Quando há opções, alterna modalidades e elimina IDs repetidos. Em uma instalação nova, começa pela ordem da trilha.

A **Central de dificuldades** conta separadamente as 13 categorias do corretor e as tentativas incorretas de escuta. Uma tentativa de escuta pode ter também uma categoria. A prática dirigida repete os exercícios com dificuldades e varia dentro dos temas desses exercícios. Os temas usam o conceito quando há título de gramática vinculado ou o título da lição. Erros antigos ainda pendentes entram na prática, mesmo fora da janela dos contadores.

A sequência de IDs, a posição, o retorno de correção e o token usam a sessão existente. A troca de atividade pede confirmação se houver sessão em andamento. As respostas seguem as regras existentes de correção, XP e FSRS-6. Um cartão lexical vencido também pode trazer o exercício de origem de volta ao treino. Isso não atribui uma nota à palavra isolada. A avaliação do cartão individual continua disponível em Cartões. A seleção e a consulta de estatísticas não avaliam cartões.

Os testes em `AdaptiveLearningTest` verificam variedade, duração, idioma, erros, revisão e seleção de atividades novas. `AdaptivePersistenceTest` cobre gravação idempotente, retomada, contagem de tempo e prática repetida.
