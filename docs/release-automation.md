# リリース自動化（Google Play 自動アップロード）

タグ push で署名済み AAB をビルドし、Google Play の **内部テストトラック** へ
自動アップロードする。製品版への昇格は、昇格用ワークフローの手動実行
（または Play Console での操作）で行う。

## 配布方針

**配布先は Google Play ストアのみ。GitHub Release は作らない。**
ストア外で APK / AAB を配る必然性がないため、デスクトップ版（kazahana）のように
GitHub Release を作る運用は行わない。リリースノートはリポジトリの
`RELEASE_NOTES_vX.Y.Z.md` と Play の「What's new」で管理する。

## 構成

| 要素 | 内容 |
|---|---|
| Gradle プラグイン | [Gradle Play Publisher](https://github.com/Triple-T/gradle-play-publisher) `com.github.triplet.play` 3.12.1 |
| CI | `.github/workflows/release.yml`（`v*` タグ push / 手動実行） |
| アップロード先 | `internal`（内部テスト） |
| リリースノート | `app/src/main/play/release-notes/<locale>/internal.txt`（内部テスト）<br>`.../production.txt`（製品版） |
| 昇格 | `.github/workflows/promote.yml`（手動実行のみ） |

## 初回セットアップ

### 1. Google Cloud 側：サービスアカウントの作成

1. [Google Cloud Console](https://console.cloud.google.com/) でプロジェクトを作成（既存でも可）
2. 「API とサービス」→「ライブラリ」で **Google Play Android Developer API** を有効化
3. 「IAM と管理」→「サービス アカウント」→「サービス アカウントを作成」
   - 名前の例: `play-publisher`
   - ロールの付与は不要（権限は Play Console 側で与える）
4. 作成したサービスアカウント →「キー」→「鍵を追加」→「新しい鍵を作成」→ **JSON**
5. ダウンロードした JSON を控える（後述の 2 か所で使う）

ダウンロードした JSON の **`client_email`** の値が、次の手順で使うサービス
アカウントのメールアドレスである。

```json
{
  "type": "service_account",
  "project_id": "kazahana-publisher-123456",
  "client_email": "play-publisher@kazahana-publisher-123456.iam.gserviceaccount.com",
  ...
}
```

### 2. Play Console 側：権限の付与

1. [Play Console](https://play.google.com/console/) →「ユーザーとアクセス権」
2. 「ユーザーを招待」でサービスアカウントのメールアドレスを追加する。
   **手順 1-5 の JSON にある `client_email` の値をそのままコピーして貼り付けること。**

   > `play-publisher@<project>.iam.gserviceaccount.com` のような表記を見かけたら、
   > `<project>` は実際のプロジェクト ID に置き換える箇所を示すプレースホルダである。
   > `<` `>` を含んだまま貼り付けると Play Console に
   > 「`@` に続く文字列に記号「`<`」を使用しないでください」と弾かれる。
   > 迷ったら JSON の `client_email` をコピーするのが確実。
3. 「アプリの権限」で対象アプリに **kazahana** を指定する
4. 「リリース」セクションで以下をオンにする

   | 権限 | 要否 | 理由 |
   |---|:---:|---|
   | テスト版トラックとしてのアプリのリリース | **必須** | 内部テストトラックへの AAB アップロードとリリースノート書き込みに必要 |
   | テスト版トラックの管理、テスターリストの編集 | 推奨 | トラック設定の変更が必要になった場合に備える。無くても通常のアップロードは可能 |
   | 製品版としてのリリース、デバイスの除外、Play App Signing の使用 | 不要 | 製品版への昇格は Play Console で手動判断するため |

   > 将来 `promoteArtifact` で製品版への昇格まで自動化する場合は、
   > 「製品版としてのリリース…」も必要になる。
   >
   > 権限の名称は Play Console の UI 更新で変わることがある。
   > 見当たらない場合は「テスト版トラック」「リリース」を含む項目を探す。

5. 反映には数分〜最大 24 時間かかることがある

> **注意:** アプリの初回アップロードは Play Console から手動で行う必要がある。
> kazahana は対応済みのため、以降は自動アップロードが使える。

### 3. ローカル実行の準備

ダウンロードした JSON をリポジトリ直下に配置する（`.gitignore` 済み）。

```
G:\dev\kazahana-android\play-service-account.json
```

### 4. GitHub Secrets の登録

リポジトリ →「Settings」→「Secrets and variables」→「Actions」→「New repository secret」

| Secret 名 | 値の作り方 |
|---|---|
| `ANDROID_PUBLISHER_CREDENTIALS` | `play-service-account.json` の中身をそのまま貼り付け |
| `KEYSTORE_BASE64` | `base64 -w 0 keystore/release.jks`（WSL）の出力 |
| `KEYSTORE_PASSWORD` | `signing.properties` の `storePassword` |
| `KEY_ALIAS` | `signing.properties` の `keyAlias` |
| `KEY_PASSWORD` | `signing.properties` の `keyPassword` |
| `GOOGLE_SERVICES_JSON` | `app/google-services.json` の中身をそのまま貼り付け |
| `PUSH_API_SECRET` | `secrets.properties` の `PUSH_API_SECRET` |

`KEYSTORE_BASE64` を作るコマンド（WSL）:

```bash
cd /mnt/g/dev/kazahana-android
base64 -w 0 keystore/release.jks
```

> `signing.properties` / `keystore/release.jks` / `app/google-services.json` /
> `secrets.properties` / `play-service-account.json` はいずれも `.gitignore` 済み。
> **リポジトリにコミットしないこと。**

## リリース手順

1. 実装を main にコミット
2. `app/build.gradle.kts` の `versionCode` / `versionName` を更新
3. `RELEASE_NOTES_vX.Y.Z.md` と `RELEASE_NOTES_vX.Y.Z_store.md` を作成
4. **`app/src/main/play/release-notes/<locale>/internal.txt` と
   `production.txt`（en-US / ja-JP の計 4 ファイル）を `_store.md` の内容で更新**
   （忘れると前回の文言がそのまま Play に出る）
5. コミットしてタグを打つ

```bash
git tag -a vX.Y.Z -m "vX.Y.Z — 概要"
git push origin main
git push origin vX.Y.Z
```

6. GitHub Actions が検査 → AAB のビルド → 内部テストトラックへのアップロードを行う
7. 内部テストで動作を確認する
8. 製品版へ昇格する（下記「製品版への昇格」）

### タグ push 時の自動検査

ワークフローの先頭で次を検査し、1 つでも外れていればビルド前に失敗する。
リリースノートの更新漏れで、前バージョンの文面が Play に出るのを防ぐため。

- タグ名（`vX.Y.Z`）と `versionName` が一致すること
- `versionCode` が前リリースのタグより大きいこと
- `RELEASE_NOTES_vX.Y.Z.md` が存在すること
- 各ロケールの `internal.txt` / `production.txt` が空でなく、500 文字以内であること
- それらが前リリースのタグと同じ内容でないこと

## 製品版への昇格

GitHub の Actions タブで **Promote to Production** を手動実行する。
内部テストにあるリリースを、ビルドし直さずに製品版トラックへ昇格する。

| 入力 | 内容 |
|---|---|
| `user_fraction` | 段階公開の割合（例: `0.1` = 10%）。空欄なら全ユーザーへ公開 |

「What's new」は `production.txt` が使われる。Play Console から昇格させる場合は、
同じ内容を Console の「What's new」に貼ること。

```bash
# ローカルから実行する場合
./gradlew :app:promoteArtifact   --from-track internal --promote-track production --release-status completed
```

## ローカルから手動アップロードする場合

```bash
./gradlew :app:publishReleaseBundle
```

`play-service-account.json` が配置されていれば、そのまま内部テストトラックへ
アップロードされる。

## トラブルシューティング

| 症状 | 対処 |
|---|---|
| `The caller does not have permission`（アップロード時） | Play Console の権限付与が未反映。数時間待って再実行する |
| `403 ... commit` で昇格が失敗する | サービスアカウントに**製品版へのリリース権限が無い**。Play Console →「ユーザーとアクセス権」→ 該当サービスアカウント →「アプリの権限」→ リリース欄の **「製品版へのリリース」** を許可する（テストトラックの権限だけでは内部テストまでしかできない）。コミット前に失敗するため、Play 側の状態は変わらない |
| `APK specifies a version code that has already been used` | `versionCode` の更新漏れ |
| `Changes cannot be sent for review automatically` | Console で未完了の下書きリリースが残っている。Console で破棄してから再実行 |
| KSP の `cleanFilenames` エラー | `./gradlew --stop` の後に `./gradlew clean` を実行（コード起因ではない） |
