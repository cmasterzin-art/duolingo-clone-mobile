# Immersion Hub 2.0, Lingo Reader, Shadowing Studio e Learning Connections

## Central de Imersão (`ImmersionScreen.kt`)
A central de imersão foi reorganizada em **6 destinos claros**, preservando a navegação inferior existente (4 abas, sem adicionar novas abas):

| Destino | Módulo | Conteúdo |
|---|---|---|
| **Ouvir** | Lingo Radio | 24 podcasts educativos offline (16 EN + 8 ES) |
| **Ler** | Lingo Reader | 24 histórias existentes com leitura confortável, favoritos e retomada |
| **Escrever** | Writing Lab | 40 atividades de escrita independente + Writing Engine |
| **Conversar** | Lingo Adventures | 16 aventuras comunicativas ramificadas |
| **Falar** | Speaking Lab & Shadowing Studio | Gravação offline, Vosk opcional e fluxo de shadowing por trechos |
| **Revisar** | Memória / Vocabulário | Cartões FSRS-6 e New Words Engine |

O seletor de idioma (`Inglês` / `Espanhol`) foi posicionado acima da grade 2×3 para escopar os módulos, cada destino possui cor de acento e semântica `Role.Button`, e as seções complementares (`Diálogos`, `Escuta`, `Gramática`, `Revisões`) ficam organizadas sob o controle expansível **Mais práticas**.

A seleção de idioma acompanha o destino. O botão **Retomar** abre a atividade incompleta mais recente de rádio, escrita ou leitura daquele idioma. Conexões entre módulos apontam diretamente para o episódio, a atividade ou a aventura relacionada.

## Lingo Reader
- Reutiliza integralmente as **24 histórias existentes** sem duplicar catálogo.
- Adiciona leitura por frases clicáveis com marcação de posição (`reader_progress`), alternância de tamanho de fonte (`A+` / `A-`), favoritos, narração local, palavras clicáveis integradas ao New Words Engine / FSRS-6 e perguntas de compreensão.

O modo **Frase por frase** usa 119 trechos alinhados à tradução em português. Cada trecho pode ser ouvido offline na velocidade normal ou a 0,75×. A tradução fica oculta ao avançar. Em leitura completa, o número de cada trecho permite marcar a posição. A migração mantém a divisão usada nos marcadores da 1.5.2.

## Shadowing Studio (`SpeakingLabScreen.kt`)
- Integrado ao Laboratório de Fala por meio do seletor **Fala livre / Shadowing Studio**.
- Fluxo guiado: *1. Ouça (1.0× ou 0.75×) → 2. Acompanhe por trechos → 3. Repita e grave → 4. Compare (Vosk ou manual)*.
- Mantém transparência total: nunca apresenta comparação textual como nota fonética, funciona integralmente sem modelo Vosk instalado e exige tentativa real (gravação ou comparação) para marcar conclusão (com botão separado **Pular**).

## Learning Connections (`LearningConnections.kt`)
- Conecta episódios do Rádio, Aventuras e atividades do Writing Lab por temas compartilhados (`cafe`, `routine`, `travel`, `campus`, `restaurant`, `shopping`, `friends`, `health`, `work`, `city`).
- Oferece sugestões opcionais ao final dos módulos sem forçar percursos nem duplicar cartões FSRS-6.
