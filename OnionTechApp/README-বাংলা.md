# Onion Tech — Android App

## APK বানানোর নিয়ম (কম্পিউটারে কিছু ইনস্টল করতে হবে না)

1. https://github.com এ ফ্রি অ্যাকাউন্ট খুলুন → **New repository** → নাম দিন `oniontech-app` → **Create**।
2. রিপোজিটরির পেজে **uploading an existing file** চাপুন। এই ZIP খুলে **ভেতরের সব ফাইল ও ফোল্ডার** (`.github` ফোল্ডার সহ) টেনে এনে ছাড়ুন → **Commit changes**।
   - `.github` ফোল্ডার হিডেন থাকতে পারে। কম্পিউটারে "Show hidden files" চালু করুন।
3. রিপোজিটরির **Actions** ট্যাবে যান। "Build Onion Tech App" নিজে থেকে চলবে (৪–৬ মিনিট)।
   - না চললে: Actions → Build Onion Tech App → **Run workflow**।
4. শেষ হলে ডানদিকের **Releases** এ যান → `OnionTech-v1.0.X.apk` ডাউনলোড করুন → ফোনে ইনস্টল করুন।
   - ফোনে "Install unknown apps" অনুমতি দিতে হতে পারে।
5. `.aab` ফাইলটা Google Play Store-এ আপলোডের জন্য।

## এডমিন প্যানেল
- ওয়েবসাইটের `/admin` পেজই অ্যাপের ভেতরে খোলে। আলাদা লগইন সেশন অ্যাপে সংরক্ষিত থাকে।
- **আরও** ট্যাব → একদম নিচে "Onion Tech • ভার্সন" লেখায় **৫ বার ট্যাপ** করলে "এডমিন প্যানেল" বাটন আসবে (সাধারণ ক্রেতারা দেখবে না)।
- এডমিন পেজে বটম মেনু লুকানো থাকে, তাই পুরো স্ক্রিন পাবেন। ব্যাক চেপে বের হওয়া যায়।
- প্রোডাক্টের ছবি আপলোডের জন্য ফাইল পিকার চালু আছে।
- **নিরাপত্তা:** এডমিনের আসল সুরক্ষা ওয়েবসাইটের লগইনেই (Lovable/Supabase এর role check)। অ্যাপের লুকানো বাটন শুধু সুবিধার জন্য।

## কী বদলাতে চাইলে কোথায়
| কী | কোথায় |
|---|---|
| ব্র্যান্ড রঙ | `app/src/main/res/values/colors.xml` (`brand`, `brand_dark`, `brand_light`) |
| ফোন/WhatsApp/ইমেইল, এডমিন পাথ | `app/src/main/java/com/oniontech/app/Config.java` |
| লেখা/বাংলা টেক্সট | `app/src/main/res/values/strings.xml` |
| লোগো | `res/drawable/ic_logo.xml`, `splash_logo.xml`, `ic_launcher_fg.xml` |

## জরুরি: সাইনিং কী
`app/oniontech.jks` হলো আপনার অ্যাপের সই করার কী (পাসওয়ার্ড `OnionTech2026Key`)। এটা **হারাবেন না**, নইলে পরে আপডেট দেওয়া যাবে না। GitHub রিপোজিটরি **Private** রাখুন। Play Store এ দেওয়ার আগে পাসওয়ার্ড বদলানোর পরামর্শ।
