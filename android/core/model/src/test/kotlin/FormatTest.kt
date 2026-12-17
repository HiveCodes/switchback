import app.switchback.core.model.Format
import app.switchback.core.model.Units
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test fun metricDistance() {
        assertEquals("850 m", Format.distance(850.0, Units.METRIC))
        assertEquals("12.4 km", Format.distance(12_400.0, Units.METRIC))
    }

    @Test fun imperialDistance() = assertEquals("1.0 mi", Format.distance(1609.344, Units.IMPERIAL))

    @Test fun durations() {
        assertEquals("45 min", Format.duration(45))
        assertEquals("2 h", Format.duration(120))
        assertEquals("1 h 5 min", Format.duration(65))
        assertEquals("1:01:05", Format.durationMillis(3_665_000))
    }
}
