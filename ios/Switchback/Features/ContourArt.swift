import SwiftUI
import SwitchbackKit

/// Small deterministic generator (FNV-1a seed, SplitMix64 stream) so art is stable per trail id.
struct SeededRandom {
    private var state: UInt64

    init(seed: String) {
        var h: UInt64 = 0xcbf29ce484222325
        for byte in seed.utf8 { h = (h ^ UInt64(byte)) &* 0x100000001b3 }
        state = h
    }

    mutating func next() -> UInt64 {
        state &+= 0x9E3779B97F4A7C15
        var z = state
        z = (z ^ (z >> 30)) &* 0xBF58476D1CE4E5B9
        z = (z ^ (z >> 27)) &* 0x94D049BB133111EB
        return z ^ (z >> 31)
    }

    /// Uniform in `range`.
    mutating func double(in range: ClosedRange<Double> = 0...1) -> Double {
        range.lowerBound + (range.upperBound - range.lowerBound) * Double(next() >> 11) / Double(1 << 53)
    }
}

/// A scalar "terrain" field made of a few seeded hills, sampled on a grid.
struct ContourField {
    let columns: Int
    let rows: Int
    private(set) var values: [Double]
    let minValue: Double
    let maxValue: Double

    init(seed: String, columns: Int, rows: Int, aspect: Double) {
        var rng = SeededRandom(seed: seed)
        let hills = (0..<5).map { _ in
            (x: rng.double(in: -0.1...1.1), y: rng.double(in: -0.1...1.1),
             r: rng.double(in: 0.16...0.42), a: rng.double(in: 0.5...1.0) * (rng.double() < 0.25 ? -0.6 : 1))
        }
        let waveFreq = rng.double(in: 2...5), wavePhase = rng.double(in: 0...6.28)
        var vals = [Double](repeating: 0, count: (columns + 1) * (rows + 1))
        var lo = Double.infinity, hi = -Double.infinity
        for j in 0...rows {
            for i in 0...columns {
                let x = Double(i) / Double(columns), y = Double(j) / Double(rows)
                var v = 0.04 * sin(waveFreq * x * 6.28 + wavePhase + y * 3)
                for h in hills {
                    let dx = (x - h.x) * aspect, dy = y - h.y
                    v += h.a * exp(-(dx * dx + dy * dy) / (2 * h.r * h.r))
                }
                vals[j * (columns + 1) + i] = v
                lo = min(lo, v); hi = max(hi, v)
            }
        }
        self.columns = columns; self.rows = rows
        values = vals; minValue = lo; maxValue = hi
    }

    func value(_ i: Int, _ j: Int) -> Double { values[j * (columns + 1) + i] }

    /// Marching squares: line segments (in unit coordinates) of the contour at `level`.
    func segments(level: Double) -> [(CGPoint, CGPoint)] {
        var out: [(CGPoint, CGPoint)] = []
        func lerp(_ a: Double, _ b: Double) -> Double { a == b ? 0.5 : (level - a) / (b - a) }
        for j in 0..<rows {
            for i in 0..<columns {
                let tl = value(i, j), tr = value(i + 1, j), br = value(i + 1, j + 1), bl = value(i, j + 1)
                let idx = (tl > level ? 8 : 0) | (tr > level ? 4 : 0) | (br > level ? 2 : 0) | (bl > level ? 1 : 0)
                if idx == 0 || idx == 15 { continue }
                let x = Double(i), y = Double(j)
                func edge(_ e: Int) -> CGPoint {
                    let px: Double, py: Double
                    switch e {
                    case 0: px = x + lerp(tl, tr); py = y
                    case 1: px = x + 1; py = y + lerp(tr, br)
                    case 2: px = x + lerp(bl, br); py = y + 1
                    default: px = x; py = y + lerp(tl, bl)
                    }
                    return CGPoint(x: px / Double(columns), y: py / Double(rows))
                }
                let table: [[(Int, Int)]] = [
                    [], [(3, 2)], [(2, 1)], [(3, 1)], [(0, 1)], [(0, 3), (1, 2)], [(0, 2)], [(0, 3)],
                    [(0, 3)], [(0, 2)], [(0, 1), (2, 3)], [(0, 1)], [(3, 1)], [(2, 1)], [(3, 2)], [],
                ]
                for (a, b) in table[idx] { out.append((edge(a), edge(b))) }
            }
        }
        return out
    }
}

/// Generative topographic art: stands in for a trail photo. Deterministic for a given `seed`.
/// Optionally draws the trail's own shape as an ember line on top.
struct ContourArt: View {
    let seed: String
    var path: [Coordinate] = []
    var levels = 10
    var showsTrail = true
    /// Extra room kept clear above the trail, e.g. when the art runs under the status bar.
    var trailTopInset: CGFloat = 0

    var body: some View {
        Canvas { ctx, size in
            guard size.width > 0, size.height > 0 else { return }
            let columns = 56
            let rows = max(12, Int(Double(columns) * size.height / size.width))
            let field = ContourField(seed: seed, columns: columns, rows: rows, aspect: size.width / size.height)
            let span = field.maxValue - field.minValue
            for k in 1..<levels {
                let level = field.minValue + span * Double(k) / Double(levels)
                var p = Path()
                for (a, b) in field.segments(level: level) {
                    p.move(to: CGPoint(x: a.x * size.width, y: a.y * size.height))
                    p.addLine(to: CGPoint(x: b.x * size.width, y: b.y * size.height))
                }
                let index = k % 4 == 0
                ctx.stroke(p, with: .color(Theme.artLine.opacity(index ? 0.95 : 0.55)), style: StrokeStyle(lineWidth: index ? 1.6 : 0.8, lineCap: .round))
            }
            if showsTrail, path.count > 1 { drawTrail(ctx, size) }
        }
        .background(Theme.artBackground)
        .accessibilityHidden(true)
    }

    private func drawTrail(_ ctx: GraphicsContext, _ size: CGSize) {
        let lats = path.map(\.lat), lngs = path.map(\.lng)
        guard let minLat = lats.min(), let maxLat = lats.max(), let minLng = lngs.min(), let maxLng = lngs.max() else { return }
        let midLat = (minLat + maxLat) / 2
        let lngScale = cos(midLat * .pi / 180)
        let w = max((maxLng - minLng) * lngScale, 1e-9), h = max(maxLat - minLat, 1e-9)
        let inset = min(size.width, size.height) * 0.18
        let box = CGRect(x: inset, y: inset + trailTopInset,
                         width: size.width - 2 * inset, height: max(size.height - 2 * inset - trailTopInset, 1))
        let scale = min(box.width / w, box.height / h)
        let ox = box.midX - w * scale / 2, oy = box.midY - h * scale / 2
        func pt(_ c: Coordinate) -> CGPoint {
            CGPoint(x: ox + (c.lng - minLng) * lngScale * scale, y: oy + (maxLat - c.lat) * scale)
        }
        var line = Path()
        line.move(to: pt(path[0]))
        for c in path.dropFirst() { line.addLine(to: pt(c)) }
        ctx.stroke(line, with: .color(.white.opacity(0.7)), style: StrokeStyle(lineWidth: 5, lineCap: .round, lineJoin: .round))
        ctx.stroke(line, with: .color(Theme.ember), style: StrokeStyle(lineWidth: 3, lineCap: .round, lineJoin: .round))
        let start = pt(path[0])
        ctx.fill(Path(ellipseIn: CGRect(x: start.x - 5, y: start.y - 5, width: 10, height: 10)), with: .color(Theme.pine))
        ctx.stroke(Path(ellipseIn: CGRect(x: start.x - 5, y: start.y - 5, width: 10, height: 10)), with: .color(.white), lineWidth: 2)
    }
}
