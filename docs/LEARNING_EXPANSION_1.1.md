# Expansão dos cursos 1.1

| Curso | Lições 1.0 | Lições novas | Lições 1.1 | Exercícios de trilha |
| --- | ---: | ---: | ---: | ---: |
| Inglês | 9 | 36 | 45 | 486 |
| Espanhol | 7 | 18 | 25 | 258 |
| Total | 16 | 54 | 70 | 744 |

O currículo acrescenta 540 frases-alvo distintas, dez por lição nova. Cada lição usa tradução por alternativas e digitação, lacunas, montagem, compreensão e ditado. Dois quadros de associação praticam subconjuntos diferentes das frases da lição e consolidam o vocabulário. São 648 atividades novas, incluindo 108 quadros de associação e 54 ditados. As 96 atividades anteriores conservam IDs, gabaritos e ordem dentro de cada lição. A contagem de 744 se refere à trilha. Há também seis histórias com 12 perguntas de compreensão, seis diálogos com 18 etapas, 13 notas gramaticais e 162 expressões para a biblioteca de vocabulário.

## Progressão

- **Inglês Pré-A1.** Apresentações e preferências de tratamento, pronomes, família, descrição pessoal, profissões, números, contatos, datas e rotina.
- **Inglês A1.** Casa e convivência, refeições e compras, cidade e transportes, hospedagem, pedidos de ajuda, recados e convites. As últimas lições integram perguntas, formas negativas, ações em andamento, passado introdutório e planos.
- **Espanhol Pré-A1.** Apresentações, pronomes, família, características, profissão, números, horários e rotina.
- **Espanhol A1.** Casa, compras, alimentação, roupas, cidade, transporte, hospedagem, perguntas, convites e imprevistos.

A trilha usa objetivos comunicativos inspirados na recepção e interação cotidiana de Pré-A1 e A1. A seleção de situações foi feita para estudo inicial de brasileiros. O curso é introdutório e não constitui certificação. [Conselho da Europa, CEFR Companion Volume, 2020](https://rm.coe.int/cefr-companion-volume/16809ea0d4)

## Fontes, direitos e seleção

As lições, explicações, histórias e diálogos novos são autorais e embarcados como texto no domínio Kotlin. A referência europeia orienta temas e progressão. O texto publicado e as tabelas do Conselho da Europa não são redistribuídos no aplicativo.

A análise-piloto do Tatoeba selecionou pares pertinentes para localização e tarefas cotidianas. O exemplo de localização vincula [inglês #2168](https://tatoeba.org/en/sentences/show/2168), [espanhol #2998](https://tatoeba.org/en/sentences/show/2998) e [português #375197](https://tatoeba.org/en/sentences/show/375197). O português credita brauliobezerra e declara CC BY 2.0 FR. Os logs do inglês têm autoria original desconhecida e fusões posteriores. A decisão foi usar exemplos autorais, com autoria e adequação controladas. Uma futura importação deve verificar ligação direta, autoria identificável, licença de cada sentença, variedade de português, adequação ao objetivo da lição e validação de tradução e alternativas. O áudio tem licença por contribuição e deve ser verificado à parte. Nenhuma frase ou gravação Tatoeba consta do pacote atual. [Downloads Tatoeba](https://tatoeba.org/pt-br/downloads) · [Termos de uso Tatoeba](https://tatoeba.org/en/terms_of_use)

## Verificação

Cada pacote tem blocos com cabeçalho, objetivo, explicação e dez frases. O leitor normaliza espaços e exige a estrutura esperada. O validador verifica IDs, referências, metadados, tradução, gabarito, lacunas, recomposição, alternativas duplicadas e ambiguidades detectáveis pelas respostas aceitas. Ele também verifica repetições de frases-alvo na expansão, marcadores de idioma incompatível e referências das notas gramaticais. Os testes incluem uma alternativa conflitante intencional e verificam que vocabulário e exemplos formam pares correspondentes. O validador não substitui revisão de naturalidade, precisão regional ou ambiguidades semânticas implícitas.

A conferência manual inicial cobriu objetivos e frases das duas trilhas, preservação de acentos, diferenças de interlocutor, consistência das referências, detalhes de contexto e adequação de alternativas. Compilei o domínio localmente com Kotlin 2.0.21 e executei as duas classes JUnit referentes à expansão e à correção anterior. Os nove testes locais passaram. Os resultados do APK, da revisão independente e da reprodução sonora constam do relatório consolidado.

Uma segunda revisão amostrou 270 frases das lições en-19–27, en-37–45 e es-17–25. Corrigimos a explicação de a/an, a distinção entre “fits” e aparência, a tradução de frequência e a formulação do nome da reserva. Também foram aceitas variantes correntes de “guitar” e do convite para comer.
