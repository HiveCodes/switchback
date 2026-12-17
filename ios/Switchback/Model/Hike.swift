import Foundation

/// One GPS fix of a recorded hike. Mirrors `TrackPoint` in the Android model.
struct TrackPoint: Codable, Hashable {
    let lat: Double
    let lng: Double
    var elevationMeters: Double?
    let timeMillis: Int64
    var accuracyMeters: Double?

    var coordinate: Coordinate { Coordinate(lat: lat, lng: lng) }
}

/// A finished hike the user recorded. Mirrors `RecordedHike` in the Android model.
struct RecordedHike: Codable, Identifiable, Hashable {
    let id: String
    var name: String
    var trailId: String?
    let startedAtMillis: Int64
    let endedAtMillis: Int64
    let movingMillis: Int64
    let distanceMeters: Double
    let elevationGainMeters: Double
    let points: [TrackPoint]

    var startedAt: Date { Date(timeIntervalSince1970: Double(startedAtMillis) / 1000) }
}

enum Units { case metric, imperial }
