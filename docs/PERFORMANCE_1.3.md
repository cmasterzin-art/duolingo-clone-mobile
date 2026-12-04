# Desempenho na 1.3

A trilha usa `LazyColumn` com chaves estáveis para capítulos, lições e atalhos. Conectores e ícones são desenhados apenas nos itens visíveis. O mascote usa caminhos vetoriais cacheados e animações curtas em ações específicas. A home carrega os resumos em `Dispatchers.IO`. A atualização de progresso e o pressionamento dos botões animam propriedades visuais, com o tamanho dos componentes estável.

## Inicialização em emulador

Três aberturas a frio por versão, com `am start -S -W`, no mesmo perfil Android 15 em modo avião. Os valores são o `TotalTime` reportado pelo Android, em milissegundos, e medem o lançamento da atividade, sem cronometrar a disponibilidade de todo o conteúdo.

| APK | Amostras (ms) | Mediana (ms) |
| --- | --- | ---: |
| 1.2 | 3.334, 4.332, 3.649 | 3.649 |
| 1.3 durante a integração | 2.837, 2.949, 2.763 | 2.837 |

O ensaio foi exploratório. A carga do host e o cache entre instalações não foram controlados. A amostra serve como verificação local de abertura e é insuficiente para afirmar um ganho de desempenho.

Uma amostra de quatro gestos rápidos na trilha 1.3, com `dumpsys gfxinfo`, registrou 125 quadros, dos quais 33 foram classificados como lentos pelo Android (26,4%). Os percentis 50, 90 e 95 foram 36, 57 e 65 ms. O AVD usava renderização SwiftShader. A contribuição do app e a do emulador não foram isoladas, portanto a fluidez em aparelho real permanece pendente.

O APK da 1.2 tinha 29,52 MB. O da 1.3 tem aproximadamente 29,87 MB, um acréscimo de cerca de 1,2%. Os recursos continuam embarcados e as novas ilustrações e animações não exigem dependências.
