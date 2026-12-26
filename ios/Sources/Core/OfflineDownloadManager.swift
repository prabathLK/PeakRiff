import Foundation

@MainActor
final class OfflineDownloadManager: ObservableObject {
    static let shared = OfflineDownloadManager()

    @Published private(set) var activeDownloads: [DownloadTaskProgress] = []

    var activeCount: Int {
        activeDownloads.filter { !$0.isCompleted && $0.errorMessage == nil }.count
    }

    func enqueue(track: Track, quality: AudioQuality, store: LocalStore = .shared) {
        guard !activeDownloads.contains(where: { $0.id == track.id && !$0.isCompleted && $0.errorMessage == nil }) else {
            return
        }
        activeDownloads.removeAll { $0.id == track.id }
        let entry = DownloadTaskProgress(
            id: track.id,
            track: track,
            receivedBytes: 0,
            totalBytes: 0,
            statusText: "Resolving \(quality.displayName)…",
            isCompleted: false,
            errorMessage: nil
        )
        activeDownloads.append(entry)

        Task {
            await performDownload(track: track, quality: quality, store: store)
        }
    }

    func enqueuePlaylist(tracks: [Track], quality: AudioQuality, store: LocalStore = .shared) {
        for track in tracks where !store.isDownloaded(track.id) {
            enqueue(track: track, quality: quality, store: store)
        }
    }

    private func performDownload(track: Track, quality: AudioQuality, store: LocalStore) async {
        do {
            let descriptor = try await StreamResolver.shared.resolve(track: track, quality: quality)
            if descriptor.isHLS {
                throw RemoteError.unplayable("HLS stream cannot be saved as a single file — try Normal or Saver quality")
            }

            update(trackId: track.id) {
                $0.totalBytes = descriptor.contentLength ?? 0
                $0.statusText = "Downloading…"
            }

            var req = URLRequest(url: descriptor.url, timeoutInterval: 90)
            req.setValue(descriptor.userAgent, forHTTPHeaderField: "User-Agent")

            let (bytesStream, response) = try await RemoteEndpoints.sharedSession.bytes(for: req)
            guard let http = response as? HTTPURLResponse, (200..<300).contains(http.statusCode) else {
                throw RemoteError.httpStatus((response as? HTTPURLResponse)?.statusCode ?? 0, "download")
            }

            let expectedTotal = response.expectedContentLength > 0
                ? response.expectedContentLength
                : (descriptor.contentLength ?? 0)
            update(trackId: track.id) { $0.totalBytes = expectedTotal }

            let safeName = track.remoteId.replacingOccurrences(of: #"[^A-Za-z0-9_-]"#, with: "_", options: .regularExpression) + ".m4a"
            let destURL = store.downloadsDirectory.appendingPathComponent(safeName)
            let tempURL = store.downloadsDirectory.appendingPathComponent(safeName + ".part")
            try? FileManager.default.removeItem(at: tempURL)
            FileManager.default.createFile(atPath: tempURL.path, contents: nil)

            let handle = try FileHandle(forWritingTo: tempURL)
            defer { try? handle.close() }

            var buffer = Data()
            buffer.reserveCapacity(65_536)
            var received: Int64 = 0
            var lastUIUpdate = Date.distantPast

            for try await byte in bytesStream {
                buffer.append(byte)
                received += 1
                if buffer.count >= 65_536 {
                    try handle.write(contentsOf: buffer)
                    buffer.removeAll(keepingCapacity: true)
                    let now = Date()
                    if now.timeIntervalSince(lastUIUpdate) >= 0.15 {
                        lastUIUpdate = now
                        let recCopy = received
                        update(trackId: track.id) { $0.receivedBytes = recCopy }
                    }
                }
            }
            if !buffer.isEmpty {
                try handle.write(contentsOf: buffer)
            }
            try handle.close()

            try? FileManager.default.removeItem(at: destURL)
            try FileManager.default.moveItem(at: tempURL, to: destURL)

            store.registerOfflineDownload(track: track, fileName: safeName)
            let finalBytes = received
            update(trackId: track.id) {
                $0.receivedBytes = finalBytes
                $0.totalBytes = max(finalBytes, $0.totalBytes)
                $0.statusText = "Saved offline"
                $0.isCompleted = true
            }

            try? await Task.sleep(nanoseconds: 2_600_000_000)
            activeDownloads.removeAll { $0.id == track.id && $0.isCompleted }
        } catch {
            update(trackId: track.id) {
                $0.statusText = "Failed"
                $0.errorMessage = error.localizedDescription
            }
            try? await Task.sleep(nanoseconds: 4_000_000_000)
            activeDownloads.removeAll { $0.id == track.id && $0.errorMessage != nil }
        }
    }

    private func update(trackId: String, mutate: (inout DownloadTaskProgress) -> Void) {
        if let idx = activeDownloads.firstIndex(where: { $0.id == trackId }) {
            mutate(&activeDownloads[idx])
        }
    }
}
