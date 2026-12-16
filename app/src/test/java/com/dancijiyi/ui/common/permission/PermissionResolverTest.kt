package com.dancijiyi.ui.common.permission

import org.junit.Assert.assertEquals
import org.junit.Test

class PermissionResolverTest {

    @Test
    fun granted_winsOverEverything() {
        assertEquals(
            PermissionStatus.GRANTED,
            PermissionResolver.resolve(granted = true, shouldShowRationale = true, hasAskedBefore = true),
        )
    }

    @Test
    fun firstRequest_asksDirectly() {
        assertEquals(
            PermissionStatus.REQUEST,
            PermissionResolver.resolve(granted = false, shouldShowRationale = false, hasAskedBefore = false),
        )
    }

    @Test
    fun deniedOnce_showsRationaleFirst() {
        assertEquals(
            PermissionStatus.RATIONALE,
            PermissionResolver.resolve(granted = false, shouldShowRationale = true, hasAskedBefore = true),
        )
    }

    @Test
    fun deniedWithNeverAskAgain_goesToSettings() {
        assertEquals(
            PermissionStatus.DENIED_PERMANENTLY,
            PermissionResolver.resolve(granted = false, shouldShowRationale = false, hasAskedBefore = true),
        )
    }
}