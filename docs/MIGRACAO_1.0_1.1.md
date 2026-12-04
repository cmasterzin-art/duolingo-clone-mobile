# Migração 1.0 → 1.1 e backup local

A atualização aumenta o versionCode de 1 para 2, preserva `br.app.lingo.mobile`, o arquivo `lingo-local.db`, a API mínima 26 e a chave debug. O SQLiteOpenHelper adiciona as tabelas de memória, alimentos personalizados, receitas, planejamento e preferências na transação de upgrade. Os nove esquemas persistentes da 1.0 continuam legíveis. A preferência de tema do arquivo `interface` é copiada para o banco na primeira abertura, incluindo sua escolha de tema escuro ou claro.

As lições e exercícios originais preservam seus IDs. O erro e a tentativa legados permanecem consultáveis. O FSRS parte do estado novo até que haja uma avaliação compatível. O histórico de refeições conserva as cópias de ingredientes e totais registradas na versão 1.0.

## Exportação e restauração

O Perfil usa o seletor Android com a opção local, por decisão do usuário. Um arquivo `.lingo` exporta todas as tabelas do esquema 2 em UTF-8. O envelope inclui identificador de formato, versão, versão do banco e SHA-256 do payload para detectar corrupção. O arquivo contém dados pessoais legíveis. Seu checksum verifica integridade acidental e não autentica quem produziu o arquivo.

O importador limita tamanho, número de linhas e profundidade. Verifica formato, tabelas e colunas esperadas, tipos, referências, restrições do banco e consistência de snapshots, identificadores e sessões. Carrega o arquivo em um SQLite temporário em memória e pede confirmação antes de substituir os dados reais. A restauração executa em uma transação e reverte se uma exclusão ou inserção falhar. O limite de leitura e gravação é 32 MiB e 250 mil linhas.

O backup v1 do aplicativo 1.1 exige esquema de banco 2. A versão 1.0 não oferecia exportação nesse formato. [Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files)
