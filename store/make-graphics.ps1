# Draws the Play Store icon (512 x 512) and feature graphic (1024 x 500) from the app's own
# launcher icon, fonts and noise class colours. Needs Google Chrome.
param([string]$Work = (Join-Path $env:TEMP 'mynoiseapp-graphics'))
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
New-Item -ItemType Directory -Force $Work | Out-Null
$res = Join-Path $PSScriptRoot '..\app\src\main\res'
$pin = [regex]::Match((Get-Content -Raw "$res\drawable\ic_launcher_foreground.xml"), 'pathData="([^"]+)"').Groups[1].Value
$font = ([Uri](Resolve-Path "$res\font").Path).AbsoluteUri

$heights = 34,48,40,62,54,78,66,92,74,60,82,104,88,120,98,134,112,90,108,76,94,64,80,58,70,96,84,116,142,126,150,118,136,102,86,110,72,90,56,68,46,60,38,50
$x = 12
$bars = foreach ($h in $heights) {
    $c = if ($h -lt 70) { '#8CCFC0' } elseif ($h -lt 110) { '#EFD36A' } else { '#EC9A4C' }
    "<rect x='$x' y='$(500 - $h)' width='12' height='$($h + 10)' rx='6' fill='$c'/>"
    $x += 23
}
$css = "@font-face{font-family:P;src:url($font/plex_sans_semibold.ttf);font-weight:600}@font-face{font-family:P;src:url($font/plex_sans_regular.ttf);font-weight:400}body{margin:0}svg{display:block}text{font-family:P;fill:#fff}"
$pages = @{
    'icon-512' = @(512, 512, "<svg width='512' height='512' viewBox='18 18 72 72'><rect x='18' y='18' width='72' height='72' fill='#1F4E9E'/><path fill='#fff' fill-rule='evenodd' d='$pin'/></svg>")
    'feature-graphic-1024x500' = @(1024, 500, "<svg width='1024' height='500' viewBox='0 0 1024 500'><rect width='1024' height='500' fill='#1F4E9E'/><svg x='118' y='72' width='186' height='224' viewBox='32 25 44 57'><path fill='#fff' fill-rule='evenodd' d='$pin'/></svg><text x='336' y='190' font-size='92' font-weight='600' letter-spacing='-1.5'>MyNoiseApp</text><text x='340' y='246' font-size='35'>Measure, map and understand noise</text>$bars</svg>")
}
$chrome = 'C:\Program Files\Google\Chrome\Application\chrome.exe'
foreach ($name in $pages.Keys) {
    $w, $h, $svg = $pages[$name]
    $html = "$Work\$name.html"; $shot = "$Work\$name.png"
    Remove-Item $shot -ErrorAction SilentlyContinue
    [IO.File]::WriteAllText($html, "<!doctype html><meta charset='utf-8'><style>$css</style>$svg")
    # The window is larger than the drawing because headless Chrome can cut the page short.
    Start-Process $chrome -Wait -ArgumentList '--headless', '--disable-gpu', '--allow-file-access-from-files', '--force-device-scale-factor=1', '--virtual-time-budget=2000', "--user-data-dir=`"$Work\profile`"", '--window-size=1200,800', "--screenshot=`"$shot`"", "`"$(([Uri]$html).AbsoluteUri)`""
    $img = New-Object Drawing.Bitmap $shot
    # Play asks for a 32-bit icon and a feature graphic without transparency.
    $format = if ($name -like 'icon*') { 'Format32bppArgb' } else { 'Format24bppRgb' }
    $out = $img.Clone((New-Object Drawing.Rectangle 0, 0, $w, $h), [Drawing.Imaging.PixelFormat]$format)
    $out.Save("$PSScriptRoot\$name.png", [Drawing.Imaging.ImageFormat]::Png)
    "$name $($out.Width)x$($out.Height) $($out.PixelFormat) $((Get-Item "$PSScriptRoot\$name.png").Length) bytes"
    $out.Dispose(); $img.Dispose()
}
