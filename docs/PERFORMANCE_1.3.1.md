# Desempenho 1.3.1

O ensaio compara os dois APKs debug no mesmo AVD Android 15 de 360 dp, 440 dpi e resolução de 990 × 2080. As rodadas usam modo avião, o mesmo SQLite sintético e duas configurações do renderizador. Cada amostra de abertura reinicia a atividade com `am start -S -W`. Na trilha, após abrir Idiomas, o roteiro zera `dumpsys gfxinfo` e percorre a tela com quatro gestos verticais de 1.060 px e 230 ms, separados por aproximadamente 420 ms. O gesto começa em x=490 e vai de y=1.540 a y=480.

## SwiftShader

| Métrica | 1.3 | 1.3.1 |
| --- | ---: | ---: |
| Abertura a frio, `TotalTime` em ms | 1.875, 1.865, 1.955 | 1.770, 1.914, 1.901 |
| Mediana de abertura | 1.875 ms | 1.901 ms |
| Quadros lentos na rolagem | 34 de 130 (26,15%) | 52 de 124 (41,94%) |
| Latência de quadros, p50 · p90 · p95 | 36 · 57 · 65 ms | 46 · 65 · 77 ms |

A trilha apresentou mais quadros lentos na renderização por software. Cache dos conectores e dos arcos, desenho conjunto da base e do relevo dos nós, remoção da sombra física do cabeçalho e mascote estático durante a rolagem reduziram o trabalho de desenho. Uma nova medição com as alterações ainda registrou a regressão acima.

## GPU do host

O renderizador OpenGL ES do AVD confirmou uso da NVIDIA GeForce RTX 5070. A segunda rodada inverteu a ordem das versões para reduzir o efeito da ordem de instalação e medição.

| Rodada e métrica | 1.3 | 1.3.1 |
| --- | ---: | ---: |
| Primeira · abertura a frio, `TotalTime` em ms | 2.361, 1.706, 1.710 | 1.657, 1.461, 1.516 |
| Primeira · mediana de abertura | 1.710 ms | 1.516 ms |
| Primeira · quadros lentos | 7 de 172 (4,07%) | 2 de 175 (1,14%) |
| Primeira · latência p50 · p90 · p95 | 22 · 32 · 34 ms | 18 · 25 · 27 ms |
| Segunda · abertura a frio, `TotalTime` em ms | 1.930, 1.977, 1.612 | 1.547, 1.671, 1.682 |
| Segunda · mediana de abertura | 1.930 ms | 1.671 ms |
| Segunda · quadros lentos | 5 de 174 (2,87%) | 3 de 175 (1,71%) |
| Segunda · latência p50 · p90 · p95 | 17 · 24 · 27 ms | 15 · 18 · 18 ms |

A regressão do SwiftShader não apareceu nos dois ensaios acelerados. O critério de fluidez da entrega foi avaliado no AVD com GPU, com a ressalva documentada para o renderizador de software. As amostras são curtas e não incluem aparelho físico. `TotalTime` mede a abertura da atividade, e a rolagem mede a tela Idiomas.
