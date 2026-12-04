# Fontes nutricionais

O catálogo inicial contém 35 alimentos TACO, 8 alimentos USDA e duas fichas com composição indisponível. As fontes são distribuídas no código Kotlin selecionando somente os campos usados no aplicativo. A consulta às tabelas ocorreu durante o desenvolvimento. Cada alimento conserva fonte, código, edição, unidade, preparo e endereço para conferência.

## TACO

NEPA/UNICAMP. *Tabela Brasileira de Composição de Alimentos*. 4ª edição revisada e ampliada, Campinas, 2011. As páginas ii–iii permitem reprodução parcial e integral mediante atribuição. A página 13 descreve os carboidratos por diferença incluindo fibra. Energia é aquela publicada para o alimento. [Publicação oficial (PDF)](https://nepa.unicamp.br/wp-content/uploads/sites/27/2023/10/taco_4_edicao_ampliada_e_revisada.pdf)

Os registros foram extraídos da primeira folha da planilha oficial, pelo número do alimento em A e descrição em B. Colunas D, F, I, G e J representam energia em kcal, proteína, carboidratos totais, lipídeos e fibra em g por 100 g comestíveis. O código-fonte conserva as casas decimais do XLSX, inclusive valores que o PDF apresenta arredondados. Por exemplo, o arroz T3 tem 128,25848566666664 kcal/100 g na planilha. O formato de exibição resulta em 128 kcal. [Planilha oficial](https://nepa.unicamp.br/publicacoes/tabela-taco-excel/)

SHA-256 da planilha consultada: `a66b8ec528daeabc63bc2b015fc9bd8c6d76b941c2fc0ed93a4311d449302d14`.

| Código | Alimento da ficha | Descrição conferida no XLSX |
|---|---|---|
| T3 | Arroz branco cozido | Arroz, tipo 1, cozido |
| T7 | Aveia em flocos | Aveia, flocos, crua |
| T13 | Biscoito cream cracker | Biscoito, salgado, cream cracker |
| T53 | Pão francês | Pão, trigo, francês |
| T78 | Alface crespa | Alface, crespa, crua |
| T91 | Batata inglesa cozida | Batata, inglesa, cozida |
| T107 | Cebola | Cebola, crua |
| T157 | Tomate com sementes | Tomate, com semente, cru |
| T170 | Polpa de acerola | Acerola, polpa, congelada |
| T182 | Banana-prata | Banana, prata, crua |
| T200 | Goiaba vermelha | Goiaba, vermelha, com casca, crua |
| T214 | Laranja-pera | Laranja, pêra, crua |
| T218 | Suco de limão-cravo | Limão, cravo, suco |
| T222 | Maçã Fuji | Maçã, Fuji, com casca, crua |
| T229 | Manga Palmer | Manga, Palmer, crua |
| T233 | Polpa de maracujá | Maracujá, polpa, congelada |
| T239 | Morango | Morango, cru |
| T256 | Uva Itália | Uva, Itália, crua |
| T260 | Azeite de oliva | Azeite, de oliva, extra virgem |
| T261 | Manteiga com sal | Manteiga, com sal |
| T272 | Óleo de soja | Óleo, de soja |
| T326 | Acém moído cozido | Carne, bovina, acém, moído, cozido |
| T377 | Patinho sem gordura | Carne, bovina, patinho, sem gordura, grelhado |
| T401 | Filé de frango à milanesa | Frango, filé, à milanesa |
| T448 | Iogurte natural | Iogurte, natural |
| T453 | Leite condensado | Leite, condensado |
| T461 | Queijo minas frescal | Queijo, minas, frescal |
| T468 | Requeijão cremoso | Queijo, requeijão, cremoso |
| T475 | Chá de erva-doce | Chá, erva-doce, infusão 5% |
| T488 | Ovo cozido | Ovo, de galinha, inteiro, cozido/10minutos |
| T491 | Achocolatado genérico | Achocolatado, pó |
| T492 | Açúcar cristal | Açúcar, cristal |
| T524 | Maionese tradicional | Maionese, tradicional com ovos |
| T533 | Cuscuz de milho | Cuscuz, de milho, cozido com sal |
| T561 | Feijão carioca | Feijão, carioca, cozido |

## FoodData Central

U.S. Department of Agriculture, Agricultural Research Service. *USDA National Nutrient Database for Standard Reference, Legacy Release*, abril de 2018. A distribuição é CC0. Foram cruzadas as tabelas `food.csv` e `food_nutrient.csv` pelo identificador FDC, com os nutrientes 1008, 1003, 1005, 1004 e 1079. O USDA fornece a energia em kcal e os demais valores em gramas por 100 g. [Dados e documentação](https://fdc.nal.usda.gov/download-datasets/) · [Declaração de licença do conjunto](https://catalog.data.gov/dataset/usda-national-nutrient-database-for-standard-reference-legacy-release)

SHA-256 do arquivo CSV compactado oficial: `b80817294b8850530aaedf2e515c02593b1824f763a0ff356e5c2081643e6fd0`. [Distribuição específica utilizada](https://fdc.nal.usda.gov/fdc-datasets/FoodData_Central_sr_legacy_food_csv_2018-04.zip)

| Ficha | Descrição do USDA | Aplicação |
|---|---|---|
| [FDC 170554](https://fdc.nal.usda.gov/food-details/170554/nutrients) | Seeds, chia seeds, dried | Sementes de chia. Referência dos EUA para semente seca. |
| [FDC 172217](https://fdc.nal.usda.gov/food-details/172217/nutrients) | Milk, whole, 3.25% milkfat, without added vitamin A and vitamin D | Leite integral. Aproximação do leite UHT brasileiro por leite integral fluido dos EUA, sem vitaminas adicionadas. |
| [FDC 171477](https://fdc.nal.usda.gov/food-details/171477/nutrients) | Chicken, broilers or fryers, breast, meat only, cooked, roasted | Peito de frango assado. Referência dos EUA para peito assado. Peso pronto. |
| [FDC 172796](https://fdc.nal.usda.gov/food-details/172796/nutrients) | Rolls, hamburger or hotdog, plain | Pão de hambúrguer. Pão simples dos EUA para hambúrguer ou cachorro-quente, usado como equivalente. |
| [FDC 173647](https://fdc.nal.usda.gov/food-details/173647/nutrients) | Beverages, water, tap, drinking | Água potável. Referência para água potável da rede. |
| [FDC 175177](https://fdc.nal.usda.gov/food-details/175177/nutrients) | Fish, tilapia, cooked, dry heat | Tilápia grelhada. O dado de peixe ao calor seco dos EUA aproxima o filé grelhado sem óleo. |
| [FDC 173232](https://fdc.nal.usda.gov/food-details/173232/nutrients) | Beverages, tea, herb, other than chamomile, brewed | Infusão de cidreira. A composição usa infusão genérica de ervas sem camomila. A espécie e o preparo modificam o resultado. |
| [FDC 174156](https://fdc.nal.usda.gov/food-details/174156/nutrients) | Beverages, tea, herb, brewed, chamomile | Infusão de camomila. Referência dos EUA para camomila em infusão. |

## Candidatos TBCA

Universidade de São Paulo, FoRC. *Tabela Brasileira de Composição de Alimentos*, versão 7.3, São Paulo, 2025. A página de citação estimula divulgação sem fins comerciais e também informa que a reprodução total ou parcial do material é vedada. Usamos as fichas apenas para conferir a identidade do preparo. Os números distribuídos vêm diretamente das fontes abertas acima. [Condições e citação da TBCA](https://www.tbca.net.br/)

| Candidato | Preparo conferido | Tratamento na distribuição |
|---|---|---|
| BRC0044G | Leite de vaca integral UHT | U172217, aproximação por leite integral fluido dos EUA. T458 contém asteriscos para os macronutrientes na planilha TACO. |
| BRC0906B | Tapioca pronta sem manteiga e sem recheio | Ficha TAPIOCA com cinco valores ausentes. A TACO 551 acrescenta manteiga. Polvilho seco por si só também não representa o peso pronto. |
| BRC0486E | Tilápia sem pele, grelhada sem óleo e sal | U175177, peixe preparado por calor seco. |
| BRC0113F | Peito de frango sem pele assado, sem óleo e sal | U171477, carne de peito assada. |
| BRC0632F | Patinho grelhado/assado sem gordura e óleo, com sal | T377, patinho grelhado. Diferenças de preparo e corte indicadas no prato. |
| BRC0402A | Semente de chia seca, dado importado | U170554, semente seca. |
| BRC0158A | Pão de trigo refinado para hambúrguer | U172796, pão simples. |
| BRC0057H | Infusão de camomila sem açúcar | U174156, infusão de camomila. |
| BRC0015H | Média de várias infusões de ervas sem açúcar | U173232, infusão genérica usada para cidreira. |
| BRC0052H | Infusão de folha de cidreira com açúcar | Receita própria CH04. O açúcar total de adição é 12 g em 200 g prontos, modelado uma única vez como ingrediente editável. |

Para localizar um candidato, pesquise o código no índice oficial. As duas formas de carboidrato e as quantidades por medida caseira figuram em colunas distintas na TBCA. [Busca de alimentos da TBCA](https://www.tbca.net.br/base-dados/composicao_alimentos.php)

## Estados e limitações

* `0` é um zero publicado. `Tr` indica quantidade não quantificada em traços. `NA` indica não aplicável, `?` representa ausência e `~` identifica número estimado. Um subtotal com uma linha ausente mostra a parcela conhecida e o aviso “parcial”. Quando todos os valores do nutriente estão ausentes, a tela mostra “indisponível”.
* As fichas de produto importado, equivalentes genéricos, corte assumido e preparo diferente incluem a explicação na ficha do alimento ou da refeição. Dados por 100 g são aplicados ao peso comestível correspondente. O rendimento pronto determina a fração consumida de uma receita.
* Carboidrato total e disponível têm subtotais separados. Um rótulo com metodologia disponível ou desconhecida deixa parcial o subtotal de carboidratos totais. Mililitros e medidas caseiras exigem equivalência específica.
* Uma preparação coada aceita a ficha COADO e o peso final. Perdas por descarte de polpa variam conforme o preparo. A ficha pode ser substituída por uma referência apropriada ou rótulo local.
