package com.henrrygarcia.aimana.desktop.ui

import com.henrrygarcia.aimana.core.UsageHealth
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RelaySetupCommandTest {
    @Test fun settingsSetupKeepsTheChosenFolderAndNeverSchedules() {
        val synced = Path.of("C:/Profiles/alex/OneDrive/AImana/usage-relay.json")
        assertEquals(listOf("cmd", "/c", "start", "\"AI·mana setup\"", "cmd", "/k", "C:/AImana/usage-relay.exe", "setup", "--no-schedule",
                            "--output", synced.toString()),
                     relaySetupCommand("C:/AImana/usage-relay.exe", windows = true, output = synced))
        assertEquals(listOf("x-terminal-emulator", "-e", "/usr/bin/usage-relay", "setup", "--no-schedule"),
                     relaySetupCommand("/usr/bin/usage-relay", windows = false, output = null))
    }

    @Test fun aMissingTerminalIsReportedInsteadOfIgnored() {
        assertNotNull(launchRelaySetup(listOf("aimana-no-such-terminal-for-tests", "-e", "true")))
        assertNull(launchRelaySetup(listOf("anything")) { })
    }

    @Test fun theCopiedLineQuotesPathsWithSpaces() {
        // Path.of uses the host separator (backslashes on the Windows runner).
        val output = Path.of("/home/alex/My Drive/usage-relay.json")
        assertEquals("/usr/bin/usage-relay setup --no-schedule --output \"$output\"",
                     relaySetupLine("/usr/bin/usage-relay", output))
        assertEquals("/usr/bin/usage-relay setup --no-schedule", relaySetupLine("/usr/bin/usage-relay", null))
    }

    @Test fun errorIsRedWithoutDataAndAmberBesideTheLastReading() {
        val empty = PanelRow("claude", "Claude Code", headline = null, lanes = emptyList(), message = "Network problem.")
        assertEquals(UsageHealth.CRITICAL, empty.messageHealth)
        assertEquals(UsageHealth.WARNING, empty.copy(headline = "40%").messageHealth)
    }
}
