package br.app.lingo.domain.learning

data class ListeningSession(
    val id: String,
    val courseId: String,
    val unit: String,
    val title: String,
    val focus: String,
    val promptAudio: String,
    val transcript: String,
    val translation: String,
    val minimalPairContrast: String = "",
    val questions: List<ScenarioQuestion>
)

data class SpeakingActivity(
    val id: String,
    val courseId: String,
    val unit: String,
    val title: String,
    val target: String,
    val portuguese: String,
    val tip: String,
    val contrastHint: String = ""
)

data class ErrorFixItem(
    val id: String,
    val courseId: String,
    val unit: String,
    val promptPt: String,
    val buggySentence: String,
    val correctedSentence: String,
    val errorCategory: String,
    val conceptId: String,
    val explanation: String,
    val alternatives: List<String> = emptyList()
)

data class TransformItem(
    val id: String,
    val courseId: String,
    val unit: String,
    val instruction: String,
    val sourceSentence: String,
    val expectedSentence: String,
    val alternatives: List<String> = emptyList(),
    val conceptId: String,
    val explanation: String
)

data class GuidedWritingItem(
    val id: String,
    val courseId: String,
    val unit: String,
    val promptPt: String,
    val goalHint: String,
    val expectedAnswers: List<String>,
    val conceptId: String,
    val explanation: String
)

data class MinimalPairItem(
    val id: String,
    val courseId: String,
    val unit: String,
    val wordA: String,
    val meaningA: String,
    val wordB: String,
    val meaningB: String,
    val targetWord: String,
    val tip: String
)

private fun listenQuestion(
    prompt: String,
    answerIndex: Int,
    feedback: String,
    vararg options: String
) = ScenarioQuestion(prompt, options.toList(), answerIndex, feedback)

val listeningSessions: List<ListeningSession> = listOf(
    ListeningSession(
        "listen-en-01", "en", "Pré-A1 · Pessoas e contatos",
        "Check-in rápido na recepção", "Soletração de sobrenome e quarto",
        "Good morning, my surname is Costa, C-O-S-T-A. I have a reservation for two nights.",
        "Good morning, my surname is Costa, C-O-S-T-A. I have a reservation for two nights.",
        "Bom dia, meu sobrenome é Costa, C-O-S-T-A. Tenho uma reserva para duas noites.",
        questions = listOf(
            listenQuestion("Qual sobrenome foi soletrado?", 1, "O áudio soletra C-O-S-T-A.", "Castro", "Costa", "Cunha"),
            listenQuestion("Para quantas noites é a reserva?", 0, "O falante diz “for two nights”.", "Duas noites", "Três noites", "Uma noite")
        )
    ),
    ListeningSession(
        "listen-en-02", "en", "Pré-A1 · Números e rotina",
        "Mudança no horário do ônibus", "Números 15 vs 50 e horários",
        "Attention passengers: bus fifteen leaves at eight fifty from platform two, not at eight fifteen.",
        "Attention passengers: bus fifteen leaves at eight fifty from platform two, not at eight fifteen.",
        "Atenção passageiros: o ônibus quinze sai às oito e cinquenta da plataforma dois, não às oito e quinze.",
        minimalPairContrast = "fifteen / fifty",
        questions = listOf(
            listenQuestion("A que horas o ônibus realmente parte?", 2, "O aviso corrige para “eight fifty” (8h50).", "8h15", "8h05", "8h50"),
            listenQuestion("Qual é o número da linha?", 0, "O áudio menciona “bus fifteen”.", "15", "50", "20")
        )
    ),
    ListeningSession(
        "listen-en-03", "en", "A1 · Casa e convivência",
        "Recado sobre as chaves", "Preposições de lugar em casa",
        "Hi Leo, I left your glasses on the kitchen shelf and put the spare key inside the blue drawer.",
        "Hi Leo, I left your glasses on the kitchen shelf and put the spare key inside the blue drawer.",
        "Oi Leo, deixei seus óculos na prateleira da cozinha e coloquei a chave reserva dentro da gaveta azul.",
        questions = listOf(
            listenQuestion("Onde estão os óculos de Leo?", 1, "Estão “on the kitchen shelf” (na prateleira da cozinha).", "Dentro da gaveta azul", "Na prateleira da cozinha", "Ao lado da porta"),
            listenQuestion("O que foi guardado na gaveta azul?", 2, "A chave reserva (“spare key”) foi colocada na gaveta.", "O controle remoto", "A carteira", "A chave reserva")
        )
    ),
    ListeningSession(
        "listen-en-04", "en", "A1 · Alimentação e compras",
        "Pedido na cafeteria", "Preferências e remoção de ingrediente",
        "I'd like a cheese sandwich without onions, please, and a large iced tea with no sugar.",
        "I'd like a cheese sandwich without onions, please, and a large iced tea with no sugar.",
        "Gostaria de um sanduíche de queijo sem cebola, por favor, e um chá gelado grande sem açúcar.",
        questions = listOf(
            listenQuestion("O que deve ser retirado do sanduíche?", 0, "O pedido diz “without onions”.", "Cebola", "Queijo", "Tomate"),
            listenQuestion("Como a pessoa quer o chá?", 2, "Ela pede “large iced tea with no sugar”.", "Quente e com mel", "Pequeno com limão", "Grande, gelado e sem açúcar")
        )
    ),
    ListeningSession(
        "listen-en-05", "en", "A1 · Cidade e transporte",
        "Caminho até a farmácia", "Direções com after e across from",
        "Walk straight for two blocks, turn left after the bakery, and the pharmacy is across from the bank.",
        "Walk straight for two blocks, turn left after the bakery, and the pharmacy is across from the bank.",
        "Siga em frente por dois quarteirões, vire à esquerda depois da padaria, e a farmácia fica em frente ao banco.",
        questions = listOf(
            listenQuestion("Onde se deve virar à esquerda?", 1, "A instrução diz “turn left after the bakery”.", "Antes do banco", "Depois da padaria", "No primeiro quarteirão"),
            listenQuestion("Onde fica a farmácia?", 0, "“Across from the bank” significa em frente ao banco.", "Em frente ao banco", "Atrás da padaria", "Dentro da estação")
        )
    ),
    ListeningSession(
        "listen-en-06", "en", "A1 · Viagem e serviços",
        "Aviso de portão no aeroporto", "Portão de embarque e horário",
        "Flight two-forty to Lisbon is now boarding at gate twelve instead of gate nine. Please have your passport ready.",
        "Flight two-forty to Lisbon is now boarding at gate twelve instead of gate nine. Please have your passport ready.",
        "O voo duzentos e quarenta para Lisboa está embarcando agora no portão doze em vez do portão nove. Tenha seu passaporte em mãos.",
        questions = listOf(
            listenQuestion("Qual é o portão correto de embarque?", 2, "O embarque mudou para o portão doze (“gate twelve”).", "Portão 9", "Portão 24", "Portão 12"),
            listenQuestion("Qual documento deve ficar em mãos?", 1, "O aviso pede o passaporte (“passport”).", "Carteira de motorista", "Passaporte", "Recibo do hotel")
        )
    ),
    ListeningSession(
        "listen-en-07", "en", "A1 · Conversas e recados",
        "Recado na caixa postal", "Retorno de ligação e horário",
        "Hey Clara, it's Ben. I'm stuck in traffic on the bridge, so I'll be fifteen minutes late for lunch.",
        "Hey Clara, it's Ben. I'm stuck in traffic on the bridge, so I'll be fifteen minutes late for lunch.",
        "Oi Clara, aqui é o Ben. Estou preso no trânsito na ponte, então vou atrasar quinze minutos para o almoço.",
        questions = listOf(
            listenQuestion("Por que Ben vai se atrasar?", 0, "Ele está preso no trânsito na ponte.", "Trânsito na ponte", "Chuva forte no centro", "Reunião estendida"),
            listenQuestion("Quanto tempo ele estima de atraso?", 1, "Ele menciona “fifteen minutes late”.", "Cinco minutos", "Quinze minutos", "Trinta minutos")
        )
    ),
    ListeningSession(
        "listen-en-08", "en", "A1+ · Estrutura e armadilhas",
        "Confusão com falsos cognatos", "Actually, library e parents",
        "Actually, my parents aren't staying at a hotel; they're visiting the city library before lunch.",
        "Actually, my parents aren't staying at a hotel; they're visiting the city library before lunch.",
        "Na verdade, meus pais não estão hospedados em um hotel; eles estão visitando a biblioteca da cidade antes do almoço.",
        questions = listOf(
            listenQuestion("Quem está visitando a biblioteca?", 2, "“My parents” significa meus pais (não parentes distantes).", "Os primos", "Os colegas de faculdade", "Os pais"),
            listenQuestion("Onde eles estão antes do almoço?", 0, "“City library” é a biblioteca municipal.", "Na biblioteca", "Na livraria", "No aeroporto")
        )
    ),
    ListeningSession(
        "listen-en-09", "en", "A1+ · Estrutura e armadilhas",
        "Tarefas com do e make", "Distinção entre do e make",
        "I have to do the laundry first, and then I'll make a quick salad before our guests arrive.",
        "I have to do the laundry first, and then I'll make a quick salad before our guests arrive.",
        "Tenho que lavar a roupa primeiro e depois vou fazer uma salada rápida antes que nossos convidados cheguem.",
        questions = listOf(
            listenQuestion("Qual tarefa vem primeiro?", 1, "“Do the laundry first” indica lavar a roupa antes.", "Preparar a salada", "Lavar a roupa", "Receber os convidados"),
            listenQuestion("O que será preparado na cozinha?", 0, "A pessoa diz “make a quick salad”.", "Uma salada rápida", "Sopa de legumes", "Café da manhã")
        )
    ),
    ListeningSession(
        "listen-en-10", "en", "A1+ · Espaço, tempo e posse",
        "Encontro no metrô", "Preposições in, on e at",
        "Meet me at the north exit at six thirty. I'm already on the train and my phone is in my jacket pocket.",
        "Meet me at the north exit at six thirty. I'm already on the train and my phone is in my jacket pocket.",
        "Me encontre na saída norte às seis e meia. Já estou no trem e meu celular está no bolso da jaqueta.",
        questions = listOf(
            listenQuestion("Onde eles vão se encontrar?", 2, "“At the north exit” define o ponto de encontro.", "Dentro do vagão", "Na bilheteria sul", "Na saída norte"),
            listenQuestion("Onde está quem está falando?", 1, "“On the train” indica que já embarcou no trem.", "No ponto de ônibus", "No trem", "Em casa")
        )
    ),
    ListeningSession(
        "listen-en-11", "en", "A1+ · Ações e passado inicial",
        "Resumo do fim de semana", "Verbos irregulares no passado",
        "On Saturday we took the early ferry, walked along the beach, and ate fresh fish at a small market.",
        "On Saturday we took the early ferry, walked along the beach, and ate fresh fish at a small market.",
        "No sábado pegamos a balsa cedo, caminhamos pela praia e comemos peixe fresco em um mercado pequeno.",
        questions = listOf(
            listenQuestion("Como eles chegaram lá no sábado?", 0, "“Took the early ferry” indica que pegaram a balsa cedo.", "De balsa cedo", "De trem à tarde", "De carro alugado"),
            listenQuestion("O que eles comeram?", 2, "“Ate fresh fish” informa que comeram peixe fresco.", "Sanduíches caseiros", "Frutas da feira", "Peixe fresco")
        )
    ),
    ListeningSession(
        "listen-en-12", "en", "A1+ · Ações e passado inicial",
        "Sons de vogais curtas e longas", "Contraste live vs leave",
        "I live near the harbor now, and I leave for work at seven every morning.",
        "I live near the harbor now, and I leave for work at seven every morning.",
        "Eu moro perto do porto agora e saio para o trabalho às sete todas as manhãs.",
        minimalPairContrast = "live / leave",
        questions = listOf(
            listenQuestion("Onde o falante mora?", 1, "“Live near the harbor” indica morar perto do porto.", "Perto da escola", "Perto do porto", "Longe do centro"),
            listenQuestion("A que horas sai para trabalhar?", 0, "“Leave for work at seven” informa às sete.", "Às 7h", "Às 8h", "Às 6h")
        )
    ),
    ListeningSession(
        "listen-en-13", "en", "A2 · Comparações e escolhas",
        "Escolhendo o meio de transporte", "Comparativos e superlativos",
        "The subway is faster and cheaper than a taxi during rush hour, though the bus is quieter after nine.",
        "The subway is faster and cheaper than a taxi during rush hour, though the bus is quieter after nine.",
        "O metrô é mais rápido e mais barato que o táxi no horário de pico, embora o ônibus seja mais silencioso depois das nove.",
        questions = listOf(
            listenQuestion("Qual transporte é mais rápido no horário de pico?", 0, "O áudio diz “The subway is faster and cheaper”.", "O metrô", "O táxi", "O ônibus"),
            listenQuestion("Quando o ônibus fica mais silencioso?", 2, "O áudio informa “after nine”.", "Antes das sete", "Ao meio-dia", "Depois das nove")
        )
    ),
    ListeningSession(
        "listen-en-14", "en", "A2 · Comparações e escolhas",
        "Opinião sobre o curso", "Adjetivos em -ed vs -ing",
        "I was nervous before the first lecture, yet the teacher's examples were so inspiring that nobody felt bored.",
        "I was nervous before the first lecture, yet the teacher's examples were so inspiring that nobody felt bored.",
        "Eu estava nervoso antes da primeira palestra, porém os exemplos da professora foram tão inspiradores que ninguém ficou entediado.",
        questions = listOf(
            listenQuestion("Como o aluno se sentiu antes da palestra?", 1, "Ele afirma “I was nervous”.", "Entediado", "Nervoso", "Cansado"),
            listenQuestion("Como foram os exemplos da professora?", 2, "Ele os descreve como “inspiring”.", "Confusos", "Repetitivos", "Inspiradores")
        )
    ),
    ListeningSession(
        "listen-en-15", "en", "A2 · Futuro, modais e conselhos",
        "Planos e previsão do tempo", "Going to, will e primeira condicional",
        "If it stays cloudy this afternoon, we'll visit the science museum instead of walking by the river.",
        "If it stays cloudy this afternoon, we'll visit the science museum instead of walking by the river.",
        "Se continuar nublado hoje à tarde, vamos visitar o museu de ciências em vez de caminhar perto do rio.",
        questions = listOf(
            listenQuestion("Qual condição muda o plano da tarde?", 0, "A condição é “if it stays cloudy”.", "Continuar nublado", "Fazer muito calor", "O museu fechar cedo"),
            listenQuestion("Qual é o plano alternativo?", 1, "Eles irão ao museu de ciências.", "Ir ao cinema", "Visitar o museu de ciências", "Ficar no hotel")
        )
    ),
    ListeningSession(
        "listen-en-16", "en", "A2 · Experiências e conexão de ideias",
        "Preparativos de mudança", "Present Perfect com already, yet e just",
        "We've already packed the kitchen boxes and just called the moving truck, but we haven't cleaned the balcony yet.",
        "We've already packed the kitchen boxes and just called the moving truck, but we haven't cleaned the balcony yet.",
        "Já embalamos as caixas da cozinha e acabamos de chamar o caminhão de mudança, mas ainda não limpamos a varanda.",
        questions = listOf(
            listenQuestion("O que ainda falta fazer?", 2, "“Haven't cleaned the balcony yet” indica que falta limpar a varanda.", "Embalar a cozinha", "Chamar o caminhão", "Limpar a varanda"),
            listenQuestion("O que acabou de acontecer?", 1, "“Just called the moving truck” mostra ação recém-feita.", "Entregaram as chaves", "Chamaram o caminhão de mudança", "Pintaram a sala")
        )
    ),
    ListeningSession(
        "listen-en-17", "en", "A2 · Experiências e conexão de ideias",
        "Quando a energia caiu", "Past Continuous + Past Simple",
        "While I was backing up my presentation slides last night, the neighborhood lost power for twenty minutes.",
        "While I was backing up my presentation slides last night, the neighborhood lost power for twenty minutes.",
        "Enquanto eu estava fazendo backup dos slides da apresentação ontem à noite, o bairro ficou sem energia por vinte minutos.",
        questions = listOf(
            listenQuestion("O que a pessoa fazia quando faltou luz?", 0, "Ela estava fazendo backup dos slides (“backing up my presentation slides”).", "Backup dos slides", "Jantando na cozinha", "Assistindo à série"),
            listenQuestion("Quanto tempo durou a falta de luz?", 2, "O áudio diz “for twenty minutes”.", "Duas horas", "Dez minutos", "Vinte minutos")
        )
    ),
    ListeningSession(
        "listen-en-18", "en", "A2 · Verbos e padrões úteis",
        "Pares mínimos: work vs walk", "Pronúncia de vogal central vs aberta",
        "I walk three blocks to the station and start work at nine sharp every weekday.",
        "I walk three blocks to the station and start work at nine sharp every weekday.",
        "Caminho três quarteirões até a estação e começo o trabalho às nove em ponto nos dias úteis.",
        minimalPairContrast = "walk / work",
        questions = listOf(
            listenQuestion("Quantos quarteirões a pessoa caminha?", 1, "Ela diz “walk three blocks”.", "Dois quarteirões", "Três quarteirões", "Cinco quarteirões"),
            listenQuestion("A que horas começa o trabalho?", 0, "“At nine sharp” significa às nove em ponto.", "Às 9h em ponto", "Às 8h30", "Às 10h")
        )
    ),
    ListeningSession(
        "listen-en-19", "en", "A2 · Casa, serviços e rotina",
        "Aviso do síndico sobre reparo", "Manutenção e horários",
        "Please note that the water will be shut off on Tuesday between nine and eleven while the plumber replaces the main valve.",
        "Please note that the water will be shut off on Tuesday between nine and eleven while the plumber replaces the main valve.",
        "Informamos que a água será desligada na terça-feira entre nove e onze horas enquanto o encanador troca o registro principal.",
        questions = listOf(
            listenQuestion("Em que dia a água será desligada?", 2, "O aviso informa “on Tuesday”.", "Segunda-feira", "Quinta-feira", "Terça-feira"),
            listenQuestion("Por que haverá desligamento?", 1, "O encanador vai trocar o registro principal.", "Limpeza da caixa", "Troca do registro principal", "Pintura do prédio")
        )
    ),
    ListeningSession(
        "listen-en-20", "en", "A2 · Trabalho e estudos",
        "Retorno sobre relatório", "Prazos e e-mails profissionais",
        "Thanks for sending the budget figures early. Could you add one slide comparing March and April before Thursday's call?",
        "Thanks for sending the budget figures early. Could you add one slide comparing March and April before Thursday's call?",
        "Obrigado por enviar os números do orçamento cedo. Você poderia adicionar um slide comparando março e abril antes da ligação de quinta?",
        questions = listOf(
            listenQuestion("O que deve ser adicionado ao material?", 0, "Pede-se “one slide comparing March and April”.", "Um slide comparando março e abril", "Uma tabela de férias", "Os recibos do hotel"),
            listenQuestion("Até quando o ajuste precisa estar pronto?", 2, "Antes da ligação de quinta-feira (“before Thursday's call”).", "Sexta à tarde", "Segunda cedo", "Antes da ligação de quinta")
        )
    ),
    ListeningSession(
        "listen-en-21", "en", "A2 · Saúde e bem-estar",
        "Orientação na farmácia", "Dosagem e cuidados",
        "Take two drops in each eye before bed for five days, and keep the bottle away from direct heat.",
        "Take two drops in each eye before bed for five days, and keep the bottle away from direct heat.",
        "Aplique duas gotas em cada olho antes de dormir por cinco dias e mantenha o frasco longe de calor direto.",
        questions = listOf(
            listenQuestion("Quantas gotas devem ser aplicadas em cada olho?", 1, "A instrução diz “two drops in each eye”.", "Uma gota", "Duas gotas", "Três gotas"),
            listenQuestion("Por quantos dias dura o uso?", 0, "“For five days” indica cinco dias.", "Cinco dias", "Dez dias", "Dois dias")
        )
    ),
    ListeningSession(
        "listen-en-22", "en", "A2 · Viagem e imprevistos",
        "Alteração na reserva do carro", "Aluguel e devolução",
        "Your compact car is parked in space fourteen. Please return it with a full tank before six p.m. on Sunday.",
        "Your compact car is parked in space fourteen. Please return it with a full tank before six p.m. on Sunday.",
        "Seu carro compacto está estacionado na vaga quatorze. Por favor, devolva-o com o tanque cheio antes das seis da tarde no domingo.",
        questions = listOf(
            listenQuestion("Em qual vaga o carro está estacionado?", 2, "O atendente informa “space fourteen”.", "Vaga 4", "Vaga 40", "Vaga 14"),
            listenQuestion("Qual exigência vale para a devolução?", 1, "Devolver com o tanque cheio (“full tank”).", "Lavar o carro antes", "Devolver com o tanque cheio", "Pagar em dinheiro")
        )
    ),
    ListeningSession(
        "listen-en-23", "en", "A2 · Viagem e imprevistos",
        "Contraste ship vs sheep", "Vogal curta /ɪ/ vs longa /iː/",
        "The ferry looks like a small ship, and from the deck you can see white sheep on the green hill.",
        "The ferry looks like a small ship, and from the deck you can see white sheep on the green hill.",
        "A balsa parece um navio pequeno, e do convés você pode ver ovelhas brancas na colina verde.",
        minimalPairContrast = "ship / sheep",
        questions = listOf(
            listenQuestion("O que se vê na colina verde?", 0, "“White sheep on the green hill” refere-se a ovelhas brancas.", "Ovelhas brancas", "Navios antigos", "Casas de pedra"),
            listenQuestion("Com o que a balsa se parece?", 1, "“Looks like a small ship” compara a balsa a um navio pequeno.", "Um trem rápido", "Um navio pequeno", "Uma ponte longa")
        )
    ),
    ListeningSession(
        "listen-en-24", "en", "A2 · Cultura e interação social",
        "Conversa sobre rotina", "Expressões idiomáticas cotidianas",
        "At first, writing emails in English felt hard, but now it's a piece of cake because I practice once in a while with a friend.",
        "At first, writing emails in English felt hard, but now it's a piece of cake because I practice once in a while with a friend.",
        "No começo, escrever e-mails em inglês parecia difícil, mas agora é mamão com açúcar porque pratico de vez em quando com um amigo.",
        questions = listOf(
            listenQuestion("O que significa “a piece of cake” no áudio?", 1, "A expressão significa algo muito fácil (“mamão com açúcar”).", "Um lanche rápido", "Algo muito fácil", "Um erro comum"),
            listenQuestion("Com que frequência a pessoa pratica com o amigo?", 2, "“Once in a while” significa de vez em quando.", "Todos os dias", "Nunca mais", "De vez em quando")
        )
    ),
    ListeningSession(
        "listen-es-01", "es", "Pré-A1 · Pessoas e apresentações",
        "Apresentação em curso novo", "Nomes, sobrenomes e origem",
        "Hola, me llamo Daniela, mi apellido es Méndez con zeta y soy de Montevideo.",
        "Hola, me llamo Daniela, mi apellido es Méndez con zeta y soy de Montevideo.",
        "Oi, me chamo Daniela, meu sobrenome é Méndez com zê e sou de Montevidéu.",
        questions = listOf(
            listenQuestion("Como termina o sobrenome dela?", 2, "Ela especifica “con zeta” (com z).", "Com s", "Com d", "Com z"),
            listenQuestion("De qual cidade Daniela é?", 0, "Ela diz “soy de Montevideo”.", "Montevidéu", "Bogotá", "Lima")
        )
    ),
    ListeningSession(
        "listen-es-02", "es", "Pré-A1 · Horas e rotina",
        "Horário da farmácia", "Horas com menos cuarto e y media",
        "La farmacia abre a las ocho y media de la mañana y cierra a las nueve menos cuarto de la noche.",
        "La farmacia abre a las ocho y media de la mañana y cierra a las nueve menos cuarto de la noche.",
        "A farmácia abre às oito e meia da manhã e fecha às quinze para as nove da noite.",
        questions = listOf(
            listenQuestion("A que horas a farmácia fecha?", 1, "“Nueve menos cuarto” equivale a 20h45 (quinze para as nove).", "21h15", "20h45", "20h30"),
            listenQuestion("Quando ela abre?", 0, "“Ocho y media” é 8h30.", "8h30", "8h15", "9h00")
        )
    ),
    ListeningSession(
        "listen-es-03", "es", "A1 · Casa e convivência",
        "Dividindo as tarefas de casa", "Imperativo e rotina doméstica",
        "Hoy me toca lavar los platos, pero tú puedes sacar la basura antes de las ocho, por favor.",
        "Hoy me toca lavar los platos, pero tú puedes sacar la basura antes de las ocho, por favor.",
        "Hoje é a minha vez de lavar a louça, mas você pode levar o lixo para fora antes das oito, por favor.",
        questions = listOf(
            listenQuestion("Quem vai lavar a louça hoje?", 0, "“Hoy me toca lavar los platos” indica quem está falando.", "Quem está falando", "O ouvinte", "A vizinha"),
            listenQuestion("O que precisa ser feito antes das oito?", 2, "“Sacar la basura” é tirar o lixo.", "Limpar a sala", "Dobrar os lençóis", "Tirar o lixo")
        )
    ),
    ListeningSession(
        "listen-es-04", "es", "A1 · Alimentação e compras",
        "Compras na feira", "Preços, pesos e troco",
        "Quiero medio kilo de tomates maduros y un paquete de arroz. Aquí tiene un billete de diez euros.",
        "Quiero medio kilo de tomates maduros y un paquete de arroz. Aquí tiene un billete de diez euros.",
        "Quero meio quilo de tomates maduros e um pacote de arroz. Aqui está uma nota de dez euros.",
        questions = listOf(
            listenQuestion("Qual quantidade de tomates foi pedida?", 1, "“Medio kilo” significa meio quilo.", "Um quilo", "Meio quilo", "Dois quilos"),
            listenQuestion("Como o cliente paga?", 2, "Com uma nota (“billete”) de dez euros.", "Com cartão", "Com moedas", "Com uma nota de dez euros")
        )
    ),
    ListeningSession(
        "listen-es-05", "es", "A1 · Cidade e viagem",
        "Instruções na estação", "Andén, retraso e troca de linha",
        "El tren hacia Córdoba sale del andén cuatro con diez minutos de retraso. Hay que cambiar de línea en la estación central.",
        "El tren hacia Córdoba sale del andén cuatro con diez minutos de retraso. Hay que cambiar de línea en la estación central.",
        "O trem para Córdoba sai da plataforma quatro com dez minutos de atraso. É preciso trocar de linha na estação central.",
        questions = listOf(
            listenQuestion("De qual plataforma o trem sai?", 1, "“Andén cuatro” é plataforma quatro.", "Plataforma 3", "Plataforma 4", "Plataforma 10"),
            listenQuestion("Quanto tempo o trem está atrasado?", 0, "“Diez minutos de retraso”.", "10 minutos", "15 minutos", "20 minutos")
        )
    ),
    ListeningSession(
        "listen-es-06", "es", "A1 · Conversas e revisão",
        "Plano para o domingo", "Ir a + infinitivo e en vez de",
        "El sábado va a llover mucho, así que vamos a visitar el museo en vez de caminar por la plaza.",
        "El sábado va a llover mucho, así que vamos a visitar el museo en vez de caminar por la plaza.",
        "No sábado vai chover muito, então vamos visitar o museu em vez de caminhar pela praça.",
        questions = listOf(
            listenQuestion("Por que mudaram o plano de sábado?", 2, "Vai chover muito (“va a llover mucho”).", "O museu fecha no domingo", "Eles perderam o ônibus", "Vai chover muito"),
            listenQuestion("O que decidiram fazer?", 1, "Vão visitar o museu.", "Ir ao cinema", "Visitar o museu", "Jantar em casa")
        )
    ),
    ListeningSession(
        "listen-es-07", "es", "A1+ · Armadilhas e precisão",
        "Falsos cognatos no escritório", "Oficina, vaso, copa e exquisito",
        "Después de la reunión en la oficina, brindamos con una copa de jugo y comimos una tarta exquisita.",
        "Después de la reunión en la oficina, brindamos con una copa de jugo y comimos una tarta exquisita.",
        "Depois da reunião no escritório, brindamos com uma taça de suco e comemos uma torta deliciosa.",
        questions = listOf(
            listenQuestion("Onde foi a reunião?", 0, "Em espanhol, “oficina” significa escritório.", "No escritório", "Na oficina mecânica", "Na padaria"),
            listenQuestion("Como estava a torta?", 2, "“Exquisita” significa deliciosa, saborosa.", "Salgada", "Comida estranha", "Deliciosa")
        )
    ),
    ListeningSession(
        "listen-es-08", "es", "A1+ · Armadilhas e precisão",
        "Contraste pero vs perro", "Vibração simples vs múltipla do R",
        "Quiero adoptar un perro tranquilo, pero mi apartamento tiene un balcón pequeño.",
        "Quiero adoptar un perro tranquilo, pero mi apartamento tiene un balcón pequeño.",
        "Quero adotar um cachorro tranquilo, mas meu apartamento tem uma varanda pequena.",
        minimalPairContrast = "pero / perro",
        questions = listOf(
            listenQuestion("O que a pessoa quer adotar?", 1, "“Perro” com rr forte significa cachorro.", "Um gato", "Um cachorro", "Um pássaro"),
            listenQuestion("Qual é a limitação do apartamento?", 0, "A varanda é pequena (“balcón pequeño”).", "Varanda pequena", "Fica no quarto andar", "Não permite visitas")
        )
    ),
    ListeningSession(
        "listen-es-09", "es", "A1+ · Armadilhas e precisão",
        "Heterogenéricos na cozinha", "La sal, la leche, el viaje e el puente",
        "Antes del viaje, guarda la leche en la nevera y pon la sal sobre el mostrador junto al puente de madera.",
        "Antes del viaje, guarda la leche en la nevera y pon la sal sobre el mostrador junto al puente de madera.",
        "Antes da viagem, guarde o leite na geladeira e coloque o sal sobre o balcão perto da ponte de madeira.",
        questions = listOf(
            listenQuestion("O que deve ir para a geladeira?", 2, "“La leche” é feminino em espanhol e significa o leite.", "O sal", "O suco", "O leite"),
            listenQuestion("Onde deve ficar o sal?", 0, "Sobre o balcão (“sobre el mostrador”).", "Sobre o balcão", "Dentro da mochila", "Na prateleira alta")
        )
    ),
    ListeningSession(
        "listen-es-10", "es", "A1+ · Relações e pronomes",
        "Por e para no trabalho", "Causa, meio e prazo",
        "Gracias por revisar el texto tan rápido; necesito la versión final para el jueves por correo electrónico.",
        "Gracias por revisar el texto tan rápido; necesito la versión final para el jueves por correo electrónico.",
        "Obrigado por revisar o texto tão rápido; preciso da versão final para quinta-feira por e-mail.",
        questions = listOf(
            listenQuestion("Qual é o prazo da versão final?", 1, "“Para el jueves” marca o prazo na quinta-feira.", "Quarta-feira", "Quinta-feira", "Sexta-feira"),
            listenQuestion("Como o texto deve ser enviado?", 0, "“Por correo electrónico” indica e-mail.", "Por e-mail", "Impresso na recepção", "Por mensagem de voz")
        )
    ),
    ListeningSession(
        "listen-es-11", "es", "A1+ · Variações e passado inicial",
        "Diferença entre caro e carro", "Contraste r simples vs rr",
        "En esta ciudad un carro nuevo es muy caro, así que prefiero caminar o ir en metro.",
        "En esta ciudad un carro nuevo es muy caro, así que prefiero caminar o ir en metro.",
        "Nesta cidade um carro novo é muito caro, então prefiro caminhar ou ir de metrô.",
        minimalPairContrast = "caro / carro",
        questions = listOf(
            listenQuestion("O que é caro na cidade?", 2, "“Un carro nuevo” (com rr) é caro.", "O metrô", "O aluguel", "Um carro novo"),
            listenQuestion("Como a pessoa prefere se locomover?", 1, "Caminhar ou ir de metrô.", "De táxi", "A pé ou de metrô", "De bicicleta")
        )
    ),
    ListeningSession(
        "listen-es-12", "es", "A2 · Passados e futuro",
        "Interrupção na caminhada", "Imperfecto vs Indefinido",
        "Mientras caminaba hacia el mercado bajo el sol, empezó a llover fuerte y entré en una librería.",
        "Mientras caminaba hacia el mercado bajo el sol, empezó a llover fuerte y entré en una librería.",
        "Enquanto eu caminhava até o mercado sob o sol, começou a chover forte e entrei em uma livraria.",
        questions = listOf(
            listenQuestion("Para onde a pessoa estava indo?", 0, "Ela caminhava em direção ao mercado.", "Para o mercado", "Para o trabalho", "Para a farmácia"),
            listenQuestion("Onde ela se abrigou da chuva?", 2, "Ela entrou em uma livraria (“entré en una librería”).", "Em um café", "Na biblioteca", "Em uma livraria")
        )
    ),
    ListeningSession(
        "listen-es-13", "es", "A2 · Comparações, obrigação e conectores",
        "Escolhendo o trajeto", "Comparativos e conectores",
        "El tren es tan rápido como el autobús; sin embargo, el tren resulta más cómodo porque tiene espacio para las maletas.",
        "El tren es tan rápido como el autobús; sin embargo, el tren resulta más cómodo porque tiene espacio para las maletas.",
        "O trem é tão rápido quanto o ônibus; no entanto, o trem é mais confortável porque tem espaço para as malas.",
        questions = listOf(
            listenQuestion("Em que os dois meios são iguais?", 1, "“Tan rápido como” compara a velocidade.", "No preço", "Na velocidade", "No horário noturno"),
            listenQuestion("Por que o trem é mais confortável?", 0, "Porque tem espaço para as malas.", "Tem espaço para as malas", "Chega direto ao hotel", "Inclui café da manhã")
        )
    ),
    ListeningSession(
        "listen-es-14", "es", "A2 · Vida cotidiana e trabalho",
        "Problema no aquecimento", "Vocabulário de aluguel e reparo",
        "La calefacción dejó de funcionar anoche, así que el casero enviará al técnico mañana entre las diez y las doce.",
        "La calefacción dejó de funcionar anoche, así que el casero enviará al técnico mañana entre las diez y las doce.",
        "O aquecimento parou de funcionar ontem à noite, então o proprietário enviará o técnico amanhã entre dez e doze horas.",
        questions = listOf(
            listenQuestion("O que parou de funcionar?", 2, "“La calefacción” é o aquecimento.", "O elevador", "A fechadura", "O aquecimento"),
            listenQuestion("Em qual horário o técnico irá?", 1, "Entre as dez e as doze (“entre las diez y las doce”).", "Entre 8h e 10h", "Entre 10h e 12h", "Às 15h")
        )
    ),
    ListeningSession(
        "listen-es-15", "es", "A2 · Vida cotidiana e trabalho",
        "Orientação médica", "Sintomas e prescrição",
        "Como no tienes fiebre, solo debes tomar una pastilla cada ocho horas durante tres días y beber abundante agua.",
        "Como no tienes fiebre, solo debes tomar una pastilla cada ocho horas durante tres días y beber abundante agua.",
        "Como você não está com febre, só deve tomar um comprimido a cada oito horas durante três dias e beber bastante água.",
        questions = listOf(
            listenQuestion("Qual é o intervalo entre os comprimidos?", 0, "“Cada ocho horas” significa a cada oito horas.", "A cada 8 horas", "A cada 12 horas", "Apenas antes de dormir"),
            listenQuestion("Por quantos dias deve tomar?", 2, "“Durante tres días”.", "Dois dias", "Cinco dias", "Três dias")
        )
    ),
    ListeningSession(
        "listen-es-16", "es", "A2 · Vida cotidiana e trabalho",
        "Contraste casa vs caza", "Distinção de seseo/distinción e contexto",
        "Desde la ventana de nuestra casa se ve el bosque tranquilo, donde está prohibida la caza.",
        "Desde la ventana de nuestra casa se ve el bosque tranquilo, donde está prohibida la caza.",
        "Da janela da nossa casa vê-se a floresta tranquila, onde a caça é proibida.",
        minimalPairContrast = "casa / caza",
        questions = listOf(
            listenQuestion("O que se vê da janela?", 1, "Vê-se a floresta tranquila (“el bosque tranquilo”).", "Uma praça movimentada", "Uma floresta tranquila", "Um rio largo"),
            listenQuestion("O que é proibido no local?", 0, "“Está prohibida la caza” significa que a caça é proibida.", "A caça", "A entrada de bicicletas", "O estacionamento")
        )
    )
)

val speakingActivities: List<SpeakingActivity> = listOf(
    SpeakingActivity("speak-en-01", "en", "Pré-A1 · Pessoas e contatos", "Apresentação com preferência de nome",
        "Hello, my name is Rafael, but please call me Rafa.", "Olá, meu nome é Rafael, mas por favor me chame de Rafa.",
        "Pronuncie o 'r' inicial de Rafael suave, sem som forte de 'rr' do português."),
    SpeakingActivity("speak-en-02", "en", "Pré-A1 · Pessoas e contatos", "Origem e profissão",
        "I am from Brazil and I work as an engineer.", "Eu sou do Brasil e trabalho como engenheiro.",
        "Faça a ligação suave entre 'an' e 'engineer': /ən endʒɪˈnɪr/."),
    SpeakingActivity("speak-en-03", "en", "Pré-A1 · Números e rotina", "Informar horário exato",
        "My morning class starts at half past eight.", "Minha aula da manhã começa às oito e meia.",
        "Em 'half', o 'l' é mudo: pronuncie /hæf/ ou /hɑːf/."),
    SpeakingActivity("speak-en-04", "en", "Pré-A1 · Números e rotina", "Rotina matinal",
        "I wake up at six and make coffee before work.", "Acordo às seis e faço café antes do trabalho.",
        "Lembre-se de não adicionar uma vogal extra depois de 'make' ou 'work'."),
    SpeakingActivity("speak-en-05", "en", "A1 · Casa e convivência", "Localizar objetos",
        "The keys are inside the top drawer next to the lamp.", "As chaves estão dentro da gaveta de cima ao lado da luminária.",
        "Marque bem o 'th' de 'the' colocando a ponta da língua entre os dentes."),
    SpeakingActivity("speak-en-06", "en", "A1 · Casa e convivência", "Pedir ajuda em casa",
        "Can you wash the dishes while I take out the trash?", "Você pode lavar a louça enquanto eu tiro o lixo?",
        "Em 'trash', o 'r' vem logo após o 't' sem inserir vogal entre eles."),
    SpeakingActivity("speak-en-07", "en", "A1 · Alimentação e compras", "Pedido no restaurante",
        "I would like the grilled chicken without onions, please.", "Eu gostaria do frango grelhado sem cebola, por favor.",
        "O 'l' em 'would' é silencioso (/wʊd/).", "would / good"),
    SpeakingActivity("speak-en-08", "en", "A1 · Alimentação e compras", "Provar roupa na loja",
        "Excuse me, where is the fitting room? This shirt is too small.", "Com licença, onde fica o provador? Esta camisa está pequena demais.",
        "Dê ênfase em 'too' para reforçar que está pequena além da conta."),
    SpeakingActivity("speak-en-09", "en", "A1 · Cidade e transporte", "Pedir direção",
        "Could you tell me how to get to the train station?", "Você poderia me dizer como chegar à estação de trem?",
        "Mantenha a entonação subindo suavemente no final da pergunta educada."),
    SpeakingActivity("speak-en-10", "en", "A1 · Cidade e transporte", "Desembarcar do ônibus",
        "We need to get off at the next stop after the bridge.", "Precisamos descer no próximo ponto depois da ponte.",
        "Ligue 'get off' com fluidez: /ɡet ɔːf/."),
    SpeakingActivity("speak-en-11", "en", "A1 · Viagem e serviços", "Check-in no hotel",
        "I have a reservation under Silva for two nights.", "Tenho uma reserva em nome de Silva para duas noites.",
        "Em 'reservation', o segundo 's' tem som de /z/."),
    SpeakingActivity("speak-en-12", "en", "A1 · Viagem e serviços", "Pedir ajuda ao se perder",
        "Sorry, could you speak a little more slowly, please?", "Desculpe, você poderia falar um pouco mais devagar, por favor?",
        "Não insira um 'i' antes de 'speak' ou 'slowly'; comece direto no /s/."),
    SpeakingActivity("speak-en-13", "en", "A1 · Conversas e recados", "Convite para almoçar",
        "Would you like to join us for lunch on Sunday?", "Você gostaria de almoçar com a gente no domingo?",
        "Pronuncie 'lunch' com 'ch' forte /tʃ/ no final, e não som de 'x'."),
    SpeakingActivity("speak-en-14", "en", "A1 · Conversas e recados", "Deixar recado rápido",
        "Tell Ana that I am on my way and will be there soon.", "Diga à Ana que estou a caminho e chego logo.",
        "Diferencie 'there' (/ðer/) de 'here' mantendo a língua entre os dentes no 'th'."),
    SpeakingActivity("speak-en-15", "en", "A1+ · Estrutura e armadilhas", "Clima com sujeito obrigatório",
        "It is raining hard outside, so take an umbrella.", "Está chovendo forte lá fora, então leve um guarda-chuva.",
        "Comece sempre com 'It is' sem omitir o sujeito."),
    SpeakingActivity("speak-en-16", "en", "A1+ · Estrutura e armadilhas", "Terceira pessoa bem marcada",
        "My sister teaches math and watches the news every night.", "Minha irmã ensina matemática e assiste ao noticiário toda noite.",
        "Pronuncie a sílaba extra /ɪz/ no final de 'teaches' e 'watches'."),
    SpeakingActivity("speak-en-17", "en", "A1+ · Estrutura e armadilhas", "Falso cognato na prática",
        "Actually, my parents work near the city library.", "Na verdade, meus pais trabalham perto da biblioteca da cidade.",
        "Pronuncie 'library' com três sílabas claras: /ˈlaɪ.brer.i/."),
    SpeakingActivity("speak-en-18", "en", "A1+ · Estrutura e armadilhas", "Contrastando do e make",
        "I usually do the laundry on Saturday and make dinner at home.", "Costumo lavar a roupa no sábado e fazer o jantar em casa.",
        "Destaque a diferença de sentido entre 'do the laundry' e 'make dinner'."),
    SpeakingActivity("speak-en-19", "en", "A1+ · Espaço, tempo e posse", "Preposições in, on e at",
        "She is sitting on the train and arriving at noon.", "Ela está sentada no trem e chega ao meio-dia.",
        "Use 'on' para o trem e 'at' para noon sem pausa desnecessária."),
    SpeakingActivity("speak-en-20", "en", "A1+ · Espaço, tempo e posse", "Posse com 's e pronome",
        "That green backpack isn't mine; it's Lucas's.", "Aquela mochila verde não é minha; é do Lucas.",
        "Pronuncie /ˈluːkəsɪz/ no genitivo de nomes terminados em 's'."),
    SpeakingActivity("speak-en-21", "en", "A1+ · Ações e passado inicial", "Finais regulares em -ed",
        "We walked along the beach and watched a movie.", "Caminhamos pela praia e assistimos a um filme.",
        "Em 'walked' e 'watched', o -ed final tem som seco de /t/, sem criar sílaba extra.", "walk / work"),
    SpeakingActivity("speak-en-22", "en", "A1+ · Ações e passado inicial", "Pergunta no passado",
        "Where did you buy those comfortable running shoes?", "Onde você comprou aqueles tênis de corrida confortáveis?",
        "Pronuncie 'comfortable' em três sílabas naturais: /ˈkʌmf.tər.bəl/."),
    SpeakingActivity("speak-en-23", "en", "A2 · Comparações e escolhas", "Comparando cidades",
        "This neighborhood is quieter and greener than downtown.", "Este bairro é mais tranquilo e mais verde do que o centro.",
        "Pronuncie 'quieter' em três sílabas: /ˈkwaɪ.ə.tər/."),
    SpeakingActivity("speak-en-24", "en", "A2 · Comparações e escolhas", "Adjetivos -ed vs -ing",
        "I felt really tired because the hike was very tiring.", "Eu me senti muito cansado porque a trilha foi muito cansativa.",
        "Contraste a terminação curta /d/ de 'tired' com /ɪŋ/ nasalizado de 'tiring'.", "tired / tiring"),
    SpeakingActivity("speak-en-25", "en", "A2 · Futuro, modais e conselhos", "Decisão imediata com will",
        "Don't carry that heavy box alone; I'll help you right now.", "Não carregue essa caixa pesada sozinho; eu te ajudo agora.",
        "Pratique a contração 'I'll' (/aɪl/) conectando com 'help'."),
    SpeakingActivity("speak-en-26", "en", "A2 · Futuro, modais e conselhos", "Conselhos com should",
        "You should back up your photos before updating your phone.", "Você deveria fazer backup das suas fotos antes de atualizar o celular.",
        "O 'l' em 'should' é mudo (/ʃʊd/)."),
    SpeakingActivity("speak-en-27", "en", "A2 · Experiências e conexão de ideias", "Experiência com Present Perfect",
        "Have you ever traveled by train through the mountains?", "Você já viajou de trem pelas montanhas?",
        "Mantenha o ritmo ligado em 'Have you ever' sem pausar em cada palavra."),
    SpeakingActivity("speak-en-28", "en", "A2 · Experiências e conexão de ideias", "Ação interrompida no passado",
        "I was cooking dinner when the lights suddenly went out.", "Eu estava fazendo o jantar quando a luz acabou de repente.",
        "Enfatize 'suddenly' para destacar a interrupção."),
    SpeakingActivity("speak-en-29", "en", "A2 · Verbos e padrões úteis", "Phrasal verb com pronome",
        "Please turn the lights off before you leave, or turn them off now.", "Por favor, apague as luzes antes de sair, ou apague-as agora.",
        "Em 'turn them off', reduza o 'them' naturalmente sem perder o ritmo."),
    SpeakingActivity("speak-en-30", "en", "A2 · Verbos e padrões úteis", "Pergunta indireta polida",
        "Could you tell me what time the museum opens today?", "Você poderia me dizer a que horas o museu abre hoje?",
        "Lembre-se de não inverter 'the museum opens' no final da frase."),
    SpeakingActivity("speak-en-31", "en", "A2 · Casa, serviços e rotina", "Relatar vazamento",
        "There is a small leak under the sink, so we need a plumber.", "Há um pequeno vazamento embaixo da pia, então precisamos de um encanador.",
        "Em 'plumber', o 'b' é silencioso (/ˈplʌm.ər/)."),
    SpeakingActivity("speak-en-32", "en", "A2 · Trabalho e estudos", "Falar de pontos fortes",
        "My main strength is organizing deadlines and helping teammates.", "Meu ponto forte principal é organizar prazos e ajudar os colegas.",
        "Pronuncie 'strength' fechando com /ŋθ/, sem acrescentar vogal final."),
    SpeakingActivity("speak-en-33", "en", "A2 · Saúde e bem-estar", "Descrever sintomas",
        "I've had a sore throat and a mild cough since yesterday.", "Estou com dor de garganta e tosse leve desde ontem.",
        "Em 'cough', o 'gh' tem som de /f/: /kɔːf/."),
    SpeakingActivity("speak-en-34", "en", "A2 · Viagem e imprevistos", "Reclamar de cobrança",
        "Excuse me, I think we were overcharged on this hotel bill.", "Com licença, acho que fomos cobrados a mais nesta conta do hotel.",
        "Articule o 'ch' de 'overcharged' com firmeza (/tʃ/)."),
    SpeakingActivity("speak-en-35", "en", "A2 · Cultura e interação social", "Discordar com diplomacia",
        "I see your point, though I think a hybrid plan works better.", "Entendo seu ponto de vista, embora eu ache que um plano híbrido funciona melhor.",
        "Em 'though', o 'gh' é mudo (/ðoʊ/)."),
    SpeakingActivity("speak-en-36", "en", "A2 · Cultura e interação social", "Contraste live vs leave na frase",
        "I live ten minutes from work, so I leave home at eight.", "Moro a dez minutos do trabalho, então saio de casa às oito.",
        "Alongue claramente a vogal de 'leave' (/iː/) em relação à vogal curta de 'live' (/ɪ/).", "live / leave"),

    SpeakingActivity("speak-es-01", "es", "Pré-A1 · Pessoas e apresentações", "Apresentação pessoal natural",
        "Hola, me llamo Camila, soy de Brasil y vivo cerca del parque.", "Oi, me chamo Camila, sou do Brasil e moro perto do parque.",
        "Em 'Brasil', pronuncie o 'l' final com a ponta da língua no céu da boca, não com som de 'u'."),
    SpeakingActivity("speak-es-02", "es", "Pré-A1 · Pessoas e apresentações", "Uso de ñ em família",
        "Mi hermana pequeña estudia español todos los días.", "Minha irmã caçula estuda espanhol todos os dias.",
        "Pronuncie 'ñ' semelhante ao 'nh' do português em 'pequeña' e 'español'."),
    SpeakingActivity("speak-es-03", "es", "Pré-A1 · Horas e rotina", "Dizer as horas e rotina",
        "Me levanto a las seis y media y desayuno antes de salir.", "Levanto às seis e meia e tomo café da manhã antes de sair.",
        "Pronuncie o 's' final de 'las' e 'seis' claramente sem som de 'sh'."),
    SpeakingActivity("speak-es-04", "es", "Pré-A1 · Horas e rotina", "Marcar compromisso",
        "La cita médica es el próximo jueves a las tres menos cuarto.", "A consulta médica é na próxima quinta-feira às quinze para as três.",
        "Em 'jueves', o 'j' inicial tem som aspirado forte na garganta (/x/)."),
    SpeakingActivity("speak-es-05", "es", "A1 · Casa e convivência", "Localizar objetos na sala",
        "Las llaves están encima de la mesa, detrás de los libros.", "As chaves estão em cima da mesa, atrás dos livros.",
        "Mantenha o 'e' de 'mesa' bem fechado e claro, sem abrir para 'é'."),
    SpeakingActivity("speak-es-06", "es", "A1 · Casa e convivência", "Dividir tarefas",
        "¿Puedes abrir la ventana mientras yo barro el suelo?", "Você pode abrir a janela enquanto eu varro o chão?",
        "Vibração múltipla no 'rr' de 'barro' com a ponta da língua."),
    SpeakingActivity("speak-es-07", "es", "A1 · Alimentação e compras", "Pedir sem ingredientes",
        "Quisiera la sopa de verduras y un vaso de agua sin hielo.", "Gostaria da sopa de legumes e de um copo de água sem gelo.",
        "Lembre que 'v' em 'vaso' e 'verduras' soa quase como um 'b' suave em espanhol."),
    SpeakingActivity("speak-es-08", "es", "A1 · Alimentação e compras", "Conferir preço e tamanho",
        "¿Cuánto cuesta esta camisa y dónde está el probador?", "Quanto custa esta camisa e onde fica o provador?",
        "Marque a sílaba tônica de 'cuánto' no início da pergunta."),
    SpeakingActivity("speak-es-09", "es", "A1 · Cidade e viagem", "Pedir direção na rua",
        "Sigue recto hasta el semáforo y dobla a la izquierda.", "Siga em frente até o semáforo e vire à esquerda.",
        "Pronuncie 'semáforo' com tônica clara no 'má'."),
    SpeakingActivity("speak-es-10", "es", "A1 · Cidade e viagem", "No hotel",
        "Tengo una reserva a nombre de Costa para dos noches.", "Tenho uma reserva em nome de Costa para duas noites.",
        "Pronuncie o 'ch' de 'noches' como 'tch' suave, mantendo o 'e' final limpo."),
    SpeakingActivity("speak-es-11", "es", "A1 · Conversas e revisão", "Propor troca de plano",
        "¿Quedamos el domingo en vez del sábado por la tarde?", "Marcamos para domingo em vez de sábado à tarde?",
        "Em 'en vez de', o 'z' tem som de /s/ na América Latina ou /θ/ na Espanha."),
    SpeakingActivity("speak-es-12", "es", "A1+ · Armadilhas e precisão", "Falsos cognatos em frase",
        "Trabajo en una oficina grande y tengo una copa de agua.", "Trabalho em um escritório grande e tenho uma taça de água.",
        "Observe a diferença entre 'vaso' (copo) e 'copa' (taça)."),
    SpeakingActivity("speak-es-13", "es", "A1+ · Armadilhas e precisão", "Contraste r simples e rr",
        "Quiero un perro tranquilo, pero el piso es pequeño.", "Quero um cachorro tranquilo, mas o apartamento é pequeno.",
        "Capriche na vibração dupla de 'perro' para não confundir com 'pero'.", "pero / perro"),
    SpeakingActivity("speak-es-14", "es", "A1+ · Armadilhas e precisão", "Heterogenéricos corretos",
        "El viaje fue largo, pero el puente y el paisaje eran preciosos.", "A viagem foi longa, mas a ponte e a paisagem eram lindas.",
        "Mantenha o artigo masculino 'el' diante de 'viaje', 'puente' e 'paisaje'."),
    SpeakingActivity("speak-es-15", "es", "A1+ · Relações e pronomes", "Diferença entre por e para",
        "Gracias por el mensaje; necesito la respuesta para mañana.", "Obrigado pela mensagem; preciso da resposta para amanhã.",
        "Separe claramente 'por' (motivo do agradecimento) e 'para' (prazo)."),
    SpeakingActivity("speak-es-16", "es", "A1+ · Relações e pronomes", "Uso natural de gustar",
        "Me encantan las frutas frescas, pero me duelen los pies hoy.", "Adoro frutas frescas, mas meus pés doem hoje.",
        "Use verbos no plural ('encantan', 'duelen') concordando com 'frutas' e 'pies'."),
    SpeakingActivity("speak-es-17", "es", "A1+ · Variações e passado inicial", "Vocabulário latino vs espanhol",
        "En México tomo el carro y en Madrid tomo el coche.", "No México pego o carro e em Madri pego o carro.",
        "Contraste o 'rr' vibrante de 'carro' com o 'ch' de 'coche'.", "caro / carro"),
    SpeakingActivity("speak-es-18", "es", "A1+ · Variações e passado inicial", "Pretérito indefinido com acento",
        "Ayer hablé con mi jefa y compré los boletos del tren.", "Ontem falei com minha chefe e comprei as passagens de trem.",
        "Marque a tônica na última sílaba em 'hablé' e 'compré'."),
    SpeakingActivity("speak-es-19", "es", "A2 · Passados e futuro", "Indefinido irregular",
        "Tuve que ir al médico ayer, pero hoy ya estoy mejor.", "Tive que ir ao médico ontem, mas hoje já estou melhor.",
        "Lembre que 'tuve' tem 'u' claro e acento tônico na primeira sílaba."),
    SpeakingActivity("speak-es-20", "es", "A2 · Passados e futuro", "Narrativa combinada",
        "Mientras yo cocinaba la cena, sonó el timbre de la puerta.", "Enquanto eu cozinhava o jantar, tocou a campainha da porta.",
        "Acentue o final de 'sonó' para marcar bem o passado pontual."),
    SpeakingActivity("speak-es-21", "es", "A2 · Comparações, obrigação e conectores", "Comparar e recomendar",
        "Este camino es mejor, pero hay que salir más temprano.", "Este caminho é melhor, mas é preciso sair mais cedo.",
        "Pronuncie 'mejor' com o 'j' forte aspirado."),
    SpeakingActivity("speak-es-22", "es", "A2 · Vida cotidiana e trabalho", "Relatar defeito em casa",
        "Hay una avería en el baño y necesitamos llamar al fontanero.", "Há um problema no banheiro e precisamos chamar o encanador.",
        "Em 'fontanero', a sílaba forte é 'ne': fon-ta-NE-ro."),
    SpeakingActivity("speak-es-23", "es", "A2 · Vida cotidiana e trabalho", "No consultório médico",
        "Tengo fiebre desde ayer y me duele mucho la garganta.", "Estou com febre desde ontem e minha garganta dói muito.",
        "Fale com ritmo contínuo ligando 'desde ayer'."),
    SpeakingActivity("speak-es-24", "es", "A2 · Vida cotidiana e trabalho", "Reunião e entrega",
        "Ya adjunté el informe mensual y podemos empezar la reunión.", "Já anexei o relatório mensal e podemos começar a reunião.",
        "Pronuncie 'reunión' marcando a sílaba final tônica.")
)

val errorFixItems: List<ErrorFixItem> = listOf(
    ErrorFixItem(
        "err-en-01", "en", "A1+ · Estrutura e armadilhas",
        "Ela vai à escola todos os dias.",
        "She go to school every day.",
        "She goes to school every day.",
        "Concordância verbal", "en-third-person-s",
        "Na terceira pessoa do singular (he/she/it) no presente simples, verbos terminados em -o recebem -es: goes."
    ),
    ErrorFixItem(
        "err-en-02", "en", "A1+ · Estrutura e armadilhas",
        "Está chovendo muito hoje.",
        "Is raining very hard today.",
        "It is raining very hard today.",
        "Sujeito obrigatório", "en-dummy-subject",
        "Em inglês o verbo de clima não fica sem sujeito; use 'It' antes de 'is raining'.",
        listOf("It's raining very hard today.")
    ),
    ErrorFixItem(
        "err-en-03", "en", "A1+ · Estrutura e armadilhas",
        "Comprei duas camisas azuis.",
        "I bought two shirts blues.",
        "I bought two blue shirts.",
        "Ordem e plural do adjetivo", "en-adj-order",
        "Adjetivos em inglês vêm antes do substantivo e nunca vão para o plural."
    ),
    ErrorFixItem(
        "err-en-04", "en", "A1+ · Estrutura e armadilhas",
        "Meu irmão é engenheiro.",
        "My brother is engineer.",
        "My brother is an engineer.",
        "Artigo indefinido", "en-articles-professions",
        "Profissões no singular em inglês exigem artigo indefinido (a/an); antes de som vocálico, use 'an'."
    ),
    ErrorFixItem(
        "err-en-05", "en", "A1+ · Estrutura e armadilhas",
        "Onde sua irmã trabalha?",
        "Where does your sister works?",
        "Where does your sister work?",
        "Auxiliar e verbo base", "en-does-base",
        "Quando 'does' já está na pergunta, o verbo principal volta à forma base sem -s."
    ),
    ErrorFixItem(
        "err-en-06", "en", "A1+ · Estrutura e armadilhas",
        "Ela não gosta de café.",
        "She doesn't likes coffee.",
        "She doesn't like coffee.",
        "Auxiliar e verbo base", "en-doesnt-base",
        "Após 'doesn't', use o verbo sem -s: 'like'.",
        listOf("She does not like coffee.")
    ),
    ErrorFixItem(
        "err-en-07", "en", "A1+ · Estrutura e armadilhas",
        "Comprei um livro na livraria.",
        "I bought a book at the library.",
        "I bought a book at the bookstore.",
        "Falso cognato", "en-library-bookstore",
        "'Library' é biblioteca (onde se emprestam livros). Livraria é 'bookstore' ou 'bookshop'.",
        listOf("I bought a book at the bookshop.")
    ),
    ErrorFixItem(
        "err-en-08", "en", "A1+ · Estrutura e armadilhas",
        "Meus pais moram em Campinas.",
        "My relatives live in Campinas.",
        "My parents live in Campinas.",
        "Falso cognato", "en-parents-relatives",
        "'Relatives' são parentes em geral; pai e mãe são 'parents'."
    ),
    ErrorFixItem(
        "err-en-09", "en", "A1+ · Estrutura e armadilhas",
        "Preciso fazer minha lição de casa.",
        "I need to make my homework.",
        "I need to do my homework.",
        "Do vs Make", "en-do-make",
        "Tarefas escolares e trabalhos rotineiros usam o verbo 'do', não 'make'."
    ),
    ErrorFixItem(
        "err-en-10", "en", "A1+ · Espaço, tempo e posse",
        "A reunião é na segunda-feira às nove.",
        "The meeting is in Monday on nine.",
        "The meeting is on Monday at nine.",
        "Preposições de tempo", "en-prep-time",
        "Use 'on' para dias da semana e 'at' para horários específicos."
    ),
    ErrorFixItem(
        "err-en-11", "en", "A1+ · Espaço, tempo e posse",
        "Estou no ônibus agora.",
        "I am in the bus right now.",
        "I am on the bus right now.",
        "Preposições de lugar", "en-prep-transport",
        "Para transporte coletivo (bus, train, plane), usa-se 'on', não 'in'.",
        listOf("I'm on the bus right now.")
    ),
    ErrorFixItem(
        "err-en-12", "en", "A1+ · Espaço, tempo e posse",
        "A água está quente o suficiente.",
        "The water is enough warm.",
        "The water is warm enough.",
        "Posição de enough", "en-enough-position",
        "'Enough' vem sempre depois do adjetivo ('warm enough'), e antes de substantivos."
    ),
    ErrorFixItem(
        "err-en-13", "en", "A1+ · Ações e passado inicial",
        "Você foi ao mercado ontem?",
        "Did you went to the market yesterday?",
        "Did you go to the market yesterday?",
        "Passado com did", "en-did-base",
        "Em perguntas com 'did', o verbo principal permanece na forma base ('go')."
    ),
    ErrorFixItem(
        "err-en-14", "en", "A1+ · Ações e passado inicial",
        "Eu não vi o seu recado.",
        "I didn't saw your message.",
        "I didn't see your message.",
        "Passado com didn't", "en-didnt-base",
        "Depois de 'didn't', use o verbo na forma base ('see'), nunca no passado.",
        listOf("I did not see your message.")
    ),
    ErrorFixItem(
        "err-en-15", "en", "A2 · Comparações e escolhas",
        "Este trem é mais rápido do que aquele.",
        "This train is more faster than that one.",
        "This train is faster than that one.",
        "Duplo comparativo", "en-comparative-er",
        "Adjetivos curtos usam apenas '-er' ('faster'), sem 'more' antes."
    ),
    ErrorFixItem(
        "err-en-16", "en", "A2 · Comparações e escolhas",
        "Fiquei entediado durante a palestra.",
        "I was boring during the lecture.",
        "I was bored during the lecture.",
        "Adjetivos -ed vs -ing", "en-bored-boring",
        "'Boring' descreve algo chato; para o sentimento de uma pessoa, use 'bored'."
    ),
    ErrorFixItem(
        "err-en-17", "en", "A2 · Futuro, modais e conselhos",
        "Se chover amanhã, ficaremos em casa.",
        "If it will rain tomorrow, we will stay home.",
        "If it rains tomorrow, we will stay home.",
        "Primeira condicional", "en-first-conditional",
        "Na oração com 'if' na primeira condicional, usa-se o presente simples ('rains'), nunca 'will'.",
        listOf("If it rains tomorrow, we'll stay home.")
    ),
    ErrorFixItem(
        "err-en-18", "en", "A2 · Experiências e conexão de ideias",
        "Ela trabalha aqui há cinco anos.",
        "She works here since five years.",
        "She has worked here for five years.",
        "For vs since", "en-for-since",
        "Para duração contada até o presente, use 'has worked ... for five years' (não 'since').",
        listOf("She's worked here for five years.")
    ),
    ErrorFixItem(
        "err-en-19", "en", "A2 · Verbos e padrões úteis",
        "Gosto de cozinhar aos domingos.",
        "I enjoy to cook on Sundays.",
        "I enjoy cooking on Sundays.",
        "Gerúndio após enjoy", "en-enjoy-gerund",
        "O verbo 'enjoy' é sempre seguido por verbo com -ing ('cooking')."
    ),
    ErrorFixItem(
        "err-en-20", "en", "A2 · Verbos e padrões úteis",
        "Você sabe onde fica a saída?",
        "Do you know where is the exit?",
        "Do you know where the exit is?",
        "Pergunta indireta", "en-indirect-question",
        "Em perguntas indiretas após 'Do you know where...', a ordem volta a ser sujeito + verbo."
    ),
    ErrorFixItem(
        "err-en-21", "en", "A2 · Saúde e bem-estar",
        "Estou com dor de cabeça e febre.",
        "I have headache and fever.",
        "I have a headache and a fever.",
        "Artigo em sintomas", "en-symptoms-article",
        "Em inglês, sintomas contáveis como 'headache' e 'fever' pedem o artigo 'a'."
    ),
    ErrorFixItem(
        "err-en-22", "en", "A2 · Verbos e padrões úteis",
        "Apague a luz (apague-a) por favor.",
        "Turn off it, please.",
        "Turn it off, please.",
        "Phrasal verb separável", "en-phrasal-pronoun",
        "Com pronomes como 'it' ou 'them', o pronome fica entre o verbo e a partícula: 'Turn it off'."
    ),

    ErrorFixItem(
        "err-es-01", "es", "A1+ · Armadilhas e precisão",
        "Fiquei com vergonha na reunião.",
        "Estuve embarazada en la reunión.",
        "Me dio vergüenza en la reunión.",
        "Falso cognato", "es-embarazada",
        "'Embarazada' significa grávida em espanhol. Para vergonha, use 'me dio vergüenza' ou 'estuve avergonzada'.",
        listOf("Estuve avergonzada en la reunión.")
    ),
    ErrorFixItem(
        "err-es-02", "es", "A1+ · Armadilhas e precisão",
        "Trabalho em um escritório no centro.",
        "Trabajo en un escritorio en el centro.",
        "Trabajo en una oficina en el centro.",
        "Falso cognato", "es-oficina",
        "'Escritorio' é a mesa de trabalho; o lugar (escritório) em espanhol é 'oficina'."
    ),
    ErrorFixItem(
        "err-es-03", "es", "A1+ · Armadilhas e precisão",
        "Quero um copo de água, por favor.",
        "Quiero una copa de agua, por favor.",
        "Quiero un vaso de agua, por favor.",
        "Falso cognato", "es-vaso-copa",
        "'Copa' é taça (de vinho); copo comum em espanhol é 'vaso'."
    ),
    ErrorFixItem(
        "err-es-04", "es", "A1+ · Armadilhas e precisão",
        "A viagem foi muito tranquila.",
        "La viaje fue muy tranquila.",
        "El viaje fue muy tranquilo.",
        "Heterogenérico", "es-heterogenerico-viaje",
        "'Viaje' é masculino em espanhol ('el viaje'), portanto o adjetivo também concorda no masculino."
    ),
    ErrorFixItem(
        "err-es-05", "es", "A1+ · Armadilhas e precisão",
        "O leite está na geladeira.",
        "El leche está en la nevera.",
        "La leche está en la nevera.",
        "Heterogenérico", "es-heterogenerico-leche",
        "'Leche' é substantivo feminino em espanhol: 'la leche'."
    ),
    ErrorFixItem(
        "err-es-06", "es", "A1+ · Armadilhas e precisão",
        "Sim, eu quero chá verde.",
        "Si, yo quiero te verde.",
        "Sí, yo quiero té verde.",
        "Acento diacrítico", "es-diacriticos-si-te",
        "Use acento em 'sí' (afirmação) e 'té' (chá) para diferenciá-los de 'si' (se) e 'te' (pronome)."
    ),
    ErrorFixItem(
        "err-es-07", "es", "A1+ · Armadilhas e precisão",
        "Esta sala é muito grande.",
        "Esta sala es mucho grande.",
        "Esta sala es muy grande.",
        "Muy vs mucho", "es-muy-mucho",
        "Antes de adjetivos (como 'grande') e advérbios, usa-se sempre 'muy', nunca 'mucho'."
    ),
    ErrorFixItem(
        "err-es-08", "es", "A1+ · Relações e pronomes",
        "Obrigado pela sua ajuda hoje.",
        "Gracias para tu ayuda hoy.",
        "Gracias por tu ayuda hoy.",
        "Por vs para", "es-gracias-por",
        "Agradecimentos por um motivo usam sempre 'gracias por', nunca 'gracias para'."
    ),
    ErrorFixItem(
        "err-es-09", "es", "A1+ · Relações e pronomes",
        "Eu gosto muito de frutas frescas.",
        "Yo gusto mucho de frutas frescas.",
        "Me gustan mucho las frutas frescas.",
        "Verbo gustar", "es-gustar-plural",
        "Em espanhol não se diz 'gusto de'; usa-se 'me gusta/gustan' concordando com 'las frutas frescas' (plural)."
    ),
    ErrorFixItem(
        "err-es-10", "es", "A1+ · Relações e pronomes",
        "Já expliquei isso para ele ontem.",
        "Ya le lo expliqué ayer.",
        "Ya se lo expliqué ayer.",
        "Combinação de pronomes", "es-se-lo",
        "Antes de 'lo/la/los/las', o pronome 'le/les' muda obrigatoriamente para 'se': 'se lo expliqué'."
    ),
    ErrorFixItem(
        "err-es-11", "es", "A2 · Passados e futuro",
        "Ontem fui ao médico cedo.",
        "Ayer fui al médico temprano y tuvé que esperar.",
        "Ayer fui al médico temprano y tuve que esperar.",
        "Acentuação de irregulares", "es-indefinido-tuve",
        "Formas irregulares do indefinido como 'tuve', 'fui', 'hice' e 'dije' não levam acento gráfico."
    ),
    ErrorFixItem(
        "err-es-12", "es", "A2 · Passados e futuro",
        "Quando cheguei, eles já estavam dormindo.",
        "Cuando llegué, ellos ya durmieron.",
        "Cuando llegué, ellos ya dormían.",
        "Indefinido vs imperfecto", "es-imperfecto-fondo",
        "A ação que já estava em andamento no fundo da cena pede pretérito imperfecto ('dormían')."
    ),
    ErrorFixItem(
        "err-es-13", "es", "A2 · Comparações, obrigação e conectores",
        "Este trem é tão rápido quanto o carro.",
        "Este tren es tan rápido cuanto el coche.",
        "Este tren es tan rápido como el coche.",
        "Comparativo de igualdade", "es-tan-como",
        "Em espanhol, a estrutura de igualdade é 'tan ... como', e não 'tan ... cuanto'."
    ),
    ErrorFixItem(
        "err-es-14", "es", "A2 · Vida cotidiana e trabalho",
        "Há um vazamento no cano do banheiro.",
        "Hay una avería en la tubería del baño y llamé al encanador.",
        "Hay una avería en la tubería del baño y llamé al fontanero.",
        "Portuñol léxico", "es-fontanero",
        "Encanador em espanhol é 'fontanero' (ou 'plomero' em parte da América Latina).",
        listOf("Hay una avería en la tubería del baño y llamé al plomero.")
    )
)

val transformItems: List<TransformItem> = listOf(
    TransformItem(
        "trans-en-01", "en", "A1+ · Estrutura e armadilhas",
        "Passe para a forma negativa no presente.",
        "She works on Saturdays.",
        "She doesn't work on Saturdays.",
        listOf("She does not work on Saturdays."),
        "en-present-neg", "Use 'doesn't' + verbo base sem -s."
    ),
    TransformItem(
        "trans-en-02", "en", "A1+ · Estrutura e armadilhas",
        "Transforme em pergunta com does.",
        "He lives near the subway station.",
        "Does he live near the subway station?",
        emptyList(),
        "en-present-q", "Coloque 'Does' no início e retire o -s de 'lives'."
    ),
    TransformItem(
        "trans-en-03", "en", "A1+ · Estrutura e armadilhas",
        "Reescreva no plural mantendo o sentido geral.",
        "A dog is a loyal animal.",
        "Dogs are loyal animals.",
        emptyList(),
        "en-zero-article-plural", "Generalizações no plural dispensam artigo e usam 'are'."
    ),
    TransformItem(
        "trans-en-04", "en", "A1+ · Espaço, tempo e posse",
        "Substitua pelo pronome possessivo (sem repetir 'bag').",
        "This is my bag.",
        "This bag is mine.",
        listOf("This is mine."),
        "en-possessive-mine", "'Mine' substitui 'my bag' no final da frase."
    ),
    TransformItem(
        "trans-en-05", "en", "A1+ · Espaço, tempo e posse",
        "Use a forma com genitivo 's para mostrar que o carro pertence a Lucas.",
        "The car belongs to Lucas.",
        "It is Lucas's car.",
        listOf("It's Lucas's car.", "This is Lucas's car."),
        "en-genitive-s", "Coloque 's após o nome do possuidor antes do substantivo."
    ),
    TransformItem(
        "trans-en-06", "en", "A1+ · Ações e passado inicial",
        "Passe a frase para o passado simples usando yesterday.",
        "We go to the park on Sunday.",
        "We went to the park yesterday.",
        emptyList(),
        "en-past-went", "'Go' é irregular e torna-se 'went' no passado afirmativo."
    ),
    TransformItem(
        "trans-en-07", "en", "A1+ · Ações e passado inicial",
        "Transforme em negativa no passado.",
        "They bought the concert tickets.",
        "They didn't buy the concert tickets.",
        listOf("They did not buy the concert tickets."),
        "en-past-neg", "Use 'didn't' seguido da forma base 'buy'."
    ),
    TransformItem(
        "trans-en-08", "en", "A1+ · Ações e passado inicial",
        "Transforme em pergunta no passado.",
        "She saw her friend at the airport.",
        "Did she see her friend at the airport?",
        emptyList(),
        "en-past-q", "Comece com 'Did' e volte 'saw' para 'see'."
    ),
    TransformItem(
        "trans-en-09", "en", "A1+ · Ações e passado inicial",
        "Passe do presente simples para ação acontecendo agora (Present Continuous).",
        "I read the newspaper in the morning.",
        "I am reading the newspaper now.",
        listOf("I'm reading the newspaper now.", "I am reading the newspaper right now."),
        "en-pres-cont", "Combine 'am' + verbo com -ing para ação em andamento."
    ),
    TransformItem(
        "trans-en-10", "en", "A2 · Comparações e escolhas",
        "Reescreva comparando o metrô como mais rápido que o ônibus.",
        "The bus is slow and the subway is fast.",
        "The subway is faster than the bus.",
        emptyList(),
        "en-comp-faster", "Para adjetivos curtos, adicione '-er' e use 'than'."
    ),
    TransformItem(
        "trans-en-11", "en", "A2 · Comparações e escolhas",
        "Troque o foco da frase para o sentimento da pessoa usando -ed.",
        "The documentary was very interesting.",
        "I was very interested in the documentary.",
        listOf("I felt very interested in the documentary."),
        "en-ed-transform", "Quem sente o interesse fica 'interested'."
    ),
    TransformItem(
        "trans-en-12", "en", "A2 · Futuro, modais e conselhos",
        "Transforme em pedido educado usando Could you.",
        "Open the window, please.",
        "Could you open the window, please?",
        emptyList(),
        "en-polite-could", "'Could you + verbo base' deixa o pedido mais cortês."
    ),
    TransformItem(
        "trans-en-13", "en", "A2 · Futuro, modais e conselhos",
        "Transforme em conselho usando should.",
        "Drink more water every day.",
        "You should drink more water every day.",
        emptyList(),
        "en-should-advice", "Use 'You should' antes do verbo principal sem 'to'."
    ),
    TransformItem(
        "trans-en-14", "en", "A2 · Futuro, modais e conselhos",
        "Converta para um plano futuro já decidido com going to.",
        "We paint the bedroom on Saturday.",
        "We are going to paint the bedroom on Saturday.",
        listOf("We're going to paint the bedroom on Saturday."),
        "en-going-to", "Use 'are going to' antes do verbo principal para planos definidos."
    ),
    TransformItem(
        "trans-en-15", "en", "A2 · Experiências e conexão de ideias",
        "Transforme em pergunta sobre experiência de vida com ever.",
        "You have visited Salvador.",
        "Have you ever visited Salvador?",
        emptyList(),
        "en-ever-question", "Inverta 'Have' e 'you' e insira 'ever' antes do particípio."
    ),
    TransformItem(
        "trans-en-16", "en", "A2 · Experiências e conexão de ideias",
        "Passe para a negativa pendente com haven't ... yet.",
        "I have finished the report.",
        "I haven't finished the report yet.",
        listOf("I have not finished the report yet."),
        "en-yet-negative", "Troque 'have' por 'haven't' e adicione 'yet' ao final."
    ),
    TransformItem(
        "trans-en-17", "en", "A2 · Experiências e conexão de ideias",
        "Una as duas ideias indicando causa com because.",
        "I stayed home. I had a mild fever.",
        "I stayed home because I had a mild fever.",
        emptyList(),
        "en-because-join", "'Because' introduz o motivo logo após a consequência."
    ),
    TransformItem(
        "trans-en-18", "en", "A2 · Experiências e conexão de ideias",
        "Una com contraste usando although no início.",
        "It was cold. We walked on the beach.",
        "Although it was cold, we walked on the beach.",
        emptyList(),
        "en-although-join", "'Although' introduz a concessão antes da vírgula."
    ),
    TransformItem(
        "trans-en-19", "en", "A2 · Verbos e padrões úteis",
        "Substitua 'the lights' pelo pronome 'them' dentro do phrasal verb.",
        "Please turn off the lights.",
        "Please turn them off.",
        emptyList(),
        "en-phrasal-split", "Pronomes objetos entram no meio de phrasal verbs separáveis."
    ),
    TransformItem(
        "trans-en-20", "en", "A2 · Verbos e padrões úteis",
        "Transforme em pergunta indireta começando com Do you know.",
        "What time does the bank open?",
        "Do you know what time the bank opens?",
        emptyList(),
        "en-indirect-opens", "Na pergunta indireta, 'does' desaparece e 'open' ganha -s."
    ),
    TransformItem(
        "trans-en-21", "en", "A2 · Verbos e padrões úteis",
        "Reescreva na voz passiva no passado.",
        "They built this bridge fifty years ago.",
        "This bridge was built fifty years ago.",
        emptyList(),
        "en-passive-was-built", "Use 'was + particípio (built)' focando na ponte."
    ),
    TransformItem(
        "trans-en-22", "en", "A2 · Cultura e interação social",
        "Expresse a mesma ideia começando com In my opinion.",
        "Public transit needs more buses.",
        "In my opinion, public transit needs more buses.",
        emptyList(),
        "en-opinion-intro", "Marcadores como 'In my opinion' suavizam afirmações."
    ),

    TransformItem(
        "trans-es-01", "es", "A1+ · Armadilhas e precisão",
        "Passe o substantivo e o adjetivo para a forma plural.",
        "La oficina es moderna.",
        "Las oficinas son modernas.",
        emptyList(),
        "es-plural-agree", "Artigo, substantivo, verbo e adjetivo concordam no plural."
    ),
    TransformItem(
        "trans-es-02", "es", "A1+ · Armadilhas e precisão",
        "Substitua 'La comida' por 'El viaje' e faça a concordância correta dos adjetivos.",
        "La comida fue corta, pero buena.",
        "El viaje fue corto, pero bueno.",
        emptyList(),
        "es-viaje-masc", "'El viaje' é masculino e pede 'corto' e 'bueno'."
    ),
    TransformItem(
        "trans-es-03", "es", "A1+ · Armadilhas e precisão",
        "Passe para a forma negativa.",
        "Él siempre llega temprano a la reunión.",
        "Él nunca llega temprano a la reunión.",
        listOf("Él no llega temprano a la reunión."),
        "es-neg-nunca", "Substitua 'siempre' por 'nunca' ou use 'no' antes do verbo."
    ),
    TransformItem(
        "trans-es-04", "es", "A1+ · Relações e pronomes",
        "Substitua 'el libro' pelo pronome direto lo.",
        "Compré el libro ayer.",
        "Lo compré ayer.",
        emptyList(),
        "es-lo-direct", "O pronome 'lo' vem antes do verbo conjugado."
    ),
    TransformItem(
        "trans-es-05", "es", "A1+ · Relações e pronomes",
        "Combine os dois pronomes antes do verbo (se lo).",
        "Entregué el informe a la jefa.",
        "Se lo entregué.",
        emptyList(),
        "es-se-lo-transform", "'Le' muda para 'se' antes de 'lo'."
    ),
    TransformItem(
        "trans-es-06", "es", "A1+ · Relações e pronomes",
        "Passe a frase com gustar para o plural.",
        "Me gusta la fruta fresca.",
        "Me gustan las frutas frescas.",
        emptyList(),
        "es-gustan-transform", "Com sujeito plural, o verbo vira 'gustan'."
    ),
    TransformItem(
        "trans-es-07", "es", "A1+ · Variações e passado inicial",
        "Adapte da variedade espanhola para a latino-americana.",
        "¿Vosotros vais al concierto en coche?",
        "¿Ustedes van al concierto en carro?",
        listOf("¿Ustedes van al concierto en auto?"),
        "es-latam-variant", "Troque 'vosotros vais' por 'ustedes van' e 'coche' por 'carro/auto'."
    ),
    TransformItem(
        "trans-es-08", "es", "A1+ · Variações e passado inicial",
        "Passe a ação de hoje para ontem (pretérito indefinido).",
        "Hoy hablo con mi profesora.",
        "Ayer hablé con mi profesora.",
        emptyList(),
        "es-indef-hable", "A primeira pessoa regular de -ar no indefinido termina em '-é'."
    ),
    TransformItem(
        "trans-es-09", "es", "A2 · Passados e futuro",
        "Passe para o pretérito indefinido irregular usando ayer.",
        "Hoy tengo que trabajar hasta tarde.",
        "Ayer tuve que trabajar hasta tarde.",
        emptyList(),
        "es-indef-tuve", "'Tengo' muda para o irregular 'tuve' no indefinido."
    ),
    TransformItem(
        "trans-es-10", "es", "A2 · Passados e futuro",
        "Passe para o pretérito imperfecto indicando hábito antigo.",
        "Ahora vivimos cerca de la estación.",
        "Antes vivíamos cerca de la estación.",
        emptyList(),
        "es-imperf-viviamos", "Verbos em -ir formam o imperfecto com '-ía/-íamos'."
    ),
    TransformItem(
        "trans-es-11", "es", "A2 · Passados e futuro",
        "Passe o plano para o futuro simples.",
        "Mañana vamos a salir temprano.",
        "Mañana saldremos temprano.",
        emptyList(),
        "es-futuro-saldremos", "O futuro simples de 'salir' para nosotros é 'saldremos'."
    ),
    TransformItem(
        "trans-es-12", "es", "A2 · Comparações, obrigação e conectores",
        "Transforme em conselho mais suave com deberías.",
        "Descansa dos días en casa.",
        "Deberías descansar dos días en casa.",
        emptyList(),
        "es-deberias-advice", "'Deberías + infinitivo' transforma a ordem em recomendação cortês."
    ),
    TransformItem(
        "trans-es-13", "es", "A2 · Comparações, obrigação e conectores",
        "Una as frases com aunque mostrando contraste.",
        "Llueve mucho. Vamos a caminar.",
        "Aunque llueve mucho, vamos a caminar.",
        emptyList(),
        "es-aunque-join", "'Aunque' conecta fatos contrastantes."
    ),
    TransformItem(
        "trans-es-14", "es", "A2 · Vida cotidiana e trabalho",
        "Transforme o pedido em fórmula formal com ¿Podría...?",
        "Envíame la confirmación por correo.",
        "¿Podría enviarme la confirmación por correo?",
        emptyList(),
        "es-podria-formal", "Use '¿Podría + infinitivo + me?' para atendimento educado."
    )
)

val guidedWritingItems: List<GuidedWritingItem> = listOf(
    GuidedWritingItem(
        "write-en-01", "en", "A1+ · Estrutura e armadilhas",
        "Escreva que está chovendo forte hoje à tarde.",
        "Use 'It is / It's raining...' (não omita o sujeito!).",
        listOf("It is raining hard this afternoon.", "It's raining hard this afternoon."),
        "en-write-rain", "Em inglês, fenômenos naturais exigem o sujeito 'It'."
    ),
    GuidedWritingItem(
        "write-en-02", "en", "A1+ · Estrutura e armadilhas",
        "Diga que sua irmã ensina inglês na escola.",
        "Lembre do -es em 'teach' para 'my sister'.",
        listOf("My sister teaches English at school.", "My sister teaches English at the school."),
        "en-write-teaches", "Verbos terminados em -ch ganham -es na 3ª pessoa do singular."
    ),
    GuidedWritingItem(
        "write-en-03", "en", "A1+ · Estrutura e armadilhas",
        "Diga que, na verdade, seus pais moram perto da biblioteca.",
        "Atenção aos falsos cognatos: 'actually', 'parents' e 'library'.",
        listOf("Actually, my parents live near the library.", "Actually, my parents live close to the library."),
        "en-write-false-friends", "Use 'actually' (na verdade), 'parents' (pais) e 'library' (biblioteca)."
    ),
    GuidedWritingItem(
        "write-en-04", "en", "A1+ · Estrutura e armadilhas",
        "Escreva que você sempre lava a louça depois do jantar.",
        "Use 'do the dishes' com advérbio antes do verbo.",
        listOf("I always do the dishes after dinner."),
        "en-write-do-dishes", "'Always' vem antes do verbo principal 'do'."
    ),
    GuidedWritingItem(
        "write-en-05", "en", "A1+ · Espaço, tempo e posse",
        "Diga que a reunião começa na segunda-feira às nove.",
        "Combine 'on' para o dia e 'at' para a hora.",
        listOf("The meeting starts on Monday at nine.", "The meeting begins on Monday at nine."),
        "en-write-prep-time", "'On' acompanha dias da semana; 'at' acompanha horas."
    ),
    GuidedWritingItem(
        "write-en-06", "en", "A1+ · Espaço, tempo e posse",
        "Diga que aquela mochila vermelha é sua (sem repetir mochila no fim).",
        "Use 'mine' no final da frase.",
        listOf("That red backpack is mine."),
        "en-write-mine", "Pronomes possessivos como 'mine' fecham a frase sem substantivo depois."
    ),
    GuidedWritingItem(
        "write-en-07", "en", "A1+ · Ações e passado inicial",
        "Escreva que vocês não viram ninguém na recepção ontem.",
        "Use 'didn't see' + 'anyone'.",
        listOf("We didn't see anyone at the reception yesterday.", "We did not see anyone at the reception yesterday."),
        "en-write-past-neg", "Com 'didn't', use 'see' na forma base e 'anyone' em negativas."
    ),
    GuidedWritingItem(
        "write-en-08", "en", "A2 · Comparações e escolhas",
        "Escreva que o metrô é mais rápido do que o ônibus.",
        "Use comparativo com '-er than'.",
        listOf("The subway is faster than the bus."),
        "en-write-comp", "'Fast' é curto, então recebe '-er' seguido de 'than'."
    ),
    GuidedWritingItem(
        "write-en-09", "en", "A2 · Futuro, modais e conselhos",
        "Dê o conselho de beber mais água todos os dias.",
        "Comece com 'You should...'.",
        listOf("You should drink more water every day."),
        "en-write-should", "Após 'should', o verbo principal vai sem 'to'."
    ),
    GuidedWritingItem(
        "write-en-10", "en", "A2 · Futuro, modais e conselhos",
        "Escreva: se chover amanhã, ficaremos em casa.",
        "Use 'If + presente simples, we will...'.",
        listOf(
            "If it rains tomorrow, we will stay at home.",
            "If it rains tomorrow, we'll stay at home.",
            "If it rains tomorrow, we will stay home.",
            "If it rains tomorrow, we'll stay home."
        ),
        "en-write-cond", "A condição com 'if' fica no presente ('rains') e o resultado usa 'will'."
    ),
    GuidedWritingItem(
        "write-en-11", "en", "A2 · Experiências e conexão de ideias",
        "Pergunte se a pessoa já visitou o Recife alguma vez.",
        "Use 'Have you ever...?' + particípio.",
        listOf("Have you ever visited Recife?"),
        "en-write-ever", "Experiências sem data usam 'Have you ever + particípio'."
    ),
    GuidedWritingItem(
        "write-en-12", "en", "A2 · Experiências e conexão de ideias",
        "Escreva que você ainda não terminou o relatório.",
        "Use 'haven't' e 'yet'.",
        listOf("I haven't finished the report yet.", "I have not finished the report yet."),
        "en-write-yet", "'Yet' vai ao final de negativas no Present Perfect."
    ),
    GuidedWritingItem(
        "write-en-13", "en", "A2 · Verbos e padrões úteis",
        "Peça com educação se a pessoa sabe a que horas o banco abre.",
        "Use 'Do you know what time...?' sem auxiliar 'does'.",
        listOf("Do you know what time the bank opens?"),
        "en-write-indirect", "Em perguntas indiretas, 'opens' mantém a ordem direta sujeito + verbo."
    ),
    GuidedWritingItem(
        "write-en-14", "en", "A2 · Casa, serviços e rotina",
        "Relate que há um pequeno vazamento embaixo da pia.",
        "Use 'There is a small leak under the sink.'",
        listOf("There is a small leak under the sink.", "There's a small leak under the sink."),
        "en-write-leak", "'Leak' é vazamento; use 'There is' para existência no singular."
    ),
    GuidedWritingItem(
        "write-en-15", "en", "A2 · Saúde e bem-estar",
        "Diga que você está com dor de garganta desde ontem.",
        "Use 'I have had / I've had a sore throat since yesterday.'",
        listOf("I've had a sore throat since yesterday.", "I have had a sore throat since yesterday."),
        "en-write-sore-throat", "Sintomas contínuos até agora usam Present Perfect com 'since'."
    ),
    GuidedWritingItem(
        "write-en-16", "en", "A2 · Cultura e interação social",
        "Diga que o exercício foi muito fácil usando a expressão 'a piece of cake'.",
        "Comece com 'The exercise was...'.",
        listOf("The exercise was a piece of cake."),
        "en-write-idiom", "A expressão 'a piece of cake' indica algo muito fácil."
    ),

    GuidedWritingItem(
        "write-es-01", "es", "A1+ · Armadilhas e precisão",
        "Escreva que você trabalha em um escritório perto do metrô.",
        "Lembre que escritório em espanhol é 'oficina'.",
        listOf("Trabajo en una oficina cerca del metro.", "Yo trabajo en una oficina cerca del metro."),
        "es-write-oficina", "Use 'oficina' (escritório) e a contração 'del' (de + el)."
    ),
    GuidedWritingItem(
        "write-es-02", "es", "A1+ · Armadilhas e precisão",
        "Peça um copo de água gelada, por favor.",
        "Use 'vaso' (não 'copa').",
        listOf("Un vaso de agua fría, por favor.", "Quiero un vaso de agua fría, por favor."),
        "es-write-vaso", "Copo em espanhol é 'vaso'; água é substantivo feminino ('agua fría')."
    ),
    GuidedWritingItem(
        "write-es-03", "es", "A1+ · Armadilhas e precisão",
        "Escreva que a viagem de trem foi muito longa.",
        "Lembre do gênero masculino de 'el viaje' e uso de 'muy'.",
        listOf("El viaje en tren fue muy largo."),
        "es-write-viaje", "'Viaje' é masculino ('el viaje'); longo (extenso) é 'largo' com 'muy'."
    ),
    GuidedWritingItem(
        "write-es-04", "es", "A1+ · Armadilhas e precisão",
        "Responda: Sim, prefiro tomar chá verde.",
        "Use acento em 'sí' e 'té'.",
        listOf("Sí, prefiero tomar té verde."),
        "es-write-diacriticos", "Os acentos em 'sí' e 'té' são obrigatórios para distinguir de 'si' e 'te'."
    ),
    GuidedWritingItem(
        "write-es-05", "es", "A1+ · Relações e pronomes",
        "Agradeça pela ajuda e diga que precisa do relatório para sexta-feira.",
        "Combine 'gracias por' e 'para el viernes'.",
        listOf("Gracias por la ayuda, necesito el informe para el viernes.", "Gracias por tu ayuda, necesito el informe para el viernes."),
        "es-write-por-para", "'Por' expressa o motivo do agradecimento; 'para' marca o prazo."
    ),
    GuidedWritingItem(
        "write-es-06", "es", "A1+ · Relações e pronomes",
        "Escreva que você gosta muito das aulas de espanhol.",
        "Use 'Me gustan mucho las clases de español.'",
        listOf("Me gustan mucho las clases de español."),
        "es-write-gustan", "'Las clases' está no plural, então exige 'gustan'."
    ),
    GuidedWritingItem(
        "write-es-07", "es", "A1+ · Variações e passado inicial",
        "Escreva que ontem você falou com o gerente.",
        "Use 'Ayer hablé con el gerente.'",
        listOf("Ayer hablé con el gerente."),
        "es-write-hable", "A primeira pessoa do pretérito indefinido de 'hablar' leva acento: 'hablé'."
    ),
    GuidedWritingItem(
        "write-es-08", "es", "A2 · Passados e futuro",
        "Escreva que você teve que mudar o voo ontem.",
        "Use o indefinido irregular 'tuve que'.",
        listOf("Ayer tuve que cambiar el vuelo.", "Tuve que cambiar el vuelo ayer."),
        "es-write-tuve", "'Tuve' é irregular e não leva acento."
    ),
    GuidedWritingItem(
        "write-es-09", "es", "A2 · Passados e futuro",
        "Conte que quando você era criança, morava perto do mar.",
        "Use o pretérito imperfecto ('era', 'vivía').",
        listOf("Cuando era niño, vivía cerca del mar.", "Cuando era niña, vivía cerca del mar."),
        "es-write-imperf", "Cenários e idades no passado pedem imperfecto."
    ),
    GuidedWritingItem(
        "write-es-10", "es", "A2 · Comparações, obrigação e conectores",
        "Escreva que esta padaria tem o melhor pão do bairro.",
        "Use o superlativo irregular 'el mejor pan'.",
        listOf("Esta panadería tiene el mejor pan del barrio."),
        "es-write-mejor", "Nunca use 'más bueno'; o comparativo/superlativo correto é 'mejor'."
    ),
    GuidedWritingItem(
        "write-es-11", "es", "A2 · Vida cotidiana e trabalho",
        "Diga que está com dor de garganta e febre desde ontem.",
        "Use 'Tengo fiebre y dolor de garganta desde ayer.'",
        listOf("Tengo fiebre y dolor de garganta desde ayer."),
        "es-write-fiebre", "Expressão direta para descrever sintomas em consulta."
    ),
    GuidedWritingItem(
        "write-es-12", "es", "A2 · Vida cotidiana e trabalho",
        "Diga que sua mala não apareceu na esteira.",
        "Use 'Mi equipaje no apareció en la cinta.'",
        listOf("Mi equipaje no apareció en la cinta.", "Mi maleta no apareció en la cinta."),
        "es-write-equipaje", "'Cinta' é a esteira de bagagens no aeroporto."
    )
)

val minimalPairItems: List<MinimalPairItem> = listOf(
    MinimalPairItem("mp-en-01", "en", "A1+ · Ações e passado inicial",
        "ship", "navio", "sheep", "ovelha", "sheep",
        "Em 'sheep', alongue o som /iː/ sorrindo levemente; em 'ship', a vogal /ɪ/ é bem curta."),
    MinimalPairItem("mp-en-02", "en", "A1+ · Ações e passado inicial",
        "live", "morar / viver", "leave", "partir / sair", "leave",
        "Brasileiros tendem a pronunciar ambas iguais; 'leave' exige /iː/ longo."),
    MinimalPairItem("mp-en-03", "en", "A2 · Comparações e escolhas",
        "bit", "pouco / pedacinho", "beat", "bater / vencer", "beat",
        "Compare o /ɪ/ relaxado de 'bit' com o /iː/ tenso de 'beat'."),
    MinimalPairItem("mp-en-04", "en", "A1+ · Estrutura e armadilhas",
        "pull", "puxar", "pool", "piscina", "pool",
        "'Pull' usa /ʊ/ curto; 'pool' usa /uː/ mais longo e arredondado."),
    MinimalPairItem("mp-en-05", "en", "A2 · Verbos e padrões úteis",
        "work", "trabalho / trabalhar", "walk", "caminhar", "walk",
        "'Work' tem som central /ɜːr/; 'walk' tem vogal aberta /ɔː/ sem pronunciar o 'l'."),
    MinimalPairItem("mp-en-06", "en", "A2 · Comparações e escolhas",
        "bad", "ruim", "bed", "cama", "bad",
        "Abra mais a boca em 'bad' (/æ/) do que em 'bed' (/ɛ/)."),
    MinimalPairItem("mp-en-07", "en", "A1+ · Estrutura e armadilhas",
        "hat", "chapéu", "hot", "quente", "hat",
        "Contraste o /æ/ frontal de 'hat' com o /ɑː/ aberto de 'hot'."),
    MinimalPairItem("mp-en-08", "en", "A1+ · Espaço, tempo e posse",
        "cap", "boné", "cup", "xícara", "cup",
        "'Cup' tem som central relaxado /ʌ/; 'cap' tem vogal aberta frontal /æ/."),
    MinimalPairItem("mp-en-09", "en", "A2 · Futuro, modais e conselhos",
        "think", "pensar", "sink", "pia / afundar", "think",
        "Em 'think', coloque a língua entre os dentes (/θ/); 'sink' começa com /s/ comum."),
    MinimalPairItem("mp-en-10", "en", "A1+ · Espaço, tempo e posse",
        "three", "três", "tree", "árvore", "three",
        "'Three' começa com 'th' soprado (/θ/); 'tree' começa com /t/ explosivo."),
    MinimalPairItem("mp-en-11", "en", "A2 · Cultura e interação social",
        "coat", "casaco", "caught", "pegou (passado de catch)", "coat",
        "'Coat' tem ditongo /oʊ/; 'caught' tem vogal única /ɔː/."),
    MinimalPairItem("mp-en-12", "en", "A2 · Saúde e bem-estar",
        "cheap", "barato", "chip", "lasca / ficha", "cheap",
        "Em 'cheap', a vogal /iː/ é longa e o 'ch' inicial é bem marcado (/tʃ/)."),
    MinimalPairItem("mp-en-13", "en", "A2 · Trabalho e estudos",
        "fit", "servir / em forma", "feet", "pés", "feet",
        "'Fit' é curto (/ɪ/); 'feet' é longo (/iː/)."),
    MinimalPairItem("mp-en-14", "en", "A2 · Viagem e imprevistos",
        "rich", "rico", "reach", "alcançar", "reach",
        "'Rich' tem /ɪ/ breve; 'reach' tem /iː/ alongado."),
    MinimalPairItem("mp-en-15", "en", "A1+ · Estrutura e armadilhas",
        "full", "cheio", "fool", "tolo", "full",
        "'Full' tem /ʊ/ breve; 'fool' tem /uː/ sustentado."),
    MinimalPairItem("mp-en-16", "en", "Pré-A1 · Números e rotina",
        "fifteen", "quinze", "fifty", "cinquenta", "fifteen",
        "A sílaba forte de 'fifteen' está no fim (-TEEN); em 'fifty' está no começo (FIF-)."),

    MinimalPairItem("mp-es-01", "es", "A1+ · Armadilhas e precisão",
        "pero", "mas / porém", "perro", "cachorro", "perro",
        "Um 'r' vibra uma única vez; 'rr' vibra várias vezes com a ponta da língua."),
    MinimalPairItem("mp-es-02", "es", "A1+ · Variações e passado inicial",
        "caro", "caro", "carro", "carro", "carro",
        "Cuidado para não ler 'carro' com o 'rr' gutural do português; em espanhol vibra na ponta da língua."),
    MinimalPairItem("mp-es-03", "es", "A2 · Vida cotidiana e trabalho",
        "casa", "casa", "caza", "caça", "caza",
        "Na Espanha distinguem /s/ de /θ/; na América Latina diferenciam-se pelo contexto."),
    MinimalPairItem("mp-es-04", "es", "A1+ · Armadilhas e precisão",
        "papa", "batata / papa", "papá", "papai", "papá",
        "A posição da tônica muda o significado: PA-pa vs pa-PÁ."),
    MinimalPairItem("mp-es-05", "es", "A1+ · Armadilhas e precisão",
        "esta", "esta (pronome)", "está", "está (verbo estar)", "está",
        "Sem acento é demonstrativo feminino (ES-ta); com acento é verbo (es-TÁ)."),
    MinimalPairItem("mp-es-06", "es", "A1+ · Armadilhas e precisão",
        "tú", "você", "tu", "seu / sua", "tú",
        "Mesma pronúncia, mas 'tú' com acento é pronome sujeito e 'tu' sem acento é possessivo."),
    MinimalPairItem("mp-es-07", "es", "A1+ · Armadilhas e precisão",
        "él", "ele", "el", "o (artigo)", "él",
        "'Él' com acento substitui um nome masculino; 'el' acompanha um substantivo."),
    MinimalPairItem("mp-es-08", "es", "A1+ · Armadilhas e precisão",
        "sí", "sim", "si", "se (condicional)", "sí",
        "O acento marca a afirmação 'sí' em contraste com a conjunção 'si'."),
    MinimalPairItem("mp-es-09", "es", "A1+ · Armadilhas e precisão",
        "té", "chá", "te", "te (pronome)", "té",
        "'Té' com acento refere-se à bebida; 'te' sem acento é pronome átono."),
    MinimalPairItem("mp-es-10", "es", "A1+ · Armadilhas e precisão",
        "año", "ano", "ano", "ânus", "año",
        "O til sobre o 'ñ' é essencial; nunca omita 'ñ' em 'año', 'mañana' ou 'español'."),
    MinimalPairItem("mp-es-11", "es", "A2 · Passados e futuro",
        "hablo", "eu falo (presente)", "habló", "ele/ela falou (passado)", "habló",
        "A sílaba tônica define presente (HA-blo) vs passado (ha-BLÓ)."),
    MinimalPairItem("mp-es-12", "es", "A2 · Passados e futuro",
        "canto", "eu canto (presente)", "cantó", "ele/ela cantou (passado)", "cantó",
        "Em verbos regulares de -ar, o acento na vogal final muda tempo e pessoa.")
)
