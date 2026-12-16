package workbench.writing.application

import workbench.writing.api.DraftStats

data class EnemyDefinition(val id: String, val name: String, val stats: DraftStats)

/** Cache failure as well as success so a damaged resource only disables enemy import. */
class EnemyCatalogue(load: () -> List<EnemyDefinition>) {
    val entries: Result<List<EnemyDefinition>> by lazy {
        try {
            val enemies = load()
            require(enemies.isNotEmpty()) { "No packaged enemies found" }
            val ids = mutableSetOf<String>()
            enemies.forEach {
                require(ids.add(it.id)) { "Duplicate enemy identifier: ${it.id}" }
                require(it.stats.valid()) { "Invalid stats for ${it.name}" }
            }
            Result.success(java.util.List.copyOf(enemies.sortedBy { it.name.lowercase() }))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
