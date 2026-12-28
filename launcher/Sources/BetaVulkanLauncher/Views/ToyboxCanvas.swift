import SwiftUI

// The Toybox Update's two animations: the What's New banner (a toy chest that springs open) and the version card (a toy train that
// delivers the bricks the version number is built from). Both hold a finished still for Reduce Motion and snapshots.

private typealias RGB = (Double, Double, Double)

private func shade(_ c: RGB, _ light: Double = 1, _ alpha: Double = 1) -> GraphicsContext.Shading {
    .color(.sRGB, red: min(1, c.0 * light / 255), green: min(1, c.1 * light / 255), blue: min(1, c.2 * light / 255), opacity: alpha)
}

private func clamp01(_ v: Double) -> Double { max(0, min(1, v)) }
private func easeOut(_ v: Double) -> Double { let k = 1 - clamp01(v); return 1 - k * k * k }

/// Runs a canvas on a clock, or holds it at `still` when motion is off.
private struct ToyClock: View {
    let still: Double
    var period: Double? = nil
    var replayHelp: String? = nil
    let draw: (inout GraphicsContext, CGSize, Double) -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase
    @Local private var began = Date()

    var body: some View {
        Group {
            if reduceMotion || CommandLine.arguments.contains("--snapshots") {
                Canvas { ctx, size in draw(&ctx, size, still) }
            } else {
                TimelineView(.animation(minimumInterval: 1.0 / 30.0, paused: scenePhase != .active)) { timeline in
                    Canvas { ctx, size in
                        let t = timeline.date.timeIntervalSince(began)
                        draw(&ctx, size, period.map { t.truncatingRemainder(dividingBy: $0) } ?? t)
                    }
                }
            }
        }
        .contentShape(Rectangle())
        .onAppear { began = Date() }
        .onTapGesture { began = Date() }
        .help(replayHelp ?? "")
    }
}

// MARK: - The banner

/// A wooden toy chest rattles, throws its lid open, and the update's new things spring out and hang bobbing over it.
struct ToyboxBanner: View {
    var body: some View {
        ToyClock(still: 5.2, replayHelp: "Click to open it again") { ctx, size, t in Self.draw(&ctx, size, t) }
            .accessibilityHidden(true)
    }

    /// Pixel toys, one letter per colour.
    private static let palette: [Character: RGB] = [
        "k": (34, 30, 38), "w": (236, 240, 244), "g": (123, 201, 111), "G": (70, 140, 76), "b": (79, 143, 214), "B": (46, 92, 150),
        "r": (232, 92, 84), "y": (250, 210, 90), "s": (226, 169, 75), "n": (150, 102, 62), "p": (242, 140, 173), "v": (173, 132, 220),
        "m": (150, 160, 172),
    ]
    private static let toys: [[String]] = [
        ["kkkkkkkkk", "kggbbgggk", "kgbbbggsk", "kggbggssk", "kgggrgssk", "kbggggggk", "kbbggGGgk", "kbbbgGGGk", "kkkkkkkkk"],   // the minimap
        ["..mmmmm..", ".mmwwwmm.", "mm..n..mm", "m...n...m", "....n....", "....n....", "....n....", "....n....", "....n...."],   // pick block
        [".........", "rrrrr.ww.", "rrrrrrwww", "rrrrrrwww", "nnnnnnnnn", "nnnnnnnnn", "n.......n", "n.......n", "........."],   // the bed
        ["....k....", "...kgk...", "..kgggk..", ".kgggggk.", "kggGGGggk", "..kgggk..", "..kgggk..", "..kgggk..", "..kkkkk.."],   // flight
        ["bbbbbbbbb", "bwwbbbwwb", "bwwbbbwwb", "bbbbbbbbb", "bbbwwwbbb", "bbbbbbbbb", "bwwbbbwwb", "bwwbbbwwb", "bbbbbbbbb"],   // connected glass
        ["...vvv...", "..vvvvv..", ".vvwvwvv.", ".vvvvvvv.", "..vvvvv..", "...v.v...", "..vv.vv..", ".vv...vv.", "........."],   // mods by others
        [".........", "nnnnnnnnn", "nsssssssn", "nsssssssn", "kkkkykkkk", "nssyyyssn", "nsssssssn", "nnnnnnnnn", "........."],   // inventory
        ["......gg.", ".....ggg.", "....ggg..", "...ggg...", "..ggg....", "pgg......", "ppn......", ".pp......", "........."],   // grass tool
    ]

    private static func draw(_ ctx: inout GraphicsContext, _ size: CGSize, _ t: Double) {
        let w = Double(size.width), h = Double(size.height)
        let open = 1.1   // when the lid flies up
        let bx = w * 0.775, floor = h - 34

        // A dithered playroom at dusk, warmed by whatever is in the chest.
        DitherMath.render(&ctx, size: size, pixelSize: 4, minW: 120, minH: 50) { buf, pw, ph in
            let gx = bx / w * Double(pw), gy = (floor - 40) / h * Double(ph)
            let glow = easeOut((t - open) / 0.7)
            for y in 0..<ph {
                for x in 0..<pw {
                    let b = DitherMath.threshold(x, y)
                    let band = min(1.0, (Double(y) / Double(ph) * 6 + b).rounded(.down) / 6)
                    let d = hypot(Double(x) - gx, (Double(y) - gy) * 1.3)
                    let ray = 0.75 + 0.25 * sin(atan2(Double(y) - gy, Double(x) - gx) * 11 + t * 0.6)
                    let halo = min(1.0, (exp(-d / 26) * glow * ray * 7 + b).rounded(.down) / 7)
                    DitherMath.put(&buf, (y * pw + x) * 4, 20 + band * 18 + halo * 190, 17 + band * 20 + halo * 128, 38 + band * 14 + halo * 44)
                }
            }
        }
        // Floorboards.
        for i in 0..<Int(w / 46) + 1 {
            ctx.fill(Path(CGRect(x: Double(i) * 46, y: floor + 22, width: 45, height: h - floor - 22)), with: shade((92, 62, 46), i % 2 == 0 ? 0.62 : 0.5))
        }

        let rattle = t < open ? sin(t * 46) * 3 * clamp01((t - 0.3) / 0.6) : 0
        let bw = 118.0, bh = 58.0, x0 = bx - bw / 2 + rattle, y0 = floor + 22 - bh
        // The lid swings back on its far hinge.
        let k = clamp01((t - open) / 0.5)
        let swing = k <= 0 ? 0 : 1.72 * (1 + 2.2 * pow(k - 1, 3) + 1.2 * pow(k - 1, 2))
        var lid = ctx
        lid.translateBy(x: x0 + bw, y: y0)
        lid.rotate(by: .radians(swing))
        // Open, it is seen edge on and foreshortened, so it shortens as it swings.
        let long = bw * (1 - 0.42 * clamp01(k)), domed = 18.0 + 8 * clamp01(k)
        lid.fill(Path(roundedRect: CGRect(x: -long - 3, y: -domed, width: long + 6, height: domed), cornerRadius: domed * 0.5), with: shade((184, 118, 66)))
        lid.fill(Path(CGRect(x: -long - 3, y: -7, width: long + 6, height: 5)), with: shade((250, 210, 90), 0.92))
        for end in [0.22, 0.74] { lid.fill(Path(CGRect(x: -long * end - 5, y: -domed, width: 10, height: domed)), with: shade((226, 169, 75), 0.9)) }
        if swing > 0.1 { ctx.fill(Path(CGRect(x: x0 + 4, y: y0 - 6, width: bw - 8, height: 8)), with: shade((255, 232, 160), 1, clamp01(k * 2))) }

        // The toys, behind the front of the box while they climb out.
        for (i, toy) in toys.enumerated() {
            let n = Double(i)
            let age = t - open - 0.12 - n * 0.14
            if age <= 0 { continue }
            // Where each one ends up: a loose arc above and to the left of the chest.
            let spread = [(-132.0, -62.0), (-112, -112), (-70, -58), (-48, -116), (-6, -66), (26, -118), (112, -62), (96, -112)][i]
            let k = clamp01(age / 0.75), over = 1 + 2.4 * pow(k - 1, 3) + 1.4 * pow(k - 1, 2)
            let bob = sin(t * 1.7 + n * 1.3) * 3 * clamp01(age - 0.75)
            let tx = bx + spread.0 * over, ty = y0 + spread.1 * over - sin(k * .pi) * 30 + bob
            let cell = 3.4 * min(1, 0.4 + k)
            var piece = ctx
            piece.translateBy(x: tx, y: max(cell * 5, ty))
            piece.rotate(by: .radians((1 - k) * (i % 2 == 0 ? 2.6 : -2.6) + sin(t * 1.1 + n) * 0.07))
            for (y, row) in toy.enumerated() {
                for (x, mark) in row.enumerated() {
                    guard let c = palette[mark] else { continue }
                    piece.fill(Path(CGRect(x: (Double(x) - 4.5) * cell, y: (Double(y) - 4.5) * cell, width: cell + 0.3, height: cell + 0.3)), with: shade(c))
                }
            }
        }

        // The front of the chest, with its planks, brass corners and lock.
        ctx.fill(Path(roundedRect: CGRect(x: x0, y: y0, width: bw, height: bh), cornerRadius: 5), with: shade((168, 104, 58)))
        for i in 1..<3 { ctx.fill(Path(CGRect(x: x0, y: y0 + Double(i) * bh / 3, width: bw, height: 2)), with: shade((100, 62, 38))) }
        for dx in [0.0, bw - 12] { ctx.fill(Path(CGRect(x: x0 + dx, y: y0, width: 12, height: bh)), with: shade((226, 169, 75), 0.9)) }
        ctx.fill(Path(roundedRect: CGRect(x: x0 + bw / 2 - 9, y: y0 + 2, width: 18, height: 20), cornerRadius: 4), with: shade((250, 210, 90)))
        ctx.fill(Path(CGRect(x: x0 + bw / 2 - 2, y: y0 + 9, width: 4, height: 8)), with: shade((60, 40, 30)))

        // Confetti and sparkles thrown out with the lid.
        for i in 0..<46 {
            let n = Double(i)
            let age = t - open - DitherMath.hash(n * 3.3) * 0.25
            if age <= 0 || age > 2.6 { continue }
            let vx = (DitherMath.hash(n * 1.7) - 0.62) * 260, vy = -90 - DitherMath.hash(n * 5.9) * 150
            let x = bx + vx * age * (1 - age * 0.16), y = y0 + vy * age + 120 * age * age
            if y > floor + 22 { continue }
            let colors: [RGB] = [(123, 201, 111), (79, 143, 214), (250, 210, 90), (242, 140, 173), (173, 132, 220)]
            ctx.fill(Path(CGRect(x: x, y: y, width: 3 + abs(sin(age * 9 + n)) * 3, height: 3)), with: shade(colors[i % colors.count], 1, 1 - age / 2.6))
        }

        // The bottom edge melts into the card.
        ctx.fill(Path(CGRect(x: 0, y: h - 14, width: w, height: 14)),
                 with: .linearGradient(Gradient(colors: [Theme.card.opacity(0), Theme.card]), startPoint: CGPoint(x: 0, y: h - 14), endPoint: CGPoint(x: 0, y: h)))
    }
}

// MARK: - The version card

/// The version number, built from toy bricks. A little train chugs in and each brick is flicked from its wagons into place, bottom row first.
/// The finished number does a wave, then a knock sends it tumbling and the train comes round again.
struct ToyTrainNumber: View {
    let text: String

    private static let font: [Character: [String]] = [
        "0": [".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."], "1": ["..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."],
        "2": [".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"], "3": ["####.", "....#", "....#", ".###.", "....#", "....#", "####."],
        "4": ["...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."], "5": ["#####", "#....", "####.", "....#", "....#", "#...#", ".###."],
        "6": [".###.", "#....", "#....", "####.", "#...#", "#...#", ".###."], "7": ["#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."],
        "8": [".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."], "9": [".###.", "#...#", "#...#", ".####", "....#", "....#", ".###."],
        ".": ["..", "..", "..", "..", "..", "##", "##"],
        "d": ["....#", "....#", ".####", "#...#", "#...#", "#...#", ".####"], "e": [".....", ".....", ".###.", "#...#", "#####", "#....", ".###."],
        "v": [".....", ".....", "#...#", "#...#", "#...#", ".#.#.", "..#.."],
    ]
    /// Each character its own colour of brick.
    private static let bricks: [RGB] = [(232, 92, 84), (226, 169, 75), (123, 201, 111), (79, 143, 214), (173, 132, 220)]

    var body: some View {
        ToyClock(still: 6.4, period: 13) { ctx, size, t in draw(&ctx, size, t) }
            .accessibilityElement()
            .accessibilityLabel("Version \(text)")
    }

    private func draw(_ ctx: inout GraphicsContext, _ size: CGSize, _ t: Double) {
        var lit: [(x: Int, y: Int, tone: Int)] = [], columns = 0, tone = 0
        for ch in text {
            guard let rows = Self.font[ch] else { continue }
            if columns > 0 { columns += 1 }
            for (y, row) in rows.enumerated() {
                for (x, mark) in row.enumerated() where mark == "#" { lit.append((columns + x, y, ch == "." ? 1 : tone)) }
            }
            columns += rows[0].count
            if ch != "." { tone += 1 }
        }
        guard columns > 0 else { return }
        let w = Double(size.width), h = Double(size.height)
        let cell = min(10.0, (w - 4) / Double(columns))
        let track = h - 7
        let top = max(cell * 0.6, (track - 22 - cell * 7) * 0.5), left = (w - cell * Double(columns)) / 2
        let knock = 10.4

        // The track: sleepers and a rail.
        for i in 0..<Int(w / 9) + 1 { ctx.fill(Path(CGRect(x: Double(i) * 9 + 1, y: track + 1, width: 4, height: 5)), with: shade((110, 82, 60))) }
        ctx.fill(Path(CGRect(x: 0, y: track, width: w, height: 2)), with: shade((150, 160, 172)))

        // The train crosses once while building, then comes back for a bow before the knock.
        func trainX(_ t: Double) -> Double { -110 + (t / 4.6) * (w + 130) }
        let x = trainX(t)

        func brick(_ px: Double, _ py: Double, _ s: Double, _ c: RGB, _ squash: Double = 0, _ spin: Double = 0, _ light: Double = 1) {
            var b = ctx
            b.translateBy(x: px + s / 2, y: py + s)
            b.rotate(by: .radians(spin))
            let bw = s * (1 + squash * 0.35) - 0.7, bh = s * (1 - squash * 0.35) - 0.7
            b.fill(Path(CGRect(x: -bw / 2, y: -bh, width: bw, height: bh)), with: shade(c, light))
            b.fill(Path(CGRect(x: -bw / 2, y: -bh * 0.25, width: bw, height: bh * 0.25)), with: shade(c, light * 0.68))
            b.fill(Path(ellipseIn: CGRect(x: -bw * 0.26, y: -bh - s * 0.16, width: bw * 0.52, height: s * 0.3)), with: shade(c, light * 1.22))
        }

        for (i, c) in lit.enumerated() {
            let n = Double(i)
            let tx = left + Double(c.x) * cell, ty = top + Double(c.y) * cell
            // Thrown when the engine has passed its column; lower rows first.
            let launch = (left + Double(c.x) * cell + 130 - 40) / (w + 130) * 4.6 + Double(6 - c.y) * 0.13 + DitherMath.hash(n * 2.9) * 0.12
            if t < launch { continue }
            let age = t - launch, flight = 0.55
            let color = Self.bricks[c.tone % Self.bricks.count]
            if age < flight {
                let k = age / flight
                let sx = tx - 26, sy = track - 14
                brick(sx + (tx - sx) * k, sy + (ty - sy) * easeOut(k) - sin(k * .pi) * 18, cell, color, 0, (1 - k) * 4)
                continue
            }
            if t < knock {
                let squash = max(0, 1 - (age - flight) / 0.18)
                var light = 1.0, hop = 0.0
                if t > 5.8 {   // the wave, and a sheen along with it
                    let wave = (t - 5.8) * 16 - Double(c.x)
                    if wave > 0 && wave < .pi * 2 { hop = -sin(wave / 2) * 4; light = 1 + sin(wave / 2) * 0.45 }
                    let again = (t - 8.4) * 30 - Double(c.x) - Double(c.y)
                    if again > 0 && again < 4 { light = 1.4 }
                }
                brick(tx, ty + hop, cell, color, squash, 0, light)
            } else {
                // Knocked from the left: each brick tumbles down and off.
                let fall = t - knock - Double(c.x) * 0.025 - DitherMath.hash(n * 4.1) * 0.1
                if fall < 0 { brick(tx, ty, cell, color); continue }
                let vx = (DitherMath.hash(n * 7.3) - 0.2) * 60
                let y = ty - 40 * fall + 260 * fall * fall
                if y < h + 10 { brick(tx + vx * fall, y, cell, color, 0, fall * (DitherMath.hash(n) - 0.5) * 14, max(0.4, 1 - fall)) }
            }
        }

        // The train: an engine and two wagons, drawn over the track.
        func wheel(_ cx: Double, _ r: Double) {
            var p = ctx
            p.translateBy(x: cx, y: track - r + 0.5)
            p.fill(Path(ellipseIn: CGRect(x: -r, y: -r, width: r * 2, height: r * 2)), with: shade((40, 36, 46)))
            p.rotate(by: .radians(x / r))
            p.fill(Path(CGRect(x: -r * 0.8, y: -0.8, width: r * 1.6, height: 1.6)), with: shade((226, 232, 238)))
        }
        if x < w + 10 {
            let engine = x + 62, jig = sin(t * 26) * 0.6
            ctx.fill(Path(CGRect(x: engine, y: track - 14 + jig, width: 26, height: 9)), with: shade((232, 92, 84)))          // boiler
            ctx.fill(Path(CGRect(x: engine - 10, y: track - 22 + jig, width: 12, height: 17)), with: shade((79, 143, 214)))   // cab
            ctx.fill(Path(CGRect(x: engine - 7, y: track - 19 + jig, width: 6, height: 6)), with: shade((250, 232, 170)))
            ctx.fill(Path(CGRect(x: engine + 17, y: track - 21 + jig, width: 6, height: 8)), with: shade((250, 210, 90)))     // funnel
            wheel(engine - 4, 4.5); wheel(engine + 8, 3.5); wheel(engine + 20, 3.5)
            for k in 0..<2 {
                let wx = x + Double(k) * 26
                ctx.fill(Path(CGRect(x: wx, y: track - 11, width: 22, height: 7)), with: shade((168, 104, 58)))
                for b in 0..<3 where x < w * 0.8 { brick(wx + 2 + Double(b) * 6.4, track - 17, 5.6, Self.bricks[(k * 3 + b) % Self.bricks.count]) }
                wheel(wx + 5, 3.2); wheel(wx + 17, 3.2)
                ctx.fill(Path(CGRect(x: wx + 22, y: track - 8, width: 4, height: 1.5)), with: shade((150, 160, 172)))
            }
            for p in 0..<6 {   // smoke
                let age = (t * 2.4 + Double(p) / 6 * 2.4).truncatingRemainder(dividingBy: 2.4) / 2.4
                let r = 2 + age * 6
                ctx.fill(Path(ellipseIn: CGRect(x: engine + 20 - age * 30 - r, y: track - 24 - age * 18 - r, width: r * 2, height: r * 2)),
                         with: shade((220, 226, 232), 1, (1 - age) * 0.5))
            }
        }
    }
}
