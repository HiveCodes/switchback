import Foundation

/// One GPS fix of a recorded hike. Mirrors `TrackPoint` in the Android model.
public struct TrackPoint: Codable, Hashable {
    public let lat: Double
    public let lng: Double
    public var elevationMeters: Double?
    public let timeMillis: Int64
    public var accuracyMeters: Double?

    public init(lat: Double, lng: Double, elevationMeters: Double? = nil, timeMillis: Int64, accuracyMeters: Double? = nil) {
        self.lat = lat; self.lng = lng; self.elevationMeters = elevationMeters
        self.timeMillis = timeMillis; self.accuracyMeters = accuracyMeters
    }

    public var coordinate: Coordinate { Coordinate(lat: lat, lng: lng) }
}

/// A finished hike the user recorded. Mirrors `RecordedHike` in the Android model.
public struct RecordedHike: Codable, Identifiable, Hashable {
    public let id: String
    public var name: String
    public var trailId: String?
    public let startedAtMillis: Int64
    public let endedAtMillis: Int64
    public let movingMillis: Int64
    public let distanceMeters: Double
    public let elevationGainMeters: Double
    public let points: [TrackPoint]

    public init(id: String, name: String, trailId: String?, startedAtMillis: Int64, endedAtMillis: Int64,
                movingMillis: Int64, distanceMeters: Double, elevationGainMeters: Double, points: [TrackPoint]) {
        self.id = id; self.name = name; self.trailId = trailId
        self.startedAtMillis = startedAtMillis; self.endedAtMillis = endedAtMillis
        self.movingMillis = movingMillis; self.distanceMeters = distanceMeters
        self.elevationGainMeters = elevationGainMeters; self.points = points
    }

    public var startedAt: Date { Date(timeIntervalSince1970: Double(startedAtMillis) / 1000) }
}

public enum Units { case metric, imperial }
