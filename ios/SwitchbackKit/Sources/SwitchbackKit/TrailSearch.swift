import Foundation

public enum TrailSort: String, CaseIterable, Identifiable {
    case relevance, nearby, length, elevationGain, name
    public var id: String { rawValue }
    public var label: String {
        switch self {
        case .relevance: return "Best match"
        case .nearby: return "Nearest"
        case .length: return "Longest"
        case .elevationGain: return "Most climbing"
        case .name: return "Name"
        }
    }
}

/// A trail search. Empty sets and nil bounds mean "no constraint".
public struct TrailFilter: Equatable {
    public var query: String = ""
    public var difficulties: Set<Difficulty> = []
    public var routeTypes: Set<RouteType> = []
    public var minLengthMeters: Double?
    public var maxLengthMeters: Double?
    public var maxElevationGainMeters: Double?
    public var tags: Set<String> = []
    public var radiusMeters: Double?
    public var sort: TrailSort = .relevance

    public init(query: String = "", difficulties: Set<Difficulty> = [], routeTypes: Set<RouteType> = [],
                minLengthMeters: Double? = nil, maxLengthMeters: Double? = nil,
                maxElevationGainMeters: Double? = nil, tags: Set<String> = [],
                radiusMeters: Double? = nil, sort: TrailSort = .relevance) {
        self.query = query; self.difficulties = difficulties; self.routeTypes = routeTypes
        self.minLengthMeters = minLengthMeters; self.maxLengthMeters = maxLengthMeters
        self.maxElevationGainMeters = maxElevationGainMeters; self.tags = tags
        self.radiusMeters = radiusMeters; self.sort = sort
    }

    /// Number of constraints beyond the text query and sort, for the filter badge.
    public var activeCount: Int {
        var n = 0
        if !difficulties.isEmpty { n += 1 }
        if !routeTypes.isEmpty { n += 1 }
        if minLengthMeters != nil || maxLengthMeters != nil { n += 1 }
        if maxElevationGainMeters != nil { n += 1 }
        if !tags.isEmpty { n += 1 }
        if radiusMeters != nil { n += 1 }
        return n
    }
}

public struct TrailResult: Identifiable, Hashable {
    public let trail: Trail
    public init(trail: Trail, distanceMeters: Double?) { self.trail = trail; self.distanceMeters = distanceMeters }

    /// Metres from the user's location to the trailhead, when a location was given.
    public let distanceMeters: Double?
    public var id: String { trail.id }
}

public enum TrailSearch {
    /// Filters and sorts `trails`. When `near` is given, results carry a distance.
    public static func run(_ trails: [Trail], filter: TrailFilter, near: Coordinate? = nil) -> [TrailResult] {
        let tokens = filter.query
            .lowercased()
            .split(whereSeparator: { !$0.isLetter && !$0.isNumber })
            .map(String.init)

        var scored: [(result: TrailResult, score: Int, index: Int)] = []
        for (index, trail) in trails.enumerated() {
            if !filter.difficulties.isEmpty && !filter.difficulties.contains(trail.difficulty) { continue }
            if !filter.routeTypes.isEmpty && !filter.routeTypes.contains(trail.routeType) { continue }
            if let min = filter.minLengthMeters, trail.lengthMeters < min { continue }
            if let max = filter.maxLengthMeters, trail.lengthMeters > max { continue }
            if let gain = filter.maxElevationGainMeters, trail.elevationGainMeters > gain { continue }
            if !filter.tags.isEmpty && !filter.tags.isSubset(of: Set(trail.tags)) { continue }

            let distance = near.map { Geo.distance($0, trail.trailhead) }
            if let radius = filter.radiusMeters, let d = distance, d > radius { continue }

            guard let score = relevance(of: trail, tokens: tokens) else { continue }
            scored.append((TrailResult(trail: trail, distanceMeters: distance), score, index))
        }

        switch filter.sort {
        case .relevance:
            scored.sort { $0.score != $1.score ? $0.score > $1.score : $0.index < $1.index }
        case .nearby:
            scored.sort {
                switch ($0.result.distanceMeters, $1.result.distanceMeters) {
                case let (a?, b?): return a < b
                case (_?, nil): return true
                case (nil, _?): return false
                default: return $0.index < $1.index
                }
            }
        case .length:
            scored.sort { $0.result.trail.lengthMeters > $1.result.trail.lengthMeters }
        case .elevationGain:
            scored.sort { $0.result.trail.elevationGainMeters > $1.result.trail.elevationGainMeters }
        case .name:
            scored.sort { $0.result.trail.name.localizedCaseInsensitiveCompare($1.result.trail.name) == .orderedAscending }
        }
        return scored.map(\.result)
    }

    /// nil when some token matches nothing; otherwise a score (name hits weigh most).
    private static func relevance(of trail: Trail, tokens: [String]) -> Int? {
        if tokens.isEmpty { return 0 }
        let name = trail.name.lowercased()
        let region = trail.region.lowercased()
        let summary = trail.summary.lowercased()
        let tags = trail.tags.map { $0.lowercased() }
        var total = 0
        for token in tokens {
            var s = 0
            if name.contains(token) { s += 10 }
            if region.contains(token) { s += 4 }
            if tags.contains(where: { $0.contains(token) }) { s += 3 }
            if summary.contains(token) { s += 1 }
            if s == 0 { return nil }
            total += s
        }
        return total
    }
}
