import SwiftUI

/// The Play card, made from the Silica mark: a silicon wafer with one warm die lit. A wave breaks out of that die and the etched
/// silicon stands up into a block world, lives for a while, then a second wave presses it flat into silicon again.
/// Drawn by a very small software rasteriser into the same chunky dithered pixels as the rest of the launcher.
struct WaferStage: View {
    @Environment(\.colorScheme) private var scheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase

    var vulkan = true
    var running = false
    var pointer = CGPoint(x: 0.5, y: 0.5)
    var fixedTime: Double? = CommandLine.arguments.contains("--snapshots") ? 8 : nil

    var body: some View {
        GeometryReader { _ in
            if let fixed = fixedTime ?? (reduceMotion ? 8 : nil) {
                Canvas { ctx, size in draw(&ctx, size, fixed) }
            } else {
                TimelineView(.animation(minimumInterval: running ? 0.25 : 1.0 / 24.0, paused: scenePhase != .active)) { timeline in
                    Canvas { ctx, size in draw(&ctx, size, timeline.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 3600)) }
                }
            }
        }
        .accessibilityHidden(true)
    }

    private func draw(_ ctx: inout GraphicsContext, _ size: CGSize, _ t: Double) {
        DitherMath.render(&ctx, size: size, pixelSize: 3, minW: 112, minH: 52) { buf, w, h in
            var world = Raster(buf: buf, width: w, height: h, dark: scheme == .dark)
            world.paint(time: t, pointer: pointer, vulkan: vulkan, running: running)
            buf = world.buf
        }
    }
}

private struct V3 {
    var x, y, z: Double
    static func + (a: V3, b: V3) -> V3 { V3(x: a.x + b.x, y: a.y + b.y, z: a.z + b.z) }
    static func - (a: V3, b: V3) -> V3 { V3(x: a.x - b.x, y: a.y - b.y, z: a.z - b.z) }
    static func * (a: V3, s: Double) -> V3 { V3(x: a.x * s, y: a.y * s, z: a.z * s) }
    var unit: V3 { self * (1 / max(1e-9, (x * x + y * y + z * z).squareRoot())) }
    func dot(_ o: V3) -> Double { x * o.x + y * o.y + z * o.z }
}

/// The wafer's blocks, worked out once: 4 by 4 of them make a die, and a thin etched gap runs between dies.
private enum Wafer {
    static let per = 4, dies = 9
    static let across = per * dies
    static let size = 2.0 / Double(across), flat = 0.84
    /// The lit die, up and to the left of the middle, as in the mark.
    static let lit = (x: 3, z: 3)
    static let litCentre = (x: (Double(lit.x) + 0.5) * Double(per) * size - 1, z: (Double(lit.z) + 0.5) * Double(per) * size - 1)

    enum Kind { case water, sand, grass, stone, snow }
    struct Cell { let x0, x1, z0, z1: Double; let height: Double; let kind: Kind; let tree: Bool; let gold: Bool; let far: Double; let seed: Double }

    static let cells: [Cell?] = (0..<across * across).map { i in
        let ix = i % across, iz = i / across
        let gap = size * 0.3
        var x0 = Double(ix) * size - 1, z0 = Double(iz) * size - 1
        var x1 = x0 + size, z1 = z0 + size
        let mx = x0 + size / 2, mz = z0 + size / 2
        guard mx * mx + mz * mz < 1, mz < flat else { return nil }
        if ix % per == 0 { x0 += gap }
        if ix % per == per - 1 { x1 -= gap }
        if iz % per == 0 { z0 += gap }
        if iz % per == per - 1 { z1 -= gap }
        let n = sin(mx * 5.1 + 1.2) * cos(mz * 4.3) + 0.6 * sin(mx * 9.7 - mz * 7.9) + 0.35 * cos(mx * 17 + mz * 13)
        // Hills rise towards a peak right of the middle, water lies around the rim.
        let peak = max(0, 1 - ((mx - 0.3) * (mx - 0.3) + (mz + 0.05) * (mz + 0.05)) * 4)
        let level = max(0, min(7, Int((n + 0.55) * 1.8 + peak * 3.6)))
        let r = sin(Double(i) * 127.1) * 43758.5453, chance = r - floor(r)
        let kind: Kind = level == 0 ? .water : level == 1 ? .sand : level >= 6 ? .snow : level == 5 ? .stone : .grass
        let gold = ix / per == lit.x && iz / per == lit.z
        let dx = mx - litCentre.x, dz = mz - litCentre.z
        return Cell(x0: x0, x1: x1, z0: z0, z1: z1, height: Double(level) * 0.034 + 0.02, kind: kind,
                    tree: kind == .grass && chance > 0.87, gold: gold, far: (dx * dx + dz * dz).squareRoot(), seed: chance)
    }
}

private struct Raster {
    var buf: [UInt8]
    let width, height: Int
    let dark: Bool
    var depth: [Double]
    private var spin = 0.0, tilt = 0.0, scale = 0.0, cx = 0.0, cy = 0.0

    init(buf: [UInt8], width: Int, height: Int, dark: Bool) {
        self.buf = buf; self.width = width; self.height = height; self.dark = dark
        depth = [Double](repeating: -.infinity, count: width * height)
    }

    private func project(_ p: V3) -> V3 {
        let x = p.x * cos(spin) - p.z * sin(spin), z = p.x * sin(spin) + p.z * cos(spin)
        let y = p.y * cos(tilt) - z * sin(tilt), near = p.y * sin(tilt) + z * cos(tilt)
        let lens = 1 + near * 0.13
        return V3(x: cx + x * scale * 1.5 * lens, y: cy - y * scale * lens, z: near)
    }

    private mutating func plot(_ x: Int, _ y: Int, _ z: Double, _ color: V3) {
        guard x >= 0, y >= 0, x < width, y < height else { return }
        let i = y * width + x
        guard z > depth[i] else { return }
        depth[i] = z
        DitherMath.put(&buf, i * 4, color.x, color.y, color.z)
    }

    /// A flat four-cornered face; `shade` is dithered into a few steps between `dimmed` and `lit`.
    private mutating func face(_ a: V3, _ b: V3, _ c: V3, _ d: V3, _ dimmed: V3, _ lit: V3, _ shade: Double) {
        let q = [project(a), project(b), project(c), project(d)]
        for tri in [(q[0], q[1], q[2]), (q[0], q[2], q[3])] {
            let (p0, p1, p2) = tri
            let area = (p1.x - p0.x) * (p2.y - p0.y) - (p2.x - p0.x) * (p1.y - p0.y)
            if abs(area) < 1e-6 { continue }
            let x0 = max(0, Int(floor(min(p0.x, p1.x, p2.x)))), x1 = min(width - 1, Int(ceil(max(p0.x, p1.x, p2.x))))
            let y0 = max(0, Int(floor(min(p0.y, p1.y, p2.y)))), y1 = min(height - 1, Int(ceil(max(p0.y, p1.y, p2.y))))
            if x0 > x1 || y0 > y1 { continue }
            for y in y0...y1 {
                for x in x0...x1 {
                    let px = Double(x) + 0.5, py = Double(y) + 0.5
                    let w0 = ((p1.x - px) * (p2.y - py) - (p2.x - px) * (p1.y - py)) / area
                    let w1 = ((p2.x - px) * (p0.y - py) - (p0.x - px) * (p2.y - py)) / area
                    let w2 = 1 - w0 - w1
                    if w0 < -0.02 || w1 < -0.02 || w2 < -0.02 { continue }
                    let step = min(1, max(0, floor(shade * 5 + DitherMath.threshold(x, y)) / 5))
                    plot(x, y, w0 * p0.z + w1 * p1.z + w2 * p2.z, dimmed + (lit - dimmed) * step)
                }
            }
        }
    }

    /// An upright block from `low` to `high`; only the walls that can be seen are drawn (the depth buffer sorts them).
    private mutating func block(_ x0: Double, _ x1: Double, _ z0: Double, _ z1: Double, _ low: Double, _ high: Double,
                                _ top: V3, _ side: V3, _ shade: Double) {
        let a = V3(x: x0, y: high, z: z0), b = V3(x: x1, y: high, z: z0), c = V3(x: x1, y: high, z: z1), d = V3(x: x0, y: high, z: z1)
        face(a, b, c, d, top * 0.3, top, shade)
        face(d, c, V3(x: x1, y: low, z: z1), V3(x: x0, y: low, z: z1), side * 0.25, side, shade * 0.72)   // front
        if sin(spin) > 0 {
            face(c, b, V3(x: x1, y: low, z: z0), V3(x: x1, y: low, z: z1), side * 0.25, side, shade * 0.52)
        } else {
            face(a, d, V3(x: x0, y: low, z: z1), V3(x: x0, y: low, z: z0), side * 0.25, side, shade * 0.52)
        }
    }

    mutating func paint(time t: Double, pointer: CGPoint, vulkan: Bool, running: Bool) {
        let sky = dark ? V3(x: 17, y: 21, z: 28) : V3(x: 232, y: 238, z: 240)
        let teal = V3(x: 36, y: 204, z: 184), blue = V3(x: 28, y: 128, z: 219), gold = V3(x: 252, y: 200, z: 105)
        let glow = running ? gold : vulkan ? teal : blue
        cx = Double(width) * 0.56 + (Double(pointer.x) - 0.5) * 4
        cy = Double(height) * 0.55
        scale = min(Double(height) * 0.66, Double(width) * 0.2)
        spin = sin(t * 0.17) * 0.34 + (Double(pointer.x) - 0.5) * 0.5
        tilt = 0.6 + (Double(pointer.y) - 0.5) * 0.25

        for y in 0..<height {
            for x in 0..<width {
                let dx = (Double(x) - cx) / (scale * 2.4), dy = (Double(y) - cy) / (scale * 1.05)
                let g = floor(max(0, 1 - dx * dx - dy * dy) * 5 + DitherMath.threshold(x, y)) / 5
                var color = sky + (glow - sky) * (g * (dark ? 0.24 : 0.14))
                let star = DitherMath.hash(Double(x) * 7.31 + Double(y) * 131.7)
                if dark && star > 0.996 { color = color + V3(x: 90, y: 100, z: 110) * (0.5 + 0.5 * sin(t * 2 + star * 9000)) }
                DitherMath.put(&buf, (y * width + x) * 4, color.x, color.y, color.z)
            }
        }

        // One loop: silicon, the wave that raises the world, the world, the wave that etches it flat again.
        let loop = 16.0, at = (t * (running ? 1.4 : 1)).truncatingRemainder(dividingBy: loop)
        let rise = (at - 2.2) * 0.75, fall = (at - 12) * 0.75
        func ease(_ v: Double) -> Double { let c = max(0, min(1, v)); return c * c * (3 - 2 * c) }

        let ground: [Wafer.Kind: (top: V3, side: V3)] = [
            .water: (vulkan ? V3(x: 45, y: 160, z: 190) : V3(x: 55, y: 110, z: 215), V3(x: 25, y: 80, z: 130)),
            .sand: (V3(x: 232, y: 196, z: 118), V3(x: 170, y: 130, z: 80)), .grass: (V3(x: 115, y: 205, z: 98), V3(x: 140, y: 98, z: 66)),
            .stone: (V3(x: 150, y: 156, z: 168), V3(x: 104, y: 108, z: 122)), .snow: (V3(x: 240, y: 246, z: 252), V3(x: 130, y: 136, z: 150)),
        ]
        let sheen = (t * 0.55).truncatingRemainder(dividingBy: 4.5) - 1.8

        for case let cell? in Wafer.cells {
            let mx = (cell.x0 + cell.x1) / 2, mz = (cell.z0 + cell.z1) / 2
            let up = ease((rise - cell.far) * 2.6), down = ease((fall - cell.far) * 2.6)
            let world = up * (1 - down)
            // The blocks at the front of a wave leap and flash.
            let front = max(0, 1 - abs(rise - cell.far - 0.12) * 7) + max(0, 1 - abs(fall - cell.far - 0.12) * 7)
            let leap = front * (0.1 + cell.seed * 0.08)

            let along = max(0, min(1, (mx + mz + 2) / 4))
            var silicon = teal + (blue - teal) * along
            silicon = silicon + (V3(x: 255, y: 255, z: 255) - silicon) * (max(0, 1 - abs(mx + mz * 0.6 - sheen) * 4) * 0.55)
            var top = silicon, side = silicon * 0.55, h = 0.022
            if cell.gold {
                top = gold; side = V3(x: 200, y: 135, z: 55)
                h = 0.06 + 0.012 * sin(t * 3)
            } else if world > 0 {
                let land = ground[cell.kind]!
                let ripple = cell.kind == .water ? 0.008 * sin(mx * 19 + mz * 11 - t * 3) : 0
                top = silicon + (land.top - silicon) * world
                side = silicon * 0.55 + (land.side - silicon * 0.55) * world
                h = 0.022 + (cell.height - 0.022 + ripple) * world
            }
            if front > 0 { top = top + (V3(x: 255, y: 236, z: 170) - top) * min(1, front) }
            let shade = (cell.gold ? 1 : 0.86 + 0.14 * sin(mx * 2 - mz * 2 + 1)) * (world > 0 && (Int(mx * 41) + Int(mz * 37)) & 1 != 0 ? 0.93 : 1)
            block(cell.x0, cell.x1, cell.z0, cell.z1, -0.055 + leap, h + leap, top, side, shade)

            if cell.tree && !cell.gold && world > 0.6 {
                let grown = ease((world - 0.6) * 2.5), r = Wafer.size * 0.2
                block(mx - r, mx + r, mz - r, mz + r, h, h + 0.05 * grown, V3(x: 130, y: 90, z: 60), V3(x: 130, y: 90, z: 60), 1)
                let c = Wafer.size * 0.55 * grown
                block(mx - c, mx + c, mz - c, mz + c, h + 0.045 * grown, h + 0.115 * grown, V3(x: 80, y: 175, z: 85), V3(x: 55, y: 130, z: 70), 1)
            }
        }

        // The lit die feeds it all: grains of sand stream up out of it in a column of light.
        let origin = Wafer.litCentre
        for n in 0..<56 {
            let seed = Double(n)
            let phase = (DitherMath.hash(seed + 0.5) + t * (0.16 + 0.22 * DitherMath.hash(seed + 0.9))).truncatingRemainder(dividingBy: 1)
            let turn = seed * 2.4 + t * 1.3 + phase * 7, wide = 0.03 + phase * phase * 0.2
            let p = project(V3(x: origin.x + cos(turn) * wide, y: 0.07 + phase * 1.15, z: origin.z + sin(turn) * wide))
            let color = gold + (V3(x: 255, y: 250, z: 225) - gold) * (1 - phase)
            let big = phase < 0.45 ? 1 : 0
            for dy in 0...big { for dx in 0...big {
                let x = Int(p.x) + dx, y = Int(p.y) + dy
                if phase < 0.75 || DitherMath.threshold(x, y) > (phase - 0.75) * 4 { plot(x, y, p.z + 0.02, color) }
            } }
        }
    }
}
