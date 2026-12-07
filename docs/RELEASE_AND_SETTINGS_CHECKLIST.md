# NeuroOS & P.I.C.K.Y. Planner — All-In-One Release & Settings Checklist

## 1. GitHub Pages & Automatic Deploy (Website + Live `/app/` + itch.io)
The workflow `.github/workflows/deploy.yml` automatically updates your website (`docs/index.html`), publishes the live Web App at `/app/`, updates `version.json`, and pushes to itch.io on every push to `master`.

### One-Time GitHub Settings (2 Minutes)
1. Open **GitHub → `Charitys411/NeuroOS` → Settings → Pages**:
   - Under **Build and deployment → Source**, choose **GitHub Actions**.
2. Open **Settings → Secrets and variables → Actions**:
   - **Secrets tab → New repository secret:**
     - `BUTLER_API_KEY`: paste your API key from `https://itch.io/user/settings/api-keys` (or the contents of `C:\Users\grice\.config\itch\butler_creds`).
   - **Variables tab → New repository variable:**
     - `ITCH_NEUROOS_SLUG`: e.g. `charitys411/neuroos` (your exact itch.io `username/project-slug`)
     - `ITCH_PICKY_SLUG`: e.g. `charitys411/picky-planner` (optional standalone P.I.C.K.Y. page)
     - `ITCH_AUTO_WINDOWS`: set to `true` if you also want GitHub Actions to auto-build & push Windows builds on every push (or leave unset and trigger Windows manually under **Actions → Deploy → Run workflow**).

---

## 2. Instant Local Push to itch.io (`butler`)
Your local `tools\butler\butler.exe` is already installed and logged in! To push your freshly built Drop 4 packages right now:

```powershell
# NeuroOS (Web HTML5 + Windows Desktop):
.\tools\publish-itch.ps1 -Target neuroos -ItchSlug "YOUR_ITCH_USERNAME/neuroos" -Version "1.0.4" -SkipBuild

# Standalone P.I.C.K.Y. Planner (Windows Desktop):
.\tools\publish-itch.ps1 -Target picky -ItchSlug "YOUR_ITCH_USERNAME/picky-planner" -Version "1.0.0" -SkipBuild
```

---

## 3. Google Play Console Checklist (`com.neuroos.app`)
- **Account Group:** `Charity's 411 World of Different Thinking Apps` (already created!).
- **15% Service Fee:** Open the Play Console notification (*"It's time to enroll for the 15% service fee"*) and complete enrollment for your Account Group.
- **Privacy Guard (Keep Home Address Private):**
  - Keep **Closed Testing** active (not public Production) OR limit Production **Countries/regions** to **United States only** (excluding EU/EEA) until your LLC + commercial/virtual business street address is on your Organization account.
  - Privacy Policy URL for Play Store listing: `https://charitys411.github.io/NeuroOS/privacy.html`
- **Tonight after 8:47 PM PST (Upload Key Activates):**
  1. In Android Studio: **Build → Generate Signed App Bundle / APK → Android App Bundle → `app` → `release`**.
  2. Pick your **new upload keystore** (SHA1 ending in `...:84:A1:BB:DC`).
  3. Upload the `.aab` (`versionCode = 5`, `versionName = "1.0.4"`) to your Play Console Closed Testing track.

---

## 4. Microsoft Store / Partner Center (MSIX Settings)
Both `desktopApp/build.gradle.kts` and `pickyDesktopApp/build.gradle.kts` default to **`Charity's 411 World of Different Thinking Apps`** and read your exact Partner Center values from `C:\Users\grice\.gradle\gradle.properties` once you reserve your app names:

```properties
msixPublisher=CN=YOUR-PARTNER-CENTER-GUID
msixPublisherDisplayName=Charity's 411 World of Different Thinking Apps
neuroMsixIdentityName=YOUR_PARTNER_ID.NeuroOS
pickyMsixIdentityName=YOUR_PARTNER_ID.PICKYPlanner
```

Then run `.\gradlew.bat :desktopApp:packageMsix :pickyDesktopApp:packageMsix` to generate Store-ready `.msix` files (no paid signing cert needed — Microsoft Store signs them automatically!).
