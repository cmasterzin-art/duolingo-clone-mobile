# Design System 3.0

A 1.3 usa Kotlin e Compose Material 3. O tema combina base marfim e tipografia sem serifa, ameixa para estudo, âmbar para a ação principal sobre fundos escuros e verde para alimentação e acertos.

| Uso | Claro | Escuro |
| --- | --- | --- |
| Fundo | `#FAF7F3` | `#1D1722` |
| Texto principal | `#251C2A` | `#F2E9F4` |
| Primário | `#6C3988` | `#DFB6F1` |
| Fundo de destaque | `#4A295E` | `#362146` |
| Ação sobre destaque | `#FFD28C` | `#FFD28C` |
| Alimentação e sucesso | `#D2EFE2` | `#1C4839` |

As escalas usam espaçamentos de 4 a 24 dp, raios de 14, 16 e 26 dp, ícone de referência de 24 dp e alvos de ação de 48 dp. Títulos vão de 23 a 36 sp e corpos de 12 a 16 sp, com hierarquia por tamanho e peso. Controles em linha acomodam texto com quebra e botões auxiliares podem passar para outra linha.

- `LingoAction` usa uma base de 4 dp e deslocamento de 95 ms no pressionamento. A área de toque fica estável durante a animação.
- `LingoProgress` usa trilho arredondado e atualização de 280 ms. O indicador mantém semântica de progresso.
- Cartões, badges, métricas, banners e steppers reutilizam o design system compartilhado. Um estado combina cor com texto ou ícone.
- A navegação usa quatro formas próprias, rótulos de texto, grupo selecionável e indicação de aba ativa.
- Campos usam rótulos e estados via Material 3. O checklist visual usa o estado registrado no diário por refeição.
- O mascote acompanha textos existentes e não duplica anúncios de acessibilidade. A duração das animações Compose acompanha a escala do Android.
