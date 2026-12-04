# Fichas alimentares

O catálogo oferece 33 refeições e nove bebidas. Cada porção inicial é um exemplo editável para uso da ficha. Os pesos indicam gramas de parte comestível. Produtos preparados são pesados prontos, exceto os ingredientes indicados como crus antes do preparo.

## Café da manhã

| Modelo | Base em gramas | Bebidas possíveis | Combinações |
|---|---|---|---|
| CF01 | Pão francês 60, ovo cozido 100, requeijão 30, banana-prata 100 | SU01–SU04 ou BE01 | 5 |
| CF02 | Pão francês 60, queijo minas frescal 50, banana-prata 100 | SU01–SU04 ou BE01 | 5 |
| CF03 | Tapioca pronta 60, ovo cozido 100, banana-prata 100 | SU01–SU04 | 4 |

Cada café já inclui exatamente uma bebida. A quantidade de ovo é a massa comestível, sem casca. A tapioca sem recheio tem valores indisponíveis na base embarcada e gera subtotais parciais.

## Almoço

A base AL00 reúne arroz branco cozido 180, feijão carioca cozido 150, alface 50, tomate 100 e azeite 5. Suas oito combinações cruzam um dos acompanhamentos AC01/AC02 com uma das proteínas PR01–PR04.

| Grupo | Opção e preparo | Ingredientes em gramas |
|---|---|---|
| AC01 | Batata cozida | Batata inglesa 120 |
| AC02 | Purê | Batata inglesa cozida 100, leite integral 25, manteiga 5 |
| PR01 | Tilápia grelhada | Peixe pronto 150 |
| PR02 | Frango assado | Peito sem pele, pronto 150 |
| PR03 | Carne bovina assada | Patinho pronto 150, aproximado pelo grelhado |
| PR04 | Filé de frango à milanesa | Empanado pronto 150 |

O azeite pertence à salada. A composição do filé à milanesa já inclui a gordura de fritura. O código de uma variante preserva as escolhas, por exemplo `AL00-AC02-PR04`.

## Lanches

| Modelo | Composição em gramas | Variantes |
|---|---|---|
| LN01 | Vitamina com leite integral 200 e fruta 100, acompanhada de biscoito cream cracker 25 | Banana-prata, goiaba ou morango |
| LN02 | Iogurte natural 170, aveia 30, chia 10, leite condensado 15 e fruta 100 | Manga Palmer, banana-prata ou uva Itália |
| LN03 | Salada de frutas com maçã Fuji 50, banana-prata 50, manga Palmer 50 e uva Itália 50 | Uma |
| LN04 | Laranja-pera com bagaço 150 | Uma |

O leite condensado pode ser reduzido, removido ou aumentado conforme a preparação. Para duas frutas, redistribua explicitamente a quantidade, por exemplo 40 g e 60 g. O valor da laranja vem da fruta inteira comestível.

## Jantares

| Modelo | Composição em gramas | Rendimento aproximado |
|---|---|---|
| JT01 | Pão de hambúrguer 70, carne moída preparada 120, alface 30, tomate 50 | 270 g |
| JT02 | Cuscuz pronto 200, acém moído cozido 150, cebola 20, tomate 30, óleo de soja incorporado 5 | 400 g prontos a partir de 405 g de ingredientes |
| JT03 | Pão francês 60, ovo cozido 100, requeijão 30 | 190 g |

A carne do hambúrguer usa acém moído cozido como aproximação. A maionese T524 está disponível para adição, com exemplo de porção de 15 g. A ficha inicial do hambúrguer contém pão, carne, alface e tomate. Ao pesar o rendimento real do cuscuz, informe a nova massa pronta para calcular a fração servida.

## Bebidas

| Modelo | Composição em gramas | Rendimento |
|---|---|---|
| SU01 | Polpa de acerola 80 e água 160 | 240 g |
| SU02 | Polpa de maracujá 60, água 170 e açúcar cristal 10 | 240 g |
| SU03 | Goiaba com casca 100 e água 140 | 240 g |
| SU04 | Suco de limão-cravo 40, água 190 e açúcar cristal 10 | 240 g |
| CH01 | Infusão de camomila pronta 200 | 200 g |
| CH02 | Infusão de erva-doce a 5% pronta e coada 200 | 200 g |
| CH03 | Infusão de cidreira pronta 200 | 200 g |
| CH04 | Infusão pronta 188 e açúcar cristal 12 | 200 g |
| BE01 | Leite integral 200 e achocolatado genérico 20 | 220 g |

CH03 e CH04 usam uma referência genérica de infusão de ervas. CH04 é uma receita calculada com açúcar incorporado exatamente uma vez. Para adoçar outras bebidas, adicione a massa efetivamente incorporada. A coagem com descarte de polpa requer uma ficha correspondente ao produto final.

## Estrutura do catálogo

`Catalog.kt` guarda ingredientes compartilhados, bases, grupos e alternativas com identificadores estáveis. As combinações se materializam a partir desses modelos. As fichas referenciam os alimentos imutáveis de `Foods.kt`. O motor calcula usando a quantidade declarada e o rendimento final. Os registros de consumo precisam conservar as fichas e as massas do momento de confirmação para preservar a história.
