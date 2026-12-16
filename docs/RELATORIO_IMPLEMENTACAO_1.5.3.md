# Lingo Mobile 1.5.3

O aplicativo mantém o pacote `br.app.lingo.mobile`, com `versionCode` 12, Android mínimo 8.0 e SDK alvo 35. O APK universal inclui as quatro arquiteturas configuradas no Gradle e usa a assinatura de depuração compatível com a compilação local da 1.5.2.

## Alterações

- A [rádio](LINGO_RADIO.md) inclui 24 faixas offline, 121 falas, posição em milissegundos, repetição e reprodução em sequência. Saltos e repetições não aumentam artificialmente a cobertura de escuta. Os favoritos são independentes do avanço.
- Na [central de Imersão](IMMERSION_HUB_2.0.md), as atividades seguem o idioma escolhido e há um botão para retomar o último item pendente. As 24 histórias têm 119 trechos com narração própria e tradução individual.
- O [Writing Lab](WRITING_LAB.md) salva o texto após uma pausa na digitação ou ao sair. A reescrita permite voltar às últimas cinco versões por atividade. A correção é local e tem cobertura limitada.
- O [glossário](LEXICAL_DATABASE.md) inclui 2.966 entradas. O teste de transcrições, exemplos e vocabulário de apoio verifica a presença de tradução e classe gramatical em 2.826 ocorrências. Essa verificação não avalia todos os sentidos possíveis.
- O [diário alimentar](NUTRITION_LITE.md) permite desfazer uma alteração recente sem recalcular a refeição anterior. A operação compara o estado do dia antes de restaurar um registro.
- O Perfil consulta a versão gerada pelo Gradle e permite comparar os totais do backup e do aparelho antes da restauração.

## Continuidade de dados

A migração transacional do SQLite 6 para o 7 mantém o histórico, amplia os tipos aceitos em `immersion_progress` e acrescenta `radio_timeline` e `writing_revision`. Conclusões de rádio e escrita salvas apenas nas tabelas de origem passam ao histórico sem pontuação presumida. A cópia local v6 importa os formatos v1 a v5. A prévia usa um banco temporário para validar o arquivo antes de alterar os registros do aparelho.

A validação de atualização usa dados sintéticos em um emulador isolado Android 15, API 35, x86_64, em modo avião. O procedimento instala a 1.5.2, cria dados, instala a nova versão com `adb install -r` e compara as tabelas anteriores, incluindo posições e textos. A verificação inclui `integrity_check` e `foreign_key_check`. Os bancos e as capturas ficam fora do repositório.

## Como reproduzir

Use `gradlew assembleDebug testDebugUnitTest lintDebug` e, com um emulador exclusivo de teste conectado, `gradlew connectedDebugAndroidTest`. As verificações específicas estão em `Lingo153Test`, `Lingo153PersistenceTest`, `Lingo153RadioPlayerTest` e `Lingo153UiTest`. Os testes de reconhecimento de voz dependem dos modelos locais indicados nos testes do Speaking Lab.

Os áudios são sintéticos. A validação automática de conteúdo e reprodução não substitui revisão humana de pronúncia e entonação. Um único emulador não cobre todos os dispositivos, teclados e versões do Android.
