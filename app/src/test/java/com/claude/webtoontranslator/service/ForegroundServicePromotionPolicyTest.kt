package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundServicePromotionPolicyTest {
    @Test
    fun reportsSuccessWhenAndroidAcceptsForegroundPromotion() {
        var promotionCalls = 0
        var failureCalls = 0

        val promoted = ForegroundServicePromotionPolicy.promote(
            promoteForeground = { promotionCalls += 1 },
            onFailure = { failureCalls += 1 }
        )

        assertTrue(promoted)
        assertEquals(1, promotionCalls)
        assertEquals(0, failureCalls)
    }

    @Test
    fun stopsStartupAndReportsTheOriginalFailureWhenPromotionIsRejected() {
        val expectedFailure = SecurityException("Foreground-service start was rejected")
        var promotionCalls = 0
        var receivedFailure: Exception? = null

        val promoted = ForegroundServicePromotionPolicy.promote(
            promoteForeground = {
                promotionCalls += 1
                throw expectedFailure
            },
            onFailure = { receivedFailure = it }
        )

        assertFalse(promoted)
        assertEquals(1, promotionCalls)
        assertSame(expectedFailure, receivedFailure)
    }

    @Test
    fun failureHandlerCannotRethrowTheOriginalPromotionFailure() {
        var failureHandlerCalls = 0

        val promoted = ForegroundServicePromotionPolicy.promote(
            promoteForeground = { throw IllegalStateException("Promotion failed") },
            onFailure = {
                failureHandlerCalls += 1
                error("Toast or stop callback failed")
            }
        )

        assertFalse(promoted)
        assertEquals(1, failureHandlerCalls)
    }
}
