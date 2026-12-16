param(
    [Parameter(Mandatory = $true)][string]$ServiceAccountPath
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$serverRoot = Join-Path $projectRoot 'call-server'
$accountPath = (Resolve-Path -LiteralPath $ServiceAccountPath).Path
$account = Get-Content -LiteralPath $accountPath -Raw | ConvertFrom-Json
if ($account.project_id -ne 'cmrrealtime' -or !$account.private_key -or !$account.client_email) {
    throw 'Chon file service account JSON cua project cmrrealtime.'
}
$nodeCommand = Get-Command node -ErrorAction SilentlyContinue
$node = if ($nodeCommand) { $nodeCommand.Source } else { 'C:/Program Files/nodejs/node.exe' }
$npmCommand = Get-Command npm.cmd -ErrorAction SilentlyContinue
$npm = if ($npmCommand) { $npmCommand.Source } else { 'C:/Program Files/nodejs/npm.cmd' }
if (!(Test-Path -LiteralPath $node) -or !(Test-Path -LiteralPath $npm)) { throw 'Can cai Node.js LTS.' }
$env:Path = (Split-Path -Parent $node) + ';' + $env:Path
Push-Location $serverRoot
try {
    & $npm ci --no-fund --no-audit
    if ($LASTEXITCODE -ne 0) { throw 'npm ci failed' }
    & $npm test
    if ($LASTEXITCODE -ne 0) { throw 'Server tests failed' }
    $wrangler = Join-Path $serverRoot 'node_modules/wrangler/bin/wrangler.js'
    & $node $wrangler login
    if ($LASTEXITCODE -ne 0) { throw 'Cloudflare login failed' }
    & $node $wrangler deploy
    if ($LASTEXITCODE -ne 0) { throw 'Worker deployment failed' }
    $account | ConvertTo-Json -Depth 10 -Compress | & $node $wrangler secret put GOOGLE_SERVICE_ACCOUNT
    if ($LASTEXITCODE -ne 0) { throw 'Cannot upload service account secret' }
    Write-Host 'Dan Get Credential URL cua Metered (https://TEN-APP.metered.live/api/v1/turn/credentials?apiKey=...).'
    $secureUrl = Read-Host 'TURN URL (an khi nhap)' -AsSecureString
    $plainUrl = [System.Net.NetworkCredential]::new('', $secureUrl).Password
    $parsed = [uri]$plainUrl
    if ($parsed.Scheme -ne 'https' -or !$parsed.Host.EndsWith('.metered.live') -or !$parsed.Query.Contains('apiKey=')) {
        throw 'URL Metered khong hop le. Dung credential API key, khong dung account Secret Key.'
    }
    $plainUrl | & $node $wrangler secret put TURN_CREDENTIALS_URL
    $plainUrl = $null
    if ($LASTEXITCODE -ne 0) { throw 'Cannot upload TURN secret' }
    $workerUrl = (Read-Host 'Dan URL https://...workers.dev vua deploy (khong them /health)').Trim().TrimEnd('/')
    if ($workerUrl -notmatch '^https://[A-Za-z0-9.-]+(?::[0-9]+)?$') { throw 'Worker URL khong hop le' }
    $health = Invoke-RestMethod -Uri "$workerUrl/health"
    if (!$health.ok) { throw 'Worker health check failed' }
    $propertiesPath = Join-Path $projectRoot 'local.properties'
    $properties = if (Test-Path -LiteralPath $propertiesPath) { [IO.File]::ReadAllText($propertiesPath) } else { '' }
    $properties = [regex]::Replace($properties, '(?m)^CALL_SERVER_URL=.*\r?\n?', '')
    $properties = $properties.TrimEnd() + "`r`nCALL_SERVER_URL=$workerUrl`r`n"
    [IO.File]::WriteAllText($propertiesPath, $properties, [Text.UTF8Encoding]::new($false))
} finally { Pop-Location }
Write-Host 'Worker va URL Android da cau hinh. Can Publish firestore.rules trong Firebase Console.'
Write-Host 'Sau do build app va cai APK moi tren CA HAI may, mo app mot lan de dang ky FCM token.'
Push-Location $projectRoot
try {
    $jbr = 'C:/Program Files/Android/Android Studio/jbr'
    if (Test-Path -LiteralPath (Join-Path $jbr 'bin/java.exe')) { $env:JAVA_HOME = $jbr }
    & (Join-Path $projectRoot 'gradlew.bat') :app:assembleDebug --no-daemon --no-configuration-cache --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Android build failed' }
} finally { Pop-Location }
