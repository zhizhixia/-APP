[CmdletBinding()]
param(
    [string] $SourceDirectory = "calculation-core/src/test/resources/golden/nist-srd60",
    [string] $OutputFile = "calculation-core/src/main/kotlin/cn/xzh/thermalassistant/calculation/NistThermocoupleCoefficients.kt"
)

$ErrorActionPreference = "Stop"
$sourceRoot = (Resolve-Path $SourceDirectory).Path
$outputPath = Join-Path (Resolve-Path (Split-Path $OutputFile -Parent)).Path (Split-Path $OutputFile -Leaf)
$generated = [System.Collections.Generic.List[string]]::new()
$generated.Add("package cn.xzh.thermalassistant.calculation")
$generated.Add("")
$generated.Add("// Generated from NIST SRD 60 machine-readable tables. Do not edit manually.")
$generated.Add("internal object NistThermocoupleCoefficients {")
$generated.Add("    val byType: Map<ThermocoupleType, List<ThermocouplePolynomialRange>> = mapOf(")

foreach ($typeName in @("b", "e", "j", "k", "n", "r", "s", "t")) {
    $path = Join-Path $sourceRoot "type_$typeName.tab.txt"
    $lines = Get-Content -LiteralPath $path
    $hash = (Get-FileHash -Algorithm SHA256 -LiteralPath $path).Hash
    $referenceStart = [Array]::FindIndex($lines, [Predicate[string]] { param($line) $line -match '^name: reference function' })
    if ($referenceStart -lt 0) { throw "Reference function not found in $path" }

    $ranges = [System.Collections.Generic.List[object]]::new()
    for ($index = $referenceStart; $index -lt $lines.Count; $index++) {
        if ($lines[$index] -match '^range:\s*([^,]+),\s*([^,]+),\s*(\d+)') {
            $minimum = [double]::Parse($Matches[1], [Globalization.CultureInfo]::InvariantCulture)
            $maximum = [double]::Parse($Matches[2], [Globalization.CultureInfo]::InvariantCulture)
            $order = [int]$Matches[3]
            $coefficients = [System.Collections.Generic.List[string]]::new()
            for ($offset = 1; $offset -le $order + 1; $offset++) {
                $coefficient = $lines[$index + $offset].Trim()
                if ($coefficient -notmatch '^[+-]?\d') { throw "Invalid coefficient in $path at line $($index + $offset + 1)" }
                $coefficients.Add(($coefficient -replace 'E', 'e'))
            }
            $ranges.Add([pscustomobject]@{
                Minimum = $minimum
                Maximum = $maximum
                Coefficients = $coefficients
                Exponential = $null
            })
            $index += $order + 1
            continue
        }
        if ($lines[$index] -match '^exponential:') {
            if ($ranges.Count -eq 0) { throw "Exponential term without range in $path" }
            $values = @()
            foreach ($offset in 1..3) {
                if ($lines[$index + $offset] -notmatch '=\s*([+-]?\d+\.\d+E[+-]\d+)') {
                    throw "Invalid exponential term in $path"
                }
                $values += ($Matches[1] -replace 'E', 'e')
            }
            $ranges[$ranges.Count - 1].Exponential = $values
        }
        if ($index -gt $referenceStart -and $lines[$index] -match 'Inverse coefficients') { break }
    }

    $enumName = $typeName.ToUpperInvariant()
    $generated.Add("        ThermocoupleType.$enumName to listOf(")
    foreach ($range in $ranges) {
        $minText = $range.Minimum.ToString("0.0############", [Globalization.CultureInfo]::InvariantCulture)
        $maxText = $range.Maximum.ToString("0.0############", [Globalization.CultureInfo]::InvariantCulture)
        $generated.Add("            ThermocouplePolynomialRange(")
        $generated.Add("                minimumCelsius = $minText,")
        $generated.Add("                maximumCelsius = $maxText,")
        $generated.Add("                coefficients = doubleArrayOf(")
        foreach ($coefficient in $range.Coefficients) {
            $generated.Add("                    $coefficient,")
        }
        $generated.Add("                ),")
        if ($null -ne $range.Exponential) {
            $generated.Add("                exponential = ThermocoupleExponentialTerm(")
            $generated.Add("                    amplitude = $($range.Exponential[0]),")
            $generated.Add("                    exponentFactor = $($range.Exponential[1]),")
            $generated.Add("                    centerCelsius = $($range.Exponential[2]),")
            $generated.Add("                ),")
        }
        $generated.Add("            ),")
    }
    $generated.Add("        ), // SHA-256: $hash")
}

$generated.Add("    )")
$generated.Add("}")
[System.IO.File]::WriteAllLines($outputPath, $generated, [System.Text.UTF8Encoding]::new($false))
