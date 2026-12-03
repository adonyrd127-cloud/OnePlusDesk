package com.oneplusdesk.app.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresentationSurfacePlannerTest {

    private fun monitor(
        id: Int,
        name: String,
        supportsNative: Boolean = false,
        supportsThirdParty: Boolean = false
    ) = ExternalDisplayInfo(
        displayId = id,
        name = name,
        widthPx = 1920,
        heightPx = 1080,
        refreshRate = 60f,
        densityDpi = 160,
        isPresentation = true,
        supportsNativeActivities = supportsNative,
        displayFlags = 0x808b,
        isSecure = true,
        supportsThirdPartyLaunch = supportsThirdParty
    )

    @Test
    fun initialTwoMonitorConnection_assignsFirstRankedAsPrimaryAndSecondAsCompanion() {
        val dell = monitor(21, "DELL SE2416H")
        val hp = monitor(22, "HP P242va")

        val plan = PresentationSurfacePlanner.planSync(
            displays = listOf(dell, hp),
            hostDisplayId = 0,
            primaryExternalFullDesktop = true,
            existingSurfaces = emptyMap()
        )

        assertEquals(21, plan.primaryDisplayId)
        assertTrue(plan.dismissIds.isEmpty())
        assertEquals(2, plan.createSpecs.size)
        assertEquals(21, plan.createSpecs[0].displayInfo.displayId)
        assertFalse(plan.createSpecs[0].isSecondaryCompanion)
        assertEquals(22, plan.createSpecs[1].displayInfo.displayId)
        assertTrue(plan.createSpecs[1].isSecondaryCompanion)
    }

    @Test
    fun primaryDisconnect_promotesRemainingSecondaryMonitorToPrimary() {
        val hp = monitor(22, "HP P242va")
        val existing = mapOf(
            21 to ExistingSurfaceState(displayId = 21, isSecondaryCompanion = false, isShowing = true),
            22 to ExistingSurfaceState(displayId = 22, isSecondaryCompanion = true, isShowing = true)
        )

        val plan = PresentationSurfacePlanner.planSync(
            displays = listOf(hp),
            hostDisplayId = 0,
            primaryExternalFullDesktop = true,
            existingSurfaces = existing
        )

        assertEquals(22, plan.primaryDisplayId)
        assertEquals(listOf(21, 22), plan.dismissIds)
        assertEquals(1, plan.createSpecs.size)
        assertEquals(22, plan.createSpecs[0].displayInfo.displayId)
        assertFalse(plan.createSpecs[0].isSecondaryCompanion)
    }

    @Test
    fun higherRankedMonitorConnects_demotesPreviousPrimaryAndCreatesNewPrimary() {
        val dellBlocked = monitor(21, "DELL SE2416H", supportsNative = false, supportsThirdParty = false)
        val hpEligible = monitor(22, "HP P242va", supportsNative = true, supportsThirdParty = true)
        val existing = mapOf(
            21 to ExistingSurfaceState(displayId = 21, isSecondaryCompanion = false, isShowing = true)
        )

        val plan = PresentationSurfacePlanner.planSync(
            displays = listOf(dellBlocked, hpEligible),
            hostDisplayId = 0,
            primaryExternalFullDesktop = true,
            existingSurfaces = existing
        )

        assertEquals(22, plan.primaryDisplayId)
        assertEquals(listOf(21), plan.dismissIds)
        assertEquals(2, plan.createSpecs.size)
        assertEquals(22, plan.createSpecs[0].displayInfo.displayId)
        assertFalse(plan.createSpecs[0].isSecondaryCompanion)
        assertEquals(21, plan.createSpecs[1].displayInfo.displayId)
        assertTrue(plan.createSpecs[1].isSecondaryCompanion)
    }

    @Test
    fun idempotentSync_producesNoDismissalsOrCreationsWhenRolesAndVisibilityUnchanged() {
        val dell = monitor(21, "DELL SE2416H")
        val hp = monitor(22, "HP P242va")
        val existing = mapOf(
            21 to ExistingSurfaceState(displayId = 21, isSecondaryCompanion = false, isShowing = true),
            22 to ExistingSurfaceState(displayId = 22, isSecondaryCompanion = true, isShowing = true)
        )

        val plan = PresentationSurfacePlanner.planSync(
            displays = listOf(dell, hp),
            hostDisplayId = 0,
            primaryExternalFullDesktop = true,
            existingSurfaces = existing
        )

        assertEquals(21, plan.primaryDisplayId)
        assertTrue(plan.dismissIds.isEmpty())
        assertTrue(plan.createSpecs.isEmpty())
    }

    @Test
    fun nonShowingSurface_isDismissedAndRecreated() {
        val dell = monitor(21, "DELL SE2416H")
        val existing = mapOf(
            21 to ExistingSurfaceState(displayId = 21, isSecondaryCompanion = false, isShowing = false)
        )

        val plan = PresentationSurfacePlanner.planSync(
            displays = listOf(dell),
            hostDisplayId = 0,
            primaryExternalFullDesktop = true,
            existingSurfaces = existing
        )

        assertEquals(21, plan.primaryDisplayId)
        assertEquals(listOf(21), plan.dismissIds)
        assertEquals(1, plan.createSpecs.size)
        assertFalse(plan.createSpecs[0].isSecondaryCompanion)
    }

    @Test
    fun lastMonitorDisconnects_clearsPrimaryAndDismissesAll() {
        val existing = mapOf(
            22 to ExistingSurfaceState(displayId = 22, isSecondaryCompanion = false, isShowing = true)
        )

        val plan = PresentationSurfacePlanner.planSync(
            displays = emptyList(),
            hostDisplayId = 0,
            primaryExternalFullDesktop = true,
            existingSurfaces = existing
        )

        assertNull(plan.primaryDisplayId)
        assertEquals(listOf(22), plan.dismissIds)
        assertTrue(plan.createSpecs.isEmpty())
    }

    @Test
    fun desktopActivityMode_excludesHostDisplayAndMarksAllOthersSecondary() {
        val host = monitor(21, "DELL SE2416H", supportsNative = true, supportsThirdParty = false)
        val extra = monitor(22, "HP P242va")

        val plan = PresentationSurfacePlanner.planSync(
            displays = listOf(host, extra),
            hostDisplayId = 21,
            primaryExternalFullDesktop = false,
            existingSurfaces = emptyMap()
        )

        assertNull(plan.primaryDisplayId)
        assertTrue(plan.dismissIds.isEmpty())
        assertEquals(1, plan.createSpecs.size)
        assertEquals(22, plan.createSpecs[0].displayInfo.displayId)
        assertTrue(plan.createSpecs[0].isSecondaryCompanion)
    }
}
