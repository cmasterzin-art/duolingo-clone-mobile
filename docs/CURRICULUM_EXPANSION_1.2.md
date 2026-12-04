# Expansão Curricular — Lingo Mobile 1.2

A expansão curricular da versão 1.2 aprofunda os níveis **Pré-A1** e **A1** e introduz **A2** para falantes de português brasileiro, com progressão orientada pelos descritores do [Quadro Europeu Comum de Referência (CEFR)](https://www.coe.int/en/web/common-european-framework-reference-languages), sem emitir certificações ou equivalências formais de proficiência.

## 1. Comparativo Real de Conteúdo (1.1 vs. 1.2)

| Conteúdo | Versão 1.1 | Meta 1.2 | Entregue na 1.2 |
| --- | ---: | ---: | ---: |
| Lições de inglês | 45 | 100+ | **100** (`en-01`..`en-100`) |
| Lições de espanhol | 25 | 50+ | **50** (`es-01`..`es-50`) |
| Exercícios na trilha | 744 | 1.800+ | **1.864** |
| Cartões no vocabulário (`MemoryVocabulary`) | 228 | 700+ | **1.183** (962 curados + legado/imersão) |
| Histórias | 6 | 24 | **24** (14 EN + 10 ES) |
| Diálogos | 6 | 30 | **30** (18 EN + 12 ES) |
| Notas gramaticais | 13 | 45 | **45** (28 EN + 17 ES) |
| Sessões auditivas (`ImmersionCatalog`) | — | 40 | **40** (24 EN + 16 ES) |
| Atividades de prática oral (`ImmersionCatalog`) | — | 60 | **60** (36 EN + 24 ES) |
| Banco extra de imersão (erros/transformação/escrita/pares) | — | — | **128 itens** (`36 + 36 + 28 + 28`) |

## 2. Conteúdo Desenhado para Brasileiros

### Inglês (`English12A1Plus.kt`, `English12A2Core.kt`, `English12A2Daily.kt`)
- **Consolidação A1+ (`en-46`..`en-63`)**: sujeito obrigatório (*it's raining*), ordem adjetivo-substantivo e advérbios de frequência, artigos (`a/an/the/zero`), concordância no *simple present*, perguntas e negações com `do/does/did`, falsos cognatos (`actually`, `pretend`, `parents`, `push`, `library`, `college`, `realize`, `attend`, `lunch`), `do` vs `make`, preposições `in/on/at` (espaço e tempo), posse (`'s` e `mine/yours/hers`), pronomes reflexivos e verbos irregulares no passado.
- **Introdução ao A2 (`en-64`..`en-100`)**: comparativos e superlativos, `going to` vs `will`, modais (`can/could/should/must/have to/might`), primeira condicional, *present perfect* contextualizado (`ever/never/since/for/already/yet`), *phrasal verbs* frequentes, expressões idiomáticas cotidianas e situações de viagem, trabalho, saúde, moradia e atendimento.

### Espanhol (`Spanish12Core.kt`, `Spanish12A2.kt`)
Escrito nativamente para brasileiros — **não traduzido do curso de inglês**:
- **Armadilhas e falsos cognatos (`es-26`..`es-38`)**: *embarazada, exquisito, vaso, copa, oficina, apellido, largo, rato, rojo, polvo*, gênero e heterogenéricos (*el puente, el viaje, la sal, la leche, la nariz*), acentuação diacrítica (*tú/tu, él/el, sí/si, cómo/como, qué/que*), *muy* vs *mucho*, *por* vs *para*, *ser* vs *estar*, pronomes átonos (*lo/la/le/se lo*) e variações América Latina × Espanha (*ustedes/vosotros, carro/coche, computadora/ordenador, boleto/billete, jugo/zumo*).
- **Nível A2 (`es-39`..`es-50`)**: *pretérito indefinido* regular e irregular, contraste *indefinido × imperfecto*, futuro próximo e simples, conectores (*aunque, sin embargo, además*), saúde, trabalho, aeroporto e reclamações cotidianas.

## 3. Fontes, Licenças e Preservação de IDs

- Todo o conteúdo textual das lições, histórias, diálogos e notas gramaticais é **autoral**, armazenado em código Kotlin offline sem importação indiscriminada de sentenças externas.
- Todos os **70 IDs de lição e 744 IDs de exercício** da versão 1.1 (`en-01..45`, `es-01..25`), bem como as 6 histórias, 6 diálogos e 13 notas originais, foram preservados integralmente.
- Validado estruturalmente por [`CurriculumValidation.kt`](../app/src/main/java/br/app/lingo/domain/learning/CurriculumValidation.kt) e por [`Curriculum12Test.kt`](../app/src/test/java/br/app/lingo/validation/Curriculum12Test.kt) (0 inconsistências).

## 4. Achados e Correções da Auditoria Pedagógica

1. **Corrigidos na 1.2**: tradução de `"They aren't ready."` em `grammar-en-be` (removido `"ainda"`), ajuste de `"Está em nome de Costa"` em `story-es-reserva`, correção do impessoal `"En verano anochece mucho más tarde."` (`es-35`, removendo `se`), ajuste de sujeito/pontuação em `"I forgot my pen; can I borrow yours?"` (`en-56`), naturalização de `"Aperte o botão verde"` (`en-51`) e `"comida processada"` (`en-92`), além de alinhamento entre enunciados/respostas em `trans-es-02`, `write-en-10`, `speak-es-10`, `dialogue-es-compras` e `dialogue-es-amigos`.
2. **Observações remanescentes nos pacotes legados da 1.1**: pequenas alternativas coloquiais opcionais em frases da 1.1 (`English11*.kt` e `Spanish11Intro.kt` *piso*) foram documentadas sem alterar os textos-alvo ou identificadores legados.
