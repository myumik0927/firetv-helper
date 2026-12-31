# Fire TV かんたん登録（Androidスマホ用）

同じWi-FiにあるFire TVを探して、ボタンを押すだけで設定するアプリです。
今は「[ニュースと天気](https://github.com/myumik0927/tv-dashboard)」をスクリーンセーバーに登録できます。

### 📱 [アプリをダウンロード](https://github.com/myumik0927/firetv-helper/raw/main/helper.apk)

## 使い方

1. テレビに「[ニュースと天気](https://github.com/myumik0927/tv-dashboard)」を入れておく
2. Fire TVの「設定 → My Fire TV → 開発者オプション」で「ADBデバッグ」をオンにする
3. スマホをFire TVと同じWi-Fiにつなぎ、アプリの「スクリーンセーバーに登録する」を押す
4. テレビに許可画面が出たら、リモコンで「OK」を選ぶ
5. 終わったら「ADBデバッグ」をオフに戻す（登録は残ります）

| ボタン | はたらき |
|---|---|
| スクリーンセーバーに登録する | Fire OS 5〜7が対象。8以降はシステムの制限でできません |
| 勝手にスリープしないようにする | 常時表示にしたいのに本体がスリープするとき |
| 元に戻す | このアプリで変えた設定を、変える前に戻す |
| このアプリをアップデート | 新しい版を入れる |

元の設定はこのアプリの中に控えてあります。**アンインストールする前に「元に戻す」を押してください。**

## 更新

「このアプリをアップデート」を押します。初回だけ、開いた設定画面で許可してからもう一度押してください。

## 削除

1. 先に「元に戻す」を押す（Fire TVの「ADBデバッグ」をオンにし、同じWi-Fiにつないでおく。設定を変えていなければ不要）
2. アイコンを長押しして「アンインストール」を選ぶ

テレビのアプリの消し方は[こちら](https://github.com/myumik0927/tv-dashboard#削除のしかた)。

## 開発

- `src/local/tvdashboard/AdbClient.java`：Fire TVとの通信
- `src/local/tvdashboard/phone/TvSetup.java`：つないだあとの設定内容（別のテレビアプリに対応するときはここ）
- `src/local/tvdashboard/phone/MainActivity.java`：画面
- `build.sh`：ビルド。署名鍵は別に用意します（このリポジトリには入れません）
- 新しい版を出すときは、`AndroidManifest.xml` と `version.json` の版番号をそろえて上げ、`helper.apk` を作り直します
