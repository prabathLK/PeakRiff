import Foundation

struct ClientProfile: Sendable {
    let profileId: String
    let clientName: String
    let clientVersion: String
    let clientNameHeader: String
    let userAgent: String
    let host: String
    let origin: String
    let stringClientFields: [String: String]
    let intClientFields: [String: Int]
    let sendOriginHeaders: Bool
}

enum RemoteError: Error, LocalizedError {
    case invalidURL
    case httpStatus(Int, String)
    case invalidJSON
    case unplayable(String)

    var errorDescription: String? {
        switch self {
        case .invalidURL: return "Invalid service URL"
        case .httpStatus(let code, let ctx): return "Network request failed (HTTP \(code)) for \(ctx)"
        case .invalidJSON: return "Unable to decode service response"
        case .unplayable(let msg): return msg
        }
    }
}

actor VisitorDataStore {
    static let shared = VisitorDataStore()

    private struct Entry {
        let value: String?
        let fetchedAt: Date
    }

    private var cache: [String: Entry] = [:]
    private let ttl: TimeInterval = 25 * 60
    private let negativeTTL: TimeInterval = 5 * 60

    func getOrFetch(profile: ClientProfile, session: URLSession) async -> String? {
        if let entry = cache[profile.clientName] {
            let maxAge = entry.value != nil ? ttl : negativeTTL
            if Date().timeIntervalSince(entry.fetchedAt) < maxAge {
                return entry.value
            }
        }
        let fresh = await fetchFresh(profile: profile, session: session)
        cache[profile.clientName] = Entry(value: fresh, fetchedAt: Date())
        return fresh
    }

    func updateIfPresent(profile: ClientProfile, root: [String: Any]) {
        if let ctx = root["responseContext"] as? [String: Any],
           let vd = ctx["visitorData"] as? String,
           vd.count >= 12 {
            cache[profile.clientName] = Entry(value: vd, fetchedAt: Date())
        }
    }

    func invalidate(clientName: String? = nil) {
        if let name = clientName {
            cache.removeValue(forKey: name)
        } else {
            cache.removeAll()
        }
    }

    private func fetchFresh(profile: ClientProfile, session: URLSession) async -> String? {
        guard let url = URL(string: "https://\(profile.host)/youtubei/v1/visitor_id?prettyPrint=false") else {
            return nil
        }
        var clientDict: [String: Any] = [
            "clientName": profile.clientName,
            "clientVersion": profile.clientVersion,
            "hl": "en",
            "gl": "US",
        ]
        for (k, v) in profile.stringClientFields { clientDict[k] = v }
        for (k, v) in profile.intClientFields { clientDict[k] = v }

        let body: [String: Any] = ["context": ["client": clientDict]]
        guard let bodyData = try? JSONSerialization.data(withJSONObject: body) else { return nil }

        var request = URLRequest(url: url, timeoutInterval: 6)
        request.httpMethod = "POST"
        request.httpBody = bodyData
        request.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        request.setValue(profile.userAgent, forHTTPHeaderField: "User-Agent")
        request.setValue(profile.clientNameHeader, forHTTPHeaderField: "X-YouTube-Client-Name")
        request.setValue(profile.clientVersion, forHTTPHeaderField: "X-YouTube-Client-Version")

        guard let (data, resp) = try? await session.data(for: request),
              let http = resp as? HTTPURLResponse,
              (200..<300).contains(http.statusCode),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let ctx = root["responseContext"] as? [String: Any],
              let vd = ctx["visitorData"] as? String,
              !vd.isEmpty else {
            return nil
        }
        return vd
    }
}

enum RemoteEndpoints {
    static let primaryMusicHost = "music.youtube.com"
    static let primaryMusicOrigin = "https://music.youtube.com"
    static let apiHost = "youtubei.googleapis.com"
    static let apiOrigin = "https://www.youtube.com"

    static let sharedSession: URLSession = {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 14
        config.timeoutIntervalForResource = 60
        config.requestCachePolicy = .reloadIgnoringLocalCacheData
        config.waitsForConnectivity = true
        return URLSession(configuration: config)
    }()

    static let browseProfile = ClientProfile(
        profileId: "web_catalog",
        clientName: "WEB_REMIX",
        clientVersion: "1.20261101.01.00",
        clientNameHeader: "67",
        userAgent: "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.2 Safari/605.1.15",
        host: primaryMusicHost,
        origin: primaryMusicOrigin,
        stringClientFields: [:],
        intClientFields: [:],
        sendOriginHeaders: true
    )

    /// Native iOS client profile — returns Apple AVPlayer-friendly audio/mp4 (AAC M4A) and HLS streams.
    static let iosProfile = ClientProfile(
        profileId: "profile_ios",
        clientName: "IOS",
        clientVersion: "20.10.4",
        clientNameHeader: "5",
        userAgent: "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3 like Mac OS X)",
        host: apiHost,
        origin: apiOrigin,
        stringClientFields: [
            "deviceMake": "Apple",
            "deviceModel": "iPhone16,2",
            "osName": "iPhone",
            "osVersion": "18.3.1.22D72",
        ],
        intClientFields: [:],
        sendOriginHeaders: false
    )

    static let spatialProfile = ClientProfile(
        profileId: "profile_spatial",
        clientName: "VISIONOS",
        clientVersion: "1.02",
        clientNameHeader: "101",
        userAgent: "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15",
        host: apiHost,
        origin: apiOrigin,
        stringClientFields: [
            "deviceMake": "Apple",
            "deviceModel": "RealityDevice17,1",
            "osName": "visionOS",
            "osVersion": "26.5.23O471",
        ],
        intClientFields: [:],
        sendOriginHeaders: false
    )

    static let vrNextProfile = ClientProfile(
        profileId: "profile_vr_next",
        clientName: "ANDROID_VR",
        clientVersion: "1.71.26",
        clientNameHeader: "28",
        userAgent: "com.google.android.apps.youtube.vr.oculus/1.71.26 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
        host: apiHost,
        origin: apiOrigin,
        stringClientFields: [
            "deviceMake": "Oculus",
            "deviceModel": "Quest 3",
            "osName": "Android",
            "osVersion": "12L",
        ],
        intClientFields: ["androidSdkVersion": 32],
        sendOriginHeaders: false
    )

    static let vrStableProfile = ClientProfile(
        profileId: "profile_vr_stable",
        clientName: "ANDROID_VR",
        clientVersion: "1.65.10",
        clientNameHeader: "28",
        userAgent: "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
        host: apiHost,
        origin: apiOrigin,
        stringClientFields: [
            "deviceMake": "Oculus",
            "deviceModel": "Quest 3",
            "osName": "Android",
            "osVersion": "12L",
        ],
        intClientFields: ["androidSdkVersion": 32],
        sendOriginHeaders: false
    )

    static let mobileAudioProfile = ClientProfile(
        profileId: "profile_mobile_audio",
        clientName: "ANDROID_MUSIC",
        clientVersion: "8.06.51",
        clientNameHeader: "21",
        userAgent: "com.google.android.apps.youtube.music/8.06.51 (Linux; U; Android 15; en_US) gzip",
        host: primaryMusicHost,
        origin: primaryMusicOrigin,
        stringClientFields: [
            "osName": "Android",
            "osVersion": "15",
        ],
        intClientFields: ["androidSdkVersion": 35],
        sendOriginHeaders: false
    )

    static let playbackProfiles: [ClientProfile] = [
        iosProfile,
        spatialProfile,
        vrNextProfile,
        vrStableProfile,
        mobileAudioProfile,
    ]

    static func postJSON(
        profile: ClientProfile,
        path: String,
        payload: [String: Any],
        includeVisitorData: Bool = true,
        timeout: TimeInterval = 11,
        continuation: String? = nil,
        session: URLSession = sharedSession
    ) async throws -> [String: Any] {
        let region = Locale.current.region?.identifier.count == 2 ? (Locale.current.region?.identifier ?? "US") : "US"
        let visitorData = includeVisitorData
            ? await VisitorDataStore.shared.getOrFetch(profile: profile, session: session)
            : nil

        var clientDict: [String: Any] = [
            "clientName": profile.clientName,
            "clientVersion": profile.clientVersion,
            "hl": "en",
            "gl": region,
        ]
        if let vd = visitorData, !vd.isEmpty {
            clientDict["visitorData"] = vd
        }
        for (k, v) in profile.stringClientFields { clientDict[k] = v }
        for (k, v) in profile.intClientFields { clientDict[k] = v }

        var body: [String: Any] = [
            "context": ["client": clientDict]
        ]
        for (k, v) in payload {
            body[k] = v
        }

        let contSuffix: String
        if let cont = continuation, !cont.isEmpty,
           let encoded = cont.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) {
            contSuffix = "&ctoken=\(encoded)&continuation=\(encoded)&type=next"
        } else {
            contSuffix = ""
        }

        guard let url = URL(string: "https://\(profile.host)/youtubei/v1/\(path)?prettyPrint=false\(contSuffix)") else {
            throw RemoteError.invalidURL
        }

        let bodyData = try JSONSerialization.data(withJSONObject: body)
        var request = URLRequest(url: url, timeoutInterval: timeout)
        request.httpMethod = "POST"
        request.httpBody = bodyData
        request.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        request.setValue(profile.userAgent, forHTTPHeaderField: "User-Agent")
        request.setValue(profile.clientNameHeader, forHTTPHeaderField: "X-YouTube-Client-Name")
        request.setValue(profile.clientVersion, forHTTPHeaderField: "X-YouTube-Client-Version")
        request.setValue("en-\(region),en;q=0.9", forHTTPHeaderField: "Accept-Language")
        if profile.sendOriginHeaders {
            request.setValue(profile.origin, forHTTPHeaderField: "Origin")
            request.setValue("\(profile.origin)/", forHTTPHeaderField: "Referer")
        }
        if let vd = visitorData, !vd.isEmpty {
            request.setValue(vd, forHTTPHeaderField: "X-Goog-Visitor-Id")
        }

        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse else {
            throw RemoteError.invalidJSON
        }
        guard (200..<300).contains(http.statusCode) else {
            throw RemoteError.httpStatus(http.statusCode, "\(path) (\(profile.profileId))")
        }
        guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw RemoteError.invalidJSON
        }
        if includeVisitorData {
            await VisitorDataStore.shared.updateIfPresent(profile: profile, root: root)
        }
        return root
    }
}

enum JSONWalk {
    static func extractRunsText(_ element: Any?) -> String {
        if let str = element as? String { return str }
        guard let obj = element as? [String: Any] else { return "" }
        if let simple = obj["simpleText"] as? String { return simple }
        guard let runs = obj["runs"] as? [[String: Any]] else { return "" }
        return runs.compactMap { $0["text"] as? String }.joined()
    }

    static func collectObjects(in element: Any?, matchingKey key: String, into out: inout [[String: Any]]) {
        if let dict = element as? [String: Any] {
            if let matched = dict[key] as? [String: Any] {
                out.append(matched)
            }
            for (k, v) in dict where k != key {
                collectObjects(in: v, matchingKey: key, into: &out)
            }
        } else if let arr = element as? [Any] {
            for item in arr {
                collectObjects(in: item, matchingKey: key, into: &out)
            }
        }
    }

    static func bestThumbnailURL(from element: Any?) -> String? {
        guard let obj = element as? [String: Any] else { return nil }
        let thumbs: [[String: Any]]?
        if let nested = (obj["musicThumbnailRenderer"] as? [String: Any])?["thumbnail"] as? [String: Any] {
            thumbs = nested["thumbnails"] as? [[String: Any]]
        } else if let direct = obj["thumbnails"] as? [[String: Any]] {
            thumbs = direct
        } else if let nested = obj["thumbnail"] as? [String: Any] {
            thumbs = nested["thumbnails"] as? [[String: Any]]
        } else {
            thumbs = nil
        }
        guard let list = thumbs, !list.isEmpty else { return nil }
        let best = list.max { ($0["width"] as? Int ?? 0) < ($1["width"] as? Int ?? 0) }
        guard let rawUrl = best?["url"] as? String, !rawUrl.isEmpty else { return nil }
        return upscaleThumbnailURL(rawUrl)
    }

    static func upscaleThumbnailURL(_ url: String) -> String {
        var normalized = url.hasPrefix("//") ? "https:\(url)" : url
        if let regex = try? NSRegularExpression(pattern: "=w\\d+-h\\d+[^\\s\"']*") {
            let range = NSRange(normalized.startIndex..., in: normalized)
            normalized = regex.stringByReplacingMatches(in: normalized, range: range, withTemplate: "=w544-h544-l90-rj")
        }
        if let regex = try? NSRegularExpression(pattern: "=s\\d+[^\\s\"']*") {
            let range = NSRange(normalized.startIndex..., in: normalized)
            normalized = regex.stringByReplacingMatches(in: normalized, range: range, withTemplate: "=s544-c")
        }
        return normalized
    }
}
