param([string]$MeteredDomain = 'cmrrealtime.metered.live')
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
$form = New-Object System.Windows.Forms.Form
$form.Text = 'Cau hinh TURN cho CMRREALTIME'
$form.Size = New-Object System.Drawing.Size(550, 245)
$form.StartPosition = 'CenterScreen'
$form.TopMost = $true
$label = New-Object System.Windows.Forms.Label
$label.Text = 'Nhap domain Metered va dan REST API KEY cua credential da tao.'
$label.Location = New-Object System.Drawing.Point(15, 15)
$label.Size = New-Object System.Drawing.Size(510, 35)
$domain = New-Object System.Windows.Forms.TextBox
$domain.Location = New-Object System.Drawing.Point(15, 55)
$domain.Width = 500
$domain.Text = $MeteredDomain
$key = New-Object System.Windows.Forms.TextBox
$key.Location = New-Object System.Drawing.Point(15, 95)
$key.Width = 500
$key.UseSystemPasswordChar = $true
$button = New-Object System.Windows.Forms.Button
$button.Location = New-Object System.Drawing.Point(330, 140)
$button.Size = New-Object System.Drawing.Size(185, 35)
$button.Text = 'Luu va kiem tra TURN'
$button.DialogResult = [System.Windows.Forms.DialogResult]::OK
$form.AcceptButton = $button
$form.Controls.AddRange(@($label, $domain, $key, $button))
if ($form.ShowDialog() -ne [System.Windows.Forms.DialogResult]::OK) { throw 'Chua nhap API key Metered.' }
$hostName = $domain.Text.Trim()
$apiKey = $key.Text.Trim()
if ($hostName -notmatch '^[a-zA-Z0-9-]+\.metered\.live$' -or $apiKey -notmatch '^[a-zA-Z0-9_-]{10,256}$') {
    throw 'Domain hoac API key khong dung dinh dang.'
}
$credentialUrl = 'https://' + $hostName + '/api/v1/turn/credentials?apiKey=' + [uri]::EscapeDataString($apiKey)
try { $ice = Invoke-RestMethod -Uri $credentialUrl -TimeoutSec 15 } catch { throw 'Khong lay duoc TURN. Kiem tra domain va credential API key.' }
if (!($ice | Where-Object { ($_.urls -join ',') -match 'turns?:' })) { throw 'Metered chua tra ve TURN server.' }
Write-Output ('TURN provider validated: ' + @($ice).Count + ' ICE server entries')
$root = Split-Path -Parent $PSScriptRoot
Push-Location (Join-Path $root 'call-server')
try {
    $env:Path = 'C:/Program Files/nodejs;' + $env:Path
    $credentialUrl | & 'C:/Program Files/nodejs/node.exe' node_modules/wrangler/bin/wrangler.js secret put TURN_CREDENTIALS_URL
    if ($LASTEXITCODE -ne 0) { throw 'Khong luu duoc TURN secret vao Cloudflare.' }
} finally {
    $key.Clear()
    $apiKey = $null
    $credentialUrl = $null
    $form.Dispose()
    Pop-Location
}
