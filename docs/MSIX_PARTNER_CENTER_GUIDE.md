# Microsoft Store (Partner Center) MSIX Submission Guide

Both **P.I.C.K.Y. Planner** and **NeuroOS Desktop** now build Microsoft Store-ready `.msix` packages directly from Gradle using your installed Windows 11 SDK (`makeappx.exe`), complete with offline neural voices and Store visual tile assets.

---

## 1. One-Time Microsoft Partner Center Setup
1. Sign in to [Microsoft Partner Center](https://partner.microsoft.com/dashboard) (Individual developer account is a one-time fee, and Microsoft Store handles all signing + automatic Windows updates for your customers!).
2. Click **Apps and games → New product → MSIX or PWA app**.
3. Reserve your app name (e.g., **P.I.C.K.Y. Planner** and/or **NeuroOS**).
4. Open **Product management → Product Identity** and copy two exact values:
   - **Package/Identity/Name** (example: `12345Charitys411World.PICKYPlanner`)
   - **Package/Identity/Publisher** (example: `CN=XXXXXXXX-XXXX-XXXX-XXXX-XXXXXXXXXXXX`)
   - **Package/Properties/PublisherDisplayName** (your exact Partner Center display name)

---

## 2. Build Your Store-Signed-Ready `.msix`
Run Gradle with your exact Partner Center values (you can also save them permanently in `~/.gradle/gradle.properties` so you never have to retype them):

### P.I.C.K.Y. Planner
```powershell
.\gradlew.bat :pickyDesktopApp:packageMsix `
  -PpickyMsixIdentityName="YOUR_IDENTITY_NAME" `
  -PmsixPublisher="CN=YOUR-PARTNER-CENTER-GUID" `
  -PmsixPublisherDisplayName="Charity's 411 World"
```
Output file:
`C:\Users\grice\gradle-builds\NeuroOS\pickyDesktopApp\distributions\PICKY-Planner-1.0.0.msix`

### NeuroOS Desktop
```powershell
.\gradlew.bat :desktopApp:packageMsix `
  -PneuroMsixIdentityName="YOUR_NEURO_IDENTITY_NAME" `
  -PmsixPublisher="CN=YOUR-PARTNER-CENTER-GUID" `
  -PmsixPublisherDisplayName="Different Thinking Apps"
```
Output file:
`C:\Users\grice\gradle-builds\NeuroOS\desktopApp\distributions\NeuroOS-1.0.4.msix`

---

## 3. Upload to Partner Center
1. In Partner Center, start a **Submission** → **Packages**.
2. Drag and drop the generated `.msix` file.
   - **No paid EV code-signing certificate needed for Store uploads!** Microsoft Store validates your `Identity Name` & `Publisher CN`, signs the package with Microsoft's trusted Store certificate, and pushes future updates automatically to every installed Windows PC.
3. Under **Notes for certification**, mention:
   > *"100% offline desktop application using the Desktop Bridge (`runFullTrust`) to store local user planner/profile files in the user home directory and run bundled offline speech synthesis. No external telemetry or account login required."*
4. Fill out Store listings, screenshots, age rating, and click **Submit to the Store**.
