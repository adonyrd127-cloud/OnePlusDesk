package com.oneplusdesk.app.display

data class ExistingSurfaceState(
    val displayId: Int,
    val isSecondaryCompanion: Boolean,
    val isShowing: Boolean
)

data class SurfaceCreateSpec(
    val displayInfo: ExternalDisplayInfo,
    val isSecondaryCompanion: Boolean
)

data class SurfaceSyncPlan(
    val primaryDisplayId: Int?,
    val dismissIds: List<Int>,
    val createSpecs: List<SurfaceCreateSpec>
)

object PresentationSurfacePlanner {

    fun planSync(
        displays: List<ExternalDisplayInfo>,
        hostDisplayId: Int,
        primaryExternalFullDesktop: Boolean,
        existingSurfaces: Map<Int, ExistingSurfaceState>
    ): SurfaceSyncPlan {
        val ranked = DisplayRanking.rankExternalDisplays(
            displays.filter { it.displayId != hostDisplayId }
        )
        val targetIds = ranked.map { it.displayId }.toSet()
        val desiredPrimaryId = if (primaryExternalFullDesktop) {
            ranked.firstOrNull()?.displayId
        } else {
            null
        }

        val dismissIds = buildList {
            for (existingId in existingSurfaces.keys) {
                if (existingId !in targetIds) {
                    add(existingId)
                }
            }
            for (info in ranked) {
                val existing = existingSurfaces[info.displayId] ?: continue
                val desiredSecondary = info.displayId != desiredPrimaryId
                if (!existing.isShowing || existing.isSecondaryCompanion != desiredSecondary) {
                    add(info.displayId)
                }
            }
        }

        val dismissSet = dismissIds.toSet()
        val createSpecs = buildList {
            for (info in ranked) {
                val desiredSecondary = info.displayId != desiredPrimaryId
                val existing = existingSurfaces[info.displayId]
                if (existing == null || info.displayId in dismissSet) {
                    add(
                        SurfaceCreateSpec(
                            displayInfo = info,
                            isSecondaryCompanion = desiredSecondary
                        )
                    )
                }
            }
        }

        return SurfaceSyncPlan(
            primaryDisplayId = desiredPrimaryId,
            dismissIds = dismissIds,
            createSpecs = createSpecs
        )
    }
}
