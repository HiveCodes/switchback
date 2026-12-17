import Foundation
import Observation
import SwitchbackKit

/// Bookmarked trails, kept in `UserDefaults`.
@Observable
final class SavedStore {
    private static let key = "savedTrailIDs"
    @ObservationIgnored private let defaults: UserDefaults
    private(set) var ids: [String]

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        ids = defaults.stringArray(forKey: Self.key) ?? []
    }

    func isSaved(_ id: String) -> Bool { ids.contains(id) }

    func toggle(_ id: String) {
        if let i = ids.firstIndex(of: id) { ids.remove(at: i) } else { ids.insert(id, at: 0) }
        defaults.set(ids, forKey: Self.key)
    }
}

/// Recorded hikes, stored as one JSON file in the app's Documents directory.
@Observable
final class HikeStore {
    private(set) var hikes: [RecordedHike] = []
    @ObservationIgnored private let url: URL

    init(url: URL = HikeStore.defaultURL) {
        self.url = url
        if let data = try? Data(contentsOf: url), let decoded = try? JSONDecoder().decode([RecordedHike].self, from: data) {
            hikes = decoded.sorted { $0.startedAtMillis > $1.startedAtMillis }
        }
    }

    static var defaultURL: URL {
        FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0].appendingPathComponent("hikes.json")
    }

    func add(_ hike: RecordedHike) {
        hikes.insert(hike, at: 0)
        persist()
    }

    func delete(id: String) {
        hikes.removeAll { $0.id == id }
        persist()
    }

    private func persist() {
        guard let data = try? JSONEncoder().encode(hikes) else { return }
        try? data.write(to: url, options: .atomic)
    }
}

/// Tab selection and cross-tab requests ("Start hike" on a trail opens Record).
@Observable
final class Router {
    enum Tab: Hashable { case explore, map, record, saved }
    enum SavedSection: String, CaseIterable { case saved = "Saved", history = "History" }
    var tab: Tab = .explore
    /// Which list the Saved tab shows; a newly saved hike opens History.
    var savedSection: SavedSection = .saved
    var pendingRecordingTrail: Trail?
}
