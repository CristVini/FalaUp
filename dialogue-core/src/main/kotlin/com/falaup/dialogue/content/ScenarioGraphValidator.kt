package com.falaup.dialogue.content

import com.falaup.dialogue.contract.FactType
import com.falaup.dialogue.contract.FactValue

/**
 * Static graph, slot, conflict, auto-loop, mission reachability, and termination checks.
 * Covers the remaining diagnostic codes from Section 10.6.
 */
object ScenarioGraphValidator {

    fun validate(scenario: CompiledScenario, diags: MutableList<ValidationDiagnostic>) {
        if (scenario.nodes.isEmpty() || scenario.initialNode !in scenario.nodes) return

        val allNodeIds = scenario.nodes.keys
        val nextMissingTargets = buildSet {
            scenario.nextMissing.forEach { if (it.nodeId in allNodeIds) add(it.nodeId) }
            scenario.whenAllPresent?.let { if (it in allNodeIds) add(it) }
        }

        // Build adjacency map
        val outgoing = LinkedHashMap<String, MutableSet<String>>()
        val autoOutgoing = LinkedHashMap<String, MutableSet<String>>()
        allNodeIds.forEach {
            outgoing[it] = LinkedHashSet()
            autoOutgoing[it] = LinkedHashSet()
        }
        for (t in scenario.transitions) {
            val sources = if (CompiledScenario.WILDCARD_FROM in t.fromNodes) {
                allNodeIds.filter { scenario.nodes[it]?.terminal != true }
            } else t.fromNodes.filter { it in allNodeIds }

            val targets = when (t.next) {
                CompiledScenario.RESERVED_NEXT_MISSING -> nextMissingTargets
                CompiledScenario.RESERVED_STAY -> emptySet()
                else -> if (t.next in allNodeIds) setOf(t.next) else emptySet()
            }
            for (s in sources) {
                outgoing[s]?.addAll(targets)
                if (t.auto) autoOutgoing[s]?.addAll(targets)
                // Also include explicit set_node actions
                for (a in t.actions) {
                    if (a is TransitionAction.SetNode && a.nodeId in allNodeIds) {
                        outgoing[s]?.add(a.nodeId)
                        if (t.auto) autoOutgoing[s]?.add(a.nodeId)
                    }
                    if (a is TransitionAction.SelectNextMissing) {
                        outgoing[s]?.addAll(nextMissingTargets)
                    }
                }
            }
        }

        // 1. UNREACHABLE_NODE (BFS from initialNode)
        val reachable = LinkedHashSet<String>()
        val queue = ArrayDeque<String>()
        reachable.add(scenario.initialNode)
        queue.add(scenario.initialNode)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            for (nxt in outgoing[cur].orEmpty()) {
                if (reachable.add(nxt)) queue.add(nxt)
            }
        }
        for (nid in allNodeIds) {
            if (nid !in reachable) {
                diags.add(
                    ValidationDiagnostic(
                        DiagnosticCode.UNREACHABLE_NODE,
                        DiagnosticSeverity.ERROR,
                        "$.nodes[$nid]",
                        "Node '$nid' is not reachable from initialNode '${scenario.initialNode}'."
                    )
                )
            }
        }

        // 2. NO_TERMINAL_PATH (reverse BFS from terminal nodes)
        val terminals = allNodeIds.filter { scenario.nodes[it]?.terminal == true }.toSet()
        if (terminals.isEmpty()) {
            diags.add(
                ValidationDiagnostic(
                    DiagnosticCode.NO_TERMINAL_PATH,
                    DiagnosticSeverity.ERROR,
                    "$.nodes",
                    "Scenario has no terminal node."
                )
            )
        } else {
            val reverse = LinkedHashMap<String, MutableSet<String>>()
            allNodeIds.forEach { reverse[it] = LinkedHashSet() }
            for ((src, dsts) in outgoing) {
                for (d in dsts) reverse[d]?.add(src)
            }
            val canReachTerminal = LinkedHashSet<String>(terminals)
            val rQueue = ArrayDeque<String>(terminals)
            while (rQueue.isNotEmpty()) {
                val cur = rQueue.removeFirst()
                for (prev in reverse[cur].orEmpty()) {
                    if (canReachTerminal.add(prev)) rQueue.add(prev)
                }
            }
            for (nid in reachable) {
                if (nid !in terminals && nid !in canReachTerminal) {
                    diags.add(
                        ValidationDiagnostic(
                            DiagnosticCode.NO_TERMINAL_PATH,
                            DiagnosticSeverity.ERROR,
                            "$.nodes[$nid]",
                            "Non-terminal node '$nid' has no structural path to any terminal node."
                        )
                    )
                }
            }
        }

        // 3. UNBOUNDED_AUTO_LOOP (DFS cycle detection over auto transitions)
        val color = HashMap<String, Int>() // 0=unvisited, 1=visiting, 2=done
        fun hasAutoCycle(node: String): Boolean {
            color[node] = 1
            for (nxt in autoOutgoing[node].orEmpty()) {
                val c = color[nxt] ?: 0
                if (c == 1) return true
                if (c == 0 && hasAutoCycle(nxt)) return true
            }
            color[node] = 2
            return false
        }
        for (nid in allNodeIds) {
            if ((color[nid] ?: 0) == 0 && hasAutoCycle(nid)) {
                diags.add(
                    ValidationDiagnostic(
                        DiagnosticCode.UNBOUNDED_AUTO_LOOP,
                        DiagnosticSeverity.ERROR,
                        "$.transitions",
                        "Cycle detected in auto-transitions involving node '$nid'."
                    )
                )
                break
            }
        }

        // 4. CONFLICTING_TRANSITION (same fromNode + intent + priority + identical predicate key with divergent effect)
        val seenByKey = HashMap<String, TransitionDef>()
        for (t in scenario.transitions) {
            if (t.auto || t.intentId == null) continue
            val sources = if (CompiledScenario.WILDCARD_FROM in t.fromNodes) {
                allNodeIds.filter { scenario.nodes[it]?.terminal != true }
            } else t.fromNodes
            val predKey = t.whenPredicate?.canonicalKey() ?: "<always>"
            for (s in sources) {
                val key = "$s|${t.intentId}|${t.priority}|$predKey"
                val prev = seenByKey[key]
                if (prev != null && prev.id != t.id && (prev.next != t.next || prev.actions != t.actions)) {
                    diags.add(
                        ValidationDiagnostic(
                            DiagnosticCode.CONFLICTING_TRANSITION,
                            DiagnosticSeverity.ERROR,
                            "$.transitions[${t.id}]",
                            "Transition '${t.id}' conflicts with '${prev.id}' on node '$s', intent '${t.intentId}', priority ${t.priority}."
                        )
                    )
                } else {
                    seenByKey[key] = t
                }
            }
        }

        // 5. Enum label completeness for slots referenced in responses (UNBOUND_SLOT)
        val allUsedSlots = scenario.responses.values.flatten().flatMap { it.slotsEn + it.slotsPt }.toSet()
        for (slot in allUsedSlots) {
            val fDef = scenario.facts[slot] ?: continue
            if (fDef.type == FactType.ENUM) {
                val slotLabels = scenario.labels[slot].orEmpty()
                for (ev in fDef.enumValues) {
                    val lbl = slotLabels[ev]
                    if (lbl == null || lbl.en.isBlank() || lbl.pt.isBlank()) {
                        diags.add(
                            ValidationDiagnostic(
                                DiagnosticCode.UNBOUND_SLOT,
                                "$.labels.$slot.$ev".let { DiagnosticSeverity.ERROR },
                                "$.labels.$slot.$ev",
                                "Slot '{$slot}' is rendered in responses but missing localized label for enum value '$ev'."
                            )
                        )
                    }
                }
            }
        }

        // 6. MISSION_UNREACHABLE (required facts/literals must be settable by at least one reachable transition)
        val settableFacts = HashSet<String>()
        val settableLiterals = HashMap<String, MutableSet<FactValue>>()
        val entitySetFacts = HashSet<String>()
        for (t in scenario.transitions) {
            val anyReachableSource = CompiledScenario.WILDCARD_FROM in t.fromNodes || t.fromNodes.any { it in reachable }
            if (!anyReachableSource) continue
            for (a in t.actions) {
                when (a) {
                    is TransitionAction.SetFactFromEntity -> {
                        settableFacts.add(a.key)
                        entitySetFacts.add(a.key)
                    }

                    is TransitionAction.SetFactLiteral -> {
                        settableFacts.add(a.key)
                        settableLiterals.getOrPut(a.key) { HashSet() }.add(a.value)
                    }

                    else -> Unit
                }
            }
        }
        for (m in scenario.missions) {
            if (!m.required) continue
            val missingReason = checkMissionSatisfiable(m.whenPredicate, settableFacts, entitySetFacts, settableLiterals)
            if (missingReason != null) {
                diags.add(
                    ValidationDiagnostic(
                        DiagnosticCode.MISSION_UNREACHABLE,
                        DiagnosticSeverity.ERROR,
                        "$.missions[${m.id}]",
                        "Required mission '${m.id}' cannot be achieved: $missingReason"
                    )
                )
            }
        }

        // 7. INVALID_TERMINATION (every transition entering a terminal node or invoking `finish`
        //    must guarantee all required mission predicates via `when` + `actions`!)
        val requiredMissions = scenario.missions.filter { it.required }
        for (t in scenario.transitions) {
            val goesTerminal = (t.next in terminals) ||
                t.actions.any { it is TransitionAction.Finish || (it is TransitionAction.SetNode && it.nodeId in terminals) }
            if (!goesTerminal) continue
            val guaranteedFacts = extractGuaranteedPresentFacts(t.whenPredicate) + extractActionSetFacts(t.actions) - extractActionClearedFacts(t.actions)
            val guaranteedValues = extractGuaranteedFactValues(t.whenPredicate) + extractActionLiteralValues(t.actions)
            for (rm in requiredMissions) {
                if (!predicateGuaranteedBy(rm.whenPredicate, guaranteedFacts, guaranteedValues)) {
                    diags.add(
                        ValidationDiagnostic(
                            DiagnosticCode.INVALID_TERMINATION,
                            DiagnosticSeverity.ERROR,
                            "$.transitions[${t.id}]",
                            "Terminal transition '${t.id}' does not guarantee required mission '${rm.id}'."
                        )
                    )
                }
            }
        }

        // 8. Bounded finite-state space budget warning (Section 10.6 transparency note)
        var approxFactSpace = 1L
        var exceeded = false
        for (f in scenario.facts.values) {
            val card = when (f.type) {
                FactType.ENUM -> (f.enumValues.size + 1).toLong()
                FactType.BOOLEAN -> 3L
                FactType.INTEGER -> {
                    val span = if (f.minInt != null && f.maxInt != null) (f.maxInt - f.minInt + 2) else 100L
                    span.coerceAtLeast(2L)
                }
                else -> 50L
            }
            approxFactSpace *= card
            if (approxFactSpace * scenario.nodes.size > scenario.limits.maxStateExplorationBudget) {
                exceeded = true
                break
            }
        }
        if (exceeded) {
            diags.add(
                ValidationDiagnostic(
                    DiagnosticCode.RESOURCE_LIMIT,
                    DiagnosticSeverity.WARNING,
                    "$",
                    "Estimated state space exceeds static exploration budget (${scenario.limits.maxStateExplorationBudget}); rely on replay and adversarial fixtures for semantic verification."
                )
            )
        }
    }

    private fun checkMissionSatisfiable(
        pred: Predicate,
        settableFacts: Set<String>,
        entitySetFacts: Set<String>,
        settableLiterals: Map<String, Set<FactValue>>
    ): String? = when (pred) {
        is Predicate.All -> pred.children.firstNotNullOfOrNull {
            checkMissionSatisfiable(it, settableFacts, entitySetFacts, settableLiterals)
        }
        is Predicate.AnyOf -> {
            if (pred.children.any { checkMissionSatisfiable(it, settableFacts, entitySetFacts, settableLiterals) == null }) null
            else "no branch in 'any' is satisfiable"
        }
        is Predicate.HasFact -> if (pred.key in settableFacts) null else "fact '${pred.key}' is never set by any reachable transition"
        is Predicate.FactEquals -> {
            val lits = settableLiterals[pred.key].orEmpty()
            if (pred.key in entitySetFacts || pred.value in lits) null
            else "fact '${pred.key}=${pred.value.displayRaw()}' is never set by any reachable transition"
        }
        is Predicate.FactIn -> {
            val lits = settableLiterals[pred.key].orEmpty()
            if (pred.key in entitySetFacts || pred.values.any { it in lits }) null
            else "fact '${pred.key}' never receives any of the required values"
        }
        else -> null
    }

    private fun extractGuaranteedPresentFacts(pred: Predicate?): Set<String> = when (pred) {
        null -> emptySet()
        is Predicate.All -> pred.children.flatMap { extractGuaranteedPresentFacts(it) }.toSet()
        is Predicate.HasFact -> setOf(pred.key)
        is Predicate.FactEquals -> setOf(pred.key)
        is Predicate.FactIn -> setOf(pred.key)
        else -> emptySet()
    }

    private fun extractGuaranteedFactValues(pred: Predicate?): Map<String, FactValue> = when (pred) {
        null -> emptyMap()
        is Predicate.All -> pred.children.fold(emptyMap()) { acc, c -> acc + extractGuaranteedFactValues(c) }
        is Predicate.FactEquals -> mapOf(pred.key to pred.value)
        else -> emptyMap()
    }

    private fun extractActionSetFacts(actions: List<TransitionAction>): Set<String> {
        val set = HashSet<String>()
        for (a in actions) {
            when (a) {
                is TransitionAction.SetFactLiteral -> set.add(a.key)
                is TransitionAction.SetFactFromEntity -> if (!a.optional) set.add(a.key)
                is TransitionAction.ClearFact -> set.remove(a.key)
                else -> Unit
            }
        }
        return set
    }

    private fun extractActionClearedFacts(actions: List<TransitionAction>): Set<String> {
        val cleared = HashSet<String>()
        for (a in actions) {
            when (a) {
                is TransitionAction.ClearFact -> cleared.add(a.key)
                is TransitionAction.SetFactLiteral -> cleared.remove(a.key)
                is TransitionAction.SetFactFromEntity -> if (!a.optional) cleared.remove(a.key)
                else -> Unit
            }
        }
        return cleared
    }

    private fun extractActionLiteralValues(actions: List<TransitionAction>): Map<String, FactValue> {
        val map = HashMap<String, FactValue>()
        for (a in actions) {
            when (a) {
                is TransitionAction.SetFactLiteral -> map[a.key] = a.value
                is TransitionAction.ClearFact -> map.remove(a.key)
                else -> Unit
            }
        }
        return map
    }

    private fun predicateGuaranteedBy(
        pred: Predicate,
        guaranteedFacts: Set<String>,
        guaranteedValues: Map<String, FactValue>
    ): Boolean = when (pred) {
        is Predicate.All -> pred.children.all { predicateGuaranteedBy(it, guaranteedFacts, guaranteedValues) }
        is Predicate.AnyOf -> pred.children.any { predicateGuaranteedBy(it, guaranteedFacts, guaranteedValues) }
        is Predicate.HasFact -> pred.key in guaranteedFacts
        is Predicate.FactEquals -> guaranteedValues[pred.key] == pred.value
        is Predicate.FactIn -> guaranteedValues[pred.key]?.let { it in pred.values } ?: false
        is Predicate.Not -> true // Conservative for negative checks
        else -> true
    }
}
