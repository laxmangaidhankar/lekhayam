# Screenshots for the main README

Put these files in this folder; the main `README.md` already links to them. PNG, portrait, about 1080 px wide.

| File | What to capture |
|---|---|
| `hero.png` | Home screen (Good Morning, week strip, today tiles, Start capturing) |
| `registration.png` | Registration, step 1 (shop details) |
| `signature.png` | Registration, step 3 (signature) |
| `login.png` | Login with the 4 PIN boxes |
| `home.png` | Home screen |
| `capture.png` | Live capture page with the camera running |
| `undo.png` | The black 5-second card with items, Undo / Edit / OK |
| `entry.png` | Add entry by hand, with item, qty + unit, amount |
| `receipt.png` | The PDF receipt opened in a PDF viewer |
| `records.png` | Records tab |
| `settings.png` | Settings tab |
| `help.png` | Help & support sheet |
| `demo.gif` | Optional: 10–20 s screen recording of speaking a sale |

Take a screenshot from the PC (PowerShell; avoid `>` redirection, it corrupts PNGs in Windows PowerShell):

```powershell
adb shell screencap -p /sdcard/shot.png
adb pull /sdcard/shot.png docs\images\home.png
adb shell rm /sdcard/shot.png
```

Screen recording for `demo.gif`: `adb shell screenrecord --time-limit 20 /sdcard/demo.mp4`, then `adb pull /sdcard/demo.mp4`
and convert to GIF (e.g. `ffmpeg -i demo.mp4 -vf "fps=12,scale=360:-1" demo.gif`).

Check every screenshot for personal data (real names, phone numbers, notifications) before committing.
