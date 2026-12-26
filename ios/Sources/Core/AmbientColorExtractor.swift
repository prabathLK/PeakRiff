import CoreImage
import SwiftUI
import UIKit

struct AmbientPalette: Equatable, Sendable {
    let topHex: UInt32
    let midHex: UInt32
    let accentHex: UInt32

    static let defaultPalette = AmbientPalette(
        topHex: 0x1E2244,
        midHex: 0x0D1020,
        accentHex: 0x5E6BFF
    )

    var topColor: Color { Color(hex: topHex) }
    var midColor: Color { Color(hex: midHex) }
    var accentColor: Color { Color(hex: accentHex) }
}

enum AmbientColorExtractor {
    private static let ciContext = CIContext(options: [.workingColorSpace: NSNull()])

    static func extract(from urlString: String?) async -> AmbientPalette {
        guard let urlString, let url = URL(string: urlString) else {
            return .defaultPalette
        }
        guard let (data, _) = try? await RemoteEndpoints.sharedSession.data(from: url),
              let uiImage = UIImage(data: data) else {
            return .defaultPalette
        }
        return extract(from: uiImage)
    }

    static func extract(from image: UIImage) -> AmbientPalette {
        guard let ciImage = CIImage(image: image) else { return .defaultPalette }
        let extent = ciImage.extent
        guard extent.width > 0, extent.height > 0 else { return .defaultPalette }

        let filter = CIFilter(name: "CIAreaAverage")
        filter?.setValue(ciImage, forKey: kCIInputImageKey)
        filter?.setValue(CIVector(cgRect: extent), forKey: kCIInputExtentKey)
        guard let output = filter?.outputImage else { return .defaultPalette }

        var bitmap = [UInt8](repeating: 0, count: 4)
        ciContext.render(
            output,
            toBitmap: &bitmap,
            rowBytes: 4,
            bounds: CGRect(x: 0, y: 0, width: 1, height: 1),
            format: .RGBA8,
            colorSpace: CGColorSpaceCreateDeviceRGB()
        )
        return tuneForOLED(r: Double(bitmap[0]) / 255.0, g: Double(bitmap[1]) / 255.0, b: Double(bitmap[2]) / 255.0)
    }

    /// Tunes extracted RGB so dark ambient backgrounds stay rich & harmonious, never muddy olive/brown.
    static func tuneForOLED(r: Double, g: Double, b: Double) -> AmbientPalette {
        let color = UIColor(red: r, green: g, blue: b, alpha: 1.0)
        var h: CGFloat = 0
        var s: CGFloat = 0
        var v: CGFloat = 0
        var a: CGFloat = 0
        color.getHue(&h, saturation: &s, brightness: &v, alpha: &a)

        // Avoid muddy yellow-green / olive band (hue 0.13 ... 0.27 in 0..1 space)
        var tunedH = Double(h)
        if tunedH > 0.13 && tunedH < 0.27 {
            tunedH = tunedH < 0.20 ? 0.08 : 0.44
        }

        // Clamp saturation and brightness for rich dark OLED surfaces
        let baseSat = min(0.76, max(0.32, Double(s)))
        let topColor = UIColor(hue: tunedH, saturation: min(0.68, baseSat), brightness: 0.26, alpha: 1.0)
        let midColor = UIColor(hue: tunedH, saturation: min(0.58, baseSat * 0.85), brightness: 0.12, alpha: 1.0)
        let accent = UIColor(hue: tunedH, saturation: min(0.82, max(0.48, baseSat)), brightness: 0.92, alpha: 1.0)

        return AmbientPalette(
            topHex: topColor.toHex24(),
            midHex: midColor.toHex24(),
            accentHex: accent.toHex24()
        )
    }
}

private extension UIColor {
    func toHex24() -> UInt32 {
        var r: CGFloat = 0
        var g: CGFloat = 0
        var b: CGFloat = 0
        var a: CGFloat = 0
        getRed(&r, green: &g, blue: &b, alpha: &a)
        let ri = UInt32(max(0, min(255, Int((r * 255.0).rounded()))))
        let gi = UInt32(max(0, min(255, Int((g * 255.0).rounded()))))
        let bi = UInt32(max(0, min(255, Int((b * 255.0).rounded()))))
        return (ri << 16) | (gi << 8) | bi
    }
}
