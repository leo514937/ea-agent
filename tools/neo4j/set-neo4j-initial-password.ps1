param(
    [string]$Neo4jHome = "D:\software\neo4j",
    [string]$Password = "12345678"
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

$adminExe = Join-Path $Neo4jHome "bin\neo4j-admin.bat"
$authFile = Join-Path $Neo4jHome "data\dbms\auth"

Require-Path -Path $Neo4jHome -Message "Neo4j home not found: $Neo4jHome"
Require-Path -Path $adminExe -Message "neo4j-admin.bat not found under: $Neo4jHome\bin"

if (Test-Path -Path $authFile) {
    throw "Existing auth store detected at $authFile. Initial password can only be set before first startup."
}

Write-Host "Setting Neo4j initial password..."
& $adminExe dbms set-initial-password $Password

if ($LASTEXITCODE -ne 0) {
    throw "neo4j-admin exited with code $LASTEXITCODE"
}

Write-Host "Neo4j initial password configured."
Write-Host "Username: neo4j"
Write-Host "Password: $Password"
