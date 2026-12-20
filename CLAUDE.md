# kazahana-android
> Kazahana Android is a native Bluesky client for Android, built with Kotlin and Jetpack Compose.

## Reference
- **モバイル仕様書**: `../kazahana/design/kazahana-mobile-spec.md`
- **デスクトップ版仕様書**: `../kazahana/design/kazahana-spec.md`
- **BSAF仕様**: `../bsaf-protocol/docs/bsaf-spec-ja.md`
- **多言語リソース元**: `../kazahana/src/i18n/locales/*.json`

## Task Management
- **task_file**: `docs/tasks.md`
- **done_marker**: `[x]`
- **progress_summary**: true

## Documentation
- **docs_to_update**:
  - `README.md` (EN)
  - `README.ja.md` (JA)
- **doc_pairs**:
  - `README.md` ↔ `README.ja.md`

## Versioning
- **version_files**:
  - `app/build.gradle.kts` (versionName / versionCode)

## CI/CD
- **cicd**: true
- **workflow**: `.github/workflows/release.yml`（`v*` タグ push で起動）
- **cicd_note**: 署名済み AAB をビルドし、Gradle Play Publisher で Google Play の
  **内部テストトラック**へ自動アップロードする。タグ push の時点で内部テストへ配信される
  ため、push 前に必ず確認を取ること。製品版への昇格は手動（下記 promote_workflow）。
- **promote_workflow**: `.github/workflows/promote.yml`（手動実行のみ）。内部テストの
  リリースを製品版トラックへ昇格する。`user_fraction` で段階公開の割合を指定できる。
- **distribution**: **配布先は Google Play ストアのみ。GitHub Release は作らない。**
  ストア外で配る必然性がないため、デスクトップ版のような GitHub Release 運用は行わない。
- **setup_doc**: `docs/release-automation.md`（サービスアカウント作成・GitHub Secrets の登録手順）
- **release_notes_files**: タグを打つ前に `app/src/main/play/release-notes/{en-US,ja-JP}/internal.txt`
  と同 `production.txt`（計 4 ファイル）を `RELEASE_NOTES_vX.Y.Z_store.md` の内容で更新すること。
  更新漏れ・バージョン不一致は release.yml の検査ステップがビルド前に止める。

## Cross-Platform Management

- **platform_matrix**: `https://github.com/osprey74/kazahana/blob/main/docs/PLATFORM_MATRIX.md`
  - 全プラットフォームの機能実装状況を管理する唯一の正本（kazahana リポジトリに格納）
  - 機能追加・修正完了時は **必ずこのファイルの該当セルを更新**すること
- **issue_hub**: `https://github.com/osprey74/kazahana/issues`
  - Android 固有の作業も含め、すべての Issue を kazahana リポジトリで一元管理
  - Issue 作成時は `platform:android` ラベルを付与すること
- **matrix_update_rule**:
  1. 機能実装完了 → platform_matrix の Android 列の該当セルを `✅` に変更
  2. 未実装を発見 → `⬜` に変更し、kazahana Issues に `parity` + `platform:android` ラベルで Issue を作成
  3. `❓` を解消 → ソース確認後に `✅` か `⬜` に変更
  4. 変更は kazahana リポジトリの `docs/matrix-update-YYYYMMDD` ブランチで PR を出す
- **issue_labels**:
  - `platform:android` — このリポジトリの作業に付与
  - `parity`           — Desktop / iOS との差異是正タスク
  - `matrix:update`    — PLATFORM_MATRIX.md の更新が必要

## SNS
- **sns_accounts**:
  - Bluesky: `@kazahana.app`
