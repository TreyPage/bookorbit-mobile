# Low-resource validation

Use the same signed build, server/profile, library and reading state for both runs. Close other apps, restart TomeWard, wait for the Home screen to settle, then capture:

```powershell
adb shell dumpsys meminfo com.treypage.tomeward
adb shell dumpsys meminfo | Select-String -Pattern 'Total RAM|Free RAM|Used RAM|ZRAM|tomeward|sandboxed_process'
adb shell am force-stop com.treypage.tomeward
adb shell am start -W -n com.treypage.tomeward/com.treypage.tomeward.MainActivity
```

Compare normal mode versus Settings > General > Low-resource mode on the SM-T290. Repeat after library scrolling, Requests search, Tools monitoring, EPUB open/close and audiobook playback. Record resident PSS, swap PSS, system ZRAM and startup time; do not sum duplicated meminfo sections or assume every WebView process belongs to TomeWard. Verify reading and audiobook progress synchronization, manually requested downloads and offline reading still work. No actual device benchmark has been performed by CI.
