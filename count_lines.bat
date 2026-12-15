@echo off
setlocal
rem ------------------------------------------------------------------
rem  Drag a folder onto this file to count lines and characters of
rem  every text file inside it (recursively). Binary files and common
rem  build/tool folders (.git, build, .gradle, node_modules, ...) are skipped.
rem ------------------------------------------------------------------
if "%~1"=="" (
    echo Drag a folder onto this .bat file, or run:  count_lines.bat "C:\path\to\folder"
    pause
    exit /b 1
)
set "TARGET=%~1"
set "BATFILE=%~f0"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$l = Get-Content -LiteralPath $env:BATFILE; $i = [array]::IndexOf($l, ':PS_SCRIPT'); Invoke-Expression ($l[($i+1)..($l.Count-1)] -join [char]10)"
echo.
pause
exit /b

:PS_SCRIPT
$root = $env:TARGET.TrimEnd('\')
if (-not (Test-Path -LiteralPath $root -PathType Container)) {
    Write-Host "Not a directory: $root" -ForegroundColor Red
    return
}

# Folders that are never counted
$skipDirs = @('.git', '.gradle', '.idea', '.vs', '.vscode', '.kotlin', 'build', 'node_modules', 'bin', 'obj', 'out')

$utf8 = New-Object System.Text.UTF8Encoding($false)
$stats = @{}
$totalLines = 0; $totalChars = 0; $totalFiles = 0; $skipped = 0

Write-Host "Scanning $root ..." -ForegroundColor Cyan

Get-ChildItem -LiteralPath $root -Recurse -File -Force -ErrorAction SilentlyContinue | ForEach-Object {
    $relDir = $_.DirectoryName.Substring($root.Length)
    foreach ($seg in $relDir.Split('\')) { if ($skipDirs -contains $seg) { return } }

    try { $bytes = [IO.File]::ReadAllBytes($_.FullName) } catch { $script:skipped++; return }

    # Binary check: a NUL byte in the first 8 KB (unless the file has a UTF-16 BOM)
    $utf16 = $bytes.Length -ge 2 -and (($bytes[0] -eq 0xFF -and $bytes[1] -eq 0xFE) -or ($bytes[0] -eq 0xFE -and $bytes[1] -eq 0xFF))
    if (-not $utf16) {
        $n = [Math]::Min($bytes.Length, 8000)
        if ($n -gt 0 -and [Array]::IndexOf($bytes, [byte]0, 0, $n) -ge 0) { $script:skipped++; return }
    }

    $reader = New-Object IO.StreamReader((New-Object IO.MemoryStream(,$bytes)), $utf8, $true)
    $text = $reader.ReadToEnd()
    $reader.Dispose()

    $lines = 0
    if ($text.Length -gt 0) {
        $lines = $text.Length - $text.Replace("`n", '').Length
        if (-not $text.EndsWith("`n")) { $lines++ }
    }
    $chars = $text.Length

    $ext = $_.Extension.ToLower()
    if (-not $ext) { $ext = '(none)' }
    if (-not $stats.ContainsKey($ext)) { $stats[$ext] = [pscustomobject]@{ Extension = $ext; Files = 0; Lines = 0; Characters = 0 } }
    $s = $stats[$ext]
    $s.Files++; $s.Lines += $lines; $s.Characters += $chars

    $script:totalFiles++; $script:totalLines += $lines; $script:totalChars += $chars
}

Write-Host ""
$stats.Values | Sort-Object Lines -Descending |
    Format-Table Extension,
        @{ n = 'Files';      e = { '{0:N0}' -f $_.Files };      a = 'Right' },
        @{ n = 'Lines';      e = { '{0:N0}' -f $_.Lines };      a = 'Right' },
        @{ n = 'Characters'; e = { '{0:N0}' -f $_.Characters }; a = 'Right' } -AutoSize | Out-Host

Write-Host ("Text files : {0:N0}" -f $totalFiles) -ForegroundColor Green
Write-Host ("Lines      : {0:N0}" -f $totalLines) -ForegroundColor Green
Write-Host ("Characters : {0:N0}" -f $totalChars) -ForegroundColor Green
if ($skipped -gt 0) { Write-Host ("Skipped    : {0:N0} binary/unreadable files" -f $skipped) -ForegroundColor DarkGray }
