# Validação independente 1.1

## Banco e atualização

A fixture da suíte `Migration11Test` reconstrói o DDL da versão 1.0 diretamente no SQLite, com `user_version=1`. Ela contém estudos nos dois idiomas, um erro pendente, uma sessão em andamento, uma refeição adaptada, um registro de consumo, um rótulo local, metas opcionais e tema no armazenamento antigo. O teste abre o banco pelo `LingoDb` distribuído e compara sessão, progresso, referências nutricionais e os snapshots JSON originais. Encerra o banco, reabre e confirma a persistência. A fixture usa apenas dados sintéticos.

A validação do pacote instalado também confere o ID `br.app.lingo.mobile`, a versão e o nível mínimo do Android, a ausência da permissão INTERNET e a desativação do backup automático. O teste Android da migração complementa o teste de atualização real entre os dois APKs assinados. [SQLiteOpenHelper](https://developer.android.com/reference/android/database/sqlite/SQLiteOpenHelper) · [Backup automático do Android](https://developer.android.com/identity/data/autobackup)

## Arquivo de backup

A suíte `Backup11Test` exporta um banco migrado, incluindo dados novos de FSRS, receita personalizada e planejamento fixado. Ela valida, restaura, reabre e compara todas as tabelas da exportação e os estados reconstruídos pelo aplicativo. Os casos adversos cobrem corrupção de UTF-8, arquivo truncado, conteúdo extra, checksum incorreto, versão futura, chaves duplicadas, consumo órfão, snapshots inválidos, referências cruzadas entre idiomas, sessão sem lição, posição maior que um inteiro, receita inválida e unidade sem conversão. Um gatilho sintético interrompe a restauração no primeiro `INSERT` de lição concluída para conferir a reversão das gravações e remoções anteriores.

Na primeira revisão estática do restaurador, uma sessão com modo de lição sem identificador atravessava a validação e poderia falhar ao ser concluída. Números inteiros muito grandes podiam truncar durante a verificação da posição. Os casos foram incluídos na suíte. O seletor manual deve pedir arquivos locais pela flag `EXTRA_LOCAL_ONLY`, já que o Storage Access Framework também admite provedores de nuvem. [Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files) · [Referência da flag](https://developer.android.com/reference/android/content/Intent#EXTRA_LOCAL_ONLY)

## Conferência nutricional

Leitura independente de células do XLSX pela camada XML e cruzamento de identificadores no CSV da USDA confirmaram os 43 vetores da 1.0 declarados como provenientes dessas duas fontes. A comparação usou 35 registros TACO e 8 USDA, preservou os marcadores de traços e de dados ausentes e comparou a precisão publicada. Cada vetor contém energia, proteínas, carboidratos, gorduras e fibras. [Planilha TACO](https://nepa.unicamp.br/publicacoes/tabela-taco-excel/) · [USDA FoodData Central SR Legacy](https://fdc.nal.usda.gov/download-datasets/)

No CF01, a multiplicação dos valores originais por massa com Decimal deu 500,809407034782632 kcal para o prato sem bebida. Uma porção de 80 g da polpa T170 adicionada uma única vez produziu 518,3588470347826136 kcal no cálculo de energia do café com água. A energia arredondada exibida no PDF pode gerar 501,1 kcal para a base sem bebida. T260 e T272 explicitam 884 kcal e 100 g de gorduras por 100 g, com campos não aplicáveis preservados. [TACO 4ª edição](https://nepa.unicamp.br/wp-content/uploads/sites/27/2023/10/taco_4_edicao_ampliada_e_revisada.pdf)

A ficha BRC0906B descreve tapioca pronta sem manteiga ou recheio. O rótulo Guacira se refere à goma hidratada antes de frigideira e apresenta instrução de preparo independente da tabela nutricional. As duas referências correspondem a estados distintos e uma eventual composição por grama de tapioca preparada depende do rendimento medido. O registro TBCA declara restrição de reprodução. [Ficha TBCA](https://www.tbca.net.br/base-dados-en/int_food_composition.php?cod_produto=BRC0906B) · [Rótulo Guacira](https://www.guacira.com.br/produto/goma-de-tapioca-hidratada-almofada)

## Conferência pedagógica

Na primeira revisão do gerador de vocabulário, a combinação do fragmento de lacuna com a tradução da frase inteira criava pares de flashcard semanticamente desiguais. O problema foi encaminhado aos responsáveis pelo currículo e pelo motor de memória. A revisão contextual é distinta da verificação automatizada de IDs e gabaritos.


A revisão linguística amostral examinou 270 pares de tradução nas lições en-19 a en-27, en-37 a en-45 e es-17 a es-25. Os pontos enviados para ajuste incluíram o uso de `a/an` no singular, a distinção entre caimento de roupa e aparência, a frequência expressa por `often` e a formulação em português de uma reserva em nome de alguém.
