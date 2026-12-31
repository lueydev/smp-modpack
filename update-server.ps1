# Prepare a local server release. Does not deploy or publish anything.
$ErrorActionPreference = 'Stop'
$repo = $PSScriptRoot
$base = 'C:\smp-server'
$bootstrap = Join-Path $base 'packwiz-installer-bootstrap.jar'
$port = 8081
$url = "http://127.0.0.1:$port/pack.toml"
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss-fff'
$stage = Join-Path $base "build-$stamp"
$zip = Join-Path $base "server-update-$stamp.zip"
$serve = $null

if (!(Test-Path -LiteralPath $bootstrap -PathType Leaf)) { throw "Bootstrap missing: $bootstrap" }
if (!(Test-Path -LiteralPath (Join-Path $repo 'server-config') -PathType Container)) { throw 'server-config is missing.' }
$packwiz = (Get-Command packwiz -CommandType Application).Source
$java = (Get-Command java -CommandType Application).Source
if (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) { throw "Port $port is already in use." }

Push-Location $repo
try {
    & $packwiz refresh
    if ($LASTEXITCODE -ne 0) { throw 'packwiz refresh failed.' }
    New-Item -ItemType Directory -Path $stage | Out-Null
    Copy-Item -LiteralPath $bootstrap -Destination $stage
    $serve = Start-Process -FilePath $packwiz -ArgumentList @('serve','--port',"$port",'--refresh=false') -WorkingDirectory $repo -PassThru
    $ready = $false
    for ($i = 0; $i -lt 30; $i++) {
        $serve.Refresh()
        if ($serve.HasExited) { throw 'packwiz serve exited unexpectedly.' }
        try {
            $response = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 2
            if ($response.StatusCode -eq 200) { $ready = $true; break }
        } catch { Start-Sleep -Milliseconds 500 }
    }
    if (!$ready) { throw 'packwiz serve did not become available.' }

    Push-Location $stage
    try {
        & $java -jar packwiz-installer-bootstrap.jar -g -s server $url
        if ($LASTEXITCODE -ne 0) { throw 'Packwiz installer failed.' }
    } finally { Pop-Location }

    # Validate every server/both JAR declared in this pack. Fail closed if
    # a server optional mod is not selected, rather than publish a partial ZIP.
    $expected = @(Get-ChildItem -LiteralPath (Join-Path $repo 'mods') -Filter '*.pw.toml' -File -Recurse | ForEach-Object {
        $raw = Get-Content -LiteralPath $_.FullName -Raw
        $side = [regex]::Match($raw, '(?m)^side\s*=\s*"(client|server|both)"').Groups[1].Value
        $name = [regex]::Match($raw, '(?m)^filename\s*=\s*"([^"\r\n]+)"').Groups[1].Value
        if (!$side -or !$name) { throw "Invalid metadata: $($_.Name)" }
        if ($side -in @('server','both') -and $name -like '*.jar') {
            $relative = $_.DirectoryName.Substring($repo.Length).TrimStart('\')
            Join-Path $relative $name
        }
    })
    if ($expected.Count -eq 0) { throw 'No server JARs declared.' }
    $mods = Join-Path $stage 'mods'
    $actual = @(Get-ChildItem -LiteralPath $mods -Filter '*.jar' -File -Recurse | ForEach-Object {
        if ($_.Length -eq 0) { throw "Empty JAR: $($_.Name)" }
        $_.FullName.Substring($stage.Length).TrimStart('\')
    })
    $diff = Compare-Object -ReferenceObject $expected -DifferenceObject $actual
    if ($diff) { $diff | Format-Table | Out-Host; throw 'Downloaded JARs do not match metadata.' }

    $config = Join-Path $stage 'config'
    New-Item -ItemType Directory -Path $config -Force | Out-Null
    Copy-Item -Path (Join-Path $repo 'server-config\*') -Destination $config -Recurse -Force
    $world = Join-Path $stage 'world'
    $ending = Join-Path $world 'datapacks\true-ending-1.1.4d-nouc-server.zip'
    if (!(Test-Path -LiteralPath $ending -PathType Leaf)) { throw 'Missing True Ending server datapack.' }
    Compress-Archive -Path @($mods,$config,$world) -DestinationPath $zip -ErrorAction Stop
    Write-Host "OK: $($actual.Count) JARs. ZIP: $zip" -ForegroundColor Green
    Write-Host 'Review before deploying. No upload or Git push was performed.'
} finally {
    if ($serve) {
        $serve.Refresh()
        if (!$serve.HasExited) { Stop-Process -Id $serve.Id -ErrorAction SilentlyContinue }
    }
    Pop-Location
}
