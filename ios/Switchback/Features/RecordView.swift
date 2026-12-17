import SwiftUI
import SwitchbackKit

struct RecordView: View {
    @Environment(Recorder.self) private var recorder
    @Environment(HikeStore.self) private var hikes
    @Environment(LocationService.self) private var location
    @Environment(Router.self) private var router
    @Environment(TrailStore.self) private var store
    @State private var showSummary = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: Theme.Spacing.l) {
                    switch recorder.state {
                    case .idle, .finished: idle
                    case .recording, .paused: active
                    }
                }
                .padding(Theme.Spacing.m)
            }
            .screenBackground()
            .navigationTitle("Record")
            .sheet(isPresented: $showSummary, onDismiss: { if recorder.state == .finished { recorder.discard() } }) {
                if let hike = recorder.finishedHike {
                    HikeSummarySheet(hike: hike) { name in
                        var saved = hike
                        saved.name = name
                        hikes.add(saved)
                        recorder.discard()
                        showSummary = false
                        router.savedSection = .history
                        router.tab = .saved
                    } onDiscard: {
                        recorder.discard()
                        showSummary = false
                    }
                    .interactiveDismissDisabled()
                }
            }
            .onChange(of: recorder.state) { _, state in
                if state == .finished { showSummary = true }
            }
        }
    }

    // MARK: Idle

    private var idle: some View {
        VStack(spacing: Theme.Spacing.l) {
            let trail = router.pendingRecordingTrail
            ZStack {
                ContourArt(seed: trail?.id ?? "record-idle", path: trail?.path ?? [], levels: 12, showsTrail: trail != nil)
                if trail == nil {
                    Image(systemName: "record.circle").font(.system(size: 72)).foregroundStyle(Theme.ember)
                        .padding(28).background(Theme.surface.opacity(0.9), in: Circle())
                }
            }
            .frame(height: 220)
            .clipShape(RoundedRectangle(cornerRadius: Theme.cardRadius, style: .continuous))

            VStack(spacing: 6) {
                if let trail {
                    Text("Ready to hike").font(.subheadline).foregroundStyle(Theme.inkMuted)
                    Text(trail.name).font(.title2.bold()).foregroundStyle(Theme.ink).multilineTextAlignment(.center)
                    Text("\(Format.distance(trail.lengthMeters))  ·  \(Format.elevation(trail.elevationGainMeters)) gain")
                        .foregroundStyle(Theme.inkMuted)
                    Button("Record without a trail") { router.pendingRecordingTrail = nil }.font(.footnote)
                } else {
                    Text("Record a hike").font(.title2.bold()).foregroundStyle(Theme.ink)
                    Text("Distance, time and climbing, tracked with your phone's GPS while the app is open.")
                        .multilineTextAlignment(.center).foregroundStyle(Theme.inkMuted)
                }
            }

            if location.isDenied {
                Label("Location access is off. Enable it in Settings to record.", systemImage: "location.slash")
                    .font(.footnote).foregroundStyle(Theme.ember)
            }

            Button {
                recorder.start(trail: trail)
                router.pendingRecordingTrail = nil
            } label: { Label("Start recording", systemImage: "record.circle") }
                .buttonStyle(PrimaryButtonStyle())
                .accessibilityIdentifier("startRecording")

            #if DEBUG
            Button {
                recorder.start(trail: trail, simulate: true)
                router.pendingRecordingTrail = nil
            } label: { Label("Simulate walk (debug)", systemImage: "figure.walk.motion") }
                .font(.subheadline)
                .accessibilityIdentifier("simulateWalk")
            #endif
        }
    }

    // MARK: Active

    private var active: some View {
        VStack(spacing: Theme.Spacing.l) {
            HStack(spacing: 8) {
                Circle().fill(recorder.state == .recording ? Theme.ember : Theme.inkMuted).frame(width: 10, height: 10)
                Text(recorder.state == .recording ? (recorder.isSimulated ? "Recording (simulated)" : "Recording") : "Paused")
                    .font(.subheadline.weight(.semibold)).foregroundStyle(Theme.ink)
                Spacer()
                if let trail = recorder.trail { Text(trail.name).font(.subheadline).foregroundStyle(Theme.inkMuted).lineLimit(1) }
            }

            Text(Format.duration(millis: Int64(recorder.movingSeconds * 1000)))
                .font(.system(size: 64, weight: .bold, design: .rounded).monospacedDigit())
                .foregroundStyle(Theme.ink)
                .accessibilityIdentifier("recordTime")

            HStack {
                StatTile(value: Format.distance(recorder.distanceMeters), label: "Distance", symbol: "ruler")
                StatTile(value: Format.elevation(recorder.gainMeters), label: "Elevation gain", symbol: "arrow.up.right")
            }
            .padding(Theme.Spacing.m).cardStyle()

            LiveTrackView(points: recorder.accumulator.points, reference: recorder.trail?.path ?? [])
                .frame(height: 200)
                .cardStyle()

            HStack(spacing: Theme.Spacing.m) {
                if recorder.state == .recording {
                    Button { recorder.pause() } label: { Label("Pause", systemImage: "pause.fill") }
                        .buttonStyle(PrimaryButtonStyle(tint: Theme.pine))
                } else {
                    Button { recorder.resume() } label: { Label("Resume", systemImage: "play.fill") }
                        .buttonStyle(PrimaryButtonStyle(tint: Theme.pine))
                }
                Button { recorder.finish() } label: { Label("Finish", systemImage: "flag.checkered") }
                    .buttonStyle(PrimaryButtonStyle())
                    .accessibilityIdentifier("finishRecording")
            }
        }
    }
}

/// Draws the recorded points (ember) over the planned trail (muted), scaled to fit.
struct LiveTrackView: View {
    let points: [TrackPoint]
    let reference: [Coordinate]

    var body: some View {
        Canvas { ctx, size in
            let all = reference + points.map(\.coordinate)
            guard all.count > 1,
                  let minLat = all.map(\.lat).min(), let maxLat = all.map(\.lat).max(),
                  let minLng = all.map(\.lng).min(), let maxLng = all.map(\.lng).max() else {
                ctx.draw(Text("Your route will appear here").font(.footnote).foregroundStyle(Theme.inkMuted),
                         at: CGPoint(x: size.width / 2, y: size.height / 2))
                return
            }
            let k = cos((minLat + maxLat) / 2 * .pi / 180)
            let w = max((maxLng - minLng) * k, 1e-6), h = max(maxLat - minLat, 1e-6)
            let box = CGRect(origin: .zero, size: size).insetBy(dx: 20, dy: 20)
            let s = min(box.width / w, box.height / h)
            let ox = box.midX - w * s / 2, oy = box.midY - h * s / 2
            func pt(_ c: Coordinate) -> CGPoint { CGPoint(x: ox + (c.lng - minLng) * k * s, y: oy + (maxLat - c.lat) * s) }
            func stroke(_ coords: [Coordinate], _ color: Color, _ width: CGFloat) {
                guard let first = coords.first else { return }
                var p = Path(); p.move(to: pt(first))
                for c in coords.dropFirst() { p.addLine(to: pt(c)) }
                ctx.stroke(p, with: .color(color), style: StrokeStyle(lineWidth: width, lineCap: .round, lineJoin: .round))
            }
            stroke(reference, Theme.inkMuted.opacity(0.4), 3)
            stroke(points.map(\.coordinate), Theme.ember, 4)
            if let last = points.last {
                let p = pt(last.coordinate)
                ctx.fill(Path(ellipseIn: CGRect(x: p.x - 6, y: p.y - 6, width: 12, height: 12)), with: .color(Theme.ember))
            }
        }
    }
}

struct HikeSummarySheet: View {
    let hike: RecordedHike
    let onSave: (String) -> Void
    let onDiscard: () -> Void
    @State private var name: String

    init(hike: RecordedHike, onSave: @escaping (String) -> Void, onDiscard: @escaping () -> Void) {
        self.hike = hike; self.onSave = onSave; self.onDiscard = onDiscard
        _name = State(initialValue: hike.name)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: Theme.Spacing.l) {
                    TextField("Name", text: $name).font(.title2.bold()).foregroundStyle(Theme.ink)
                        .padding(.horizontal, Theme.Spacing.m).padding(.vertical, Theme.Spacing.s + 4)
                        .cardStyle()
                    LiveTrackView(points: hike.points, reference: []).frame(height: 200).cardStyle()
                    Grid(horizontalSpacing: Theme.Spacing.m, verticalSpacing: Theme.Spacing.m) {
                        GridRow {
                            StatTile(value: Format.distance(hike.distanceMeters), label: "Distance", symbol: "ruler")
                            StatTile(value: Format.duration(millis: hike.movingMillis), label: "Moving time", symbol: "clock")
                        }
                        GridRow {
                            StatTile(value: Format.elevation(hike.elevationGainMeters), label: "Elevation gain", symbol: "arrow.up.right")
                            StatTile(value: "\(hike.points.count)", label: "GPS points", symbol: "location")
                        }
                    }
                    .padding(Theme.Spacing.m).cardStyle()
                    Button("Save hike") { onSave(name.trimmingCharacters(in: .whitespaces).isEmpty ? hike.name : name) }
                        .buttonStyle(PrimaryButtonStyle())
                        .accessibilityIdentifier("saveHike")
                    Button("Discard", role: .destructive, action: onDiscard).frame(maxWidth: .infinity)
                }
                .padding(Theme.Spacing.m)
            }
            .screenBackground()
            .navigationTitle("Hike summary")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}
