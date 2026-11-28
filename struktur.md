app/src/main/java/id/yomi/app/
├── download/
│   ├── db/
│   │   ├── dao/
│   │   │   ├── DownloadTaskDao.kt  [D1]
│   │   │   ├── EpisodeDao.kt  [D1]
│   │   │   ├── PartStateDao.kt  [D1]
│   │   │   ├── SeriesDao.kt  [D1]
│   │   │   └── TrackTaskDao.kt  [D1]
│   │   ├── entity/
│   │   │   ├── DownloadTaskEntity.kt  [D1]
│   │   │   ├── EpisodeEntity.kt  [D1]
│   │   │   ├── PartStateEntity.kt  [D1]
│   │   │   ├── SeriesEntity.kt  [D1]
│   │   │   └── TrackTaskEntity.kt  [D1]
│   │   ├── Converters.kt  [D1]
│   │   └── YomiDatabase.kt  [D1]
│   ├── detect/
│   │   └── UrlTypeDetector.kt  [D3]
│   ├── expiry/
│   │   ├── LinkExpiry.kt  [D2]
│   │   └── LinkExpiryInspector.kt  [D2]
│   ├── hls/
│   │   ├── HlsKeyDecryptor.kt  [D4]
│   │   ├── HlsMerger.kt  [D4]
│   │   ├── HlsSegmentDownloader.kt  [D4]
│   │   ├── HlsTrackPlanner.kt  [D5]
│   │   ├── M3u8Models.kt  [D3]
│   │   └── M3u8Parser.kt  [D3]
│   ├── manager/
│   │   ├── DownloadManager.kt  [D2]
│   │   ├── DownloadTaskManager.kt  [D2]
│   │   └── TaskRunner.kt  [D2]
│   ├── model/
│   │   ├── DownloadEnums.kt  [D1]
│   │   ├── DownloadRequest.kt  [D2]
│   │   ├── PauseInfo.kt  [D2]
│   │   ├── TaskState.kt  [D2]
│   │   └── VideoCandidate.kt  [D2]
│   ├── mux/
│   │   ├── FfmpegMuxer.kt  [D7]
│   │   ├── MediaMuxerImpl.kt  [D7]
│   │   └── Muxer.kt  [D7]
│   ├── net/
│   │   ├── HostLimiter.kt  [D2]
│   │   ├── HttpProber.kt  [D2]
│   │   ├── ProbeResult.kt  [D2]
│   │   ├── ProgressThrottle.kt  [D2]
│   │   └── SpeedMeter.kt  [D2]
│   ├── range/
│   │   ├── ChunkPlanner.kt  [D2]
│   │   └── HttpRangeDownloader.kt  [D2]
│   ├── repository/
│   │   └── DownloadRepository.kt  [D1]
│   ├── retry/
│   │   ├── DownloadError.kt  [D2]
│   │   └── RetryPolicy.kt  [D2]
│   ├── selection/
│   │   ├── CandidateRanker.kt  [D3b]
│   │   ├── QualityNormalizer.kt  [D3b]
│   │   └── QualityPreference.kt  [D3b]
│   ├── service/
│   │   ├── DownloadNotifier.kt  [D6]
│   │   └── DownloadService.kt  [D6]
│   └── storage/
│       ├── FileNameSanitizer.kt  [D1]  ← sudah ada
│       ├── StorageManager.kt  [D1]
│       └── StoragePaths.kt  [D1]
├── player/
│   ├── MediaSourceFactory.kt  [P1]
│   ├── PlaybackPositionStore.kt  [P3]
│   ├── PlayerController.kt  [P1]
│   ├── SubtitleResolver.kt  [P4]
│   └── TrackSelectionHelper.kt  [P3]
├── settings/
│   ├── DownloadSettings.kt  [D2]
│   └── SettingsStore.kt  [D2]
└── ui/
    ├── debug/
    │   ├── DebugScreen.kt  [D1]
    │   └── DebugViewModel.kt  [D1]
    ├── downloads/
    │   ├── DownloadsScreen.kt  [D2]
    │   └── DownloadsViewModel.kt  [D2]
    ├── player/
    │   ├── PlayerScreen.kt  [P1]
    │   └── PlayerViewModel.kt  [P1]
    └── settings/
        ├── SettingsScreen.kt  [D2]
        └── SettingsViewModel.kt  [D2]

app/src/test/java/id/yomi/app/
└── download/
    ├── detect/UrlTypeDetectorTest.kt  [D3]
    ├── expiry/LinkExpiryInspectorTest.kt  [D2]
    ├── hls/
    │   ├── HlsKeyDecryptorTest.kt  [D4]
    │   ├── HlsTrackPlannerTest.kt  [D5]
    │   └── M3u8ParserTest.kt  [D3]
    ├── net/
    │   ├── ProgressThrottleTest.kt  [D2]
    │   └── SpeedMeterTest.kt  [D2]
    ├── range/ChunkPlannerTest.kt  [D2]
    ├── retry/RetryPolicyTest.kt  [D2]
    ├── selection/
    │   ├── CandidateRankerTest.kt  [D3b]
    │   └── QualityNormalizerTest.kt  [D3b]
    └── storage/
        ├── FileNameSanitizerTest.kt  [D1]
        └── StoragePathsTest.kt  [D1]

app/src/test/resources/m3u8/   [D3]  (tempat sampel playlist untuk tes)