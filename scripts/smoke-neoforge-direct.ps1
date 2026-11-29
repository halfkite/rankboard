param(
    [Parameter(Mandatory = $true)][string]$ModJar,
    [string[]]$Versions = @(
        '1.21', '1.21.1', '1.21.2', '1.21.3', '1.21.4', '1.21.5',
        '1.21.6', '1.21.7', '1.21.8', '1.21.9', '1.21.10', '1.21.11'
    ),
    [int]$TimeoutSeconds = 420,
    [ValidateRange(0, 2000)][int]$PortOffset = 0,
    [switch]$StartupOnly,
    [switch]$PlayerDirectoryRegression,
    [switch]$OfflineDirectoryRegression,
    [switch]$FlightLeaderboardRegression,
    [switch]$FeatureParityRegression,
    [switch]$CacheComparisonRegression,
    [string]$ComparisonHelperJar = '',
    [switch]$SyntheticPlayerRegression
)

$ErrorActionPreference = 'Stop'
if ($SyntheticPlayerRegression -and -not $ComparisonHelperJar) { throw 'Synthetic player regression requires the test helper.' }
if ($ComparisonHelperJar -and (-not $CacheComparisonRegression -or $StartupOnly)) {
    throw 'ComparisonHelperJar requires CacheComparisonRegression without StartupOnly.'
}
. (Join-Path $PSScriptRoot 'player-directory-fixture.ps1')
$projectRoot = Split-Path -Parent $PSScriptRoot
$projectProperties = Get-Content (Join-Path $projectRoot 'gradle.properties') |
    Where-Object { $_ -match '^mod_version=' } |
    Select-Object -First 1
if (-not $projectProperties) { throw 'mod_version is missing from gradle.properties.' }
$modVersion = ($projectProperties -split '=', 2)[1].Trim()
$artifact = (Resolve-Path -LiteralPath $ModJar).Path
$gradle = Join-Path $projectRoot 'gradlew.bat'
$node = 'C:\Program Files\nodejs\node.exe'
$joinClient = Join-Path $projectRoot '.tmp/mc-join/join-smoke.js'
$java21 = Join-Path $projectRoot '.tmp/toolchain-temurin21/jdk-21.0.12.1+1'
$javaHomesArgument = if (Test-Path -LiteralPath $java21) { "-Dorg.gradle.java.installations.paths=$java21" } else { '' }
$testRoot = Join-Path $projectRoot ('.tmp/neoforge-direct-smoke-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
$neoVersions = @{
    '1.21' = '21.0.167'; '1.21.1' = '21.1.235'; '1.21.2' = '21.2.1-beta'
    '1.21.3' = '21.3.96'; '1.21.4' = '21.4.157'; '1.21.5' = '21.5.98'
    '1.21.6' = '21.6.20-beta'; '1.21.7' = '21.7.25-beta'; '1.21.8' = '21.8.54'
    '1.21.9' = '21.9.16-beta'; '1.21.10' = '21.10.64'; '1.21.11' = '21.11.44'
    '26.1' = '26.1.0.19-beta'; '26.1.1' = '26.1.1.15-beta'; '26.1.2' = '26.1.2.94'
    '26.2' = '26.2.0.41-beta'; '26.3' = '26.3.0.1-beta'
}

if (-not (Test-Path -LiteralPath $env:JAVA_HOME)) { throw 'JAVA_HOME must point to the required JDK for NeoForge smoke tests.' }
if (-not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin/javac.exe'))) { throw "JDK not found under JAVA_HOME: $env:JAVA_HOME" }
if (-not (Test-Path -LiteralPath $node)) { throw "Node.js not found: $node" }
if (-not (Test-Path -LiteralPath $joinClient)) { throw "Join smoke client not found: $joinClient" }
New-Item -ItemType Directory -Path $testRoot | Out-Null
$results = [System.Collections.Generic.List[object]]::new()

for ($index = 0; $index -lt $Versions.Count; $index++) {
    $version = $Versions[$index]
    if (-not $neoVersions.ContainsKey($version)) { throw "No cached NeoForge version mapping is configured for $version" }
    $testDirectory = Join-Path $testRoot $version
    $mods = Join-Path $testDirectory 'mods'
    $configDirectory = Join-Path $testDirectory 'config/rankboard'
    New-Item -ItemType Directory -Force -Path $mods,$configDirectory | Out-Null
    Copy-Item -LiteralPath $artifact -Destination (Join-Path $mods 'rankboard.jar') -Force
    if ($ComparisonHelperJar) { Copy-Item -LiteralPath $ComparisonHelperJar -Destination (Join-Path $mods 'comparison-test-helper.jar') }

    $serverPort = 25800 + $PortOffset + $index
    $webPort = 28800 + $PortOffset + $index
    $rconPort = 29800 + $PortOffset + $index
    $encoding = [System.Text.UTF8Encoding]::new($false)
    [System.IO.File]::WriteAllText((Join-Path $testDirectory 'eula.txt'), "eula=true`n", $encoding)
    [System.IO.File]::WriteAllText((Join-Path $testDirectory 'server.properties'), @"
server-port=$serverPort
online-mode=false
enable-query=false
enable-rcon=$(($PlayerDirectoryRegression -or $OfflineDirectoryRegression -or $FlightLeaderboardRegression -or $FeatureParityRegression -or $CacheComparisonRegression).ToString().ToLowerInvariant())
rcon.port=$rconPort
rcon.password=rankboard-smoke-only
level-name=world
max-tick-time=60000
view-distance=2
simulation-distance=2
spawn-protection=0
pause-when-empty-seconds=0
"@, $encoding)
    [System.IO.File]::WriteAllText((Join-Path $configDirectory 'rankboard-web.properties'), "host=127.0.0.1`nport=$webPort`n", $encoding)

    $joinVersion = switch ($version) {
        '1.21' { '1.21.1'; break }
        '1.21.2' { '1.21.3'; break }
        '1.21.7' { '1.21.8'; break }
        '1.21.10' { '1.21.9'; break }
        '26.1.1' { '26.1'; break }
        '26.1.2' { '26.1'; break }
        default { $version }
    }
    $stdout = Join-Path $testDirectory 'gradle.stdout.log'
    if ($OfflineDirectoryRegression -or $CacheComparisonRegression) { Initialize-DirectoryRegressionFixture $testDirectory $version }
    $stderr = Join-Path $testDirectory 'gradle.stderr.log'
    $gameLog = Join-Path $testDirectory 'logs/latest.log'
    $subproject = switch ($version) {
        { $_ -in @('1.21', '1.21.1', '1.21.2', '1.21.3', '1.21.4') } { '1.21.4-neoforge'; break }
        { $_ -in @('1.21.5', '1.21.6', '1.21.7', '1.21.8') } { '1.21.5-neoforge'; break }
        { $_ -in @('1.21.9', '1.21.10') } { '1.21.10-neoforge'; break }
        '1.21.11' { '1.21.11-neoforge'; break }
        { $_ -in @('26.1', '26.1.1', '26.1.2', '26.2') } { '26.1.2-neoforge'; break }
        '26.3' { '26.3-neoforge'; break }
        default { throw "No NeoForge subproject mapped for $version" }
    }
    $command = @()
    if ($javaHomesArgument) { $command += $javaHomesArgument }
    $command += @(
        ":${subproject}:runServer", '-Psmoke_run=true',
        "-Prankboard_run_directory=$testDirectory",
        '--no-daemon', '--console=plain'
    )
    $argumentLine = ($command | ForEach-Object { if ($_ -match '\s') { '"' + $_ + '"' } else { $_ } }) -join ' '
    $process = $null
    $ready = $false
    $joined = $false
    $failure = ''
    $dashboardHttp = $false
    try {
        $process = Start-Process -FilePath $env:ComSpec -ArgumentList @('/c', "`"$gradle`" $argumentLine") `
            -WorkingDirectory $projectRoot -RedirectStandardOutput $stdout -RedirectStandardError $stderr `
            -WindowStyle Hidden -PassThru
        $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
        while ((Get-Date) -lt $deadline) {
            Start-Sleep -Seconds 2
            if (Test-Path -LiteralPath $gameLog) {
                $text = Get-Content -Raw -LiteralPath $gameLog
                if ($text -match 'Done \(') { $ready = $true; break }
                if ($text -match 'NoClassDefFoundError|NoSuchMethodError|FATAL|FAILED TO BIND|Exception in server tick loop') {
                    $failure = 'NeoForge server log contains a startup/linkage error.'
                    break
                }
            }
            if ($process.HasExited) { $failure = "Gradle exited with code $($process.ExitCode)."; break }
        }
        if (-not $ready -and -not $failure) { $failure = 'NeoForge server did not become ready before timeout.' }
        if ($ready) {
            try {
                $response = Invoke-WebRequest -Uri "http://127.0.0.1:$webPort/" -TimeoutSec 8 -UseBasicParsing
                $dashboardHttp = $response.StatusCode -eq 200 -and $response.Content.Contains('root')
            } catch { $failure = "Dashboard HTTP smoke failed: $($_.Exception.Message)" }
            if (-not $dashboardHttp -and -not $failure) { $failure = 'Dashboard did not return the expected page.' }
        }
        if ($ready -and $OfflineDirectoryRegression -and -not $failure) {
            $apiOutput = & $node (Join-Path $PSScriptRoot 'player-directory-offline-smoke.cjs') $rconPort 2>&1 | Out-String
            $apiPassed = $LASTEXITCODE -eq 0 -and $apiOutput.Contains('OFFLINE_DIRECTORY_OK')
            $apiOutput | Set-Content -LiteralPath (Join-Path $testDirectory 'directory-api-smoke.log') -Encoding utf8
            if (-not $apiPassed) { $failure = "Offline directory API regression failed: $apiOutput" }
        }
        if ($ready -and -not $StartupOnly -and -not $failure) {
            if ($CacheComparisonRegression) {
                $comparisonMode = if ($ComparisonHelperJar) { 'headless' } else { 'network' }
                $joinOutput = & $node (Join-Path $PSScriptRoot 'cache-comparison-smoke.cjs') $serverPort $joinVersion $rconPort $testDirectory $version $comparisonMode 2>&1 | Out-String
            } elseif ($FeatureParityRegression) {
                $joinOutput = & $node (Join-Path $PSScriptRoot 'feature-parity-smoke.cjs') $serverPort $joinVersion $rconPort $webPort 2>&1 | Out-String
            } elseif ($FlightLeaderboardRegression) {
                $joinOutput = & $node (Join-Path $PSScriptRoot 'flight-leaderboard-smoke.cjs') $serverPort $joinVersion $rconPort 2>&1 | Out-String
            } elseif ($PlayerDirectoryRegression) {
                $joinOutput = & $node (Join-Path $projectRoot 'scripts/player-directory-join-smoke.cjs') $serverPort $joinVersion $rconPort 2>&1 | Out-String
            } else {
                $joinOutput = & $node $joinClient $serverPort $joinVersion 2>&1 | Out-String
            }
            $joinOutput | Set-Content -LiteralPath (Join-Path $testDirectory 'join-smoke.log') -Encoding utf8
            $joined = $LASTEXITCODE -eq 0 -and $joinOutput.Contains('JOIN_OK')
            if (-not $joined -and -not $ComparisonHelperJar) { $failure = "Offline player join failed: $joinOutput" }
            if ($FlightLeaderboardRegression -and -not $joinOutput.Contains('FLIGHT_LEADERBOARD_OK')) {
                $failure = "Long flight leaderboard regression failed: $joinOutput"
            }
            if ($FeatureParityRegression -and -not $joinOutput.Contains('FEATURE_SYNC_OK')) {
                $failure = "Feature synchronization regression failed: $joinOutput"
            }
            if ($CacheComparisonRegression -and -not $joinOutput.Contains('CACHE_COMPARISON_OK')) {
                $failure = "Cache comparison regression failed: $joinOutput"
            }
            if ($SyntheticPlayerRegression -and -not $failure) {
                $probeOutput = & $node (Join-Path $PSScriptRoot 'synthetic-player-smoke.cjs') $rconPort 2>&1 | Out-String
                $probeOutput | Set-Content -LiteralPath (Join-Path $testDirectory 'synthetic-player-smoke.log') -Encoding utf8
                if ($LASTEXITCODE -ne 0 -or -not $probeOutput.Contains('SYNTHETIC_PLAYER_OK')) { $failure = "Synthetic player regression failed: $probeOutput" }
            }
            $text = Get-Content -Raw -LiteralPath $gameLog
            if ($text -notmatch 'RankBoard NeoForge initialized|RankBoard initialized|RankBoard dual-loader prototype initialized') { $failure = 'RankBoard did not initialize.' }
            if ($text -match 'NoClassDefFoundError|NoSuchMethodError|Exception in server tick loop|Couldn.t place player in world') {
                $failure = 'NeoForge server log contains a Minecraft linkage/runtime exception.'
            }
        }
    } finally {
        if ($null -ne $process -and -not $process.HasExited) {
            $serverProcesses = Get-CimInstance Win32_Process -Filter "name='java.exe'" |
                Where-Object { $_.CommandLine -and $_.CommandLine.Contains($testDirectory) }
            $serverProcesses | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
            Stop-Process -Id $process.Id -Force -ErrorAction SilentlyContinue
            $process.WaitForExit()
        }
    }
    $result = if ($failure) { $failure } elseif ($SyntheticPlayerRegression) { 'PASS (startup, web, comparison commands and synthetic player lifecycle; no TCP login)' } elseif ($ComparisonHelperJar) { 'PASS (startup, web and headless comparison commands; network login not tested)' } elseif ($StartupOnly -and $OfflineDirectoryRegression) { 'PASS (startup, web, offline directory API; player login not tested)' } elseif ($StartupOnly) { 'PASS (server startup only)' } else { 'PASS' }
    $results.Add([pscustomobject]@{ Minecraft = $version; NeoForge = $neoVersions[$version]; ServerReady = $ready; DashboardHttp = $dashboardHttp; PlayerJoined = $joined; HeadlessComparison = [bool]$ComparisonHelperJar; OfflineDirectoryApi = if ($OfflineDirectoryRegression) { $apiPassed } else { $null }; Result = $result; TestDirectory = $testDirectory })
    $joinResult = if ($StartupOnly -or $ComparisonHelperJar) { 'not-tested' } else { [string]$joined }
    Write-Host "$version NeoForge=$($neoVersions[$version]) ready=$ready web-http=$dashboardHttp join=$joinResult result=$result"
}

$results | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $testRoot 'test-results.json') -Encoding utf8
$results | Format-Table -AutoSize
Write-Host "Isolated NeoForge smoke data: $testRoot"
if ($results | Where-Object { $_.Result -notlike 'PASS*' }) { exit 1 }
exit 0
