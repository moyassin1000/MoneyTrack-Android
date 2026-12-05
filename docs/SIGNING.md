# MoneyTrack permanent signing
Package: com.moneytrack.expensemanager
Key alias: moneytrack
RSA 3072, PKCS12, valid until 2054-04-22.
SHA-256: 4E:77:20:3F:E0:9B:19:24:90:A8:3B:5C:1E:EC:BD:36:B1:E2:4B:68:72:D3:EA:3C:12:41:02:6F:55:DC:A6:1B
SHA-1: 6E:1F:46:A5:88:BF:98:D7:23:92:61:EA:FC:30:94:27:84:2F:4F:C3

Owner holds the private keystore backup. Never commit the keystore, password or base64 key to this public repo. Add repository Actions secret MONEYTRACK_SIGNING_JSON using contents of private JSON supplied to owner. Run main workflow. No fallback signer: absent secret produces compile/test only; mismatched certificate fails. CI verifies APK and AAB certificate against pinned digest before uploading. Only signed release APKs intended for stable updates. Old debug APKs use different signing; export backup before uninstalling. Never regenerate key; increase versionCode.
Play App Signing is required. To keep sideload and Play installs compatible, at initial setup import this existing app signing key using Play Console PEPK process, instead of allowing Google to generate a different app signing key. A separate upload key can be configured later intentionally. If Google generates its own key, local APK cannot update a Play-signed install unless certificates match. AAB not directly installable. Signing alone does not ensure Play acceptance; review native 16 KB support, target API, policy and other requirements.
Owner setup: https://github.com/moyassin1000/MoneyTrack-Android/settings/secrets/actions
Official instructions: https://developer.android.com/studio/publish/app-signing
