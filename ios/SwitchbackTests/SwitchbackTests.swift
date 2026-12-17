import SwitchbackKit
import XCTest
@testable import Switchback

/// App-level tests. Search, filters, distance maths, formatting and track processing are tested in
/// the SwitchbackKit package (`swift test` in ios/SwitchbackKit).
final class AppStoreTests: XCTestCase {
    func testBundledDatasetLoadsFromAppBundle() {
        let store = TrailStore(bundle: Bundle(for: TrailStore.self))
        XCTAssertNil(store.loadError)
        XCTAssertFalse(store.trails.isEmpty)
    }

    func testSavedStoreToggles() {
        let defaults = UserDefaults(suiteName: "SwitchbackTests-\(UUID().uuidString)")!
        let saved = SavedStore(defaults: defaults)
        saved.toggle("x")
        XCTAssertTrue(saved.isSaved("x"))
        XCTAssertTrue(SavedStore(defaults: defaults).isSaved("x"))
        saved.toggle("x")
        XCTAssertFalse(saved.isSaved("x"))
    }

    func testHikeStoreRoundTrips() {
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("hikes-\(UUID().uuidString).json")
        let hike = RecordedHike(id: "h1", name: "Test", trailId: nil, startedAtMillis: 1000, endedAtMillis: 2000,
                                movingMillis: 900, distanceMeters: 1234, elevationGainMeters: 56, points: [])
        HikeStore(url: url).add(hike)
        XCTAssertEqual(HikeStore(url: url).hikes, [hike])
    }
}
