import AppIntents

@available(iOS 17.0, *)
struct PlaybackControlIntent: AudioPlaybackIntent {
    static let title: LocalizedStringResource = "now_playing"
    static let isDiscoverable = false
    @MainActor static var handler: ((String) -> Void)?

    @Parameter(title: "play_pause")
    var command: String

    init(command: String) {
        self.command = command
    }

    init() {}

    @MainActor
    func perform() async throws -> some IntentResult {
        Self.handler?(command)
        return .result()
    }
}

@available(iOS 17.0, *)
struct PlayPlaylistIntent: AudioPlaybackIntent {
    static let title: LocalizedStringResource = "playlists"
    static let isDiscoverable = false
    @MainActor static var handler: ((String, String, String) -> Void)?

    @Parameter(title: "playlists")
    var type: String

    @Parameter(title: "playlists")
    var id: String

    @Parameter(title: "playlists")
    var name: String

    init(type: String, id: String, name: String) {
        self.type = type
        self.id = id
        self.name = name
    }

    init() {}

    @MainActor
    func perform() async throws -> some IntentResult {
        Self.handler?(type, id, name)
        return .result()
    }
}
