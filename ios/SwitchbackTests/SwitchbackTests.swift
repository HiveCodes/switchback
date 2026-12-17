import XCTest
@testable import Switchback

private func trail(_ id: String, name: String, region: String = "Test Region", difficulty: Difficulty = .easy,
                   route: RouteType = .loop, length: Double = 5000, gain: Double = 100,
                   at: Coordinate = Coordinate(lat: 37.0, lng: -122.0), tags: [String] = []) -> Trail {
    Trail(id: id, name: name, region: region, summary: "A walk.", difficulty: difficulty, routeType: route,
          lengthMeters: length, elevationGainMeters: gain, trailhead: at, tags: tags)
}

final class TrailSearchTests: XCTestCase {
    let trails = [
        trail("a", name: "Cedar Ridge", difficulty: .easy, route: .loop, length: 3000, gain: 80, tags: ["forest"]),
        trail("b", name: "Granite Summit", region: "High Country", difficulty: .hard, route: .outAndBack, length: 14000, gain: 900, tags: ["summit", "views"]),
        trail("c", name: "Lakeshore Path", difficulty: .moderate, route: .pointToPoint, length: 8000, gain: 200, tags: ["lake"]),
    ]

    func testEmptyFilterReturnsEverythingInOrder() {
        XCTAssertEqual(TrailSearch.run(trails, filter: TrailFilter()).map(\.trail.id), ["a", "b", "c"])
    }

    func testQueryMatchesNameRegionAndTags() {
        XCTAssertEqual(TrailSearch.run(trails, filter: TrailFilter(query: "granite")).map(\.trail.id), ["b"])
        XCTAssertEqual(TrailSearch.run(trails, filter: TrailFilter(query: "high country")).map(\.trail.id), ["b"])
        XCTAssertEqual(TrailSearch.run(trails, filter: TrailFilter(query: "lake")).map(\.trail.id), ["c"])
        XCTAssertTrue(TrailSearch.run(trails, filter: TrailFilter(query: "nonsense")).isEmpty)
    }

    func testDifficultyAndRouteTypeFilters() {
        XCTAssertEqual(TrailSearch.run(trails, filter: TrailFilter(difficulties: [.hard, .moderate])).map(\.trail.id), ["b", "c"])
        XCTAssertEqual(TrailSearch.run(trails, filter: TrailFilter(routeTypes: [.loop])).map(\.trail.id), ["a"])
    }

    func testLengthAndGainBounds() {
        XCTAssertEqual(TrailSearch.run(trails, filter: TrailFilter(minLengthMeters: 5000, maxLengthMeters: 10000)).map(\.trail.id), ["c"])
        XCTAssertEqual(TrailSearch.run(trails, filter: TrailFilter(maxElevationGainMeters: 250)).map(\.trail.id), ["a", "c"])
    }

    func testTagsMustAllMatch() {
        XCTAssertEqual(TrailSearch.run(trails, filter: TrailFilter(tags: ["summit", "views"])).map(\.trail.id), ["b"])
        XCTAssertTrue(TrailSearch.run(trails, filter: TrailFilter(tags: ["summit", "lake"])).isEmpty)
    }

    func testNearbySortAndRadius() {
        let near = [
            trail("far", name: "Far", at: Coordinate(lat: 38.0, lng: -122.0)),
            trail("close", name: "Close", at: Coordinate(lat: 37.01, lng: -122.0)),
            trail("mid", name: "Mid", at: Coordinate(lat: 37.2, lng: -122.0)),
        ]
        let me = Coordinate(lat: 37.0, lng: -122.0)
        let sorted = TrailSearch.run(near, filter: TrailFilter(sort: .nearby), near: me)
        XCTAssertEqual(sorted.map(\.trail.id), ["close", "mid", "far"])
        XCTAssertEqual(sorted[0].distanceMeters ?? 0, 1112, accuracy: 5)
        let limited = TrailSearch.run(near, filter: TrailFilter(radiusMeters: 50_000, sort: .nearby), near: me)
        XCTAssertEqual(limited.map(\.trail.id), ["close", "mid"])
    }

    func testLengthSort() {
        XCTAssertEqual(TrailSearch.run(trails, filter: TrailFilter(sort: .length)).map(\.trail.id), ["b", "c", "a"])
    }

    func testActiveCount() {
        XCTAssertEqual(TrailFilter().activeCount, 0)
        XCTAssertEqual(TrailFilter(difficulties: [.easy], maxElevationGainMeters: 100).activeCount, 2)
    }
}

final class GeoTests: XCTestCase {
    func testHaversineKnownDistances() {
        let a = Coordinate(lat: 0, lng: 0), b = Coordinate(lat: 0, lng: 1)
        XCTAssertEqual(Geo.distance(a, b), 111_195, accuracy: 100)
        XCTAssertEqual(Geo.distance(a, a), 0, accuracy: 0.001)
        let sf = Coordinate(lat: 37.7749, lng: -122.4194), la = Coordinate(lat: 34.0522, lng: -118.2437)
        XCTAssertEqual(Geo.distance(sf, la), 559_000, accuracy: 3000)
    }

    func testPolylineLengthAndInterpolation() {
        let path = [Coordinate(lat: 0, lng: 0), Coordinate(lat: 0, lng: 1), Coordinate(lat: 0, lng: 2)]
        XCTAssertEqual(Geo.length(of: path), 222_390, accuracy: 200)
        let mid = Geo.point(along: path, fraction: 0.5)
        XCTAssertEqual(mid?.lng ?? -1, 1, accuracy: 0.001)
        XCTAssertEqual(Geo.point(along: path, fraction: 1)?.lng ?? -1, 2, accuracy: 0.001)
    }

    func testElevationInterpolation() {
        let profile = [ElevationSample(distanceMeters: 0, elevationMeters: 100), ElevationSample(distanceMeters: 1000, elevationMeters: 200)]
        XCTAssertEqual(Geo.elevation(in: profile, at: 500) ?? 0, 150, accuracy: 0.001)
        XCTAssertEqual(Geo.elevation(in: profile, at: -5) ?? 0, 100, accuracy: 0.001)
        XCTAssertEqual(Geo.elevation(in: profile, at: 5000) ?? 0, 200, accuracy: 0.001)
    }
}

final class FormatTests: XCTestCase {
    func testDistance() {
        XCTAssertEqual(Format.distance(850), "850 m")
        XCTAssertEqual(Format.distance(8200), "8.2 km")
        XCTAssertEqual(Format.distance(1609.344, units: .imperial), "1.0 mi")
    }

    func testElevationAndDuration() {
        XCTAssertEqual(Format.elevation(410), "410 m")
        XCTAssertEqual(Format.elevation(100, units: .imperial), "328 ft")
        XCTAssertEqual(Format.duration(minutes: 45), "45 min")
        XCTAssertEqual(Format.duration(minutes: 120), "2 h")
        XCTAssertEqual(Format.duration(minutes: 139), "2 h 19 min")
        XCTAssertEqual(Format.duration(millis: 65_000), "1:05")
        XCTAssertEqual(Format.duration(millis: 3_725_000), "1:02:05")
    }
}

final class TrackAccumulatorTests: XCTestCase {
    private func point(_ lat: Double, elevation: Double? = nil, accuracy: Double? = 5) -> TrackPoint {
        TrackPoint(lat: lat, lng: 0, elevationMeters: elevation, timeMillis: 0, accuracyMeters: accuracy)
    }

    func testDistanceAccumulatesAndJitterIsIgnored() {
        var acc = TrackAccumulator()
        acc.add(point(0))
        acc.add(point(0.00001))        // ~1.1 m, below the step threshold
        acc.add(point(0.001))          // ~111 m from start
        acc.add(point(0.002))
        XCTAssertEqual(acc.points.count, 3)
        XCTAssertEqual(acc.distanceMeters, 222.4, accuracy: 1)
    }

    func testInaccurateFixesAreDropped() {
        var acc = TrackAccumulator()
        acc.add(point(0))
        acc.add(point(0.01, accuracy: 200))
        XCTAssertEqual(acc.points.count, 1)
        XCTAssertEqual(acc.distanceMeters, 0)
    }

    func testGainCountsClimbsAboveNoiseOnly() {
        var acc = TrackAccumulator()
        let elevations: [Double] = [100, 101, 99, 100, 110, 108, 120, 115]
        for (i, e) in elevations.enumerated() { acc.add(point(Double(i) * 0.001, elevation: e)) }
        // 100 -> 110 (+10), 110 -> 120 (+10); the small wobbles and the final descent add nothing.
        XCTAssertEqual(acc.gainMeters, 20, accuracy: 0.001)
    }
}

final class DatasetTests: XCTestCase {
    func testBundledDatasetDecodes() throws {
        let store = TrailStore(bundle: Bundle(for: TrailStore.self))
        XCTAssertNil(store.loadError)
        XCTAssertFalse(store.trails.isEmpty)
        for t in store.trails {
            XCTAssertFalse(t.path.isEmpty, t.id)
            XCTAssertGreaterThan(t.lengthMeters, 0, t.id)
        }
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
