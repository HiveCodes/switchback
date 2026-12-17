import Foundation

/// Pure processing of a recorded track: distance, noise-filtered climbing and moving time.
public struct TrackAccumulator {
    /// Fixes closer than this to the previous kept fix are treated as GPS jitter.
    public static let minStepMeters = 3.0
    /// Elevation must change by this much from the reference before it counts (hysteresis).
    public static let gainThresholdMeters = 3.0
    /// Fixes with a worse horizontal accuracy are dropped.
    public static let maxAccuracyMeters = 50.0
    /// Below this speed the walker is considered stopped.
    public static let minMovingSpeed = 0.3
    /// Gaps longer than this between kept fixes (paused, lost signal) are not moving time.
    public static let maxMovingGapMillis: Int64 = 120_000

    public private(set) var points: [TrackPoint] = []
    public private(set) var distanceMeters = 0.0
    public private(set) var gainMeters = 0.0
    public private(set) var movingMillis: Int64 = 0
    private var gainReference: Double?

    public init() {}

    public mutating func add(_ p: TrackPoint) {
        if let acc = p.accuracyMeters, acc > Self.maxAccuracyMeters { return }
        if let last = points.last {
            let d = Geo.distance(last.coordinate, p.coordinate)
            if d < Self.minStepMeters { return }
            distanceMeters += d
            let dt = p.timeMillis - last.timeMillis
            if dt > 0, dt <= Self.maxMovingGapMillis, d / (Double(dt) / 1000) >= Self.minMovingSpeed {
                movingMillis += dt
            }
        }
        if let e = p.elevationMeters {
            if let ref = gainReference {
                let delta = e - ref
                if delta >= Self.gainThresholdMeters {
                    gainMeters += delta
                    gainReference = e
                } else if delta <= -Self.gainThresholdMeters {
                    gainReference = e
                }
            } else {
                gainReference = e
            }
        }
        points.append(p)
    }

    /// Convenience: process a whole track at once.
    public static func process(_ points: [TrackPoint]) -> TrackAccumulator {
        var acc = TrackAccumulator()
        for p in points { acc.add(p) }
        return acc
    }
}
