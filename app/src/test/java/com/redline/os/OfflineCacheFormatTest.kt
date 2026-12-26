package com.redline.os

import com.redline.os.feature.navigation.OfflineRouteTileCache
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineCacheFormatTest {

    @Test
    fun formatBytes_handlesBytesKbMbAndGb() {
        assertEquals("0 B", OfflineRouteTileCache.formatBytes(-10L))
        assertEquals("512 B", OfflineRouteTileCache.formatBytes(512L))
        assertEquals("1.5 KB", OfflineRouteTileCache.formatBytes(1536L))
        assertEquals("12.0 MB", OfflineRouteTileCache.formatBytes(12L * 1024L * 1024L))
        assertEquals("1.50 GB", OfflineRouteTileCache.formatBytes((1.5 * 1024 * 1024 * 1024).toLong()))
    }
}
