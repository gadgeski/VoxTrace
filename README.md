# VoxTrace

音声や動画から人の声を取り出し、ノイズを抑えてWAV形式で保存するためのAndroidアプリです。音声を外部に送信せず、AI処理を端末内で完結させることを目指しています。

## 開発状況

**Phase 2 · 音声・動画の読み込み**

「ファイルを開く」から端末内の音声または音声付き動画を選ぶと、ファイル名、種類、再生時間、サイズを表示します。読み込みをキャンセルした場合やファイルを開けなかった場合は、直前の選択が残ります。

表示中の波形はサンプルです。再生、波形生成、音声処理、WAV保存は今後実装します。

## 開発環境

| 項目 | 設定 |
| --- | --- |
| アプリケーションID | `com.gadgeski.voxtrace` |
| 対応OS | Android 10（API 29）以上 |
| Compile SDK / Target SDK | 37 / 37 |
| 言語・UI | Kotlin / Jetpack Compose / Material 3 |
| ビルド | Gradle 9.6.0 / Kotlin DSL / JDK 25 |

## ビルドとテスト

Android Studioでプロジェクトのルートを開き、Android SDK Platform 37とJDK 25を用意してGradleを同期します。初回ビルドでは依存関係の取得にネットワーク接続が必要です。

macOSまたはLinuxで、プロジェクトのルートから次のコマンドを実行します。

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

デバッグ用APKは `app/build/outputs/apk/debug/app-debug.apk` に生成されます。実機ではAndroid Studioで端末を選び、`app` を実行してメイン画面を確認します。

## ロードマップ

- [x] Phase 0 — プロジェクトの初期設定とビルド環境の整備
- [x] Phase 1 — ダークテーマとメイン画面
- [x] Phase 2 — 音声・動画の選択とファイル情報の表示
- [ ] Phase 3 — 原音の再生
- [ ] Phase 4–5 — PCM変換、波形表示、WAV保存
- [ ] Phase 6–7 — ノイズ除去と加工前後の比較再生
- [ ] Phase 8 — オンデバイスAIによる人声の抽出
- [ ] Phase 9–10 — 長時間処理の最適化、オフライン動作の検証、リリース準備
