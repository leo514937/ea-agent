param(
    [string]$Neo4jHome = "D:\software\neo4j"
)

$ErrorActionPreference = "Stop"

function Require-Path {
    param(
        [string]$Path,
        [string]$Message
    )
    if (-not (Test-Path -Path $Path)) {
        throw $Message
    }
}

if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    throw "Java is not available in PATH. Install JDK 21 or open a shell where java works."
}

Require-Path -Path $Neo4jHome -Message "Neo4j home not found: $Neo4jHome"
Require-Path -Path (Join-Path $Neo4jHome 'lib') -Message "Neo4j lib directory not found: $Neo4jHome\lib"

$env:NEO4J_HOME = $Neo4jHome
$env:NEO4J_CONF = Join-Path $Neo4jHome 'conf'

Write-Host "Starting Neo4j in console mode..."
Write-Host "Neo4j home : $Neo4jHome"
Write-Host "Browser    : http://127.0.0.1:7474"
Write-Host "Bolt       : bolt://127.0.0.1:7687"
Write-Host "Stop       : Ctrl + C"

Push-Location $Neo4jHome
try {
    java -cp "lib/*" "-Dbasedir=$Neo4jHome" org.neo4j.server.startup.Neo4jCommand console
    if ($LASTEXITCODE -ne 0) {
        throw "Neo4j exited with code $LASTEXITCODE"
    }
} finally {
    Pop-Location
}
