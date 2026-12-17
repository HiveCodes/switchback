import XCTest
@testable import SwitchbackKitTests

fileprivate extension DatasetTests {
    @available(*, deprecated, message: "Not actually deprecated. Marked as deprecated to allow inclusion of deprecated tests (which test deprecated functionality) without warnings")
    static nonisolated(unsafe) let __allTests__DatasetTests = [
        ("testHikeRoundTripsThroughJSON", testHikeRoundTripsThroughJSON),
        ("testRealBundledDatasetDecodesAndIsValid", testRealBundledDatasetDecodesAndIsValid),
        ("testUnknownFieldsAndMissingOptionalsAreTolerated", testUnknownFieldsAndMissingOptionalsAreTolerated)
    ]
}

fileprivate extension FormatTests {
    @available(*, deprecated, message: "Not actually deprecated. Marked as deprecated to allow inclusion of deprecated tests (which test deprecated functionality) without warnings")
    static nonisolated(unsafe) let __allTests__FormatTests = [
        ("testDistance", testDistance),
        ("testElevationAndDuration", testElevationAndDuration)
    ]
}

fileprivate extension GeoTests {
    @available(*, deprecated, message: "Not actually deprecated. Marked as deprecated to allow inclusion of deprecated tests (which test deprecated functionality) without warnings")
    static nonisolated(unsafe) let __allTests__GeoTests = [
        ("testElevationInterpolation", testElevationInterpolation),
        ("testHaversineKnownDistances", testHaversineKnownDistances),
        ("testPolylineLengthAndInterpolation", testPolylineLengthAndInterpolation)
    ]
}

fileprivate extension MovingTimeTests {
    @available(*, deprecated, message: "Not actually deprecated. Marked as deprecated to allow inclusion of deprecated tests (which test deprecated functionality) without warnings")
    static nonisolated(unsafe) let __allTests__MovingTimeTests = [
        ("testSlowCreepIsNotMoving", testSlowCreepIsNotMoving),
        ("testStoppedAndGapTimeIsNotMoving", testStoppedAndGapTimeIsNotMoving)
    ]
}

fileprivate extension TrackAccumulatorTests {
    @available(*, deprecated, message: "Not actually deprecated. Marked as deprecated to allow inclusion of deprecated tests (which test deprecated functionality) without warnings")
    static nonisolated(unsafe) let __allTests__TrackAccumulatorTests = [
        ("testDistanceAccumulatesAndJitterIsIgnored", testDistanceAccumulatesAndJitterIsIgnored),
        ("testGainCountsClimbsAboveNoiseOnly", testGainCountsClimbsAboveNoiseOnly),
        ("testInaccurateFixesAreDropped", testInaccurateFixesAreDropped)
    ]
}

fileprivate extension TrailSearchTests {
    @available(*, deprecated, message: "Not actually deprecated. Marked as deprecated to allow inclusion of deprecated tests (which test deprecated functionality) without warnings")
    static nonisolated(unsafe) let __allTests__TrailSearchTests = [
        ("testActiveCount", testActiveCount),
        ("testDifficultyAndRouteTypeFilters", testDifficultyAndRouteTypeFilters),
        ("testEmptyFilterReturnsEverythingInOrder", testEmptyFilterReturnsEverythingInOrder),
        ("testLengthAndGainBounds", testLengthAndGainBounds),
        ("testLengthSort", testLengthSort),
        ("testNearbySortAndRadius", testNearbySortAndRadius),
        ("testQueryMatchesNameRegionAndTags", testQueryMatchesNameRegionAndTags),
        ("testTagsMustAllMatch", testTagsMustAllMatch)
    ]
}
@available(*, deprecated, message: "Not actually deprecated. Marked as deprecated to allow inclusion of deprecated tests (which test deprecated functionality) without warnings")
func __SwitchbackKitTests__allTests() -> [XCTestCaseEntry] {
    return [
        testCase(DatasetTests.__allTests__DatasetTests),
        testCase(FormatTests.__allTests__FormatTests),
        testCase(GeoTests.__allTests__GeoTests),
        testCase(MovingTimeTests.__allTests__MovingTimeTests),
        testCase(TrackAccumulatorTests.__allTests__TrackAccumulatorTests),
        testCase(TrailSearchTests.__allTests__TrailSearchTests)
    ]
}