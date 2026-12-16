package br.app.lingo.domain.adventures

/**
 * 16 offline branched communicative adventures (12 English A1-A2 + 4 Spanish A1-A2).
 * Each scenario uses deterministic intent branches, contextual hints, clickable vocabulary,
 * and linguistically reviewed variants.
 */
object AdventureCatalog {

    val scenarios: List<AdventureScenario> = listOf(
        // 1. EN — Cafe (A1)
        AdventureScenario(
            id = "adv-en-cafe",
            courseId = "en",
            level = "A1",
            titlePt = "Café da manhã na cafeteria",
            goalPt = "Pedir uma bebida, escolher um complemento e perguntar o valor.",
            scene = AdventureSceneType.CAFE,
            startNodeId = "n1",
            completionSummaryPt = "Você fez seu pedido, escolheu o complemento e pagou com naturalidade!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Emma",
                    speakerRole = CharacterRole.BARISTA,
                    promptTarget = "Good morning! What would you like to drink today?",
                    promptPt = "Bom dia! O que você gostaria de beber hoje?",
                    contextHintPt = "Peça um café (“I would like a coffee, please.”) ou um chá (“A tea, please.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "coffee",
                            intentLabelPt = "Pedir café",
                            sampleResponse = "I would like a coffee, please.",
                            acceptedResponses = listOf("I'd like a coffee, please.", "A coffee, please.", "Can I have a coffee, please?", "One coffee, please."),
                            intentKeywords = listOf("coffee|espresso|latte"),
                            feedbackPt = "Pedido claro e educado de café!",
                            nextNodeId = "n2_coffee"
                        ),
                        AdventureBranch(
                            id = "tea",
                            intentLabelPt = "Pedir chá",
                            sampleResponse = "I would like a tea, please.",
                            acceptedResponses = listOf("I'd like a tea, please.", "A tea, please.", "Can I have a tea, please?", "One tea, please."),
                            intentKeywords = listOf("tea"),
                            feedbackPt = "Ótimo pedido de chá!",
                            nextNodeId = "n2_tea"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2_coffee",
                    speakerName = "Emma",
                    speakerRole = CharacterRole.BARISTA,
                    promptTarget = "Sure! Would you like milk or sugar with your coffee?",
                    promptPt = "Claro! Você gostaria de leite ou açúcar no seu café?",
                    contextHintPt = "Responda se quer com leite (“With milk, please.”) ou sem açúcar (“No sugar, thanks.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "milk",
                            intentLabelPt = "Com leite",
                            sampleResponse = "With milk, please.",
                            acceptedResponses = listOf("Milk, please.", "Yes, with milk.", "With milk and no sugar."),
                            intentKeywords = listOf("milk"),
                            feedbackPt = "Perfeito! Café com leite anotado.",
                            nextNodeId = "n3_pay"
                        ),
                        AdventureBranch(
                            id = "black",
                            intentLabelPt = "Sem leite / preto",
                            sampleResponse = "No milk, please.",
                            acceptedResponses = listOf("Black coffee, please.", "No sugar, thanks.", "Just black, thanks.", "No, thank you."),
                            intentKeywords = listOf("no|black|without"),
                            feedbackPt = "Entendido! Café puro anotado.",
                            nextNodeId = "n3_pay"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2_tea",
                    speakerName = "Emma",
                    speakerRole = CharacterRole.BARISTA,
                    promptTarget = "Great choice! Hot tea or iced tea?",
                    promptPt = "Ótima escolha! Chá quente ou chá gelado?",
                    contextHintPt = "Escolha quente (“Hot tea, please.”) ou gelado (“Iced tea, please.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "hot",
                            intentLabelPt = "Chá quente",
                            sampleResponse = "Hot tea, please.",
                            acceptedResponses = listOf("Hot, please.", "A hot tea, please."),
                            intentKeywords = listOf("hot"),
                            feedbackPt = "Chá quente escolhido!",
                            nextNodeId = "n3_pay"
                        ),
                        AdventureBranch(
                            id = "iced",
                            intentLabelPt = "Chá gelado",
                            sampleResponse = "Iced tea, please.",
                            acceptedResponses = listOf("Iced, please.", "Cold tea, please.", "An iced tea, please."),
                            intentKeywords = listOf("iced|cold"),
                            feedbackPt = "Chá gelado escolhido!",
                            nextNodeId = "n3_pay"
                        )
                    )
                ),
                AdventureNode(
                    id = "n3_pay",
                    speakerName = "Emma",
                    speakerRole = CharacterRole.BARISTA,
                    promptTarget = "Here is your drink. Anything else?",
                    promptPt = "Aqui está sua bebida. Mais alguma coisa?",
                    contextHintPt = "Pergunte o preço (“How much is it?”) ou agradeça e encerre (“No, thank you. How much is it?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "price",
                            intentLabelPt = "Perguntar o preço",
                            sampleResponse = "How much is it?",
                            acceptedResponses = listOf("No, thank you. How much is it?", "How much does it cost?", "How much is that?"),
                            intentKeywords = listOf("how much|cost|price"),
                            feedbackPt = "Excelente! Emma responde: “It is four dollars. Have a nice day!”",
                            nextNodeId = null
                        ),
                        AdventureBranch(
                            id = "card",
                            intentLabelPt = "Pagar com cartão",
                            sampleResponse = "No, thanks. Can I pay by card?",
                            acceptedResponses = listOf("Can I pay by card?", "By card, please.", "I will pay by card."),
                            intentKeywords = listOf("card|pay"),
                            feedbackPt = "Ótimo! Emma responde: “Of course, tap your card here. Thank you!”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 2. EN — Airport (A1+)
        AdventureScenario(
            id = "adv-en-airport",
            courseId = "en",
            level = "A1+",
            titlePt = "Check-in no aeroporto",
            goalPt = "Apresentar passaporte, escolher assento e confirmar o portão de embarque.",
            scene = AdventureSceneType.AIRPORT,
            startNodeId = "n1",
            completionSummaryPt = "Check-in concluído! Você garantiu seu assento e sabe o portão de embarque.",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Daniel",
                    speakerRole = CharacterRole.AIRPORT_AGENT,
                    promptTarget = "Next in line, please. May I see your passport?",
                    promptPt = "Próximo da fila, por favor. Posso ver seu passaporte?",
                    contextHintPt = "Entregue o passaporte dizendo “Here is my passport.” ou “Yes, here it is.”",
                    branches = listOf(
                        AdventureBranch(
                            id = "passport",
                            intentLabelPt = "Entregar passaporte",
                            sampleResponse = "Here is my passport.",
                            acceptedResponses = listOf("Yes, here is my passport.", "Here you are.", "Sure, here it is."),
                            intentKeywords = listOf("passport|here"),
                            feedbackPt = "Perfeito! Passaporte conferido.",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Daniel",
                    speakerRole = CharacterRole.AIRPORT_AGENT,
                    promptTarget = "Thank you. Would you prefer a window seat or an aisle seat?",
                    promptPt = "Obrigado. Você prefere assento na janela ou no corredor?",
                    contextHintPt = "Escolha janela (“A window seat, please.”) ou corredor (“An aisle seat, please.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "window",
                            intentLabelPt = "Assento na janela",
                            sampleResponse = "A window seat, please.",
                            acceptedResponses = listOf("Window seat, please.", "I prefer a window seat.", "Window, please."),
                            intentKeywords = listOf("window"),
                            feedbackPt = "Assento na janela reservado!",
                            nextNodeId = "n3"
                        ),
                        AdventureBranch(
                            id = "aisle",
                            intentLabelPt = "Assento no corredor",
                            sampleResponse = "An aisle seat, please.",
                            acceptedResponses = listOf("Aisle seat, please.", "I prefer an aisle seat.", "Aisle, please."),
                            intentKeywords = listOf("aisle"),
                            feedbackPt = "Assento no corredor reservado!",
                            nextNodeId = "n3"
                        )
                    )
                ),
                AdventureNode(
                    id = "n3",
                    speakerName = "Daniel",
                    speakerRole = CharacterRole.AIRPORT_AGENT,
                    promptTarget = "Here is your boarding pass. Do you have any questions?",
                    promptPt = "Aqui está seu cartão de embarque. Você tem alguma dúvida?",
                    contextHintPt = "Pergunte qual é o portão (“What gate is it?”) ou o horário de embarque (“What time is boarding?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "gate",
                            intentLabelPt = "Perguntar o portão",
                            sampleResponse = "What gate is my flight?",
                            acceptedResponses = listOf("What gate is it?", "Which gate is it?", "Where is the gate?"),
                            intentKeywords = listOf("gate"),
                            feedbackPt = "Daniel responde: “Gate B8, down the hall to the left. Have a great flight!”",
                            nextNodeId = null
                        ),
                        AdventureBranch(
                            id = "time",
                            intentLabelPt = "Perguntar horário de embarque",
                            sampleResponse = "What time is boarding?",
                            acceptedResponses = listOf("When is boarding?", "What time does boarding start?"),
                            intentKeywords = listOf("time|boarding|when"),
                            feedbackPt = "Daniel responde: “Boarding starts at 5:45 at gate B8. Safe travels!”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 3. EN — Hotel (A1+)
        AdventureScenario(
            id = "adv-en-hotel",
            courseId = "en",
            level = "A1+",
            titlePt = "Chegada ao hotel",
            goalPt = "Confirmar a reserva e pedir informações sobre café da manhã ou Wi-Fi.",
            scene = AdventureSceneType.HOTEL,
            startNodeId = "n1",
            completionSummaryPt = "Check-in no hotel feito com sucesso!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Clara",
                    speakerRole = CharacterRole.RECEPTIONIST,
                    promptTarget = "Welcome to Central Hotel! Do you have a reservation?",
                    promptPt = "Bem-vindo ao Central Hotel! Você tem uma reserva?",
                    contextHintPt = "Confirme sua reserva (“Yes, I have a reservation.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "res",
                            intentLabelPt = "Confirmar reserva",
                            sampleResponse = "Yes, I have a reservation.",
                            acceptedResponses = listOf("I have a reservation.", "Yes, I booked a room.", "Yes, under my name."),
                            intentKeywords = listOf("reservation|booked|room"),
                            feedbackPt = "Reserva localizada!",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Clara",
                    speakerRole = CharacterRole.RECEPTIONIST,
                    promptTarget = "Found it! Your room is 304. Can I help you with anything else?",
                    promptPt = "Encontrei! Seu quarto é o 304. Posso ajudar com mais alguma coisa?",
                    contextHintPt = "Pergunte sobre o café da manhã (“What time is breakfast?”) ou a senha do Wi-Fi (“What is the Wi-Fi password?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "breakfast",
                            intentLabelPt = "Horário do café da manhã",
                            sampleResponse = "What time is breakfast?",
                            acceptedResponses = listOf("When is breakfast?", "Is breakfast included?"),
                            intentKeywords = listOf("breakfast"),
                            feedbackPt = "Clara responde: “Breakfast is from 7 to 10 AM on the first floor.”",
                            nextNodeId = "n3"
                        ),
                        AdventureBranch(
                            id = "wifi",
                            intentLabelPt = "Senha do Wi-Fi",
                            sampleResponse = "What is the Wi-Fi password?",
                            acceptedResponses = listOf("Do you have Wi-Fi?", "What's the Wi-Fi password?"),
                            intentKeywords = listOf("wi-fi|wifi|password"),
                            feedbackPt = "Clara responde: “The Wi-Fi password is written on your key card folder.”",
                            nextNodeId = "n3"
                        )
                    )
                ),
                AdventureNode(
                    id = "n3",
                    speakerName = "Clara",
                    speakerRole = CharacterRole.RECEPTIONIST,
                    promptTarget = "Here is your key card. The elevator is on your right.",
                    promptPt = "Aqui está seu cartão-chave. O elevador fica à sua direita.",
                    contextHintPt = "Agradeça educadamente (“Thank you very much.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "thanks",
                            intentLabelPt = "Agradecer",
                            sampleResponse = "Thank you very much.",
                            acceptedResponses = listOf("Thank you.", "Thanks a lot.", "Thanks so much."),
                            intentKeywords = listOf("thank|thanks"),
                            feedbackPt = "Clara responde: “You are welcome! Enjoy your stay.”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 4. EN — Restaurant (A1+)
        AdventureScenario(
            id = "adv-en-restaurant",
            courseId = "en",
            level = "A1+",
            titlePt = "Jantar no restaurante",
            goalPt = "Pedir uma mesa, escolher prato/bebida e pedir a conta.",
            scene = AdventureSceneType.RESTAURANT,
            startNodeId = "n1",
            completionSummaryPt = "Você conduziu todo o atendimento no restaurante em inglês!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Leo",
                    speakerRole = CharacterRole.WAITER,
                    promptTarget = "Good evening! A table for how many people?",
                    promptPt = "Boa noite! Mesa para quantas pessoas?",
                    contextHintPt = "Peça mesa para uma ou duas pessoas (“A table for two, please.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "table",
                            intentLabelPt = "Pedir mesa",
                            sampleResponse = "A table for two, please.",
                            acceptedResponses = listOf("A table for one, please.", "For two, please.", "Just one, please.", "Two people, please."),
                            intentKeywords = listOf("table|one|two|three|four"),
                            feedbackPt = "Mesa pronta! Leo entrega o cardápio.",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Leo",
                    speakerRole = CharacterRole.WAITER,
                    promptTarget = "Are you ready to order?",
                    promptPt = "Você está pronto para fazer o pedido?",
                    contextHintPt = "Peça frango/massa/salada e água (“I would like the chicken and water, please.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "chicken",
                            intentLabelPt = "Pedir frango ou massa",
                            sampleResponse = "I would like the chicken, please.",
                            acceptedResponses = listOf("I'd like the pasta, please.", "The chicken and water, please.", "Can I have the chicken?"),
                            intentKeywords = listOf("chicken|pasta|fish|burger"),
                            feedbackPt = "Prato principal anotado!",
                            nextNodeId = "n3"
                        ),
                        AdventureBranch(
                            id = "salad",
                            intentLabelPt = "Pedir salada ou opção vegetariana",
                            sampleResponse = "I would like a salad, please.",
                            acceptedResponses = listOf("Do you have vegetarian options?", "A salad and water, please.", "I'd like the salad."),
                            intentKeywords = listOf("salad|vegetarian|soup"),
                            feedbackPt = "Ótima escolha leve!",
                            nextNodeId = "n3"
                        )
                    )
                ),
                AdventureNode(
                    id = "n3",
                    speakerName = "Leo",
                    speakerRole = CharacterRole.WAITER,
                    promptTarget = "How was your meal? Would you like dessert?",
                    promptPt = "Como estava a refeição? Gostaria de sobremesa?",
                    contextHintPt = "Elogie e peça a conta (“It was delicious. Can I have the check, please?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "bill",
                            intentLabelPt = "Pedir a conta",
                            sampleResponse = "Can I have the check, please?",
                            acceptedResponses = listOf("The bill, please.", "Check, please.", "No, thanks. The check, please."),
                            intentKeywords = listOf("check|bill"),
                            feedbackPt = "Leo responde: “Of course! I will bring the check right away.”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 5. EN — Supermarket (A1)
        AdventureScenario(
            id = "adv-en-supermarket",
            courseId = "en",
            level = "A1",
            titlePt = "Compras no supermercado",
            goalPt = "Localizar um produto, conferir preço e escolher se quer sacola.",
            scene = AdventureSceneType.MARKET,
            startNodeId = "n1",
            completionSummaryPt = "Compras concluídas sem dificuldade!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Sam",
                    speakerRole = CharacterRole.CLERK,
                    promptTarget = "Hi! Can I help you find something?",
                    promptPt = "Oi! Posso ajudar você a encontrar algo?",
                    contextHintPt = "Pergunte onde fica o pão ou o leite (“Where is the bread?” / “Where is the milk?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "bread",
                            intentLabelPt = "Procurar pão",
                            sampleResponse = "Where is the bread?",
                            acceptedResponses = listOf("Excuse me, where is the bread?", "Where can I find bread?"),
                            intentKeywords = listOf("bread"),
                            feedbackPt = "Sam indica: “The bread is in aisle 3.”",
                            nextNodeId = "n2"
                        ),
                        AdventureBranch(
                            id = "milk",
                            intentLabelPt = "Procurar leite ou frutas",
                            sampleResponse = "Where is the milk?",
                            acceptedResponses = listOf("Where are the apples?", "Where is the fruit?", "Where can I find milk?"),
                            intentKeywords = listOf("milk|fruit|apples|water"),
                            feedbackPt = "Sam indica: “Right at the back of the store, next to dairy.”",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Sam",
                    speakerRole = CharacterRole.CLERK,
                    promptTarget = "At checkout: That is twelve dollars. Would you like a bag?",
                    promptPt = "No caixa: São doze dólares. Você gostaria de uma sacola?",
                    contextHintPt = "Aceite (“Yes, please.”) ou recuse (“No, thanks. I have my own bag.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "bag_yes",
                            intentLabelPt = "Aceitar sacola",
                            sampleResponse = "Yes, please.",
                            acceptedResponses = listOf("Yes, a bag please.", "Sure, thanks."),
                            intentKeywords = listOf("yes|sure"),
                            feedbackPt = "Sam entrega a sacola e o recibo. Muito bem!",
                            nextNodeId = null
                        ),
                        AdventureBranch(
                            id = "bag_no",
                            intentLabelPt = "Recusar sacola",
                            sampleResponse = "No, thank you. I have a bag.",
                            acceptedResponses = listOf("No, thanks.", "No, thank you.", "I have my own bag."),
                            intentKeywords = listOf("no|own"),
                            feedbackPt = "Sustentável e educado! Sam deseja um bom dia.",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 6. EN — University (A2)
        AdventureScenario(
            id = "adv-en-university",
            courseId = "en",
            level = "A2",
            titlePt = "Primeiro dia na faculdade",
            goalPt = "Apresentar-se, localizar a biblioteca ou sala e confirmar o horário da aula.",
            scene = AdventureSceneType.CAMPUS,
            startNodeId = "n1",
            completionSummaryPt = "Você se apresentou e se localizou no campus em inglês!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Maya",
                    speakerRole = CharacterRole.PROFESSOR,
                    promptTarget = "Hi! Are you a new student here?",
                    promptPt = "Oi! Você é um aluno novo aqui?",
                    contextHintPt = "Confirme e diga de onde você é (“Yes, I am from Brazil.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "intro",
                            intentLabelPt = "Apresentar-se",
                            sampleResponse = "Yes, I am from Brazil.",
                            acceptedResponses = listOf("Yes, I'm a new student.", "Yes, I am new here.", "Yes, I'm from Brazil."),
                            intentKeywords = listOf("yes|new|brazil|student"),
                            feedbackPt = "Maya sorri: “Welcome to the campus!”",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Maya",
                    speakerRole = CharacterRole.PROFESSOR,
                    promptTarget = "Do you need help finding your classroom or the library?",
                    promptPt = "Você precisa de ajuda para encontrar sua sala ou a biblioteca?",
                    contextHintPt = "Pergunte onde fica a biblioteca (“Where is the library?”) ou a sala (“Where is room 202?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "library",
                            intentLabelPt = "Perguntar pela biblioteca",
                            sampleResponse = "Where is the library?",
                            acceptedResponses = listOf("Can you show me the library?", "Where is the campus library?"),
                            intentKeywords = listOf("library"),
                            feedbackPt = "Maya aponta: “It is the glass building across the yard. Good luck!”",
                            nextNodeId = null
                        ),
                        AdventureBranch(
                            id = "classroom",
                            intentLabelPt = "Perguntar pela sala de aula",
                            sampleResponse = "Where is the classroom?",
                            acceptedResponses = listOf("Where is room 202?", "Where is my class?"),
                            intentKeywords = listOf("classroom|room|class"),
                            feedbackPt = "Maya responde: “Go up to the second floor, right next to the stairs!”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 7. EN — Work Standup (A2)
        AdventureScenario(
            id = "adv-en-work",
            courseId = "en",
            level = "A2",
            titlePt = "Reunião diária no trabalho",
            goalPt = "Atualizar a equipe sobre sua tarefa e sinalizar se precisa de ajuda.",
            scene = AdventureSceneType.OFFICE,
            startNodeId = "n1",
            completionSummaryPt = "Ótima comunicação profissional na daily!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Alex",
                    speakerRole = CharacterRole.COLLEAGUE,
                    promptTarget = "Good morning! How is your task going?",
                    promptPt = "Bom dia! Como está indo a sua tarefa?",
                    contextHintPt = "Diga que terminou (“I finished the report.”) ou que ainda está trabalhando (“I am still working on it.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "done",
                            intentLabelPt = "Informar que concluiu",
                            sampleResponse = "I finished the report yesterday.",
                            acceptedResponses = listOf("I finished it.", "It is done.", "I finished the task."),
                            intentKeywords = listOf("finished|done|completed"),
                            feedbackPt = "Excelente atualização objetiva!",
                            nextNodeId = "n2"
                        ),
                        AdventureBranch(
                            id = "wip",
                            intentLabelPt = "Informar que está em andamento",
                            sampleResponse = "I am still working on it.",
                            acceptedResponses = listOf("I'm working on it.", "Almost done.", "I am finishing it today."),
                            intentKeywords = listOf("working|almost|finishing|progress"),
                            feedbackPt = "Atualização clara sobre o andamento!",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Alex",
                    speakerRole = CharacterRole.COLLEAGUE,
                    promptTarget = "Do you have any blockers or need help with anything?",
                    promptPt = "Você tem algum bloqueio ou precisa de ajuda com algo?",
                    contextHintPt = "Diga que não há bloqueios (“No blockers right now.”) ou peça uma revisão (“Could you review my code later?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "no_blocker",
                            intentLabelPt = "Sem bloqueios",
                            sampleResponse = "No blockers right now, thanks.",
                            acceptedResponses = listOf("No blockers.", "Everything is fine, thanks.", "No, I am good."),
                            intentKeywords = listOf("no|fine|good"),
                            feedbackPt = "Alex agradece: “Awesome, let's sync again tomorrow!”",
                            nextNodeId = null
                        ),
                        AdventureBranch(
                            id = "help",
                            intentLabelPt = "Pedir revisão ou ajuda",
                            sampleResponse = "Could you review my work later?",
                            acceptedResponses = listOf("Yes, I need some help.", "Can you help me later?", "Could you check this with me?"),
                            intentKeywords = listOf("help|review|check"),
                            feedbackPt = "Alex responde: “Sure! Let's talk right after this meeting.”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 8. EN — Directions & Subway (A1)
        AdventureScenario(
            id = "adv-en-directions",
            courseId = "en",
            level = "A1",
            titlePt = "Pedindo direções na rua",
            goalPt = "Perguntar como chegar à estação de metrô e confirmar o trajeto.",
            scene = AdventureSceneType.STREET,
            startNodeId = "n1",
            completionSummaryPt = "Você pediu direções e confirmou o caminho com clareza!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Hannah",
                    speakerRole = CharacterRole.LOCAL,
                    promptTarget = "Hello! You look lost. Can I help you?",
                    promptPt = "Olá! Você parece perdido. Posso ajudar?",
                    contextHintPt = "Pergunte onde fica a estação (“Excuse me, where is the train station?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "station",
                            intentLabelPt = "Perguntar pela estação",
                            sampleResponse = "Excuse me, where is the train station?",
                            acceptedResponses = listOf("Where is the station?", "Where is the subway?", "How do I get to the station?"),
                            intentKeywords = listOf("station|subway|metro|bus"),
                            feedbackPt = "Pergunta educada e direta!",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Hannah",
                    speakerRole = CharacterRole.LOCAL,
                    promptTarget = "Go straight for two blocks, then turn left. It is next to the park.",
                    promptPt = "Siga reto por dois quarteirões e vire à esquerda. Fica ao lado do parque.",
                    contextHintPt = "Confirme se é longe (“Is it far?”) ou agradeça (“Thank you so much!”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "far",
                            intentLabelPt = "Perguntar se é longe",
                            sampleResponse = "Is it far from here?",
                            acceptedResponses = listOf("Is it far?", "How many minutes on foot?"),
                            intentKeywords = listOf("far|minutes|walk"),
                            feedbackPt = "Hannah responde: “Not at all, about five minutes on foot!”",
                            nextNodeId = null
                        ),
                        AdventureBranch(
                            id = "thanks",
                            intentLabelPt = "Agradecer",
                            sampleResponse = "Thank you very much!",
                            acceptedResponses = listOf("Thank you.", "Thanks a lot.", "Got it, thank you."),
                            intentKeywords = listOf("thank|thanks"),
                            feedbackPt = "Hannah sorri: “You're welcome! Have a good trip.”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 9. EN — Pharmacy (A2)
        AdventureScenario(
            id = "adv-en-pharmacy",
            courseId = "en",
            level = "A2",
            titlePt = "Na farmácia",
            goalPt = "Descrever um sintoma leve e confirmar como tomar o medicamento.",
            scene = AdventureSceneType.HEALTH,
            startNodeId = "n1",
            completionSummaryPt = "Você explicou seu sintoma e tirou sua dúvida com segurança!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Dr. Patel",
                    speakerRole = CharacterRole.PHARMACIST,
                    promptTarget = "Hello! How can I help you today?",
                    promptPt = "Olá! Como posso ajudar você hoje?",
                    contextHintPt = "Diga que tem dor de cabeça (“I have a headache.”) ou resfriado (“I have a cold.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "headache",
                            intentLabelPt = "Dor de cabeça",
                            sampleResponse = "I have a headache.",
                            acceptedResponses = listOf("I need something for a headache.", "My head hurts."),
                            intentKeywords = listOf("headache|head"),
                            feedbackPt = "Sintoma descrito com clareza!",
                            nextNodeId = "n2"
                        ),
                        AdventureBranch(
                            id = "cold",
                            intentLabelPt = "Resfriado ou dor de garganta",
                            sampleResponse = "I have a cold.",
                            acceptedResponses = listOf("I have a sore throat.", "I need medicine for a cold."),
                            intentKeywords = listOf("cold|throat|cough"),
                            feedbackPt = "Ótima descrição do sintoma!",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Dr. Patel",
                    speakerRole = CharacterRole.PHARMACIST,
                    promptTarget = "This medicine should help. Do you have any questions about it?",
                    promptPt = "Este medicamento deve ajudar. Você tem alguma dúvida sobre ele?",
                    contextHintPt = "Pergunte como tomar (“How should I take it?”) ou o preço (“How much is it?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "dosage",
                            intentLabelPt = "Perguntar como tomar",
                            sampleResponse = "How should I take it?",
                            acceptedResponses = listOf("How do I take it?", "How many times a day?"),
                            intentKeywords = listOf("take|many|often|dosage"),
                            feedbackPt = "Dr. Patel orienta: “Take one tablet with water after a meal. Feel better soon!”",
                            nextNodeId = null
                        ),
                        AdventureBranch(
                            id = "price",
                            intentLabelPt = "Perguntar o preço",
                            sampleResponse = "How much is it?",
                            acceptedResponses = listOf("How much does it cost?"),
                            intentKeywords = listOf("how much|cost|price"),
                            feedbackPt = "Dr. Patel responde: “It is eight dollars. Hope you feel better soon!”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 10. EN — Clothing Shop (A1+)
        AdventureScenario(
            id = "adv-en-clothing",
            courseId = "en",
            level = "A1+",
            titlePt = "Loja de roupas",
            goalPt = "Pedir um tamanho diferente e perguntar onde fica o provador.",
            scene = AdventureSceneType.SHOP,
            startNodeId = "n1",
            completionSummaryPt = "Você pediu o tamanho certo e soube usar o provador!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Chloe",
                    speakerRole = CharacterRole.CLERK,
                    promptTarget = "Welcome! Are you looking for anything special?",
                    promptPt = "Bem-vindo! Está procurando algo em especial?",
                    contextHintPt = "Peça uma camisa ou jaqueta média (“Do you have this shirt in medium?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "size",
                            intentLabelPt = "Pedir tamanho (M/G)",
                            sampleResponse = "Do you have this in medium?",
                            acceptedResponses = listOf("Do you have this shirt in medium?", "Do you have a large size?", "I need a medium."),
                            intentKeywords = listOf("medium|large|small|size"),
                            feedbackPt = "Chloe traz o tamanho solicitado!",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Chloe",
                    speakerRole = CharacterRole.CLERK,
                    promptTarget = "Here you go! Would you like to try it on?",
                    promptPt = "Aqui está! Gostaria de experimentar?",
                    contextHintPt = "Pergunte onde fica o provador (“Yes, where is the fitting room?”) ou diga que vai levar (“I will take it.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "try_on",
                            intentLabelPt = "Experimentar no provador",
                            sampleResponse = "Yes, where is the fitting room?",
                            acceptedResponses = listOf("Where is the fitting room?", "Yes, can I try it on?"),
                            intentKeywords = listOf("fitting|try|room"),
                            feedbackPt = "Chloe mostra: “The fitting rooms are right in the back. Take your time!”",
                            nextNodeId = null
                        ),
                        AdventureBranch(
                            id = "buy",
                            intentLabelPt = "Levar direto",
                            sampleResponse = "No, thanks. I will take it.",
                            acceptedResponses = listOf("I'll take it.", "I will buy it."),
                            intentKeywords = listOf("take|buy"),
                            feedbackPt = "Chloe sorri: “Great choice! Let's go to the register.”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 11. EN — Doctor Appointment (A2)
        AdventureScenario(
            id = "adv-en-doctor",
            courseId = "en",
            level = "A2",
            titlePt = "Agendando consulta",
            goalPt = "Marcar horário na clínica escolhendo manhã ou tarde.",
            scene = AdventureSceneType.HEALTH,
            startNodeId = "n1",
            completionSummaryPt = "Consulta agendada com sucesso!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Nora",
                    speakerRole = CharacterRole.RECEPTIONIST,
                    promptTarget = "City Clinic, good morning. How can I help you?",
                    promptPt = "Clínica City, bom dia. Como posso ajudar?",
                    contextHintPt = "Peça para marcar uma consulta (“I would like to make an appointment.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "appt",
                            intentLabelPt = "Marcar consulta",
                            sampleResponse = "I would like to make an appointment.",
                            acceptedResponses = listOf("I'd like to make an appointment.", "Can I book an appointment?", "I need an appointment."),
                            intentKeywords = listOf("appointment|doctor|book"),
                            feedbackPt = "Nora abre a agenda!",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Nora",
                    speakerRole = CharacterRole.RECEPTIONIST,
                    promptTarget = "We have openings tomorrow morning at 9 or afternoon at 3. Which is better?",
                    promptPt = "Temos horários amanhã de manhã às 9h ou à tarde às 15h. Qual é melhor?",
                    contextHintPt = "Escolha manhã (“Tomorrow morning at 9, please.”) ou tarde (“Afternoon at 3, please.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "morning",
                            intentLabelPt = "Manhã às 9h",
                            sampleResponse = "Tomorrow morning at 9, please.",
                            acceptedResponses = listOf("Morning, please.", "At 9 is good.", "The morning slot, please."),
                            intentKeywords = listOf("morning|9|nine"),
                            feedbackPt = "Nora confirma: “Booked for tomorrow at 9 AM. See you then!”",
                            nextNodeId = null
                        ),
                        AdventureBranch(
                            id = "afternoon",
                            intentLabelPt = "Tarde às 15h",
                            sampleResponse = "Afternoon at 3, please.",
                            acceptedResponses = listOf("Afternoon, please.", "At 3 is better.", "Three o'clock, please."),
                            intentKeywords = listOf("afternoon|3|three"),
                            feedbackPt = "Nora confirma: “Booked for tomorrow at 3 PM. See you then!”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 12. EN — Meeting a Neighbor (A1)
        AdventureScenario(
            id = "adv-en-neighbor",
            courseId = "en",
            level = "A1",
            titlePt = "Conhecendo o vizinho",
            goalPt = "Cumprimentar, dizer seu nome e responder de onde você é.",
            scene = AdventureSceneType.STREET,
            startNodeId = "n1",
            completionSummaryPt = "Primeira conversa com a vizinhança concluída!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Oliver",
                    speakerRole = CharacterRole.LOCAL,
                    promptTarget = "Hi! I am Oliver from apartment 4B. Nice to meet you!",
                    promptPt = "Oi! Eu sou o Oliver do apartamento 4B. Prazer em conhecer você!",
                    contextHintPt = "Retribua o cumprimento (“Nice to meet you too!”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "greet",
                            intentLabelPt = "Cumprimentar de volta",
                            sampleResponse = "Nice to meet you too!",
                            acceptedResponses = listOf("Nice to meet you.", "Hi Oliver, nice to meet you!"),
                            intentKeywords = listOf("nice|meet|hello|hi"),
                            feedbackPt = "Cumprimento super simpático!",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Oliver",
                    speakerRole = CharacterRole.LOCAL,
                    promptTarget = "Where are you from?",
                    promptPt = "De onde você é?",
                    contextHintPt = "Responda que você é do Brasil (“I am from Brazil.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "brazil",
                            intentLabelPt = "Dizer sua origem",
                            sampleResponse = "I am from Brazil.",
                            acceptedResponses = listOf("I'm from Brazil.", "From Brazil."),
                            intentKeywords = listOf("brazil|from"),
                            feedbackPt = "Oliver responde: “Oh, Brazil is amazing! Welcome to the building.”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 13. ES — Cafetería (A1)
        AdventureScenario(
            id = "adv-es-cafe",
            courseId = "es",
            level = "A1",
            titlePt = "Cafetería: un café, por favor",
            goalPt = "Pedir um café ou chá em espanhol e solicitar a conta.",
            scene = AdventureSceneType.CAFE,
            startNodeId = "n1",
            completionSummaryPt = "¡Muy bien! Você fez seu pedido na cafeteria em espanhol.",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Sofía",
                    speakerRole = CharacterRole.BARISTA,
                    promptTarget = "¡Buenos días! ¿Qué desea tomar?",
                    promptPt = "Bom dia! O que deseja beber?",
                    contextHintPt = "Peça um café (“Quiero un café, por favor.”) ou um chá (“Un té, por favor.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "es_cafe",
                            intentLabelPt = "Pedir café",
                            sampleResponse = "Quiero un café, por favor.",
                            acceptedResponses = listOf("Un café, por favor.", "Un café con leche, por favor."),
                            intentKeywords = listOf("café|cafe"),
                            feedbackPt = "¡Perfecto! Café anotado.",
                            nextNodeId = "n2"
                        ),
                        AdventureBranch(
                            id = "es_te",
                            intentLabelPt = "Pedir chá",
                            sampleResponse = "Quiero un té, por favor.",
                            acceptedResponses = listOf("Un té, por favor.", "Un té verde, por favor."),
                            intentKeywords = listOf("té|te"),
                            feedbackPt = "¡Genial! Chá anotado.",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Sofía",
                    speakerRole = CharacterRole.BARISTA,
                    promptTarget = "Aquí tiene. ¿Necesita algo más?",
                    promptPt = "Aqui está. Precisa de mais alguma coisa?",
                    contextHintPt = "Peça a conta (“La cuenta, por favor.”) ou pergunte o preço (“¿Cuánto cuesta?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "es_cuenta",
                            intentLabelPt = "Pedir a conta / preço",
                            sampleResponse = "No, gracias. La cuenta, por favor.",
                            acceptedResponses = listOf("La cuenta, por favor.", "¿Cuánto cuesta?", "Cuánto cuesta, por favor."),
                            intentKeywords = listOf("cuenta|cuánto|cuanto|cuesta"),
                            feedbackPt = "Sofía responde: “Son tres euros. ¡Que tenga un buen día!”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 14. ES — Hotel (A1+)
        AdventureScenario(
            id = "adv-es-hotel",
            courseId = "es",
            level = "A1+",
            titlePt = "Recepción del hotel",
            goalPt = "Confirmar reserva e perguntar sobre o café da manhã ou Wi-Fi.",
            scene = AdventureSceneType.HOTEL,
            startNodeId = "n1",
            completionSummaryPt = "Check-in em espanhol concluído!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Mateo",
                    speakerRole = CharacterRole.RECEPTIONIST,
                    promptTarget = "¡Bienvenido! ¿Tiene una reserva?",
                    promptPt = "Bem-vindo! Tem uma reserva?",
                    contextHintPt = "Confirme sua reserva (“Sí, tengo una reserva.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "es_res",
                            intentLabelPt = "Confirmar reserva",
                            sampleResponse = "Sí, tengo una reserva.",
                            acceptedResponses = listOf("Tengo una reserva.", "Si, tengo una reserva."),
                            intentKeywords = listOf("reserva|tengo"),
                            feedbackPt = "Mateo encontra sua reserva!",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Mateo",
                    speakerRole = CharacterRole.RECEPTIONIST,
                    promptTarget = "Su habitación es la 205. ¿Tiene alguna pregunta?",
                    promptPt = "Seu quarto é o 205. Tem alguma pergunta?",
                    contextHintPt = "Pergunte sobre o café da manhã (“¿A qué hora es el desayuno?”) ou Wi-Fi (“¿Cuál es la clave del Wi-Fi?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "es_desayuno",
                            intentLabelPt = "Perguntar pelo café da manhã",
                            sampleResponse = "¿A qué hora es el desayuno?",
                            acceptedResponses = listOf("¿Dónde es el desayuno?", "A qué hora es el desayuno."),
                            intentKeywords = listOf("desayuno"),
                            feedbackPt = "Mateo responde: “El desayuno es de siete a diez. ¡Disfrute su estancia!”",
                            nextNodeId = null
                        ),
                        AdventureBranch(
                            id = "es_wifi",
                            intentLabelPt = "Perguntar pelo Wi-Fi",
                            sampleResponse = "¿Cuál es la clave del Wi-Fi?",
                            acceptedResponses = listOf("¿Tienen Wi-Fi?", "La contraseña del Wi-Fi, por favor."),
                            intentKeywords = listOf("wifi|wi-fi|clave|contraseña"),
                            feedbackPt = "Mateo entrega o cartão com a senha. ¡Excelente!",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 15. ES — Restaurante (A1+)
        AdventureScenario(
            id = "adv-es-restaurant",
            courseId = "es",
            level = "A1+",
            titlePt = "Almuerzo en el restaurante",
            goalPt = "Pedir mesa, escolher bebida/prato e pedir a conta.",
            scene = AdventureSceneType.RESTAURANT,
            startNodeId = "n1",
            completionSummaryPt = "Você pediu seu almoço em espanhol sem dificuldades!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Elena",
                    speakerRole = CharacterRole.WAITER,
                    promptTarget = "¡Buenas tardes! ¿Mesa para cuántas personas?",
                    promptPt = "Boa tarde! Mesa para quantas pessoas?",
                    contextHintPt = "Peça mesa (“Una mesa para dos, por favor.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "es_mesa",
                            intentLabelPt = "Pedir mesa",
                            sampleResponse = "Una mesa para dos, por favor.",
                            acceptedResponses = listOf("Para dos, por favor.", "Una mesa para uno, por favor."),
                            intentKeywords = listOf("mesa|dos|uno"),
                            feedbackPt = "Elena conduz você à mesa!",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Elena",
                    speakerRole = CharacterRole.WAITER,
                    promptTarget = "¿Qué le gustaría pedir?",
                    promptPt = "O que gostaria de pedir?",
                    contextHintPt = "Peça sopa, salada ou água (“Quiero una ensalada y agua, por favor.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "es_order",
                            intentLabelPt = "Fazer pedido",
                            sampleResponse = "Quiero una ensalada y agua, por favor.",
                            acceptedResponses = listOf("Quiero sopa, por favor.", "Pollo con arroz, por favor.", "Agua, por favor."),
                            intentKeywords = listOf("ensalada|sopa|pollo|agua|quiero"),
                            feedbackPt = "Elena anota: “¡Enseguida se lo traigo! ¡Buen provecho!”",
                            nextNodeId = null
                        )
                    )
                )
            )
        ),

        // 16. ES — Estación de tren (A1+)
        AdventureScenario(
            id = "adv-es-station",
            courseId = "es",
            level = "A1+",
            titlePt = "En la estación de tren",
            goalPt = "Comprar bilhete de trem e confirmar o horário de partida.",
            scene = AdventureSceneType.STREET,
            startNodeId = "n1",
            completionSummaryPt = "Bilhete comprado e horário confirmado em espanhol!",
            nodes = listOf(
                AdventureNode(
                    id = "n1",
                    speakerName = "Carlos",
                    speakerRole = CharacterRole.CLERK,
                    promptTarget = "Hola, ¿para dónde viaja hoy?",
                    promptPt = "Olá, para onde viaja hoje?",
                    contextHintPt = "Peça um bilhete para o centro ou Madri (“Un boleto para el centro, por favor.”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "es_ticket",
                            intentLabelPt = "Comprar bilhete",
                            sampleResponse = "Un boleto para el centro, por favor.",
                            acceptedResponses = listOf("Un billete para Madrid, por favor.", "Quiero un boleto, por favor."),
                            intentKeywords = listOf("boleto|billete|centro|madrid"),
                            feedbackPt = "Bilhete emitido!",
                            nextNodeId = "n2"
                        )
                    )
                ),
                AdventureNode(
                    id = "n2",
                    speakerName = "Carlos",
                    speakerRole = CharacterRole.CLERK,
                    promptTarget = "Aquí tiene su boleto. ¿Alguna duda?",
                    promptPt = "Aqui está seu bilhete. Alguma dúvida?",
                    contextHintPt = "Pergunte que horas sai o trem (“¿A qué hora sale el tren?”).",
                    branches = listOf(
                        AdventureBranch(
                            id = "es_time",
                            intentLabelPt = "Perguntar horário do trem",
                            sampleResponse = "¿A qué hora sale el tren?",
                            acceptedResponses = listOf("A qué hora sale el tren.", "¿Cuándo sale el tren?"),
                            intentKeywords = listOf("hora|sale|tren|cuándo|cuando"),
                            feedbackPt = "Carlos responde: “Sale a las cuatro desde el andén dos. ¡Buen viaje!”",
                            nextNodeId = null
                        )
                    )
                )
            )
        )
    )

    fun byCourse(courseId: String): List<AdventureScenario> =
        scenarios.filter { it.courseId == courseId }

    fun byId(id: String): AdventureScenario? =
        scenarios.firstOrNull { it.id == id }
}
