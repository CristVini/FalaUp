package com.falaup.dialogue.content

import com.falaup.dialogue.contract.EngineConstants
import com.falaup.dialogue.contract.FactType
import com.falaup.dialogue.contract.FactValue
import com.falaup.dialogue.contract.SuggestedUtterance
import com.falaup.dialogue.feedback.FeedbackRuleRegistry
import com.falaup.dialogue.language.TextNormalizer
import com.falaup.dialogue.runtime.ResponseComposer
import java.security.MessageDigest

class ScenarioCompiler(
    private val feedbackRegistry: FeedbackRuleRegistry = FeedbackRuleRegistry.defaultBuiltIn(),
    private val limits: ResourceLimits = ResourceLimits()
) {
    private val patternSlotRegex = Regex("^\\{([a-zA-Z0-9_]+)\\}$")

    fun compile(rawJson: String): CompilationResult {
        val diagnostics = ArrayList<ValidationDiagnostic>()
        val sha256 = computeSha256Hex(rawJson)

        val root = try {
            StrictJson.parse(
                input = rawJson,
                maxBytes = limits.maxBytes,
                maxDepth = limits.maxJsonDepth,
                rejectDuplicateKeys = true
            )
        } catch (e: JsonParseException) {
            val code = when {
                e.isResourceLimit -> DiagnosticCode.RESOURCE_LIMIT
                e.isDuplicateKey -> DiagnosticCode.DUPLICATE_ID
                else -> DiagnosticCode.SCHEMA_INVALID
            }
            diagnostics.add(ValidationDiagnostic(code, DiagnosticSeverity.ERROR, e.path, e.message ?: "Invalid JSON"))
            return CompilationResult(null, diagnostics)
        }

        if (root !is JsonValue.Obj) {
            diagnostics.add(err(DiagnosticCode.SCHEMA_INVALID, "$", "Root scenario JSON must be an object."))
            return CompilationResult(null, diagnostics)
        }

        val schemaVersion = reqInt(root, "schemaVersion", "$", diagnostics)
        if (schemaVersion != null && schemaVersion != EngineConstants.SUPPORTED_SCHEMA_VERSION) {
            diagnostics.add(
                err(
                    DiagnosticCode.SCHEMA_INVALID,
                    "$.schemaVersion",
                    "Unsupported schemaVersion $schemaVersion; supported is ${EngineConstants.SUPPORTED_SCHEMA_VERSION}."
                )
            )
        }

        val id = reqStr(root, "id", "$", diagnostics).orEmpty()
        val version = reqInt(root, "version", "$", diagnostics) ?: 1
        if (version < 1) {
            diagnostics.add(err(DiagnosticCode.SCHEMA_INVALID, "$.version", "Scenario version must be >= 1."))
        }
        val titlePt = reqStr(root, "titlePt", "$", diagnostics).orEmpty()
        val category = reqStr(root, "category", "$", diagnostics).orEmpty()
        val level = reqStr(root, "level", "$", diagnostics).orEmpty()
        val initialNode = reqStr(root, "initialNode", "$", diagnostics).orEmpty()
        val openingReply = reqStr(root, "openingReply", "$", diagnostics).orEmpty()
        val fallbackReply = (root["fallbackReply"] as? JsonValue.Str)?.value?.trim().orEmpty()
        if (fallbackReply.isBlank()) {
            diagnostics.add(err(DiagnosticCode.MISSING_FALLBACK, "$.fallbackReply", "Scenario must define a non-empty fallbackReply."))
        }

        val persona = parsePersona(root["persona"], diagnostics)
        val facts = parseFacts(root["facts"], diagnostics)
        val contextValues = parseContextValues(root["contextValues"], diagnostics)
        val entities = parseEntities(root["entities"], diagnostics)
        val intents = parseIntents(root["intents"], entities, diagnostics)
        val nodes = parseNodes(root["nodes"], diagnostics)
        val responses = parseResponses(root["responses"], facts, contextValues, diagnostics)
        val labels = parseLabels(root["labels"], facts, diagnostics)
        val transitions = parseTransitions(root["transitions"], facts, entities, intents, nodes, responses, diagnostics)
        val nextMissing = parseNextMissing(root["nextMissing"], facts, nodes, diagnostics)
        val whenAllPresent = (root["whenAllPresent"] as? JsonValue.Str)?.value?.takeIf { it.isNotBlank() }
        if (whenAllPresent != null && whenAllPresent !in nodes) {
            diagnostics.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$.whenAllPresent", "Unknown node '$whenAllPresent'."))
        }
        val missions = parseMissions(root["missions"], facts, entities, intents, nodes, diagnostics)
        val feedbackRuleIds = parseFeedbackRuleIds(root["feedbackRuleIds"], diagnostics)
        val targetVocab = (root["targetVocabulary"] as? JsonValue.Arr)?.items
            ?.mapNotNull { (it as? JsonValue.Str)?.value?.trim()?.takeIf { s -> s.isNotEmpty() } }
            ?.toSet()
            .orEmpty()

        // Core references
        if (initialNode.isNotBlank() && initialNode !in nodes) {
            diagnostics.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$.initialNode", "Unknown initialNode '$initialNode'."))
        }
        if (openingReply.isNotBlank() && openingReply !in responses) {
            diagnostics.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$.openingReply", "Unknown openingReply '$openingReply'."))
        }
        if (fallbackReply.isNotBlank()) {
            val fbGroup = responses[fallbackReply]
            if (fbGroup == null || fbGroup.isEmpty()) {
                diagnostics.add(err(DiagnosticCode.MISSING_FALLBACK, "$.fallbackReply", "fallbackReply '$fallbackReply' does not exist or has no variants."))
            } else if (fbGroup.none { it.slotsEn.isEmpty() && it.slotsPt.isEmpty() }) {
                diagnostics.add(err(DiagnosticCode.MISSING_FALLBACK, "$.fallbackReply", "fallbackReply '$fallbackReply' must have at least one slot-free variant."))
            }
        }
        for ((nodeId, node) in nodes) {
            if (node.prompt !in responses) {
                diagnostics.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$.nodes[$nodeId].prompt", "Unknown response group '${node.prompt}'."))
            }
            if (node.clarifyPrompt != null && node.clarifyPrompt !in responses) {
                diagnostics.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$.nodes[$nodeId].clarifyPrompt", "Unknown clarifyPrompt '${node.clarifyPrompt}'."))
            }
        }

        val candidate = CompiledScenario(
            schemaVersion = schemaVersion ?: EngineConstants.SUPPORTED_SCHEMA_VERSION,
            id = id,
            version = version,
            sha256 = sha256,
            titlePt = titlePt,
            category = category,
            level = level,
            persona = persona,
            initialNode = initialNode,
            openingReply = openingReply,
            fallbackReply = fallbackReply,
            facts = facts,
            contextValues = contextValues,
            entities = entities,
            intents = intents,
            nodes = nodes,
            transitions = transitions,
            nextMissing = nextMissing,
            whenAllPresent = whenAllPresent,
            responses = responses,
            labels = labels,
            missions = missions,
            feedbackRuleIds = feedbackRuleIds,
            targetVocabulary = targetVocab,
            limits = limits
        )

        // Graph, semantic, slot, conflict, mission reachability, and termination checks
        ScenarioGraphValidator.validate(candidate, diagnostics)

        val hasError = diagnostics.any { it.severity == DiagnosticSeverity.ERROR }
        return CompilationResult(
            scenario = if (hasError) null else candidate,
            diagnostics = diagnostics
        )
    }

    private fun parsePersona(raw: JsonValue?, diags: MutableList<ValidationDiagnostic>): PersonaDef {
        val obj = raw as? JsonValue.Obj
        if (obj == null) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.persona", "Missing or invalid 'persona' object."))
            return PersonaDef("default", "NPC", "Personagem")
        }
        val pid = reqStr(obj, "id", "$.persona", diags) ?: "default"
        val name = reqStr(obj, "name", "$.persona", diags) ?: "NPC"
        val role = reqStr(obj, "rolePt", "$.persona", diags) ?: "Personagem"
        val formality = (obj["formality"] as? JsonValue.Str)?.value ?: "polite"
        val preferred = (obj["preferredVariants"] as? JsonValue.Arr)?.items
            ?.mapNotNull { (it as? JsonValue.Str)?.value }
            ?.toSet()
            .orEmpty()
        return PersonaDef(pid, name, role, formality, preferred)
    }

    private fun parseFacts(raw: JsonValue?, diags: MutableList<ValidationDiagnostic>): Map<String, FactDef> {
        val obj = raw as? JsonValue.Obj
        if (obj == null) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.facts", "Missing or invalid 'facts' object."))
            return emptyMap()
        }
        val out = LinkedHashMap<String, FactDef>()
        for ((key, v) in obj.entries) {
            val path = "$.facts.$key"
            val fObj = v as? JsonValue.Obj
            if (fObj == null) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Fact '$key' must be an object."))
                continue
            }
            val typeStr = reqStr(fObj, "type", path, diags) ?: continue
            val type = when (typeStr) {
                "enum" -> FactType.ENUM
                "boolean" -> FactType.BOOLEAN
                "integer" -> FactType.INTEGER
                "money_minor_units" -> FactType.MONEY_MINOR_UNITS
                "short_text" -> FactType.SHORT_TEXT
                else -> {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.type", "Unsupported fact type '$typeStr'."))
                    continue
                }
            }
            val enumVals = if (type == FactType.ENUM) {
                val arr = fObj["values"] as? JsonValue.Arr
                if (arr == null || arr.items.isEmpty()) {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.values", "Enum fact '$key' requires non-empty 'values' array."))
                    emptySet()
                } else {
                    val seen = LinkedHashSet<String>()
                    arr.items.forEachIndexed { idx, item ->
                        val s = (item as? JsonValue.Str)?.value?.trim()
                        if (s.isNullOrBlank()) {
                            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.values[$idx]", "Enum value must be a non-empty string."))
                        } else if (!seen.add(s)) {
                            diags.add(err(DiagnosticCode.DUPLICATE_ID, "$path.values[$idx]", "Duplicate enum value '$s' in fact '$key'."))
                        }
                    }
                    seen
                }
            } else emptySet()

            val minInt = (fObj["min"] as? JsonValue.Num)?.asLongOrNull()
            val maxInt = (fObj["max"] as? JsonValue.Num)?.asLongOrNull()
            if (minInt != null && maxInt != null && minInt > maxInt) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Fact '$key' min ($minInt) > max ($maxInt)."))
            }
            val currency = (fObj["currency"] as? JsonValue.Str)?.value ?: "USD"
            val maxLen = (fObj["maxLength"] as? JsonValue.Num)?.asIntOrNull()?.coerceIn(1, 200) ?: 80
            out[key] = FactDef(key, type, enumVals, minInt, maxInt, currency, maxLen)
        }
        return out
    }

    private fun parseContextValues(raw: JsonValue?, diags: MutableList<ValidationDiagnostic>): Map<String, FactValue> {
        if (raw == null) return emptyMap()
        val obj = raw as? JsonValue.Obj
        if (obj == null) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.contextValues", "'contextValues' must be an object."))
            return emptyMap()
        }
        val out = LinkedHashMap<String, FactValue>()
        for ((k, v) in obj.entries) {
            val path = "$.contextValues.$k"
            when (v) {
                is JsonValue.Str -> out[k] = FactValue.ShortTextVal(v.value)
                is JsonValue.Bool -> out[k] = FactValue.BoolVal(v.value)
                is JsonValue.Num -> {
                    val l = v.asLongOrNull()
                    if (l != null) out[k] = FactValue.IntVal(l)
                    else diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Floating-point numbers are disallowed; use integer or money_minor_units."))
                }
                is JsonValue.Obj -> {
                    val amount = (v["amountMinor"] as? JsonValue.Num)?.asLongOrNull()
                    val currency = (v["currency"] as? JsonValue.Str)?.value
                    if (amount != null && !currency.isNullOrBlank()) {
                        out[k] = FactValue.MoneyMinorVal(amount, currency)
                    } else {
                        diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Object context value must have integer 'amountMinor' and 'currency'."))
                    }
                }
                else -> diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Unsupported context value type."))
            }
        }
        return out
    }

    private fun parseEntities(raw: JsonValue?, diags: MutableList<ValidationDiagnostic>): Map<String, EntityDef> {
        val obj = raw as? JsonValue.Obj
        if (obj == null) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.entities", "Missing or invalid 'entities' object."))
            return emptyMap()
        }
        val out = LinkedHashMap<String, EntityDef>()
        for ((entityName, v) in obj.entries) {
            val ePath = "$.entities.$entityName"
            val valObj = v as? JsonValue.Obj
            if (valObj == null) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, ePath, "Entity '$entityName' must be an object mapping canonical values to alias arrays."))
                continue
            }
            val valuesMap = LinkedHashMap<String, List<String>>()
            val compiled = ArrayList<EntityAliasEntry>()
            val seenAliases = LinkedHashMap<String, String>() // normalized alias key -> canonicalValue

            for ((canonical, aVal) in valObj.entries) {
                val cPath = "$ePath.$canonical"
                val arr = aVal as? JsonValue.Arr
                if (arr == null || arr.items.isEmpty()) {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, cPath, "Entity '$entityName.$canonical' must have a non-empty alias array."))
                    continue
                }
                if (arr.items.size > limits.maxAliasesPerEntityValue) {
                    diags.add(err(DiagnosticCode.RESOURCE_LIMIT, cPath, "Alias count (${arr.items.size}) exceeds limit ${limits.maxAliasesPerEntityValue}."))
                }
                val rawAliases = ArrayList<String>()
                arr.items.forEachIndexed { idx, item ->
                    val aliasStr = (item as? JsonValue.Str)?.value?.trim()
                    if (aliasStr.isNullOrBlank()) {
                        diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$cPath[$idx]", "Alias must be a non-empty string."))
                        return@forEachIndexed
                    }
                    val toks = TextNormalizer.normalizeStaticTokens(aliasStr)
                    if (toks.isEmpty()) {
                        diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$cPath[$idx]", "Alias '$aliasStr' normalizes to zero tokens."))
                        return@forEachIndexed
                    }
                    val normKey = toks.joinToString(" ")
                    val prevCanonical = seenAliases[normKey]
                    if (prevCanonical != null && prevCanonical != canonical) {
                        diags.add(
                            err(
                                DiagnosticCode.ALIAS_COLLISION,
                                "$cPath[$idx]",
                                "Alias '$aliasStr' collides between '$prevCanonical' and '$canonical' in entity '$entityName'."
                            )
                        )
                    } else {
                        seenAliases[normKey] = canonical
                        rawAliases.add(aliasStr)
                        val isAbsence = canonical == "none" ||
                            canonical.startsWith("no_") ||
                            toks.first() in setOf("no", "without") ||
                            toks.contains("free")
                        compiled.add(EntityAliasEntry(canonical, toks, aliasStr, isAbsence))
                    }
                }
                valuesMap[canonical] = rawAliases
            }
            compiled.sortWith(
                compareByDescending<EntityAliasEntry> { it.normalizedAliasTokens.size }
                    .thenByDescending { if (it.isAbsenceAlias) 1 else 0 }
                    .thenBy { it.canonicalValue }
            )
            out[entityName] = EntityDef(entityName, valuesMap, compiled)
        }
        return out
    }

    private fun parseIntents(
        raw: JsonValue?,
        entities: Map<String, EntityDef>,
        diags: MutableList<ValidationDiagnostic>
    ): Map<String, IntentDef> {
        val arr = raw as? JsonValue.Arr
        if (arr == null || arr.items.isEmpty()) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.intents", "Missing or empty 'intents' array."))
            return emptyMap()
        }
        if (arr.items.size > limits.maxIntents) {
            diags.add(err(DiagnosticCode.RESOURCE_LIMIT, "$.intents", "Intent count (${arr.items.size}) exceeds limit ${limits.maxIntents}."))
        }
        val out = LinkedHashMap<String, IntentDef>()
        arr.items.forEachIndexed { idx, item ->
            val path = "$.intents[$idx]"
            val obj = item as? JsonValue.Obj
            if (obj == null) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Intent must be an object."))
                return@forEachIndexed
            }
            val id = reqStr(obj, "id", path, diags) ?: return@forEachIndexed
            if (id in out) {
                diags.add(err(DiagnosticCode.DUPLICATE_ID, "$path.id", "Duplicate intent id '$id'."))
                return@forEachIndexed
            }
            if (obj["regex"] != null) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.regex", "Arbitrary regex fields are disallowed. Use literal token patterns and {entity} slots."))
            }
            val patArr = obj["patterns"] as? JsonValue.Arr
            if (patArr == null || patArr.items.isEmpty()) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.patterns", "Intent '$id' must have non-empty patterns."))
                return@forEachIndexed
            }
            if (patArr.items.size > limits.maxPatternsPerIntent) {
                diags.add(err(DiagnosticCode.RESOURCE_LIMIT, "$path.patterns", "Pattern count (${patArr.items.size}) exceeds limit ${limits.maxPatternsPerIntent}."))
            }
            val compiledPatterns = ArrayList<CompiledPattern>()
            patArr.items.forEachIndexed { pIdx, pItem ->
                val rawPat = (pItem as? JsonValue.Str)?.value?.trim()
                if (rawPat.isNullOrBlank()) {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.patterns[$pIdx]", "Pattern must be a non-empty string."))
                    return@forEachIndexed
                }
                val cp = compilePattern(rawPat, "$path.patterns[$pIdx]", entities, diags)
                if (cp != null) compiledPatterns.add(cp)
            }
            val requires = (obj["requires"] as? JsonValue.Arr)?.items?.mapIndexedNotNull { rIdx, rItem ->
                val rName = (rItem as? JsonValue.Str)?.value?.trim()
                if (rName.isNullOrBlank()) {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.requires[$rIdx]", "Required entity name must be a string."))
                    null
                } else {
                    if (rName !in entities && rName != "quantity") {
                        diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.requires[$rIdx]", "Unknown required entity '$rName'."))
                    }
                    rName
                }
            }.orEmpty()
            val auxTokens = (obj["aux"] as? JsonValue.Arr)?.items
                ?.flatMap { (it as? JsonValue.Str)?.value?.let(TextNormalizer::normalizeStaticTokens).orEmpty() }
                ?.toSet()
                .orEmpty()
            val category = when ((obj["category"] as? JsonValue.Str)?.value ?: "normal") {
                "normal" -> IntentCategory.NORMAL
                "greeting" -> IntentCategory.GREETING
                "lateral_question" -> IntentCategory.LATERAL_QUESTION
                "help" -> IntentCategory.HELP
                "correction" -> IntentCategory.CORRECTION
                "cancel" -> IntentCategory.CANCEL
                else -> {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.category", "Unknown intent category."))
                    IntentCategory.NORMAL
                }
            }
            val conflicts = (obj["conflictsWith"] as? JsonValue.Arr)?.items
                ?.mapNotNull { (it as? JsonValue.Str)?.value }
                ?.toSet()
                .orEmpty()
            out[id] = IntentDef(id, compiledPatterns, requires, auxTokens, category, conflicts)
        }
        return out
    }

    private fun compilePattern(
        rawPat: String,
        path: String,
        entities: Map<String, EntityDef>,
        diags: MutableList<ValidationDiagnostic>
    ): CompiledPattern? {
        // Reject raw regex metacharacters to enforce pure token DSL (Section 12.5)
        if (rawPat.any { it in setOf('[', ']', '(', ')', '*', '+', '^', '$', '|', '\\') }) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Pattern '$rawPat' contains disallowed regex metacharacters. Use token sequences and {entity} slots."))
            return null
        }
        val parts = rawPat.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val tokens = ArrayList<PatternToken>()
        val refs = LinkedHashSet<String>()
        var literals = 0
        for (part in parts) {
            val cleaned = part.trim(',', '.', '!', '?', ';', ':')
            if (cleaned.isEmpty()) continue
            val slotMatch = patternSlotRegex.matchEntire(cleaned)
            if (slotMatch != null) {
                val eName = slotMatch.groupValues[1]
                if (eName !in entities && eName != "quantity") {
                    diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, path, "Pattern references unknown entity '{$eName}'."))
                }
                tokens.add(PatternToken.EntitySlot(eName))
                refs.add(eName)
            } else {
                val normToks = TextNormalizer.normalizeStaticTokens(cleaned)
                for (nt in normToks) {
                    tokens.add(PatternToken.Literal(nt))
                    literals++
                }
            }
        }
        if (tokens.isEmpty()) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Pattern '$rawPat' compiled to zero tokens."))
            return null
        }
        return CompiledPattern(rawPat, tokens, refs, literals)
    }

    private fun parseNodes(raw: JsonValue?, diags: MutableList<ValidationDiagnostic>): Map<String, NodeDef> {
        val arr = raw as? JsonValue.Arr
        if (arr == null || arr.items.isEmpty()) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.nodes", "Missing or empty 'nodes' array."))
            return emptyMap()
        }
        if (arr.items.size > limits.maxNodes) {
            diags.add(err(DiagnosticCode.RESOURCE_LIMIT, "$.nodes", "Node count (${arr.items.size}) exceeds limit ${limits.maxNodes}."))
        }
        val out = LinkedHashMap<String, NodeDef>()
        arr.items.forEachIndexed { idx, item ->
            val path = "$.nodes[$idx]"
            val obj = item as? JsonValue.Obj
            if (obj == null) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Node must be an object."))
                return@forEachIndexed
            }
            val id = reqStr(obj, "id", path, diags) ?: return@forEachIndexed
            if (id == CompiledScenario.RESERVED_NEXT_MISSING || id == CompiledScenario.RESERVED_STAY) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.id", "Node id '$id' is reserved."))
                return@forEachIndexed
            }
            if (id in out) {
                diags.add(err(DiagnosticCode.DUPLICATE_ID, "$path.id", "Duplicate node id '$id'."))
                return@forEachIndexed
            }
            val prompt = reqStr(obj, "prompt", path, diags) ?: return@forEachIndexed
            val terminal = (obj["terminal"] as? JsonValue.Bool)?.value ?: false
            val clarify = (obj["clarifyPrompt"] as? JsonValue.Str)?.value?.takeIf { it.isNotBlank() }
            val suggestions = (obj["suggestions"] as? JsonValue.Arr)?.items?.mapIndexedNotNull { sIdx, sItem ->
                val sObj = sItem as? JsonValue.Obj ?: return@mapIndexedNotNull null
                val en = (sObj["en"] as? JsonValue.Str)?.value?.trim().orEmpty()
                val pt = (sObj["pt"] as? JsonValue.Str)?.value?.trim().orEmpty()
                if (en.isBlank() || pt.isBlank()) {
                    diags.add(err(DiagnosticCode.MISSING_TRANSLATION, "$path.suggestions[$sIdx]", "Suggestion must provide both 'en' and 'pt'."))
                    null
                } else SuggestedUtterance(en, pt)
            }.orEmpty()
            out[id] = NodeDef(id, prompt, terminal, clarify, suggestions)
        }
        return out
    }

    private fun parseResponses(
        raw: JsonValue?,
        facts: Map<String, FactDef>,
        contextValues: Map<String, FactValue>,
        diags: MutableList<ValidationDiagnostic>
    ): Map<String, List<ResponseVariant>> {
        val obj = raw as? JsonValue.Obj
        if (obj == null || obj.entries.isEmpty()) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.responses", "Missing or empty 'responses' object."))
            return emptyMap()
        }
        val out = LinkedHashMap<String, List<ResponseVariant>>()
        for ((groupId, v) in obj.entries) {
            val gPath = "$.responses.$groupId"
            val arr = v as? JsonValue.Arr
            if (arr == null || arr.items.isEmpty()) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, gPath, "Response group '$groupId' must be a non-empty array."))
                continue
            }
            val seenIds = HashSet<String>()
            val variants = ArrayList<ResponseVariant>()
            arr.items.forEachIndexed { idx, item ->
                val vPath = "$gPath[$idx]"
                val vObj = item as? JsonValue.Obj
                if (vObj == null) {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, vPath, "Response variant must be an object."))
                    return@forEachIndexed
                }
                val vid = reqStr(vObj, "id", vPath, diags) ?: return@forEachIndexed
                if (!seenIds.add(vid)) {
                    diags.add(err(DiagnosticCode.DUPLICATE_ID, "$vPath.id", "Duplicate variant id '$vid' in response group '$groupId'."))
                    return@forEachIndexed
                }
                val en = (vObj["en"] as? JsonValue.Str)?.value?.trim().orEmpty()
                val pt = (vObj["pt"] as? JsonValue.Str)?.value?.trim().orEmpty()
                if (en.isBlank() || pt.isBlank()) {
                    diags.add(err(DiagnosticCode.MISSING_TRANSLATION, vPath, "Variant '$groupId/$vid' must provide both 'en' and 'pt' text."))
                    return@forEachIndexed
                }
                val slotsEn = ResponseComposer.extractSlotNames(en)
                val slotsPt = ResponseComposer.extractSlotNames(pt)
                for (slot in slotsEn + slotsPt) {
                    if (slot !in facts && slot !in contextValues) {
                        diags.add(err(DiagnosticCode.UNBOUND_SLOT, vPath, "Variant '$groupId/$vid' references unknown slot '{$slot}'."))
                    }
                }
                val whenPred = vObj["when"]?.let { parsePredicate(it, "$vPath.when", facts, emptyMap(), emptyMap(), emptyMap(), diags) }
                variants.add(ResponseVariant(vid, en, pt, whenPred, slotsEn, slotsPt))
            }
            out[groupId] = variants
        }
        return out
    }

    private fun parseLabels(
        raw: JsonValue?,
        facts: Map<String, FactDef>,
        diags: MutableList<ValidationDiagnostic>
    ): Map<String, Map<String, LocalizedLabel>> {
        if (raw == null) return emptyMap()
        val obj = raw as? JsonValue.Obj
        if (obj == null) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.labels", "'labels' must be an object."))
            return emptyMap()
        }
        val out = LinkedHashMap<String, Map<String, LocalizedLabel>>()
        for ((factKey, v) in obj.entries) {
            val fPath = "$.labels.$factKey"
            val valObj = v as? JsonValue.Obj ?: continue
            val map = LinkedHashMap<String, LocalizedLabel>()
            for ((canonical, lVal) in valObj.entries) {
                val lPath = "$fPath.$canonical"
                val lObj = lVal as? JsonValue.Obj
                val en = (lObj?.get("en") as? JsonValue.Str)?.value?.trim().orEmpty()
                val pt = (lObj?.get("pt") as? JsonValue.Str)?.value?.trim().orEmpty()
                if (en.isBlank() || pt.isBlank()) {
                    diags.add(err(DiagnosticCode.MISSING_TRANSLATION, lPath, "Label '$factKey.$canonical' must define both 'en' and 'pt'."))
                } else {
                    map[canonical] = LocalizedLabel(en, pt)
                }
            }
            out[factKey] = map
            if (factKey !in facts) {
                diags.add(warn(DiagnosticCode.UNKNOWN_REFERENCE, fPath, "Labels defined for unused fact '$factKey'."))
            }
        }
        return out
    }

    private fun parseTransitions(
        raw: JsonValue?,
        facts: Map<String, FactDef>,
        entities: Map<String, EntityDef>,
        intents: Map<String, IntentDef>,
        nodes: Map<String, NodeDef>,
        responses: Map<String, List<ResponseVariant>>,
        diags: MutableList<ValidationDiagnostic>
    ): List<TransitionDef> {
        val arr = raw as? JsonValue.Arr
        if (arr == null || arr.items.isEmpty()) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.transitions", "Missing or empty 'transitions' array."))
            return emptyList()
        }
        if (arr.items.size > limits.maxTransitions) {
            diags.add(err(DiagnosticCode.RESOURCE_LIMIT, "$.transitions", "Transition count (${arr.items.size}) exceeds limit ${limits.maxTransitions}."))
        }
        val seenIds = HashSet<String>()
        val out = ArrayList<TransitionDef>()
        arr.items.forEachIndexed { idx, item ->
            val path = "$.transitions[$idx]"
            val obj = item as? JsonValue.Obj
            if (obj == null) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Transition must be an object."))
                return@forEachIndexed
            }
            val id = reqStr(obj, "id", path, diags) ?: return@forEachIndexed
            if (!seenIds.add(id)) {
                diags.add(err(DiagnosticCode.DUPLICATE_ID, "$path.id", "Duplicate transition id '$id'."))
                return@forEachIndexed
            }
            val fromArr = obj["from"] as? JsonValue.Arr
            if (fromArr == null || fromArr.items.isEmpty()) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.from", "Transition '$id' requires non-empty 'from' array."))
                return@forEachIndexed
            }
            val fromNodes = LinkedHashSet<String>()
            fromArr.items.forEachIndexed { fIdx, fItem ->
                val fn = (fItem as? JsonValue.Str)?.value?.trim().orEmpty()
                if (fn != CompiledScenario.WILDCARD_FROM && fn !in nodes) {
                    diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.from[$fIdx]", "Unknown source node '$fn'."))
                } else {
                    fromNodes.add(fn)
                }
            }
            val auto = (obj["auto"] as? JsonValue.Bool)?.value ?: false
            val intentId = (obj["intent"] as? JsonValue.Str)?.value?.takeIf { it.isNotBlank() }
            if (!auto) {
                if (intentId == null) {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.intent", "Non-auto transition '$id' requires 'intent'."))
                } else if (intentId !in intents) {
                    diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.intent", "Unknown intent '$intentId'."))
                }
            }
            val priority = (obj["priority"] as? JsonValue.Num)?.asIntOrNull() ?: 100
            val whenPred = obj["when"]?.let { parsePredicate(it, "$path.when", facts, entities, intents, nodes, diags) }

            val actArr = obj["actions"] as? JsonValue.Arr
            val actions = ArrayList<TransitionAction>()
            if (actArr != null) {
                if (actArr.items.size > limits.maxActionsPerTransition) {
                    diags.add(err(DiagnosticCode.RESOURCE_LIMIT, "$path.actions", "Action count exceeds limit ${limits.maxActionsPerTransition}."))
                }
                actArr.items.forEachIndexed { aIdx, aItem ->
                    parseAction(aItem, "$path.actions[$aIdx]", facts, entities, nodes, responses, diags)?.let(actions::add)
                }
            }

            val next = reqStr(obj, "next", path, diags) ?: CompiledScenario.RESERVED_STAY
            if (next != CompiledScenario.RESERVED_NEXT_MISSING && next != CompiledScenario.RESERVED_STAY && next !in nodes) {
                diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.next", "Unknown target node '$next'."))
            }
            val replyGroupId = (obj["reply"] as? JsonValue.Str)?.value?.takeIf { it.isNotBlank() }
            if (replyGroupId != null && replyGroupId !in responses) {
                diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.reply", "Unknown reply group '$replyGroupId'."))
            }
            val alsoPrompt = (obj["alsoPromptCurrentNode"] as? JsonValue.Bool)?.value ?: false

            out.add(TransitionDef(id, fromNodes, intentId, auto, priority, whenPred, actions, next, replyGroupId, alsoPrompt))
        }
        return out
    }

    private fun parseAction(
        raw: JsonValue,
        path: String,
        facts: Map<String, FactDef>,
        entities: Map<String, EntityDef>,
        nodes: Map<String, NodeDef>,
        responses: Map<String, List<ResponseVariant>>,
        diags: MutableList<ValidationDiagnostic>
    ): TransitionAction? {
        val obj = raw as? JsonValue.Obj
        if (obj == null) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Action must be an object."))
            return null
        }
        return when (val op = reqStr(obj, "op", path, diags)) {
            "set_fact" -> {
                val key = reqStr(obj, "key", path, diags) ?: return null
                val def = facts[key]
                if (def == null) {
                    diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.key", "Unknown fact '$key'."))
                    return null
                }
                val entity = (obj["entity"] as? JsonValue.Str)?.value?.takeIf { it.isNotBlank() }
                val valueRaw = obj["value"]
                val optional = (obj["optional"] as? JsonValue.Bool)?.value ?: false
                when {
                    entity != null -> {
                        if (entity !in entities && entity != "quantity") {
                            diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.entity", "Unknown entity '$entity'."))
                            return null
                        }
                        val eDef = entities[entity]
                        if (def.type == FactType.ENUM && eDef != null) {
                            val invalidVals = eDef.values.keys.filter { it !in def.enumValues }
                            if (invalidVals.isNotEmpty()) {
                                diags.add(
                                    err(
                                        DiagnosticCode.INVALID_FACT_OPERATION,
                                        path,
                                        "Entity '$entity' defines values $invalidVals not allowed by enum fact '$key'."
                                    )
                                )
                            }
                        }
                        TransitionAction.SetFactFromEntity(key, entity, optional)
                    }

                    valueRaw != null -> {
                        val typed = parseTypedFactLiteral(valueRaw, def, "$path.value", diags) ?: return null
                        TransitionAction.SetFactLiteral(key, typed)
                    }

                    else -> {
                        diags.add(err(DiagnosticCode.INVALID_FACT_OPERATION, path, "set_fact requires either 'entity' or 'value'."))
                        null
                    }
                }
            }

            "clear_fact" -> {
                val key = reqStr(obj, "key", path, diags) ?: return null
                if (key !in facts) {
                    diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.key", "Unknown fact '$key'."))
                    return null
                }
                TransitionAction.ClearFact(key)
            }

            "set_node" -> {
                val nodeId = reqStr(obj, "node", path, diags) ?: return null
                if (nodeId !in nodes) {
                    diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.node", "Unknown node '$nodeId'."))
                    return null
                }
                TransitionAction.SetNode(nodeId)
            }

            "select_next_missing" -> TransitionAction.SelectNextMissing
            "request_clarification" -> {
                val prompt = reqStr(obj, "prompt", path, diags) ?: return null
                if (prompt !in responses) {
                    diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.prompt", "Unknown clarification response '$prompt'."))
                    return null
                }
                val reason = (obj["reason"] as? JsonValue.Str)?.value ?: "explicit_clarification"
                TransitionAction.RequestClarification(prompt, reason)
            }

            "render_reply" -> {
                val group = reqStr(obj, "reply", path, diags) ?: return null
                if (group !in responses) {
                    diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.reply", "Unknown response group '$group'."))
                    return null
                }
                TransitionAction.RenderReply(group)
            }

            "finish" -> TransitionAction.Finish
            else -> {
                diags.add(err(DiagnosticCode.INVALID_FACT_OPERATION, "$path.op", "Disallowed or unknown action op '$op'."))
                null
            }
        }
    }

    private fun parsePredicate(
        raw: JsonValue,
        path: String,
        facts: Map<String, FactDef>,
        entities: Map<String, EntityDef>,
        intents: Map<String, IntentDef>,
        nodes: Map<String, NodeDef>,
        diags: MutableList<ValidationDiagnostic>,
        depth: Int = 0,
        counter: IntArray = intArrayOf(0)
    ): Predicate? {
        if (depth > limits.maxPredicateDepth) {
            diags.add(err(DiagnosticCode.RESOURCE_LIMIT, path, "Predicate nesting depth exceeds limit ${limits.maxPredicateDepth}."))
            return null
        }
        counter[0]++
        if (counter[0] > limits.maxPredicateNodes) {
            diags.add(err(DiagnosticCode.RESOURCE_LIMIT, path, "Predicate node count exceeds limit ${limits.maxPredicateNodes}."))
            return null
        }
        val obj = raw as? JsonValue.Obj
        if (obj == null || obj.entries.size != 1) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Predicate must be a single-operator object."))
            return null
        }
        val (op, value) = obj.entries.entries.first()
        return when (op) {
            "all" -> {
                val arr = value as? JsonValue.Arr ?: run {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.all", "'all' requires an array."))
                    return null
                }
                val children = arr.items.mapIndexedNotNull { i, c ->
                    parsePredicate(c, "$path.all[$i]", facts, entities, intents, nodes, diags, depth + 1, counter)
                }
                Predicate.All(children)
            }

            "any" -> {
                val arr = value as? JsonValue.Arr ?: run {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.any", "'any' requires an array."))
                    return null
                }
                val children = arr.items.mapIndexedNotNull { i, c ->
                    parsePredicate(c, "$path.any[$i]", facts, entities, intents, nodes, diags, depth + 1, counter)
                }
                Predicate.AnyOf(children)
            }

            "not" -> {
                val child = parsePredicate(value, "$path.not", facts, entities, intents, nodes, diags, depth + 1, counter)
                    ?: return null
                Predicate.Not(child)
            }

            "has_fact" -> {
                val key = (value as? JsonValue.Str)?.value
                if (key.isNullOrBlank()) {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.has_fact", "Expected fact key string."))
                    null
                } else {
                    if (key !in facts) {
                        diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.has_fact", "Unknown fact '$key'."))
                    }
                    Predicate.HasFact(key)
                }
            }

            "fact_equals" -> {
                val fObj = value as? JsonValue.Obj
                val key = (fObj?.get("key") as? JsonValue.Str)?.value
                val vRaw = fObj?.get("value")
                if (key.isNullOrBlank() || vRaw == null) {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.fact_equals", "Requires 'key' and 'value'."))
                    null
                } else {
                    val def = facts[key]
                    if (def == null) {
                        diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.fact_equals.key", "Unknown fact '$key'."))
                        null
                    } else {
                        val typed = parseTypedFactLiteral(vRaw, def, "$path.fact_equals.value", diags) ?: return null
                        Predicate.FactEquals(key, typed)
                    }
                }
            }

            "fact_in" -> {
                val fObj = value as? JsonValue.Obj
                val key = (fObj?.get("key") as? JsonValue.Str)?.value
                val vArr = fObj?.get("values") as? JsonValue.Arr
                if (key.isNullOrBlank() || vArr == null) {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.fact_in", "Requires 'key' and 'values' array."))
                    null
                } else {
                    val def = facts[key]
                    if (def == null) {
                        diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.fact_in.key", "Unknown fact '$key'."))
                        null
                    } else {
                        val vals = vArr.items.mapIndexedNotNull { i, item ->
                            parseTypedFactLiteral(item, def, "$path.fact_in.values[$i]", diags)
                        }.toSet()
                        Predicate.FactIn(key, vals)
                    }
                }
            }

            "has_entity" -> {
                val ent = (value as? JsonValue.Str)?.value
                if (ent.isNullOrBlank()) {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.has_entity", "Expected entity name."))
                    null
                } else {
                    if (entities.isNotEmpty() && ent !in entities && ent != "quantity") {
                        diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.has_entity", "Unknown entity '$ent'."))
                    }
                    Predicate.HasEntity(ent)
                }
            }

            "intent_is" -> {
                val iid = (value as? JsonValue.Str)?.value
                if (iid.isNullOrBlank()) {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.intent_is", "Expected intent id."))
                    null
                } else {
                    if (intents.isNotEmpty() && iid !in intents) {
                        diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.intent_is", "Unknown intent '$iid'."))
                    }
                    Predicate.IntentIs(iid)
                }
            }

            "node_is" -> {
                val nid = (value as? JsonValue.Str)?.value
                if (nid.isNullOrBlank()) {
                    diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.node_is", "Expected node id."))
                    null
                } else {
                    if (nodes.isNotEmpty() && nid !in nodes) {
                        diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.node_is", "Unknown node '$nid'."))
                    }
                    Predicate.NodeIs(nid)
                }
            }

            else -> {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, path, "Disallowed predicate operator '$op'."))
                null
            }
        }
    }

    private fun parseTypedFactLiteral(
        raw: JsonValue,
        def: FactDef,
        path: String,
        diags: MutableList<ValidationDiagnostic>
    ): FactValue? = when (def.type) {
        FactType.ENUM -> {
            val s = (raw as? JsonValue.Str)?.value
            if (s == null || s !in def.enumValues) {
                diags.add(err(DiagnosticCode.INVALID_FACT_OPERATION, path, "Value '$raw' is not in enum domain ${def.enumValues} for fact '${def.key}'."))
                null
            } else FactValue.EnumVal(s)
        }

        FactType.BOOLEAN -> {
            val b = (raw as? JsonValue.Bool)?.value
            if (b == null) {
                diags.add(err(DiagnosticCode.INVALID_FACT_OPERATION, path, "Fact '${def.key}' requires a boolean value."))
                null
            } else FactValue.BoolVal(b)
        }

        FactType.INTEGER -> {
            val l = (raw as? JsonValue.Num)?.asLongOrNull()
            val typed = l?.let { FactValue.IntVal(it) }
            if (typed == null || !def.isCompatible(typed)) {
                diags.add(err(DiagnosticCode.INVALID_FACT_OPERATION, path, "Fact '${def.key}' requires integer within [${def.minInt}, ${def.maxInt}]."))
                null
            } else typed
        }

        FactType.MONEY_MINOR_UNITS -> {
            val obj = raw as? JsonValue.Obj
            val amt = (obj?.get("amountMinor") as? JsonValue.Num)?.asLongOrNull()
            val cur = (obj?.get("currency") as? JsonValue.Str)?.value ?: def.currency
            if (amt == null) {
                diags.add(err(DiagnosticCode.INVALID_FACT_OPERATION, path, "Fact '${def.key}' requires integer minor currency units (no float)."))
                null
            } else FactValue.MoneyMinorVal(amt, cur)
        }

        FactType.SHORT_TEXT -> {
            val s = (raw as? JsonValue.Str)?.value
            if (s.isNullOrBlank() || s.length > def.maxLength) {
                diags.add(err(DiagnosticCode.INVALID_FACT_OPERATION, path, "Fact '${def.key}' requires non-empty text <= ${def.maxLength} chars."))
                null
            } else FactValue.ShortTextVal(s)
        }
    }

    private fun parseNextMissing(
        raw: JsonValue?,
        facts: Map<String, FactDef>,
        nodes: Map<String, NodeDef>,
        diags: MutableList<ValidationDiagnostic>
    ): List<NextMissingEntry> {
        if (raw == null) return emptyList()
        val arr = raw as? JsonValue.Arr ?: run {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.nextMissing", "'nextMissing' must be an array."))
            return emptyList()
        }
        return arr.items.mapIndexedNotNull { idx, item ->
            val path = "$.nextMissing[$idx]"
            val obj = item as? JsonValue.Obj ?: return@mapIndexedNotNull null
            val f = reqStr(obj, "fact", path, diags) ?: return@mapIndexedNotNull null
            val n = reqStr(obj, "node", path, diags) ?: return@mapIndexedNotNull null
            if (f !in facts) diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.fact", "Unknown fact '$f'."))
            if (n !in nodes) diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$path.node", "Unknown node '$n'."))
            NextMissingEntry(f, n)
        }
    }

    private fun parseMissions(
        raw: JsonValue?,
        facts: Map<String, FactDef>,
        entities: Map<String, EntityDef>,
        intents: Map<String, IntentDef>,
        nodes: Map<String, NodeDef>,
        diags: MutableList<ValidationDiagnostic>
    ): List<MissionDef> {
        val arr = raw as? JsonValue.Arr
        if (arr == null || arr.items.isEmpty()) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.missions", "Missing or empty 'missions' array."))
            return emptyList()
        }
        val seen = HashSet<String>()
        return arr.items.mapIndexedNotNull { idx, item ->
            val path = "$.missions[$idx]"
            val obj = item as? JsonValue.Obj ?: return@mapIndexedNotNull null
            val id = reqStr(obj, "id", path, diags) ?: return@mapIndexedNotNull null
            if (!seen.add(id)) {
                diags.add(err(DiagnosticCode.DUPLICATE_ID, "$path.id", "Duplicate mission id '$id'."))
                return@mapIndexedNotNull null
            }
            val titlePt = reqStr(obj, "titlePt", path, diags) ?: return@mapIndexedNotNull null
            val required = (obj["required"] as? JsonValue.Bool)?.value ?: true
            val predRaw = obj["when"]
            val pred = if (predRaw == null) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.when", "Mission '$id' requires 'when' predicate."))
                return@mapIndexedNotNull null
            } else parsePredicate(predRaw, "$path.when", facts, entities, intents, nodes, diags)
                ?: return@mapIndexedNotNull null
            MissionDef(id, titlePt, required, pred)
        }
    }

    private fun parseFeedbackRuleIds(raw: JsonValue?, diags: MutableList<ValidationDiagnostic>): List<String> {
        if (raw == null) return emptyList()
        val arr = raw as? JsonValue.Arr ?: run {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.feedbackRuleIds", "'feedbackRuleIds' must be an array."))
            return emptyList()
        }
        return arr.items.mapIndexedNotNull { idx, item ->
            val id = (item as? JsonValue.Str)?.value?.trim()
            if (id.isNullOrBlank()) {
                diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$.feedbackRuleIds[$idx]", "Rule ID must be a string."))
                null
            } else {
                if (!feedbackRegistry.contains(id)) {
                    diags.add(err(DiagnosticCode.UNKNOWN_REFERENCE, "$.feedbackRuleIds[$idx]", "Unknown shared feedback rule '$id'."))
                }
                id
            }
        }
    }

    private fun reqStr(obj: JsonValue.Obj, key: String, path: String, diags: MutableList<ValidationDiagnostic>): String? {
        val v = (obj[key] as? JsonValue.Str)?.value?.trim()
        if (v.isNullOrBlank()) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.$key", "Missing or empty required string '$key'."))
            return null
        }
        return v
    }

    private fun reqInt(obj: JsonValue.Obj, key: String, path: String, diags: MutableList<ValidationDiagnostic>): Int? {
        val v = (obj[key] as? JsonValue.Num)?.asIntOrNull()
        if (v == null) {
            diags.add(err(DiagnosticCode.SCHEMA_INVALID, "$path.$key", "Missing or invalid required integer '$key'."))
            return null
        }
        return v
    }

    private fun err(code: DiagnosticCode, path: String, msg: String) =
        ValidationDiagnostic(code, DiagnosticSeverity.ERROR, path, msg)

    private fun warn(code: DiagnosticCode, path: String, msg: String) =
        ValidationDiagnostic(code, DiagnosticSeverity.WARNING, path, msg)

    companion object {
        fun computeSha256Hex(raw: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
