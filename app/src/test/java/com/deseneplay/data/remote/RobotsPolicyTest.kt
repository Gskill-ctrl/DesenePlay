package com.deseneplay.data.remote

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the pure robots.txt + Content-Signal evaluation in [RobotsPolicy].
 * Network behaviour is covered by fail-closed semantics, not by HTTP mocks.
 */
class RobotsPolicyTest {

    private val currentRobots = """
        User-agent: *
        Allow: /
        Content-Signal: search=yes, ai-train=no, use=reference
    """.trimIndent()

    @Test
    fun `current site policy allows the community agent`() {
        val verdict = RobotsPolicy.evaluateText(currentRobots)
        assertTrue("expected Allowed, got $verdict", verdict is RobotsPolicy.Verdict.Allowed)
    }

    @Test
    fun `training crawler groups do not inherit the wildcard agent`() {
        val robots = """
            User-agent: *
            Content-Signal: search=yes, ai-train=no, use=reference
            Allow: /

            User-agent: Amazonbot
            Disallow: /

            User-agent: GPTBot
            Disallow: /
        """.trimIndent()
        val verdict = RobotsPolicy.evaluateText(robots)
        assertTrue("expected Allowed, got $verdict", verdict is RobotsPolicy.Verdict.Allowed)
    }

    @Test
    fun `root disallow for wildcard blocks`() {
        val robots = """
            User-agent: *
            Disallow: /
        """.trimIndent()
        val verdict = RobotsPolicy.evaluateText(robots)
        assertTrue("expected Blocked, got $verdict", verdict is RobotsPolicy.Verdict.Blocked)
    }

    @Test
    fun `disallow scoped to other paths does not block catalog root`() {
        val robots = """
            User-agent: *
            Disallow: /private/
            Allow: /
        """.trimIndent()
        val verdict = RobotsPolicy.evaluateText(robots)
        assertTrue("expected Allowed, got $verdict", verdict is RobotsPolicy.Verdict.Allowed)
    }

    @Test
    fun `withdrawn search signal blocks reference use`() {
        val robots = """
            User-agent: *
            Allow: /
            Content-Signal: nosearch, ai-train=no
        """.trimIndent()
        val verdict = RobotsPolicy.evaluateText(robots)
        assertTrue("expected Blocked, got $verdict", verdict is RobotsPolicy.Verdict.Blocked)
    }

    @Test
    fun `search=no variant blocks too`() {
        val robots = """
            User-agent: *
            Content-Signal: search=no
        """.trimIndent()
        val verdict = RobotsPolicy.evaluateText(robots)
        assertTrue("expected Blocked, got $verdict", verdict is RobotsPolicy.Verdict.Blocked)
    }

    @Test
    fun `unknown directives are ignored`() {
        val robots = """
            User-agent: *
            Allow: /
            Crawl-delay: 10
            Sitemap: https://deseneplay.com/sitemap.xml
        """.trimIndent()
        val verdict = RobotsPolicy.evaluateText(robots)
        assertTrue("expected Allowed, got $verdict", verdict is RobotsPolicy.Verdict.Allowed)
    }
}
