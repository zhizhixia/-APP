param(
    [Parameter(Mandatory = $true)]
    [string]$PackageDirectory,
    [int]$Port = 8765
)

$resolvedPackageDirectory = (Resolve-Path -LiteralPath $PackageDirectory).Path
$requiredFiles = @("manifest.json", "content.json")
foreach ($requiredFile in $requiredFiles) {
    $candidate = Join-Path $resolvedPackageDirectory $requiredFile
    if (-not (Test-Path -LiteralPath $candidate -PathType Leaf)) {
        throw "Missing required test package file: $candidate"
    }
}

$listener = [System.Net.HttpListener]::new()
$listener.Prefixes.Add("http://127.0.0.1:$Port/")
$listener.Start()
Write-Host "Serving signed test update files from $resolvedPackageDirectory at http://127.0.0.1:$Port/"
Write-Host "Press Ctrl+C to stop."

try {
    while ($listener.IsListening) {
        $context = $listener.GetContext()
        $name = [System.IO.Path]::GetFileName($context.Request.Url.AbsolutePath)
        if ($name -notin $requiredFiles) {
            $context.Response.StatusCode = 404
            $context.Response.Close()
            continue
        }
        $path = Join-Path $resolvedPackageDirectory $name
        $bytes = [System.IO.File]::ReadAllBytes($path)
        $context.Response.StatusCode = 200
        $context.Response.ContentType = "application/json; charset=utf-8"
        $context.Response.ContentLength64 = $bytes.Length
        $context.Response.OutputStream.Write($bytes, 0, $bytes.Length)
        $context.Response.Close()
    }
} finally {
    $listener.Stop()
    $listener.Close()
}
