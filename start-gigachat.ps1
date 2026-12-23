# Run the demo with a GigaChat Freemium authorization key, stored only in this process.
param([int]$Port = 8081)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$jdk17 = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.17.10-hotspot'
if (Test-Path -LiteralPath (Join-Path $jdk17 'bin\java.exe')) { $env:JAVA_HOME = $jdk17 }
$env:LLM_PROVIDER='gigachat'
$env:LLM_TIMEOUT='25s'
$env:LLM_RETRIES='0'
$secret=Read-Host 'GigaChat Authorization key' -AsSecureString
$ptr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
try { $env:GIGACHAT_AUTHORIZATION_KEY=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
if ([string]::IsNullOrWhiteSpace($env:GIGACHAT_AUTHORIZATION_KEY)) { throw 'API key is empty' }
try { & .\gradlew.bat --no-daemon bootRun --args="--server.port=$Port" }
finally { Remove-Item Env:GIGACHAT_AUTHORIZATION_KEY -ErrorAction SilentlyContinue }
