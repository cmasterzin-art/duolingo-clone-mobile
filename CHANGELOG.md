# Histórico de versões

## 1.5.3

- Lingo Radio agora inclui 24 faixas sintetizadas offline. Avanço e retrocesso de dez segundos, repetição de fala, reprodução em sequência e retomada usam tempos reais. Marcar favorito e pausar preservam o mesmo progresso.
- O Reader permite ouvir os 119 trechos das 24 histórias em velocidade normal ou reduzida. O modo **Frase por frase** mostra apenas a tradução pedida. A central de Imersão respeita o idioma escolhido e permite retomar a última atividade.
- O Writing Lab salva o rascunho após uma pausa na digitação e ao sair. A reescrita preserva até cinco versões anteriores e permite aplicar as correções em uma nova versão.
- O glossário inclui mais 310 entradas de inglês e espanhol e 17 novos exemplos bilíngues.
- O diário permite desfazer o registro, a correção ou a remoção de um consumo. Desfazer recupera o horário, os valores nutricionais e a situação do dia.
- O Perfil exibe a versão instalada e as novidades. A prévia do backup compara os registros antes de confirmar a substituição. O banco passa ao esquema 7 e a exportação ao formato v6, com leitura de v1 a v5.
- O registro de conclusões de rádio e escrita foi corrigido. A migração recupera conclusões que ficaram salvas apenas no módulo de origem.

[Validação da 1.5.3](docs/RELATORIO_IMPLEMENTACAO_1.5.3.md)

## 1.5.2 — Immersion & Writing

- **Lingo Radio:** 24 episódios educativos originais offline (16 em inglês e 8 em espanhol, níveis A1 e A2) em 6 programas (*Morning with Lingo*, *Lingo News* [boletins fictícios claramente identificados], *Around the World*, *Campus Life*, *Everyday English* e *Historias de Lingo*), capas vetoriais originais (`RadioIllustrations.kt`), player local (`RadioPlayer.kt`) com `AudioFocus`, velocidade ajustável (`0.75×`/`1.0×`/`1.25×`), `-10s`/`+10s`, transcrição opcional sincronizada via `UtteranceProgressListener`, palavras clicáveis (`WordText`), perguntas de compreensão com persistência em rotação e exigência de escuta prévia, favoritos e retomada (`radio_progress`).
- **Writing Lab & Writing Engine:** 40 atividades originais (28 EN e 12 ES, níveis Pré-A1, A1 e A2) em 4 modalidades (*Guiada*, *Semiguiada*, *Livre* e *Reescrita*), salvamento de rascunhos (`writing_draft`), vocabulário de apoio clicável e motor offline determinístico (`WritingEngine.kt`) diferenciando *Erro confirmado*, *Sugestão* e *Avaliação inconclusiva* (preservando acentos NFC em espanhol, sem notas artificiais e com ciclo de reescrita).
- **Lingo Reader:** aprimoramento das 24 histórias existentes (sem duplicar catálogo) com leitura por frase clicável, posição salva (`reader_progress`), alternância de fonte (`A+`/`A-`), favoritos e integração ao FSRS-6/New Words Engine.
- **Shadowing Studio:** modo dedicado no `SpeakingLabScreen` com divisão por trechos, repetição em `1.0×` e `0.75×`, gravação local, reprodução da própria voz, comparação textual honesta (Vosk ou manual) e exigência de tentativa real para conclusão (ou botão `Pular`).
- **Central de Imersão 2.0 & Learning Connections:** reorganização em 6 destinos claros (*Ouvir*, *Ler*, *Escrever*, *Conversar*, *Falar*, *Revisar*) sem novas abas inferiores, seletor de idioma no topo e sugestões temáticas opcionais interligando Rádio, Aventuras e Writing Lab sem duplicar cartões FSRS-6.
- **Persistência v6 / Backup v5:** migração formal não destrutiva SQLite Schema v5 → v6 (`radio_progress`, `writing_draft`, `reader_progress`) e Backup v5 retrocompatível com v1/2, v2/3, v3/4 e v4/5.
- **Speaking Reliability & Auditoria de Áudios:** validação real do Vosk em espanhol (`vosk-model-small-es-0.42`, WER `0,00` nas 3 amostras no Android 15) e conferência textual dos 10 clipes EN remanescentes da 1.4.5/1.5.1 (13/13 verificados).
- Refinamentos pedagógicos, visuais e de acessibilidade após a revisão da versão.

## 1.5.1 — Active Learning Maturity

- **Integridade de Dados (P0 corrigido):** migração formal não destrutiva do esquema SQLite v4 → v5 (`LingoDb.kt`) registrando `adventure_progress` e `adventure_session`; atualização de `LocalBackup.kt` para formato v4 / esquema 5 mantendo retrocompatibilidade integral com backups v1/2, v2/3 e v3/4 e validando linhas de aventuras na exportação e restauração; prevenção de recompensas duplicadas na conclusão de aventuras.
- **Speaking Engine 2.1:** importação SAF atômica com diretório temporário de staging, verificação de espaço livre, validação estrutural do modelo Vosk e preservação automática do modelo anterior válido em caso de ZIP corrompido ou zip-slip; **Central de Modelos Offline** no `SpeakingLabScreen` (status EN/ES, espaço livre/necessário, progresso, substituição/remoção segura, teste de reconhecimento e orientações para modelos Apache-2.0 oficiais); validação real ponta a ponta em Android 15 (AVD) com `vosk-model-small-en-us-0.15.zip` e `vosk-model-small-es-0.42.zip`, incluindo silêncio e verificação textual dos áudios anteriormente divergentes.
- **Lingo Adventures 2.0:** motor determinístico (`AdventureEngine`) aprimorado para distinguir afirmações vs. negações (`"I want coffee"` ≠ `"I don't want coffee"`), pedidos vs. perguntas informativas (`"Do you have coffee?"`), ambiguidades multi-ramo (`"coffee or tea"`) e contexto de turnos anteriores; persistência e retomada de sessões interrompidas (`Continuar`); auditoria completa de grafo (16/16 aventuras acíclicas, alcançáveis e concluíveis) e refinamento visual da tela de diálogo mantendo `RESPONDER` e `Falar` acima da dobra.
- **Otimização de APK por ABI:** geração de variantes assinadas pela mesma chave: `arm64-v8a` (`42,37 MiB`), `armeabi-v7a` (`41,32 MiB`), `x86_64` (`42,60 MiB`) e `universal` (`71,56 MiB`).
- **Image Flashcards Plus:** substituição dos fallbacks genéricos por ilustrações vetoriais distintas em todos os 30 conceitos anteriores e expansão criteriosa para **42 conceitos concretos** EN/ES sem imagens artificiais.
- **Explain My Answer 1.1:** organização das explicações pedagógicas em 3 níveis (**Essencial**, **Comparativo** e **Aprofundamento** sob demanda com dica para brasileiros e reforço interativo não repetitivo).

## 1.5 — Active Learning & Conversation

- **Lingo Adventures:** 16 aventuras comunicativas interativas offline (12 inglês A1–A2 + 4 espanhol A1–A2) em cenários cotidianos (cafeteria, aeroporto, hotel, restaurante, supermercado, faculdade, trabalho, rua/metrô, farmácia, loja de roupas, clínica e vizinhança), com máquina de estado finita, reconhecimento determinístico de intenções, cenários e personagens vetoriais originais, áudio offline, palavras clicáveis ligadas ao `Lexicon`, dicas contextuais, alternância entre resposta escrita e falada, feedback e repetição.
- **Speaking Engine 2.0:** integração do runtime offline **Vosk (`com.alphacephei:vosk-android:0.3.75`)** com **JNA `5.18.1`** (alinhamento 16 KB para Android 15), cache de modelo em memória, confiança por palavra (`setWords(true)`) sem notas artificiais de pronúncia, tratamento honesto de baixa confiança/silêncio, reprodução da própria gravação, alternância oral/escrita reutilizável (`SpeakingAnswerPanel`) em exercícios, aventuras e flashcards, e importação opcional de modelos EN/ES via SAF mantendo o APK principal funcional sem modelos adicionais.
- **Image Flashcards (Recuperação Ativa):** 30 conceitos visuais vetoriais originais leves para vocabulário concreto (sem imagens ambíguas/artificiais), modos de recuperação ativa (`Imagem`, `PT → Idioma`, `Áudio → Palavra`, `Contexto` e `Reconhecimento`), produção livre escrita ou falada sem alternativas prontas, integração com FSRS-6 e New Words Engine preservando deduplicação de revisões.
- **Explain My Answer:** aprimoramento do `PedagogicalGrader` com explicações contextualizadas e revisadas para brasileiros (`PedagogicalExplanation`), incluindo construção correta, exemplo comparativo, dica contrastiva PT/EN/ES, vínculo com notas gramaticais e atividade curta interativa de reforço pós-erro (`ReinforcementPrompt`), sem inventar causas em respostas ambíguas.
- **Pendências da 1.4.5 resolvidas:** separação determinística de critérios entre ditado (`DICTATION`/`CONTEXT_DICTATION`, sem pro-drop nem reordenação de advérbios) e tradução (preservando variantes legítimas e contrações ortográficas); investigação forense e validação de integridade/procedência dos 13 clipes M4A com hash divergente (durações `mvhd` e cabeçalhos `Lavf`/Kokoro-82M verificados) com atualização dos manifestos e verificação SHA-256 dos 1.093 clipes em `WaveAAudioTest`.

## 1.4.5 — Excellence Update

- **Qualidade pedagógica:** canonização de contrações em inglês (`n't`, `'m`, `'re`, `'ll`, `'ve`, `'d`, `'s`), suporte a sujeito pro-drop opcional em espanhol, advérbios móveis de tempo/cortesia, preservação de `ñ` como letra distinta, remoção de `solo`/`sólo` (RAE 2010), aceitação com aviso de acentos não contrastivos, ramo explícito para `MINIMAL_PAIR`, eliminação de categorias de erro inventadas em tarefas de reconhecimento (`CHOICE`, `LISTEN`, `READING`, `MINIMAL_PAIR`, `PAIR`), bloqueio de falsos typos usando `Lexicon.isKnownForm`, correção das lacunas de falsos cognatos em `Spanish12Core`, resolução de dificuldades após acertos posteriores e graduação FSRS única por cartão/sessão.
- **New Words Engine:** filtro de tokens sem tradução (não viram "nova palavra"), correção de falsos positivos na desambiguação contextual (`Lexicon.contextual`), separação estrita EN/ES por `courseId` na Imersão, revisão de palavras pessoais sem criação antecipada de cartões em `memory_vocab`, gravação de avaliação em `Dispatchers.IO` e reconstrução de `lexical_view` na restauração de backups v1/v2.
- **Simplicidade da Alimentação e polimento visual:** `Hoje` reformulada com cabeçalho de 1 linha (`Hoje · data` + `X/Y` + `⋮`), abas internas roláveis em 1 linha, cards alinhados com botão 3D compacto `"Fiz"` na próxima refeição, menu agrupado com divisores, `ModalBottomSheet` rápido em 2 toques, `SnackbarHost` ancorado acima da barra inferior, `DatePickerDialog` Material3 respeitando tema escuro, nutrientes estendidos sob demanda no Histórico e na Ficha da refeição, contraste ajustado (`onSurfaceVariant` e `outline` no tema claro), `labelSmall` em 12 sp, `LingoTopBar` reutilizável e respeito ampliado a movimento reduzido.
- **Performance, estabilidade e QoL:** correção do crash P0 no diagnóstico após rotação/recriação da Activity (`rememberSaveable`), remoção de consultas e escritas SQLite da main thread (Perfil, Memória, Imersão, Planejamento, Exportação CSV e Palavras Pessoais), 4 índices SQLite idempotentes sem alterar o esquema v4, preservação de estado entre abas (`saveState`/`restoreState`), `imePadding()` + ocultação da barra inferior com teclado aberto + `ImeAction` nos campos, preservação de rascunho no `MealEditor`, bloqueio de toque duplo no `StudyScreen`, `StartBubble` sem recomposição contínua, proteção contra sobrescrita silenciosa de sessão ativa e ciclo de vida seguro do `VoiceRecorder` / `SpeechControls` (parada em `ON_STOP`, sem `join(1500)` na main thread, limite de 120 s e liberação imediata de `MediaPlayer`).
- **Integridade, backup e motor nutricional:** validação de `extendedTotals`, `planner_week_template` e chaves `chest:YYYY-MM-DD` na restauração de backup, alinhamento de limite de campo `TEXT` entre exportação e importação, conversões em `BigDecimal` exato (`0,29 × 100 = 29,0 g`), preservação de composição na adição rápida após edição de rótulo, correção do rendimento automático com alternativas exclusivas, `adjustIngredientMass(0)` sem exceção, favoritos de porção sem colisão, leitura transacional de `settleStreak()`, widget alimentar somente leitura (`existingDay`) e preservação de lembretes pendentes na recriação da Activity.

## 1.4.1

- Destaques de primeiro contato e consulta de tradução durante a atividade. O glossário offline inclui 2.656 entradas, das quais 201 são expressões. Uma consulta não altera XP, resposta ou avaliação FSRS.
- Estudo personalizado, prática livre, central de dificuldades e indicadores por idioma. Cartões vinculados e palavras recentes podem orientar a seleção de exercícios.
- Cardápio em Hoje, confirmação rápida e ajustes antes de registrar. Detalhes nutricionais ficam sob demanda.
- Missões educacionais, seis acessórios desbloqueáveis e proteção contra resgate duplicado. Três widgets e quatro categorias de lembretes com horário silencioso.
- Esquema SQLite 4 e backup v3 com leitura dos formatos v1 e v2. Histórico anterior de palavras derivado apenas de apresentações demonstráveis.

## 1.4

- Missões do dia: três por dia, sempre misturando idioma e alimentação, com progresso calculado do que você já registra. Completar as três abre um baú animado (+15 XP de bônus e 1 protetor de sequência).
- Protetor de sequência: até 2 guardados; cobre automaticamente um dia sem estudo (nunca o dia de hoje). Dias protegidos aparecem com floco de gelo no calendário.
- Lembretes de estudo e de refeições com horário ajustável no Perfil, só quando ainda falta algo no dia. Tocar na notificação abre a aba certa.
- Gráficos da semana: XP por dia com linha da meta (Perfil) e calorias planejadas × consumidas (Alimentação).
- Widget para a tela inicial com sequência, meta do dia, missões e próxima refeição.
- Novas bibliotecas: Glance 1.1.1 (widget), WorkManager 2.10.0 (lembretes) e Vico 2.0.1 (gráficos). Nova permissão: notificações (pedida só ao ligar um lembrete). Sem internet, sem mudança de esquema; tudo novo fica em `learn_pref`.

## 1.3.2

- Visual inspirado em apps de idiomas gamificados: fundo branco, verde vivo como cor de ação, botões e blocos com relevo 3D que afundam ao toque, cores por unidade e tema escuro revisado.
- Trilha em zigue-zague com faixas coloridas por unidade, nó atual com balão "Começar/Continuar" e cartão de lição ao tocar no nó.
- Lição em tela cheia (sem barra inferior): barra de progresso, contador de acertos seguidos, botão "Conferir" fixo e painel de resposta verde/vermelho que sobe da base com o cachorrinho.
- Organizar frase com linhas de resposta, associar pares em blocos, alto-falantes azuis para ouvir normal e devagar.
- Tela de conclusão com confete, XP ganho, precisão, meta do dia e sequência da semana.
- Meta diária de XP (10/20/30/50), anel de meta e chama de sequência no topo de Início e Idiomas. Sons curtos sintetizados e vibração em acertos, erros e conclusão; os sons podem ser desligados no Perfil.
- Perfil com estatísticas (sequência, XP total, lições, XP de hoje) e escolha de tema em blocos.
- Sem vidas ou punição. Regras de correção, XP (5 por acerto + 10 por lição), banco e backup inalterados; as novas preferências ficam na tabela `learn_pref`.

## 1.3.1

- Idiomas com trilha central sinuosa, nós maiores e detalhes da lição sob toque.
- Alimentação com refeições à frente, registro rápido e detalhes nutricionais em uma tela própria.
- Tipografia arredondada e refinamento das poses e microanimações do mascote.

## 1.3

- Identidade ameixa e âmbar, tema escuro, botões com profundidade e cachorrinho vetorial com dez poses.
- Trilha de idiomas em capítulos conectados, lição em andamento em destaque, feedback pedagógico e celebração de conclusão.
- Início com retomada, revisão programada e cardápio do dia. Navegação inferior com quatro ícones próprios.
- Cardápio com resumo compacto, nutrientes expansíveis e refinamentos em porções, planejamento, compras e histórico.

## 1.2

- Expansão curricular para 100 lições de inglês e 50 de espanhol (1.864 exercícios), 24 histórias, 30 diálogos, 45 notas gramaticais, 40 sessões auditivas, 60 atividades de fala e 1.183 cartões no vocabulário FSRS-6.
- Motor de correção pedagógica determinístico (`PedagogicalGrader`) com 6 vereditos e 13 categorias de erro, 8 novas modalidades de exercício, teste diagnóstico opcional e Central de Imersão.
- Substituição dos 124 WAVs robóticos por 1.093 áudios neurais Kokoro-82M em AAC-LC M4A, normalizados e sem clipping.
- Speaking Lab 100% offline com gravação privada (`RECORD_AUDIO` sob demanda), reprodução, comparação palavra por palavra sem notas fictícias e suporte experimental isolado a reconhecimento local.
- Nutrition Engine 3.0 com 10 nutrientes estendidos (sódio, açúcares totais/adicionados, saturadas, cálcio, ferro, potássio, magnésio, vitaminas C e B12), 146 medidas caseiras verificadas (IBGE POF 2008-2009 e referência de água USDA), calibração pessoal, edição rápida inline, comparação lado a lado, modelos semanais e exportação CSV via SAF.
- Design System 2.0 (temas claro e escuro), otimizações de busca/vocabulário/scroll e migração não destrutiva do banco v2 para v3 com compatibilidade de backup v1 e v2.

## 1.1

- Expansão das trilhas, histórias, diálogos, caderno gramatical e áudio para escuta e ditado.
- Dicionário pessoal, flashcards e repetição espaçada FSRS.
- Cadastro de alimentos e receitas, fichas de preparo, semana alimentar, despensa, compras e histórico.
- Backup local e migração do banco v1 para v2.

## 1.0

- Trilhas offline de inglês e espanhol em português, com 96 exercícios, revisão e prática livre.
- Cardápio por data, catálogo de alimentos e refeições, edição, cálculos, consumo e histórico locais.
- Tema claro e escuro, importação opcional de rótulos e referências nutricionais informadas pelo usuário.
