# Lingo Radio · 1.5.3

Abra **Idiomas → Imersão → Lingo Radio**. Há 16 episódios em inglês e 8 em espanhol, de nível A1 ou A2. Os boletins educativos fictícios aparecem identificados na lista e na tela do episódio.

## Ouvir e praticar

- Cada episódio tem um arquivo AAC local com diferentes vozes sintéticas. A coleção soma 121 falas, cerca de 11 minutos e 35 segundos. Funciona em modo avião e independe de um sintetizador do aparelho.
- Use a barra para escolher a posição, avance ou volte dez segundos e ouça a 0,75×, 1× ou 1,25×. **Repetir fala** volta ao início da fala atual. **Tocar em sequência** abre o próximo episódio do idioma ao terminar a faixa. As duas opções são mutuamente exclusivas.
- A transcrição fica oculta até o estudante abri-la. A fala atual aparece destacada. Toque nas palavras para ver o significado e consultar o vocabulário.
- As três perguntas de compreensão de cada episódio têm alternativas embaralhadas. As explicações só aparecem depois da verificação. Para verificar, ouça pelo menos uma fala completa ou abra um episódio já concluído.
- A atividade é concluída quando o estudante ouve pelo menos 90% do áudio ou, após ouvir uma fala inteira, acerta todas as perguntas. Repetir o mesmo trecho ou saltar para o fim não preenche o restante.

## Como a posição é salva

O `MediaPlayer` acompanha a posição em milissegundos e o `AudioManager` controla o foco de áudio. Pausa, mudança de trecho, saída da tela e intervalos de aproximadamente três segundos de reprodução acionam a gravação. Ao perder o foco de áudio ou sair do aplicativo, a rádio pausa.

O banco guarda os favoritos e o estado do episódio em `radio_progress`. A tabela `radio_timeline` registra a posição e as partes ouvidas, com uma marca a cada meio segundo. O percentual é uma estimativa baseada na reprodução, não uma medida de compreensão. Os registros anteriores à 1.5.3 retomam a partir da fala salva. Quando o estudante chega ao fim com trechos pendentes, a reabertura de um episódio incompleto busca a primeira fala com lacuna.

## Produção de áudio

Os áudios estão no repositório. Para regenerá-los, os scripts [generate_radio.py](../tools/speech/generate_radio.py) e [generate_reader.py](../tools/speech/generate_reader.py) usam Python, PyTorch em CPU, `kokoro==0.9.4`, `misaki[en]`, os recursos de pronúncia em inglês e espanhol, NumPy e `imageio-ffmpeg`. A geração da 1.5.3 usou `transformers==4.57.6` e o modelo [Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M/tree/f3ff3571791e39611d31c381e3a41a3af07b4987) com pesos Apache 2.0.

Os roteiros em `RadioCatalog.kt` alimentam o gerador. Cada fala é sintetizada a 24 kHz, tratada e separada da próxima por uma pausa curta. `RadioTracks.kt` reúne os tempos calculados no PCM e os SHA-256 dos roteiros e dos arquivos. `Lingo153Test` detecta alterações sem regeneração. Os 1.093 clipes anteriores permanecem em `assets/speech` e os novos áudios ficam em `assets/radio` e `assets/reader`.

A síntese pode variar na prosódia e na pronúncia de nomes próprios. A checagem automática de correspondência não equivale à revisão humana de cada fala.
