# Neural Voice Engine — Lingo Mobile 1.2

A versão 1.2 substitui integralmente os 124 WAVs robóticos da versão 1.1 (sintetizados com eSpeak NG 1.52.0) por **1.093 áudios neurais pré-gerados com Kokoro-82M**, normalizados, sem clipping e comprimidos em **AAC-LC no contêiner `.m4a`**. O modelo neural é executado apenas em ambiente de desenvolvimento; o APK reproduz os clipes embarcados 100% offline.

## 1. Auditoria dos Áudios da Versão 1.1 (`tools/speech/audit_1_1.py`)

A inspeção técnica dos 124 arquivos `.wav` em `app/src/main/assets/speech` (`phrases.tsv`) registrou:
- **Sintetizador / vozes**: eSpeak NG 1.52.0 (`en-us` e `es`), licença GPL-3.0-or-later, `22.050 Hz` mono PCM 16 bits.
- **Quantidade e tamanho**: `124` arquivos (`81` EN = `7.600.438 B`; `43` ES = `4.071.304 B`; total = **`11.671.742 B`**, média `94,1 KB/clipe`).
- **Acústica**: duração média `2.133,4 ms` (máx. `3.054,65 ms`), RMS médio `-21,57 dBFS`, silêncio inicial médio `11,15 ms` e **silêncio final médio excessivo de `382,19 ms`**, além de **7 arquivos de espanhol com clipping (`peak >= 0,99`, 23 amostras saturadas, pico máx. `0,9995`)**.
- Seis amostras da 1.1 foram preservadas fora do repositório no diretório de auditoria para comparação estrutural antes/depois.

## 2. Pesquisa, Licença e Avaliação do Kokoro-82M

- **Modelo e licença**: [`hexgrad/Kokoro-82M`](https://huggingface.co/hexgrad/Kokoro-82M) e biblioteca `kokoro==0.9.4` verificados sob licença **Apache-2.0**. O texto integral da licença acompanha o APK em [`app/src/main/assets/licenses/kokoro/LICENSE-Apache-2.0.txt`](../app/src/main/assets/licenses/kokoro/LICENSE-Apache-2.0.txt).
- **Execução**: Python 3.12 (`torch 2.15.0+cpu`, `24.000 Hz`) em ambiente isolado; embora o host possua RTX 5070, o pacote PyTorch instalado operou em modo CPU com geração paralela em 4 workers.
- **Avaliação objetiva das 9 vozes candidatas**:

| Idioma | Voz | Duração (ms) | Tempo de síntese (s) | RTF | RMS (dBFS) | Pico | Clipping |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `en` (US) | `af_heart` | 4.165,79 | 2,737 | 0,657 | -20,39 | 0,841395 | 0 |
| `en` (US) | `af_bella` | 4.477,62 | 2,857 | 0,638 | -19,38 | 0,841395 | 0 |
| `en` (US) | `am_adam` | 4.124,46 | 2,766 | 0,671 | -19,88 | 0,841395 | 0 |
| `en` (US) | `am_michael` | 4.547,42 | 2,929 | 0,644 | -20,34 | 0,841395 | 0 |
| `en` (UK) | `bf_emma` | 4.009,50 | 2,683 | 0,669 | -19,00 | 0,805503 | 0 |
| `en` (UK) | `bm_george` | 4.557,29 | 2,946 | 0,646 | -19,00 | 0,665531 | 0 |
| `es` | `ef_dora` | 3.133,50 | 2,029 | 0,647 | -21,47 | 0,841395 | 0 |
| `es` | `em_alex` | 3.130,62 | 1,983 | 0,634 | -20,07 | 0,841395 | 0 |
| `es` | `em_santa` | 3.128,46 | 1,952 | 0,624 | -20,09 | 0,841395 | 0 |

- **Vozes escolhidas**: pool americano (`af_heart`, `am_michael`, `af_bella`, `am_adam`) em inglês e pool espanhol (`ef_dora`, `em_alex`, `em_santa`) em espanhol, alternando `af_heart`/`am_michael` e `ef_dora`/`em_alex` em diálogos e histórias.

> [!IMPORTANT]
> **Limitação honesta de avaliação acústica:** Não foi realizada audição humana subjetiva por falantes ou revisores em fones/alto-falantes físicos nesta execução automatizada (`human_listening_evaluation_performed: false` no manifesto). A seleção e aprovação utilizaram métricas acústicas objetivas, integridade do texto e reprodução real no `MediaPlayer` do Android 15 (AVD).

## 3. Pipeline de Geração, Pós-Processamento e Compressão (`tools/speech/generate_kokoro.py`)

- **Pós-processamento**: normalização para RMS alvo `-19,0 dBFS` com limitador de pico em `-1,5 dBFS` (`0,841395`), recorte conservador de silêncios nas pontas mantendo `90 ms` de respiro e `fade` de `5 ms`, e verificação obrigatória de `0` amostras saturadas (`peak < 0,99`).
- **Formato adotado**: **AAC-LC em contêiner `.m4a`** (`24.000 Hz`, mono, `48 kbps`, `-movflags +faststart`), suportado nativamente pela plataforma Android desde a API 26 (`noCompress += listOf("wav", "m4a")` em `app/build.gradle.kts` para leitura direta via `AssetFileDescriptor`).
- **Metadados completos**: registrados no [manifesto de áudio embarcado](../app/src/main/assets/speech/manifest.json) (`id`, `text`, `course`, `voice`, `model`, `license`, `sample_rate`, `duration_ms`, `format`, `sha256`, `associated_id`, `rms_dbfs`, `peak`, `clipped_samples`).

## 4. Cobertura e Comparação Antes vs. Depois

| Métrica | 1.1 (eSpeak NG WAV) | 1.2 (Kokoro-82M AAC-LC M4A) |
| --- | ---: | ---: |
| Total de clipes embarcados | 124 (`81` EN / `43` ES) | **1.093** (`697` EN / `396` ES) |
| Tamanho total dos clipes de áudio | `11.671.742 B` | **`18.274.819 B`** |
| Tamanho médio por clipe | `~94,1 KB` | **`~16,7 KB`** (`-82,2%` por clipe) |
| Duração total de áudio | `264,54 s` | **`~2.707 s`** (`~45 min`) |
| Amostras com clipping (`>= 0,99`) | 7 arquivos ES (23 amostras) | **0 amostras** (`pico máx. <= 0,841395`) |
| Reprodução 1,0× / 0,75× e fallback TTS offline | Sim | Sim (`SpeechControls.kt` tenta `.m4a`, fallback `.wav`, TTS local e texto) |

Todos os prompts de escuta, ditado, ditado contextualizado, pares mínimos, atividades de fala (60), sessões auditivas (40), histórias, diálogos, exemplos gramaticais e vocabulário essencial possuem clipe `.m4a` verificado em `OfflineAudio11Test` e `OfflineAudio12Test`.
