import SwiftUI

enum PeakRiffColors {
    static let background = Color(hex: 0x000000)
    static let surfaceBase = Color(hex: 0x0B0C10)
    static let surfaceElevated = Color(hex: 0x15171E)
    static let surfaceTonal = Color.white.opacity(0.065)
    static let accentIndigo = Color(hex: 0x5E6BFF)
    static let accentViolet = Color(hex: 0x4F46E5)
    static let accentMint = Color(hex: 0x1FD1A5)
    static let textPrimary = Color(hex: 0xF5F7FB)
    static let textSecondary = Color(hex: 0x9CA3AF)
    static let textMuted = Color(hex: 0x6B7280)
}

enum PeakRiffFont {
    static func display(_ size: CGFloat, weight: Font.Weight = .bold) -> Font {
        let name: String
        switch weight {
        case .heavy, .black: name = "PlusJakartaSans-ExtraBold"
        case .bold: name = "PlusJakartaSans-Bold"
        case .semibold: name = "PlusJakartaSans-SemiBold"
        default: name = "PlusJakartaSans-Medium"
        }
        return .custom(name, size: size)
    }

    static func body(_ size: CGFloat, weight: Font.Weight = .regular) -> Font {
        let name: String
        switch weight {
        case .bold: name = "Inter-Bold"
        case .semibold: name = "Inter-SemiBold"
        case .medium: name = "Inter-Medium"
        default: name = "Inter-Regular"
        }
        return .custom(name, size: size)
    }
}

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}

struct PeakRiffLogoGlyph: View {
    let size: CGFloat

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: size * 0.25, style: .continuous)
                .fill(
                    LinearGradient(
                        colors: [PeakRiffColors.accentViolet, PeakRiffColors.accentIndigo, PeakRiffColors.accentMint],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                )
            GeometryReader { geo in
                let s = min(geo.size.width, geo.size.height) / 108.0
                ZStack {
                    RoundedRectangle(cornerRadius: 3.5 * s, style: .continuous)
                        .fill(Color.white.opacity(0.72))
                        .frame(width: 7 * s, height: 21 * s)
                        .position(x: 32.5 * s, y: 63.5 * s)

                    RoundedRectangle(cornerRadius: 3.5 * s, style: .continuous)
                        .fill(Color.white)
                        .frame(width: 7 * s, height: 27 * s)
                        .position(x: 75.5 * s, y: 60.5 * s)

                    Path { p in
                        p.move(to: CGPoint(x: 40 * s, y: 70 * s))
                        p.addLine(to: CGPoint(x: 50 * s, y: 36 * s))
                        p.addLine(to: CGPoint(x: 57.5 * s, y: 58 * s))
                        p.addLine(to: CGPoint(x: 63 * s, y: 45 * s))
                        p.addLine(to: CGPoint(x: 68 * s, y: 70 * s))
                    }
                    .stroke(Color.white, style: StrokeStyle(lineWidth: 6.4 * s, lineCap: .round, lineJoin: .round))
                }
            }
        }
        .frame(width: size, height: size)
    }
}

struct SquirclePlayButton: View {
    let isPlaying: Bool
    let isBuffering: Bool
    let size: CGFloat
    let accent: Color
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            ZStack {
                RoundedRectangle(cornerRadius: isPlaying ? size * 0.30 : size * 0.50, style: .continuous)
                    .fill(
                        LinearGradient(
                            colors: [accent, PeakRiffColors.accentMint],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                if isBuffering {
                    ProgressView()
                        .tint(.black)
                } else {
                    Image(systemName: isPlaying ? "pause.fill" : "play.fill")
                        .font(.system(size: size * 0.36, weight: .bold))
                        .foregroundStyle(Color.black)
                        .offset(x: isPlaying ? 0 : size * 0.03)
                }
            }
            .frame(width: size, height: size)
            .animation(.spring(response: 0.34, dampingFraction: 0.72), value: isPlaying)
        }
        .buttonStyle(.plain)
    }
}

struct TrackArtworkView: View {
    let urlString: String?
    let size: CGFloat
    var cornerRadius: CGFloat = 12

    var body: some View {
        Group {
            if let urlString, let url = URL(string: urlString) {
                AsyncImage(url: url, transaction: Transaction(animation: .easeOut(duration: 0.2))) { phase in
                    switch phase {
                    case .success(let image):
                        image
                            .resizable()
                            .aspectRatio(contentMode: .fill)
                    default:
                        placeholder
                    }
                }
            } else {
                placeholder
            }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
    }

    private var placeholder: some View {
        ZStack {
            PeakRiffColors.surfaceElevated
            Image(systemName: "music.note")
                .font(.system(size: size * 0.32, weight: .semibold))
                .foregroundStyle(PeakRiffColors.textMuted)
        }
    }
}

struct AmbientBackdropView: View {
    let palette: AmbientPalette

    var body: some View {
        LinearGradient(
            stops: [
                .init(color: palette.topColor.opacity(0.92), location: 0.0),
                .init(color: palette.midColor.opacity(0.62), location: 0.36),
                .init(color: Color(hex: 0x050507), location: 0.72),
                .init(color: PeakRiffColors.background, location: 1.0),
            ],
            startPoint: .top,
            endPoint: .bottom
        )
        .ignoresSafeArea()
    }
}
