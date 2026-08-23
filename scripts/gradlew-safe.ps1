[CmdletBinding()]
param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]] $GradleArguments
)

$ErrorActionPreference = "Stop"

$repositoryRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$hashBytes = [System.Security.Cryptography.SHA256]::HashData(
    [System.Text.Encoding]::UTF8.GetBytes($repositoryRoot)
)
$repositoryId = ([System.Convert]::ToHexString($hashBytes)).Substring(0, 12).ToLowerInvariant()
$junctionPath = Join-Path ([System.IO.Path]::GetTempPath()) "thermal-assistant-$repositoryId"

if (Test-Path -LiteralPath $junctionPath) {
    $junction = Get-Item -LiteralPath $junctionPath -Force
    $junctionTarget = [string] $junction.Target
    if ($junction.LinkType -ne "Junction" -or $junctionTarget -ne $repositoryRoot) {
        throw "安全构建路径已被其他文件占用：$junctionPath"
    }
} else {
    New-Item -ItemType Junction -Path $junctionPath -Target $repositoryRoot | Out-Null
}

Push-Location $junctionPath
try {
    & (Join-Path $junctionPath "gradlew.bat") @GradleArguments
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
