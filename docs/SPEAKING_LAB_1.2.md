# Speaking Lab e Reconhecimento Offline Experimental — Lingo Mobile 1.2

O **Speaking Lab** adiciona prática oral guiada 100% offline ao Lingo Mobile sem exigir conta, internet ou avaliação fonética artificial.

## 1. Fluxo do Speaking Lab (`feature/speaking/`)

Implementado em [`SpeakingLabScreen.kt`](../app/src/main/java/br/app/lingo/feature/speaking/SpeakingLabScreen.kt) e [`VoiceRecorder.kt`](../app/src/main/java/br/app/lingo/feature/speaking/VoiceRecorder.kt):
- **Escuta de referência**: reprodução dos 60 exercícios orais (`36` EN + `24` ES) em velocidade normal (`1,0×`) e lenta (`0,75×`), com tradução para português e dica articulatória.
- **Gravação e comparação local**: captura via `AudioRecord` (`16.000 Hz`, mono, PCM 16 bits em WAV dentro de `cacheDir/speaking_tmp/`), medidor de amplitude em tempo real (`0f..1f`), reprodução da própria gravação via `MediaPlayer`, repetição ilimitada e avanço livre independentemente do resultado.
- **Privacidade e permissão sob demanda**:
  - `<uses-permission android:name="android.permission.RECORD_AUDIO" />` é solicitada em tempo de execução **somente** quando o usuário toca em **Gravar voz**.
  - A recusa da permissão exibe explicação clara e permite continuar normalmente.
  - Por padrão (`speaking_pref.keep_recordings = 0`), as gravações temporárias são apagadas ao trocar de atividade, sair da tela e na reabertura do aplicativo (`MainActivity.onCreate`), só permanecendo salvas se o usuário ativar explicitamente **"Manter gravações localmente"**.
  - Nenhuma gravação sai do dispositivo (ausência total de permissão `INTERNET`).

## 2. Comparação Textual Honesta (`TextComparison.kt`)

[`TextComparison.kt`](../app/src/main/java/br/app/lingo/feature/speaking/TextComparison.kt) usa alinhamento determinístico de Levenshtein por palavra normalizada para classificar cada termo em `RECOGNIZED`, `OMITTED`, `DIFFERENT` ou `EXTRA`. **O aplicativo não gera notas numéricas fictícias de pronúncia, fluência ou sotaque.**

## 3. Avaliação Comparativa de Reconhecimento de Fala Offline (Vosk vs. whisper.cpp)

O script `tools/speech/benchmark_asr.py` avaliou modelos compactos licenciados sobre os **mesmos 20 clipes Kokoro** (`10` EN + `10` ES) em host Windows x86_64:

| Motor | Modelo | Licença | ZIP / Disco | Carga (ms) | Delta RAM (MiB) | Latência Média (ms) | RTF Médio | WER Medido |
| --- | --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| **Vosk** (`en`) | `vosk-model-small-en-us-0.15` | Apache-2.0 | `39,3 / 67,61 MB` | `757,5` | `115,2` | `1.279,6` | `0,729` | **`3,03%` (`2/66`)** |
| **Vosk** (`es`) | `vosk-model-small-es-0.42` | Apache-2.0 | `37,97 / 57,49 MB` | `438,0` | `93,6` | `485,8` | `0,206` | **`5,80%` (`4/69`)** |
| **whisper.cpp** (`en`) | `ggml-tiny` (multilíngue) | MIT | `74,09 / 74,09 MB` | `121,1` | `119,1` | `459,7` | `0,262` | `7,58%` (`5/66`) |
| **whisper.cpp** (`es`) | `ggml-tiny` (multilíngue) | MIT | `74,09 / 74,09 MB` | `121,1` | `119,1` | `470,6` | `0,205` | `7,25%` (`5/69`) |

*Nota sobre ambiente:* O benchmark comparativo rodou em CPU de desktop (não em ARM64 intermediário). Além disso, a inspeção do AAR `com.alphacephei:vosk-android:0.3.75` mostrou `+12,85 MB` de biblioteca nativa (mais `jna`) e os modelos somam `~77 MB` compactados (`~125 MB` extraídos) + `~94–119 MiB` de RAM adicional em execução.

## 4. Decisão de Integração Isolada (`OfflineAsrEngine.kt`)

Para não dobrar ou quadruplicar o tamanho do APK (`28,15 MiB` → `>115 MiB`) nem comprometer aparelhos com pouca memória, **nenhum modelo ASR é empacotado por padrão no APK**. [`OfflineAsrEngine.kt`](../app/src/main/java/br/app/lingo/feature/speaking/OfflineAsrEngine.kt) mantém a interface experimental isolada (`LocalSafOfflineAsrEngine`), permitindo importação opcional de pacote ZIP local via Storage Access Framework (`filesDir/asr_models/`, com proteção contra *zip-slip*) e ponte reflexiva quando o runtime nativo está presente, enquanto o Speaking Lab funciona integralmente com gravação, reprodução e conferência textual manual sem depender dessa importação.

## 5. Verificação

- [`SpeakingLabTest.kt`](../app/src/test/java/br/app/lingo/validation/SpeakingLabTest.kt) (4 testes JVM): alinhamento de palavras, cabeçalho WAV / cálculo RMS e integridade do manifesto.
- [`SpeakingLabInstrumentedTest.kt`](../app/src/androidTest/java/br/app/lingo/validation/SpeakingLabInstrumentedTest.kt) (3 testes instrumentados): limpeza automática, retenção explícita em `speaking_pref`, degradação segura sem modelo ASR e ausência de `INTERNET`.
