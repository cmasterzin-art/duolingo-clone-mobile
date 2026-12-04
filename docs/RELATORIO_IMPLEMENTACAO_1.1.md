# Relatório de implementação 1.1

## Entrega e compatibilidade

Projeto em `duolingo-clone-mobile`. O pacote é `br.app.lingo.mobile`, versão 1.1 e versionCode 2. Requer Android 8.0 ou posterior. A distribuição foi produzida em Windows com Gradle 8.9, Kotlin 2.0.21 e SDK 35.

- **APK em Downloads** `Lingo-Mobile-1.1-debug.apk`
- **SHA-256** `6AD90D5DACA3CAE296BD4D34F24D25C517C4A63CCA45D986FB614FB3183C9A74`
- **Certificado SHA-256** `022154f1885ef0867943b7f0d96e2abbda194a6f48ef2b1f5725419343fc2f42`

O Android verificou a assinatura v2. O certificado coincide com o do APK 1.0. A atualização real usou `adb install -r` no AVD `Lingo_Offline_API35` e preservou o conteúdo de todas as nove tabelas legadas e a preferência de tema. A chave permaneceu no PC. A validação foi executada em Android 15 AOSP x86_64, serial `emulator-5562`. [Migração](MIGRACAO_1.0_1.1.md) · [Testes](TESTES_1.1.md)

## Estudos e áudio

Inglês tem 45 lições e 486 exercícios. Espanhol tem 25 lições e 258 exercícios. Os 744 exercícios preservam os identificadores legados. A biblioteca acrescenta seis histórias, seis diálogos e 13 notas gramaticais. As trilhas têm revisão cumulativa por unidade e sessão mista.

O dicionário inclui 228 cartões iniciais e aceita entradas pessoais e favoritos. O FSRS-6 usa um port Kotlin MIT, calibrado por 39 vetores executados na referência Python. Há tradução direta e inversa, cartões de contexto e escuta. Revisões podem ser antecipadas. [Expansão pedagógica](LEARNING_EXPANSION_1.1.md) · [Motor de memória](MEMORY_ENGINE_1.1.md)

O APK inclui 124 WAVs sintetizados a partir de texto autoral, 81 de inglês e 43 de espanhol. Eles cobrem os prompts de escuta e ditado. Repetição, velocidade reduzida, voz local Android e transcrição fazem parte da experiência. Vozes de terceiros variam por aparelho. [Gerador de clipes](../tools/speech/generate.py)

## Nutrição e planejamento

O catálogo conserva as 33 combinações iniciais e nove bebidas. Houve conferência dos 43 registros TACO e USDA da 1.0. O editor usa o rótulo da goma hidratada e exige rendimento medido para calcular a tapioca pronta, e os sucos podem usar referência específica do líquido extraído. Quando a preparação não tem fonte compatível, como alguns sucos coados, os valores correspondentes ficam indisponíveis. Cadastro manual, edição de alimentos, favoritos, receitas reutilizáveis, opcionais e alternativas passam a integrar o módulo. [Fontes e cálculos](NUTRITION_ENGINE_2.0.md)

O planejamento semanal preserva escolhas fixadas e separa planejamento de consumo. A lista de compras consolida somente preparações equivalentes. O histórico distingue dias sem registro, parciais e completos. [Planejador](SMART_PLANNER_1.1.md)

## Proteção de dados

O manifesto mesclado e o APK continuam sem permissão INTERNET. O backup automático e a transferência do banco e das preferências são excluídos. O backup manual pela interface usa um arquivo local versionado. A restauração valida seu conteúdo antes de solicitar confirmação e usa uma transação para substituir dados. [Privacidade](PRIVACIDADE.md) · [Migração e backup](MIGRACAO_1.0_1.1.md)

## Resultado dos testes

A versão final passou em 41 testes JVM e 29 testes instrumentados. O lint ficou sem erros. Um teste abriu os 124 WAVs pelo gerenciador de ativos. Outro completou reproduções no MediaPlayer do Android em inglês a 1× e 0,75× e em espanhol a 1×, com o emulador offline. A instalação limpa confirmou pela interface a revisão adaptativa, o planejador semanal, a lista de compras e a exportação e restauração pelo seletor de arquivos. [Registro completo](TESTES_1.1.md)

## Equipe e limites

- Currículo criou conteúdo autoral, verificou procedência e preservou as chaves da 1.0.
- Memória implementou as fichas e comparou as saídas FSRS com a referência.
- Nutrição auditou as fontes e implementou fichas, cálculos e editores.
- Planejador implementou semana, despensa, compras e histórico.
- Validação independente conferiu fontes e uma amostra de 270 frases, criou as suítes de migração e backup e revisou falhas concretas.
- Integração acrescentou migração, backup, navegação e áudio e executou os testes no AVD.

A revisão linguística independente foi amostral. A validação em execução usou o AVD e não mediu qualidade acústica em hardware físico. O APK e o código foram mantidos no ambiente autorizado. Nenhum aparelho pessoal foi usado. [Validação independente](VALIDACAO_INDEPENDENTE_1.1.md)
