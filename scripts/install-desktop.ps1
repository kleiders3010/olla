# Install the packaged desktop app for this Windows user (no admin): copies it to
# %LOCALAPPDATA%\Programs\JurisOlla, adds a Start menu shortcut, starts it. The app then
# registers itself to start with Windows in the tray ("Start with computer", on by default).
$ErrorActionPreference = 'Stop'
$src = Join-Path $PSScriptRoot '..\app\desktop\build\compose\binaries\main\app\Olla'
$dst = Join-Path $env:LOCALAPPDATA 'Programs\JurisOlla'
if (-not (Test-Path (Join-Path $src 'Olla.exe'))) { throw "Build it first: scripts/package-desktop.sh" }
Get-Process Olla -ErrorAction SilentlyContinue | Where-Object { $_.Path -like "$dst*" } | Stop-Process -Force
Start-Sleep -Milliseconds 500
robocopy $src $dst /MIR /NFL /NDL /NJH /NJS /NP | Out-Null
if ($LASTEXITCODE -ge 8) { throw "copy failed ($LASTEXITCODE)" }
$lnk = Join-Path ([Environment]::GetFolderPath('Programs')) 'Olla.lnk'
$sh = New-Object -ComObject WScript.Shell
$s = $sh.CreateShortcut($lnk); $s.TargetPath = Join-Path $dst 'Olla.exe'; $s.WorkingDirectory = $dst; $s.Save()
Start-Process (Join-Path $dst 'Olla.exe')
"Installed to $dst and started."
