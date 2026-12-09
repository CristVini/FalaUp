package com.example.data

import com.example.model.CefrLevel
import com.example.model.RecommendedPhrase
import com.example.model.Scenario
import com.example.model.ScenarioCategory
import com.example.model.ScriptedTurn
import com.example.model.SuggestedReply
import com.example.model.VoiceAccent
import com.example.model.WarmupPhrase

internal val dailyAndSocialScenarios: List<Scenario> = listOf(
    // ── DIA A DIA (4) ────────────────────────────────────────────────────────
    Scenario(
        id = "daily_coffee_shop",
        titlePt = "Pedido na cafeteria",
        subtitlePt = "Personalize sua bebida e diga se é para viagem",
        contextPt = "Você entrou em uma cafeteria charmosa de manhã. Peça um café do tamanho e tipo de leite que preferir, escolha um lanche opcional e informe se vai consumir no local ou levar.",
        category = ScenarioCategory.DAILY,
        level = CefrLevel.A1_A2,
        personaName = "Leo",
        personaRolePt = "Barista",
        personaInitials = "LE",
        defaultAccent = VoiceAccent.US,
        estimatedMinutes = 2,
        baseXp = 35,
        missionsPt = listOf(
            "Pedir uma bebida com tamanho ou tipo de leite",
            "Responder se é para comer lá ou para viagem",
            "Informar seu nome ou forma de pagamento"
        ),
        missionHintsKeywords = listOf(
            listOf("latte", "coffee", "cappuccino", "iced", "oat", "almond", "milk", "small", "medium", "large"),
            listOf("here", "go", "takeaway", "take out", "stay"),
            listOf("name", "card", "cash", "apple pay", "tap", "thanks")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("Can I get a medium iced latte with oat milk?", "Pode ser um latte gelado médio com leite de aveia?"),
            WarmupPhrase("To go, please.", "Para viagem, por favor."),
            WarmupPhrase("Can I tap my card?", "Posso pagar por aproximação?")
        ),
        openingLineEn = "Hey, good morning! What can I get started for you today?",
        openingLinePt = "Ei, bom dia! O que posso preparar para você hoje?",
        starterSuggestions = listOf(
            SuggestedReply("Hi! Can I get a medium iced latte with oat milk, please?", "Oi! Pode ser um latte gelado médio com leite de aveia, por favor?"),
            SuggestedReply("Good morning! I'd like a small cappuccino and a croissant.", "Bom dia! Gostaria de um cappuccino pequeno e um croissant.")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "You got it! Would you like anything warmed up from the bakery, and is this for here or to go?",
                replyPt = "Beleza! Gostaria de algo aquecido da padaria, e vai ser para comer aqui ou para viagem?",
                missionKeywords = listOf("latte", "coffee", "cappuccino", "milk", "small", "medium", "large"),
                suggestions = listOf(
                    SuggestedReply("Just a warm croissant, and make it to go, please.", "Só um croissant quentinho, e para viagem, por favor."),
                    SuggestedReply("No food today, thanks — and it's for here!", "Sem comida hoje, obrigado — e é para tomar aqui!")
                )
            ),
            ScriptedTurn(
                replyEn = "Awesome, that comes to $7.50. Can I grab a name for the cup? You can tap whenever you're ready.",
                replyPt = "Show, deu US$ 7,50. Qual nome coloco no copo? Pode aproximar o cartão quando quiser.",
                missionKeywords = listOf("here", "go", "take", "croissant"),
                suggestions = listOf(
                    SuggestedReply("It's Alex. I'll pay by card — thanks!", "É Alex. Vou pagar no cartão — obrigado!"),
                    SuggestedReply("Here you go, just tapped my card. Thank you!", "Prontinho, acabei de aproximar o cartão. Obrigado!")
                )
            )
        ),
        wrapUpLineEn = "Thanks so much! Your drink will be right down at the end of the bar.",
        wrapUpLinePt = "Muito obrigado! Sua bebida vai sair ali no final do balcão.",
        recommendedPhrases = listOf(
            RecommendedPhrase("For here or to go?", "Para aqui ou para viagem?", "No Reino Unido também dizem 'eat in or takeaway'."),
            RecommendedPhrase("Can I get a…?", "Pode me ver um(a)…?", "Jeito mais comum e natural de pedir em cafés nos EUA."),
            RecommendedPhrase("That'll be all, thanks.", "Vai ser só isso, obrigado.", "Encerra o pedido com naturalidade.")
        )
    ),
    Scenario(
        id = "daily_store_return",
        titlePt = "Troca de produto na loja",
        subtitlePt = "Troque um tamanho ou peça reembolso",
        contextPt = "Você comprou uma jaqueta ontem, mas ao experimentar em casa percebeu que ficou apertada. Vá ao caixa com a nota fiscal e peça para trocar pelo tamanho maior.",
        category = ScenarioCategory.DAILY,
        level = CefrLevel.A1_A2,
        personaName = "Maya",
        personaRolePt = "Atendente de loja",
        personaInitials = "MY",
        defaultAccent = VoiceAccent.US,
        estimatedMinutes = 3,
        baseXp = 40,
        missionsPt = listOf(
            "Dizer que quer trocar ou devolver o item",
            "Explicar o motivo (tamanho pequeno/defeito)",
            "Mostrar a nota fiscal e perguntar se há outro tamanho"
        ),
        missionHintsKeywords = listOf(
            listOf("exchange", "return", "swap", "refund", "jacket", "bought"),
            listOf("small", "tight", "fit", "big", "size", "wrong"),
            listOf("receipt", "large", "medium", "stock", "available", "try")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("I'd like to exchange this jacket, please.", "Gostaria de trocar esta jaqueta, por favor."),
            WarmupPhrase("It doesn't fit quite right — it's a bit tight.", "Não serviu muito bem — ficou um pouco apertada."),
            WarmupPhrase("I brought the receipt with me.", "Trouxe a nota fiscal comigo.")
        ),
        openingLineEn = "Hi there! Welcome back. How can I help you today?",
        openingLinePt = "Olá! Bem-vindo de volta. Como posso ajudar você hoje?",
        starterSuggestions = listOf(
            SuggestedReply("Hi! I'd like to exchange this jacket — it's a bit too small.", "Oi! Gostaria de trocar esta jaqueta — ficou um pouco pequena."),
            SuggestedReply("Hello! I bought this yesterday and it doesn't fit.", "Olá! Comprei isso ontem e não serviu.")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "No problem at all! Do you happen to have the receipt, and what size are you looking for?",
                replyPt = "Sem problema algum! Por acaso você tem a nota fiscal, e qual tamanho está procurando?",
                missionKeywords = listOf("exchange", "return", "small", "tight", "fit", "jacket"),
                suggestions = listOf(
                    SuggestedReply("Yes, here's the receipt. Do you have it in a large?", "Sim, aqui está a nota. Vocês têm no tamanho G?"),
                    SuggestedReply("I have the digital receipt on my phone. Could I try a medium?", "Tenho a nota digital no celular. Posso experimentar uma M?")
                )
            ),
            ScriptedTurn(
                replyEn = "Let me check… Lucky you, we have one left in the back! Would you like to try it on, or just swap it straight away?",
                replyPt = "Deixe-me checar… Que sorte, temos uma última no estoque! Quer experimentar ou já trocar direto?",
                missionKeywords = listOf("receipt", "large", "medium", "size"),
                suggestions = listOf(
                    SuggestedReply("I'd love to try it on quickly, where are the fitting rooms?", "Adoraria experimentar rapidinho, onde ficam os provadores?"),
                    SuggestedReply("I'll just swap it straight away, thank you!", "Vou trocar direto mesmo, obrigado!")
                )
            )
        ),
        wrapUpLineEn = "All swapped and updated on your receipt. Have a lovely rest of your day!",
        wrapUpLinePt = "Tudo trocado e atualizado na sua nota. Tenha um ótimo resto de dia!",
        recommendedPhrases = listOf(
            RecommendedPhrase("It doesn't fit quite right.", "Não serviu muito bem.", "Soa super natural para roupas e calçados."),
            RecommendedPhrase("Do you have this in a size up?", "Tem isso em um tamanho maior?", "Excelente quando você não sabe o código exato."),
            RecommendedPhrase("What's your return policy?", "Qual é a política de troca/devolução?", "Útil antes de comprar presentes.")
        )
    ),
    Scenario(
        id = "daily_doctor_visit",
        titlePt = "Consulta médica rápida",
        subtitlePt = "Descreva sintomas e entenda a orientação",
        contextPt = "Você acordou com dor de garganta e febre leve durante uma viagem e foi a uma clínica. Explique seus sintomas, há quanto tempo começaram e se tem alergia a remédios.",
        category = ScenarioCategory.DAILY,
        level = CefrLevel.B1_B2,
        personaName = "Dr. Patel",
        personaRolePt = "Médico clínico",
        personaInitials = "DP",
        defaultAccent = VoiceAccent.UK,
        estimatedMinutes = 4,
        baseXp = 55,
        missionsPt = listOf(
            "Descrever pelo menos dois sintomas",
            "Dizer há quantos dias os sintomas começaram",
            "Responder sobre alergias e perguntar sobre o tratamento"
        ),
        missionHintsKeywords = listOf(
            listOf("sore throat", "fever", "cough", "headache", "tired", "pain", "hurt"),
            listOf("days", "yesterday", "since", "ago", "started", "last night"),
            listOf("allergic", "allergy", "medicine", "prescription", "take", "pharmacy")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("I've had a sore throat and a mild fever.", "Estou com dor de garganta e febre leve."),
            WarmupPhrase("It started two days ago.", "Começou há dois dias."),
            WarmupPhrase("I'm not allergic to any medications.", "Não tenho alergia a nenhum medicamento.")
        ),
        openingLineEn = "Hello, please take a seat. I'm Dr. Patel. What brings you into the clinic today?",
        openingLinePt = "Olá, por favor sente-se. Sou o Dr. Patel. O que te traz à clínica hoje?",
        starterSuggestions = listOf(
            SuggestedReply("Hi Doctor. I have a sore throat, a cough, and a slight fever.", "Oi doutor. Estou com dor de garganta, tosse e febre leve."),
            SuggestedReply("I haven't been feeling well — mostly a bad headache and body aches.", "Não tenho me sentido bem — principalmente dor de cabeça forte e dor no corpo.")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "I'm sorry to hear that. When did these symptoms start, and have you taken anything for the fever?",
                replyPt = "Sinto muito por isso. Quando esses sintomas começaram, e você tomou algo para a febre?",
                missionKeywords = listOf("throat", "fever", "cough", "headache", "ache", "pain"),
                suggestions = listOf(
                    SuggestedReply("It started two days ago. I only took ibuprofen last night.", "Começou há dois dias. Só tomei ibuprofeno ontem à noite."),
                    SuggestedReply("Since yesterday morning, and I haven't taken any medicine yet.", "Desde ontem de manhã, e ainda não tomei nenhum remédio.")
                )
            ),
            ScriptedTurn(
                replyEn = "Right, let's keep you comfortable — it looks like a mild viral infection. Do you have any medication allergies, and any questions about resting or pharmacy items?",
                replyPt = "Certo, vamos cuidar do seu conforto — parece uma infecção viral leve. Você tem alergia a algum medicamento e alguma dúvida sobre repouso ou farmácia?",
                missionKeywords = listOf("days", "yesterday", "since", "ago", "started"),
                suggestions = listOf(
                    SuggestedReply("No allergies! What should I take and how often?", "Nenhuma alergia! O que devo tomar e de quanto em quanto tempo?"),
                    SuggestedReply("I'm not allergic to anything. Do I need a prescription?", "Não sou alérgico a nada. Preciso de receita médica?")
                )
            )
        ),
        wrapUpLineEn = "No prescription needed — just over-the-counter lozenges, plenty of fluids, and rest. Come back if the fever lasts more than three days!",
        wrapUpLinePt = "Não precisa de receita — apenas pastilhas de farmácia, bastante líquido e repouso. Volte se a febre durar mais de três dias!",
        recommendedPhrases = listOf(
            RecommendedPhrase("I've been feeling under the weather.", "Tenho me sentido meio indisposto.", "Expressão super comum para mal-estar leve."),
            RecommendedPhrase("Over-the-counter medicine", "Remédio vendido sem receita", "Essencial em farmácias no exterior."),
            RecommendedPhrase("How often should I take this?", "Com que frequência devo tomar isso?", "Garante segurança na posologia.")
        )
    ),
    Scenario(
        id = "daily_apartment_viewing",
        titlePt = "Alugando um apartamento",
        subtitlePt = "Visite o imóvel e negocie contas e contrato",
        contextPt = "Você está visitando um apartamento para morar fora. Pergunte sobre contas incluídas no aluguel, transporte público por perto e condições do contrato.",
        category = ScenarioCategory.DAILY,
        level = CefrLevel.C1,
        personaName = "Elena",
        personaRolePt = "Corretora de imóveis",
        personaInitials = "EL",
        defaultAccent = VoiceAccent.US,
        estimatedMinutes = 4,
        baseXp = 65,
        missionsPt = listOf(
            "Perguntar quais contas (utilities) estão incluídas",
            "Checar transporte público ou barulho da vizinhança",
            "Perguntar sobre duração do contrato e caução (deposit)"
        ),
        missionHintsKeywords = listOf(
            listOf("utilities", "bills", "water", "heating", "internet", "included", "rent"),
            listOf("subway", "bus", "station", "neighborhood", "quiet", "safe", "walk"),
            listOf("lease", "deposit", "contract", "months", "move in", "apply")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("Are utilities included in the monthly rent?", "As contas estão incluídas no aluguel mensal?"),
            WarmupPhrase("How quiet is the neighborhood at night?", "Quão silenciosa é a vizinhança à noite?"),
            WarmupPhrase("What's the security deposit and minimum lease?", "Qual é o valor da caução e o prazo mínimo de contrato?")
        ),
        openingLineEn = "Welcome in! So this is the one-bedroom unit with natural light all afternoon. Take a look around — what are your first impressions?",
        openingLinePt = "Entre! Então este é o apartamento de um quarto com luz natural a tarde toda. Dê uma olhada — quais são suas primeiras impressões?",
        starterSuggestions = listOf(
            SuggestedReply("I love how bright it is! Are utilities included in the rent?", "Adorei como é iluminado! As contas estão incluídas no aluguel?"),
            SuggestedReply("It feels very cozy. Could you tell me which bills are separate?", "Parece bem aconchegante. Quais contas são pagas à parte?")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "Water and heating are included; you'd only cover electricity and Wi-Fi. Is there anything you'd like to know about the neighborhood or commute?",
                replyPt = "Água e aquecimento estão incluídos; você pagaria apenas energia e Wi-Fi. Gostaria de saber algo sobre o bairro ou transporte?",
                missionKeywords = listOf("utilities", "bills", "rent", "included"),
                suggestions = listOf(
                    SuggestedReply("How far is the nearest subway station, and is the street quiet at night?", "Qual a distância até o metrô mais próximo, e a rua é calma à noite?"),
                    SuggestedReply("Are there grocery stores within walking distance?", "Há mercados a uma curta distância a pé?")
                )
            ),
            ScriptedTurn(
                replyEn = "The station is a five-minute walk, and it's a leafy residential block — super peaceful after 9 PM. If you like it, I can walk you through the lease terms.",
                replyPt = "A estação fica a cinco minutos a pé, e é um quarteirão residencial arborizado — super tranquilo após as 21h. Se gostar, posso explicar os termos do contrato.",
                missionKeywords = listOf("subway", "station", "quiet", "walk", "grocery", "neighborhood"),
                suggestions = listOf(
                    SuggestedReply("Yes, please! How long is the lease and how much is the security deposit?", "Sim, por favor! Qual a duração do contrato e o valor da caução?"),
                    SuggestedReply("When is the earliest move-in date, and how do I apply?", "Qual a data mais próxima para mudança e como me candidato?")
                )
            )
        ),
        wrapUpLineEn = "It's a 12-month lease with one month's deposit, available on the 1st. I'll text you the application link right now!",
        wrapUpLinePt = "O contrato é de 12 meses com um mês de caução, disponível dia 1º. Vou te mandar o link da aplicação agora mesmo!",
        recommendedPhrases = listOf(
            RecommendedPhrase("Within walking distance", "A uma distância que dá para ir a pé", "Muito usada ao falar de localização."),
            RecommendedPhrase("Security deposit", "Depósito caução", "Termo padrão para aluguel em inglês."),
            RecommendedPhrase("Move-in ready", "Pronto para morar", "Descreve imóveis sem necessidade de reforma.")
        )
    ),

    // ── SOCIAL (4) ───────────────────────────────────────────────────────────
    Scenario(
        id = "social_party_icebreaker",
        titlePt = "Quebrando o gelo em festa",
        subtitlePt = "Conheça alguém novo de forma leve e natural",
        contextPt = "Você foi ao aniversário de um amigo em comum e não conhece quase ninguém. Puxe papo com um convidado perto da mesa de bebidas, descubra o que têm em comum e mantenha o astral leve.",
        category = ScenarioCategory.SOCIAL,
        level = CefrLevel.A1_A2,
        personaName = "Sam",
        personaRolePt = "Amigo do anfitrião",
        personaInitials = "SM",
        defaultAccent = VoiceAccent.US,
        estimatedMinutes = 3,
        baseXp = 35,
        missionsPt = listOf(
            "Se apresentar e dizer como conhece o anfitrião",
            "Fazer uma pergunta sobre a outra pessoa",
            "Reagir com entusiasmo e continuar o assunto"
        ),
        missionHintsKeywords = listOf(
            listOf("i'm", "name", "friend", "work", "college", "know", "daniel", "host"),
            listOf("you", "how do you", "where", "what", "do you"),
            listOf("cool", "awesome", "love", "really", "nice", "great", "too", "music")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("How do you know Daniel?", "Como você conhece o Daniel?"),
            WarmupPhrase("The playlist tonight is really good!", "A playlist de hoje está muito boa!"),
            WarmupPhrase("Oh, no way! I love that too.", "Ah, sério?! Eu também amo isso.")
        ),
        openingLineEn = "Hey! Great party, right? I'm Sam — I don't think we've met yet. How do you know Daniel?",
        openingLinePt = "Ei! Festa ótima, né? Sou o Sam — acho que ainda não nos conhecemos. Como você conhece o Daniel?",
        starterSuggestions = listOf(
            SuggestedReply("Hey Sam! We used to work together. How about you?", "Ei Sam! Trabalhávamos juntos. E você?"),
            SuggestedReply("Nice to meet you! We met at an English class last year. How do you know him?", "Prazer! Nos conhecemos numa aula de inglês ano passado. Como você conhece ele?")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "Oh, awesome! Daniel and I were college roommates — I have way too many funny stories. Have you lived in this city for long?",
                replyPt = "Ah, demais! Eu e o Daniel dividimos quarto na faculdade — tenho histórias engraçadas demais. Você mora nesta cidade há muito tempo?",
                missionKeywords = listOf("work", "met", "friend", "class", "you"),
                suggestions = listOf(
                    SuggestedReply("No way, you have to tell me one! I moved here about two years ago.", "Sério? Você tem que me contar uma! Me mudei para cá há uns dois anos."),
                    SuggestedReply("Just visiting for a bit! Do you live around here?", "Só de passagem! Você mora por aqui?")
                )
            ),
            ScriptedTurn(
                replyEn = "Haha I'll save the best one for later! By the way, are you into live music? We're thinking of grabbing tacos and checking out a band next weekend.",
                replyPt = "Haha vou guardar a melhor para depois! Aliás, você curte música ao vivo? Estamos pensando em comer tacos e ver uma banda no próximo fim de semana.",
                missionKeywords = listOf("moved", "visiting", "years", "live", "way", "cool"),
                suggestions = listOf(
                    SuggestedReply("That sounds awesome! I love live music — count me in!", "Parece incrível! Amo música ao vivo — pode contar comigo!"),
                    SuggestedReply("Really cool! What kind of band is it?", "Muito legal! Que estilo de banda é?")
                )
            )
        ),
        wrapUpLineEn = "It's an indie funk band — super fun vibe! Let me grab your Instagram before the cake comes out!",
        wrapUpLinePt = "É uma banda de indie funk — clima super divertido! Deixa eu pegar seu Instagram antes de sair o bolo!",
        recommendedPhrases = listOf(
            RecommendedPhrase("No way!", "Sério?! / Mentira!", "Reação informal super autêntica."),
            RecommendedPhrase("Count me in!", "Pode contar comigo!", "Ótima forma de aceitar um convite."),
            RecommendedPhrase("Are you into…?", "Você curte…?", "Mais natural que 'Do you like…?' entre amigos.")
        )
    ),
    Scenario(
        id = "social_weekend_plans",
        titlePt = "Combinando saída com amigo",
        subtitlePt = "Escolha o lugar, o horário e a atividade",
        contextPt = "Sua amiga Zoe quer fazer algo legal no sábado. Dê uma sugestão de passeio, combinem um horário e sugira o que fazer caso chova.",
        category = ScenarioCategory.SOCIAL,
        level = CefrLevel.A1_A2,
        personaName = "Zoe",
        personaRolePt = "Amiga próxima",
        personaInitials = "ZO",
        defaultAccent = VoiceAccent.UK,
        estimatedMinutes = 3,
        baseXp = 35,
        missionsPt = listOf(
            "Sugerir uma atividade ou lugar para o sábado",
            "Combinar o horário e ponto de encontro",
            "Combinar um plano B (ou confirmar tudo)"
        ),
        missionHintsKeywords = listOf(
            listOf("park", "beach", "movie", "museum", "brunch", "hike", "cafe", "pizza", "how about"),
            listOf("at", "pm", "am", "morning", "afternoon", "noon", "meet", "clock"),
            listOf("rain", "instead", "sounds good", "perfect", "see you", "deal", "plan")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("How about grabbing brunch on Saturday?", "Que tal irmos tomar um brunch no sábado?"),
            WarmupPhrase("Does 11 AM work for you?", "Às 11h fica bom para você?"),
            WarmupPhrase("If it rains, we can check out the museum instead.", "Se chover, podemos ir ao museu.")
        ),
        openingLineEn = "Hey! I'm so glad it's almost the weekend. Are you still up for hanging out this Saturday? What are you in the mood for?",
        openingLinePt = "Ei! Que alívio que já é quase fim de semana. Ainda topa sair neste sábado? O que você está a fim de fazer?",
        starterSuggestions = listOf(
            SuggestedReply("Definitely! How about grabbing brunch and walking in the park?", "Com certeza! Que tal tomar brunch e caminhar no parque?"),
            SuggestedReply("I'm totally up for it! Maybe a movie or trying that new pizza place?", "Super topo! Talvez um cinema ou testar aquela pizzaria nova?")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "Ooh, yes, I'd love that! What time works best for you, and where should we meet?",
                replyPt = "Oba, sim, eu adoraria! Que horário fica melhor para você e onde nos encontramos?",
                missionKeywords = listOf("brunch", "park", "movie", "pizza", "cafe", "museum", "how about"),
                suggestions = listOf(
                    SuggestedReply("Let's meet around 11 AM outside the metro station!", "Vamos nos encontrar por volta das 11h na saída do metrô!"),
                    SuggestedReply("Does 2 PM work for you? I can pick you up.", "Às 14h funciona para você? Posso passar para te pegar.")
                )
            ),
            ScriptedTurn(
                replyEn = "Perfect! Just one tiny thing — the forecast says it might drizzle in the afternoon. Should we have a backup plan?",
                replyPt = "Perfeito! Só um detalhezinho — a previsão diz que pode garoar à tarde. Melhor termos um plano B?",
                missionKeywords = listOf("am", "pm", "meet", "11", "2", "noon", "time", "pick"),
                suggestions = listOf(
                    SuggestedReply("Good call! If it rains, we can check out the art museum instead.", "Bem lembrado! Se chover, podemos ir ao museu de arte."),
                    SuggestedReply("If the weather turns bad, let's grab coffee and watch a movie!", "Se o tempo fechar, tomamos café e vemos um filme!")
                )
            )
        ),
        wrapUpLineEn = "Sorted! I'm excited already — see you Saturday!",
        wrapUpLinePt = "Fechado! Já estou animada — até sábado!",
        recommendedPhrases = listOf(
            RecommendedPhrase("Are you up for…?", "Você topa…?", "Forma descontraída de convidar alguém."),
            RecommendedPhrase("What are you in the mood for?", "Do que você está a fim?", "Funciona para comida, filmes e passeios."),
            RecommendedPhrase("Good call!", "Boa ideia! / Bem pensado!", "Reação curta e muito natural.")
        )
    ),
    Scenario(
        id = "social_small_talk",
        titlePt = "Small talk no dia a dia",
        subtitlePt = "Converse com naturalidade com um vizinho",
        contextPt = "Você encontrou seu vizinho novo no saguão do prédio passeando com o cachorro. Faça um elogio, converse sobre o clima ou o bairro e despeça-se de forma simpática.",
        category = ScenarioCategory.SOCIAL,
        level = CefrLevel.B1_B2,
        personaName = "Ben",
        personaRolePt = "Vizinho do 4º andar",
        personaInitials = "BE",
        defaultAccent = VoiceAccent.US,
        estimatedMinutes = 2,
        baseXp = 40,
        missionsPt = listOf(
            "Elogiar o cachorro ou comentar o clima/dia",
            "Perguntar ou dar uma dica sobre o bairro",
            "Encerrar a conversa de forma educada e leve"
        ),
        missionHintsKeywords = listOf(
            listOf("dog", "cute", "adorable", "puppy", "weather", "sunny", "warm", "rain", "nice day"),
            listOf("neighborhood", "bakery", "coffee", "park", "restaurant", "spot", "favorite", "recommend"),
            listOf("see you", "have a great", "good one", "catch you", "run", "heading", "bye")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("Your dog is adorable! What's his name?", "Seu cachorro é adorável! Qual é o nome dele?"),
            WarmupPhrase("Any favorite coffee spots around here?", "Alguma cafeteria favorita por aqui?"),
            WarmupPhrase("Nice chatting with you — have a good one!", "Bom conversar com você — bom dia/tarde!")
        ),
        openingLineEn = "Morning! Sorry, Milo gets way too excited in the elevator. Beautiful weather out there today, isn't it?",
        openingLinePt = "Bom dia! Desculpa, o Milo fica animado demais no elevador. Tempo lindo lá fora hoje, não é?",
        starterSuggestions = listOf(
            SuggestedReply("Oh, don't apologize — Milo is adorable! Yeah, finally some sunshine!", "Ah, não se desculpe — o Milo é adorável! Sim, finalmente um pouco de sol!"),
            SuggestedReply("Haha I love dogs! The weather is amazing today.", "Haha eu amo cachorros! O tempo está incrível hoje.")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "He loves the attention! By the way, I saw you moving boxes last week — how are you settling into the neighborhood?",
                replyPt = "Ele adora atenção! Aliás, vi você trazendo caixas semana passada — como está se adaptando ao bairro?",
                missionKeywords = listOf("dog", "adorable", "cute", "weather", "sun", "milo"),
                suggestions = listOf(
                    SuggestedReply("Loving it so far! Do you have any favorite bakery or coffee spot nearby?", "Amando até agora! Você tem alguma padaria ou café favorito por perto?"),
                    SuggestedReply("It's been great and super quiet. Any good spots to eat around here?", "Tem sido ótimo e bem calmo. Algum lugar bom para comer por aqui?")
                )
            ),
            ScriptedTurn(
                replyEn = "Oh, definitely try Sunny Corner Bakery two blocks down — their sourdough and iced coffee are unbeatable!",
                replyPt = "Ah, com certeza experimente a Sunny Corner Bakery dois quarteirões abaixo — o pão artesanal e o café gelado são imbatíveis!",
                missionKeywords = listOf("bakery", "coffee", "spot", "eat", "favorite", "neighborhood"),
                suggestions = listOf(
                    SuggestedReply("Awesome tip, thanks! Well, I better head out — have a great day!", "Ótima dica, obrigado! Bom, preciso ir — tenha um ótimo dia!"),
                    SuggestedReply("I'll definitely check it out! See you around, Ben!", "Com certeza vou lá! Até mais, Ben!")
                )
            )
        ),
        wrapUpLineEn = "You too! See you around the building!",
        wrapUpLinePt = "Para você também! Te vejo pelo prédio!",
        recommendedPhrases = listOf(
            RecommendedPhrase("How are you settling in?", "Como você está se adaptando?", "Perfeito para quem mudou de casa ou emprego."),
            RecommendedPhrase("Have a good one!", "Tenha um ótimo dia/fim de semana!", "Despedida casual coringa em inglês."),
            RecommendedPhrase("See you around!", "A gente se vê por aí!", "Ótima para vizinhos e colegas.")
        )
    ),
    Scenario(
        id = "social_movies_hobbies",
        titlePt = "Filmes, séries e hobbies",
        subtitlePt = "Troque recomendações e dê opiniões naturais",
        contextPt = "Você está tomando um café com uma colega internacional e a conversa vai para séries, filmes e o que vocês gostam de fazer no tempo livre.",
        category = ScenarioCategory.SOCIAL,
        level = CefrLevel.B1_B2,
        personaName = "Nina",
        personaRolePt = "Colega de intercâmbio",
        personaInitials = "NI",
        defaultAccent = VoiceAccent.UK,
        estimatedMinutes = 4,
        baseXp = 50,
        missionsPt = listOf(
            "Recomendar um filme, série ou livro e dizer o porquê",
            "Contar um hobby que você curte no tempo livre",
            "Dar sua opinião usando uma expressão natural"
        ),
        missionHintsKeywords = listOf(
            listOf("watch", "watched", "movie", "series", "show", "book", "recommend", "story", "funny"),
            listOf("hobby", "free time", "run", "cook", "guitar", "music", "game", "gym", "travel", "read"),
            listOf("honestly", "personally", "love", "enjoy", "think", "favorite", "amazing", "worth")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("I've been binge-watching a great sci-fi series lately.", "Tenho maratonado uma série ótima de ficção científica ultimamente."),
            WarmupPhrase("To be honest, it's totally worth watching.", "Para ser sincero, vale super a pena assistir."),
            WarmupPhrase("In my free time, I'm really into cooking and running.", "No meu tempo livre, curto muito cozinhar e correr.")
        ),
        openingLineEn = "I just finished my favorite show last night and now I have nothing to watch! Have you seen any good movies or series lately?",
        openingLinePt = "Acabei de terminar minha série favorita ontem à noite e agora não tenho nada para assistir! Você viu algum filme ou série boa ultimamente?",
        starterSuggestions = listOf(
            SuggestedReply("I watched an awesome thriller last weekend — the plot twist was crazy!", "Assisti a um suspense incrível no fim de semana — a reviravolta foi louca!"),
            SuggestedReply("Honestly, I've been binge-watching a comedy series. It's totally worth it!", "Sinceramente, tenho maratonado uma série de comédia. Vale muito a pena!")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "Ooh, I'm adding that to my watchlist right now! Besides watching shows, what do you usually do to unwind after a busy week?",
                replyPt = "Oba, já vou colocar na minha lista agora mesmo! Além de assistir séries, o que você costuma fazer para relaxar depois de uma semana corrida?",
                missionKeywords = listOf("watched", "movie", "series", "show", "comedy", "thriller", "story"),
                suggestions = listOf(
                    SuggestedReply("In my free time I really enjoy running and listening to podcasts.", "No meu tempo livre eu curto muito correr e ouvir podcasts."),
                    SuggestedReply("Personally, I love cooking new recipes and playing guitar.", "Pessoalmente, amo cozinhar receitas novas e tocar violão.")
                )
            ),
            ScriptedTurn(
                replyEn = "That sounds super relaxing! I've been trying to get into cooking more myself, though my pasta sauce still needs work. What's your go-to dish or favorite way to recharge?",
                replyPt = "Isso parece super relaxante! Tenho tentado cozinhar mais também, embora meu molho de massa ainda precise melhorar. Qual é seu prato favorito ou jeito preferido de recarregar?",
                missionKeywords = listOf("free time", "run", "cook", "podcast", "guitar", "music", "hobby", "game", "read"),
                suggestions = listOf(
                    SuggestedReply("Honestly, homemade garlic pasta and a good playlist always do the trick!", "Sinceramente, massa caseira com alho e uma boa playlist sempre resolvem!"),
                    SuggestedReply("I love spending Sunday morning outdoors with coffee — nothing beats it.", "Amo passar o domingo de manhã ao ar livre com café — nada supera.")
                )
            )
        ),
        wrapUpLineEn = "Nothing beats a slow Sunday morning! Let me know if you find another great show — I'm always open to recs!",
        wrapUpLinePt = "Nada supera um domingo de manhã tranquilo! Me avise se achar outra série boa — estou sempre aberta a indicações!",
        recommendedPhrases = listOf(
            RecommendedPhrase("Binge-watch a series", "Maratonar uma série", "Termo diário em inglês moderno."),
            RecommendedPhrase("To unwind / recharge", "Para relaxar / recarregar as energias", "Mais rico do que repetir sempre 'relax'."),
            RecommendedPhrase("It's totally worth watching.", "Vale muito a pena assistir.", "Lembre: 'worth' pede verbo com '-ing'!")
        )
    )
)
