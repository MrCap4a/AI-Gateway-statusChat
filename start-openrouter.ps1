# Run the demo with a free OpenRouter key, stored only in this process.
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$env:LLM_PROVIDER='openrouter'
$env:LLM_TIMEOUT='12s'
$env:LLM_RETRIES='0'
$secret=Read-Host 'OpenRouter API key' -AsSecureString
$ptr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
try { $env:OPENROUTER_API_KEY=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
if ([string]::IsNullOrWhiteSpace($env:OPENROUTER_API_KEY)) { throw 'API key is empty' }
try { & .\gradlew.bat --no-daemon bootRun --args="--server.port=8081" }
finally { Remove-Item Env:OPENROUTER_API_KEY -ErrorAction SilentlyContinue }
