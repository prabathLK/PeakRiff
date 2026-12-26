import SwiftUI
import UIKit

struct KineticLyricsView: View {
    @EnvironmentObject private var player: AudioPlayerController

    let accentColor: Color
    let onTapSeek: (Int64) -> Void

    @State private var lastScrolledIndex: Int = -1

    var body: some View {
        Group {
            if player.isLoadingLyrics {
                VStack(spacing: 14) {
                    ProgressView()
                        .tint(accentColor)
                        .scaleEffect(1.1)
                    Text("Syncing lyrics…")
                        .font(PeakRiffFont.body(14, weight: .medium))
                        .foregroundStyle(PeakRiffColors.textSecondary)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else if let doc = player.lyrics, doc.isSynced {
                syncedLyricsBody(doc: doc)
            } else if let doc = player.lyrics, let plain = doc.plainText, !plain.isEmpty {
                plainLyricsBody(plain: plain, source: doc.source)
            } else {
                VStack(spacing: 10) {
                    Image(systemName: "quote.bubble")
                        .font(.system(size: 32, weight: .medium))
                        .foregroundStyle(PeakRiffColors.textMuted)
                    Text("No lyrics available")
                        .font(PeakRiffFont.display(17, weight: .bold))
                        .foregroundStyle(.white)
                    Text("Verified lyrics could not be matched for this track.")
                        .font(PeakRiffFont.body(13))
                        .foregroundStyle(PeakRiffColors.textSecondary)
                        .multilineTextAlignment(.center)
                }
                .padding(.horizontal, 28)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
    }

    private func syncedLyricsBody(doc: LyricsDocument) -> some View {
        let lines = doc.lines
        return TimelineView(.animation(minimumInterval: 1.0 / 60.0, paused: !player.isPlaying)) { _ in
            let nowMs = player.interpolatedPositionMs()
            let activeIdx = Self.activeLineIndex(in: lines, atMs: nowMs)

            ScrollViewReader { proxy in
                ScrollView(showsIndicators: false) {
                    LazyVStack(alignment: .leading, spacing: 22) {
                        Color.clear.frame(height: 54)

                        ForEach(Array(lines.enumerated()), id: \.offset) { idx, line in
                            let isActive = idx == activeIdx
                            let distance = activeIdx >= 0 ? abs(idx - activeIdx) : 1
                            let isPast = activeIdx >= 0 && idx < activeIdx
                            let lineEndMs: Int64 = (idx + 1 < lines.count)
                                ? lines[idx + 1].timeMs
                                : (player.durationMs > line.timeMs ? player.durationMs : line.timeMs + 4_500)

                            KineticLyricLineRow(
                                line: line,
                                isActive: isActive,
                                isPast: isPast,
                                distance: distance,
                                nowMs: nowMs,
                                lineEndMs: lineEndMs,
                                accentColor: accentColor
                            )
                            .id(idx)
                            .contentShape(Rectangle())
                            .onTapGesture {
                                UIImpactFeedbackGenerator(style: .light).impactOccurred()
                                onTapSeek(line.timeMs)
                            }
                        }

                        // Subtle source attribution footer
                        Text("Source · \(doc.source)")
                            .font(PeakRiffFont.body(11.5, weight: .medium))
                            .foregroundStyle(PeakRiffColors.textMuted)
                            .padding(.top, 12)

                        Color.clear.frame(height: 96)
                    }
                    .padding(.horizontal, 22)
                }
                .mask(verticalFadeMask)
                .onChange(of: activeIdx) { newIdx in
                    guard newIdx >= 0, newIdx != lastScrolledIndex else { return }
                    lastScrolledIndex = newIdx
                    withAnimation(.spring(response: 0.46, dampingFraction: 0.86)) {
                        proxy.scrollTo(newIdx, anchor: .center)
                    }
                }
                .onAppear {
                    let initialIdx = Self.activeLineIndex(in: lines, atMs: player.interpolatedPositionMs())
                    if initialIdx >= 0 {
                        lastScrolledIndex = initialIdx
                        DispatchQueue.main.async {
                            proxy.scrollTo(initialIdx, anchor: .center)
                        }
                    }
                }
            }
        }
    }

    private func plainLyricsBody(plain: String, source: String) -> some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 16) {
                Color.clear.frame(height: 24)
                Text(plain)
                    .font(PeakRiffFont.display(20, weight: .semibold))
                    .foregroundStyle(Color.white.opacity(0.88))
                    .lineSpacing(10)
                    .frame(maxWidth: .infinity, alignment: .leading)

                Text("Source · \(source) (unsynced)")
                    .font(PeakRiffFont.body(11.5, weight: .medium))
                    .foregroundStyle(PeakRiffColors.textMuted)
                    .padding(.top, 12)

                Color.clear.frame(height: 70)
            }
            .padding(.horizontal, 22)
        }
        .mask(verticalFadeMask)
    }

    private var verticalFadeMask: some View {
        LinearGradient(
            stops: [
                .init(color: .clear, location: 0.0),
                .init(color: .white, location: 0.10),
                .init(color: .white, location: 0.88),
                .init(color: .clear, location: 1.0),
            ],
            startPoint: .top,
            endPoint: .bottom
        )
    }

    static func activeLineIndex(in lines: [LyricLine], atMs nowMs: Int64) -> Int {
        guard !lines.isEmpty else { return -1 }
        let leadMs: Int64 = 120
        let target = nowMs + leadMs
        var lo = 0
        var hi = lines.count - 1
        var result = -1
        while lo <= hi {
            let mid = (lo + hi) / 2
            if lines[mid].timeMs <= target {
                result = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return result
    }
}

private struct KineticLyricLineRow: View {
    let line: LyricLine
    let isActive: Bool
    let isPast: Bool
    let distance: Int
    let nowMs: Int64
    let lineEndMs: Int64
    let accentColor: Color

    var body: some View {
        Group {
            if isActive && line.hasWordTimings {
                LyricsWordFlowLayout(horizontalSpacing: 7, verticalSpacing: 4) {
                    ForEach(Array(line.words.enumerated()), id: \.offset) { _, word in
                        let duration = max(120, word.endMs - word.startMs)
                        let rawProgress = Double(nowMs - word.startMs) / Double(duration)
                        let p = min(1.0, max(0.0, rawProgress))
                        let isSung = nowMs >= word.startMs

                        Text(word.text)
                            .font(PeakRiffFont.display(25, weight: .bold))
                            .tracking(-0.3)
                            .foregroundStyle(
                                Color.white.opacity(isSung ? (0.58 + 0.42 * p) : 0.36)
                            )
                            .scaleEffect(isSung ? (1.0 + 0.035 * sin(p * .pi)) : 0.985, anchor: .bottom)
                            .offset(y: isSung ? (-2.0 * p) : 0)
                            .shadow(
                                color: isSung ? accentColor.opacity(0.45 * p) : .clear,
                                radius: isSung ? 10 : 0,
                                x: 0,
                                y: 0
                            )
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            } else if isActive {
                let lineDuration = max(400, lineEndMs - line.timeMs)
                let progress = min(1.0, max(0.0, Double(nowMs - line.timeMs) / Double(lineDuration)))
                Text(line.text)
                    .font(PeakRiffFont.display(25, weight: .bold))
                    .tracking(-0.3)
                    .foregroundStyle(Color.white.opacity(0.88 + 0.12 * progress))
                    .shadow(color: accentColor.opacity(0.38), radius: 10, x: 0, y: 0)
                    .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                let inactiveOpacity: Double = {
                    if isPast { return 0.34 }
                    if distance == 1 { return 0.54 }
                    if distance == 2 { return 0.40 }
                    return 0.28
                }()
                Text(line.text)
                    .font(PeakRiffFont.display(22, weight: .semibold))
                    .tracking(-0.2)
                    .foregroundStyle(Color.white.opacity(inactiveOpacity))
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .scaleEffect(isActive ? 1.0 : 0.96, anchor: .leading)
        .animation(.easeOut(duration: 0.24), value: isActive)
    }
}

/// Zero-blur GPU-friendly flow layout for word-by-word kinetic lyrics wrapping cleanly across lines.
private struct LyricsWordFlowLayout: Layout {
    var horizontalSpacing: CGFloat = 6
    var verticalSpacing: CGFloat = 4

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let maxWidth = proposal.width ?? .infinity
        var rowWidth: CGFloat = 0
        var rowHeight: CGFloat = 0
        var totalHeight: CGFloat = 0
        var widestRow: CGFloat = 0

        for sub in subviews {
            let size = sub.sizeThatFits(.unspecified)
            if rowWidth > 0 && rowWidth + horizontalSpacing + size.width > maxWidth {
                widestRow = max(widestRow, rowWidth)
                totalHeight += rowHeight + verticalSpacing
                rowWidth = size.width
                rowHeight = size.height
            } else {
                rowWidth = rowWidth > 0 ? rowWidth + horizontalSpacing + size.width : size.width
                rowHeight = max(rowHeight, size.height)
            }
        }
        widestRow = max(widestRow, rowWidth)
        totalHeight += rowHeight
        return CGSize(width: maxWidth.isFinite ? maxWidth : widestRow, height: totalHeight)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX
        var y = bounds.minY
        var rowHeight: CGFloat = 0

        for sub in subviews {
            let size = sub.sizeThatFits(.unspecified)
            if x > bounds.minX && x + size.width > bounds.maxX {
                x = bounds.minX
                y += rowHeight + verticalSpacing
                rowHeight = 0
            }
            sub.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(size))
            x += size.width + horizontalSpacing
            rowHeight = max(rowHeight, size.height)
        }
    }
}
