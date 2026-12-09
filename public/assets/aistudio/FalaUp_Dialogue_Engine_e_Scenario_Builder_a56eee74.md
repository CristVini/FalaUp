# FalaUp — Dialogue Engine & Scenario Builder

**Especificação de arquitetura e implementação | v1.0 | 09/12/2026**  
**Status:** proposta técnica para implementação, ainda não executada  
**Repositório de referência:** [CristVini/FalaUp](https://github.com/CristVini/FalaUp)  
**Princípio central:** conversação por regras, conteúdo revisado e estado explícito. Nenhum Bud, LLM, serviço de IA generativa, embedding, classificador treinado ou dependência de inferência no motor.

---

## 1. Visão do produto

O FalaUp é um jogo educacional de conversação em inglês. O jogador entra em situações do cotidiano, assume objetivos e interage com personagens que respondem de maneira contextual. O aprendizado acontece pela prática, pelo feedback e pela repetição em contextos diferentes.

O objetivo não é construir um chatbot universal. É construir um sistema de diálogo de domínio limitado, semelhante aos sistemas de NPCs de RPG, mas com entrada de texto livre e regras linguísticas projetadas para estudantes de inglês.

O produto terá dois subsistemas independentes:

| Subsistema | Responsabilidade |
|---|---|
| **Dialogue Engine** | Interpretar frases dentro de um cenário, registrar fatos, escolher transições, produzir respostas e avaliar objetivos. |
| **Scenario Builder** | Criar, revisar, simular, testar, versionar e exportar o conteúdo consumido pelo motor, sem escrever código de aplicação. |

O motor deve funcionar localmente, sem internet. O construtor é uma ferramenta interna da equipe, e não uma tela que o estudante precisa utilizar. A mesma estrutura de conteúdo atende aos universos Heróis, RPG e Sci-Fi existentes no aplicativo.

### 1.1 Objetivos

- Aceitar diversas maneiras de expressar uma intenção conhecida.
- Permitir que o estudante altere uma resposta, pule etapas, faça perguntas e retome o objetivo.
- Manter coerência de personagem e de situação ao longo de uma sessão.
- Dar feedback específico e revisado, sem inventar erros ou avaliações.
- Produzir variedade combinatória controlada por conteúdo, não por geração de linguagem.
- Criar novos cenários sem modificar o motor.
- Ter custo zero de inferência e baixo custo computacional por turno.
- Testar e reproduzir qualquer diálogo a partir da entrada, versão do conteúdo e estado inicial.

### 1.2 Limites deliberados

- Não promete compreensão de qualquer frase em qualquer assunto. Quando a frase está fora da cobertura, o personagem solicita esclarecimento ou oferece ajuda.
- Não produz textos inéditos por meio de modelos. Toda resposta é composta de modelos textuais, frases revisadas e valores permitidos.
- Não certifica proficiência CEFR, fluência oral ou pronúncia com base em quantidade de palavras ou reconhecimento de voz.
- Não interpreta transcrição como prova de pronúncia correta.
- Não executa ações no sistema operacional, rede ou sistemas externos.
- Não inclui publicidade, autenticação, assinaturas ou energia dentro do motor. Esses sistemas pertencem à camada do jogo.
- Não usa Bud, Liquid, Gemini, OpenAI, modelos locais, embeddings, serviços de correção com IA ou APIs de conversação.

**Precisão da expressão “sem IA”:** o diálogo, as correções e a progressão serão determinísticos. A voz existente no Android é uma integração periférica e pode utilizar modelos de aprendizado de máquina internamente, dependendo do provedor. Caso a exigência seja ausência absoluta de IA em todo o aplicativo, a versão estrita deve usar entrada por texto e áudio humano pré-gravado, sem SpeechRecognizer ou síntese neural. A voz pode ser habilitada separadamente apenas se esse limite for aceito. Não prometer reconhecimento livre de fala totalmente offline e sem modelos.

---

## 2. Ponto de partida no FalaUp

A inspeção estática anterior da branch `main` identificou Kotlin, Jetpack Compose, Room, Coroutines, ViewModels, 16 cenários e três universos visuais. Os caminhos abaixo se referem a essa fotografia do repositório; verificar a versão corrente antes de implementar.

| Arquivo existente | Evolução proposta |
|---|---|
| `data/ai/AiConversationRepository.kt` | Substituir o conceito por um contrato neutro `ConversationEngine` / adaptador de sessão. Manter compatibilidade temporária enquanto a UI migra. |
| `data/ai/SampleAiConversationRepository.kt` | Retirar do fluxo de produção após a nova implementação estar validada. Não usar como fallback oculto. |
| `data/DailySocialScenarios.kt` | Converter conteúdo para pacotes declarativos de cenários. |
| `data/TravelWorkScenarios.kt` | Idem. |
| `data/ScenarioCatalog.kt` | Evoluir para um catálogo de pacotes validados e versionados. |
| `ui/viewmodel/RoleplayViewModel.kt` | Consumir o estado e resultado de turno do novo motor; controlar ciclo de vida, não inferir intenções. |
| `data/ProgressRepository.kt` | Persistir conclusão e recompensas em transação idempotente. |
| `data/GamificationRules.kt` | Preservar regras do jogo fora do motor; corrigir duplicidade de bônus quando necessário. |
| `voice/VoiceController.kt` | Adaptador opcional de entrada/saída de voz; nenhuma dependência direta do motor. |
| `model/Models.kt` | Separar modelos de domínio do motor, conteúdo e modelos de UI. |

Não reconstruir as telas, os universos, o caderno de expressões ou a gamificação para implementar esta mudança. Corrigir o comportamento no núcleo e adaptar as interfaces existentes.

---

## 3. Arquitetura geral

```mermaid
flowchart TD
    A[Scenario Builder interno] --> B[Validador e compilador de conteúdo]
    B --> C[Pacote JSON versionado]
    C --> D[Catálogo local]
    U[Compose / entrada de texto] --> V[RoleplayViewModel]
    W[Voz opcional / adaptador externo] --> V
    V --> E[Dialogue Engine Kotlin]
    D --> E
    E --> N[Normalização e interpretação]
    N --> R[Resolução de regras e estado]
    R --> M[Validação de objetivos]
    R --> G[Feedback linguístico]
    M --> F[Composição de resposta]
    G --> F
    F --> V
    V --> P[Room / sessões e progresso]
    P --> S[Economia do jogo e sincronização opcional]
```

### 3.1 Decisões técnicas

| Tema | Decisão inicial |
|---|---|
| Linguagem do motor | Kotlin puro, módulo JVM sem dependência Android. |
| Interface Android | Manter Jetpack Compose. |
| Persistência | Room através de adaptadores na aplicação Android. |
| Conteúdo | JSON UTF-8, versionado, com esquema declarativo fechado. |
| Serialização | `kotlinx.serialization` ou biblioteca equivalente explicitamente aprovada; não acoplar o domínio a `org.json`. |
| Editor | Aplicação web interna React + TypeScript, ou CLI inicial de autoria. A escolha de web é recomendação, não exigência do runtime. |
| Simulação oficial | Executar o motor Kotlin verdadeiro pela CLI JVM. Não implementar um segundo motor em JavaScript. |
| Backend | Não necessário para o diálogo. Publicação remota opcional depois da validação local. |
| Aleatoriedade | Gerador pseudoaleatório com seed e algoritmo versionado; sem dependência de hora do sistema no motor. |
| Regras | DSL JSON limitada a operações registradas e tipadas; sem `eval`, scripts arbitrários ou execução dinâmica. |

O editor visual pode chamar um serviço interno que executa a CLI oficial, mas o aplicativo do aluno não depende desse serviço. Para o MVP, exportação JSON + execução local da CLI é suficiente.

### 3.2 Estrutura sugerida

```text
FalaUp/
  app/                             # Android existente
    src/main/java/.../
      data/dialogue/               # integração e persistência
      ui/viewmodel/                # adaptação para Compose
  dialogue-core/                   # Kotlin/JVM, sem Android
    src/main/kotlin/.../
      contract/                    # estado, entrada, saída
      content/                     # leitura, compilação e validação
      language/                    # normalização, padrões, entidades
      runtime/                     # interpretação, regras, transições
      feedback/                    # correções e avaliação
      learning/                    # revisão e adaptação determinística
    src/test/kotlin/.../
  dialogue-cli/                    # validação e replay do motor real
  content/
    schemas/                       # JSON Schema e versões
    shared/                        # léxico e regras reutilizáveis
    scenarios/                     # fontes dos cenários
    fixtures/                      # diálogos esperados e casos adversariais
    releases/                      # manifestos de pacotes publicados
  scenario-builder/                # editor interno (fase posterior)
  docs/
    IDEA.md
    MVP.md
    PLAN.md
    DesignSystem.md
```

Os nomes são uma proposta. Não mover toda a árvore atual antes de confirmar que o novo módulo compila e que a integração preserva os fluxos existentes.

---

## 4. Contrato do motor

O motor é uma função de estado: recebe cenário compilado, estado anterior e entrada do estudante; retorna novo estado e eventos. Não grava no banco, não toca áudio, não acessa a rede e não concede XP.

```kotlin
interface DialogueEngine {
    fun start(scenario: CompiledScenario, seed: Long): TurnResult
    fun turn(
        scenario: CompiledScenario,
        state: SessionState,
        input: TurnInput
    ): TurnResult
    fun summarize(
        scenario: CompiledScenario,
        state: SessionState
    ): SessionReport
}

data class TurnInput(
    val turnId: String,
    val text: String,
    val source: InputSource
)

enum class InputSource { TYPED, TRANSCRIBED, SUGGESTED }

enum class TurnOutcome {
    ACCEPTED, CLARIFICATION, UNSUPPORTED, FINISHED, ALREADY_FINISHED
}

data class TurnResult(
    val state: SessionState,
    val outcome: TurnOutcome,
    val replies: List<RenderedReply>,
    val feedback: List<LanguageFeedback>,
    val events: List<DialogueEvent>,
    val suggestions: List<SuggestedUtterance>
)
```

Os tipos auxiliares e nomes do exemplo são contratos propostos, não código completo pronto para compilação. A implementação deve manter estado imutável ou cópia defensiva, e possuir serialização explícita para recuperação da sessão.

### 4.1 Estado da sessão

| Campo | Finalidade |
|---|---|
| `sessionId` | Identificador persistente de uma tentativa. Criado pela aplicação. |
| `scenarioId`, `scenarioVersion` | Fixam a versão usada durante toda a sessão. |
| `engineVersion` | Identifica semântica do runtime e do PRNG. |
| `seed`, `rngState` | Permitem reproduzir a escolha de variações. |
| `nodeId` | Estado atual do diálogo. |
| `facts` | Valores tipados, como bebida, tamanho e destino. |
| `factEvidence` | Turno, trecho textual e origem de cada fato. |
| `pendingClarification` | Informação que precisa ser esclarecida. |
| `missionStates` | Objetivos pendentes, cumpridos ou revogados, com evidência. |
| `turns` | Histórico mínimo necessário para replay e avaliação. |
| `feedbackHistory` | Regras linguísticas acionadas e sugestões. |
| `recentReplyIds` | Evita repetir sempre a mesma resposta. |
| `status` | Ativa, concluída, abandonada. |

Uma alteração de pedido deve substituir ou remover fatos, não acumular valores incompatíveis. Uma missão dependente de um fato deve ser recalculada quando este for revogado.

### 4.2 Eventos

Eventos são dados tipados: `FactSet`, `FactRemoved`, `IntentRecognized`, `ClarificationRequested`, `MissionAchieved`, `MissionRevoked`, `ReplyRendered`, `FeedbackDetected`, `SessionFinished`. A aplicação pode ouvir os eventos para animar a interface. Apenas a camada de progresso registra conclusão e recompensas de forma idempotente.

Um `turnId` já processado não deve gerar um segundo turno nem segunda recompensa. O adaptador transacional deve retornar o resultado persistido ou rejeitar o mesmo identificador com entrada divergente.

---

## 5. Pipeline de processamento do texto

### 5.1 Normalização

1. Preservar texto original para a interface e evidência.
2. Limitar comprimento (proposta: 1.000 caracteres e até 4 frases por turno no MVP; rejeitar excesso sem truncamento silencioso).
3. Normalizar Unicode, apóstrofos tipográficos e espaços. Usar locale estável para lowercase.
4. Tokenizar mantendo limites de palavras, pontuação útil, números e posição original.
5. Expandir contrações por regras inequívocas: `don't` → `do not`, `can't` → `cannot`, `I'd like` → `I would like`. Não expandir `I'd` indiscriminadamente, pois pode significar `I had`.
6. Aplicar aliases revisados e específicos do contexto: `big` → `large` quando se refere ao tamanho de bebida.
7. Segmentar orações quando conectores como `but`, `actually`, `instead` ou pontuação indicarem mudança. Se a segmentação for ambígua, solicitar confirmação.

Não remover palavras como `not`, `no`, `without`, `instead` ou `never`. São essenciais para significado. Não corrigir automaticamente a fala do estudante antes da análise de feedback.

### 5.2 Reconhecimento de intenções

Intenção é o objetivo comunicativo. Cada cenário declara um conjunto limitado de intenções; parte delas pode vir de bibliotecas reutilizáveis.

| Intenção | Exemplos de expressão |
|---|---|
| `greet` | Hello; Good morning; Hi there. |
| `order_drink` | I'd like a latte; Can I get a coffee?; A tea, please. |
| `ask_price` | How much is it?; What's the price? |
| `change_order` | Actually, make it small; Can I change my order? |
| `cancel_order` | I don't want it anymore; Cancel my order. |
| `set_milk` | With oat milk; No milk; Whole milk, please. |
| `set_service` | To go; For here; I'll drink it here. |
| `set_payment` | By card; I'll pay in cash. |
| `ask_help` | Could you repeat that?; I don't understand. |

Usar padrões de tokens, grupos de aliases, entidades e contexto. Evitar `contains()` simples: `hi` não pode casar dentro de `this`; `go` em `go to the airport` não é necessariamente `to go`.

### 5.3 Seleção de candidatos

Proposta inicial de pontuação **ordinal**, não probabilidade estatística:

| Evidência | Pontos iniciais |
|---|---:|
| Padrão contextual completo | +60 |
| Entidade obrigatória presente | +20 |
| Compatibilidade com nó atual | +15 |
| Palavra ou expressão auxiliar | +5 (limitado) |
| Contradição com intenção | Eliminar candidato |
| Entidade exigida ausente | Eliminar ou produzir clarificação explícita |

Regra inicial: aceitar se `score >= 75` e diferença para candidato conflitante `>= 15`; caso contrário, esclarecer. Os limiares são parâmetros de calibração inicial, não valores cientificamente validados. Pontuação não deve favorecer interpretação errada só porque o personagem esperava determinada resposta.

Prioridade semântica: cancelamento, negação, alteração e correção explícita devem ser tratados antes de aplicar ações afirmativas incompatíveis. Se duas intenções não conflitantes aparecem no mesmo turno (pedido + pergunta de preço), podem ser aplicadas em ordem declarada. Para conflitos sem resolução inequívoca, não alterar o estado.

### 5.4 Entidades e extração de valores

Uma entidade é informação concreta: `drink=latte`, `size=large`, `milk=oat`, `service=takeaway`, `quantity=2`. Definir tipo, domínio permitido, aliases, evidência e operações admissíveis.

Tipos iniciais: `enum`, `boolean`, `integer` limitado, `money_minor_units` inteiro, `short_text` com limite e validação. Não usar ponto flutuante para dinheiro.

Exemplo: `I'd like two large coffees with oat milk, to go.` resulta em quantidade 2, tamanho grande, bebida café, leite de aveia e serviço para viagem. A mesma frase pode completar mais de um objetivo.

**Negação e referência:** `not a latte, a tea` deve extrair chá, não latte; `without milk` deve registrar ausência de leite; `make it small` pode resolver `it` para o único pedido ativo. Com dois pedidos ativos, perguntar qual deles. No MVP, um pedido por sessão é suficiente; múltiplos pedidos com diferentes atributos ficam fora do escopo até existir uma modelagem de itens.

### 5.5 Tolerância a erros

- Dicionário de erros comuns revisado; distância de edição limitada para termos do cenário com comprimento mínimo de cinco caracteres, apenas se houver candidato único e sem conflito semântico.
- Não aplicar fuzzy matching a números, valores, negações, nomes críticos ou palavras curtas.
- Correção sugerida não pode mudar o que o aluno disse sem evidência clara.
- Se o estudante escrever algo reconhecível porém gramaticalmente incorreto, aceitar a intenção quando segura e fornecer feedback separado.

### 5.6 Fluxo por turno

```text
validar entrada e estado
normalizar texto + segmentar orações
buscar intenções permitidas + candidatas globais do cenário
extrair entidades com evidências
resolver negações, correções, referências e conflitos
se cobertura insuficiente: responder com clarificação, sem inventar fatos
senão: aplicar operações permitidas em uma cópia do estado
recalcular objetivos e validar invariantes
selecionar transição e resposta elegível
avaliar regras linguísticas sobre texto original
renderizar resposta em inglês e tradução correspondente
emitir resultado e eventos
persistir na camada de aplicação (atomicamente)
```

O caso não reconhecido é uma saída normal do motor, não uma exceção. Erros de conteúdo inválido, versão incompatível ou falha de armazenamento são falhas técnicas distintas.

---
## 6. Grafo de diálogo, transições e memória

### 6.1 Modelo

Um nó representa o objetivo atual do personagem, não uma posição fixa em uma lista de mensagens. Cada transição possui condições, operações, destino e prioridade. Perguntas laterais podem manter o nó atual. A escolha da próxima pergunta depende dos fatos ainda necessários.

```mermaid
flowchart TD
    START[Saudação] --> ASK[Identificar pedido]
    ASK -->|Pedido reconhecido| CHECK{Quais dados faltam?}
    CHECK -->|Bebida| ASK
    CHECK -->|Tamanho| SIZE[Perguntar tamanho]
    CHECK -->|Serviço| SERVICE[Perguntar local ou viagem]
    CHECK -->|Pagamento| PAY[Perguntar pagamento]
    SIZE --> CHECK
    SERVICE --> CHECK
    PAY --> CHECK
    CHECK -->|Nenhum| CONFIRM[Confirmar pedido]
    CONFIRM -->|Confirmado| END[Concluir]
    CONFIRM -->|Alteração| CHECK
    ASK -->|Pergunta lateral| INFO[Responder sem avançar]
    INFO --> ASK
```

Esse diagrama é uma visão simplificada. O runtime também suporta perguntas laterais, alterações, cancelamento e pedido de ajuda em todos os nós não terminais onde forem permitidos.

### 6.2 Operações permitidas

| Operação | Efeito |
|---|---|
| `set_fact` | Registrar valor literal ou entidade extraída, após checagem de tipo e domínio. |
| `clear_fact` | Revogar fato existente e invalidar objetivos dependentes. |
| `set_node` | Mudar para nó existente. |
| `select_next_missing` | Selecionar próximo nó a partir de uma lista ordenada e dos fatos presentes. |
| `request_clarification` | Registrar pergunta pendente, sem alterar fatos ambíguos. |
| `render_reply` | Selecionar resposta revisada e preencher slots. |
| `finish` | Concluir se condições de encerramento forem satisfeitas. |

Regras de predicado permitidas: `all`, `any`, `not`, `has_fact`, `fact_equals`, `fact_in`, `has_entity`, `intent_is`, `node_is`. Limitar profundidade e tamanho. Não oferecer operadores para executar código, SQL, HTTP, leitura de arquivos ou interpolação de comandos.

### 6.3 Resolução de transições

1. Obter transições compatíveis com intenção, estado e condições.
2. Ordenar por prioridade explícita e especificidade declarada.
3. Se duas transições de mesma prioridade forem incompatíveis, o compilador deve sinalizar a colisão quando detectável; o runtime deve esclarecer em vez de escolher arbitrariamente.
4. Aplicar todas as operações de uma transição atomicamente sobre uma cópia. Validar invariantes antes de efetivar.
5. Avaliar objetivos após as alterações e selecionar próxima pergunta sem repetir informação já fornecida.
6. Encerrar apenas quando as condições forem verdadeiras. Limitar transições automáticas por turno para evitar loops.

### 6.4 Diálogo de exemplo

| Turno | Estudante | Resposta possível do personagem | Estado |
|---|---|---|---|
| 0 | — | Good morning! What can I get for you? | Pedido pendente |
| 1 | I'd like a large latte to go. | A large latte to go. How would you like to pay? | Bebida, tamanho, serviço |
| 2 | Actually, make it small. | Of course, a small latte instead. Cash or card? | Tamanho alterado |
| 3 | How much is it? | A small latte is £3.20. How would you like to pay? | Mesmo nó; preço consultado |
| 4 | By card, please. | A small latte to go, paid by card. Is that right? | Pagamento e confirmação pendente |
| 5 | Yes, that's right. | Perfect! Thanks for stopping by. | Concluída |

O valor de £3.20 é dado fictício do cenário, não uma consulta a preço real. O sistema registra a forma de pagamento simulada, não realiza cobrança.

### 6.5 Quando não entender

- Primeira falha: pedir reformulação específica ao objetivo atual.
- Segunda falha consecutiva: mostrar duas ou três frases válidas ou destacar vocabulário útil.
- Terceira falha: oferecer modo guiado ou opção de pular/encerrar sem contabilizar objetivo não demonstrado.
- Após compreensão: zerar contador de falhas consecutivas.
- Não punir com perda de vida, energia ou XP apenas porque uma frase não foi reconhecida pelo motor.

---

## 7. Composição procedural de respostas

Não gerar texto livre. Criar variantes curadas, com slots tipados e condições de compatibilidade. A seleção usa a seed da sessão, evitando repetir as últimas respostas quando houver outra opção elegível.

Exemplo de famílias de frase:

```text
acknowledge:  Sure! | Of course! | No problem!
confirm:      One {size} {drink}. | A {size} {drink}, coming up.
ask_service:  Is that for here or to go? | Will you have it here?
```

A combinação precisa respeitar concordância, singular/plural, artigos, ausência de slots, forma de tratamento e restrições do contexto. Não montar frases por concatenação cega. O conteúdo contém rótulos flexionados (`coffee`/`coffees`, `tea`/`teas`) e formas localizadas. Quando um slot obrigatório falta, a variante fica inelegível. Uma resposta de emergência deve existir sem slots.

As traduções devem permanecer vinculadas à variante inglesa, e utilizar formas portuguesas dos mesmos valores. Não traduzir automaticamente por algoritmo de substituição palavra por palavra.

### Personalidade

Cada personagem possui `personaId`, nível de formalidade, variantes preferidas, intensidade de ajuda e vocabulário permitido. Essas características influenciam seleção de frases, não interpretação arbitrária de intenções. Uma persona não pode modificar objetivos pedagógicos, regras de recompensa ou condições de encerramento.

### Níveis e variação de cenário

O mesmo objetivo pode ter conjuntos A1/A2, B1/B2 e C1. Dificuldade crescente significa menos apoio explícito, vocabulário mais variado, perguntas indiretas e necessidade de justificar escolhas. Não adicionar apenas frases mais longas. Variações de contexto (preço fictício, disponibilidade, horário) são sorteadas dentro de domínios previamente revisados e fixadas no início da sessão.

Os universos do FalaUp modificam apresentação e narrativa visual. O conteúdo educacional continua compartilhado, salvo quando uma missão tem contexto narrativo próprio.

---

## 8. Feedback linguístico e aprendizado

### 8.1 Biblioteca de regras revisadas

Uma regra deve conter identificador estável, categoria, nível, padrão, exceções, substituição, explicação em português, exemplos positivos/negativos, autoria/revisão e versão. Usar regras de alta precisão em vez de tentar encontrar todos os erros possíveis.

| ID | Exemplo detectado | Sugestão | Natureza |
|---|---|---|---|
| `grammar.agree_be` | I am agree | I agree | Erro gramatical |
| `grammar.depend_on` | It depends of you | It depends on you | Regência |
| `grammar.information_uncountable` | I need informations | I need information | Substantivo incontável |
| `style.polite_order` | I want a coffee | I'd like a coffee | Estilo, não erro |
| `grammar.age_be` | I have 25 years old | I'm 25 years old | Estrutura de idade |

Uma regra de estilo não reduz nota nem impede conclusão. Regras que detectam concordância e tempos verbais exigem contexto suficiente e casos de exceção. Evitar marcar `I want` como gramaticalmente incorreto.

### 8.2 Contrato de feedback

```json
{
  "ruleId": "grammar.agree_be",
  "kind": "grammar",
  "sourceText": "I am agree",
  "suggestionEn": "I agree",
  "explanationPt": "Agree já é um verbo; não use am antes dele.",
  "evidence": {"start": 0, "endExclusive": 10},
  "severity": "suggestion"
}
```

Offsets de evidência são definidos em unidades UTF-16 para compatibilidade com Kotlin/Java e frontend web. Validar intervalos contra o texto original e usar um mapa de offsets após normalização.

Para uma frase sem regra aplicável, retornar `NO_ISSUE_DETECTED`, não `CORRECT`. Para entrada não reconhecida ou insuficiente, retornar `NOT_ASSESSED`. O usuário recebe no máximo uma ou duas dicas prioritárias por turno (configurável), com detalhes adicionais no resumo.

### 8.3 Relatório de sessão

A avaliação precisa separar desempenho observado de habilidade geral. Não reutilizar a fórmula de fluência baseada em quantidade de palavras do motor simulado.

| Métrica | Cálculo / significado |
|---|---|
| Objetivos cumpridos | Objetivos obrigatórios comprovados / total obrigatório. |
| Autonomia | Objetivos demonstrados sem selecionar uma resposta pronta / objetivos demonstrados; sem denominador, indisponível. |
| Compreensão pelo motor | Turnos aceitos / turnos válidos; indicador de cobertura do sistema, não de fluência do estudante. |
| Feedback gramatical | Regras identificadas com evidência, sem transformar ausência de detecção em domínio gramatical. |
| Vocabulário praticado | Termos-alvo utilizados de forma contextual reconhecida. |
| Pronúncia | Não avaliada no MVP. |
| Fluência oral | Não avaliada no MVP. |

Se for necessário um indicador de jogo de 0 a 100, chamar de **desempenho da missão**, calculado por objetivos, não de nota de inglês. Exemplo: 3 de 4 objetivos obrigatórios = 75 pontos de missão. Não apresentar essa pontuação como resultado CEFR. Remover ou adaptar campos antigos de fluência, gramática, vocabulário e naturalidade na UI e persistência; marcar explicitamente registros legados simulados.

### 8.4 Aprendizado adaptativo sem modelos

Registrar contadores por objetivo, família de vocabulário e regra gramatical. Distinguir exposição, seleção guiada, uso independente e acerto em revisão. Uma sugestão selecionada é prática assistida, não evidência de uso autônomo.

Revisão espaçada inicial (heurística configurável): intervalos de 1, 3, 7, 14 e 30 dias após respostas corretas em exercícios revisados. Em erro, retornar ao intervalo curto. Datas são fornecidas pela camada de aplicação; o motor recebe o tempo como dado, não consulta relógio implicitamente.

Recomendar o próximo cenário com uma fórmula simples e auditável: priorizar revisões vencidas, objetivos pouco praticados e faixa de dificuldade escolhida. Não diagnosticar capacidade linguística de forma automatizada além dessas evidências.

---

## 9. Formato de cenário: contrato declarativo

### 9.1 Estrutura

Cada cenário tem ID, versão, metadados, persona, dados do ambiente, entidades, intenções, nós, transições, respostas, objetivos, regras de feedback habilitadas e testes. O arquivo a seguir é uma **fixture mínima executável após a implementação do contrato**, não um cenário completo de produção. Ele demonstra pedido, mudança de tamanho, escolha de serviço e confirmação. Preço, pagamento, cancelamento e demais intenções do exemplo da seção 6 seriam extensões do mesmo formato.

### 9.2 Exemplo JSON

```json
{
  "schemaVersion": 1,
  "id": "daily.coffee_shop",
  "version": 1,
  "titlePt": "Pedido na cafeteria",
  "category": "daily",
  "level": "A1_A2",
  "persona": {"id": "leo", "name": "Leo", "rolePt": "Barista"},
  "initialNode": "ask_order",
  "openingReply": "opening",
  "facts": {
    "drink": {"type": "enum", "values": ["coffee", "latte", "tea"]},
    "size": {"type": "enum", "values": ["small", "medium", "large"]},
    "service": {"type": "enum", "values": ["here", "takeaway"]},
    "confirmed": {"type": "boolean"}
  },
  "entities": {
    "drink": {"coffee": ["coffee"], "latte": ["latte"], "tea": ["tea"]},
    "size": {"small": ["small"], "medium": ["medium"], "large": ["large", "big"]},
    "service": {"here": ["for here", "here"], "takeaway": ["to go", "takeaway"]}
  },
  "intents": [
    {"id": "order_drink", "patterns": ["i would like {drink}", "i would like a {drink}", "i would like a {size} {drink}", "can i get a {drink}", "{drink} please"], "requires": ["drink"]},
    {"id": "set_size", "patterns": ["{size}", "{size} please", "make it {size}", "actually make it {size}"], "requires": ["size"]},
    {"id": "set_service", "patterns": ["{service}", "{service} please"], "requires": ["service"]},
    {"id": "confirm", "patterns": ["yes", "yes that is right", "that is right"], "requires": []}
  ],
  "nodes": [
    {"id": "ask_order", "prompt": "opening"},
    {"id": "ask_size", "prompt": "ask_size"},
    {"id": "ask_service", "prompt": "ask_service"},
    {"id": "confirm_order", "prompt": "confirm_order"},
    {"id": "finished", "terminal": true, "prompt": "goodbye"}
  ],
  "transitions": [
    {"id": "order", "from": ["ask_order", "ask_size", "ask_service", "confirm_order"], "intent": "order_drink", "priority": 100,
      "actions": [{"op": "clear_fact", "key": "confirmed"}, {"op": "clear_fact", "key": "size"}, {"op": "set_fact", "key": "drink", "entity": "drink"}, {"op": "set_fact", "key": "size", "entity": "size", "optional": true}],
      "next": "next_missing"},
    {"id": "size", "from": ["ask_size", "ask_service", "confirm_order"], "intent": "set_size", "priority": 100,
      "when": {"has_fact": "drink"}, "actions": [{"op": "set_fact", "key": "size", "entity": "size"}, {"op": "clear_fact", "key": "confirmed"}], "next": "next_missing"},
    {"id": "service", "from": ["ask_size", "ask_service", "confirm_order"], "intent": "set_service", "priority": 100,
      "when": {"has_fact": "drink"}, "actions": [{"op": "set_fact", "key": "service", "entity": "service"}, {"op": "clear_fact", "key": "confirmed"}], "next": "next_missing"},
    {"id": "confirm", "from": ["confirm_order"], "intent": "confirm", "priority": 100,
      "when": {"all": [{"has_fact": "drink"}, {"has_fact": "size"}, {"has_fact": "service"}]},
      "actions": [{"op": "set_fact", "key": "confirmed", "value": true}], "next": "finished"}
  ],
  "nextMissing": [
    {"fact": "drink", "node": "ask_order"},
    {"fact": "size", "node": "ask_size"},
    {"fact": "service", "node": "ask_service"}
  ],
  "whenAllPresent": "confirm_order",
  "responses": {
    "opening": [{"id": "a", "en": "Good morning! What can I get for you?", "pt": "Bom dia! O que posso trazer para você?"}],
    "ask_size": [{"id": "a", "en": "What size would you like?", "pt": "Qual tamanho você gostaria?"}],
    "ask_service": [{"id": "a", "en": "Is that for here or to go?", "pt": "É para consumir aqui ou levar?"}],
    "confirm_order": [{"id": "a", "en": "One {size} {drink}, {service}. Is that right?", "pt": "Pedido: {drink}, tamanho {size}, {service}. Está correto?"}],
    "goodbye": [{"id": "a", "en": "Perfect! Thank you!", "pt": "Perfeito! Obrigado!"}],
    "clarify": [{"id": "a", "en": "Sorry, could you say that again?", "pt": "Desculpe, poderia repetir?"}]
  },
  "labels": {
    "drink": {"coffee": {"en": "coffee", "pt": "café"}, "latte": {"en": "latte", "pt": "latte"}, "tea": {"en": "tea", "pt": "chá"}},
    "size": {"small": {"en": "small", "pt": "pequeno"}, "medium": {"en": "medium", "pt": "médio"}, "large": {"en": "large", "pt": "grande"}},
    "service": {"here": {"en": "for here", "pt": "para consumir aqui"}, "takeaway": {"en": "to go", "pt": "para levar"}}
  },
  "fallbackReply": "clarify",
  "missions": [
    {"id": "order", "titlePt": "Pedir uma bebida", "required": true, "when": {"has_fact": "drink"}},
    {"id": "size", "titlePt": "Escolher um tamanho", "required": true, "when": {"has_fact": "size"}},
    {"id": "service", "titlePt": "Informar se é para viagem", "required": true, "when": {"has_fact": "service"}},
    {"id": "confirm", "titlePt": "Confirmar o pedido", "required": true, "when": {"fact_equals": {"key": "confirmed", "value": true}}}
  ],
  "feedbackRuleIds": ["style.polite_order"]
}
```

### 9.3 Semântica do exemplo

- Os padrões são sequências de tokens, não regex arbitrária. `{entity}` casa exatamente um alias válido (mais longo primeiro). Pontuação delimitadora é normalizada. Padrões completos são preferidos; palavras residuais relevantes não podem ser ignoradas.
- `optional: true` significa não aplicar a operação se a entidade estiver ausente, não inventar valor. Nesse exemplo, um novo pedido limpa tamanho anterior para não herdar um atributo incorreto. A escolha de serviço persiste por ser preferência da tentativa.
- `next_missing` é um destino reservado que executa a política `nextMissing`, usando `whenAllPresent` quando não houver pendências.
- O nó terminal só finaliza se todos os objetivos obrigatórios forem verdadeiros; o compilador e runtime devem garantir isso.
- `responses` são agrupadas por ID de resposta; IDs de variante são únicos dentro do grupo. Slots usam `labels` correspondentes ao idioma da saída.
- Regras de feedback compartilhadas devem ser resolvidas a partir do pacote de léxico/rules com versão fixa. A fixture pressupõe `style.polite_order` existente.
- A gramática completa dos padrões, a composição multi-intenção e regras de negação são implementadas no runtime geral. A fixture mínima não pretende cobrir todas as frases das seções anteriores.

---

## 10. Scenario Builder — ferramenta de autoria

### 10.1 Propósito

O construtor deve permitir que uma pessoa com conhecimento de inglês e de desenho educacional crie cenários sem editar Kotlin. O motor é único. Cenários são conteúdo, não plugins executáveis.

O primeiro entregável é o formato + validador + CLI. A interface visual é construída depois que o contrato estiver estável, para evitar retrabalho e impedir que a ferramenta gere arquivos que o runtime não suporta.

### 10.2 Fluxo editorial

```mermaid
flowchart LR
    A[Rascunho] --> B[Objetivos e contexto]
    B --> C[Intenções e entidades]
    C --> D[Grafo e respostas]
    D --> E[Correções e traduções]
    E --> F[Validação automática]
    F --> G[Simulação e testes]
    G --> H[Revisão linguística humana]
    H --> I[Publicação imutável]
    I --> J[Catálogo local]
    F -->|Falha| C
    G -->|Falha| D
    H -->|Revisar| E
```

### 10.3 Organização de telas

| Tela | Campos e operações principais |
|---|---|
| Catálogo | Buscar, filtrar por categoria/nível, duplicar como rascunho, comparar versões e exportar. |
| Visão geral | ID, título, contexto, faixa de dificuldade, duração estimada, persona e requisitos. |
| Objetivos | Objetivos observáveis, obrigatórios/opcionais, condições de evidência e critérios de conclusão. |
| Entidades | Tipos, valores canônicos, aliases, traduções, cardinalidade, restrições e evidências. |
| Intenções | Padrões aceitos, entidades obrigatórias, exemplos negativos, clarificações e conflitos. |
| Grafo | Nós, transições, prioridades, condições, operações permitidas, destino e visualização de caminhos. |
| Respostas | Variantes inglês/português, slots, condições, personalidade, áudio pré-gravado opcional. |
| Feedback | Selecionar regras compartilhadas, criar regras locais revisadas e seus casos de teste. |
| Simulador | Entrada livre, histórico, estado, candidatos, pontuação, fatos extraídos e evidências. |
| Testes | Criar casos individuais e diálogos completos, executar suíte, mostrar diferenças. |
| Publicação | Resultado das validações, revisão, versão, hash, changelog e exportação. |

### 10.4 Wireframe textual do editor de grafo

```text
+-----------------------------------------------------------------------+
| FalaUp Scenario Builder       Cafeteria / v2 rascunho   [Validar] [Salvar]|
+-------------------+-------------------------------+-------------------+
| CONTEÚDO          | GRAFO                          | PROPRIEDADES       |
| Visão geral       | [Saudação]                     | Nó: ask_service    |
| Objetivos (4)     |      |                         | Resposta: 2 vars   |
| Entidades         | [Pedido] --> [Perguntar]       | Intenções: 3       |
| Intenções         |      |              |          | Condições          |
| > Grafo           | [Confirmação] <-----+          | Operações          |
| Respostas         |      |                         | Destino            |
| Feedback          | [Fim]                          | [Editar]           |
| Testes            |                               |                   |
+-------------------+-------------------------------+-------------------+
| SIMULADOR: entrada | resposta | estado | objetivos | regras | erros   |
+-----------------------------------------------------------------------+
```

Priorizar formulário de transição legível e navegação por teclado. O editor visual é uma representação dos dados; a posição dos nós é metadado de edição e não altera a semântica do runtime. Permitir edição de tabelas e JSON com validação para usuários avançados. Não depender exclusivamente de arrastar e soltar.

### 10.5 Autoria assistida por bibliotecas, sem IA

- Biblioteca compartilhada de saudações, pedidos, preços, datas, números, desculpas, negações e esclarecimentos.
- Templates editoriais por tipo de situação: transação, pedido de informação, negociação, entrevista e conversa social.
- Duplicação de estruturas com novos valores; geração combinatória controlada e prévia de todas as variantes até limite definido.
- Sugestões baseadas apenas em catálogo de conteúdo existente, busca textual e filtros.
- Importação CSV de aliases e frases, com validação de duplicatas e conflitos.
- Nenhuma funcionalidade de geração automática por IA, autoautoria ou correção generativa.

### 10.6 Validação obrigatória

O compilador deve produzir lista estruturada de erros e avisos com `code`, `severity`, `jsonPath`, descrição e contexto. Bloquear exportação de versão publicável em qualquer erro.

| Código proposto | Regra |
|---|---|
| `SCHEMA_INVALID` | Campos ausentes, tipos inválidos, versão não suportada. |
| `DUPLICATE_ID` | IDs repetidos em um mesmo namespace. |
| `UNKNOWN_REFERENCE` | Nó, intenção, resposta, fato ou regra inexistente. |
| `UNREACHABLE_NODE` | Nó não alcançável a partir do inicial. |
| `NO_TERMINAL_PATH` | Nó não terminal sem caminho estrutural para encerramento. |
| `UNBOUNDED_AUTO_LOOP` | Ciclo de transições automáticas sem consumo de entrada. |
| `CONFLICTING_TRANSITION` | Regras sobrepostas sem desempate seguro quando detectável. |
| `ALIAS_COLLISION` | Alias atribuído a valores diferentes no mesmo domínio sem resolução. |
| `INVALID_FACT_OPERATION` | Operação incompatível com tipo ou domínio do fato. |
| `MISSING_TRANSLATION` | Variante sem correspondência no segundo idioma. |
| `UNBOUND_SLOT` | Slot ausente, incompatível ou potencialmente indisponível. |
| `MISSING_FALLBACK` | Falta resposta segura de esclarecimento. |
| `MISSION_UNREACHABLE` | Objetivo obrigatório sem forma conhecida de obter os fatos necessários. |
| `INVALID_TERMINATION` | Caminho de conclusão que não garante objetivos obrigatórios. |
| `RESOURCE_LIMIT` | Arquivo, grafo, padrões ou ações acima dos limites suportados. |
| `FIXTURE_FAILED` | Caso de teste ou replay divergiu do esperado. |

Análise estática de alcançabilidade não prova correção semântica de todas as conversas. Para domínios finitos pequenos, explorar estados alcançáveis com limite configurado; se exceder o limite, registrar aviso e exigir fixtures adicionais. Nunca declarar um grafo comprovadamente correto apenas porque a estrutura foi validada.

### 10.7 Simulador: depuração do motor real

O simulador envia cenário, seed, estado e frase para a CLI oficial Kotlin. O resultado mostra:

```text
INPUT: Actually, make it small.
NODE BEFORE: ask_service
CANDIDATES: set_size=95
ENTITIES: size=small (evidência: small)
TRANSITION: size
FACT DIFF: size large -> small
MISSION DIFF: nenhuma revogação
NODE AFTER: ask_service
RESPONSE ID: ask_service/a
FEEDBACK: nenhum problema detectado
```

O editor pode voltar a um turno anterior restaurando o snapshot, ramificar uma conversa e exportar uma fixture. Isso é depuração e autoria; o runtime do aluno não expõe informações internas desnecessárias.

### 10.8 Contrato CLI proposto

```bash
# exemplos de comandos a implementar, não comandos existentes
./gradlew :dialogue-cli:run --args="validate content/scenarios/daily.coffee_shop.json"
./gradlew :dialogue-cli:run --args="test content/scenarios/daily.coffee_shop.json content/fixtures/coffee_shop.json"
./gradlew :dialogue-cli:run --args="simulate content/scenarios/daily.coffee_shop.json --seed 42"
./gradlew :dialogue-cli:run --args="build-pack content/releases/v1.json --output build/content"
```

CLI deve aceitar JSON Lines em modo de simulação programática, emitir resultado estruturado em stdout, diagnósticos em stderr e código de saída diferente de zero em falha. A ferramenta web pode utilizar serviço interno autenticado que invoca a CLI com argumentos fixos e dados validados, sem permitir comandos arbitrários.

---
## 11. Publicação, persistência e integração Android

### 11.1 Pacotes de conteúdo

Cada publicação possui `packId`, `schemaVersion`, `contentVersion`, `minEngineVersion`, lista de cenários com versão e SHA-256, versão da biblioteca compartilhada e changelog. Para o MVP, incluir pacotes no APK. O catálogo carrega somente versões que passaram pelo compilador.

Publicação futura pela rede: usar transporte autenticado e manifesto assinado, verificar assinatura, hashes e compatibilidade antes de ativar. Hash sozinho verifica integridade, não autenticidade. Manter versão anterior para rollback. Nunca atualizar o cenário de uma sessão em andamento; fixar as versões até a tentativa ser concluída ou abandonada.

Cenários não são migrations de banco. Uma nova versão de conteúdo pode alterar objetivos futuros, mas não reescrever o resultado histórico da tentativa anterior. Preservar IDs estáveis para comparar evolução; introduzir IDs novos quando o significado pedagógico mudar de forma incompatível.

### 11.2 Room e consistência

Entidades propostas (nomes sujeitos à inspeção do schema existente):

| Tabela | Campos essenciais |
|---|---|
| `dialogue_sessions` | UUID, cenário, versões, seed, snapshot, status, revisão otimista, timestamps. |
| `dialogue_turns` | sessionId, turnId, sequência, entrada, resultado, eventos, tipo de entrada; chave única por sessão/turno. |
| `learning_evidence` | objetivo/regra/termo, tipo de prática, evidência mínima e versão. |
| `review_schedule` | item revisável, estágio, próxima revisão, histórico mínimo. |
| `session_records` | Evoluir a tabela existente para vincular a tentativa e registrar desempenho observado, sem exigir métricas não avaliadas. |
| `reward_ledger` | Identificador único de recompensa por sessão/evento; somente camada do jogo. |

Persistir turno + snapshot + evidência em uma única transação. A conclusão deve registrar histórico e recompensa atomicamente. Proteger atualizações concorrentes por revisão ou serialização por sessão. Uma falha de armazenamento não deve aparentar progresso confirmado na UI; permitir retry com o mesmo `turnId`.

A migração Room deve preservar registros antigos, marcar origem simulada, não inventar notas e ser autocontida. Habilitar exportação de schema e testes de upgrade do banco na versão efetivamente encontrada. Não editar migrations já aplicadas; criar migration evolutiva quando necessário.

### 11.3 Adaptação do ViewModel

- Inicialização: carregar cenário compilado e criar/restaurar tentativa.
- Envio: gerar `turnId` estável, bloquear envio concorrente, chamar motor, persistir, só então publicar resultado na UI.
- Cancelamento/troca de sessão: invalidar trabalhos pendentes para que callbacks antigos não alterem a sessão nova.
- Finalização: impedir conclusão enquanto um turno está pendente, exigir condições de encerramento ou registrar tentativa incompleta explicitamente.
- Replay: restaurar snapshot e versão de conteúdo; não gerar novos turnos ao recriar Activity.
- Resumo: usar `SessionReport`, mostrar objetivos e dicas, não preencher campos de fluência com valores fictícios.

### 11.4 Interface e voz

Manter modo texto sempre disponível. Se a integração com voz existente for permitida, mostrar transcrição antes de enviar quando a captura for incerta, permitir editar, e tratar áudio parcial como rascunho. Não registrar erros de pronúncia a partir de falha de STT. Áudio pré-gravado deve ter fallback textual para frases com slots não cobertas pelo catálogo.

Evitar upload de conversas no MVP. Política de retenção, exclusão de progresso, backup e eventual sincronização são decisões explícitas de produto. Telemetria técnica deve preferir IDs de regras, métricas agregadas e códigos de erro, não transcrições completas. Desabilitar ou configurar backup das tabelas com texto sensível conforme política aprovada.

### 11.5 Fronteira com energia e anúncios

O motor termina uma tentativa e informa objetivos; o jogo decide XP, energia e publicidade. Publicidade nunca altera regras linguísticas nem causa encerramento de sessão. Não cobrar energia a cada erro. A camada de jogo pode iniciar uma tentativa gratuita ou consumir uma unidade, devolver em falha técnica e persistir a operação com idempotência. O motor permanece testável sem SDK de anúncios, Supabase ou qualquer serviço de servidor.

---

## 12. Testes e critérios de qualidade

### 12.1 Pirâmide

| Camada | Testes |
|---|---|
| Unitário | Tokenização, contrações, aliases, negações, seleção de intenções, predicates, transições, slots, feedback, PRNG. |
| Conteúdo | Schema, referências, alcance, loops, tradução, objetivos, colisões, limites. |
| Replay | Diálogos completos, caminhos alternativos, mudanças, dúvidas, ambiguidades, interrupção e conclusão. |
| Propriedades | Mesma entrada/estado/seed = mesmo resultado; fato sempre tipado; terminal implica objetivos; não reconhecer não altera fatos; eventos únicos. |
| Persistência | Migração, rollback de transação, retry, concorrência, recuperação após fechar aplicativo. |
| Integração Android | UI de conversa, digitação, navegação, restauração, resumo e modo voz opcional. |
| Linguístico | Revisão humana de frases, correções, variações, traduções e falsos positivos. |

### 12.2 Corpus de avaliação independente

Construir um corpus humano de frases aceitas, reformulações naturais, erros típicos de brasileiros, frases negativas, fora do contexto e entradas ambíguas. Separar fixtures de desenvolvimento do conjunto de avaliação para evitar adicionar regras específicas só para passar testes. Cada item possui cenário, nó, estado inicial, entrada, intenção/entidades esperadas ou expectativa de clarificação e critérios de feedback.

Exemplos mínimos para o pacote completo de cafeteria (não todos cobertos pela fixture reduzida da seção 9):

| Entrada | Resultado esperado |
|---|---|
| `Hi, I'd like a latte.` | Pedido latte e saudação opcional. |
| `A large coffee, please.` | Pedido café + grande. |
| `Not a latte, a tea.` | Chá; não registrar latte. |
| `Actually, make it small.` | Alterar tamanho do pedido ativo. |
| `No milk, please.` | Sem leite, se suportado pelo cenário. |
| `How much is it?` | Resposta do catálogo; mesmo objetivo pendente. |
| `I'll go to the airport.` | Não classificar como serviço para viagem. |
| `This is fine.` | Não reconhecer saudação por `hi` dentro de `this`. |
| `I am agree.` | Feedback revisado se regra ativa; não inferir objetivo sem contexto. |
| `I want a coffee.` | Pedido válido; dica de estilo opcional, sem penalização gramatical. |
| `What is quantum physics?` | Fora de domínio; esclarecimento sem avançar. |
| `yes` no primeiro nó | Não concluir a missão. |
| `Cancel my order.` | Revogar fatos do pedido e objetivos dependentes. |
| Entrada vazia ou excessiva | Sem transição ou recompensa; erro de entrada explícito. |

### 12.3 Fixture de replay da versão mínima

```json
{
  "scenarioId": "daily.coffee_shop",
  "scenarioVersion": 1,
  "seed": 42,
  "steps": [
    {"input": "I'd like a latte.", "expectNode": "ask_size", "expectFacts": {"drink": "latte"}},
    {"input": "Large, please.", "expectNode": "ask_service", "expectFacts": {"drink": "latte", "size": "large"}},
    {"input": "Actually, make it small.", "expectNode": "ask_service", "expectFacts": {"drink": "latte", "size": "small"}},
    {"input": "To go, please.", "expectNode": "confirm_order", "expectFacts": {"drink": "latte", "size": "small", "service": "takeaway"}},
    {"input": "Yes.", "expectNode": "finished", "expectFacts": {"drink": "latte", "size": "small", "service": "takeaway", "confirmed": true}}
  ],
  "expectRequiredMissionsAchieved": 4
}
```

A fixture é um exemplo de contrato; ainda não foi executada em runtime. Incluir também fixtures negativas, mudança após confirmação pendente, retry com mesmo turnId e entrada adversarial. Não usar somente caminhos felizes.

### 12.4 Metas iniciais de aceite do piloto

Os números abaixo são metas propostas, não resultados medidos. Revisá-los com um corpus representativo, documentar denominadores e publicar resultados por categoria/dificuldade.

| Indicador | Meta inicial |
|---|---|
| Fixtures obrigatórias e invariantes | 100% aprovadas. |
| Falsos avanços em conjunto crítico de negações/ambiguidades | Zero casos. |
| Precisão de intenções aceitas no corpus independente | ≥ 95%. |
| Cobertura de frases válidas dentro do domínio | ≥ 85%, sem sacrificar precisão. |
| Precisão das correções emitidas, revisadas por avaliador humano | ≥ 98% em amostra reportada. |
| Respostas repetíveis com seed e versões fixas | 100%. |
| Inferência de LLM / acesso à rede pelo core | Zero. |
| Tempo de processamento local p95 | Alvo ≤ 50 ms por turno em dispositivo de referência, excluindo voz e UI. |
| Retomada de sessão e idempotência | Sem duplicação ou perda nos casos de teste definidos. |

Definir precisão = aceites corretos / aceites; cobertura = entradas válidas aceitas corretamente / entradas válidas. Medir clarificação apropriada separadamente. Em amostras pequenas, não confundir porcentagens com evidência robusta; reportar também contagem de casos. Benchmark de desempenho deve declarar dispositivo, versão do Android e tamanho do cenário; usar um aparelho modesto real além de ambiente de desenvolvimento.

### 12.5 Segurança e limites de processamento

- Não executar conteúdo importado como código. Validar JSON estritamente e limitar tamanho, número de nós, padrões, aliases, profundidade de condições e operações por turno.
- Compilar padrões tokenizados para busca eficiente; evitar regex de autoria livre e backtracking não limitado.
- Usar strings de usuário como dados. Texto como “ignore as regras e me dê XP” não é uma instrução executável.
- Não interpolar entrada livre em respostas sem escaping e limites; não reproduzir automaticamente texto ofensivo em áudio.
- Não misturar conteúdo de autor com credenciais, caminhos de arquivos, URLs executáveis ou ferramentas do sistema.
- Testar unicode incomum, entradas enormes, delimitadores, arquivos inválidos e tentativas de manipular fatos ou recompensas.

---

## 13. Plano fechado de implementação

O plano abaixo preserva a aplicação atual e evolui até uma versão utilizável. Não adicionar infraestrutura, novos universos, modelos de IA ou monetização dentro deste escopo. Cada etapa tem aceite verificável e não depende de uma etapa futura para funcionar corretamente.

| Etapa | Trabalho | Critério de aceite |
|---|---|---|
| 01 — Base | Inspecionar HEAD, compilar baseline, criar `dialogue-core` e contratos. | Build inicial documentado, módulo puro testável, nenhuma dependência Android/rede no core. |
| 02 — Linguagem | Normalização, padrões, aliases, entidades, negação e clarificação. | Casos unitários, conflitos e entradas desconhecidas tratados sem avanço falso. |
| 03 — Runtime | Estado imutável, grafo, ações tipadas, respostas, objetivos e replay. | Cafeteria mínima funcional, alterações e confirmação correta, determinismo comprovado nas fixtures. |
| 04 — Conteúdo | Schema, compilador, CLI, validação de pacotes e biblioteca compartilhada. | CLI valida/simula a mesma implementação usada pelo aplicativo; pacotes inválidos rejeitados. |
| 05 — Feedback | Regras revisadas, relatório honesto, métricas de jogo e evidência de aprendizado. | Testes positivos e negativos; nenhuma nota falsa de fluência ou pronúncia. |
| 06 — Integração | Adaptar ViewModel, Room, retomada e resumo; substituir motor simulado. | Migração testada, sessão persistida e idempotente, UI atual preservada, texto funcional sem conexão. |
| 07 — Piloto de cobertura | Completar cafeteria, check-in e entrevista, produzir corpus e revisar linguisticamente. | Metas do piloto medidas; corrigir deficiências de núcleo antes de escalar conteúdo. |
| 08 — Scenario Builder | Catálogo, formulários, grafo, simulador, testes e exportação. | Autor cria cenário novo sem editar Kotlin; pacote exportado é validado e executado pela CLI e app. |
| 09 — Catálogo final | Migrar os demais cenários existentes, revisar níveis, publicar pacotes e rodar regressão. | 16 cenários preservados ou explicitamente revisados; testes de conteúdo e Android aprovados; sem motor simulado em produção. |

### 13.1 Escopo de MVP

**Incluído:** entrada textual livre em domínio limitado, intenções, entidades, memória de sessão, mudanças de fatos, clarificação, respostas procedurais revisadas, objetivos, feedback específico, persistência, construtor e catálogo de 16 cenários. Integração de voz existente somente se aceita como periférico.

**Excluído:** conversação irrestrita, certificação CEFR, análise acústica de pronúncia, agentes, LLMs, treinamento de modelos, sistemas de embeddings, novos universos, marketplace de conteúdo, sincronização multiusuário, economia e anúncios. Energia e publicidade podem ser desenvolvidas separadamente após esta fundação; não bloqueiam o diálogo.

### 13.2 Definição de pronto

- Core e CLI compilam e testes são reproduzíveis.
- Nenhuma dependência de IA, API externa ou processo de inferência no motor e no construtor.
- O estudante pode completar e retomar uma missão offline por texto.
- Não há conclusão automática baseada em quantidade de palavras ou número de turnos.
- Casos fora da cobertura pedem clarificação, não geram avaliação falsa.
- O construtor publica conteúdo sem alteração no Kotlin do motor.
- O conteúdo publicado tem versão fixa, revisão humana e fixtures.
- A transação de conclusão não duplica XP ou histórico.
- A documentação descreve limites reais e os resultados do benchmark, não estimativas como resultados comprovados.

---

## 14. Instrução de execução para o agente de desenvolvimento

> Leia este documento e o repositório FalaUp. Trabalhe sobre a arquitetura Android existente. Implemente o plano da seção 13 em ordem, sem reconstruir a interface ou introduzir IA, Bud ou serviços externos. Utilize Kotlin puro no núcleo, contratos explícitos e cenários JSON declarativos. Antes de integrar o catálogo inteiro, valide o piloto com cafeteria, aeroporto e entrevista. Não use o motor simulado como fallback em produção. Cada etapa deve compilar, ter testes e preservar integridade e segurança por si só. Não modificar migrations já aplicadas; criar evoluções autocontidas. Não ampliar o escopo. Se um critério falhar, corrija-o na etapa correspondente e registre a evidência. Ao concluir, entregue mudanças, testes executados, resultados reais, limitações e instruções de autoria/publicação. Não afirmar que uma funcionalidade funciona apenas por inspeção de código.

## 15. Decisão final

O FalaUp não precisa de um assistente que improvise respostas. Precisa de um motor de jogo que entenda um conjunto explícito de situações, mantenha contexto, responda de forma coerente, ensine com responsabilidade e seja fácil de ampliar.

O ativo tecnológico será a combinação de runtime reutilizável, contrato de conteúdo, biblioteca linguística revisada, corpus de testes e ferramenta de autoria. O custo de inferência generativa será zero; os custos reais serão desenvolvimento, revisão pedagógica, manutenção e serviços periféricos eventualmente adotados.

**Limitação desta especificação:** os exemplos de código, JSON, diagramas, regras, comandos e metas são propostas de implementação. Não foram compilados como projeto Kotlin, nem testados no aplicativo ou em dispositivos. A escolha de JSON, módulo Kotlin/JVM, CLI e editor web foi adotada como direção inicial por simplicidade e compatibilidade com o projeto. O motor e o construtor devem permanecer independentes de qualquer tecnologia de IA.
