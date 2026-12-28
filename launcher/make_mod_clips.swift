// Turns the frames recorded by the game (-Dbetavk.test=modclips) into the looping clips and still pictures of the launcher's Mods page.
// Usage, from the repository: swift launcher/make_mod_clips.swift <folder with one folder of frames per mod>
import AppKit
import AVFoundation

let root = URL(fileURLWithPath: CommandLine.arguments[1])
let out = URL(fileURLWithPath: "launcher/Mods")
let still = ["inventory": 10, "lods": 80]   // the frame shown as the still picture; 48 otherwise
let size = (width: 960, height: 600)

func image(_ url: URL) -> CGImage? { NSImage(contentsOf: url)?.cgImage(forProposedRect: nil, context: nil, hints: nil) }

/// An arrow with its tip at (x, y), and a ring that spreads out while clicking.
func drawPointer(_ c: CGContext, x: Double, y: Double, click: Double) {
    if click > 0 {
        let r = 6 + click * 3
        c.setStrokeColor(CGColor(gray: 1, alpha: 1 - click / 9))
        c.setLineWidth(3)
        c.strokeEllipse(in: CGRect(x: x - r, y: y - r, width: r * 2, height: r * 2))
    }
    let shape: [(Double, Double)] = [(0, 0), (0, -30), (7, -23), (12, -34), (18, -31), (13, -21), (22, -21)]
    c.beginPath()
    c.move(to: CGPoint(x: x, y: y))
    for point in shape.dropFirst() { c.addLine(to: CGPoint(x: x + point.0, y: y + point.1)) }
    c.closePath()
    c.setFillColor(CGColor(gray: 1, alpha: 1))
    c.setStrokeColor(CGColor(gray: 0, alpha: 1))
    c.setLineWidth(2.5)
    c.drawPath(using: .fillStroke)
}

for dir in (try FileManager.default.contentsOfDirectory(at: root, includingPropertiesForKeys: nil)).sorted(by: { $0.path < $1.path }) where dir.hasDirectoryPath {
    let id = dir.lastPathComponent
    let frames = (try FileManager.default.contentsOfDirectory(at: dir, includingPropertiesForKeys: nil)).filter { $0.pathExtension == "png" }.sorted { $0.path < $1.path }
    guard !frames.isEmpty else { continue }
    let movie = out.appendingPathComponent("\(id).mp4")
    try? FileManager.default.removeItem(at: movie)
    let writer = try AVAssetWriter(outputURL: movie, fileType: .mp4)
    let input = AVAssetWriterInput(mediaType: .video, outputSettings: [
        AVVideoCodecKey: AVVideoCodecType.h264, AVVideoWidthKey: size.width, AVVideoHeightKey: size.height,
        AVVideoCompressionPropertiesKey: [AVVideoAverageBitRateKey: 1_800_000],
    ])
    let adaptor = AVAssetWriterInputPixelBufferAdaptor(assetWriterInput: input, sourcePixelBufferAttributes: [
        kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32ARGB, kCVPixelBufferWidthKey as String: size.width, kCVPixelBufferHeightKey as String: size.height,
    ])
    writer.add(input)
    writer.startWriting()
    writer.startSession(atSourceTime: .zero)
    // the mouse pointer, which the game's own pictures do not have: "frame x y click" from the top left
    var pointer: [Int: (x: Double, y: Double, click: Double)] = [:]
    for line in (try? String(contentsOf: dir.appendingPathComponent("pointer.txt"), encoding: .utf8))?.split(separator: "\n") ?? [] {
        let v = line.split(separator: " ").compactMap { Double($0) }
        if v.count == 4 { pointer[Int(v[0])] = (v[1], v[2], v[3]) }
    }
    for (n, url) in frames.enumerated() {
        guard let source = image(url), let pool = adaptor.pixelBufferPool else { continue }
        var buffer: CVPixelBuffer?
        CVPixelBufferPoolCreatePixelBuffer(nil, pool, &buffer)
        guard let buffer else { continue }
        CVPixelBufferLockBaseAddress(buffer, [])
        let context = CGContext(data: CVPixelBufferGetBaseAddress(buffer), width: size.width, height: size.height, bitsPerComponent: 8,
                                bytesPerRow: CVPixelBufferGetBytesPerRow(buffer), space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipFirst.rawValue)!
        context.draw(source, in: CGRect(x: 0, y: 0, width: size.width, height: size.height))
        if let p = pointer[n] { drawPointer(context, x: p.x, y: Double(size.height) - p.y, click: p.click) }
        CVPixelBufferUnlockBaseAddress(buffer, [])
        while !input.isReadyForMoreMediaData { Thread.sleep(forTimeInterval: 0.005) }
        adaptor.append(buffer, withPresentationTime: CMTime(value: CMTimeValue(n), timescale: 24))
    }
    input.markAsFinished()
    let done = DispatchSemaphore(value: 0)
    writer.finishWriting { done.signal() }
    done.wait()
    let poster = frames[min(still[id] ?? 48, frames.count - 1)]
    if let source = image(poster), let jpg = NSBitmapImageRep(cgImage: source).representation(using: .jpeg, properties: [.compressionFactor: 0.85]) {
        try jpg.write(to: out.appendingPathComponent("\(id).jpg"))
    }
    print("\(id): \(frames.count) frames")
}
