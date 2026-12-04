# Alimentação no Lingo Mobile 1.3

Na 1.2, as ferramentas ocupavam várias linhas do cardápio. Os macronutrientes apareciam todos antes do checklist, então era preciso rolar para chegar à primeira refeição. A 1.3 deixa a data, a semana e o histórico no topo e reúne as ferramentas de catálogo, receitas, comparação, medidas e preferências em **Mais**.

## Cardápio e porções

- **Resumo do dia** compara a energia planejada com a registrada. A barra e a contagem usam as refeições principais efetivamente registradas no dia. Ações para abrir os macronutrientes e os nutrientes estendidos revelam os detalhes conforme a necessidade.
- **Refeições do dia** reúne os cartões com ícones próprios para café da manhã, almoço, lanche, jantar e bebida. Os estados de planejamento e de consumo têm rótulos. O painel de consumo registra a hora e mantém as ações de corrigir ou desmarcar.
- **Ajustar porções rapidamente** mostra gramas ou a medida selecionada, conversão e fonte quando disponíveis. Os botões de incremento e decremento e a edição direta continuam acessíveis pelo nome do alimento. Na confirmação, rendimento, porção e composição ficam em seções distintas.

## Semana, compras e histórico

- O planejador mostra a quantidade real de refeições planejadas na semana, as vagas em aberto e refeições fixadas. Gerar sugestões, salvar modelos, copiar dias e abrir a lista de compras usam as operações existentes.
- Na lista de compras, o rótulo e a caixa de seleção formam uma única área de toque. A contagem acompanha os itens marcados e os ajustes de quantidade ficam abaixo de cada item.
- No histórico, o seletor de período e a exportação vêm antes dos totais. Cada dia identifica registro parcial, completo ou ausente. O cachorrinho aparece quando o período está sem consumos, junto ao acesso aos cardápios anteriores.

## Implementação

As telas reutilizam a paleta semântica, a tipografia, os cartões, os badges e os controles compartilhados. As marcas de categoria são desenhadas no Compose. As listas mantêm chaves estáveis para datas, categorias, ingredientes e itens de compra. O detalhamento dos nutrientes estendidos calcula as comparações quando aberto. O domínio nutricional, o catálogo, o cálculo de porções e o esquema SQLite continuam os da 1.2.
