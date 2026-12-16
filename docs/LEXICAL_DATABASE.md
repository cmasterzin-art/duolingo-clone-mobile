# Glossário contextual offline · 1.5.3

## Dados e autoria

O glossário reúne traduções em português brasileiro e exemplos próprios para o vocabulário das lições e da Imersão. Os arquivos de conteúdo são [EnglishEntries.kt](../app/src/main/java/br/app/lingo/domain/lexical/EnglishEntries.kt) e [SpanishEntries.kt](../app/src/main/java/br/app/lingo/domain/lexical/SpanishEntries.kt). A atribuição exibida no app é “Lingo · glossário do curso”. O áudio disponível vem do acervo local do Lingo.

A pesquisa de fontes considerou o Wiktionary em inglês, cujos textos originais usam CC BY-SA 4.0 e GFDL, as extrações multilíngues do Kaikki e os dados estruturados de lexemas do Wikidata, disponíveis em CC0. A seleção de acepções dessas fontes exigiria conferir variante brasileira, contexto, procedência de cada exemplo e atribuição. O pacote desta versão usa somente as entradas próprias. [Direitos do Wiktionary](https://en.wiktionary.org/wiki/Wiktionary:Copyrights) · [Catálogo do Kaikki](https://kaikki.org/dictionary/) · [Licenças do Wikidata](https://www.wikidata.org/wiki/Wikidata:Licensing)

## Preparação e consulta

Cada linha de dados especifica o lema, eventuais flexões e a tradução. Uma categoria gramatical vale até o próximo cabeçalho. Exemplos bilíngues podem ser associados a um sentido específico. Há 75 pares de exemplos, 41 em inglês e 34 em espanhol. As formas ficam no código embarcado. Cada idioma cria seu índice apenas no primeiro acesso e o reutiliza durante o processo.

[Lexicon.kt](../app/src/main/java/br/app/lingo/domain/lexical/Lexicon.kt) mantém os deslocamentos UTF-16 do texto original, normaliza a chave em NFC, preserva acentos e trata apóstrofos tipográficos. O primeiro termo indexa as expressões em ordem decrescente de tamanho. Pontuação e lacunas interrompem a busca. A análise considera apenas o texto recebido pelo componente da atividade.

As flexões cadastradas compartilham uma identidade. Por exemplo, *walk*, *walked* e *walks* remetem a `en:walk`. O sentido de margem em *river bank* recebe `en:bank#river`, separado de `en:bank`. O identificador inclui o idioma mesmo quando a palavra tem grafia idêntica nos dois cursos. Termos fora do índice podem ser identificados e consultados com tradução indisponível.

## Cobertura medida

| Curso | Entradas-base | Expressões incluídas | Exemplos bilíngues |
| --- | ---: | ---: | ---: |
| Inglês | 1.842 | 162 | 41 |
| Espanhol | 1.124 | 89 | 34 |
| Total | 2.966 | 251 | 75 |

O teste de cobertura percorre os 1.864 exercícios, considerando o alvo de cada um e todas as frases nos exercícios de associação. Também percorre os textos das 24 histórias e as cenas dos 90 passos dos 30 diálogos. Cada expressão composta reconhecida conta como uma unidade. Há repetições de frases, nomes próprios e contrações.

| Conteúdo | Unidades com tradução e categoria / ocorrências | Expressões | Seleções de sentido com sufixo próprio |
| --- | ---: | ---: | ---: |
| Inglês · exercícios | 11.756 / 11.756 | 312 | 71 |
| Espanhol · exercícios | 5.356 / 5.356 | 143 | 17 |
| Inglês · histórias | 867 / 867 | 31 | 8 |
| Espanhol · histórias | 627 / 627 | 27 | 3 |
| Inglês · cenas de diálogo | 484 / 484 | 13 | 2 |
| Espanhol · cenas de diálogo | 270 / 270 | 12 | 0 |
| Total | 19.360 / 19.360 | 538 | 101 |

Em separado, `Lingo153Test.radioAndWritingLookupCoverage` cobre as falas dos episódios, termos e exemplos da rádio, respostas de referência e vocabulário de apoio da escrita. Foram 1.949 ocorrências em inglês e 877 em espanhol, todas com tradução e categoria. O agrupamento de expressões muda a contagem de unidades entre versões.

A cobertura de 100% mede disponibilidade de tradução e categoria nesse recorte. Respostas alternativas, distratores, fichas pessoais, transcrições avulsas e variantes digitadas ficam fora do denominador. O teste de sentidos examina casos específicos de ambiguidade. A desambiguação é local e pode errar em frases inéditas, trechos incompletos ou expressões distantes. Várias formas flexionadas exibem a tradução do lema, com a grafia original conservada. A qualidade semântica de todas as ocorrências ainda requer revisão humana.

Para reproduzir, execute `.\gradlew.bat testDebugUnitTest --tests br.app.lingo.validation.LexiconTest` e consulte a saída de [LexiconTest.kt](../app/src/test/java/br/app/lingo/validation/LexiconTest.kt). Os testes incluem consulta de sentidos, flexões, separação de idiomas, lacunas, pontuação, apóstrofos, deslocamentos, expressões e vocábulos sem tradução.
