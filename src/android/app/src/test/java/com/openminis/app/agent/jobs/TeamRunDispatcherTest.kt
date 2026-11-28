package com.openminis.app.agent.jobs

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** [B11] Team-run dispatcher: the `team` arg parse, team-run ids and the combined team result. */
class TeamRunDispatcherTest {

    @Test
    fun `parseTeamRoles reads role wires and keeps order`() {
        val roles = HelperRunner.parseTeamRoles("""{"team":["researcher","writer","reviewer"]}""")
        assertEquals(
            listOf(
                com.openminis.app.data.model.SubAgentRole.RESEARCHER,
                com.openminis.app.data.model.SubAgentRole.WRITER,
                com.openminis.app.data.model.SubAgentRole.REVIEWER,
            ),
            roles,
        )
    }

    @Test
    fun `parseTeamRoles dedupes and drops unknown values`() {
        val roles = HelperRunner.parseTeamRoles("""{"team":["coder","nope","coder"]}""")
        assertEquals(listOf(com.openminis.app.data.model.SubAgentRole.CODER), roles)
    }

    @Test
    fun `parseTeamRoles caps the team at TEAM_MAX`() {
        val roles = HelperRunner.parseTeamRoles("""{"team":["general","researcher","writer","reviewer","coder"]}""")
        assertEquals(HelperRunner.TEAM_MAX, roles.size)
    }

    @Test
    fun `parseTeamRoles without a team array is not a team run`() {
        assertTrue(HelperRunner.parseTeamRoles("""{"task":"x"}""").isEmpty())
        assertTrue(HelperRunner.parseTeamRoles("not json").isEmpty())
    }

    @Test
    fun `newTeamRunId is prefixed and unique`() {
        val a = HelperRunner.newTeamRunId()
        val b = HelperRunner.newTeamRunId()
        assertTrue(a.startsWith("team-"))
        assertTrue(b.startsWith("team-"))
        assertFalse(a == b)
    }

    @Test
    fun `buildTeamResultJson embeds member payloads and reports completion`() {
        val r1 = HelperRunner.resultJson(
            "completed", "first answer", "m", HelperModelTier.PRIMARY, "primary",
            2, 3000, "C1", "J1",
            teamRunId = "team-1", deliberationRound = 1,
        )
        val r2 = HelperRunner.resultJson(
            "completed", "revised answer", "m", HelperModelTier.PRIMARY, "primary",
            1, 1500, "C1", "J2",
            teamRunId = "team-1", deliberationRound = 2,
        )
        val json = JSONObject(HelperRunner.buildTeamResultJson("team-1", listOf(r1 to r2)))
        assertTrue(json.getBoolean("ok"))
        assertEquals("completed", json.getString("status"))
        assertEquals("team-1", json.getString("team_run_id"))
        val member = json.getJSONArray("members").getJSONObject(0)
        assertEquals("first answer", member.getJSONObject("round1").getString("result"))
        assertEquals("revised answer", member.getJSONObject("round2").getString("result"))
        assertTrue(json.getString("instruction").contains("Synthesize"))
    }

    @Test
    fun `buildTeamResultJson with only round 1 omits round 2`() {
        val r1 = HelperRunner.resultJson(
            "completed", "only answer", "m", HelperModelTier.PRIMARY, "primary",
            2, 3000, "C1", "J1",
            teamRunId = "team-1", deliberationRound = 1,
        )
        val json = JSONObject(HelperRunner.buildTeamResultJson("team-1", listOf(r1 to "")))
        val member = json.getJSONArray("members").getJSONObject(0)
        assertTrue(member.has("round1"))
        assertFalse(member.has("round2"))
    }

    @Test
    fun `buildTeamResultJson with no completed member is not ok`() {
        val r1 = HelperRunner.resultJson(
            "failed", "", "m", HelperModelTier.PRIMARY, "primary",
            0, 1000, "C1", "J1",
            teamRunId = "team-1", deliberationRound = 1,
        )
        val json = JSONObject(HelperRunner.buildTeamResultJson("team-1", listOf(r1 to "")))
        assertFalse(json.getBoolean("ok"))
        assertEquals("failed", json.getString("status"))
    }

    @Test
    fun `teamProgressJson names the round and the running members`() {
        val json = JSONObject(HelperRunner.teamProgressJson("team-1", "t", 2, 1, 3, 5000))
        assertEquals("running", json.getString("status"))
        assertEquals("team-1", json.getString("team_run_id"))
        assertEquals(2, json.getInt("deliberation_round"))
        assertEquals(1, json.getInt("members_running"))
        assertEquals(3, json.getInt("members_total"))
    }
}
