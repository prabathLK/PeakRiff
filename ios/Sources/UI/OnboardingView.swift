import SwiftUI

struct OnboardingView: View {
    @EnvironmentObject private var store: LocalStore

    @State private var step: Int = 0
    @State private var selectedGenres: Set<String> = ["phonk_funk"]
    @State private var selectedQuality: AudioQuality = .high

    var body: some View {
        ZStack {
            AmbientBackdropView(palette: .defaultPalette)

            VStack(spacing: 0) {
                Spacer(minLength: 28)

                if step == 0 {
                    welcomeStep
                } else if step == 1 {
                    genreStep
                } else {
                    qualityStep
                }

                Spacer(minLength: 20)

                bottomControls
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 28)
        }
    }

    private var welcomeStep: some View {
        VStack(spacing: 20) {
            PeakRiffLogoGlyph(size: 84)
                .shadow(color: PeakRiffColors.accentIndigo.opacity(0.42), radius: 26, y: 12)

            Text("Welcome to PeakRiff")
                .font(PeakRiffFont.display(30, weight: .heavy))
                .tracking(-0.6)
                .foregroundStyle(PeakRiffColors.textPrimary)

            Text("A fast, private music player with 60–120fps word-synced lyrics, offline downloads, and local-only listening stats. No account or tracking required.")
                .font(PeakRiffFont.body(15))
                .foregroundStyle(PeakRiffColors.textSecondary)
                .multilineTextAlignment(.center)
                .lineSpacing(4)
                .padding(.horizontal, 8)
        }
    }

    private var genreStep: some View {
        VStack(alignment: .leading, spacing: 18) {
            Text("What do you like listening to?")
                .font(PeakRiffFont.display(26, weight: .bold))
                .tracking(-0.5)
                .foregroundStyle(PeakRiffColors.textPrimary)

            Text("Pick one or more genres so Home starts with tracks matched to your taste.")
                .font(PeakRiffFont.body(14))
                .foregroundStyle(PeakRiffColors.textSecondary)

            ScrollView(showsIndicators: false) {
                LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                    ForEach(TasteGenreOption.defaults) { genre in
                        let isSelected = selectedGenres.contains(genre.id)
                        Button {
                            if isSelected && selectedGenres.count > 1 {
                                selectedGenres.remove(genre.id)
                            } else {
                                selectedGenres.insert(genre.id)
                            }
                        } label: {
                            HStack {
                                Text(genre.title)
                                    .font(PeakRiffFont.display(14, weight: .semibold))
                                    .foregroundStyle(isSelected ? .white : PeakRiffColors.textSecondary)
                                    .lineLimit(1)
                                Spacer()
                                if isSelected {
                                    Image(systemName: "checkmark.circle.fill")
                                        .foregroundStyle(PeakRiffColors.accentMint)
                                }
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 14)
                            .background(
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .fill(isSelected ? PeakRiffColors.accentIndigo.opacity(0.28) : PeakRiffColors.surfaceTonal)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .frame(maxHeight: 330)
        }
    }

    private var qualityStep: some View {
        VStack(alignment: .leading, spacing: 18) {
            Text("Preferred audio quality")
                .font(PeakRiffFont.display(26, weight: .bold))
                .tracking(-0.5)
                .foregroundStyle(PeakRiffColors.textPrimary)

            Text("Applies to streaming and default offline downloads. You can change this anytime in Settings.")
                .font(PeakRiffFont.body(14))
                .foregroundStyle(PeakRiffColors.textSecondary)

            VStack(spacing: 12) {
                ForEach(AudioQuality.allCases) { quality in
                    let isSelected = selectedQuality == quality
                    Button {
                        selectedQuality = quality
                    } label: {
                        HStack(spacing: 14) {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(quality.displayName)
                                    .font(PeakRiffFont.display(16, weight: .bold))
                                    .foregroundStyle(PeakRiffColors.textPrimary)
                                Text(quality.targetKbpsDescription)
                                    .font(PeakRiffFont.body(13))
                                    .foregroundStyle(PeakRiffColors.textSecondary)
                            }
                            Spacer()
                            Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                                .font(.system(size: 20))
                                .foregroundStyle(isSelected ? PeakRiffColors.accentMint : PeakRiffColors.textMuted)
                        }
                        .padding(16)
                        .background(
                            RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .fill(isSelected ? PeakRiffColors.accentIndigo.opacity(0.25) : PeakRiffColors.surfaceTonal)
                        )
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }

    private var bottomControls: some View {
        VStack(spacing: 14) {
            HStack(spacing: 6) {
                ForEach(0..<3, id: \.self) { idx in
                    Capsule()
                        .fill(idx == step ? PeakRiffColors.accentIndigo : Color.white.opacity(0.2))
                        .frame(width: idx == step ? 22 : 7, height: 6)
                        .animation(.easeOut(duration: 0.2), value: step)
                }
            }

            HStack(spacing: 12) {
                if step > 0 {
                    Button {
                        withAnimation(.easeInOut(duration: 0.22)) { step -= 1 }
                    } label: {
                        Text("Back")
                            .font(PeakRiffFont.body(15, weight: .semibold))
                            .foregroundStyle(PeakRiffColors.textSecondary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 15)
                            .background(Capsule().fill(PeakRiffColors.surfaceTonal))
                    }
                    .buttonStyle(.plain)
                }

                Button {
                    if step < 2 {
                        withAnimation(.easeInOut(duration: 0.22)) { step += 1 }
                    } else {
                        store.completeOnboarding(genreIds: Array(selectedGenres), quality: selectedQuality)
                    }
                } label: {
                    Text(step == 2 ? "Start Listening" : "Continue")
                        .font(PeakRiffFont.display(15, weight: .bold))
                        .foregroundStyle(.white)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 15)
                        .background(
                            Capsule().fill(
                                LinearGradient(
                                    colors: [PeakRiffColors.accentIndigo, PeakRiffColors.accentViolet],
                                    startPoint: .top,
                                    endPoint: .bottom
                                )
                            )
                        )
                }
                .buttonStyle(.plain)
            }
        }
    }
}
