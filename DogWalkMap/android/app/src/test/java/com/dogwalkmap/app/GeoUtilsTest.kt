package com.dogwalkmap.app

import com.dogwalkmap.app.location.GeoUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class GeoUtilsTest {
    @Test fun zeroDistanceForSamePoint() {
        assertEquals(0.0, GeoUtils.distanceMeters(46.87, -113.99, 46.87, -113.99), 1e-9)
    }

    @Test fun oneDegreeOfLatitudeIsAbout111Km() {
        assertEquals(111_195.0, GeoUtils.distanceMeters(46.0, -114.0, 47.0, -114.0), 50.0)
    }

    @Test fun pathLengthSumsSegments() {
        val pts = listOf(46.0 to -114.0, 46.001 to -114.0, 46.002 to -114.0)
        val single = GeoUtils.distanceMeters(46.0, -114.0, 46.002, -114.0)
        assertEquals(single, GeoUtils.pathLengthMeters(pts), 0.01)
    }

    @Test fun formatsDistanceAndDuration() {
        assertEquals("1.00 mi", GeoUtils.formatDistance(1609.344, imperial = true))
        assertEquals("2.50 km", GeoUtils.formatDistance(2500.0, imperial = false))
        assertEquals("5:07", GeoUtils.formatDuration(307_000))
        assertEquals("1:00:05", GeoUtils.formatDuration(3_605_000))
    }
}
