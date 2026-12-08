# Felicity Battery (Android, read-only)

Reads the battery's WiFi logger directly (TCP port 53970, "get dev real infor" only) and shows a home-screen widget.
Enter the logger address in the app on first run. It is stored only on the phone.

## Build the APK without installing anything
1. Create a free GitHub account and a new empty PRIVATE repository.
2. On a computer, unzip this project and drag ALL its contents (including the hidden .github folder) into the repository using "Add file > Upload files". Commit.
3. Open the repository's Actions tab. The "Build APK" workflow runs by itself (about 3 to 5 minutes).
4. Open the finished run, download the artifact "felicity-battery-apk", unzip it to get app-debug.apk.
5. Copy the APK to your phone, open it, and allow "install unknown apps" when asked.

## Use
Open the app, enter the address, then add a widget (long-press home screen > Widgets): "Felicity Battery 2x2" or "Felicity Battery wide" (3 wide, 1 tall). Widgets show only charge %, voltage and approximate time to full/empty; open the app for everything else (status, cell spread, every cell voltage).
Turn on "Live updates" for a widget that refreshes every 10 seconds (shows a permanent notification).
Exclude the app from battery optimisation, and on Xiaomi/Oppo/Huawei allow autostart.
