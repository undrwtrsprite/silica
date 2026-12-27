import AppKit
import SwiftUI

/// Clean 4x4 Bayer ordered-dither helpers shared by subtle background aurora, Play horizon, and world seeds.
private enum DitherMath {
    static let bayer: [Int] = [
        0, 8, 2, 10,
        12, 4, 14, 6,
        3, 11, 1, 9,
        15, 7, 13, 5
    ]

    @inline(__always)
    static func threshold(_ x: Int, _ y: Int) -> Double {
        (Double(bayer[((y & 3) << 2) | (x & 3)]) + 0.5) / 16.0
    }

    @inline(__always)
    static func hash(_ n: Double) -> Double {
        let v = sin(n * 127.1 + 311.7) * 43758.5453
        return v - floor(v)
    }

    static func vnoise(_ x: Double, _ y: Double) -> Double {
        let ix = floor(x), iy = floor(y)
        let fx = x - ix, fy = y - iy
        let ux = fx * fx * (3.0 - 2.0 * fx)
        let uy = fy * fy * (3.0 - 2.0 * fy)
        let a = hash(ix * 57.3 + iy * 131.9)
        let b = hash((ix + 1.0) * 57.3 + iy * 131.9)
        let c = hash(ix * 57.3 + (iy + 1.0) * 131.9)
        let d = hash((ix + 1.0) * 57.3 + (iy + 1.0) * 131.9)
        return a + (b - a) * ux + (c - a) * uy + (a - b - c + d) * ux * uy
    }

    static func render(
        _ ctx: inout GraphicsContext,
        size: CGSize,
        pixelSize: Int,
        minW: Int = 80,
        minH: Int = 40,
        fill: (inout [UInt8], Int, Int) -> Void
    ) {
        let pw = max(minW, Int(ceil(size.width / CGFloat(pixelSize))))
        let ph = max(minH, Int(ceil(size.height / CGFloat(pixelSize))))
        var bytes = [UInt8](repeating: 0, count: pw * ph * 4)
        fill(&bytes, pw, ph)
        let data = Data(bytes)
        guard let provider = CGDataProvider(data: data as CFData),
              let cgImage = CGImage(
                width: pw, height: ph, bitsPerComponent: 8, bitsPerPixel: 32,
                bytesPerRow: pw * 4, space: CGColorSpaceCreateDeviceRGB(),
                bitmapInfo: CGBitmapInfo(rawValue: CGImageAlphaInfo.premultipliedLast.rawValue),
                provider: provider, decode: nil, shouldInterpolate: false, intent: .defaultIntent
              ) else { return }
        ctx.draw(Image(decorative: cgImage, scale: 1), in: CGRect(origin: .zero, size: size))
    }

    @inline(__always)
    static func put(_ buf: inout [UInt8], _ idx: Int, _ r: Double, _ g: Double, _ b: Double) {
        buf[idx] = UInt8(max(0, min(255, Int(r))))
        buf[idx + 1] = UInt8(max(0, min(255, Int(g))))
        buf[idx + 2] = UInt8(max(0, min(255, Int(b))))
        buf[idx + 3] = 255
    }
}

/// Whisper-quiet ordered-dither atmosphere at the top of the window, matching the website's green dawn glow.
struct DitherAurora: View {
    @Environment(\.colorScheme) private var scheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase

    var vulkan = true
    var paused = false
    var pointer = CGPoint(x: 0.5, y: 0.3)
    var fixedTime: Double? = CommandLine.arguments.contains("--snapshots") ? 6.0 : nil

    var body: some View {
        GeometryReader { _ in
            if let fixed = fixedTime {
                Canvas { ctx, size in draw(&ctx, size, fixed) }
            } else {
                TimelineView(.animation(minimumInterval: 1.0 / 18.0, paused: reduceMotion || paused || scenePhase != .active)) { timeline in
                    Canvas { ctx, size in
                        draw(&ctx, size, reduceMotion ? 6.0 : timeline.date.timeIntervalSinceReferenceDate)
                    }
                }
            }
        }
        .accessibilityHidden(true)
    }

    private func draw(_ ctx: inout GraphicsContext, _ size: CGSize, _ t: Double) {
        let dark = scheme == .dark
        let br = dark ? 17.0 : 243.0
        let bg = dark ? 21.0 : 245.0
        let bb = dark ? 27.0 : 247.0

        DitherMath.render(&ctx, size: size, pixelSize: 5, minW: 84, minH: 36) { buf, pw, ph in
            for y in 0..<ph {
                let ny = Double(y) / Double(ph)
                let verticalFade = max(0.0, 1.0 - ny * 1.15)
                for x in 0..<pw {
                    let nx = Double(x) / Double(pw)
                    let b = DitherMath.threshold(x, y)

                    let drift = DitherMath.vnoise(nx * 3.2 + t * 0.04, ny * 2.4 - t * 0.03)
                    let dx = nx - (0.68 + (Double(pointer.x) - 0.5) * 0.14)
                    let dy = ny - 0.12
                    let spot = exp(-(dx * dx * 1.8 + dy * dy * 4.5))
                    let level = (spot * 0.45 + drift * 0.25) * verticalFade
                    let q = min(1.0, floor(level * 4.0 + b) / 4.0)
                    let idx = (y * pw + x) * 4

                    if dark {
                        if vulkan {
                            DitherMath.put(&buf, idx, br + q * 22.0, bg + q * 48.0, bb + q * 28.0)
                        } else {
                            DitherMath.put(&buf, idx, br + q * 18.0, bg + q * 28.0, bb + q * 44.0)
                        }
                    } else {
                        DitherMath.put(&buf, idx, br - q * 16.0, bg - q * 4.0, bb - q * 14.0)
                    }
                }
            }
        }
    }
}

/// Play card's calm Bayer-dithered stepped hills backdrop reacting gently to cursor parallax & backend.
struct DitherHorizonStage: View {
    @Environment(\.colorScheme) private var scheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase

    var vulkan = true
    var running = false
    var pointer = CGPoint(x: 0.5, y: 0.5)
    var fixedTime: Double? = CommandLine.arguments.contains("--snapshots") ? 7.5 : nil

    var body: some View {
        GeometryReader { _ in
            if let fixed = fixedTime {
                Canvas { ctx, size in draw(&ctx, size, fixed) }
            } else {
                TimelineView(.animation(minimumInterval: running ? 0.25 : 1.0 / 24.0, paused: reduceMotion || scenePhase != .active)) { timeline in
                    Canvas { ctx, size in
                        draw(&ctx, size, reduceMotion ? 7.5 : timeline.date.timeIntervalSinceReferenceDate)
                    }
                }
            }
        }
        .accessibilityHidden(true)
    }

    private func draw(_ ctx: inout GraphicsContext, _ size: CGSize, _ t: Double) {
        let dark = scheme == .dark
        let shiftX = (Double(pointer.x) - 0.5) * 0.18
        let shiftY = (Double(pointer.y) - 0.5) * 0.05

        DitherMath.render(&ctx, size: size, pixelSize: 4, minW: 112, minH: 52) { buf, pw, ph in
            // The ridge lines depend only on the column, so they are worked out once per column rather than once per pixel.
            let ridges = (0..<pw).map { x -> (far: Double, near: Double) in
                let nx = Double(x) / Double(pw)
                return (0.48 + shiftY * 0.4 + 0.14 * floor(DitherMath.vnoise(nx * 4.2 + t * 0.03 + shiftX * 0.5, 1.7) * 5.0) / 5.0,
                        0.68 + shiftY + 0.12 * floor(DitherMath.vnoise(nx * 7.5 + t * 0.07 + shiftX, 5.3) * 4.0) / 4.0)
            }
            for y in 0..<ph {
                let ny = Double(y) / Double(ph)
                for x in 0..<pw {
                    let nx = Double(x) / Double(pw)
                    let b = DitherMath.threshold(x, y)

                    let (farRidge, nearRidge) = ridges[x]

                    let skyBand = (1.0 - ny) * 0.22 + exp(-pow((ny - 0.44) / 0.24, 2)) * 0.42
                    let lakeWave = 0.5 + 0.5 * sin(nx * 14.0 + ny * 9.0 - t * 0.65)
                    let dx = nx - Double(pointer.x), dy = ny - Double(pointer.y)
                    let hoverGlow = exp(-(dx * dx + dy * dy) * 7.0) * 0.22

                    var val = 0.0
                    var crest = 0.0
                    if ny >= nearRidge {
                        val = 0.18 + lakeWave * 0.16 + hoverGlow * 0.5
                    } else if ny >= farRidge {
                        let rim = (ny - farRidge) < 0.032 ? 0.35 : 0.0
                        val = 0.28 + rim + hoverGlow * 0.4
                        crest = rim
                    } else {
                        val = skyBand + hoverGlow
                    }

                    let q = min(1.0, floor(val * 4.0 + b) / 4.0)
                    let qc = min(1.0, floor(crest * 4.0 + b) / 4.0)
                    let idx = (y * pw + x) * 4

                    if dark {
                        if running {
                            DitherMath.put(&buf, idx, 22 + q * 92 + qc * 70, 26 + q * 74 + qc * 56, 30 + q * 34)
                        } else if vulkan {
                            DitherMath.put(&buf, idx, 18 + q * 46 + qc * 44, 24 + q * 96 + qc * 80, 30 + q * 54 + qc * 36)
                        } else {
                            DitherMath.put(&buf, idx, 20 + q * 42, 26 + q * 56, 34 + q * 74 + qc * 40)
                        }
                    } else {
                        if running {
                            DitherMath.put(&buf, idx, 240 - q * 36, 232 - q * 58, 220 - q * 90)
                        } else if vulkan {
                            DitherMath.put(&buf, idx, 236 - q * 72, 244 - q * 34, 238 - q * 62)
                        } else {
                            DitherMath.put(&buf, idx, 234 - q * 56, 238 - q * 46, 245 - q * 32)
                        }
                    }
                }
            }
        }
    }
}

/// Deterministic Bayer-dithered biome seed preview for each saved world.
struct WorldDitherMap: View {
    let seedName: String

    var body: some View {
        Canvas { ctx, size in
            let seed = Double(abs(seedName.utf8.reduce(5381) { (($0 << 5) &+ $0) &+ Int($1) } % 10000)) * 0.13
            DitherMath.render(&ctx, size: size, pixelSize: 3, minW: 16, minH: 16) { buf, pw, ph in
                for y in 0..<ph {
                    let ny = Double(y) / Double(ph)
                    for x in 0..<pw {
                        let nx = Double(x) / Double(pw)
                        let b = DitherMath.threshold(x, y)
                        let elev = DitherMath.vnoise(nx * 3.8 + seed, ny * 3.8 + seed * 0.7) * 0.7
                            + DitherMath.vnoise(nx * 7.6 - seed, ny * 7.6) * 0.3
                        let q = min(1.0, floor(elev * 5.0 + b) / 5.0)
                        let idx = (y * pw + x) * 4

                        if q < 0.32 {
                            DitherMath.put(&buf, idx, 36 + q * 46, 84 + q * 105, 138 + q * 130)
                        } else if q < 0.44 {
                            DitherMath.put(&buf, idx, 194 + q * 36, 174 + q * 30, 114 + q * 28)
                        } else if q < 0.78 {
                            let gMix = (q - 0.44) / 0.34
                            DitherMath.put(&buf, idx, 62 + gMix * 48, 134 + gMix * 64, 60 + gMix * 36)
                        } else {
                            let sMix = (q - 0.78) / 0.22
                            DitherMath.put(&buf, idx, 136 + sMix * 78, 146 + sMix * 78, 152 + sMix * 76)
                        }
                    }
                }
            }
        }
        .accessibilityHidden(true)
    }
}

/// Clean Bayer-dithered progress bar used inside SetupWizard.
struct DitherProgressBar: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let progress: Double

    var body: some View {
        let clamped = min(1, max(0, progress))
        VStack(spacing: 12) {
            Text("\(Int((clamped * 100).rounded()))%")
                .font(.system(size: 40, weight: .bold, design: .monospaced))
                .monospacedDigit()
                .contentTransition(.numericText())

            GeometryReader { geo in
                TimelineView(.animation(minimumInterval: 1.0 / 16.0, paused: reduceMotion)) { timeline in
                    let t = reduceMotion ? 0 : timeline.date.timeIntervalSinceReferenceDate
                    Canvas { ctx, size in
                        DitherMath.render(&ctx, size: size, pixelSize: 4, minW: 60, minH: 4) { buf, pw, ph in
                            let fillX = clamped * Double(pw)
                            for y in 0..<ph {
                                for x in 0..<pw {
                                    let b = DitherMath.threshold(x, y)
                                    let dx = Double(x) - fillX
                                    let on: Double = {
                                        if Double(x) < fillX - 3 { return 1.0 }
                                        if dx < 5 {
                                            let pulse = 0.5 + 0.5 * sin(t * 5.0 + Double(y))
                                            return max(0, min(1, 1.0 - (dx + 3) / 8.0 + pulse * 0.2))
                                        }
                                        return 0.08
                                    }()
                                    let q = min(1.0, floor(on * 3.0 + b) / 3.0)
                                    let idx = (y * pw + x) * 4
                                    DitherMath.put(&buf, idx, 28 + q * 95, 36 + q * 165, 42 + q * 69)
                                }
                            }
                        }
                    }
                    .frame(width: geo.size.width, height: geo.size.height)
                }
            }
            .frame(width: 280, height: 16)
            .clipShape(RoundedRectangle(cornerRadius: 6, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 6, style: .continuous).strokeBorder(Theme.stroke, lineWidth: 1))
        }
        .animation(reduceMotion ? nil : LauncherMotion.change, value: clamped)
    }
}

/// The What's New banner for The Little Sprout Update: a seed drops out of a dawn sky, a floating island rises around it a chunk at a
/// time (like the new chunk animation), and a blossom tree sprouts in the middle. Afterwards ripples cross the ground and petals fall.
/// Clicking it plays it again.
struct SproutBanner: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase
    @Local private var start = Date()

    var fixedTime: Double? = CommandLine.arguments.contains("--snapshots") ? 6.9 : nil

    var body: some View {
        Group {
            if let fixed = fixedTime ?? (reduceMotion ? 6.9 : nil) {
                Canvas { ctx, size in draw(&ctx, size, fixed) }
            } else {
                TimelineView(.animation(minimumInterval: 1.0 / 30.0, paused: scenePhase != .active)) { timeline in
                    Canvas { ctx, size in draw(&ctx, size, timeline.date.timeIntervalSince(start)) }
                }
            }
        }
        .contentShape(Rectangle())
        .onTapGesture { start = Date() }
        .help("Click to plant it again")
        .accessibilityHidden(true)
    }

    private typealias RGB = (Double, Double, Double)
    private static let card: RGB = (25, 31, 39)

    private func draw(_ ctx: inout GraphicsContext, _ size: CGSize, _ t: Double) {
        func clamp01(_ v: Double) -> Double { max(0, min(1, v)) }
        func easeOut(_ v: Double) -> Double { let k = 1 - clamp01(v); return 1 - k * k * k }
        func overshoot(_ v: Double) -> Double { let k = clamp01(v) - 1; return 1 + 2.7 * k * k * k + 1.7 * k * k }
        func color(_ c: RGB, _ light: Double = 1, _ flash: Double = 0, _ alpha: Double = 1) -> GraphicsContext.Shading {
            .color(.sRGB, red: min(1, (c.0 * light + 150 * flash) / 255), green: min(1, (c.1 * light + 190 * flash) / 255),
                   blue: min(1, (c.2 * light + 130 * flash) / 255), opacity: alpha)
        }
        func poly(_ points: [CGPoint]) -> Path {
            var p = Path()
            p.addLines(points)
            p.closeSubpath()
            return p
        }

        let hw = 13.0, hh = 6.5, hz = 8.5                     // half a tile across, half a tile down, one block up
        let cx = Double(size.width) * 0.755, cy = 128.0       // where the seed lands: right of the title
        let landing = 0.75, bloom = clamp01((t - 3.6) / 1.4)

        drawSky(&ctx, size, t, glowAt: CGPoint(x: cx, y: cy - 55), bloom: bloom)

        // A block's three visible faces, centred on the top face. `drop` is how far its sides reach down.
        func block(_ x: Double, _ y: Double, _ w: Double, _ drop: Double, _ c: RGB, _ flash: Double = 0, _ alpha: Double = 1) {
            let h = w / 2
            ctx.fill(poly([CGPoint(x: x - w, y: y), CGPoint(x: x, y: y + h), CGPoint(x: x, y: y + h + drop), CGPoint(x: x - w, y: y + drop)]), with: color(c, 0.72, flash * 0.3, alpha))
            ctx.fill(poly([CGPoint(x: x + w, y: y), CGPoint(x: x, y: y + h), CGPoint(x: x, y: y + h + drop), CGPoint(x: x + w, y: y + drop)]), with: color(c, 0.52, flash * 0.3, alpha))
            ctx.fill(poly([CGPoint(x: x, y: y - h), CGPoint(x: x + w, y: y), CGPoint(x: x, y: y + h), CGPoint(x: x - w, y: y)]), with: color(c, 1, flash, alpha))
        }

        // The tree: a two-leaf sprout first, then the trunk, then the crown popping out block by block.
        func tree() {
            let ground = cy - 2 * hz
            let sprout = overshoot((t - 2.0) / 0.45)
            guard t > 2.0 else { return }
            let trunk = easeOut((t - 2.7) / 0.9)
            let height = 6 * sprout + 40 * trunk
            let wide = 1.8 + 3.6 * trunk
            block(cx, ground - height, wide, height, trunk > 0.05 ? (128, 88, 58) : (104, 176, 84))
            if trunk < 0.95 {   // the first two leaves ride up on the tip, then the crown takes over
                let leaf = 6.0 * sprout * (1 - trunk)
                for side in [-1.0, 1.0] where leaf > 0.3 {
                    block(cx + side * leaf * 1.3, ground - height - 3 - leaf * 0.3, leaf, leaf * 0.4, (132, 210, 96))
                }
            }
            var crown: [(Int, Int, Int)] = []
            for dz in 0...3 {
                for dx in -2...2 {
                    for dy in -2...2 {
                        let r = dz == 3 ? 1 : (dz == 0 ? 3 : 5)
                        if dx * dx + dy * dy <= r { crown.append((dx, dy, dz)) }
                    }
                }
            }
            crown.sort { ($0.2, $0.0 + $0.1) < ($1.2, $1.0 + $1.1) }
            for (i, v) in crown.enumerated() {
                let seed = Double(i)
                let grown = overshoot((t - 3.2 - Double(v.2) * 0.2 - DitherMath.hash(seed * 3.7) * 0.35) / 0.4)
                if grown <= 0 { continue }
                let w = 10.0, sway = sin(t * 1.3 + Double(v.2) * 0.5) * 0.35 * Double(v.2 + 1)
                let x = cx + Double(v.0 - v.1) * w * grown + sway
                let y = ground - 44 - Double(v.2) * 10 + Double(v.0 + v.1) * w / 2 * grown
                let pink = DitherMath.hash(seed * 9.3) < 0.5 * bloom
                let shade = DitherMath.hash(seed * 5.1) * 26
                block(x, y, w * grown, 10 * grown, pink ? (240, 138 + shade, 172 + shade) : (62 + shade, 146 + shade * 1.4, 66 + shade * 0.6))
            }
        }

        // The island, back to front. Columns rise in 2x2 chunks, nearest the seed first.
        let radius = 7
        var planted = false
        for sum in (-2 * radius)...(2 * radius) {
            if sum > 1, !planted { tree(); planted = true }
            for gx in (-radius)...radius {
                let gy = sum - gx
                let d = (Double(gx * gx + gy * gy)).squareRoot()
                if abs(gy) > radius || d > Double(radius) + 0.3 { continue }
                let chunkX = (Double(gx) / 2).rounded(.down) * 2 + 0.5, chunkY = (Double(gy) / 2).rounded(.down) * 2 + 0.5
                let arrival = landing + hypot(chunkX, chunkY) * 0.14 + DitherMath.hash(chunkX * 7.7 + chunkY * 3.1) * 0.18
                let age = t - arrival
                if age <= 0 { continue }
                let pond = hypot(Double(gx) + 1, Double(gy) - 4) < 2
                let bumps = DitherMath.vnoise(Double(gx) * 0.33 + 4, Double(gy) * 0.33 + 9)
                let level = pond ? 1.6 : d < 3 ? 2 : 1 + (bumps * 2.6).rounded(.down)
                var lift = (overshoot(age / 0.6) - 1) * 70                  // comes up from below
                if t > 5.2 {                                               // then a ripple runs out from the tree now and again
                    let ring = (t - 5.2).truncatingRemainder(dividingBy: 4.2) * 7
                    lift += exp(-pow(d - ring, 2)) * 5
                }
                let flash = age > 0.4 ? clamp01(1 - (age - 0.4) / 0.5) * 0.7 : 0
                let alpha = clamp01(age / 0.25)
                let x = cx + Double(gx - gy) * hw
                let y = cy + Double(gx + gy) * hh - level * hz - lift
                let j = DitherMath.hash(Double(gx) * 12.9 + Double(gy) * 4.3)
                let under = (Double(radius) - d) * 0.55 + DitherMath.hash(Double(gx) * 3.3 + Double(gy) * 8.8) * 1.4   // the hanging underside
                block(x, y + hz, hw, (level + under) * hz, (86 + j * 16, 90 + j * 16, 102 + j * 16), 0, alpha)
                block(x, y + hz * 0.3, hw, hz * 0.9, (134 + j * 20, 94 + j * 14, 62 + j * 10), 0, alpha)
                if pond {
                    let shine = 0.5 + 0.5 * sin(t * 2.2 + Double(gx) * 1.3 + Double(gy) * 0.9)
                    block(x, y + 2, hw, 2, (66 + shine * 30, 128 + shine * 40, 214 + shine * 30), flash, alpha)
                } else {
                    block(x, y, hw, hz * 0.3, (102 + j * 26, 176 + j * 30, 84 + j * 14), flash, alpha)
                    if t > arrival + 1.6, d > 2.5, j > 0.86 {              // little flowers open once the ground has settled
                        let open = overshoot((t - arrival - 1.6 - j) / 0.4)
                        if open > 0 {
                            block(x, y - 3 * open, 2.6 * open, 3 * open, j > 0.93 ? (250, 214, 92) : (242, 140, 173), 0, alpha)
                        }
                    }
                }
            }
        }

        // The seed on its way down, and the ring it makes when it lands.
        let target = cy - 2 * hz
        if t < landing {
            let fall = pow(clamp01(t / landing), 2)
            let y = -12 + (target + 12) * fall
            for k in 0..<9 {
                let tail = y - Double(k) * 7 * fall
                ctx.fill(Path(CGRect(x: cx - 2, y: tail - 2, width: 4, height: 4)), with: color((200, 255, 160), 1, 0, 1 - Double(k) / 9))
            }
        } else if t < landing + 0.9 {
            let k = (t - landing) / 0.9
            let w = 8 + 170 * easeOut(k)
            ctx.stroke(poly([CGPoint(x: cx, y: target - w / 2), CGPoint(x: cx + w, y: target), CGPoint(x: cx, y: target + w / 2), CGPoint(x: cx - w, y: target)]),
                       with: color((200, 255, 170), 1, 0, 1 - k), lineWidth: 3)
            for i in 0..<14 {   // sparks
                let angle = Double(i) / 14 * 2 * .pi, reach = 46 * easeOut(k) * (0.6 + DitherMath.hash(Double(i)) * 0.8)
                ctx.fill(Path(CGRect(x: cx + cos(angle) * reach, y: target + sin(angle) * reach * 0.5 - sin(k * .pi) * 24, width: 3, height: 3)),
                         with: color((220, 255, 180), 1, 0, 1 - k))
            }
        }

        // Petals drifting off the crown on the breeze, some all the way across the title.
        for i in 0..<30 {
            let seed = Double(i)
            let life = 4.5 + DitherMath.hash(seed * 2.1) * 4
            let age = t - 4.3 - DitherMath.hash(seed * 6.7) * life
            if age < 0 { continue }
            let k = age.truncatingRemainder(dividingBy: life) / life
            let x = cx + (DitherMath.hash(seed * 1.9) - 0.5) * 80 - k * (90 + DitherMath.hash(seed * 4.4) * 320)
            let y = cy - 88 + DitherMath.hash(seed * 8.2) * 40 + k * 130 + sin(age * 2.4 + seed) * 8
            let flutter = 3 + abs(sin(age * 5 + seed)) * 3
            ctx.fill(Path(CGRect(x: x, y: y, width: flutter, height: 4)), with: color((255, 172, 204), 1, 0, min(1, sin(k * .pi) * 1.5)))
        }

        // The bottom edge melts into the card.
        ctx.fill(Path(CGRect(x: 0, y: size.height - 34, width: size.width, height: 34)),
                 with: .linearGradient(Gradient(colors: [Color(.sRGB, red: 25 / 255, green: 31 / 255, blue: 39 / 255, opacity: 0),
                                                         Color(.sRGB, red: 25 / 255, green: 31 / 255, blue: 39 / 255, opacity: 1)]),
                                       startPoint: CGPoint(x: 0, y: size.height - 34), endPoint: CGPoint(x: 0, y: size.height)))
    }

    /// A dithered dawn that warms as the tree blooms.
    private func drawSky(_ ctx: inout GraphicsContext, _ size: CGSize, _ t: Double, glowAt glow: CGPoint, bloom: Double) {
        DitherMath.render(&ctx, size: size, pixelSize: 4, minW: 120, minH: 50) { buf, pw, ph in
            let gx = Double(glow.x / size.width) * Double(pw), gy = Double(glow.y / size.height) * Double(ph)
            for y in 0..<ph {
                let ny = Double(y) / Double(ph)
                for x in 0..<pw {
                    let b = DitherMath.threshold(x, y)
                    let band = min(1.0, floor(ny * 7 + b) / 7)
                    let halo = exp(-hypot(Double(x) - gx, (Double(y) - gy) * 1.4) / 24)
                    let h = min(1.0, floor(halo * (0.45 + 0.55 * bloom) * 7 + b) / 7)
                    DitherMath.put(&buf, (y * pw + x) * 4, 13 + band * 46 + h * 170, 16 + band * 24 + h * 92, 32 + band * 38 + h * 84)
                }
            }
            for i in 0..<34 {   // the last few stars
                let x = Int(DitherMath.hash(Double(i) * 17.3) * Double(pw)), y = Int(DitherMath.hash(Double(i) * 9.1) * Double(ph) * 0.45)
                let tw = pow(0.5 + 0.5 * sin(t * (0.9 + DitherMath.hash(Double(i))) + Double(i) * 2.3), 2) * (1 - 0.6 * bloom)
                let at = (max(0, min(ph - 1, y)) * pw + max(0, min(pw - 1, x))) * 4
                DitherMath.put(&buf, at, Double(buf[at]) + 190 * tw, Double(buf[at + 1]) + 210 * tw, Double(buf[at + 2]) + 220 * tw)
            }
        }
    }
}
