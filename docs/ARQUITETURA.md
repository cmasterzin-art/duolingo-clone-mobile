# Arquitetura

O aplicativo usa Kotlin, Compose Material 3 e Navigation Compose. A Activity abre o banco em uma corrotina. As telas usam estado Compose, a preferência de tema e os dados de negócio usam um SQLiteOpenHelper compartilhado. A aplicação opera com um único banco privado e delega as regras de cada área ao repositório correspondente.

- **core** inicia a persistência, aplica o tema, acompanha o dia civil e importa rótulos via seletor Android.
- **domain.learning** contém exercícios e correção. **feature.languages** contém a trilha, as sessões e o armazenamento das tentativas.
- **domain.nutrition** contém o catálogo embarcado, as combinações parametrizadas e o motor de cálculo. **feature.nutrition** contém o cardápio, as fichas, o editor e o diário.
- O estado de conteúdo disponível tem identificadores estáveis. O registro alimentar guarda cópia de preparo, ingredientes, porções, fontes e totais. A troca no cardápio grava somente o planejamento.
- O SQLite usa integridade referencial, chaves por data e categoria, e transações nas operações compostas. O esquema 2 adiciona memória, alimentos, receitas, planejador e preferências. O backup local usa uma transação SQLite para substituir dados após validação em um banco temporário. [Migração e backup](MIGRACAO_1.0_1.1.md)
