# ENERGY_PLAN.md — FalaUp Energy System V1

## 1. Resumo da Análise Inicial

O FalaUp opera 100% offline com Kotlin, Jetpack Compose, Room (atualmente versão 3, com `MIGRATION_1_2` e `MIGRATION_2_3`), módulo puro `:dialogue-core` e CLI `:dialogue-cli`, 16 cenários determinísticos e 3 universos visuais (**Heróis / HQ**, **RPG de Mesa**, **Sci-Fi / Série Original**).

### Fontes de verdade e pontos de entrada mapeados
- **Níveis e XP (`GamificationRules.kt`)**: `levelXpFloors = [0, 100, 250, 450, 700, 1000, 1400, 1900]` (níveis 1 a 8). Os limites serão mantidos exclusivamente em `GamificationRules.kt`, derivando `maxEnergy = 5 + (level - 1)`.
- **Pontos de entrada de missão**:
  - `HomeScreen` (Card de Desafio Diário, botão "Continuar" Sci-Fi, nós das 3 trilhas) -> abre `BriefingScreen`.
  - `ScenariosScreen` (16 cenários) -> abre `BriefingScreen`.
  - `SessionSummaryScreen` ("Repetir") -> abre `BriefingScreen`.
  - `BriefingScreen`: abrir o briefing **nunca** consome energia. Há dois botões:
    - **Retomar conversa** (`onResumeConversation`): gratuito (`0` energia). Corrigido para **nunca** fazer fallback silencioso para `startNewSession` sem passar pelo fluxo de energia.
    - **Começar conversa / Nova** (`onStartConversation`): cria uma nova sessão e debita energia de forma atômica **somente** após confirmação da criação da sessão (`1` energia padrão, ou `0` na 1ª tentativa diária do Desafio do Dia).
- **Fluxos que concedem XP**:
  - `DialogueSessionRepository.completeSessionIdempotently`: conclusão de sessão (total ou parcial) com `reward_ledger`.
  - `ProgressRepository.setPhraseMastered`: domínio de frase salva no `NotebookScreen` / `PhraseDrillDialog` (`+5 XP`).
  - Ambos os fluxos passarão a calcular nível antes/depois, restaurar energia ao máximo do novo nível em Level Up (incluindo saltos múltiplos) e gravar `energy_ledger` dentro da **mesma transação SQLite**.
- **Fluxos gratuitos (custo 0)**: retomada de sessão ativa, revisão de vocabulário, prática de frases salvas, reprodução de áudio, erros durante o diálogo e 1ª tentativa diária do Desafio do Dia.

---

## 2. Arquitetura do Módulo `:game-economy-core`

Módulo JVM Kotlin puro, sem dependências de Android, Room, rede, IA, AdMob ou relógio global do sistema (`System.currentTimeMillis()`). Todo tempo é fornecido via interface `EconomyClock`.

```text
game-economy-core/
└── src/
    ├── main/kotlin/com/falaup/economy/
    │   ├── contract/   (TimeSnapshot, EconomyClock, MissionTier, EnergyError, EnergyResult)
    │   ├── policies/   (EnergyPolicy v1, PolicyJsonCodec, LevelCapacityRule)
    │   ├── energy/     (EnergyWallet, EnergyTransaction, EnergyTransactionType, EnergyEngine)
    │   ├── recharge/   (RechargeEngine, RechargeProjection)
    │   └── rewards/    (RewardPolicy, RewardQuotaState, RewardedAdOutcome)
    └── test/kotlin/com/falaup/economy/...
```

### Política centralizada (v1)
- `policyVersion = 1`
- `initialCapacity = 5`, `capacityPerLevel = 1` (Nível 1 = 5 ... Nível 8 = 12)
- `rechargeIntervalSeconds = 1800` (30 minutos)
- `restoreOnLevelUp = true`
- `rewardedAdEnergy = 3`, `maxRewardedAdsPerDay = 5`
- `allowOverflow = false`
- Custos: `STANDARD = 1`, `ADVANCED = 2`, `CHAPTER_BOSS = 3`, `RESUME = 0`, `VOCABULARY_REVIEW = 0`, `AUDIO_REPLAY = 0`, `DAILY_FIRST_ATTEMPT = 0`

### Proteção contra inconsistências de relógio local
- O `EnergyWallet` persiste `lastClockWallMs` e `lastClockMonoMs` (em sessão) além de `lastRechargeAtMs` / `nextRechargeAtMs`.
- Se o relógio de parede retroceder (`nowWallMs < lastClockWallMs`), nenhum crédito é gerado nem tempo é corrompido: o ciclo é preservado de forma conservadora até o relógio voltar ao normal ou o intervalo positivo ser atingido.
- Limitação conhecida (documentada): sem servidor/rede, alterações manuais avançadas de relógio com o app fechado não podem ser auditadas contra um tempo externo confiável.

---

## 3. Persistência Room e `MIGRATION_3_4`

Versão do banco: `3` -> `4`. As migrations existentes `MIGRATION_1_2` e `MIGRATION_2_3` permanecem intactas.

### Novas tabelas
1. **`energy_wallet`** (`id = 1` PK): `balance`, `maxCapacity`, `level`, `nextRechargeAtMs` (nullable), `lastRechargeAtMs` (nullable), `lastClockWallMs`, `policyVersion`, `revision`, `updatedAtMs`.
2. **`energy_ledger`** (`id` PK auto): `idempotencyKey` (`UNIQUE`), `txType`, `delta`, `balanceBefore`, `balanceAfter`, `capacityAtTx`, `sessionId`, `rewardId`, `reason`, `policyVersion`, `createdAtMs`.
3. **`energy_session_usage`** (`sessionId` PK): `scenarioId`, `tier`, `energyCharged`, `isFreeDailyAttempt`, `refunded`, `createdAtMs`, `refundedAtMs`.
4. **`energy_daily_claims`** (`claimKey` PK, ex.: `daily_free:2026-12-09` e `ad_quota:2026-12-09`): `claimDate`, `claimType`, `count`, `updatedAtMs`.

### Estratégia autocontida da `MIGRATION_3_4`
- Cria as 4 tabelas e índices únicos sem depender de nenhuma migration futura.
- Lê `user_profile` existente (`id = 1`) e calcula o nível real usando os limites oficiais de XP (`0, 100, 250, 450, 700, 1000, 1400, 1900`), inicializando `energy_wallet` com saldo cheio (`5 + level - 1`) e registrando `INITIAL_GRANT` em `energy_ledger` (sem perder XP, histórico, frases salvas, universo ou preferências).

---

## 4. Integração Transacional & Anúncios Recompensados

- **Início de missão (`DialogueSessionRepository.startNewSessionWithEnergy`)**:
  - Compila o cenário (`AssetScenarioPackLoader`) e inicializa estado em memória **antes** da transação; falhas nessa fase não debitam energia.
  - Dentro de `db.withTransaction`: aplica recarga natural devida até `nowMs`, verifica elegibilidade à 1ª tentativa gratuita do Desafio do Dia (`energy_daily_claims`), verifica saldo, cria a linha em `dialogue_sessions`, grava `energy_session_usage`, atualiza `energy_wallet`, registra em `energy_ledger` (chave `session_start:<sessionId>`) e marca o claim diário se gratuito.
- **Estorno técnico (`refundSessionOnTechnicalFailure`)**: operação controlada e idempotente (`refund:<sessionId>`), no máximo 1 estorno por sessão, apenas para falhas técnicas irrecuperáveis — jamais para abandono voluntário ou erros de inglês.
- **Level Up transacional**: em `completeSessionIdempotently` e na conquista de XP de vocabulário (`setPhraseMastered`), atualiza XP, calcula nível final, restaura energia ao máximo (`LEVEL_UP_RECHARGE`, chave `level_up:<txKey>:<finalLevel>`) e grava `reward_ledger` atomicamente.
- **Abstração de anúncios (`RewardedAdProvider`)**:
  - Estados: `Idle`, `Loading`, `Ready`, `Showing`, `Completed(rewardId)`, `Cancelled`, `Unavailable`, `Failed(reason)`.
  - `FakeRewardedAdProvider` ativo **apenas** em `BuildConfig.DEBUG` e testes. Builds de release usam `UnavailableRewardedAdProvider`.
  - A cota diária (`5/dia`) só é consumida após callback `Completed` válido e aplicação idempotente (`ad_reward:<rewardId>`). Se não atingir o máximo, preserva o restante do temporizador natural.

---

## 5. UI Temática nos 3 Universos e Critérios de Aceite

- **Nomenclatura temática**:
  - Heróis (HQ): *Poder heroico*
  - RPG (Mesa): *Mana*
  - Sci-Fi (Série): *Carga espacial*
- **Componentes compartilhados**: `EnergyIndicator` (header Home/Cenários), `EnergyMeter`, `EnergyCostBadge` (Briefing junto ao CTA), `RechargeCountdown` (`Próxima energia em MM:SS`), `EnergyRechargeSheet` (7 estados explícitos + atalho para treino gratuito de vocabulário), `InsufficientEnergySheet`, `LevelUpEnergyCelebration` (somente apresentação), `EnergyRewardFeedback`.
- **Critérios de aceite**: 27 cenários no `:game-economy-core`, testes de persistência/concorrência/rollback/idempotência, testes de migration v1/v2/v3 -> v4 e instalação limpa, testes Robolectric/Compose cobrindo os 3 universos, claro/escuro, fontes ampliadas, estados de energia e rotação.
