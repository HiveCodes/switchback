import Foundation
import Observation

/// Loads the bundled dataset (`trails.json`, the same file the Android app ships).
@Observable
final class TrailStore {
    private(set) var trails: [Trail] = []
    private(set) var attribution: String = ""
    private(set) var loadError: String?

    init(bundle: Bundle = .main) {
        do {
            guard let url = bundle.url(forResource: "trails", withExtension: "json") else {
                throw CocoaError(.fileNoSuchFile)
            }
            let dataset = try JSONDecoder().decode(TrailDataset.self, from: Data(contentsOf: url))
            trails = dataset.trails
            attribution = dataset.attribution
        } catch {
            loadError = "Could not load the trail dataset: \(error.localizedDescription)"
        }
    }

    init(trails: [Trail], attribution: String = "") {
        self.trails = trails
        self.attribution = attribution
    }

    func trail(id: String) -> Trail? { trails.first { $0.id == id } }

    func results(for filter: TrailFilter, near: Coordinate? = nil) -> [TrailResult] {
        TrailSearch.run(trails, filter: filter, near: near)
    }

    /// All tags present in the dataset, most common first.
    var allTags: [String] {
        let counts = trails.flatMap(\.tags).reduce(into: [String: Int]()) { $0[$1, default: 0] += 1 }
        return counts.sorted { $0.value != $1.value ? $0.value > $1.value : $0.key < $1.key }.map(\.key)
    }

    var maxLengthMeters: Double { trails.map(\.lengthMeters).max() ?? 0 }
    var maxGainMeters: Double { trails.map(\.elevationGainMeters).max() ?? 0 }
}
