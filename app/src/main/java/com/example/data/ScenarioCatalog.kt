package com.example.data

import com.example.model.Scenario
import com.example.model.ScenarioCategory

object ScenarioCatalog {
    val all: List<Scenario> = travelAndWorkScenarios + dailyAndSocialScenarios

    fun findById(id: String): Scenario? = all.firstOrNull { it.id == id }

    fun countByCategory(category: ScenarioCategory): Int =
        all.count { it.category == category }
}
