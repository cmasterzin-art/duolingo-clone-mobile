# Lingo Mobile 1.5.3

Aplicativo Android em português para estudar inglês e espanhol e organizar refeições. Os cursos, o glossário, o cardápio e a reprodução de áudio funcionam offline. O app dispensa conta e não pede a permissão `INTERNET`.

[Baixar o APK universal](https://github.com/cmasterzin-art/duolingo-clone-mobile/releases/download/v1.5.3/Lingo-Mobile-1.5.3-universal-debug.apk) · [Notas da versão](https://github.com/cmasterzin-art/duolingo-clone-mobile/releases/tag/v1.5.3) · [Histórico](CHANGELOG.md)

## O que experimentar

- Em **Idiomas → Imersão**, escolha o idioma e retome a última atividade em andamento. A rádio traz 24 episódios com vozes sintetizadas, controle de velocidade, repetição de falas e transcrição opcional.
- Em **Lingo Reader**, experimente **Frase por frase**. Você pode ouvir cada trecho, consultar palavras e revelar só a tradução daquela parte.
- No **Writing Lab**, escreva uma resposta, analise-a e crie uma versão com as correções. Os rascunhos são salvos automaticamente. Você pode comparar e recuperar até cinco versões anteriores por atividade.
- Em **Alimentação**, use **Desfazer** logo após registrar, corrigir ou desmarcar o consumo. A ação preserva o planejamento.
- Em **Perfil**, consulte a versão instalada. Antes de confirmar uma restauração, compare as quantidades de registros no aparelho e no arquivo.

A trilha tem 100 lições de inglês e 50 de espanhol. Há 1.864 exercícios, cartões com revisão espaçada, histórias, diálogos, prática oral e aventuras ramificadas. O reconhecimento de fala com Vosk é opcional e requer a importação local de um modelo compatível.

O cardápio permite planejar a semana, registrar o que foi consumido, ajustar porções, consultar nutrientes, criar receitas e exportar o histórico em CSV. O catálogo inicial usa porções editáveis e permite cadastrar medidas pessoais.

## Atualizar sem perder o progresso

O APK universal é uma compilação de depuração para Android 8.0 ou posterior, identificada como `br.app.lingo.mobile`, versão `1.5.3`, código `12`. Há suporte a arm64-v8a, armeabi-v7a, x86 e x86_64.

1. No **Perfil**, exporte um backup e guarde o arquivo `.lingo` em local privado. O conteúdo é legível e inclui textos, refeições e preferências.
2. Abra o APK com a versão anterior instalada e escolha **Atualizar**. A chave de assinatura precisa coincidir com a da instalação existente. Se o Android informar conflito de assinatura, mantenha o aplicativo instalado e confira a origem do APK.
3. Abra o **Perfil** e confira a versão. A migração do banco local para o esquema 7 é automática. O backup v6 aceita restauração na 1.5.3, que também importa os formatos v1 a v5.

## Compilar e testar

Use JDK 17 ou compatível, Android SDK Platform 35 e Build Tools 34.0.0. Aponte `ANDROID_HOME` ou `sdk.dir` em `local.properties` para o SDK. No Windows, execute na raiz do projeto

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

O APK universal fica em `app\build\outputs\apk\debug\app-universal-debug.apk`. A compilação local usa a chave de depuração do ambiente. Os áudios já acompanham o código e a compilação dispensa Python.

Execute `.\gradlew.bat connectedDebugAndroidTest` somente com um emulador descartável conectado. A suíte de integração cria dados de teste e o Gradle pode remover os pacotes de teste ao finalizar.

## Documentação

- [Implementação e validação da 1.5.3](docs/RELATORIO_IMPLEMENTACAO_1.5.3.md) · [Privacidade](docs/PRIVACIDADE.md) · [Créditos e licenças](THIRD_PARTY_NOTICES.md)
- [Imersão e Reader](docs/IMMERSION_HUB_2.0.md) · [Lingo Radio](docs/LINGO_RADIO.md) · [Writing Lab](docs/WRITING_LAB.md) · [Correção da escrita](docs/WRITING_ENGINE.md)
- [Cursos](docs/INVENTARIO_CURSOS.md) · [Estudo personalizado](docs/ADAPTIVE_LEARNING.md) · [Palavras novas](docs/NEW_WORDS_ENGINE.md) · [Glossário](docs/LEXICAL_DATABASE.md)
- [Memória](docs/MEMORY_ENGINE_1.1.md) · [Voz](docs/NEURAL_VOICE_ENGINE_1.2.md) · [Fala](docs/SPEAKING_LAB_1.2.md) · [Missões](docs/GAMIFICATION_2.0.md) · [Lembretes](docs/SMART_ROUTINE.md)
- [Alimentação](docs/NUTRITION_LITE.md) · [Fontes nutricionais](docs/FONTES_NUTRICIONAIS.md) · [Planejamento](docs/SMART_PLANNER_1.1.md) · [Fichas](docs/FICHAS_ALIMENTARES.md)
