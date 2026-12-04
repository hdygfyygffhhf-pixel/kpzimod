# เครดิตและบริการที่ใช้

## ผู้พัฒนาและโครงการต้นทาง

- **Kpzi** — ผู้พัฒนาและดูแล KPZI Mod Manager และ Kpzi Co-op [Telegram @cysmcsppk](https://t.me/cysmcsppk) · [GitHub](https://github.com/jhgbvfvfd)
- **ConcernedApe (Eric Barone)** — ผู้สร้าง Stardew Valley [เว็บไซต์เกม](https://www.stardewvalley.net/)
- **NRTnarathip และผู้ร่วมพัฒนา** — ตัวเปิดเกม SMAPILoader / SMAPI Android Launcher และพอร์ต SMAPI สำหรับ Android [SMAPILoader](https://github.com/NRTnarathip/SMAPI-Android-Launcher) · [SMAPI Android](https://github.com/NRTnarathip/SMAPI-Android-1.6)
- **Pathoschild และผู้ร่วมพัฒนา SMAPI** — ระบบโหลดมอดและ API ที่ Kpzi Co-op ใช้ [SMAPI](https://github.com/Pathoschild/SMAPI)
- **ชุมชนผู้เล่น KPZI** — ขอบคุณที่ช่วยรายงานปัญหาและเสนอเรื่องหมวดมอด การดูและบันทึกรูป และการเลือกหลายมอด

## บริการ API และแหล่งข้อมูล

| บริการ | การใช้งานในโครงการ |
| --- | --- |
| [Nexus Mods API](https://www.nexusmods.com/about/api) | เรียกข้อมูลมอด รายละเอียดไฟล์ และข้อมูลเวอร์ชันจาก Nexus Mods |
| [SMAPI web API](https://smapi.io/) | ค้นข้อมูลมอดและแหล่งดาวน์โหลดจากรหัสมอดกับ UpdateKeys |
| [GitHub REST API](https://docs.github.com/en/rest/search/search) | ค้นรีโพต้นทางและตรวจรุ่นที่ผู้เขียนมอดเผยแพร่ |
| [ModDrop](https://www.moddrop.com/) | อ่านข้อมูลมอดและไฟล์ของ ModDrop เพื่อแสดงแหล่งที่มาและตรวจเวอร์ชัน |
| [KPZI Download Center](https://cyberapi.carwraman.shop/download/center/) | บริการของโครงการสำหรับดาวน์โหลดแอป ส่วนเซิร์ฟเวอร์ KPZI ยังให้บริการห้อง Co-op |

ดู [NOTICE.md](NOTICE.md) สำหรับเครดิตไลบรารี ฟอนต์ และสัญญาอนุญาตที่มากับแอป


## KPZI updates adopted in 1.0.52

- [Source update by jhgbvfvfd](https://github.com/jhgbvfvfd/ghhvhyb/commit/131d18c4475cefec0a8d21e9f637fed21526ab19) for the Google account and Friends screens, mod discovery and Thai translation.
- [Source update by jhgbvfvfd](https://github.com/jhgbvfvfd/ghhvhyb/commit/005b01833c478287696f5ff969d2c723e0945f35) for friend QR scanning and management features.
- [Firebase Authentication](https://firebase.google.com/docs/auth) handles Google sign-in. [Cloud Firestore](https://firebase.google.com/docs/firestore) synchronizes profiles, friend requests and shared room presence.
