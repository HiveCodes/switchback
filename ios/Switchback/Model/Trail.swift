import Foundation

/// A WGS84 coordinate. Mirrors `LatLng` in the Android model.
struct Coordinate: Codable, Hashable {
    let lat: Double
    let lng: Double
}

enum Difficulty: String, Codable, CaseIterable, Identifiable, Hashable {
    case easy, moderate, hard
    var id: String { rawValue }
    var label: String { rawValue.capitalized }
}

enum RouteType: String, Codable, CaseIterable, Identifiable, Hashable {
    case loop
    case outAndBack = "out_and_back"
    case pointToPoint = "point_to_point"
    var id: String { rawValue }
    var label: String {
        switch self {
        case .loop: return "Loop"
        case .outAndBack: return "Out and back"
        case .pointToPoint: return "Point to point"
        }
    }
    var symbol: String {
        switch self {
        case .loop: return "arrow.triangle.2.circlepath"
        case .outAndBack: return "arrow.left.arrow.right"
        case .pointToPoint: return "arrow.right"
        }
    }
}

struct ElevationSample: Codable, Hashable {
    let distanceMeters: Double
    let elevationMeters: Double
}

/// A trail as shipped in `data/bundle/trails.json`. Shape documented in `data/SCHEMA.md`.
struct Trail: Codable, Identifiable, Hashable {
    let id: String
    let name: String
    let region: String
    let summary: String
    let difficulty: Difficulty
    let routeType: RouteType
    let lengthMeters: Double
    let elevationGainMeters: Double
    let minElevationMeters: Double
    let maxElevationMeters: Double
    let estimatedMinutes: Int
    let trailhead: Coordinate
    let path: [Coordinate]
    let elevationProfile: [ElevationSample]
    let tags: [String]
    let source: String

    init(id: String, name: String, region: String = "", summary: String = "",
         difficulty: Difficulty = .easy, routeType: RouteType = .loop,
         lengthMeters: Double, elevationGainMeters: Double = 0,
         minElevationMeters: Double = 0, maxElevationMeters: Double = 0,
         estimatedMinutes: Int = 0, trailhead: Coordinate,
         path: [Coordinate] = [], elevationProfile: [ElevationSample] = [],
         tags: [String] = [], source: String = "") {
        self.id = id; self.name = name; self.region = region; self.summary = summary
        self.difficulty = difficulty; self.routeType = routeType
        self.lengthMeters = lengthMeters; self.elevationGainMeters = elevationGainMeters
        self.minElevationMeters = minElevationMeters; self.maxElevationMeters = maxElevationMeters
        self.estimatedMinutes = estimatedMinutes; self.trailhead = trailhead
        self.path = path; self.elevationProfile = elevationProfile
        self.tags = tags; self.source = source
    }

    // Unknown fields are ignored; `tags` and `source` are optional, like in the Android model.
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        name = try c.decode(String.self, forKey: .name)
        region = try c.decode(String.self, forKey: .region)
        summary = try c.decode(String.self, forKey: .summary)
        difficulty = try c.decode(Difficulty.self, forKey: .difficulty)
        routeType = try c.decode(RouteType.self, forKey: .routeType)
        lengthMeters = try c.decode(Double.self, forKey: .lengthMeters)
        elevationGainMeters = try c.decode(Double.self, forKey: .elevationGainMeters)
        minElevationMeters = try c.decode(Double.self, forKey: .minElevationMeters)
        maxElevationMeters = try c.decode(Double.self, forKey: .maxElevationMeters)
        estimatedMinutes = try c.decode(Int.self, forKey: .estimatedMinutes)
        trailhead = try c.decode(Coordinate.self, forKey: .trailhead)
        path = try c.decode([Coordinate].self, forKey: .path)
        elevationProfile = try c.decode([ElevationSample].self, forKey: .elevationProfile)
        tags = try c.decodeIfPresent([String].self, forKey: .tags) ?? []
        source = try c.decodeIfPresent(String.self, forKey: .source) ?? ""
    }
}

struct TrailDataset: Codable {
    let version: Int
    let attribution: String
    let trails: [Trail]
}
