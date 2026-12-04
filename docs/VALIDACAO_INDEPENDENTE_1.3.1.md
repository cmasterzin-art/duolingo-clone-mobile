# Validação visual independente 1.3.1

A revisão comparou capturas reais da 1.3 e da 1.3.1 no AVD Android 15 dedicado, com 360 dp de largura. As imagens ficam na cópia local em `docs/evidencias/1.3.1/antes/` e `docs/evidencias/1.3.1/depois/`. A revisão visual avalia hierarquia, leitura, alvo aparente e descoberta. O relatório de testes registra navegação, armazenamento, desempenho e condições de execução.

## Idiomas

| Antes | Depois | Avaliação |
| --- | --- | --- |
| A unidade ocupa grande parte da tela e os títulos e objetivos ficam em cartões ao lado de todos os nós. | Três nós já aparecem na primeira tela do percurso observado, com deslocamento lateral, conectores e ícones distintos. | A leitura segue o percurso central. A ação de retomada na faixa âmbar tem precedência sobre os nós disponíveis. |
| O mascote aparece no painel grande da unidade. | O mascote aponta junto ao nó ativo e a unidade tem um ícone de conversa. | O cachorrinho ajuda a fazer a ligação com a atividade atual. O lenço, a pelagem e as orelhas preservam o reconhecimento. |
| Os atalhos para prática e revisão concorrem com o destaque da lição. | Os atalhos ficam em texto no cabeçalho e a retomada fica perto do percurso. | A redução do peso dos atalhos libera altura para o percurso. |

Na primeira captura da 1.3.1, o balão de retomada está centralizado, enquanto o nó âmbar fica à esquerda. A correspondência ainda pode ser inferida pela cor, mas um apontador ou alinhamento ao nó explicaria a relação com menos esforço. Os ícones de casa e pino têm rótulos semânticos para **Início da trilha** e **Atividade atual**. Para quem vê apenas o desenho, eles podem sugerir a aba Início e localização geográfica.

## Alimentação

| Antes | Depois | Avaliação |
| --- | --- | --- |
| O resumo expandido concorre com a refeição. O primeiro botão de registro exige rolagem. | **Fiz esta refeição** já fica visível na primeira tela. O café registrado tem ação própria e o almoço a seguir recebe uma única ação verde preenchida. | A intenção de registrar ficou clara. O resumo conserva contagem e energia registrada em um bloco menor. |
| O cartão exibe ingredientes, gramagens e macros. | As primeiras linhas apresentam categoria, estado e nome. A consulta nutricional tem um link separado. | O cardápio fica mais rápido de percorrer. As ações secundárias usam o menu de cada refeição. |

Na primeira captura da 1.3.1, **Biblioteca** cai sozinha na segunda linha do seletor. A quebra custa altura antes do cardápio, corta a ação do lanche e deixa o jantar fora da tela. O apontamento para refinamento foi compactar o seletor na escala padrão, preservando a área de toque e a quebra natural em fonte grande.

## Tipografia

O desenho arredondado de Nunito fica evidente no título da home, nos cabeçalhos e nas ações. O corpo dos textos continua legível na captura clara. O mascote recebe detalhes no rosto sem perder a silhueta da versão anterior.

## Resumo nutricional

Na tela própria aparecem energia, proteína, carboidratos, gorduras e fibras, com os pares de valores na mesma linha visual. O texto acima da tabela informa a cobertura do dia. Os dez nutrientes estendidos ficam recolhidos. Os rótulos **Planejado** e **Consumido** ainda se repetem em cada nutriente. Isso mantém o sentido de cada par ao percorrer a tela, com algum custo de altura.

O contraste calculado a partir das cores opacas do tema foi de 6,73:1 no claro e 7,68:1 no escuro para a ação verde de registro, e 9,63:1 para o ícone do nó âmbar nos dois temas. Esses valores correspondem aos pares de cores indicados, sem medir todos os componentes da interface.

## Destinos e ações secundárias

**Trocar refeição** aparece no início do menu contextual do almoço. A tela seguinte mostra opções da mesma categoria, com nome e filtro de favoritos. **Ver ficha da refeição** e **Ajustar porções** continuam no contexto de quem está decidindo o cardápio. O menu observado tem oito opções, sem misturar os totais nutricionais na lista de comandos.

Em **Biblioteca**, o painel Alimentos e receitas precede a busca e os filtros. Na primeira captura, os resultados ficam abaixo da dobra. Reduzir o painel ou pôr a pesquisa antes dele tornaria o catálogo mais fácil de descobrir. Em **Histórico**, os seletores de período e a exportação CSV continuam visíveis. Ambos recebem o ganho de altura de um seletor principal mais compacto.

## Registro e edição

Na 1.3, tocar em **Fiz esta refeição** abre o editor integral, e o comando de salvar fica abaixo dos ingredientes. Na 1.3.1, o almoço observado foi salvo com **Fiz esta refeição** e **Confirmar consumo**, sem rolar o diálogo. A tela Hoje passou de um para dois registros, com confirmação visível. **Ajustar quantidades** abre um editor separado. Na captura do arroz, os botões de incremento e decremento e o valor atual aparecem antes do seletor de unidade. Ao consultar um registro, aparecem o horário, as porções salvas e um acesso à fonte de cada ingrediente.

Na primeira comparação do resumo, **135,3 g de proteína** e **277,8 g de carboidratos** planejados perderam o antigo indicador **Itens n/a**. A revisão identificou a omissão dos indicadores de traços e de itens não aplicáveis junto de valores conhecidos. O diálogo de conferência conserva a informação, mas a abreviatura fica entre o número e a unidade em alguns totais, o que dificulta a leitura.

## Exercícios e conclusão

A tela de exercício passa a reunir a volta, o nome da lição e a posição em uma linha acima da barra de progresso. A instrução ganha peso e o comando **Conferir** fica visível abaixo das quatro opções no caso revisado. Acerto e erro conservam estados distinguíveis por rótulos, texto e cor. **Continuar** fica inteiramente visível nos dois exemplos. O mascote permanece no enunciado e no retorno da resposta, repetição que já existia na 1.3. A tela de conclusão mantém resultado, progresso e próxima lição, com uma pose de comemoração legível em tamanho grande.

## Revisão das correções

- Em **Hoje**, os quatro destinos passaram a caber em uma única linha nos 360 dp da captura. As quatro categorias estão visíveis, com o conteúdo do jantar continuando abaixo da dobra. O botão verde continua reservado à refeição seguinte. A aba selecionada é marcada por fundo âmbar e diferença de tom.
- Em **Idiomas**, a nova captura mostra o balão alinhado sob o nó recomendado, com um apontador. A relação entre o botão de iniciar e o círculo ficou clara. Os ícones de casa e pino ganharam dicas de texto sob pressão prolongada, verificadas no código.
- No **Resumo nutricional**, a nova captura mostra **itens n/a** após a unidade dos valores conhecidos de proteína, carboidratos e fibras. **+ traços** fica explícito nas gorduras. Os cinco nutrientes básicos e a entrada para os dez estendidos continuam visíveis.
- Em **Início** com tema escuro, o título de estudo, o botão âmbar e o contorno do cachorrinho mantêm leitura clara. A revisão do tema escuro pela captura se restringiu a essa tela.

Os dois problemas centrais foram resolvidos nas telas observadas. Idiomas passou a apresentar uma sequência espacial, e Alimentação permite registrar sem atravessar o editor. A densidade dos filtros da Biblioteca e a repetição de rótulos na tabela de nutrientes continuam como refinamentos secundários. Esta revisão usa capturas e inspeção de código, sem teste com participantes nem avaliação em aparelho físico.

### Verificação final da integração

Depois da auditoria independente, a Biblioteca foi recapturada já carregada. A busca, o seletor de categoria e os favoritos estão acima dos resultados. Ações secundárias aparecem sob **Ferramentas**. A checagem em 320 dp e fonte a 150% confirmou que os quatro rótulos das abas de Alimentação e a navegação principal ficam inteiros. As capturas atualizadas estão no diretório local `docs/evidencias/1.3.1/depois/`.
