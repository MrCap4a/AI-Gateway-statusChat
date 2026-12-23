$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$env:LLM_PROVIDER='gigachat'
$env:LLM_TIMEOUT='25s'
$env:LLM_RETRIES='0'
$secret=Read-Host 'Paste GigaChat Authorization key (hidden), then press Enter' -AsSecureString
$ptr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
try { $env:GIGACHAT_AUTHORIZATION_KEY=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
if ([string]::IsNullOrWhiteSpace($env:GIGACHAT_AUTHORIZATION_KEY)) { throw 'Empty key' }
try {
    $p=Start-Process -FilePath 'C:\Program Files\Eclipse Adoptium\jdk-17.0.17.10-hotspot\bin\java.exe' -ArgumentList '-Xms32m','-Xmx256m','-jar','build\libs\status-explainer-1.0.0.jar','--server.port=8082' -WorkingDirectory $PSScriptRoot -WindowStyle Hidden -RedirectStandardOutput (Join-Path $PSScriptRoot 'chat-run.log') -RedirectStandardError (Join-Path $PSScriptRoot 'chat-error.log') -PassThru
    [IO.File]::WriteAllText((Join-Path $PSScriptRoot 'chat.pid'),[string]$p.Id)
    Write-Host 'Server started in the background. You can close this window.'
} finally { Remove-Item Env:GIGACHAT_AUTHORIZATION_KEY -ErrorAction SilentlyContinue }