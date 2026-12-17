import Foundation

/// Display formatting. Mirrors `Format.kt` so both apps show numbers the same way.
public enum Format {
    private static let metersPerMile = 1609.344
    private static let feetPerMeter = 3.28084

    public static func distance(_ meters: Double, units: Units = .metric) -> String {
        switch units {
        case .metric:
            return meters < 1000 ? "\(Int(meters.rounded())) m" : String(format: "%.1f km", locale: Locale(identifier: "en_US_POSIX"), meters / 1000)
        case .imperial:
            return String(format: "%.1f mi", locale: Locale(identifier: "en_US_POSIX"), meters / metersPerMile)
        }
    }

    public static func elevation(_ meters: Double, units: Units = .metric) -> String {
        switch units {
        case .metric: return "\(Int(meters.rounded())) m"
        case .imperial: return "\(Int((meters * feetPerMeter).rounded())) ft"
        }
    }

    public static func duration(minutes: Int) -> String {
        let h = minutes / 60, m = minutes % 60
        if h == 0 { return "\(m) min" }
        if m == 0 { return "\(h) h" }
        return "\(h) h \(m) min"
    }

    public static func duration(millis: Int64) -> String {
        let total = millis / 1000
        let h = total / 3600, m = (total % 3600) / 60, s = total % 60
        return h > 0 ? String(format: "%lld:%02lld:%02lld", h, m, s) : String(format: "%lld:%02lld", m, s)
    }
}
