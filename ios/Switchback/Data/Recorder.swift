import CoreLocation
import Foundation
import Observation

/// Pure accumulation of a track: distance and (noise-filtered) climbing. Unit tested.
struct TrackAccumulator {
    static let minStepMeters = 3.0
    static let gainThresholdMeters = 3.0
    static let maxAccuracyMeters = 50.0

    private(set) var points: [TrackPoint] = []
    private(set) var distanceMeters = 0.0
    private(set) var gainMeters = 0.0
    private var gainReference: Double?

    mutating func add(_ p: TrackPoint) {
        if let acc = p.accuracyMeters, acc > Self.maxAccuracyMeters { return }
        if let last = points.last {
            let d = Geo.distance(last.coordinate, p.coordinate)
            if d < Self.minStepMeters { return }
            distanceMeters += d
        }
        if let e = p.elevationMeters {
            if let ref = gainReference {
                let delta = e - ref
                if delta >= Self.gainThresholdMeters {
                    gainMeters += delta
                    gainReference = e
                } else if delta <= -Self.gainThresholdMeters {
                    gainReference = e
                }
            } else {
                gainReference = e
            }
        }
        points.append(p)
    }
}

/// Drives a recording: start, pause, resume, finish. Feeds from GPS or the debug walk simulator.
@Observable
final class Recorder {
    enum State { case idle, recording, paused, finished }

    private(set) var state: State = .idle
    private(set) var trail: Trail?
    private(set) var accumulator = TrackAccumulator()
    private(set) var movingSeconds: Double = 0
    private(set) var isSimulated = false
    private(set) var finishedHike: RecordedHike?

    @ObservationIgnored private var startedAt: Date?
    @ObservationIgnored private var clock: Timer?
    @ObservationIgnored private var walker: Timer?
    @ObservationIgnored private var lastTick = Date()
    @ObservationIgnored private let location: LocationService

    init(location: LocationService) {
        self.location = location
    }

    var distanceMeters: Double { accumulator.distanceMeters }
    var gainMeters: Double { accumulator.gainMeters }
    var isActive: Bool { state == .recording || state == .paused }

    func start(trail: Trail?, simulate: Bool = false) {
        guard !isActive else { return }
        reset()
        self.trail = trail
        isSimulated = simulate
        startedAt = Date()
        state = .recording
        lastTick = Date()
        clock = Timer.scheduledTimer(withTimeInterval: 1, repeats: true) { [weak self] _ in self?.tick() }
        if simulate {
            startWalker(path: trail?.path ?? Recorder.demoPath, profile: trail?.elevationProfile ?? [], length: trail?.lengthMeters)
        } else {
            location.onLocation = { [weak self] loc in self?.ingest(loc) }
            location.startUpdates()
        }
    }

    func pause() {
        guard state == .recording else { return }
        state = .paused
        walker?.invalidate()
        if !isSimulated { location.stopUpdates() }
    }

    func resume() {
        guard state == .paused else { return }
        state = .recording
        lastTick = Date()
        if isSimulated { resumeWalker() } else { location.startUpdates() }
    }

    /// Stops recording and builds the hike. Call `discard()` or `save` handling from the UI afterwards.
    func finish() {
        guard isActive else { return }
        stopSources()
        let end = Date()
        let start = startedAt ?? end
        let name = trail.map { "\($0.name) hike" } ?? Recorder.defaultName(for: start)
        finishedHike = RecordedHike(
            id: UUID().uuidString, name: name, trailId: trail?.id,
            startedAtMillis: Int64(start.timeIntervalSince1970 * 1000),
            endedAtMillis: Int64(end.timeIntervalSince1970 * 1000),
            movingMillis: Int64(movingSeconds * 1000),
            distanceMeters: accumulator.distanceMeters,
            elevationGainMeters: accumulator.gainMeters,
            points: accumulator.points)
        state = .finished
    }

    func discard() {
        stopSources()
        reset()
    }

    // MARK: - Internals

    func ingest(_ loc: CLLocationLike) {
        guard state == .recording else { return }
        accumulator.add(TrackPoint(
            lat: loc.latitude, lng: loc.longitude,
            elevationMeters: loc.altitude, timeMillis: Int64(loc.timestamp.timeIntervalSince1970 * 1000),
            accuracyMeters: loc.accuracy))
    }

    private func tick() {
        guard state == .recording else { return }
        let now = Date()
        movingSeconds += now.timeIntervalSince(lastTick)
        lastTick = now
    }

    private func stopSources() {
        clock?.invalidate(); clock = nil
        walker?.invalidate(); walker = nil
        location.onLocation = nil
        location.stopUpdates()
    }

    private func reset() {
        state = .idle
        trail = nil
        accumulator = TrackAccumulator()
        movingSeconds = 0
        isSimulated = false
        finishedHike = nil
        startedAt = nil
        simPath = []
    }

    // MARK: - Debug walk simulator

    static let demoPath: [Coordinate] = (0...80).map { i in
        let t = Double(i) / 80
        return Coordinate(lat: 37.8300 + 0.012 * t, lng: -122.4870 - 0.006 * sin(t * .pi * 3) - 0.004 * t)
    }

    @ObservationIgnored private var simPath: [Coordinate] = []
    @ObservationIgnored private var simProfile: [ElevationSample] = []
    @ObservationIgnored private var simLength: Double = 1
    @ObservationIgnored private var simProgress: Double = 0

    private func startWalker(path: [Coordinate], profile: [ElevationSample], length: Double?) {
        simPath = path
        simProfile = profile
        simLength = max(length ?? Geo.length(of: path), 1)
        simProgress = 0
        resumeWalker()
    }

    private func resumeWalker() {
        walker?.invalidate()
        walker = Timer.scheduledTimer(withTimeInterval: 0.4, repeats: true) { [weak self] _ in self?.walkStep() }
    }

    private func walkStep() {
        guard state == .recording else { return }
        simProgress = min(simProgress + 30, simLength)  // 30 m per tick
        let fraction = simProgress / simLength
        guard let c = Geo.point(along: simPath, fraction: fraction) else { return }
        let elevation = Geo.elevation(in: simProfile, at: fraction * (simProfile.last?.distanceMeters ?? 0))
            ?? (120 + 40 * sin(fraction * .pi * 2))
        ingest(SimulatedFix(latitude: c.lat, longitude: c.lng, altitude: elevation, accuracy: 5, timestamp: Date()))
        if fraction >= 1 { finish() }
    }

    static func defaultName(for date: Date) -> String {
        let f = DateFormatter()
        f.dateFormat = "EEEE 'hike'"
        return f.string(from: date)
    }
}

/// What the recorder needs from a GPS fix, so real and simulated fixes share one path.
protocol CLLocationLike {
    var latitude: Double { get }
    var longitude: Double { get }
    var altitude: Double { get }
    var accuracy: Double { get }
    var timestamp: Date { get }
}

struct SimulatedFix: CLLocationLike {
    let latitude: Double, longitude: Double, altitude: Double, accuracy: Double
    let timestamp: Date
}

extension CLLocation: CLLocationLike {
    var latitude: Double { coordinate.latitude }
    var longitude: Double { coordinate.longitude }
    var accuracy: Double { horizontalAccuracy }
}
