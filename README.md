# FileVault 🔒

যেকোনো ফাইলকে password দিয়ে lock করে একটা proprietary `.slk` ফরম্যাটে রূপান্তর করার Android app। এই ফাইল সঠিক password ছাড়া কোনোভাবেই (extension বদলেও) খোলা যায় না।

## Security Design

- **AES-256-GCM** — actual file bytes এনক্রিপ্ট হয়, শুধু নাম/extension hide করা হয় না
- **PBKDF2WithHmacSHA256** (150,000 iterations) — password থেকে key derive করা হয়, password নিজে কখনো key হিসেবে ব্যবহার হয় না
- **Random salt + IV** প্রতিটা ফাইলের জন্য আলাদা — একই password দিয়ে দুইবার lock করলেও আলাদা output হবে
- **GCM authentication tag** — ভুল password দিলে automatically fail করে, আলাদা validation লজিক লাগে না

### `.slk` File Format
```
[4 bytes]  magic header "SLK1"
[16 bytes] PBKDF2 salt
[12 bytes] GCM IV (nonce)
[N bytes]  AES-256-GCM ciphertext (শেষে 16-byte auth tag সহ)
```

## Tech Stack
| Layer | Technology |
|---|---|
| Logic & Crypto | Kotlin, `javax.crypto` |
| UI | XML layouts, ViewBinding, Material Components |
| Storage | MediaStore API (scoped storage — কোনো permission লাগে না) |
| Build | Gradle Kotlin DSL, AGP 8.7.0 |
| CI/CD | GitHub Actions (YAML) |

## Build (GitHub Actions)
`main` branch-এ push করলে `.github/workflows/build.yml` অটোমেটিক চলবে এবং debug APK build করবে। Build শেষে **Actions** ট্যাবের run-এ গিয়ে `FileVault-debug-apk` artifact ডাউনলোড করা যাবে।

## Output Location
Lock/Unlock করা ফাইল সরাসরি সেভ হয়: `Download/FileVault/`
