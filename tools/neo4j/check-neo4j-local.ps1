param(
    [string]$BoltHost = "127.0.0.1",
    [int]$BoltPort = 7687,
    [string]$BrowserUrl = "http://127.0.0.1:7474",
    [string]$BackendBaseUrl = "http://127.0.0.1:8123/api",
    [string]$RecordId = ""
)

$ErrorActionPreference = "Stop"

function Write-Step {
    param([string]$Message)
    Write-Host ""
    Write-Host "==== $Message ===="
}

Write-Step "Browser HTTP"
try {
    $resp = Invoke-WebRequest -UseBasicParsing -Method Get -Uri $BrowserUrl -TimeoutSec 10
    Write-Host "Browser reachable: status=$($resp.StatusCode)"
} catch {
    throw "Neo4j Browser is not reachable at $BrowserUrl"
}

Write-Step "Bolt Port"
try {
    $result = Test-NetConnection -ComputerName $BoltHost -Port $BoltPort -WarningAction SilentlyContinue
    if (-not $result.TcpTestSucceeded) {
        throw "Bolt port test failed"
    }
    Write-Host "Bolt reachable: $BoltHost`:$BoltPort"
} catch {
    throw "Neo4j Bolt port is not reachable at $BoltHost`:$BoltPort"
}

if (-not [string]::IsNullOrWhiteSpace($RecordId)) {
    Write-Step "Backend -> Neo4j"
    $body = @{ recordId = $RecordId } | ConvertTo-Json
    try {
        $resp = Invoke-RestMethod -Method Post -Uri "$BackendBaseUrl/ontology/graphs/neo4j/generate" -ContentType "application/json; charset=utf-8" -Body $body -TimeoutSec 30
        Write-Host "Graph generation OK for recordId=$RecordId"
        Write-Host ($resp | ConvertTo-Json -Depth 10)
    } catch {
        throw "Backend graph generation failed for recordId=$RecordId. $($_.Exception.Message)"
    }
} else {
    Write-Step "Backend -> Neo4j"
    Write-Host "Skipped. Pass -RecordId <recordId> to verify graph generation."
}

Write-Step "Done"
Write-Host "Neo4j local checks passed."
