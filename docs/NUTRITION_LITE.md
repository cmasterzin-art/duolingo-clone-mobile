# Nutrition Lite · 1.4.1

A versão local 1.4 tinha um único painel de cardápio com nutrientes, gráfico semanal e ferramentas avançadas antes das refeições. A 1.4.1 reaproveita os componentes de navegação e edição do checkout 1.3.1 e os adapta ao tema, aos widgets e ao gráfico da 1.4.

## Rotina

- **Hoje** mostra a data, o progresso das quatro refeições e o cardápio. No menu de cada opção ficam troca, sorteio, repetição, ficha, porções, fixação e favoritos. A bebida avulsa fica fora do contador de refeições principais.
- **Fiz esta refeição** abre uma conferência com a data, a receita e as gramagens. **Confirmar consumo** registra a porção. A opção de ajuste permite substituir ingredientes, mudar quantidades e escolher outra receita. Fechar a conferência ou o editor não grava consumo.
- **Ver registro** abre o consumo salvo, com horário, composição, preparo e fontes. A correção altera o snapshot do consumo mantendo o horário original. Desmarcar requer confirmação.
- **Planejamento** reúne semana, modelos, preferências, despensa e compras. **Biblioteca** reúne busca, favoritos, fichas, receitas, alimentos e ferramentas de comparação e medidas.
- **Histórico** oferece período, exportação CSV, gráficos e consulta dos registros. A comparação Vico usa os dados da semana selecionada. Datas sem medição ficam fora da série correspondente. O gráfico distingue energia planejada e consumida e informa a presença de valores parciais.

## Exibição e persistência

Os cinco totais opcionais começam ocultos. O botão **Personalizar Hoje** permite escolher calorias, proteínas, carboidratos, gorduras e fibras independentemente. O app guarda os nomes das métricas em `learn_pref.nutrition_today_metrics` (chave da tabela), incluída no backup. Somente totais registrados aparecem na tela inicial.

**Ver resumo nutricional** compara plano e consumo, com uma seção recolhida para os dez nutrientes adicionais. São preservadas as indicações de estimativa, traços, itens sem aplicação e dados parciais. O cálculo usa os snapshots registrados e mantém o catálogo e os serviços de planejamento existentes.

A consulta de dias e o carregamento de alimentos, preferências e histórico usam `Dispatchers.IO`. O gráfico reaproveita os registros já carregados no Histórico. Alterações consecutivas no diário agrupam a atualização dos widgets.

## Verificação

`NutritionLiteTest` usa banco sintético para verificar o registro manual em dois toques, os planos originais, as preferências por nutriente, a navegação ao gráfico e a distinção entre dados ausentes e registrados. As suítes nutricionais anteriores cobrem, entre outras operações, porções, histórico, medidas pessoais, snapshots, modelos e CSV. Os resultados da execução ficam no relatório integrado.

## Desfazer consumo na 1.5.3

Após confirmar, corrigir ou desmarcar uma refeição, o aviso **Desfazer** permite restaurar o consumo anterior com o mesmo horário, valores nutricionais e estado de conclusão do dia. A operação não altera o cardápio planejado. Quando há uma mudança posterior nos consumos ou na conclusão do dia, o aplicativo impede que uma ação antiga sobrescreva o registro mais recente.
