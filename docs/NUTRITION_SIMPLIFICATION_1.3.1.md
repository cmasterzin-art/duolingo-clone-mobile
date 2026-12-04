# Alimentação no Lingo Mobile 1.3.1

Na captura da 1.3 em 360 dp, o resumo ocupa a maior parte da tela inicial de Alimentação. A primeira refeição começa no fim da tela e sua ação principal exige rolar. Os ingredientes, as porções e as ações de ajustes dividem espaço com a tarefa de registrar a refeição. [Cardápio da 1.3](evidencias/1.3.1/antes/09-alimentacao.png)

## Hoje

- A data abre o calendário. O resumo mostra quantas refeições principais têm registro e a energia efetivamente conhecida. Os valores vêm das porções consumidas e dos dados nutricionais do snapshot. Registros incompletos continuam identificados pela contagem.
- Cada cartão mostra ícone, categoria e nome. A primeira refeição principal planejada sem registro recebe o maior destaque visual. Refeições registradas exibem o nome do consumo e abrem seu registro. O menu concentra as ações da refeição, como trocar, sortear, editar porções, repetir, fixar ou favoritar.
- **Fiz esta refeição → Confirmar consumo** salva o cardápio e as porções conferidas em dois toques. Fechar a confirmação mantém o dia igual. **Ajustar quantidades** abre o editor sem registrar. **Ver registro** abre as porções efetivas e suas fontes. **Corrigir consumo** mantém a data e a hora do registro existente.

## Detalhes e destinos

- **Ver resumo nutricional** compara planejado e consumido para energia, proteína, carboidratos, gorduras e fibras. A seção avançada agrupa os dez nutrientes estendidos. Sem registro, indisponível, estimado e parcial recebem tratamentos textuais distintos.
- **Ajustar porções** abre o editor do planejamento. Os controles de incremento, decremento e valor numérico ficam na linha de cada ingrediente. Medidas oficiais, calibrações pessoais, equivalência manual, substituição e fonte abrem somente sob demanda. Salvar aplica as alterações e voltar cancela o rascunho. Refeições fixadas precisam ser desafixadas para editar o planejamento.
- **Planejamento** abre a semana, os modelos, as vagas e a lista de compras. **Despensa e preferências** abre a disponibilidade de ingredientes e os critérios de sorteio.
- **Histórico** mantém os filtros por período, o resumo, o CSV e os registros por dia. Tocar em uma refeição registrada abre a ficha do consumo anterior.
- **Biblioteca** reúne a busca por refeição ou ingrediente, o seletor de categoria e os favoritos. **Ferramentas** abre os atalhos para alimentos individuais, receitas, comparação e medidas. A ficha de um item é aberta por toque. As referências nutricionais pessoais continuam acessíveis no Perfil.

## Implementação

A navegação, os cartões, a confirmação, o resumo, a biblioteca e os controles de porção foram separados em componentes de interface. As leituras principais de dias, histórico, semana, compras, catálogo e medidas usam corrotinas no despachante de I/O. Leituras de ferramentas avançadas ocorrem quando o usuário entra nesses fluxos. O SQLite, os snapshots, as receitas e o cálculo nutricional continuam com os contratos da 1.3.
