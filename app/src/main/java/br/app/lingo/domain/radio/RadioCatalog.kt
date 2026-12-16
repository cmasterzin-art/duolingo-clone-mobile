package br.app.lingo.domain.radio

enum class RadioShow(
    val title: String,
    val subtitlePt: String,
    val defaultCourseId: String,
    val isFictionalNews: Boolean = false
) {
    MORNING_WITH_LINGO("Morning with Lingo", "Cotidiano, hábitos e rotina", "en"),
    LINGO_NEWS("Lingo News", "Boletim fictício educativo e informativos", "en", isFictionalNews = true),
    AROUND_THE_WORLD("Around the World", "Viagens, cidades e culturas", "en"),
    CAMPUS_LIFE("Campus Life", "Faculdade, estudos e projetos", "en"),
    EVERYDAY_ENGLISH("Everyday English", "Situações comunicativas reais", "en"),
    HISTORIAS_DE_LINGO("Historias de Lingo", "Podcasts e relatos em espanhol", "es")
}

enum class RadioQuestionType(val labelPt: String) {
    GLOBAL("Compreensão global"),
    SPECIFIC("Informação específica"),
    VOCABULARY("Vocabulário em contexto")
}

data class RadioHost(
    val name: String,
    val rolePt: String,
    val pitch: Float = 1.0f,
    val rateDelta: Float = 0.0f
)

data class RadioSegment(
    val id: String,
    val speaker: String,
    val text: String,
    val translationPt: String,
    val estimatedDurationMs: Long
)

data class RadioVocab(
    val term: String,
    val translationPt: String,
    val contextExample: String
)

data class RadioQuestion(
    val id: String,
    val type: RadioQuestionType,
    val promptPt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanationPt: String
)

data class RadioEpisode(
    val id: String,
    val show: RadioShow,
    val courseId: String,
    val level: String,
    val title: String,
    val titlePt: String,
    val summaryPt: String,
    val themeTag: String,
    val estimatedMinutes: Int,
    val isFictionalNews: Boolean = show.isFictionalNews,
    val hosts: List<RadioHost>,
    val segments: List<RadioSegment>,
    val vocabulary: List<RadioVocab>,
    val questions: List<RadioQuestion>
) {
    val totalEstimatedDurationMs: Long
        get() = segments.sumOf { it.estimatedDurationMs }

    val fullTranscript: String
        get() = segments.joinToString("\n") { "${it.speaker}: ${it.text}" }
}

private fun seg(id: String, speaker: String, text: String, pt: String, ms: Long = 0L): RadioSegment {
    val words = text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    val estimated = if (ms > 0L) ms else (words * 420L).coerceIn(2800L, 18000L)
    return RadioSegment(id = id, speaker = speaker, text = text, translationPt = pt, estimatedDurationMs = estimated)
}

object RadioCatalog {

    private val clara = RadioHost("Clara", "Apresentadora", pitch = 1.08f, rateDelta = 0.0f)
    private val daniel = RadioHost("Daniel", "Coapresentador", pitch = 0.90f, rateDelta = -0.02f)
    private val maya = RadioHost("Maya", "Repórter", pitch = 1.12f, rateDelta = 0.02f)
    private val leo = RadioHost("Leo", "Estudante", pitch = 0.94f, rateDelta = 0.0f)
    private val sofia = RadioHost("Sofía", "Locutora", pitch = 1.06f, rateDelta = -0.02f)
    private val mateo = RadioHost("Mateo", "Convidado", pitch = 0.88f, rateDelta = -0.03f)

    val episodes: List<RadioEpisode> = listOf(
        // ==================== 1. MORNING WITH LINGO (EN — 4 episodes) ====================
        RadioEpisode(
            id = "radio-en-morning-01",
            show = RadioShow.MORNING_WITH_LINGO,
            courseId = "en",
            level = "A1",
            title = "A Calm Monday Morning",
            titlePt = "Uma segunda-feira tranquila",
            summaryPt = "Clara e Daniel conversam sobre acordar cedo, preparar café e organizar o dia.",
            themeTag = "routine",
            estimatedMinutes = 2,
            hosts = listOf(clara, daniel),
            segments = listOf(
                seg("s1", "Clara", "Good morning, everyone! Welcome to Morning with Lingo. Today we are talking about calm Monday routines.", "Bom dia a todos! Bem-vindos ao Morning with Lingo. Hoje falamos sobre rotinas tranquilas de segunda-feira."),
                seg("s2", "Daniel", "I usually wake up at six thirty. First, I open the window and drink a large glass of water.", "Eu geralmente acordo às seis e meia. Primeiro, abro a janela e bebo um copo grande de água."),
                seg("s3", "Clara", "That sounds healthy! Do you check your phone right away, or do you wait?", "Isso parece saudável! Você olha o celular imediatamente ou espera?"),
                seg("s4", "Daniel", "I wait twenty minutes. I make black coffee, toast some bread, and write three simple goals for the day.", "Eu espero vinte minutos. Faço café preto, torro um pão e escrevo três metas simples para o dia."),
                seg("s5", "Clara", "Three goals is realistic. When I write ten tasks, I feel tired before nine o'clock!", "Três metas é realista. Quando escrevo dez tarefas, me sinto cansada antes das nove horas!"),
                seg("s6", "Daniel", "Exactly. Start small, breathe, and enjoy your morning.", "Exatamente. Comece pequeno, respire e aproveite sua manhã.")
            ),
            vocabulary = listOf(
                RadioVocab("wake up", "acordar", "I usually wake up at six thirty."),
                RadioVocab("right away", "imediatamente", "Do you check your phone right away?"),
                RadioVocab("simple goals", "metas simples", "I write three simple goals for the day.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Qual é o tema principal deste episódio?",
                    listOf("Como organizar uma rotina matinal tranquila", "Como cozinhar um jantar especial", "Como comprar um celular novo"), 0,
                    "Clara e Daniel compartilham hábitos simples para começar a segunda-feira com calma."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "O que Daniel faz antes de olhar o celular?",
                    listOf("Corre no parque por uma hora", "Espera vinte minutos, faz café e escreve três metas", "Assiste a um filme completo"), 1,
                    "Daniel explica que espera 20 minutos, prepara café preto, torra pão e anota três metas."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "No diálogo, a expressão \"right away\" significa:",
                    listOf("imediatamente", "à direita da porta", "no fim da semana"), 0,
                    "\"Right away\" indica fazer algo na mesma hora, imediatamente.")
            )
        ),
        RadioEpisode(
            id = "radio-en-morning-02",
            show = RadioShow.MORNING_WITH_LINGO,
            courseId = "en",
            level = "A1",
            title = "Coffee Shop Habits",
            titlePt = "Hábitos na cafeteria",
            summaryPt = "Os apresentadores comentam bebidas favoritas e como fazer pedidos educados na cafeteria.",
            themeTag = "cafe",
            estimatedMinutes = 2,
            hosts = listOf(clara, daniel),
            segments = listOf(
                seg("s1", "Clara", "Welcome back! Today we are recording near our favorite corner coffee shop.", "Bem-vindos de volta! Hoje estamos gravando perto da nossa cafeteria favorita da esquina."),
                seg("s2", "Daniel", "I love the smell of fresh bread here. I always order an iced latte with oat milk.", "Eu amo o cheiro de pão fresco aqui. Eu sempre peço um latte gelado com leite de aveia."),
                seg("s3", "Clara", "And I prefer hot green tea and a cheese croissant. Remember, adding \"please\" and \"could I have\" makes your order polite.", "E eu prefiro chá verde quente e um croissant de queijo. Lembre-se: usar \"please\" e \"could I have\" deixa seu pedido educado."),
                seg("s4", "Daniel", "Yes! Sometimes the barista asks, \"For here or to go?\" If you stay at a table, say \"For here, please.\"", "Sim! Às vezes o barista pergunta: \"Para comer aqui ou para viagem?\" Se você ficar numa mesa, diga \"For here, please.\""),
                seg("s5", "Clara", "If you are walking to work, just say \"To go, please.\" Simple and natural!", "Se você estiver indo para o trabalho, basta dizer \"To go, please.\" Simples e natural!")
            ),
            vocabulary = listOf(
                RadioVocab("for here", "para consumir aqui", "If you stay at a table, say 'For here, please.'"),
                RadioVocab("to go", "para viagem / levar", "Just say 'To go, please.'"),
                RadioVocab("oat milk", "leite de aveia", "I always order an iced latte with oat milk.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Sobre o que os apresentadores conversam?",
                    listOf("Pedidos e hábitos comuns em uma cafeteria", "Como plantar café em casa", "Como consertar uma cafeteira"), 0,
                    "O episódio ensina pedidos educados e expressões usadas em cafeterias."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "O que Clara prefere pedir?",
                    listOf("Café gelado com açúcar", "Chá verde quente e croissant de queijo", "Suco de laranja e bolo"), 1,
                    "Clara diz claramente: \"I prefer hot green tea and a cheese croissant.\""),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "Quando o barista pergunta \"For here or to go?\", \"to go\" quer dizer:",
                    listOf("para levar", "para esquentar", "para dividir"), 0,
                    "\"To go\" significa que o pedido é para viagem/levar.")
            )
        ),
        RadioEpisode(
            id = "radio-en-morning-03",
            show = RadioShow.MORNING_WITH_LINGO,
            courseId = "en",
            level = "A2",
            title = "Rainy Day Plans",
            titlePt = "Planos para um dia chuvoso",
            summaryPt = "Quando a chuva muda os planos ao ar livre, Clara e Daniel sugerem alternativas.",
            themeTag = "weather",
            estimatedMinutes = 2,
            hosts = listOf(clara, daniel),
            segments = listOf(
                seg("s1", "Clara", "Look outside the studio window! It started raining heavily ten minutes ago.", "Olhe pela janela do estúdio! Começou a chover forte há dez minutos."),
                seg("s2", "Daniel", "I was planning to ride my bike in the park after work, so now I need a backup plan.", "Eu estava planejando andar de bicicleta no parque depois do trabalho, então agora preciso de um plano B."),
                seg("s3", "Clara", "When it rains, I like visiting the public library or cooking vegetable soup at home.", "Quando chove, eu gosto de visitar a biblioteca pública ou fazer sopa de legumes em casa."),
                seg("s4", "Daniel", "Vegetable soup sounds wonderful. I might also finish the novel I borrowed last week.", "Sopa de legumes parece maravilhoso. Eu talvez também termine o romance que peguei emprestado na semana passada."),
                seg("s5", "Clara", "Do not forget your umbrella before you leave! The forecast says the rain will continue until evening.", "Não esqueça seu guarda-chuva antes de sair! A previsão diz que a chuva vai continuar até a noite.")
            ),
            vocabulary = listOf(
                RadioVocab("backup plan", "plano B / alternativa", "Now I need a backup plan."),
                RadioVocab("borrowed", "peguei emprestado", "The novel I borrowed last week."),
                RadioVocab("forecast", "previsão do tempo", "The forecast says the rain will continue.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Por que Daniel precisa mudar seus planos?",
                    listOf("Porque começou a chover forte", "Porque a biblioteca fechou", "Porque ele perdeu a bicicleta"), 0,
                    "A chuva forte impede o passeio de bicicleta que Daniel havia planejado."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Até quando a previsão indica que vai chover?",
                    listOf("Até o meio-dia", "Até a noite", "Até a próxima sexta-feira"), 1,
                    "Clara informa que \"the rain will continue until evening\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "O que significa \"backup plan\" neste contexto?",
                    listOf("Plano alternativo", "Previsão meteorológica", "Horário de ônibus"), 0,
                    "\"Backup plan\" é um plano reserva ou plano B.")
            )
        ),
        RadioEpisode(
            id = "radio-en-morning-04",
            show = RadioShow.MORNING_WITH_LINGO,
            courseId = "en",
            level = "A2",
            title = "Weekend Grocery List",
            titlePt = "Lista de mercado do fim de semana",
            summaryPt = "Como planejar compras de supermercado sem esquecer itens essenciais.",
            themeTag = "shopping",
            estimatedMinutes = 2,
            hosts = listOf(clara, daniel),
            segments = listOf(
                seg("s1", "Daniel", "Saturday morning is my favorite time to visit the neighborhood market. The fruit is fresh and the aisles are quiet.", "Sábado de manhã é meu horário favorito para ir ao mercado do bairro. As frutas estão frescas e os corredores ficam tranquilos."),
                seg("s2", "Clara", "Do you always bring a shopping list? Whenever I go without a list, I buy snacks and forget rice!", "Você sempre leva uma lista de compras? Sempre que vou sem lista, compro lanches e esqueço o arroz!"),
                seg("s3", "Daniel", "I group my list by section: produce, dairy, grains, and bakery. It saves at least fifteen minutes.", "Eu agrupo minha lista por seção: hortifrúti, laticínios, grãos e padaria. Economiza pelo menos quinze minutos."),
                seg("s4", "Clara", "Smart idea! And I always keep two reusable bags near the front door so I never forget them.", "Ideia inteligente! E eu sempre deixo duas sacolas reutilizáveis perto da porta da frente para nunca esquecê-las."),
                seg("s5", "Daniel", "Prepared, fast, and less plastic. That is a great weekend habit.", "Preparado, rápido e com menos plástico. Esse é um ótimo hábito de fim de semana.")
            ),
            vocabulary = listOf(
                RadioVocab("aisles", "corredores (de mercado)", "The aisles are quiet."),
                RadioVocab("produce", "hortifrúti / frutas e verduras", "I group my list by section: produce, dairy..."),
                RadioVocab("reusable bags", "sacolas reutilizáveis", "I keep two reusable bags near the front door.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Qual hábito principal Daniel e Clara discutem?",
                    listOf("Organizar compras de mercado de forma prática", "Abrir uma padaria no bairro", "Cozinhar para uma festa de aniversário"), 0,
                    "Eles compartilham dicas práticas para fazer compras de supermercado."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Como Daniel organiza sua lista de compras?",
                    listOf("Por ordem alfabética", "Por seções do mercado", "Por preço do menor ao maior"), 1,
                    "Daniel agrupa por seção: produce, dairy, grains e bakery."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "No supermercado, \"produce\" refere-se a:",
                    listOf("frutas, legumes e verduras", "produtos de limpeza", "bebidas geladas"), 0,
                    "Em inglês, a seção \"produce\" reúne hortifrúti frescos.")
            )
        ),

        // ==================== 2. LINGO NEWS (EN — 3 episodes, clearly marked fictional) ====================
        RadioEpisode(
            id = "radio-en-news-01",
            show = RadioShow.LINGO_NEWS,
            courseId = "en",
            level = "A1",
            title = "Fictional Bulletin: New Bike Lane Opens",
            titlePt = "Boletim fictício: Nova ciclovia inaugurada",
            summaryPt = "Notícia fictícia educativa sobre a abertura de uma ciclovia ligando o parque ao centro.",
            themeTag = "city",
            estimatedMinutes = 2,
            isFictionalNews = true,
            hosts = listOf(maya),
            segments = listOf(
                seg("s1", "Maya", "Hello from Lingo News, our fictional educational bulletin! Today's top story is about greener transportation in Riverside.", "Olá do Lingo News, nosso boletim fictício educativo! A principal história de hoje é sobre transporte mais verde em Riverside."),
                seg("s2", "Maya", "This morning, the city opened a new five-kilometer bike lane between Central Park and the main train station.", "Nesta manhã, a cidade inaugurou uma nova ciclovia de cinco quilômetros entre o Parque Central e a estação principal de trem."),
                seg("s3", "Maya", "Local commuters say the route is safer because it has clear green paint, bright lights, and separate traffic signals.", "Moradores locais dizem que o trajeto é mais seguro porque tem pintura verde clara, boa iluminação e semáforos separados."),
                seg("s4", "Maya", "Free bike repair stands were also installed near the library and the river bridge.", "Estações gratuitas de reparo de bicicletas também foram instaladas perto da biblioteca e da ponte do rio."),
                seg("s5", "Maya", "That is our fictional news update for today. Stay curious and keep listening!", "Essa é nossa atualização fictícia de hoje. Continue curioso e siga ouvindo!")
            ),
            vocabulary = listOf(
                RadioVocab("bike lane", "ciclovia", "The city opened a new five-kilometer bike lane."),
                RadioVocab("commuters", "pessoas que se deslocam diariamente", "Local commuters say the route is safer."),
                RadioVocab("repair stands", "estações de reparo", "Free bike repair stands were installed.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Sobre o que trata o boletim fictício?",
                    listOf("A inauguração de uma ciclovia em Riverside", "O fechamento da estação de trem", "Um festival de música no rio"), 0,
                    "A notícia educativa descreve a nova ciclovia de 5 km em Riverside."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Onde foram instaladas as estações gratuitas de reparo?",
                    listOf("Perto do aeroporto e do estádio", "Perto da biblioteca e da ponte do rio", "Dentro da estação de trem"), 1,
                    "Maya informa que ficaram perto da biblioteca e da ponte do rio."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "Quem são os \"commuters\" mencionados na notícia?",
                    listOf("Pessoas que fazem deslocamento diário na cidade", "Turistas de outros países", "Construtores da ponte"), 0,
                    "\"Commuters\" são pessoas que viajam diariamente entre casa e trabalho ou estudo.")
            )
        ),
        RadioEpisode(
            id = "radio-en-news-02",
            show = RadioShow.LINGO_NEWS,
            courseId = "en",
            level = "A2",
            title = "Fictional Bulletin: Community Library Night",
            titlePt = "Boletim fictício: Noite na biblioteca comunitária",
            summaryPt = "Notícia fictícia educativa sobre horário estendido e clubes de leitura gratuitos.",
            themeTag = "campus",
            estimatedMinutes = 2,
            isFictionalNews = true,
            hosts = listOf(maya, daniel),
            segments = listOf(
                seg("s1", "Maya", "Welcome to Lingo News, a fictional practice broadcast. Starting next month, the Oakwood Community Library will stay open until nine p.m. on Thursdays.", "Bem-vindos ao Lingo News, uma transmissão fictícia para prática. A partir do mês que vem, a Biblioteca Comunitária de Oakwood ficará aberta até as 21h às quintas."),
                seg("s2", "Daniel", "That is great news for students and evening workers! Will there be special activities too?", "Essa é uma ótima notícia para estudantes e trabalhadores noturnos! Haverá atividades especiais também?"),
                seg("s3", "Maya", "Yes. Volunteers are organizing a free book club, a quiet study room, and a beginner language exchange table.", "Sim. Voluntários estão organizando um clube do livro gratuito, uma sala silenciosa de estudo e uma mesa de intercâmbio de idiomas para iniciantes."),
                seg("s4", "Daniel", "Visitors only need a free library card to borrow books or reserve a reading desk.", "Os visitantes precisam apenas de um cartão gratuito da biblioteca para pegar livros ou reservar uma mesa de leitura."),
                seg("s5", "Maya", "Thank you for tuning in to our fictional Lingo News report.", "Obrigado por sintonizar nosso boletim fictício do Lingo News.")
            ),
            vocabulary = listOf(
                RadioVocab("stay open", "permanecer aberto", "The library will stay open until nine p.m."),
                RadioVocab("language exchange", "intercâmbio de idiomas", "A beginner language exchange table."),
                RadioVocab("tuning in", "sintonizar / ouvir", "Thank you for tuning in.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Qual é a novidade anunciada no boletim fictício?",
                    listOf("A biblioteca vai abrir até mais tarde às quintas com novas atividades", "A biblioteca vai cobrar ingresso aos sábados", "A biblioteca será demolida"), 0,
                    "A biblioteca de Oakwood estenderá o horário às quintas com atividades gratuitas."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "O que é necessário para pegar livros emprestados?",
                    listOf("Pagar uma mensalidade", "Ter um cartão gratuito da biblioteca", "Ser estudante universitário"), 1,
                    "Daniel explica que basta um cartão gratuito da biblioteca."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "Na despedida, \"tuning in\" significa:",
                    listOf("sintonizar / acompanhar o programa", "afinar um instrumento", "fechar o aplicativo"), 0,
                    "\"Tune in\" é a expressão clássica de rádio para sintonizar e ouvir.")
            )
        ),
        RadioEpisode(
            id = "radio-en-news-03",
            show = RadioShow.LINGO_NEWS,
            courseId = "en",
            level = "A2",
            title = "Fictional Bulletin: Rooftop Urban Garden",
            titlePt = "Boletim fictício: Horta urbana no terraço",
            summaryPt = "Notícia fictícia educativa sobre moradores que transformaram um terraço em horta comunitária.",
            themeTag = "health",
            estimatedMinutes = 2,
            isFictionalNews = true,
            hosts = listOf(maya),
            segments = listOf(
                seg("s1", "Maya", "This is Lingo News, our fictional educational newsroom. Residents in Greenview have turned an empty school rooftop into a lively vegetable garden.", "Aqui é o Lingo News, nossa redação fictícia educativa. Moradores em Greenview transformaram o terraço vazio de uma escola em uma horta vibrante."),
                seg("s2", "Maya", "Over forty neighbors planted tomatoes, basil, lettuce, and carrots in wooden boxes.", "Mais de quarenta vizinhos plantaram tomates, manjericão, alface e cenouras em caixas de madeira."),
                seg("s3", "Maya", "Every Sunday morning, families water the plants together and share fresh herbs with the local kitchen.", "Todo domingo de manhã, famílias regam as plantas juntas e compartilham ervas frescas com a cozinha local."),
                seg("s4", "Maya", "Teachers also use the rooftop for short science lessons about soil, sunlight, and healthy food.", "Professores também usam o terraço para aulas curtas de ciências sobre solo, luz solar e alimentação saudável."),
                seg("s5", "Maya", "That wraps up today's fictional story from Greenview.", "Isso encerra a história fictícia de hoje vinda de Greenview.")
            ),
            vocabulary = listOf(
                RadioVocab("rooftop", "terraço / cobertura", "An empty school rooftop."),
                RadioVocab("fresh herbs", "ervas frescas", "Share fresh herbs with the local kitchen."),
                RadioVocab("wraps up", "encerra / conclui", "That wraps up today's fictional story.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "O que os moradores de Greenview fizeram?",
                    listOf("Criaram uma horta comunitária no terraço de uma escola", "Construíram um estacionamento", "Abriram um restaurante de luxo"), 0,
                    "Mais de quarenta vizinhos transformaram o terraço em uma horta urbana."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Quando as famílias se reúnem para regar as plantas?",
                    listOf("Todas as segundas à noite", "Todo domingo de manhã", "Uma vez por mês"), 1,
                    "O texto menciona: \"Every Sunday morning, families water the plants together\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "O phrasal verb \"wraps up\" significa:",
                    listOf("encerra / finaliza", "embrulha um presente", "começa rapidamente"), 0,
                    "Em telejornais e podcasts, \"wrap up\" significa encerrar o programa.")
            )
        ),

        // ==================== 3. AROUND THE WORLD (EN — 3 episodes) ====================
        RadioEpisode(
            id = "radio-en-world-01",
            show = RadioShow.AROUND_THE_WORLD,
            courseId = "en",
            level = "A1",
            title = "Checking In at the Airport",
            titlePt = "Fazendo check-in no aeroporto",
            summaryPt = "Frases essenciais para despachar mala, confirmar portão e passar pelo embarque.",
            themeTag = "travel",
            estimatedMinutes = 2,
            hosts = listOf(clara, daniel),
            segments = listOf(
                seg("s1", "Clara", "Welcome to Around the World! Today we are practicing useful English for your first international flight.", "Bem-vindos ao Around the World! Hoje praticamos inglês útil para seu primeiro voo internacional."),
                seg("s2", "Daniel", "At the check-in desk, the agent usually asks for your passport and booking confirmation.", "No balcão de check-in, o atendente geralmente pede seu passaporte e a confirmação da reserva."),
                seg("s3", "Clara", "You might also hear: \"Would you like a window seat or an aisle seat?\" I always pick a window seat.", "Você também pode ouvir: \"Prefere assento na janela ou no corredor?\" Eu sempre escolho janela."),
                seg("s4", "Daniel", "Next, check your boarding pass for two important details: your gate number and your boarding time.", "Depois, confira dois detalhes importantes no cartão de embarque: o número do portão e o horário de embarque."),
                seg("s5", "Clara", "Arrive early, keep your passport handy, and enjoy the trip!", "Chegue cedo, mantenha o passaporte à mão e aproveite a viagem!")
            ),
            vocabulary = listOf(
                RadioVocab("boarding pass", "cartão de embarque", "Check your boarding pass for your gate number."),
                RadioVocab("window seat", "assento na janela", "I always pick a window seat."),
                RadioVocab("gate number", "número do portão", "Look for your gate number.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Qual é o objetivo deste episódio?",
                    listOf("Preparar o ouvinte para o check-in e embarque no aeroporto", "Ensinar a pilotar um avião", "Comparar preços de hotéis"), 0,
                    "Clara e Daniel apresentam vocabulário prático de aeroporto."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Quais dois detalhes Daniel recomenda conferir no cartão de embarque?",
                    listOf("Preço da passagem e peso da mala", "Número do portão e horário de embarque", "Nome do piloto e clima"), 1,
                    "Daniel destaca: \"your gate number and your boarding time\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "O que significa \"boarding pass\"?",
                    listOf("Cartão de embarque", "Seguro de viagem", "Passaporte vencido"), 0,
                    "\"Boarding pass\" é o cartão que autoriza o embarque no voo.")
            )
        ),
        RadioEpisode(
            id = "radio-en-world-02",
            show = RadioShow.AROUND_THE_WORLD,
            courseId = "en",
            level = "A2",
            title = "Street Food in Kyoto",
            titlePt = "Comida de rua em Quioto",
            summaryPt = "Uma conversa sobre mercados tradicionais, sabores locais e etiqueta à mesa em viagens.",
            themeTag = "restaurant",
            estimatedMinutes = 2,
            hosts = listOf(clara, maya),
            segments = listOf(
                seg("s1", "Clara", "Today on Around the World, Maya tells us about visiting an evening food market in Kyoto.", "Hoje no Around the World, Maya nos conta sobre visitar um mercado noturno de comida em Quioto."),
                seg("s2", "Maya", "The narrow street was full of warm lanterns and small stalls. You could smell grilled skewers and sweet matcha tea everywhere.", "A rua estreita estava cheia de lanternas quentes e pequenas barracas. Dava para sentir cheiro de espetinhos grelhados e chá matcha doce por toda parte."),
                seg("s3", "Clara", "Was it easy to order without speaking fluent Japanese?", "Foi fácil pedir sem falar japonês fluente?"),
                seg("s4", "Maya", "Very easy! Most stalls had clear pictures and prices, and people appreciated a polite smile and simple greetings.", "Muito fácil! A maioria das barracas tinha fotos claras e preços, e as pessoas apreciavam um sorriso educado e cumprimentos simples."),
                seg("s5", "Clara", "One good travel tip: carry a little cash, because some small stalls do not accept cards.", "Uma boa dica de viagem: leve um pouco de dinheiro em espécie, pois algumas barracas pequenas não aceitam cartão.")
            ),
            vocabulary = listOf(
                RadioVocab("stalls", "barracas / bancas", "Small stalls with clear pictures."),
                RadioVocab("polite smile", "sorriso educado", "People appreciated a polite smile."),
                RadioVocab("cash", "dinheiro em espécie", "Carry a little cash.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Sobre o que Maya relata no episódio?",
                    listOf("Sua experiência em um mercado de comida de rua em Quioto", "Como alugar um carro no Japão", "Um curso de fotografia"), 0,
                    "Maya descreve o ambiente, os aromas e como fazer pedidos no mercado."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Por que Clara sugere levar um pouco de dinheiro em espécie?",
                    listOf("Porque os caixas eletrônicos fecham às 15h", "Porque algumas barracas pequenas não aceitam cartão", "Porque o ônibus não aceita moedas"), 1,
                    "Clara avisa que \"some small stalls do not accept cards\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "No relato, \"stalls\" significa:",
                    listOf("barracas de mercado", "estações de metrô", "quartos de hotel"), 0,
                    "\"Stalls\" são as bancas ou barracas de uma feira ou mercado.")
            )
        ),
        RadioEpisode(
            id = "radio-en-world-03",
            show = RadioShow.AROUND_THE_WORLD,
            courseId = "en",
            level = "A2",
            title = "Trains Across Europe",
            titlePt = "Trens pela Europa",
            summaryPt = "Dicas para ler painéis de plataforma, reservar assentos e viajar de trem entre cidades.",
            themeTag = "travel",
            estimatedMinutes = 2,
            hosts = listOf(daniel, maya),
            segments = listOf(
                seg("s1", "Daniel", "Traveling by train is one of the most relaxing ways to see different cities in one week.", "Viajar de trem é uma das formas mais relaxantes de conhecer cidades diferentes em uma semana."),
                seg("s2", "Maya", "I agree! You arrive right in the city center, and you can watch mountains and small villages from your window.", "Concordo! Você chega bem no centro da cidade e pode observar montanhas e pequenas vilas pela janela."),
                seg("s3", "Daniel", "Just watch the departure board closely. Sometimes the platform number appears only fifteen minutes before departure.", "Apenas observe bem o painel de partidas. Às vezes o número da plataforma só aparece quinze minutos antes da saída."),
                seg("s4", "Maya", "Also check whether your ticket includes a reserved seat or open seating, especially on busy Friday trains.", "Confira também se sua passagem inclui assento reservado ou livre, especialmente em trens movimentados de sexta-feira."),
                seg("s5", "Daniel", "Pack light so it is easy to lift your suitcase onto the overhead rack!", "Leve pouca bagagem para ficar fácil colocar a mala no bagageiro superior!")
            ),
            vocabulary = listOf(
                RadioVocab("departure board", "painel de partidas", "Watch the departure board closely."),
                RadioVocab("platform number", "número da plataforma", "The platform number appears fifteen minutes before."),
                RadioVocab("pack light", "levar pouca bagagem", "Pack light so it is easy to lift your suitcase.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Qual é o assunto central da conversa?",
                    listOf("Vantagens e dicas práticas para viajar de trem", "Como comprar passagens de navio", "História das ferrovias antigas"), 0,
                    "Daniel e Maya dão dicas úteis sobre plataformas, assentos e bagagem."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Por que Daniel recomenda levar pouca bagagem?",
                    listOf("Para economizar no táxi", "Para facilitar colocar a mala no bagageiro superior", "Porque malas grandes são proibidas"), 1,
                    "Ele explica que facilita levantar a mala até o \"overhead rack\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "A expressão \"pack light\" significa:",
                    listOf("viajar com pouca bagagem", "levar uma lanterna", "fazer as malas de manhã"), 0,
                    "\"Pack light\" é arrumar uma mala leve, apenas com o essencial.")
            )
        ),

        // ==================== 4. CAMPUS LIFE (EN — 3 episodes) ====================
        RadioEpisode(
            id = "radio-en-campus-01",
            show = RadioShow.CAMPUS_LIFE,
            courseId = "en",
            level = "A1",
            title = "First Day at University",
            titlePt = "Primeiro dia na universidade",
            summaryPt = "Leo encontra a sala de aula, conhece colegas e descobre onde fica a biblioteca do campus.",
            themeTag = "campus",
            estimatedMinutes = 2,
            hosts = listOf(leo, clara),
            segments = listOf(
                seg("s1", "Leo", "Welcome to Campus Life! Today I remember my very first morning at university.", "Bem-vindos ao Campus Life! Hoje eu relembro minha primeiríssima manhã na universidade."),
                seg("s2", "Clara", "Were you nervous? Big campuses can feel confusing on day one.", "Você ficou nervoso? Campi grandes podem parecer confusos no primeiro dia."),
                seg("s3", "Leo", "A little! I could not find Building B, so I asked another student: \"Excuse me, where is the science building?\"", "Um pouco! Eu não encontrava o Prédio B, então perguntei a outro estudante: \"Com licença, onde fica o prédio de ciências?\""),
                seg("s4", "Clara", "And people are usually happy to help! Did you make any friends in your first class?", "E as pessoas geralmente ficam felizes em ajudar! Você fez amigos na primeira aula?"),
                seg("s5", "Leo", "Yes! I sat next to a classmate from Lisbon, and we had lunch together at the campus cafeteria after class.", "Sim! Sentei ao lado de um colega de Lisboa e almoçamos juntos no refeitório do campus depois da aula.")
            ),
            vocabulary = listOf(
                RadioVocab("building", "prédio / edifício", "Where is the science building?"),
                RadioVocab("classmate", "colega de turma", "I sat next to a classmate from Lisbon."),
                RadioVocab("cafeteria", "refeitório / cantina", "We had lunch at the campus cafeteria.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "O que Leo compartilha neste episódio?",
                    listOf("Como foi seu primeiro dia na universidade", "Como se formar mais rápido", "Como decorar um dormitório"), 0,
                    "Leo conta como encontrou o prédio e conheceu um colega no primeiro dia."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Onde Leo e seu novo colega almoçaram?",
                    listOf("Fora da cidade", "No refeitório do campus", "Na biblioteca"), 1,
                    "Leo diz que almoçaram juntos no \"campus cafeteria\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "O termo \"classmate\" significa:",
                    listOf("colega de turma", "professor titular", "diretor do curso"), 0,
                    "\"Classmate\" é alguém que estuda na mesma sala ou turma que você.")
            )
        ),
        RadioEpisode(
            id = "radio-en-campus-02",
            show = RadioShow.CAMPUS_LIFE,
            courseId = "en",
            level = "A2",
            title = "Study Group Before Finals",
            titlePt = "Grupo de estudos antes das provas",
            summaryPt = "Como organizar um grupo de estudos produtivo sem perder o foco.",
            themeTag = "campus",
            estimatedMinutes = 2,
            hosts = listOf(leo, clara),
            segments = listOf(
                seg("s1", "Clara", "Final exams are two weeks away. Leo, how do you prepare without staying up all night?", "As provas finais são daqui a duas semanas. Leo, como você se prepara sem virar a noite?"),
                seg("s2", "Leo", "I form a small study group with three friends. Each person reviews one chapter and explains the main ideas aloud.", "Eu formo um pequeno grupo de estudo com três amigos. Cada pessoa revisa um capítulo e explica as ideias principais em voz alta."),
                seg("s3", "Clara", "Teaching a topic really shows whether you understand it! How long are your sessions?", "Ensinar um tema realmente mostra se você o entendeu! Quanto tempo duram as sessões?"),
                seg("s4", "Leo", "We study for forty-five minutes, take a ten-minute break, and put our phones in our backpacks.", "Estudamos por quarenta e cinco minutos, fazemos uma pausa de dez minutos e guardamos os celulares nas mochilas."),
                seg("s5", "Clara", "No notifications, clear chapters, and good sleep. That beats cramming every time.", "Sem notificações, capítulos definidos e bom sono. Isso supera estudar tudo em cima da hora sempre.")
            ),
            vocabulary = listOf(
                RadioVocab("staying up all night", "virar a noite acordado", "Prepare without staying up all night."),
                RadioVocab("take a break", "fazer uma pausa", "We take a ten-minute break."),
                RadioVocab("cramming", "estudar tudo em cima da hora", "That beats cramming every time.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Qual estratégia Leo usa para se preparar para as provas?",
                    listOf("Um grupo de estudos estruturado com pausas e sem celulares", "Estudar sozinho de madrugada", "Decorar resumos na hora da prova"), 0,
                    "Leo divide capítulos em um grupo pequeno com ciclos de 45 minutos."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Onde o grupo guarda os celulares durante o estudo?",
                    listOf("Em cima da mesa", "Dentro das mochilas", "Na recepção"), 1,
                    "Ele afirma: \"put our phones in our backpacks\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "No contexto acadêmico, \"cramming\" significa:",
                    listOf("estudar tudo apressadamente em cima da hora", "fazer anotações coloridas", "faltar à aula"), 0,
                    "\"Cramming\" é tentar memorizar muita matéria pouco antes de uma prova.")
            )
        ),
        RadioEpisode(
            id = "radio-en-campus-03",
            show = RadioShow.CAMPUS_LIFE,
            courseId = "en",
            level = "A2",
            title = "Presenting a Group Project",
            titlePt = "Apresentando um trabalho em grupo",
            summaryPt = "Expressões úteis para abrir, conduzir e encerrar uma apresentação oral em inglês.",
            themeTag = "work",
            estimatedMinutes = 2,
            hosts = listOf(leo, maya),
            segments = listOf(
                seg("s1", "Leo", "Speaking in front of a class in another language can feel scary, so simple transition phrases help a lot.", "Falar na frente da turma em outro idioma pode assustar, então frases simples de transição ajudam muito."),
                seg("s2", "Maya", "To open, you can say: \"Good afternoon, everyone. Today our group will present...\"", "Para abrir, você pode dizer: \"Boa tarde a todos. Hoje nosso grupo vai apresentar...\""),
                seg("s3", "Leo", "When it is your partner's turn, try: \"Now I will hand it over to Maya to explain the results.\"", "Quando for a vez da sua colega, tente: \"Agora passo a palavra para Maya explicar os resultados.\""),
                seg("s4", "Maya", "And at the end, smile and say: \"Thank you for listening. Do you have any questions?\"", "E no final, sorria e diga: \"Obrigado por ouvirem. Vocês têm alguma pergunta?\""),
                seg("s5", "Leo", "Practice aloud twice, speak slowly, and look at friendly faces in the room.", "Pratique em voz alta duas vezes, fale devagar e olhe para rostos amigáveis na sala.")
            ),
            vocabulary = listOf(
                RadioVocab("transition phrases", "frases de transição", "Simple transition phrases help a lot."),
                RadioVocab("hand it over to", "passar a palavra para", "Now I will hand it over to Maya."),
                RadioVocab("speak slowly", "falar devagar", "Practice aloud twice and speak slowly.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "O que o episódio ensina?",
                    listOf("Frases práticas para fazer uma apresentação em grupo", "Como formatar gráficos complexos", "Como escrever um livro"), 0,
                    "Leo e Maya ensinam frases de abertura, transição e encerramento."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Quantas vezes Leo recomenda praticar em voz alta?",
                    listOf("Dez vezes", "Duas vezes", "Nenhuma vez"), 1,
                    "Leo sugere: \"Practice aloud twice\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "Em uma apresentação, \"hand it over to Maya\" significa:",
                    listOf("passar a vez / palavra para Maya", "entregar um caderno físico", "encerrar a aula"), 0,
                    "É a expressão natural para passar a fala ao próximo apresentador.")
            )
        ),

        // ==================== 5. EVERYDAY ENGLISH (EN — 3 episodes) ====================
        RadioEpisode(
            id = "radio-en-everyday-01",
            show = RadioShow.EVERYDAY_ENGLISH,
            courseId = "en",
            level = "A1",
            title = "Making a Dinner Reservation",
            titlePt = "Fazendo uma reserva para jantar",
            summaryPt = "Como reservar uma mesa para amigos informando horário, quantidade de pessoas e restrições.",
            themeTag = "restaurant",
            estimatedMinutes = 2,
            hosts = listOf(clara, daniel),
            segments = listOf(
                seg("s1", "Clara", "Welcome to Everyday English! Today we practice booking a table at a restaurant.", "Bem-vindos ao Everyday English! Hoje praticamos como reservar uma mesa em um restaurante."),
                seg("s2", "Daniel", "You only need four pieces of information: the day, the time, the number of people, and your name.", "Você só precisa de quatro informações: o dia, o horário, o número de pessoas e seu nome."),
                seg("s3", "Clara", "For example: \"Hello, I would like to book a table for four people at seven thirty tonight.\"", "Por exemplo: \"Olá, eu gostaria de reservar uma mesa para quatro pessoas às sete e meia hoje à noite.\""),
                seg("s4", "Daniel", "If someone in your group has a food allergy or prefers vegetarian dishes, mention it politely right then.", "Se alguém do grupo tiver alergia alimentar ou preferir pratos vegetarianos, mencione educadamente na hora."),
                seg("s5", "Clara", "Before hanging up, confirm the time once more. Easy and stress-free!", "Antes de desligar, confirme o horário mais uma vez. Fácil e sem estresse!")
            ),
            vocabulary = listOf(
                RadioVocab("book a table", "reservar uma mesa", "I would like to book a table for four."),
                RadioVocab("food allergy", "alergia alimentar", "Mention a food allergy politely."),
                RadioVocab("hanging up", "desligar o telefone", "Confirm the time before hanging up.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Qual situação comunicativa é trabalhada?",
                    listOf("Reservar uma mesa em um restaurante", "Reclamar de uma conta errada", "Pedir entrega em domicílio"), 0,
                    "Clara e Daniel demonstram como fazer uma reserva de forma clara."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Quais quatro informações Daniel diz serem necessárias?",
                    listOf("Dia, horário, número de pessoas e nome", "Endereço, prato, bebida e cartão", "Telefone, e-mail, idade e mesa"), 0,
                    "Ele lista: \"the day, the time, the number of people, and your name\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "O que significa \"hanging up\" em uma ligação?",
                    listOf("Desligar o telefone", "Pendurar um casaco", "Aguardar na linha"), 0,
                    "\"Hang up\" significa encerrar a chamada telefônica.")
            )
        ),
        RadioEpisode(
            id = "radio-en-everyday-02",
            show = RadioShow.EVERYDAY_ENGLISH,
            courseId = "en",
            level = "A2",
            title = "Visiting the Pharmacy",
            titlePt = "Indo à farmácia",
            summaryPt = "Como descrever sintomas simples e pedir orientação ao farmacêutico em inglês.",
            themeTag = "health",
            estimatedMinutes = 2,
            hosts = listOf(clara, daniel),
            segments = listOf(
                seg("s1", "Daniel", "Nobody wants to catch a cold while traveling, but knowing a few pharmacy phrases gives you peace of mind.", "Ninguém quer pegar um resfriado viajando, mas saber algumas frases de farmácia dá tranquilidade."),
                seg("s2", "Clara", "Start by describing your symptom clearly: \"I have a sore throat\" or \"I have a mild headache.\"", "Comece descrevendo o sintoma claramente: \"Estou com dor de garganta\" ou \"Estou com uma dor de cabeça leve.\""),
                seg("s3", "Daniel", "Then ask: \"Could you recommend something for this?\" The pharmacist can explain the dosage.", "Depois pergunte: \"Você poderia recomendar algo para isso?\" O farmacêutico pode explicar a dosagem."),
                seg("s4", "Clara", "Always ask if you should take the medicine with food and whether it makes you sleepy.", "Sempre pergunte se deve tomar o remédio com comida e se ele dá sono."),
                seg("s5", "Daniel", "Clear questions help you stay safe and recover faster.", "Perguntas claras ajudam você a ficar seguro e se recuperar mais rápido.")
            ),
            vocabulary = listOf(
                RadioVocab("sore throat", "dor de garganta", "I have a sore throat."),
                RadioVocab("dosage", "dosagem / posologia", "The pharmacist can explain the dosage."),
                RadioVocab("sleepy", "com sono / sonolento", "Ask whether it makes you sleepy.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Qual é o foco deste episódio?",
                    listOf("Como pedir ajuda e descrever sintomas simples na farmácia", "Como marcar uma cirurgia", "Como estudar medicina"), 0,
                    "Os apresentadores ensinam frases essenciais para atendimento em farmácia."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Que pergunta Clara sugere sempre fazer sobre o medicamento?",
                    listOf("Se ele tem sabor doce", "Se deve ser tomado com comida e se causa sono", "Se é importado"), 1,
                    "Clara recomenda verificar se deve tomar com alimento e se dá sono."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "\"Sore throat\" corresponde em português a:",
                    listOf("dor de garganta", "dor nas costas", "febre alta"), 0,
                    "\"Sore throat\" é o termo padrão para dor de garganta.")
            )
        ),
        RadioEpisode(
            id = "radio-en-everyday-03",
            show = RadioShow.EVERYDAY_ENGLISH,
            courseId = "en",
            level = "A2",
            title = "Inviting a Friend for the Weekend",
            titlePt = "Convidando um amigo para o fim de semana",
            summaryPt = "Formas naturais de fazer um convite, aceitar ou recusar educadamente.",
            themeTag = "friends",
            estimatedMinutes = 2,
            hosts = listOf(clara, leo),
            segments = listOf(
                seg("s1", "Clara", "Inviting someone out does not need complicated grammar. Casual phrases work best with friends!", "Convidar alguém para sair não precisa de gramática complicada. Frases casuais funcionam melhor com amigos!"),
                seg("s2", "Leo", "You can say: \"Are you free on Saturday afternoon? Would you like to grab coffee or see a movie?\"", "Você pode dizer: \"Você está livre no sábado à tarde? Gostaria de tomar um café ou ver um filme?\""),
                seg("s3", "Clara", "To accept warmly, reply: \"That sounds great! What time should we meet?\"", "Para aceitar com simpatia, responda: \"Parece ótimo! Que horas devemos nos encontrar?\""),
                seg("s4", "Leo", "And if you are busy, stay kind: \"I would love to, but I am visiting my family. How about next Sunday?\"", "E se estiver ocupado, seja gentil: \"Eu adoraria, mas vou visitar minha família. Que tal no próximo domingo?\""),
                seg("s5", "Clara", "Suggesting another day shows you truly want to spend time together.", "Sugerir outro dia mostra que você realmente quer passar tempo junto.")
            ),
            vocabulary = listOf(
                RadioVocab("grab coffee", "tomar um café (informal)", "Would you like to grab coffee?"),
                RadioVocab("that sounds great", "parece ótimo", "That sounds great!"),
                RadioVocab("how about", "que tal", "How about next Sunday?")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "O que o episódio ensina a fazer?",
                    listOf("Convidar amigos, aceitar e recusar educadamente", "Escrever um currículo profissional", "Pedir desconto em lojas"), 0,
                    "Clara e Leo mostram formas naturais de convidar e responder convites."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Segundo Clara, o que demonstra interesse ao recusar um convite?",
                    listOf("Não responder à mensagem", "Sugerir outro dia para se encontrar", "Enviar um presente caro"), 1,
                    "Clara destaca que sugerir outro dia mostra vontade genuína de se encontrar."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "No inglês cotidiano, \"grab coffee\" significa:",
                    listOf("tomar um café rapidinho / casualmente", "derrubar café", "comprar grãos de café"), 0,
                    "\"Grab\" nesse uso informal equivale a pegar/tomar algo casualmente.")
            )
        ),

        // ==================== 6. HISTORIAS DE LINGO (ES — 8 episodes) ====================
        RadioEpisode(
            id = "radio-es-historias-01",
            show = RadioShow.HISTORIAS_DE_LINGO,
            courseId = "es",
            level = "A1",
            title = "Una mañana en la cafetería",
            titlePt = "Uma manhã na cafeteria",
            summaryPt = "Sofía e Mateo conversam em espanhol sobre café da manhã e pedidos educados.",
            themeTag = "cafe",
            estimatedMinutes = 2,
            hosts = listOf(sofia, mateo),
            segments = listOf(
                seg("s1", "Sofía", "¡Buenos días! Bienvenidos a Historias de Lingo. Hoy desayunamos juntos en una pequeña cafetería del barrio.", "Bom dia! Bem-vindos ao Historias de Lingo. Hoje tomamos café da manhã juntos em uma pequena cafeteria do bairro."),
                seg("s2", "Mateo", "Me encanta este lugar. Yo siempre pido un café con leche y una tostada con tomate.", "Eu adoro este lugar. Eu sempre peço um café com leite e uma torrada com tomate."),
                seg("s3", "Sofía", "Qué rico. Yo prefiero un té verde y un jugo de naranja natural. Recuerda decir \"por favor\" y \"quisiera\".", "Que delícia. Eu prefiro um chá verde e um suco de laranja natural. Lembre-se de dizer \"por favor\" e \"quisiera\"."),
                seg("s4", "Mateo", "Sí, por ejemplo: \"Quisiera un café con leche, por favor.\" Es muy amable y fácil de recordar.", "Sim, por exemplo: \"Eu gostaria de um café com leite, por favor.\" É muito educado e fácil de lembrar."),
                seg("s5", "Sofía", "Al terminar, simplemente dices: \"La cuenta, por favor.\" ¡Buen provecho!", "Ao terminar, você simplesmente diz: \"A conta, por favor.\" Bom apetite!")
            ),
            vocabulary = listOf(
                RadioVocab("desayunamos", "tomamos café da manhã", "Hoy desayunamos juntos."),
                RadioVocab("quisiera", "eu gostaria", "Quisiera un café con leche, por favor."),
                RadioVocab("la cuenta", "a conta", "La cuenta, por favor.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Onde se passa o episódio em espanhol?",
                    listOf("Em uma pequena cafeteria do bairro", "Em um aeroporto", "Em uma escola de música"), 0,
                    "Sofía e Mateo conversam durante o café da manhã em uma cafeteria."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "O que Mateo sempre pede?",
                    listOf("Chá verde e suco de laranja", "Café com leite e torrada com tomate", "Chocolate quente e bolo"), 1,
                    "Mateo diz: \"Yo siempre pido un café con leche y una tostada con tomate.\""),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "Para pedir a conta educadamente em espanhol, usa-se:",
                    listOf("La cuenta, por favor.", "La carta, por favor.", "La mesa, por favor."), 0,
                    "\"La cuenta\" é a conta; \"la carta\" seria o cardápio.")
            )
        ),
        RadioEpisode(
            id = "radio-es-historias-02",
            show = RadioShow.HISTORIAS_DE_LINGO,
            courseId = "es",
            level = "A1",
            title = "Mi rutina entre semana",
            titlePt = "Minha rotina durante a semana",
            summaryPt = "Sofía descreve horários de trabalho, almoço e caminhada no fim da tarde.",
            themeTag = "routine",
            estimatedMinutes = 2,
            hosts = listOf(sofia),
            segments = listOf(
                seg("s1", "Sofía", "Hola, amigos. Hoy les cuento cómo organizo mi rutina de lunes a viernes.", "Olá, amigos. Hoje conto para vocês como organizo minha rotina de segunda a sexta."),
                seg("s2", "Sofía", "Me despierto a las siete, preparo café y leo las noticias durante quince minutos.", "Acordo às sete, preparo café e leio as notícias durante quinze minutos."),
                seg("s3", "Sofía", "A las ocho y media salgo hacia la oficina en autobús. En el camino escucho podcasts en otro idioma.", "Às oito e meia saio para o escritório de ônibus. No caminho escuto podcasts em outro idioma."),
                seg("s4", "Sofía", "Almuerzo a la una con mis compañeros y vuelvo a casa alrededor de las seis de la tarde.", "Almoço à uma com meus colegas e volto para casa por volta das seis da tarde."),
                seg("s5", "Sofía", "Por la noche camino treinta minutos por el parque para descansar la mente.", "À noite caminho trinta minutos pelo parque para descansar a mente.")
            ),
            vocabulary = listOf(
                RadioVocab("me despierto", "eu acordo", "Me despierto a las siete."),
                RadioVocab("en el camino", "no caminho", "En el camino escucho podcasts."),
                RadioVocab("alrededor de", "por volta de", "Vuelvo a casa alrededor de las seis.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Sobre o que Sofía fala neste episódio?",
                    listOf("Sua rotina diária de segunda a sexta", "Suas férias na praia", "Uma receita de família"), 0,
                    "Sofía narra seus horários e hábitos durante a semana."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "O que Sofía faz no caminho para o escritório?",
                    listOf("Dorme no trem", "Escuta podcasts em outro idioma", "Lê um romance"), 1,
                    "Ela conta: \"En el camino escucho podcasts en otro idioma.\""),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "A expressão \"alrededor de\" indica:",
                    listOf("aproximadamente / por volta de", "exatamente antes", "muito longe de"), 0,
                    "\"Alrededor de las seis\" equivale a \"por volta das seis\".")
            )
        ),
        RadioEpisode(
            id = "radio-es-historias-03",
            show = RadioShow.HISTORIAS_DE_LINGO,
            courseId = "es",
            level = "A1",
            title = "De compras en el mercado",
            titlePt = "Fazendo compras na feira",
            summaryPt = "Mateo compra frutas frescas, pergunta preços e pratica números em espanhol.",
            themeTag = "shopping",
            estimatedMinutes = 2,
            hosts = listOf(mateo, sofia),
            segments = listOf(
                seg("s1", "Mateo", "Los sábados me gusta ir al mercado central para comprar frutas y verduras frescas.", "Aos sábados gosto de ir ao mercado central para comprar frutas e verduras frescas."),
                seg("s2", "Sofía", "¿Qué sueles preguntar cuando llegas a un puesto de fruta?", "O que você costuma perguntar quando chega a uma barraca de frutas?"),
                seg("s3", "Mateo", "Primero saludo y pregunto: \"¿Cuánto cuesta un kilo de manzanas?\" o \"¿Tiene fresas dulces hoy?\"", "Primeiro cumprimento e pergunto: \"Quanto custa um quilo de maçãs?\" ou \"Tem morangos doces hoje?\""),
                seg("s4", "Sofía", "También es muy útil decir \"medio kilo\" o \"una docena\" cuando no necesitas tanta cantidad.", "Também é muito útil dizer \"meio quilo\" ou \"uma dúzia\" quando você não precisa de tanta quantidade."),
                seg("s5", "Mateo", "¡Exacto! Así practicas números reales y apoyas a los vendedores del barrio.", "Exato! Assim você pratica números reais e apoia os vendedores do bairro.")
            ),
            vocabulary = listOf(
                RadioVocab("¿cuánto cuesta?", "quanto custa?", "¿Cuánto cuesta un kilo de manzanas?"),
                RadioVocab("fresas", "morangos", "¿Tiene fresas dulces hoy?"),
                RadioVocab("medio kilo", "meio quilo", "Es útil decir medio kilo.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Qual atividade é praticada no episódio?",
                    listOf("Comprar frutas e perguntar preços no mercado", "Cozinhar paella", "Alugar uma bicicleta"), 0,
                    "Mateo e Sofía revisam expressões úteis para comprar em feiras e mercados."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Em que dia da semana Mateo gosta de ir ao mercado central?",
                    listOf("Às terças-feiras", "Aos sábados", "Aos domingos à noite"), 1,
                    "Mateo começa dizendo: \"Los sábados me gusta ir al mercado central\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "O que são \"fresas\" em português?",
                    listOf("Morangos", "Pêssegos", "Uvas"), 0,
                    "\"Fresas\" (ou \"frutillas\" em alguns países) significa morangos.")
            )
        ),
        RadioEpisode(
            id = "radio-es-historias-04",
            show = RadioShow.HISTORIAS_DE_LINGO,
            courseId = "es",
            level = "A1",
            title = "Un viaje en tren a Toledo",
            titlePt = "Uma viagem de trem a Toledo",
            summaryPt = "Sofía e Mateo relembram um bate-volta de trem com passeio pelo centro histórico.",
            themeTag = "travel",
            estimatedMinutes = 2,
            hosts = listOf(sofia, mateo),
            segments = listOf(
                seg("s1", "Sofía", "El mes pasado tomamos un tren rápido desde Madrid hasta Toledo. El viaje duró solo treinta minutos.", "No mês passado pegamos um trem rápido de Madri até Toledo. A viagem durou apenas trinta minutos."),
                seg("s2", "Mateo", "Caminamos por calles estrechas de piedra, sacamos fotos del río y probamos mazapán artesanal.", "Caminhamos por ruas estreitas de pedra, tiramos fotos do rio e provamos marzipã artesanal."),
                seg("s3", "Sofía", "Lo mejor fue llegar temprano a la estación y comprar los boletos de ida y vuelta juntos.", "O melhor foi chegar cedo à estação e comprar as passagens de ida e volta juntas."),
                seg("s4", "Mateo", "Sí, porque por la tarde muchos turistas regresan a la misma hora y los trenes se llenan.", "Sim, porque à tarde muitos turistas voltam no mesmo horário e os trens ficam cheios."),
                seg("s5", "Sofía", "Un paseo corto, cultural y perfecto para practicar español caminando.", "Um passeio curto, cultural e perfeito para praticar espanhol caminhando.")
            ),
            vocabulary = listOf(
                RadioVocab("calles estrechas", "ruas estreitas", "Caminamos por calles estrechas de piedra."),
                RadioVocab("ida y vuelta", "ida e volta", "Los boletos de ida y vuelta."),
                RadioVocab("se llenan", "ficam cheios / lotam", "Los trenes se llenan por la tarde.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Sobre o que é o relato?",
                    listOf("Um passeio de trem de Madri até Toledo", "Uma mudança definitiva para o exterior", "Um problema no aeroporto"), 0,
                    "Eles relembram um passeio rápido de trem a Toledo."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Quanto tempo durou o trajeto de trem?",
                    listOf("Duas horas", "Trinta minutos", "Quarenta e cinco minutos"), 1,
                    "Sofía informa: \"El viaje duró solo treinta minutos.\""),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "O que significa \"boletos de ida y vuelta\"?",
                    listOf("Passagens de ida e volta", "Ingressos de museu", "Mapas turísticos"), 0,
                    "\"Ida y vuelta\" refere-se ao bilhete que inclui ida e retorno.")
            )
        ),
        RadioEpisode(
            id = "radio-es-historias-05",
            show = RadioShow.HISTORIAS_DE_LINGO,
            courseId = "es",
            level = "A2",
            title = "Boletín ficticio: Feria de libros en la plaza",
            titlePt = "Boletim fictício: Feira de livros na praça",
            summaryPt = "Notícia fictícia educativa em espanhol sobre uma feira comunitária de troca de livros.",
            themeTag = "city",
            estimatedMinutes = 2,
            isFictionalNews = true,
            hosts = listOf(sofia),
            segments = listOf(
                seg("s1", "Sofía", "Bienvenidos a nuestro boletín ficticio educativo de Historias de Lingo. Este domingo se celebra una feria comunitaria de libros en la Plaza del Sol.", "Bem-vindos ao nosso boletim fictício educativo de Historias de Lingo. Neste domingo acontece uma feira comunitária de livros na Plaza del Sol."),
                seg("s2", "Sofía", "Los vecinos pueden traer un libro leído y cambiarlo gratuitamente por otra historia en la mesa de intercambio.", "Os moradores podem trazer um livro lido e trocá-lo gratuitamente por outra história na mesa de troca."),
                seg("s3", "Sofía", "Además, habrá lectura de cuentos para niños a las once y un taller de escritura breve por la tarde.", "Além disso, haverá leitura de contos para crianças às onze e uma oficina de escrita breve à tarde."),
                seg("s4", "Sofía", "La entrada es libre y se recomienda llevar agua y sombrero si hace mucho sol.", "A entrada é gratuita e recomenda-se levar água e chapéu se fizer muito sol."),
                seg("s5", "Sofía", "Hasta aquí nuestro boletín ficticio para practicar tu comprensión auditiva.", "Até aqui nosso boletim fictício para praticar sua compreensão auditiva.")
            ),
            vocabulary = listOf(
                RadioVocab("mesa de intercambio", "mesa de troca", "Cambiarlo en la mesa de intercambio."),
                RadioVocab("taller de escritura", "oficina de escrita", "Un taller de escritura breve."),
                RadioVocab("entrada es libre", "entrada é gratuita", "La entrada es libre.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Qual evento é anunciado no boletim fictício?",
                    listOf("Uma feira comunitária de livros com troca gratuita", "Uma corrida de bicicletas", "Um show de rock"), 0,
                    "A notícia fictícia anuncia uma feira de livros comunitária na praça."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "A que horas ocorre a leitura de contos para crianças?",
                    listOf("Às nove horas", "Às onze horas", "Às cinco da tarde"), 1,
                    "Sofía informa: \"lectura de cuentos para niños a las once\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "\"Taller de escritura\" significa:",
                    listOf("oficina de escrita", "loja de cadernos", "prova de redação"), 0,
                    "Em espanhol, \"taller\" significa oficina ou workshop.")
            )
        ),
        RadioEpisode(
            id = "radio-es-historias-06",
            show = RadioShow.HISTORIAS_DE_LINGO,
            courseId = "es",
            level = "A2",
            title = "Estudiar en la biblioteca",
            titlePt = "Estudar na biblioteca",
            summaryPt = "Mateo conta como mantém a concentração na faculdade e troca dicas com Sofía.",
            themeTag = "campus",
            estimatedMinutes = 2,
            hosts = listOf(mateo, sofia),
            segments = listOf(
                seg("s1", "Mateo", "Cuando tengo un examen importante en la universidad, prefiero estudiar en la biblioteca del segundo piso.", "Quando tenho uma prova importante na universidade, prefiro estudar na biblioteca do segundo andar."),
                seg("s2", "Sofía", "¿Por qué te gusta más que estudiar en casa?", "Por que você gosta mais do que estudar em casa?"),
                seg("s3", "Mateo", "Porque en casa siempre encuentro distracciones: la televisión, la cocina o mensajes en el teléfono.", "Porque em casa sempre encontro distrações: a televisão, a cozinha ou mensagens no telefone."),
                seg("s4", "Sofía", "Buen punto. Yo llevo auriculares, una libreta y una lista corta de temas para repasar en dos horas.", "Bom ponto. Eu levo fones de ouvido, um caderno e uma lista curta de temas para revisar em duas horas."),
                seg("s5", "Mateo", "Dos horas bien enfocadas valen más que toda una tarde sin concentración.", "Duas horas bem focadas valem mais do que uma tarde inteira sem concentração.")
            ),
            vocabulary = listOf(
                RadioVocab("segundo piso", "segundo andar", "La biblioteca del segundo piso."),
                RadioVocab("auriculares", "fones de ouvido", "Yo llevo auriculares y una libreta."),
                RadioVocab("repasar", "revisar / repassar", "Una lista corta de temas para repasar.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Por que Mateo prefere estudar na biblioteca?",
                    listOf("Para evitar as distrações de casa", "Porque não tem mesa em casa", "Porque os amigos o obrigam"), 0,
                    "Ele explica que em casa se distrai com TV, cozinha e celular."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "O que Sofía leva para revisar os conteúdos?",
                    listOf("Fones de ouvido, caderno e lista curta de temas", "Três livros pesados e café", "Um computador de mesa"), 0,
                    "Ela lista: \"auriculares, una libreta y una lista corta de temas\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "O verbo \"repasar\" significa:",
                    listOf("revisar conteúdo", "passar roupa", "desistir da aula"), 0,
                    "Em estudos, \"repasar\" é revisar a matéria.")
            )
        ),
        RadioEpisode(
            id = "radio-es-historias-07",
            show = RadioShow.HISTORIAS_DE_LINGO,
            courseId = "es",
            level = "A2",
            title = "Cena con amigos en casa",
            titlePt = "Jantar com amigos em casa",
            summaryPt = "Organizando um jantar simples em casa, dividindo tarefas e receitas fáceis.",
            themeTag = "friends",
            estimatedMinutes = 2,
            hosts = listOf(sofia, mateo),
            segments = listOf(
                seg("s1", "Sofía", "Este viernes invité a cuatro amigos a cenar en mi apartamento. Queremos cocinar algo sencillo entre todos.", "Nesta sexta convidei quatro amigos para jantar no meu apartamento. Queremos cozinhar algo simples juntos."),
                seg("s2", "Mateo", "¡Qué buena idea! Cuando cada invitado trae un ingrediente, nadie pasa horas solo en la cocina.", "Que boa ideia! Quando cada convidado traz um ingrediente, ninguém passa horas sozinho na cozinha."),
                seg("s3", "Sofía", "Exacto. Yo preparo pasta con salsa de tomate casera, Luis trae ensalada y Ana trae fruta para el postre.", "Exato. Eu preparo massa com molho de tomate caseiro, Luis traz salada e Ana traz fruta para a sobremesa."),
                seg("s4", "Mateo", "No olvides poner música suave y preguntar si alguien prefiere una opción sin gluten o vegetariana.", "Não esqueça de colocar música suave e perguntar se alguém prefere opção sem glúten ou vegetariana."),
                seg("s5", "Sofía", "Todo listo. Cocinar juntos siempre genera las mejores conversaciones.", "Tudo pronto. Cozinhar juntos sempre gera as melhores conversas.")
            ),
            vocabulary = listOf(
                RadioVocab("cenar", "jantar", "Invité a cuatro amigos a cenar."),
                RadioVocab("salsa casera", "molho caseiro", "Pasta con salsa de tomate casera."),
                RadioVocab("postre", "sobremesa", "Ana trae fruta para el postre.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "O que Sofía está organizando para sexta-feira?",
                    listOf("Um jantar colaborativo com amigos em casa", "Uma festa de casamento", "Uma viagem de ônibus"), 0,
                    "Sofía convidou quatro amigos para cozinhar e jantar juntos."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "O que Ana vai levar para o jantar?",
                    listOf("Massa", "Salada", "Fruta para a sobremesa"), 2,
                    "Sofía informa: \"Ana trae fruta para el postre.\""),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "Em espanhol, \"postre\" significa:",
                    listOf("sobremesa", "entrada", "pôster"), 0,
                    "\"Postre\" é o prato doce ou fruta servido ao final da refeição.")
            )
        ),
        RadioEpisode(
            id = "radio-es-historias-08",
            show = RadioShow.HISTORIAS_DE_LINGO,
            courseId = "es",
            level = "A2",
            title = "Consejos para dormir mejor",
            titlePt = "Dicas para dormir melhor",
            summaryPt = "Hábitos simples antes de dormir para descansar bem e ter energia no dia seguinte.",
            themeTag = "health",
            estimatedMinutes = 2,
            hosts = listOf(sofia, mateo),
            segments = listOf(
                seg("s1", "Mateo", "Últimamente intento acostarme a la misma hora todas las noches, incluso los fines de semana.", "Ultimamente tento me deitar no mesmo horário todas as noites, até nos fins de semana."),
                seg("s2", "Sofía", "¿Notaste alguna diferencia en tu energía durante el día?", "Você notou alguma diferença na sua energia durante o dia?"),
                seg("s3", "Mateo", "Muchísima. También apago las pantallas treinta minutos antes de dormir y leo unas páginas en papel.", "Muitíssima. Também desligo as telas trinta minutos antes de dormir e leio algumas páginas em papel."),
                seg("s4", "Sofía", "A mí me ayuda tomar una infusión de manzanilla tibia y bajar la luz del dormitorio.", "Para mim ajuda tomar um chá de camomila morno e diminuir a luz do quarto."),
                seg("s5", "Mateo", "Dormir bien mejora la memoria y hace mucho más fácil aprender un idioma nuevo.", "Dormir bem melhora a memória e deixa muito mais fácil aprender um idioma novo.")
            ),
            vocabulary = listOf(
                RadioVocab("acostarme", "deitar-me para dormir", "Intento acostarme a la misma hora."),
                RadioVocab("pantallas", "telas", "Apago las pantallas treinta minutos antes."),
                RadioVocab("manzanilla", "camomila", "Una infusión de manzanilla tibia.")
            ),
            questions = listOf(
                RadioQuestion("q1", RadioQuestionType.GLOBAL, "Qual é o tema desta conversa?",
                    listOf("Hábitos simples para melhorar a qualidade do sono", "Como escolher um colchão caro", "Receitas de café da manhã"), 0,
                    "Mateo e Sofía trocam hábitos noturnos que ajudam a dormir melhor."),
                RadioQuestion("q2", RadioQuestionType.SPECIFIC, "Quanto tempo antes de dormir Mateo desliga as telas?",
                    listOf("Dez minutos", "Trinta minutos", "Duas horas"), 1,
                    "Mateo conta: \"apago las pantallas treinta minutos antes de dormir\"."),
                RadioQuestion("q3", RadioQuestionType.VOCABULARY, "O que significa \"manzanilla\"?",
                    listOf("Camomila", "Maçã verde", "Hortelã"), 0,
                    "\"Infusión de manzanilla\" é chá de camomila.")
            )
        )
    )

    fun forCourse(courseId: String): List<RadioEpisode> = episodes.filter { it.courseId == courseId }

    fun byShow(show: RadioShow): List<RadioEpisode> = episodes.filter { it.show == show }

    fun byId(id: String): RadioEpisode? = episodes.firstOrNull { it.id == id }

    fun byTheme(themeTag: String, courseId: String? = null): List<RadioEpisode> =
        episodes.filter { it.themeTag == themeTag && (courseId == null || it.courseId == courseId) }
}
