package com.zachvlat.instakitty

import com.zachvlat.instakitty.data.remote.ApiResult
import com.zachvlat.instakitty.data.remote.isRateLimited
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RateLimitTest {

    @Test
    fun detectsRateLimitErrors() {
        assertTrue(ApiResult.Error("http_503", "Service Unavailable").isRateLimited())
        assertTrue(ApiResult.Error("ratelimit", "Slow down").isRateLimited())
        assertTrue(ApiResult.Error("http_500", "rate exceeded").isRateLimited())
    }

    @Test
    fun ignoresOtherErrors() {
        assertFalse(ApiResult.Error("http_404", "Not found").isRateLimited())
        assertFalse(ApiResult.Error("parse_error", "Bad JSON").isRateLimited())
    }
}
