import Foundation

/// A WGS84 coordinate. Mirrors `LatLng` in the Android model.
public struct Coordinate: Codable, Hashable {
    public let lat: Double
    public let lng: Double
    public init(lat: Double, lng: Double) { self.lat = lat; self.lng = lng }
}

public enum Difficulty: String, Codable, CaseIterable, Identifiable, Hashable {
    case easy, moderate, hard
    public var id: String { rawValue }
    public var label: String { rawValue.capitalized }
}

public enum RouteType: String, Codable, CaseIterable, Identifiable, Hashable {
    case loop
    case outAndBack = "out_and_back"
    case pointToPoint = "point_to_point"
    public var id: String { rawValue }
    public var label: String {
        switch self {
        case .loop: return "Loop"
        case .outAndBack: return "Out and back"
        case .pointToPoint: return "Point to point"
        }
    }
    public var symbol: String {
        switch self {
        case .loop: return "arrow.triangle.2.circlepath"
        case .outAndBack: return "arrow.left.arrow.right"
        case .pointToPoint: return "arrow.right"
        }
    }
}

public struct ElevationSample: Codable, Hashable {
    public let distanceMeters: Double
    public let elevationMeters: Double
    public init(distanceMeters: Double, elevationMeters: Double) {
        self.distanceMeters = distanceMeters; self.elevationMeters = elevationMeters
    }
}

/// A trail as shipped in `data/bundle/trails.json`. Shape documented in `data/SCHEMA.md`.
public struct Trail: Codable, Identifiable, Hashable {
    public let id: String
    public let name: String
    public let region: String
    public let summary: String
    public let difficulty: Difficulty
    public let routeType: RouteType
    public let lengthMeters: Double
    public let elevationGainMeters: Double
    public let minElevationMeters: Double
    public let maxElevationMeters: Double
    public let estimatedMinutes: Int
    public let trailhead: Coordinate
    public let path: [Coordinate]
    public let elevationProfile: [ElevationSample]
    public let tags: [String]
    public let source: String

    public init(id: String, name: String, region: String = "", summary: String = "",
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
    public init(from decoder: Decoder) throws {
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

public struct TrailDataset: Codable {
    public let version: Int
    public let attribution: String
    public let trails: [Trail]

    public init(version: Int, attribution: String, trails: [Trail]) {
        self.version = version; self.attribution = attribution; self.trails = trails
    }

    /// Decodes the bundled dataset. Unknown fields are ignored.
    public static func decode(from data: Data) throws -> TrailDataset {
        try JSONDecoder().decode(TrailDataset.self, from: data)
    }

    public static func load(from url: URL) throws -> TrailDataset {
        try decode(from: Data(contentsOf: url))
    }
}
