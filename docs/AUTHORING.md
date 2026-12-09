# Guia de Autoria e Publicação de Cenários — FalaUp

O FalaUp usa um **motor de diálogo 100% offline, determinístico e zero-IA** (`:dialogue-core`).
Nenhum cenário é codificado em Kotlin: todo o comportamento da conversa vem de arquivos JSON declarativos validados por esquema e análise estática de grafo antes de entrar no APK.

---

## 1. Arquitetura de Conteúdo

```
content/
  schemas/
    scenario.v1.schema.json       # Contrato JSON Schema v1
  shared/
    feedback_rules.v1.json        # Biblioteca revisada de regras de feedback (EN -> PT)
  scenarios/
    <id_do_cenario>.json          # 16 cenários reais declarativos
  fixtures/
    *.json                        # Suítes de replay, negação, ambiguidade e adversariais
  releases/
    v1.json                       # Manifesto de release usado pelo build-pack

app/src/main/assets/dialogue/     # Artefato compilado empacotado no APK (gerado via CLI)
  manifest.json                   # Contém minEngineVersion, sharedRulesVersion e SHA-256
  feedback_rules.v1.json
  scenarios/*.json
```

---

## 2. Como Criar um Novo Cenário (sem editar Kotlin)

1. Crie `content/scenarios/<categoria>_<nome>.json` seguindo `content/schemas/scenario.v1.schema.json` (use `content/scenarios/daily_coffee_shop.json` ou `work_networking.json` como referência).
2. Defina:
   - `schemaVersion: 1`, `id` único em `snake_case`, `version` inteiro (`1`, `2`, ...).
   - `facts`: tipados (`enum`, `integer`, `boolean`, `money`, `short_text`). Dinheiro usa sempre `amountMinor` (inteiro) + `currency` — nunca `float`/`double`.
   - `entities`: aliases sem sobreposição/colisão. **Nunca** use expressões regulares arbitrárias (o compilador rejeita `regex` com `SCHEMA_INVALID`).
   - `intents`: padrões literais com `{slot}` + lista `requires`.
   - `nodes`: nós da máquina de estados, com `prompt`, `clarifyPrompt`, `suggestions` (EN + PT) e pelo menos um nó `terminal: true`.
   - `transitions`: prioridades explícitas, predicados fechados (`all`, `any`, `not`, `has_fact`, `fact_equals`, `fact_in`, `has_entity`, `intent_is`, `node_is`) e ações (`set_fact`, `clear_fact`).
   - `responses`: **toda variante deve conter `en` e `pt`**. `fallbackReply` deve ser livre de `{slots}`.
   - `labels`: rótulos localizados (`en` e `pt`) para todos os valores `enum` interpolados em `{slot}`.
   - `missions`: objetivos com predicado `when`. Transições para nós `terminal: true` devem exigir todos os objetivos `required: true`.
   - `feedbackRuleIds`: referências apenas a IDs existentes em `content/shared/feedback_rules.v1.json`.
3. Crie uma suíte de fixtures em `content/fixtures/<id>_suite.json` cobrindo caminho feliz, mudança de ideia, cancelamento (revogação de missão), pergunta lateral e entradas negativas/fora de escopo.
4. Adicione o cenário em `content/releases/v1.json`.

---

## 3. Comandos da CLI (`:dialogue-cli`)

Execute a partir da raiz do repositório:

### Validar um cenário ou todo o diretório
```bash
./gradlew :dialogue-cli:run --args="validate content/scenarios"
```
Retorna código `0` se válido ou erro com os 16 códigos diagnósticos padronizados (`SCHEMA_INVALID`, `DUPLICATE_ID`, `UNKNOWN_REFERENCE`, `UNREACHABLE_NODE`, `NO_TERMINAL_PATH`, `UNBOUNDED_AUTO_LOOP`, `CONFLICTING_TRANSITION`, `ALIAS_COLLISION`, `INVALID_FACT_OPERATION`, `MISSING_TRANSLATION`, `UNBOUND_SLOT`, `MISSING_FALLBACK`, `MISSION_UNREACHABLE`, `INVALID_TERMINATION`, `RESOURCE_LIMIT`, `FIXTURE_FAILED`).

### Rodar fixtures de regressão
```bash
./gradlew :dialogue-cli:run --args="test content/scenarios/daily_coffee_shop.json content/fixtures/pilot_coffee_shop_suite.json"
```

### Simular conversa com trace legível ou JSONL (para integração com GUI/CI)
```bash
# Modo humano interativo / pipe
printf "I'd like a latte, please.\nLarge, please.\n" | ./gradlew -q :dialogue-cli:run --args="simulate content/scenarios/daily_coffee_shop.json --seed 42"

# Modo JSONL (inclui snapshot serializado por turno)
printf '{"turnId":"t1","text":"I would like a tea."}\n' | ./gradlew -q :dialogue-cli:run --args="simulate content/scenarios/daily_coffee_shop.json --seed 42 --jsonl"
```

### Empacotar release e atualizar assets do APK (com SHA-256)
```bash
./gradlew :dialogue-cli:run --args="build-pack content/releases/v1.json --output app/src/main/assets/dialogue"
```

---

## 4. Regras de Versionamento e Publicação

- Sessões em andamento ficam **fixadas** em `(scenarioId, scenarioVersion, engineVersion, seed)`.
- Ao fazer mudança que altere `facts`, `nodes` ou `missions` de um cenário já publicado, incremente `version` (ex.: `1` -> `2`).
- Nunca edite `MIGRATION_1_2` no Room; toda evolução de schema local exige nova migração testada em Robolectric.
- O app valida o `sha256` de cada cenário carregado de `assets/dialogue/` contra `manifest.json` antes de iniciar uma sessão.

---

## 5. Limitações Conhecidas e Garantias Honestas

- **Zero IA no motor**: o entendimento de linguagem é por normalização, extração determinística de entidades com fronteira de token, escopo de negação/correção e pontuação ordinal explícita. Frases muito abertas ou fora do domínio do cenário pedem esclarecimento em vez de avançar falsamente.
- **Avaliação honesta**: o app mede desempenho de missão (`requiredMissionsAchieved / requiredMissionsTotal`), autonomia (`autonomousMissionsCount / achievedMissionsDenominator`, indisponível se nenhum objetivo for concluído) e compreensão do motor (`acceptedTurns / validTurns`). **Pronúncia e fluência oral não são avaliadas** a partir de texto/STT; a pontuação não equivale a certificação CEFR.
- **Regras de estilo não penalizam**: dicas marcadas como `kind = "style"` (ex.: `style.polite_order`) orientam polidez sem reduzir nota nem contar como erro gramatical.
- **Voz periférica**: `SpeechRecognizer` e `TextToSpeech` dependem dos serviços de voz do sistema Android; o modo texto permanece sempre disponível.
- **Builder visual**: nesta etapa MVP, a autoria é via JSON Schema + `:dialogue-cli` (com protocolo `--jsonl` pronto para acoplar uma interface web/desktop futura sem duplicar lógica de motor).
