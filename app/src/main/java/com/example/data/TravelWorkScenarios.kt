package com.example.data

import com.example.model.CefrLevel
import com.example.model.RecommendedPhrase
import com.example.model.Scenario
import com.example.model.ScenarioCategory
import com.example.model.ScriptedTurn
import com.example.model.SuggestedReply
import com.example.model.VoiceAccent
import com.example.model.WarmupPhrase

internal val travelAndWorkScenarios: List<Scenario> = listOf(
    // ── VIAGENS (4) ──────────────────────────────────────────────────────────
    Scenario(
        id = "travel_airport_checkin",
        titlePt = "Check-in no aeroporto",
        subtitlePt = "Despache sua mala e escolha um bom assento",
        contextPt = "Você chegou ao balcão da companhia aérea para embarcar em um voo internacional para Miami. Cumprimente a atendente, escolha seu assento e confirme as informações de bagagem e portão.",
        category = ScenarioCategory.TRAVEL,
        level = CefrLevel.A1_A2,
        personaName = "Sarah",
        personaRolePt = "Atendente de check-in",
        personaInitials = "SA",
        defaultAccent = VoiceAccent.US,
        estimatedMinutes = 3,
        baseXp = 40,
        missionsPt = listOf(
            "Cumprimentar e informar o destino do voo",
            "Pedir um assento na janela ou corredor",
            "Perguntar sobre bagagem despachada ou portão"
        ),
        missionHintsKeywords = listOf(
            listOf("miami", "flight", "check in", "passport", "flying", "hello", "hi"),
            listOf("window", "aisle", "seat", "prefer", "sit"),
            listOf("bag", "luggage", "suitcase", "gate", "boarding", "check")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("I'd like to check in for my flight to Miami.", "Gostaria de fazer check-in para meu voo para Miami."),
            WarmupPhrase("Could I have a window seat, please?", "Poderia me dar um assento na janela, por favor?"),
            WarmupPhrase("Which gate does the flight leave from?", "De qual portão o voo sai?")
        ),
        openingLineEn = "Good morning! Welcome to SkyAir. Where are you flying today, and may I see your passport?",
        openingLinePt = "Bom dia! Bem-vindo à SkyAir. Para onde você está voando hoje, e posso ver seu passaporte?",
        starterSuggestions = listOf(
            SuggestedReply("Hi! I'm flying to Miami. Here is my passport.", "Oi! Estou voando para Miami. Aqui está meu passaporte."),
            SuggestedReply("Good morning! I'd like to check in for my flight to Miami.", "Bom dia! Gostaria de fazer check-in para meu voo para Miami.")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "Thank you! I found your reservation. Would you prefer a window seat or an aisle seat for this flight?",
                replyPt = "Obrigada! Encontrei sua reserva. Você prefere um assento na janela ou no corredor para este voo?",
                missionKeywords = listOf("miami", "passport", "flight", "check"),
                suggestions = listOf(
                    SuggestedReply("Could I have a window seat, please?", "Poderia me dar um assento na janela, por favor?"),
                    SuggestedReply("An aisle seat would be great, thanks.", "Um assento no corredor seria ótimo, obrigado.")
                )
            ),
            ScriptedTurn(
                replyEn = "Got it — you're in seat 14A! Are you checking any bags today, or just bringing a carry-on?",
                replyPt = "Anotado — você ficou no assento 14A! Vai despachar alguma mala hoje ou levar apenas bagagem de mão?",
                missionKeywords = listOf("window", "aisle", "seat"),
                suggestions = listOf(
                    SuggestedReply("I have one suitcase to check. Which gate is it?", "Tenho uma mala para despachar. Qual é o portão?"),
                    SuggestedReply("Just this carry-on bag. What time does boarding start?", "Só esta mala de mão. Que horas começa o embarque?")
                )
            ),
            ScriptedTurn(
                replyEn = "Perfect, your bag is tagged all the way to Miami. Boarding starts at 10:20 AM at Gate B12. Do you have any other questions?",
                replyPt = "Perfeito, sua mala está etiquetada até Miami. O embarque começa às 10h20 no portão B12. Você tem mais alguma dúvida?",
                missionKeywords = listOf("bag", "luggage", "suitcase", "gate", "carry"),
                suggestions = listOf(
                    SuggestedReply("No, that's everything. Thank you so much!", "Não, é só isso. Muito obrigado!"),
                    SuggestedReply("Is there a security line nearby?", "Tem uma fila de segurança por perto?")
                )
            )
        ),
        wrapUpLineEn = "You're all set! Here is your boarding pass. Have a wonderful flight to Miami!",
        wrapUpLinePt = "Tudo pronto! Aqui está seu cartão de embarque. Tenha um ótimo voo para Miami!",
        recommendedPhrases = listOf(
            RecommendedPhrase("I'd like to check in one bag.", "Gostaria de despachar uma mala.", "Mais educado do que 'I want to check one bag'."),
            RecommendedPhrase("Is the flight on time?", "O voo está no horário?", "Útil antes de ir para o portão."),
            RecommendedPhrase("What time does boarding begin?", "Que horas começa o embarque?", "Expressão natural em qualquer aeroporto.")
        )
    ),
    Scenario(
        id = "travel_hotel_issue",
        titlePt = "Problema na reserva do hotel",
        subtitlePt = "Resolva um engano no quarto com educação",
        contextPt = "Você chegou cansado a um hotel em Londres e descobriu que sua reserva aparece com duas camas de solteiro, mas você pediu cama de casal e vista silenciosa.",
        category = ScenarioCategory.TRAVEL,
        level = CefrLevel.B1_B2,
        personaName = "Oliver",
        personaRolePt = "Recepcionista de hotel",
        personaInitials = "OL",
        defaultAccent = VoiceAccent.UK,
        estimatedMinutes = 4,
        baseXp = 50,
        missionsPt = listOf(
            "Explicar o erro no tipo de cama da reserva",
            "Pedir um quarto silencioso ou com cama de casal",
            "Confirmar horário do café da manhã ou Wi-Fi"
        ),
        missionHintsKeywords = listOf(
            listOf("booked", "reservation", "double", "king", "queen", "twin", "bed", "mistake"),
            listOf("quiet", "change", "switch", "another room", "available", "noise"),
            listOf("breakfast", "wifi", "wi-fi", "password", "check-out", "included")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("I think there might be a small mix-up with my booking.", "Acho que houve uma pequena confusão na minha reserva."),
            WarmupPhrase("Is there any chance I could switch to a quiet room?", "Há alguma chance de eu trocar para um quarto silencioso?"),
            WarmupPhrase("What time is breakfast served?", "Que horas o café da manhã é servido?")
        ),
        openingLineEn = "Good evening and welcome to The Thames Hotel. I see your booking here for three nights in a twin room. Shall I grab your key cards?",
        openingLinePt = "Boa noite e bem-vindo ao The Thames Hotel. Vejo sua reserva aqui para três noites em um quarto com duas camas de solteiro. Posso pegar seus cartões-chave?",
        starterSuggestions = listOf(
            SuggestedReply("Actually, I booked a double bed. Could you check that, please?", "Na verdade, reservei cama de casal. Poderia verificar, por favor?"),
            SuggestedReply("I think there's a mix-up — I requested a queen room.", "Acho que houve um engano — eu pedi um quarto com cama queen.")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "Oh, I do apologise for that! Let me check our system. Yes, I see your original note here. Would you prefer a higher floor away from the street?",
                replyPt = "Oh, peço desculpas por isso! Deixe-me checar nosso sistema. Sim, vejo sua observação original aqui. Você prefere um andar mais alto, longe da rua?",
                missionKeywords = listOf("booked", "double", "bed", "mix-up", "reservation"),
                suggestions = listOf(
                    SuggestedReply("Yes, please! A quiet room on a higher floor would be lovely.", "Sim, por favor! Um quarto silencioso em um andar mais alto seria ótimo."),
                    SuggestedReply("That sounds great, thank you for sorting it out.", "Parece ótimo, obrigado por resolver isso.")
                )
            ),
            ScriptedTurn(
                replyEn = "Wonderful, I've upgraded you to room 508 with a queen bed overlooking the courtyard — at no extra charge. Anything else I can help with?",
                replyPt = "Maravilha, fiz um upgrade para o quarto 508 com cama queen e vista para o pátio — sem custo extra. Posso ajudar em algo mais?",
                missionKeywords = listOf("quiet", "floor", "room", "great"),
                suggestions = listOf(
                    SuggestedReply("That's so kind! What time is breakfast served?", "Que gentileza! Que horas o café da manhã é servido?"),
                    SuggestedReply("Could I have the Wi-Fi password and check-out time?", "Poderia me passar a senha do Wi-Fi e o horário do check-out?")
                )
            ),
            ScriptedTurn(
                replyEn = "Breakfast is served from 7 to 10 AM downstairs, and the Wi-Fi code is printed inside your key folder. Enjoy your stay in London!",
                replyPt = "O café da manhã é servido das 7h às 10h lá embaixo, e a senha do Wi-Fi está impressa dentro do envelope da chave. Aproveite sua estadia em Londres!",
                missionKeywords = listOf("breakfast", "wifi", "wi-fi", "check-out"),
                suggestions = listOf(
                    SuggestedReply("Thank you so much for your help, Oliver!", "Muito obrigado pela ajuda, Oliver!"),
                    SuggestedReply("Thanks, have a great evening!", "Obrigado, tenha uma ótima noite!")
                )
            )
        ),
        wrapUpLineEn = "My pleasure! The lifts are just to your right. Have a restful night!",
        wrapUpLinePt = "O prazer é meu! Os elevadores ficam logo à sua direita. Tenha uma noite descansada!",
        recommendedPhrases = listOf(
            RecommendedPhrase("There seems to be a mix-up with my booking.", "Parece haver uma confusão na minha reserva.", "Forma muito educada de apontar um erro."),
            RecommendedPhrase("Thanks for sorting that out.", "Obrigado por resolver isso.", "Muito usado no inglês britânico e americano."),
            RecommendedPhrase("At no extra charge", "Sem custo adicional", "Expressão comum em upgrades e serviços.")
        )
    ),
    Scenario(
        id = "travel_restaurant_order",
        titlePt = "Pedindo no restaurante",
        subtitlePt = "Escolha o prato, tire dúvidas e peça a conta",
        contextPt = "Você está jantando em um bistrô movimentado em Nova York. Pergunte uma recomendação ao garçom, faça seu pedido com alguma preferência alimentar e peça a conta no final.",
        category = ScenarioCategory.TRAVEL,
        level = CefrLevel.A1_A2,
        personaName = "Marco",
        personaRolePt = "Garçom do bistrô",
        personaInitials = "MA",
        defaultAccent = VoiceAccent.US,
        estimatedMinutes = 3,
        baseXp = 40,
        missionsPt = listOf(
            "Pedir uma recomendação ou perguntar sobre um prato",
            "Fazer o pedido de comida e bebida",
            "Pedir a conta no final da conversa"
        ),
        missionHintsKeywords = listOf(
            listOf("recommend", "popular", "special", "vegetarian", "spicy", "menu"),
            listOf("have", "order", "like", "pasta", "salmon", "steak", "water", "juice", "wine"),
            listOf("check", "bill", "pay", "card", "tip")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("What do you recommend here?", "O que você recomenda aqui?"),
            WarmupPhrase("I'll have the grilled salmon and sparkling water.", "Vou querer o salmão grelhado e água com gás."),
            WarmupPhrase("Could we get the check, please?", "Poderia trazer a conta, por favor?")
        ),
        openingLineEn = "Hey there! Welcome to Bistro Verde. Have you had a chance to look at the menu, or can I start you off with something to drink?",
        openingLinePt = "Olá! Bem-vindo ao Bistro Verde. Já conseguiu dar uma olhada no cardápio, ou posso começar trazendo algo para beber?",
        starterSuggestions = listOf(
            SuggestedReply("Hi! What dish do you recommend tonight?", "Oi! Qual prato você recomenda hoje à noite?"),
            SuggestedReply("Could I start with sparkling water? Also, what's the house special?", "Posso começar com água com gás? E qual é o especial da casa?")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "Our grilled salmon with lemon butter and the homemade mushroom pasta are super popular! Are you ready to order, or do you have any food allergies?",
                replyPt = "Nosso salmão grelhado na manteiga de limão e a massa artesanal de cogumelos são super populares! Está pronto para pedir ou tem alguma alergia alimentar?",
                missionKeywords = listOf("recommend", "special", "popular", "menu"),
                suggestions = listOf(
                    SuggestedReply("I'll have the grilled salmon and an iced tea, please.", "Vou querer o salmão grelhado e um chá gelado, por favor."),
                    SuggestedReply("The mushroom pasta sounds delicious! Could you make it without garlic?", "A massa de cogumelos parece deliciosa! Pode fazer sem alho?")
                )
            ),
            ScriptedTurn(
                replyEn = "Great choice! I'll put that right in for you. — Fast forward a bit: everything tasted good? Can I bring you dessert or the check?",
                replyPt = "Ótima escolha! Vou enviar para a cozinha agora. — Avançando um pouco: estava tudo gostoso? Posso trazer a sobremesa ou a conta?",
                missionKeywords = listOf("salmon", "pasta", "have", "order", "like", "tea", "water"),
                suggestions = listOf(
                    SuggestedReply("Everything was amazing! Could I get the check, please?", "Estava tudo incrível! Poderia trazer a conta, por favor?"),
                    SuggestedReply("No dessert today, thanks. Can I pay by card?", "Sem sobremesa hoje, obrigado. Posso pagar com cartão?")
                )
            )
        ),
        wrapUpLineEn = "Absolutely! I'll bring the card reader right over. Thanks for dining with us tonight!",
        wrapUpLinePt = "Com certeza! Já trago a maquininha de cartão. Obrigado por jantar conosco hoje!",
        recommendedPhrases = listOf(
            RecommendedPhrase("I'll have the…", "Eu vou querer o/a…", "Muito mais natural em restaurantes do que 'I want'."),
            RecommendedPhrase("Could I get that on the side?", "Pode trazer isso à parte?", "Perfeito para molhos e acompanhamentos."),
            RecommendedPhrase("Can I pay by card?", "Posso pagar com cartão?", "Frase direta para fechar a conta.")
        )
    ),
    Scenario(
        id = "travel_immigration",
        titlePt = "Passando pela imigração",
        subtitlePt = "Responda com calma e clareza na chegada",
        contextPt = "Você acabou de pousar no exterior e está na fila da imigração. Responda de forma objetiva sobre o motivo da viagem, tempo de estadia e onde ficará hospedado.",
        category = ScenarioCategory.TRAVEL,
        level = CefrLevel.B1_B2,
        personaName = "Officer Reed",
        personaRolePt = "Agente de imigração",
        personaInitials = "OR",
        defaultAccent = VoiceAccent.US,
        estimatedMinutes = 3,
        baseXp = 50,
        missionsPt = listOf(
            "Informar o motivo da viagem (turismo, trabalho ou estudo)",
            "Dizer quantos dias vai ficar e data de retorno",
            "Informar onde ficará hospedado"
        ),
        missionHintsKeywords = listOf(
            listOf("vacation", "tourism", "holiday", "business", "conference", "visit", "study"),
            listOf("days", "week", "weeks", "return", "leaving", "staying"),
            listOf("hotel", "airbnb", "friend", "downtown", "address", "stay")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("I'm here on vacation for ten days.", "Estou aqui de férias por dez dias."),
            WarmupPhrase("I have a return ticket for next Friday.", "Tenho passagem de volta para a próxima sexta-feira."),
            WarmupPhrase("I'm staying at a hotel downtown.", "Vou ficar hospedado em um hotel no centro.")
        ),
        openingLineEn = "Next, please. Passport and boarding pass. What is the purpose of your visit today?",
        openingLinePt = "Próximo, por favor. Passaporte e cartão de embarque. Qual é o motivo da sua visita hoje?",
        starterSuggestions = listOf(
            SuggestedReply("Hello! Here's my passport. I'm here on vacation.", "Olá! Aqui está meu passaporte. Estou aqui de férias."),
            SuggestedReply("Good morning. I'm visiting for a tech conference and some sightseeing.", "Bom dia. Estou visitando para uma conferência de tecnologia e turismo.")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "Okay. How long do you plan to stay, and do you already have a return flight booked?",
                replyPt = "Certo. Quanto tempo você planeja ficar, e já tem voo de volta reservado?",
                missionKeywords = listOf("vacation", "tourism", "business", "conference", "visit"),
                suggestions = listOf(
                    SuggestedReply("I'm staying for ten days. My return flight is on the 18th.", "Vou ficar dez dias. Meu voo de volta é no dia 18."),
                    SuggestedReply("For one week — I have my return ticket printed right here.", "Por uma semana — tenho minha passagem de volta impressa aqui.")
                )
            ),
            ScriptedTurn(
                replyEn = "Good. And where will you be staying during your trip?",
                replyPt = "Ótimo. E onde você ficará hospedado durante a viagem?",
                missionKeywords = listOf("day", "week", "return", "ticket", "flight"),
                suggestions = listOf(
                    SuggestedReply("I'm staying at the Grand Central Hotel downtown.", "Vou ficar no Grand Central Hotel, no centro."),
                    SuggestedReply("At a friend's apartment near the park. I have the address.", "No apartamento de um amigo perto do parque. Tenho o endereço.")
                )
            )
        ),
        wrapUpLineEn = "Everything looks in order. Please look at the camera — welcome, and enjoy your trip!",
        wrapUpLinePt = "Parece tudo em ordem. Por favor olhe para a câmera — bem-vindo e boa viagem!",
        recommendedPhrases = listOf(
            RecommendedPhrase("I'm here for tourism / on vacation.", "Estou aqui a turismo / de férias.", "Use 'on vacation' (nunca 'in vacation')."),
            RecommendedPhrase("I have my return ticket ready.", "Estou com minha passagem de volta em mãos.", "Mostra organização e segurança."),
            RecommendedPhrase("Nothing to declare.", "Nada a declarar.", "Padrão ao passar pela alfândega.")
        )
    ),

    // ── TRABALHO (4) ─────────────────────────────────────────────────────────
    Scenario(
        id = "work_job_interview",
        titlePt = "Entrevista de emprego",
        subtitlePt = "Apresente sua experiência e pontos fortes",
        contextPt = "Você está em uma entrevista em inglês para uma vaga internacional. Fale sobre sua trajetória, cite um projeto ou conquista e faça uma pergunta inteligente sobre a equipe.",
        category = ScenarioCategory.WORK,
        level = CefrLevel.B1_B2,
        personaName = "Claire",
        personaRolePt = "Recrutadora sênior",
        personaInitials = "CL",
        defaultAccent = VoiceAccent.US,
        estimatedMinutes = 5,
        baseXp = 60,
        missionsPt = listOf(
            "Apresentar brevemente sua experiência profissional",
            "Citar um ponto forte ou resultado concreto",
            "Fazer uma pergunta sobre a vaga ou equipe"
        ),
        missionHintsKeywords = listOf(
            listOf("years", "experience", "work", "background", "engineer", "designer", "manager", "role"),
            listOf("strength", "project", "improved", "built", "led", "team", "problem", "achieved"),
            listOf("culture", "team", "day-to-day", "challenge", "question", "what", "how")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("I have four years of experience working with cross-functional teams.", "Tenho quatro anos de experiência trabalhando com equipes multidisciplinares."),
            WarmupPhrase("One achievement I'm proud of is reducing errors by 30%.", "Uma conquista da qual me orgulho é ter reduzido erros em 30%."),
            WarmupPhrase("What does a typical week look like for this team?", "Como é uma semana típica para esta equipe?")
        ),
        openingLineEn = "Hi! Thanks so much for making time today. To kick things off, could you tell me a little about yourself and your background?",
        openingLinePt = "Oi! Muito obrigada por reservar um tempo hoje. Para começar, você poderia falar um pouco sobre você e sua trajetória?",
        starterSuggestions = listOf(
            SuggestedReply("Thanks for having me! I've worked in tech for four years focusing on product delivery.", "Obrigado pelo convite! Trabalho com tecnologia há quatro anos focado em entrega de produto."),
            SuggestedReply("Hi Claire! I'm a problem-solver with experience leading small projects and helping clients.", "Oi Claire! Sou alguém focado em resolver problemas, com experiência liderando projetos pequenos.")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "That's a really solid background! Could you share one project or strength you're especially proud of?",
                replyPt = "Essa é uma base muito sólida! Você poderia compartilhar um projeto ou ponto forte do qual se orgulha especialmente?",
                missionKeywords = listOf("work", "experience", "years", "background", "focus"),
                suggestions = listOf(
                    SuggestedReply("In my last project, I reorganized our workflow and cut delivery time in half.", "No meu último projeto, reorganizei nosso fluxo e reduzi o prazo de entrega pela metade."),
                    SuggestedReply("My biggest strength is clear communication across remote teams.", "Meu maior ponto forte é comunicação clara entre equipes remotas.")
                )
            ),
            ScriptedTurn(
                replyEn = "Impressive impact! We love hearing concrete examples like that. Before we wrap up, what questions do you have for me about the role or our team?",
                replyPt = "Impacto impressionante! Adoramos ouvir exemplos concretos assim. Antes de encerrarmos, que perguntas você tem para mim sobre a vaga ou nossa equipe?",
                missionKeywords = listOf("project", "strength", "team", "cut", "improved", "communication"),
                suggestions = listOf(
                    SuggestedReply("What are the biggest priorities for the team over the next six months?", "Quais são as maiores prioridades da equipe nos próximos seis meses?"),
                    SuggestedReply("How would you describe the team's day-to-day culture?", "Como você descreveria a cultura do dia a dia da equipe?")
                )
            )
        ),
        wrapUpLineEn = "Great question — we value async collaboration and fast feedback. Thank you for a fantastic chat; our team will follow up early next week!",
        wrapUpLinePt = "Ótima pergunta — valorizamos colaboração assíncrona e feedback rápido. Obrigada pela ótima conversa; nosso time retornará no início da próxima semana!",
        recommendedPhrases = listOf(
            RecommendedPhrase("Thanks for having me today.", "Obrigado por me receber hoje.", "Abertura confiante e natural em entrevistas."),
            RecommendedPhrase("I've been working in this field for…", "Tenho trabalhado nessa área há…", "Present perfect continuous para experiência atual."),
            RecommendedPhrase("I'm really excited about the opportunity to…", "Estou muito animado com a oportunidade de…", "Demonstra interesse genuíno.")
        )
    ),
    Scenario(
        id = "work_daily_standup",
        titlePt = "Daily stand-up de equipe",
        subtitlePt = "Reporte avanços, prioridades e bloqueios",
        contextPt = "É a reunião diária rápida de 15 minutos com seu time global. Diga o que fez ontem, o que fará hoje e avise se existe algum impedimento.",
        category = ScenarioCategory.WORK,
        level = CefrLevel.B1_B2,
        personaName = "Devon",
        personaRolePt = "Tech Lead",
        personaInitials = "DE",
        defaultAccent = VoiceAccent.US,
        estimatedMinutes = 3,
        baseXp = 45,
        missionsPt = listOf(
            "Contar o que concluiu ontem",
            "Informar sua principal tarefa de hoje",
            "Mencionar se há algum bloqueio (ou pedir ajuda)"
        ),
        missionHintsKeywords = listOf(
            listOf("yesterday", "finished", "wrapped up", "completed", "fixed", "updated"),
            listOf("today", "working on", "plan to", "focus", "next", "review"),
            listOf("blocker", "blocked", "waiting", "stuck", "help", "no blockers")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("Yesterday I wrapped up the login screen.", "Ontem eu finalizei a tela de login."),
            WarmupPhrase("Today I'm focusing on testing the new API.", "Hoje estou focado em testar a nova API."),
            WarmupPhrase("I'm slightly blocked waiting for design feedback.", "Estou um pouco bloqueado aguardando retorno do design.")
        ),
        openingLineEn = "Morning everyone! Ready for our quick stand-up? Let's start with you — how did yesterday go?",
        openingLinePt = "Bom dia pessoal! Prontos para nossa daily rápida? Vamos começar com você — como foi ontem?",
        starterSuggestions = listOf(
            SuggestedReply("Morning! Yesterday I finished the report and fixed two small bugs.", "Bom dia! Ontem finalizei o relatório e corrigi dois bugs pequenos."),
            SuggestedReply("Hi team! Yesterday I wrapped up the client presentation.", "Oi time! Ontem concluí a apresentação do cliente.")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "Nice work getting that across the finish line! What's on your plate for today?",
                replyPt = "Bom trabalho por concluir isso! O que está na sua lista para hoje?",
                missionKeywords = listOf("yesterday", "finished", "wrapped", "fixed", "bug", "report"),
                suggestions = listOf(
                    SuggestedReply("Today I'm working on the onboarding flow and code reviews.", "Hoje estou trabalhando no fluxo de onboarding e revisões."),
                    SuggestedReply("Today I plan to test the release and update the docs.", "Hoje planejo testar a versão e atualizar a documentação.")
                )
            ),
            ScriptedTurn(
                replyEn = "Sounds like a clear plan. Any blockers or anything the team can unblock for you?",
                replyPt = "Parece um plano claro. Algum bloqueio ou algo em que o time possa ajudar?",
                missionKeywords = listOf("today", "working", "plan", "test", "review"),
                suggestions = listOf(
                    SuggestedReply("I'm waiting on API credentials from backend — could someone check?", "Estou esperando as credenciais da API — alguém poderia checar?"),
                    SuggestedReply("No blockers on my side right now, all good!", "Sem bloqueios do meu lado agora, tudo certo!")
                )
            )
        ),
        wrapUpLineEn = "Awesome, I'll ping you right after the call if needed. Thanks for the crisp update!",
        wrapUpLinePt = "Ótimo, te chamo logo após a call se precisar. Obrigado pela atualização objetiva!",
        recommendedPhrases = listOf(
            RecommendedPhrase("I wrapped up…", "Eu finalizei…", "Muito natural em reuniões ágeis."),
            RecommendedPhrase("What's on my plate today is…", "O que tenho na minha lista hoje é…", "Expressão idiomática muito usada no trabalho."),
            RecommendedPhrase("No blockers on my end.", "Sem impedimentos da minha parte.", "Curto, claro e profissional.")
        )
    ),
    Scenario(
        id = "work_deadline_negotiation",
        titlePt = "Negociando prazo com cliente",
        subtitlePt = "Defenda qualidade e proponha uma entrega realista",
        contextPt = "Um cliente internacional pediu para antecipar uma entrega grande para sexta-feira. Explique o impacto no escopo, proponha uma alternativa em fases e alinhe o próximo passo.",
        category = ScenarioCategory.WORK,
        level = CefrLevel.C1,
        personaName = "Hannah",
        personaRolePt = "Diretora de Produto (Cliente)",
        personaInitials = "HA",
        defaultAccent = VoiceAccent.UK,
        estimatedMinutes = 5,
        baseXp = 70,
        missionsPt = listOf(
            "Validar a urgência do cliente com empatia",
            "Explicar o risco de antecipar todo o escopo",
            "Propor entrega em fases ou nova data realista"
        ),
        missionHintsKeywords = listOf(
            listOf("understand", "priority", "important", "launch", "appreciate", "sense"),
            listOf("risk", "quality", "testing", "tight", "scope", "trade-off", "rush"),
            listOf("phase", "friday", "monday", "wednesday", "split", "mvp", "first", "next week")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("I completely understand why Friday matters for your launch.", "Entendo perfeitamente por que sexta é importante para o lançamento."),
            WarmupPhrase("Rushing the full scope would compromise quality.", "Apressar todo o escopo comprometeria a qualidade."),
            WarmupPhrase("What if we split the delivery into two phases?", "E se dividíssemos a entrega em duas fases?")
        ),
        openingLineEn = "Thanks for jumping on a quick call. Our leadership just moved the demo up — is there any way we can deliver the entire feature set by this Friday?",
        openingLinePt = "Obrigada por entrar nesta call rápida. Nossa liderança adiantou a demonstração — há alguma forma de entregar todas as funcionalidades até esta sexta?",
        starterSuggestions = listOf(
            SuggestedReply("I totally understand the urgency. However, rushing everything puts quality at risk.", "Entendo totalmente a urgência. Porém, apressar tudo coloca a qualidade em risco."),
            SuggestedReply("That makes sense for the demo. Can we look at the trade-offs of doing the full scope?", "Faz sentido para a demo. Podemos avaliar os impactos do escopo completo?")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "Fair point — we definitely don't want bugs during the executive demo. What alternative would you suggest so we still have something strong on Friday?",
                replyPt = "Bom ponto — definitivamente não queremos bugs na demo executiva. Que alternativa você sugeriria para ainda termos algo forte na sexta?",
                missionKeywords = listOf("understand", "risk", "quality", "scope", "urgency"),
                suggestions = listOf(
                    SuggestedReply("We can ship the core workflow by Friday and deliver phase two on Tuesday.", "Podemos entregar o fluxo principal na sexta e a fase dois na terça."),
                    SuggestedReply("Let's prioritize the top two screens for Friday and keep analytics for next week.", "Vamos priorizar as duas telas principais para sexta e deixar analytics para a semana que vem.")
                )
            ),
            ScriptedTurn(
                replyEn = "That phased approach actually sounds very smart. Can you send me a quick written recap so I can align expectations with leadership?",
                replyPt = "Essa abordagem em fases na verdade parece bem inteligente. Pode me enviar um resumo rápido por escrito para eu alinhar as expectativas com a liderança?",
                missionKeywords = listOf("phase", "friday", "tuesday", "core", "prioritize", "week"),
                suggestions = listOf(
                    SuggestedReply("Absolutely! I'll email the updated timeline right after this call.", "Com certeza! Vou enviar o cronograma atualizado por e-mail logo após esta call."),
                    SuggestedReply("Yes, I'll share the phase-one checklist within an hour.", "Sim, compartilho o checklist da fase um em até uma hora.")
                )
            )
        ),
        wrapUpLineEn = "Brilliant, I really appreciate your transparency and proactive plan. Speak soon!",
        wrapUpLinePt = "Excelente, agradeço muito sua transparência e plano proativo. Falamos em breve!",
        recommendedPhrases = listOf(
            RecommendedPhrase("Let's align on the trade-offs.", "Vamos alinhar os prós e contras / concessões.", "Vocabulário executivo natural (C1)."),
            RecommendedPhrase("A phased rollout lowers the risk.", "Uma entrega em fases reduz o risco.", "Ótima alternativa a simplesmente dizer 'no'."),
            RecommendedPhrase("I'll follow up with a written recap.", "Vou enviar um resumo por escrito em seguida.", "Fecha negociações com profissionalismo.")
        )
    ),
    Scenario(
        id = "work_networking",
        titlePt = "Networking em conferência",
        subtitlePt = "Puxe assunto e troque contatos no coffee break",
        contextPt = "No intervalo de um evento internacional, você puxa conversa com uma profissional que também assistiu à palestra principal. Comente o evento, fale do seu trabalho e troquem contato.",
        category = ScenarioCategory.WORK,
        level = CefrLevel.B1_B2,
        personaName = "Priya",
        personaRolePt = "Gerente de Marketing",
        personaInitials = "PR",
        defaultAccent = VoiceAccent.US,
        estimatedMinutes = 3,
        baseXp = 45,
        missionsPt = listOf(
            "Comentar o que achou da palestra ou do evento",
            "Contar com o que você trabalha",
            "Propor manter contato (LinkedIn ou e-mail)"
        ),
        missionHintsKeywords = listOf(
            listOf("talk", "keynote", "event", "session", "loved", "interesting", "great"),
            listOf("work", "company", "brazil", "role", "developer", "design", "marketing", "product"),
            listOf("linkedin", "connect", "contact", "email", "stay in touch", "card")
        ),
        warmupPhrases = listOf(
            WarmupPhrase("What did you think of the keynote?", "O que você achou da palestra principal?"),
            WarmupPhrase("I work as a… based in Brazil.", "Eu trabalho como… morando no Brasil."),
            WarmupPhrase("Can we connect on LinkedIn?", "Podemos nos conectar no LinkedIn?")
        ),
        openingLineEn = "Hey! This coffee line is moving fast for once. Did you catch the opening keynote just now?",
        openingLinePt = "Oi! Essa fila do café está andando rápido pela primeira vez. Você assistiu à palestra de abertura agora há pouco?",
        starterSuggestions = listOf(
            SuggestedReply("Yes! I really enjoyed the real-world examples. How about you?", "Sim! Gostei muito dos exemplos práticos. E você?"),
            SuggestedReply("I did — super inspiring talk! Is this your first time at this event?", "Assisti — palestra super inspiradora! É sua primeira vez neste evento?")
        ),
        scriptedTurns = listOf(
            ScriptedTurn(
                replyEn = "Totally agree, the Q&A was my favorite part! I'm Priya, by the way — I lead growth marketing at a startup in Austin. What brings you here?",
                replyPt = "Concordo totalmente, a parte de perguntas foi minha favorita! Sou a Priya, aliás — lidero marketing de crescimento em uma startup em Austin. O que te traz aqui?",
                missionKeywords = listOf("yes", "enjoyed", "talk", "keynote", "inspiring", "great"),
                suggestions = listOf(
                    SuggestedReply("Nice to meet you! I work in product in Brazil and came to learn new trends.", "Prazer! Trabalho com produto no Brasil e vim aprender novas tendências."),
                    SuggestedReply("I'm a software developer looking to meet people from global teams.", "Sou desenvolvedor de software buscando conhecer pessoas de times globais.")
                )
            ),
            ScriptedTurn(
                replyEn = "Oh, I've always wanted to visit Brazil! Sounds like we're working on very similar challenges. The next session is about to start soon.",
                replyPt = "Ah, sempre quis visitar o Brasil! Parece que trabalhamos com desafios bem parecidos. A próxima sessão já vai começar.",
                missionKeywords = listOf("work", "brazil", "product", "developer", "company", "team"),
                suggestions = listOf(
                    SuggestedReply("It was great chatting! Can we connect on LinkedIn to stay in touch?", "Foi ótimo conversar! Podemos nos conectar no LinkedIn para manter contato?"),
                    SuggestedReply("Let's swap contacts — here's my LinkedIn QR code!", "Vamos trocar contatos — aqui está o QR code do meu LinkedIn!")
                )
            )
        ),
        wrapUpLineEn = "Just sent you a connection request! Enjoy the rest of the conference!",
        wrapUpLinePt = "Acabei de te mandar convite de conexão! Aproveite o resto da conferência!",
        recommendedPhrases = listOf(
            RecommendedPhrase("Did you catch the keynote?", "Você conseguiu assistir à palestra principal?", "'Catch' é super natural para eventos/palestras."),
            RecommendedPhrase("What brings you to the conference?", "O que te traz à conferência?", "Melhor quebra-gelo do que 'What is your job?'."),
            RecommendedPhrase("Let's stay in touch!", "Vamos manter contato!", "Despedida amigável e profissional.")
        )
    )
)
