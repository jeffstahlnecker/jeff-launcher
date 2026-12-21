package dev.jeffstahlnecker.launcher.domain.agent

import dev.jeffstahlnecker.launcher.domain.model.AgentPromptKind
import dev.jeffstahlnecker.launcher.domain.model.AgentProvider
import dev.jeffstahlnecker.launcher.domain.model.AgentSession
import dev.jeffstahlnecker.launcher.domain.model.AgentSessionStatus
import dev.jeffstahlnecker.launcher.domain.model.AppCategory
import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentIslandEngineTest {

    @Test
    fun mergeAndSortPrioritizesMixedProvidersByAttentionNeeded() {
        val relay = listOf(
            AgentSession(
                id = "claude:1",
                provider = AgentProvider.CLAUDE,
                repo = "dnd-cockpit",
                status = AgentSessionStatus.DONE,
                kind = AgentPromptKind.NEXT_STEPS,
                updatedAtEpochMillis = 4000L
            ),
            AgentSession(
                id = "antigravity:2",
                provider = AgentProvider.ANTIGRAVITY,
                repo = "jeff-launcher",
                status = AgentSessionStatus.NEEDS_YOU,
                kind = AgentPromptKind.APPROVAL,
                updatedAtEpochMillis = 1000L
            ),
            AgentSession(
                id = "claude:3",
                provider = AgentProvider.CLAUDE,
                repo = "q3-roadmap",
                status = AgentSessionStatus.RUNNING,
                updatedAtEpochMillis = 5000L
            ),
            AgentSession(
                id = "antigravity:4",
                provider = AgentProvider.ANTIGRAVITY,
                repo = "sync-job",
                status = AgentSessionStatus.ERROR,
                updatedAtEpochMillis = 2000L
            )
        )

        val sorted = AgentIslandEngine.mergeAndSort(
            relaySessions = relay,
            notificationSessions = emptyList(),
            dismissedAtById = emptyMap(),
            checkedStepsById = emptyMap(),
            activeMode = LauncherMode.HOME,
            matchActiveMode = false
        )

        assertEquals(
            listOf("antigravity:2", "antigravity:4", "claude:1", "claude:3"),
            sorted.map { it.id }
        )
    }

    @Test
    fun mergeDeduplicatesRelayOverNotificationAndPreservesNotificationKey() {
        val notif = AgentSession(
            id = "shared:1",
            provider = AgentProvider.CLAUDE,
            repo = "Old Title",
            status = AgentSessionStatus.DONE,
            fromNotification = true,
            notificationKey = "0|com.anthropic.claude|42|null|1001"
        )
        val relay = AgentSession(
            id = "shared:1",
            provider = AgentProvider.CLAUDE,
            repo = "dnd-cockpit",
            status = AgentSessionStatus.NEEDS_YOU,
            kind = AgentPromptKind.APPROVAL,
            command = "git push"
        )

        val merged = AgentIslandEngine.mergeAndSort(
            relaySessions = listOf(relay),
            notificationSessions = listOf(notif),
            dismissedAtById = emptyMap(),
            checkedStepsById = emptyMap(),
            activeMode = LauncherMode.HOME,
            matchActiveMode = false
        )

        assertEquals(1, merged.size)
        assertEquals("dnd-cockpit", merged[0].repo)
        assertEquals(AgentSessionStatus.NEEDS_YOU, merged[0].status)
        assertTrue(merged[0].fromNotification)
        assertEquals("0|com.anthropic.claude|42|null|1001", merged[0].notificationKey)
    }

    @Test
    fun matchActiveModeFiltersBackgroundItemsButAllowsNeedsYouBreakthrough() {
        val sessions = listOf(
            AgentSession(id = "w1", provider = AgentProvider.CLAUDE, repo = "work-done", tag = AppCategory.WORK, status = AgentSessionStatus.DONE),
            AgentSession(id = "h1", provider = AgentProvider.ANTIGRAVITY, repo = "home-done", tag = AppCategory.HOME, status = AgentSessionStatus.DONE),
            AgentSession(id = "h2", provider = AgentProvider.ANTIGRAVITY, repo = "home-urgent", tag = AppCategory.HOME, status = AgentSessionStatus.NEEDS_YOU)
        )

        val filtered = AgentIslandEngine.mergeAndSort(
            relaySessions = sessions,
            notificationSessions = emptyList(),
            dismissedAtById = emptyMap(),
            checkedStepsById = emptyMap(),
            activeMode = LauncherMode.WORK,
            matchActiveMode = true
        )

        assertEquals(listOf("h2", "w1"), filtered.map { it.id })
    }

    @Test
    fun dismissedSessionStaysHiddenUntilNewerUpdateArrives() {
        val oldSession = AgentSession(id = "s1", provider = AgentProvider.CLAUDE, repo = "repo", updatedAtEpochMillis = 1000L)
        val newSession = oldSession.copy(updatedAtEpochMillis = 2000L)

        val hidden = AgentIslandEngine.mergeAndSort(
            relaySessions = listOf(oldSession),
            notificationSessions = emptyList(),
            dismissedAtById = mapOf("s1" to 1500L),
            checkedStepsById = emptyMap(),
            activeMode = LauncherMode.HOME,
            matchActiveMode = false
        )
        assertTrue(hidden.isEmpty())

        val resurfaced = AgentIslandEngine.mergeAndSort(
            relaySessions = listOf(newSession),
            notificationSessions = emptyList(),
            dismissedAtById = mapOf("s1" to 1500L),
            checkedStepsById = emptyMap(),
            activeMode = LauncherMode.HOME,
            matchActiveMode = false
        )
        assertEquals(1, resurfaced.size)
    }

    @Test
    fun parseRelayPayloadSupportsWrappedObjectRawArrayAndMixedNextSteps() {
        val wrapped = """
            {
              "sessions": [
                {
                  "id": "claude:abc",
                  "provider": "claude",
                  "repo": "dnd-cockpit",
                  "tag": "home",
                  "status": "done",
                  "kind": "next-steps",
                  "summary": "All green",
                  "nextSteps": ["Run playtest", {"text": "Merge PR #42", "done": true}],
                  "unknownExtra": 123
                },
                {
                  "id": "antigravity:xyz",
                  "provider": "antigravity",
                  "repo": "jeff-launcher",
                  "status": "needs_you",
                  "kind": "approval",
                  "command": "git push"
                }
              ]
            }
        """.trimIndent()

        val parsed = AgentIslandEngine.parseRelayPayload(wrapped)
        assertEquals(2, parsed.size)
        assertEquals(AgentProvider.CLAUDE, parsed[0].provider)
        assertEquals(2, parsed[0].nextSteps.size)
        assertEquals("Run playtest", parsed[0].nextSteps[0].text)
        assertEquals(false, parsed[0].nextSteps[0].done)
        assertEquals(true, parsed[0].nextSteps[1].done)
        assertEquals(AgentProvider.ANTIGRAVITY, parsed[1].provider)
        assertEquals("git push", parsed[1].command)

        val rawArray = """[{"id":"r1","provider":"claude-code","status":"running","stepCurrent":2,"stepTotal":5}]"""
        val arrayParsed = AgentIslandEngine.parseRelayPayload(rawArray)
        assertEquals(1, arrayParsed.size)
        assertEquals("Step 2/5", arrayParsed[0].shortLabel)
    }

    @Test
    fun extractNextStepsFromTextFindsNumberedAndBulletedItems() {
        val markdown = """
            Done refactoring.

            ## Next steps
            1. Open GitHub Pages preview
            - [x] Verify Playwright checks
            - Sideload APK on S26 Ultra
        """.trimIndent()

        val steps = AgentIslandEngine.extractNextStepsFromText(markdown)
        assertEquals(3, steps.size)
        assertEquals("Open GitHub Pages preview", steps[0].text)
        assertEquals(false, steps[0].done)
        assertEquals("Verify Playwright checks", steps[1].text)
        assertEquals(true, steps[1].done)
        assertEquals("Sideload APK on S26 Ultra", steps[2].text)
    }
}
