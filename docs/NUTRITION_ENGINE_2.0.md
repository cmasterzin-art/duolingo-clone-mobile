# Nutrição 2.0

## Auditoria das fichas

Conferi os dados da 1.0 com as distribuições oficiais. A auditoria cruzou os 35 códigos TACO e os oito FDC originais com as respectivas fontes e comparou energia, proteínas, carboidratos, gorduras e fibra. Os 215 campos coincidiam com as planilhas, incluindo zeros publicados, traços e registros não aplicáveis. As duas fichas explicitamente indisponíveis têm tratamento próprio. Ordens e nomes das colunas, preparação e porção de referência constam na [documentação das fontes](FONTES_NUTRICIONAIS.md). [Publicação oficial TACO](https://nepa.unicamp.br/publicacoes/) · [Distribuição USDA SR Legacy](https://fdc.nal.usda.gov/download-datasets/)

A TACO autoriza reprodução com atribuição. A base FoodData Central é disponibilizada sob CC0. A ficha TBCA BRC0906B confirma o preparo de tapioca pronta sem manteiga e sem recheio e veda a reprodução total ou parcial do material. Os números TBCA ficaram fora do APK. [TACO 4ª edição](https://nepa.unicamp.br/wp-content/uploads/sites/27/2023/10/taco_4_edicao_ampliada_e_revisada.pdf) · [Licença FDC](https://fdc.nal.usda.gov/) · [Ficha TBCA BRC0906B](https://www.tbca.net.br/base-dados-en/int_food_composition.php?cod_produto=BRC0906B)

Conservei os 33 modelos de refeições e as nove bebidas originais com os IDs e massas da 1.0. O validador examina cada combinação, as categorias, a integridade das fichas, as proteínas exclusivas do almoço e a única bebida incluída em cada café. Confere o uso de arroz, feijão e batata cozidos, a duplicação de ingredientes e o registro da gordura de fritura junto do empanado. O cálculo distingue valores ausentes de zero e mantém separados os subtotais de carboidratos totais e disponíveis. A confirmação de ausência de sobreposição em preparos novos ainda depende de identificar corretamente o alimento e o preparo.

## Tapioca

**Calcular tapioca pela goma** aparece no editor do café com tapioca. Escolha o rótulo da goma hidratada, pese a goma e informe o peso do disco pronto. O cálculo usa os nutrientes atribuíveis à goma aplicada e a massa final para medir uma porção. Recheio, manteiga e óleo podem ser adicionados como ingredientes separados. A composição padrão do disco sem rótulo ou medidas próprias continua indisponível.

A nova ficha **Goma de tapioca hidratada Guacira** transcreve somente os cinco valores factuais da declaração nutricional pública da embalagem Almofada de 500 g por 100 g de goma antes do preparo. O rótulo e a marca servem de referência. A classificação segue o conceito de carboidratos digestíveis da rotulagem brasileira. A referência pode ser substituída por outro rótulo cadastrado localmente. Confira o lote utilizado, pois a formulação pode variar. [Guacira](https://www.guacira.com.br/produto/goma-de-tapioca-hidratada-almofada) · [RDC 429, art. 3º, VIII e XIV](https://natal.rn.gov.br/sms/covisa/nucleos/alimentos/RDC_429_2020_COMP.pdf)

## Sucos

O catálogo mantém as fichas de fruta inteira, polpa congelada, limão espremido e receitas diluídas ou adoçadas. Foram acrescentadas referências para acerola líquida (FDC 171687), maracujá roxo (FDC 169109), maracujá amarelo (FDC 169110) e concentrado envasado T234. O USDA descreve sucos crus. A malha de filtragem e a perda de fibras da preparação doméstica não são conhecidas. [Arquivo oficial FDC SR Legacy](https://fdc.nal.usda.gov/fdc-datasets/FoodData_Central_sr_legacy_food_csv_2018-04.zip) · [Planilha oficial TACO](https://nepa.unicamp.br/wp-content/uploads/sites/27/2023/10/Taco-4a-Edicao.xlsx)

O assistente **Ajustar suco coado** pede o peso final. Se a filtragem ocorreu antes da diluição, ele substitui o peso da fruta ou polpa pelo peso do suco extraído e conserva a água e o açúcar adicionados depois da coagem. Se a filtragem ocorreu após diluir, ele substitui todos os componentes originais do suco por uma ficha da bebida final. Quando falta referência compatível, use a ficha de bebida coada com valores indisponíveis. O motor deixa o total parcial quando outros ingredientes têm composição e mantém a fibra da fração coada como desconhecida.

## Alimentos e receitas personalizados

O cadastro nativo aceita categoria, marca opcional, preparo, fonte, observações e nutrientes desconhecidos. A referência de rótulo pode usar gramas ou outra unidade com equivalência informada de massa. A interface mostra a prévia em gramas e os carboidratos conforme a metodologia escolhida. Alimentos pessoais podem ser editados, duplicados, pesquisados e favoritados. Duplicar um alimento de referência cria um registro pessoal independente.

O editor de receitas guarda ingredientes, fontes, rendimento pesado e número opcional de porções. Ingredientes podem ser opcionais ou pertencer a um mesmo grupo de alternativas. Cada variante inclui uma única opção de cada grupo. O limite de 128 combinações mantém a preparação instantânea e impede expansão excessiva. A receita salva fica disponível no cardápio semanal ou diário por categoria. A prévia e os totais usam as mesmas funções determinísticas das fichas iniciais. Receitas existentes guardam cópias dos alimentos. Para aplicar uma mudança de rótulo a uma receita, substitua o ingrediente pela ficha atual no editor. Consumos já confirmados preservam os snapshots anteriores.

## Verificação

`testDebugUnitTest` executa `Nutrition11DomainTest`, que inclui auditoria estrutural, rendimento da tapioca, coagem, seleção exclusiva, conversão e rejeição de pesos inválidos. `connectedDebugAndroidTest` inclui `Nutrition11StoreTest`, com rótulo sintético, marca, conversão, favorito, edição, receita e preservação do snapshot de consumo. Consulte o [registro da execução](TESTES_1.1.md) para resultados.
