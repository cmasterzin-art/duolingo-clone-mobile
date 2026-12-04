# Testes da versão 1.0

| Comando no Windows | Resultado |
|---|---|
| `.\gradlew.bat assembleDebug testDebugUnitTest lintDebug --console=plain` | Sucesso. 17 testes de unidade, sem falhas. Lint com zero erros e sete avisos de versões de dependências. |
| `.\gradlew.bat assembleDebugAndroidTest --console=plain` | Sucesso. APK de teste compilado. |
| `$env:ANDROID_SERIAL='emulator-5562'` seguido de `.\gradlew.bat connectedDebugAndroidTest --console=plain` | Sucesso. Nove testes instrumentados em Android 15, sem falhas. |
| `apksigner verify --verbose --print-certs <apk>` | Assinatura v2 verificada e um certificado debug. |
| `aapt dump permissions <apk>` e `aapt dump xmltree <apk> res/xml/data_extraction_rules.xml` | APK sem permissão INTERNET. Exclusões do banco e das preferências em nuvem e transferência. |
| `Get-FileHash <apk> -Algorithm SHA256` | Hash confirmado depois da cópia inicial. A recompilação após o ajuste de espaços finais gerou outro hash no diretório de build. Ambos os valores estão no relatório. |

## Primeira abertura e fluxos pela interface

A instalação no AVD dedicado ocorreu com `adb -s emulator-5562 install <apk>`. Antes da primeira abertura, ADB confirmou modo avião, Wi-Fi desligado, ausência de rede padrão e ausência do pacote. A Activity de lançamento abriu normalmente. As interações foram executadas com eventos de toque e conferidas pela árvore de acessibilidade do Android. O APK corrigido foi instalado com `install -r`, mantendo o progresso e testando a identidade da assinatura. O buffer de falhas do emulador estava vazio ao fim do roteiro.

- **Idiomas.** Abrir da tela Início, responder incorretamente em inglês, encerrar com `am force-stop`, retomar o feedback salvo, continuar para o exercício seguinte, abrir a revisão, acertar e concluir a revisão, abrir espanhol e acertar uma alternativa.
- **Alimentação.** Abrir cardápio e catálogo, confirmar café com a porção inicial, consultar consumo após `am force-stop`, sortear outro café, confirmar que o registro antigo permaneceu, corrigir a porção consumida de 530 g para 265 g e observar a energia exibida mudar de 518 para 259 kcal. Desmarcar reabriu o checklist. A primeira tentativa pela interface detectou a validação indevida de pesos. Após o conserto, o fluxo foi repetido no APK final e ganhou teste de regressão.
- **Persistência e aceitação automatizadas.** As suítes exercitam cálculo sintético, valores incompletos, porções, alternativas, ausência de dupla contagem, CF01, integridade do conteúdo, repetição ilimitada, gravação concorrente, snapshots, troca e sorteio, remoção e virada de dia/fuso com relógio injetado.
- **Limites da execução.** O AVD AOSP não tinha serviço TTS instalado. Reprodução de áudio local, seletor de importação em aparelho físico e variações de transferência de dados por fabricante não foram verificados em execução.

Os resultados detalhados do Gradle ficam em `app/build/test-results/testDebugUnitTest`, `app/build/outputs/androidTest-results/connected/debug` e `app/build/reports/lint-results-debug.html`.
