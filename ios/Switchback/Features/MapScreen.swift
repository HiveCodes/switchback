import CoreLocation
import MapLibre
import SwiftUI
import SwitchbackKit

/// Map tab: every trail drawn on an open vector map, coloured by difficulty. Tap a line to select it.
struct MapScreen: View {
    @Environment(TrailStore.self) private var store
    @State private var selectedID: String?
    @State private var detail: Trail?

    private var selected: Trail? { selectedID.flatMap(store.trail(id:)) }

    var body: some View {
        NavigationStack {
            ZStack(alignment: .bottom) {
                TrailMapView(trails: store.trails, selectedID: $selectedID)
                    .ignoresSafeArea(edges: .top)
                    .accessibilityIdentifier("trailMap")

                VStack(spacing: Theme.Spacing.s) {
                    if let trail = selected {
                        Button { detail = trail } label: { MapCard(trail: trail) }
                            .buttonStyle(.plain)
                            .transition(.move(edge: .bottom).combined(with: .opacity))
                    }
                }
                .padding(Theme.Spacing.m)
            }
            .animation(.snappy, value: selectedID)
            .overlay(alignment: .topLeading) {
                Text(MapAttribution.text)
                    .font(.caption2)
                    .padding(.horizontal, 8).padding(.vertical, 3)
                    .background(.ultraThinMaterial, in: Capsule())
                    .padding(.leading, Theme.Spacing.s).padding(.top, 4)
            }
            .overlay(alignment: .topTrailing) { legend }
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(item: $detail) { TrailDetailView(trail: $0) }
        }
    }

    private var legend: some View {
        HStack(spacing: 10) {
            ForEach(Difficulty.allCases) { d in
                HStack(spacing: 4) {
                    Circle().fill(Theme.difficulty(d)).frame(width: 8, height: 8)
                    Text(d.label).font(.caption2.weight(.medium))
                }
            }
        }
        .padding(.horizontal, 10).padding(.vertical, 6)
        .background(.ultraThinMaterial, in: Capsule())
        .padding(.trailing, Theme.Spacing.s).padding(.top, 30)
    }
}

enum MapAttribution {
    static let text = "© OpenFreeMap © OpenMapTiles © OpenStreetMap contributors"
}

struct MapCard: View {
    let trail: Trail
    var body: some View {
        HStack(spacing: Theme.Spacing.m) {
            ContourArt(seed: trail.id, path: trail.path, levels: 8)
                .frame(width: 84, height: 84)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text(trail.name).font(.headline).foregroundStyle(Theme.ink).lineLimit(2).multilineTextAlignment(.leading)
                }
                DifficultyBadge(difficulty: trail.difficulty)
                Text("\(Format.distance(trail.lengthMeters))  ·  \(Format.elevation(trail.elevationGainMeters)) gain")
                    .font(.subheadline).foregroundStyle(Theme.inkMuted)
            }
            Spacer(minLength: 0)
            Image(systemName: "chevron.right").foregroundStyle(Theme.inkMuted)
        }
        .padding(Theme.Spacing.s + 4)
        .cardStyle()
        .shadow(color: .black.opacity(0.15), radius: 10, y: 4)
    }
}

/// MapLibre Native wrapped for SwiftUI. Trails are one GeoJSON source with a line layer per difficulty.
struct TrailMapView: UIViewRepresentable {
    static let styleURL = URL(string: "https://tiles.openfreemap.org/styles/liberty")!

    let trails: [Trail]
    @Binding var selectedID: String?

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> MLNMapView {
        let map = MLNMapView(frame: .zero, styleURL: Self.styleURL)
        map.delegate = context.coordinator
        map.automaticallyAdjustsContentInset = false
        map.showsUserLocation = true
        map.logoView.isHidden = false
        map.attributionButton.tintColor = UIColor(named: "Pine")
        let tap = UITapGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.handleTap(_:)))
        for recognizer in map.gestureRecognizers ?? [] where recognizer is UITapGestureRecognizer {
            tap.require(toFail: recognizer)
        }
        map.addGestureRecognizer(tap)
        context.coordinator.map = map
        return map
    }

    func updateUIView(_ map: MLNMapView, context: Context) {
        context.coordinator.parent = self
        context.coordinator.applySelection()
    }

    final class Coordinator: NSObject, MLNMapViewDelegate {
        static let sourceID = "trails"
        static let selectedLayerID = "trails-selected"
        var parent: TrailMapView
        weak var map: MLNMapView?
        private var styleLoaded = false
        private var didFitAll = false
        private var lastAppliedSelection: String??

        init(_ parent: TrailMapView) { self.parent = parent }

        private var layerIDs: [String] { Difficulty.allCases.map { "trails-\($0.rawValue)" } + [Self.selectedLayerID] }

        func mapView(_ mapView: MLNMapView, didFinishLoading style: MLNStyle) {
            styleLoaded = true
            let features: [MLNPolylineFeature] = parent.trails.compactMap { trail in
                guard trail.path.count > 1 else { return nil }
                var coords = trail.path.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lng) }
                let f = MLNPolylineFeature(coordinates: &coords, count: UInt(coords.count))
                f.attributes = ["id": trail.id, "difficulty": trail.difficulty.rawValue]
                return f
            }
            let source = MLNShapeSource(identifier: Self.sourceID, features: features, options: nil)
            style.addSource(source)

            let dark = mapView.traitCollection.userInterfaceStyle == .dark
            // Add above the road labels' base so lines stay readable; the style's symbol layers remain on top.
            for d in Difficulty.allCases {
                let casing = MLNLineStyleLayer(identifier: "casing-\(d.rawValue)", source: source)
                casing.predicate = NSPredicate(format: "difficulty == %@", d.rawValue)
                casing.lineColor = NSExpression(forConstantValue: UIColor.white.withAlphaComponent(0.9))
                casing.lineWidth = NSExpression(forConstantValue: 6)
                casing.lineCap = NSExpression(forConstantValue: "round")
                casing.lineJoin = NSExpression(forConstantValue: "round")
                style.addLayer(casing)
                let layer = MLNLineStyleLayer(identifier: "trails-\(d.rawValue)", source: source)
                layer.predicate = NSPredicate(format: "difficulty == %@", d.rawValue)
                layer.lineColor = NSExpression(forConstantValue: Theme.difficultyUIColor(d, style: dark ? .dark : .light))
                layer.lineWidth = NSExpression(forConstantValue: 3.5)
                layer.lineCap = NSExpression(forConstantValue: "round")
                layer.lineJoin = NSExpression(forConstantValue: "round")
                style.addLayer(layer)
            }
            let selected = MLNLineStyleLayer(identifier: Self.selectedLayerID, source: source)
            selected.predicate = NSPredicate(format: "id == %@", "")
            selected.lineColor = NSExpression(forConstantValue: UIColor(named: "Ember") ?? .orange)
            selected.lineWidth = NSExpression(forConstantValue: 6)
            selected.lineCap = NSExpression(forConstantValue: "round")
            selected.lineJoin = NSExpression(forConstantValue: "round")
            style.addLayer(selected)

            if !didFitAll { fitAll(animated: false); didFitAll = true }
            lastAppliedSelection = nil
            applySelection()
        }

        func applySelection() {
            guard styleLoaded, let style = map?.style else { return }
            let id = parent.selectedID
            if let last = lastAppliedSelection, last == id { return }
            lastAppliedSelection = .some(id)
            (style.layer(withIdentifier: Self.selectedLayerID) as? MLNLineStyleLayer)?.predicate =
                NSPredicate(format: "id == %@", id ?? "")
            if let id, let trail = parent.trails.first(where: { $0.id == id }) { fit(trail) }
        }

        private func bounds(of coords: [Coordinate]) -> MLNCoordinateBounds? {
            guard let minLat = coords.map(\.lat).min(), let maxLat = coords.map(\.lat).max(),
                  let minLng = coords.map(\.lng).min(), let maxLng = coords.map(\.lng).max() else { return nil }
            return MLNCoordinateBounds(sw: CLLocationCoordinate2D(latitude: minLat, longitude: minLng),
                                       ne: CLLocationCoordinate2D(latitude: maxLat, longitude: maxLng))
        }

        private func fitAll(animated: Bool) {
            guard let map, let b = bounds(of: parent.trails.flatMap(\.path)) else { return }
            map.setVisibleCoordinateBounds(b, edgePadding: UIEdgeInsets(top: 90, left: 40, bottom: 120, right: 40), animated: animated)
        }

        private func fit(_ trail: Trail) {
            guard let map, let b = bounds(of: trail.path) else { return }
            map.setVisibleCoordinateBounds(b, edgePadding: UIEdgeInsets(top: 90, left: 50, bottom: 250, right: 50), animated: true)
        }

        @objc func handleTap(_ gesture: UITapGestureRecognizer) {
            guard let map = gesture.view as? MLNMapView else { return }
            let point = gesture.location(in: map)
            let rect = CGRect(x: point.x - 22, y: point.y - 22, width: 44, height: 44)
            let features = map.visibleFeatures(in: rect, styleLayerIdentifiers: Set(layerIDs))
            let id = features.compactMap { $0.attribute(forKey: "id") as? String }.first
            DispatchQueue.main.async { self.parent.selectedID = id }
        }
    }
}
