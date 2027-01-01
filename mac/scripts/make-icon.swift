// Draws the OpenBuds mark (the Android launcher icon) as a macOS app icon.
// Usage: swift make-icon.swift <output.iconset>
import AppKit

/// The cookie outline from ic_launcher_foreground.xml, on Android's 108-unit icon canvas.
let cookie = "M54.00,27.96 L55.45,28.16 L56.85,28.72 L58.15,29.57 L59.34,30.60 L60.43,31.69 L61.45,32.71 L62.46,33.57 L63.53,34.21 L64.70,34.64 L66.00,34.90 L67.44,35.06 L68.96,35.24 L70.51,35.52 L71.99,36.01 L73.30,36.75 L74.36,37.76 L75.11,39.02 L75.54,40.46 L75.69,42.01 L75.62,43.59 L75.45,45.11 L75.29,46.55 L75.25,47.88 L75.41,49.11 L75.80,50.30 L76.42,51.47 L77.18,52.70 L78.00,54.00 L78.74,55.39 L79.28,56.85 L79.52,58.34 L79.39,59.79 L78.87,61.17 L78.01,62.40 L76.89,63.48 L75.62,64.41 L74.32,65.23 L73.10,66.00 L72.04,66.80 L71.17,67.69 L70.49,68.74 L69.95,69.95 L69.47,71.31 L68.96,72.76 L68.34,74.21 L67.54,75.54 L66.52,76.65 L65.30,77.46 L63.91,77.91 L62.40,78.01 L60.86,77.81 L59.34,77.40 L57.89,76.89 L56.53,76.42 L55.24,76.08 L54.00,75.96 L52.76,76.08 L51.47,76.42 L50.11,76.89 L48.66,77.40 L47.14,77.81 L45.60,78.01 L44.09,77.91 L42.70,77.46 L41.48,76.65 L40.46,75.54 L39.66,74.21 L39.04,72.76 L38.53,71.31 L38.05,69.95 L37.51,68.74 L36.83,67.69 L35.96,66.80 L34.90,66.00 L33.68,65.23 L32.38,64.41 L31.11,63.48 L29.99,62.40 L29.13,61.17 L28.61,59.79 L28.48,58.34 L28.72,56.85 L29.26,55.39 L30.00,54.00 L30.82,52.70 L31.58,51.47 L32.20,50.30 L32.59,49.11 L32.75,47.88 L32.71,46.55 L32.55,45.11 L32.38,43.59 L32.31,42.01 L32.46,40.46 L32.89,39.02 L33.64,37.76 L34.70,36.75 L36.01,36.01 L37.49,35.52 L39.04,35.24 L40.56,35.06 L42.00,34.90 L43.30,34.64 L44.47,34.21 L45.54,33.57 L46.55,32.71 L47.57,31.69 L48.66,30.60 L49.85,29.57 L51.15,28.72 L52.55,28.16Z"

func color(_ rgb: UInt32) -> CGColor {
    CGColor(srgbRed: CGFloat(rgb >> 16 & 0xFF) / 255, green: CGFloat(rgb >> 8 & 0xFF) / 255, blue: CGFloat(rgb & 0xFF) / 255, alpha: 1)
}

func render(_ pixels: Int) -> Data {
    let context = CGContext(data: nil, width: pixels, height: pixels, bitsPerComponent: 8, bytesPerRow: 0,
                            space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
    let k = CGFloat(pixels) / 1024
    context.scaleBy(x: k, y: k)
    // Apple's icon grid: an 824-point rounded square centred on a 1024-point canvas.
    let plate = CGRect(x: 100, y: 100, width: 824, height: 824)
    context.addPath(CGPath(roundedRect: plate, cornerWidth: 185, cornerHeight: 185, transform: nil))
    context.setFillColor(color(0xE4DCFF))
    context.fillPath()

    // Android shows the middle 72 of the 108 units; map those onto the plate, y pointing down.
    context.translateBy(x: 512, y: 512)
    context.scaleBy(x: 824.0 / 72, y: -824.0 / 72)
    context.translateBy(x: -54, y: -54)
    context.setStrokeColor(color(0x1B1A21))
    context.setLineWidth(2.2)
    context.setLineJoin(.round)

    let points = cookie.dropLast().split(separator: " ").map { pair -> CGPoint in
        let xy = pair.dropFirst().split(separator: ",").map { Double($0)! }
        return CGPoint(x: xy[0], y: xy[1])
    }
    let outline = CGMutablePath()
    outline.addLines(between: points)
    outline.closeSubpath()
    for (path, fill) in [(outline as CGPath, color(0x5B3FD6)), (CGPath(ellipseIn: CGRect(x: 45.5, y: 45.5, width: 17, height: 17), transform: nil), color(0xD4F55C))] {
        context.addPath(path)
        context.setFillColor(fill)
        context.drawPath(using: .fillStroke)
    }
    return NSBitmapImageRep(cgImage: context.makeImage()!).representation(using: .png, properties: [:])!
}

let folder = URL(filePath: CommandLine.arguments[1])
try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
for size in [16, 32, 128, 256, 512] {
    try render(size).write(to: folder.appending(path: "icon_\(size)x\(size).png"))
    try render(size * 2).write(to: folder.appending(path: "icon_\(size)x\(size)@2x.png"))
}
