# Planejamento alimentar 1.1

Abra **Alimentação → Semana** para consultar sete dias, de segunda a domingo. Use **Gerar sugestões nas vagas** para preencher as categorias em aberto, ou toque em **Abrir este dia** para planejar uma refeição, trocar por um favorito, sortear novamente, editar ingredientes ou adicionar bebida avulsa. O comando **Copiar para outra data** pede confirmação e preserva as refeições fixadas e todos os registros de consumo. Use **Fixar refeição** no menu **Opções** do cardápio para proteger a escolha até desafixá-la.

## Preferências e sorteio

A lista de opções reúne fichas do catálogo e variantes válidas das receitas pessoais. Preferências são opcionais e afetam o sorteio. A escolha manual continua disponível.

1. O sorteio exclui receitas marcadas como excluídas e receitas com ingrediente positivo marcado como indisponível.
2. Se solicitado, evita as opções dos sete dias anteriores, quando houver outra opção elegível.
3. A preferência por variedade prioriza as famílias de receitas menos usadas no período. No almoço, a família corresponde ao acompanhamento proteico.
4. Favoritos e ingredientes marcados como disponíveis recebem mais peso. Ingredientes sem preferência permanecem elegíveis.
5. Quando nenhuma opção é elegível, a vaga permanece aberta. O usuário pode alterar preferências, sortear individualmente ou escolher uma opção à mão.

A geração semanal completa somente vagas. A leitura da semana, da lista e do histórico não cria sugestões. O acesso ao cardápio diário guarda sua primeira seleção, inclusive quando os filtros impedem preencher uma categoria. Nenhuma preferência usa metas ou classifica alimentos como recomendados para uma dieta.

## Lista de compras

A lista da semana usa somente ingredientes planejados. A consolidação exige o mesmo alimento e a mesma preparação. São somados gramas comestíveis de ingredientes equivalentes. Um item cozido é identificado pelo preparo da ficha, sem estimativa automática de peso cru. É possível marcar itens, informar outra quantidade, retornar à quantidade calculada e adicionar itens manuais com unidade própria. A lista mantém estado separado por semana.

## Histórico nutricional

Alterne entre dia, semana e mês. O resumo distingue planejamento, consumo registrado e média dos dias com valor numérico em cada nutriente. Dias sem registros não entram nas médias. Valores parciais e lacunas permanecem identificados. Cada dia mostra refeição e horário, com acesso ao cardápio correspondente.

Use **Todos os consumos do dia foram registrados** no cardápio para declarar o dia completo. Alterar ou remover um consumo reabre o registro parcial para permitir nova confirmação. As barras mostram a energia registrada em relação ao maior valor visível do período e não representam metas.

## Testes

`PlannerRulesTest` verifica elegibilidade, ordenação por preferências, repetição, datas e consolidação por preparo. `PlannerAcceptanceTest` usa um banco isolado e um relógio fixo para verificar geração semanal, filtros sem opções, fixações, cópia, consumo, completude e persistência da lista. Consulte `TESTES_1.1.md` para os resultados de execução.
