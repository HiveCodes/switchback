import Foundation

public enum Geo {
    public static let earthRadiusMeters = 6_371_008.8

    /// Great-circle distance in metres (haversine).
    public static func distance(_ a: Coordinate, _ b: Coordinate) -> Double {
        let p1 = a.lat * .pi / 180, p2 = b.lat * .pi / 180
        let dp = p2 - p1
        let dl = (b.lng - a.lng) * .pi / 180
        let h = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return 2 * earthRadiusMeters * asin(min(1, sqrt(h)))
    }

    /// Length of a polyline in metres.
    public static func length(of path: [Coordinate]) -> Double {
        zip(path, path.dropFirst()).reduce(0) { $0 + distance($1.0, $1.1) }
    }

    /// Point `fraction` (0...1) of the way along a polyline, by distance.
    public static func point(along path: [Coordinate], fraction: Double) -> Coordinate? {
        guard let first = path.first else { return nil }
        guard path.count > 1 else { return first }
        let target = length(of: path) * min(max(fraction, 0), 1)
        var walked = 0.0
        for (a, b) in zip(path, path.dropFirst()) {
            let d = distance(a, b)
            if walked + d >= target, d > 0 {
                let t = (target - walked) / d
                return Coordinate(lat: a.lat + (b.lat - a.lat) * t, lng: a.lng + (b.lng - a.lng) * t)
            }
            walked += d
        }
        return path.last
    }

    /// Linear interpolation of a profile at a distance along the trail.
    public static func elevation(in profile: [ElevationSample], at distance: Double) -> Double? {
        guard let first = profile.first, let last = profile.last else { return nil }
        if distance <= first.distanceMeters { return first.elevationMeters }
        if distance >= last.distanceMeters { return last.elevationMeters }
        for (a, b) in zip(profile, profile.dropFirst()) where distance <= b.distanceMeters {
            let span = b.distanceMeters - a.distanceMeters
            if span <= 0 { return b.elevationMeters }
            let t = (distance - a.distanceMeters) / span
            return a.elevationMeters + (b.elevationMeters - a.elevationMeters) * t
        }
        return last.elevationMeters
    }
}
