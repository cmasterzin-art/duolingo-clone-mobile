# Atualização da 1.2 para a 1.3

O pacote é `br.app.lingo.mobile`. A 1.2 usa `versionCode = 3` e a 1.3 usa `versionCode = 4`. Ambas são assinadas com o mesmo certificado debug, cujo SHA-256 é `022154f1885ef0867943b7f0d96e2abbda194a6f48ef2b1f5725419343fc2f42`.

A 1.3 reutiliza `lingo-local.db` no esquema 3 e o backup local no formato v2. O armazenamento, as chaves do currículo, o histórico e as migrações existentes das versões anteriores continuam com a mesma implementação. A instalação sobre a 1.2 usa `adb install -r Lingo-Mobile-1.3-debug.apk`.

## Atualização verificada

Em um perfil separado do emulador Android 15, concluí uma lição na 1.2, iniciei uma revisão, registrei uma refeição e selecionei o tema claro. Depois de instalar a 1.3 por cima e abrir o app, comparei a exportação lógica integral do SQLite com a exportação anterior. As duas eram idênticas. O `user_version` continuou 3, `integrity_check` devolveu `ok` e `foreign_key_check` voltou vazio.

| Dados presentes no perfil | Antes e depois |
| --- | ---: |
| Tentativas de estudo | 6 |
| Lições concluídas | 1 |
| Sessões de estudo | 1 |
| Itens de revisão de erros | 3 |
| Cartões e eventos de memória | 4 cartões, 5 eventos |
| Planejamento diário e consumo | 4 planos, 1 refeição registrada |
| Preferências do app | 1 |

Receitas e alimentos personalizados estavam vazios nesse perfil. O teste de atualização valida os registros presentes. A suíte instrumentada de persistência, migração e backup cobre operações adicionais.
