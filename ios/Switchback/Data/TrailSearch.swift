import Foundation

enum TrailSort: String, CaseIterable, Identifiable {
    case relevance, nearby, length, elevationGain, name
    var id: String { rawValue }
    var label: String {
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
struct TrailFilter: Equatable {
    var query: String = ""
    var difficulties: Set<Difficulty> = []
    var routeTypes: Set<RouteType> = []
    var minLengthMeters: Double?
    var maxLengthMeters: Double?
    var maxElevationGainMeters: Double?
    var tags: Set<String> = []
    var radiusMeters: Double?
    var sort: TrailSort = .relevance

    /// Number of constraints beyond the text query and sort, for the filter badge.
    var activeCount: Int {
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

struct TrailResult: Identifiable, Hashable {
    let trail: Trail
    /// Metres from the user's location to the trailhead, when a location was given.
    let distanceMeters: Double?
    var id: String { trail.id }
}

enum TrailSearch {
    /// Filters and sorts `trails`. When `near` is given, results carry a distance.
    static func run(_ trails: [Trail], filter: TrailFilter, near: Coordinate? = nil) -> [TrailResult] {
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
