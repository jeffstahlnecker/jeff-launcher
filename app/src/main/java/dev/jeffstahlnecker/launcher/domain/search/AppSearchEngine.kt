package dev.jeffstahlnecker.launcher.domain.search

import dev.jeffstahlnecker.launcher.domain.model.InstalledApp

object AppSearchEngine {

    fun isExcluded(app: InstalledApp, excludedSet: Set<String>): Boolean {
        return excludedSet.contains(app.key.serialized()) || excludedSet.contains(app.packageName)
    }

    fun suggestedApps(
        allApps: List<InstalledApp>,
        launchCounts: Map<String, Int>,
        lastLaunchMs: Map<String, Long>,
        excludedSet: Set<String>,
        limit: Int = 5
    ): List<InstalledApp> {
        return allApps
            .asSequence()
            .filterNot { isExcluded(it, excludedSet) }
            .filter { (launchCounts[it.key.serialized()] ?: 0) > 0 }
            .sortedWith(
                compareByDescending<InstalledApp> { launchCounts[it.key.serialized()] ?: 0 }
                    .thenByDescending { lastLaunchMs[it.key.serialized()] ?: 0L }
                    .thenBy { it.label.lowercase() }
            )
            .take(limit)
            .toList()
    }

    fun searchApps(
        query: String,
        allApps: List<InstalledApp>,
        launchCounts: Map<String, Int>,
        excludedSet: Set<String>
    ): List<InstalledApp> {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) {
            // Keep distraction/excluded apps out of the initial empty swipe-up list.
            return allApps
                .filterNot { isExcluded(it, excludedSet) }
                .sortedWith(compareBy<InstalledApp> { it.label.lowercase() }.thenBy { it.isWorkProfile })
        }

        // When typing, include every app (including excluded ones like Instagram) with zero friction.
        return allApps
            .mapNotNull { app ->
                val rank = matchRank(normalized, app) ?: return@mapNotNull null
                val count = launchCounts[app.key.serialized()] ?: 0
                ScoredApp(app = app, rank = rank, launchCount = count)
            }
            .sortedWith(
                compareBy<ScoredApp> { it.rank }
                    .thenByDescending { it.launchCount }
                    .thenBy { it.app.label.lowercase() }
                    .thenBy { it.app.isWorkProfile }
            )
            .map { it.app }
    }

    private fun matchRank(query: String, app: InstalledApp): Int? {
        val label = app.label.lowercase()
        val pkg = app.packageName.lowercase()
        return when {
            label == query -> 0
            label.startsWith(query) -> 1
            label.split(' ', '-', '_', '.').any { it.startsWith(query) } -> 2
            label.contains(query) -> 3
            pkg.contains(query) -> 4
            else -> null
        }
    }

    private data class ScoredApp(
        val app: InstalledApp,
        val rank: Int,
        val launchCount: Int
    )
}
