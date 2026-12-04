# Testes do Lingo Mobile 1.1

## Compilação e aceitação

As tarefas Gradle da tabela concluíram com sucesso. Passaram 41 testes JVM e 29 testes instrumentados, sem falhas ou casos ignorados na rodada Android. O lint registrou zero erros e oito avisos.

| Comando | Verificação |
|---|---|
| `.\gradlew.bat assembleDebug` | APK debug para Android 8.0 ou posterior |
| `.\gradlew.bat testDebugUnitTest` | 41 testes de conteúdo, FSRS, cálculo e planejamento |
| `.\gradlew.bat lintDebug` | Relatório de análise estática no diretório de build |
| `.\gradlew.bat assembleDebugAndroidTest` | Compilação do APK da suíte Android |
| `.\gradlew.bat connectedDebugAndroidTest` | 29 testes no AVD Android 15 dedicado |
| `apksigner verify --verbose --print-certs <apk>` | Assinatura v2 e igualdade com o certificado da 1.0 |
| `aapt dump permissions <apk>` | Inspeção das permissões presentes no APK |

## Atualização sobre a 1.0

No AVD `Lingo_Offline_API35` (`emulator-5562`), instalei o APK distribuído da 1.0 e abri o aplicativo em modo avião. Registrei uma tentativa correta e uma sessão em andamento, planejei quatro refeições, confirmei um consumo e selecionei o tema escuro. Comparei os dados antes e depois de `adb -s emulator-5562 install -r <apk-1.1>`.

O SQLite passou do esquema 1 para o 2. As nove tabelas originais preservaram todas as linhas, incluindo snapshots e sessão. O tema escuro foi copiado para a tabela de preferências. A tela Início continuou mostrando o XP e o consumo depois de encerrar e reabrir. O dispositivo permaneceu sem rede padrão. Os testes instrumentados usam também uma fixture independente do schema 1, com tentativas, erro pendente, rótulo e referências.

## Casos cobertos

- Vínculos e gabaritos, preservação dos IDs, progressão sem bloqueios e 39 vetores de referência do FSRS.
- Estado FSRS, favoritos, revisões antecipadas e persistência por idioma.
- Rendimento, porções, unidades, lacunas de composição, ausência de dupla contagem, receitas personalizadas e snapshots.
- Semana, filtros sem soluções, fixações, troca de data, checklist, histórico e consolidação de compras.
- Backup com dados legados e novos, corrupção, versões incompatíveis, conflitos, rollback e reabertura do banco.
- Clipes embarcados e reprodução pelo MediaPlayer do Android em velocidades normal e reduzida.

A primeira execução instrumentada detectou 26 clipes espanhóis cuja chave havia mudado durante a conversão de texto no PowerShell. O manifesto passou a ser gravado em UTF-8 diretamente pelo Kotlin. Os clipes foram regenerados e os arquivos obsoletos foram removidos. O relatório consolidado registra a repetição da suíte.


## Instalação limpa com o APK entregue

Abri a 1.1 em modo avião, sem rede padrão e sem dados prévios do aplicativo. Pela interface, abri a revisão adaptativa, preenchi as vagas do planejamento semanal e consultei a lista de compras. No Perfil, exportei pelo seletor do Android em Downloads e restaurei o mesmo arquivo local após a tela de confirmação. O aplicativo exibiu a conclusão da restauração. O log de falhas do emulador estava vazio após o roteiro.
Os XMLs do Gradle ficam em `app/build/test-results/testDebugUnitTest` e `app/build/outputs/androidTest-results/connected/debug`. O relatório de lint fica em `app/build/reports/lint-results-debug.html`.
