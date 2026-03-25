param(
    [string]$BackendBaseUrl = "http://127.0.0.1:8123/api",
    [string]$SidecarBaseUrl = "http://127.0.0.1:8128",
    [string]$Content = "This extraction test input includes modules, constraints, and requirement relations.",
    [string]$DocumentId = "codex-task-$(Get-Date -Format 'yyyyMMddHHmmss')"
)

$ErrorActionPreference = "Stop"

function Write-Step {
    param([string]$Message)
    Write-Host ""
    Write-Host "==== $Message ===="
}

function Ensure-Json {
    param([object]$Value)
    if ($Value -is [string]) {
        return $Value
    }
    return ($Value | ConvertTo-Json -Depth 30)
}

function Invoke-JsonPost {
    param(
        [string]$Url,
        [object]$Body
    )
    $json = Ensure-Json $Body
    return Invoke-RestMethod -Method Post -Uri $Url -ContentType "application/json; charset=utf-8" -Body $json -TimeoutSec 120
}

function Get-ErrorBodyFromException {
    param([object]$Exception)
    if (-not $Exception -or -not $Exception.Response) {
        return ""
    }
    try {
        $stream = $Exception.Response.GetResponseStream()
        if (-not $stream) {
            return ""
        }
        $reader = New-Object System.IO.StreamReader($stream)
        $body = $reader.ReadToEnd()
        $reader.Dispose()
        return $body
    } catch {
        return ""
    }
}

function Diagnose-CommonAuthIssue {
    param([string]$Text)
    if ($Text -match "HTTP 401" -or $Text -match "Unauthorized" -or $Text -match '"code"\s*:\s*401') {
        return "API key missing or invalid"
    }
    if ($Text -match "HTTP 402" -or $Text -match "Insufficient credits" -or $Text -match '"code"\s*:\s*402') {
        return "Account credits insufficient"
    }
    if ($Text -match "HTTP 429" -or $Text -match "rate limit" -or $Text -match '"code"\s*:\s*429') {
        return "Rate limited"
    }
    if ($Text -match "Model not found") {
        return "Model or base URL mismatch"
    }
    return ""
}

function Test-AuthPreflight {
    param(
        [string]$BackendUrl
    )
    Write-Step "Auth/Credit preflight"

    $probePayload = @{
        content = "System includes telemetry module and reliability constraints for extraction check."
        documentId = "preflight-$(Get-Date -Format 'yyyyMMddHHmmss')"
        params = @{
            runtimeConfig = @{}
        }
    }

    try {
        $startResp = Invoke-JsonPost -Url "$BackendUrl/ontology/extractions/start" -Body $probePayload
        $events = Read-SseEvents -Url "$BackendUrl/ontology/extractions/$($startResp.taskId)/stream"
        $errorEvent = $events | Where-Object { $_.event -eq "error" } | Select-Object -First 1
        $finalEvent = $events | Where-Object { $_.event -eq "final" } | Select-Object -First 1

        if ($errorEvent) {
            $combined = $errorEvent.data
            Write-Host "preflight FAIL: $combined"
            $diagnosis = Diagnose-CommonAuthIssue -Text $combined
            if ($diagnosis) {
                Write-Host "diagnosis: $diagnosis"
                return $false
            }
            Write-Host "diagnosis: unknown preflight issue."
            return $false
        }

        if (-not $finalEvent) {
            Write-Host "preflight FAIL: no final event returned."
            return $false
        }

        $finalObj = $finalEvent.data | ConvertFrom-Json
        Write-Host "preflight PASS: model invocation available."
        Write-Host "preflight sample nodes=$(@($finalObj.response.nodes).Count), edges=$(@($finalObj.response.edges).Count)"
        return $true
    } catch {
        $msg = $_.Exception.Message
        $errorBody = Get-ErrorBodyFromException -Exception $_.Exception
        $combined = ($msg + " " + $errorBody)
        Write-Host "preflight FAIL: $msg"
        if ($errorBody) {
            Write-Host "preflight error body: $errorBody"
        }
        $diagnosis = Diagnose-CommonAuthIssue -Text $combined
        if ($diagnosis) {
            Write-Host "diagnosis: $diagnosis"
            return $false
        }
        Write-Host "diagnosis: unknown preflight issue."
        return $false
    }
}

function Read-SseEvents {
    param([string]$Url)

    $resp = Invoke-WebRequest -UseBasicParsing -Method Get -Uri $Url -Headers @{ Accept = "text/event-stream" } -TimeoutSec 180
    $raw = $resp.Content
    $reader = New-Object System.IO.StringReader($raw)

    $events = New-Object System.Collections.Generic.List[object]
    $eventName = "message"
    $dataBuffer = New-Object System.Text.StringBuilder

    while ($true) {
        $line = $reader.ReadLine()
        if ($null -eq $line) {
            break
        }
        if ($line -like "event:*") {
            $eventName = $line.Substring(6).Trim()
            continue
        }
        if ($line -like "data:*") {
            if ($dataBuffer.Length -gt 0) {
                [void]$dataBuffer.Append("`n")
            }
            [void]$dataBuffer.Append($line.Substring(5).Trim())
            continue
        }
        if ([string]::IsNullOrWhiteSpace($line)) {
            if ($dataBuffer.Length -gt 0) {
                $events.Add([pscustomobject]@{
                    event = $eventName
                    data = $dataBuffer.ToString()
                }) | Out-Null
            }
            $eventName = "message"
            $dataBuffer.Clear() | Out-Null
        }
    }

    if ($dataBuffer.Length -gt 0) {
        $events.Add([pscustomobject]@{
            event = $eventName
            data = $dataBuffer.ToString()
        }) | Out-Null
    }

    $reader.Dispose()
    return $events
}

Write-Step "Health checks"
$sidecarHealth = Invoke-RestMethod -Method Get -Uri "$SidecarBaseUrl/health" -TimeoutSec 20
Write-Host "sidecar: $($sidecarHealth | ConvertTo-Json -Compress)"
$backendProbe = Invoke-JsonPost -Url "$BackendBaseUrl/ontology/rag/search" -Body @{ query = "health"; topK = 1 }
Write-Host "backend reachable: $($backendProbe -ne $null)"

$canProceed = Test-AuthPreflight -BackendUrl $BackendBaseUrl
if (-not $canProceed) {
    Write-Step "Stopped"
    throw "Preflight indicates key/credit/model issue. Skip full extraction task flow."
}

$payload = @{
    content = $Content
    documentId = $DocumentId
    params = @{
        runtimeConfig = @{}
    }
}

Write-Step "Start task"
$startResp = Invoke-JsonPost -Url "$BackendBaseUrl/ontology/extractions/start" -Body $payload
$taskId = $startResp.taskId
$recordId = $startResp.recordId
Write-Host "taskId=$taskId"
Write-Host "recordId=$recordId"

Write-Step "Stream task"
$events = Read-SseEvents -Url "$BackendBaseUrl/ontology/extractions/$taskId/stream"
$eventNames = @($events | ForEach-Object { $_.event })
Write-Host "events: $($eventNames -join ', ')"

$errorEvent = $events | Where-Object { $_.event -eq "error" } | Select-Object -First 1
$finalEvent = $events | Where-Object { $_.event -eq "final" } | Select-Object -First 1

if ($eventNames -contains "RAG" -or (($events | Where-Object { $_.event -eq "stage" -and $_.data -match "RAG" }).Count -gt 0)) {
    throw "Unexpected RAG stage found in stream events"
}

if ($errorEvent) {
    Write-Host "stream error payload: $($errorEvent.data)"
    throw "Task stream ended with error event"
}

if (-not $finalEvent) {
    throw "Task stream ended without final event"
}

$finalObj = $finalEvent.data | ConvertFrom-Json
if ($finalObj.response.raw.PSObject.Properties.Name -contains "rag") {
    throw "Final raw payload still contains rag field"
}
Write-Host "final OK: nodes=$(@($finalObj.response.nodes).Count), edges=$(@($finalObj.response.edges).Count)"

Write-Step "Record detail"
$record = Invoke-RestMethod -Method Get -Uri "$BackendBaseUrl/ontology/extractions/records/$recordId" -TimeoutSec 60
Write-Host "record status=$($record.status)"
Write-Host "layer sizes: L0=$(@($record.layers.L0).Count), L1=$(@($record.layers.L1).Count), L2=$(@($record.layers.L2).Count), L3=$(@($record.layers.L3).Count)"

Write-Step "Refresh"
$refreshResp = Invoke-JsonPost -Url "$BackendBaseUrl/ontology/extractions/$recordId/refresh" -Body @{}
Write-Host "refresh taskId=$($refreshResp.taskId), recordId=$($refreshResp.recordId)"

Write-Step "Stop smoke"
$stopSeed = Invoke-JsonPost -Url "$BackendBaseUrl/ontology/extractions/start" -Body $payload
$stopResp = Invoke-JsonPost -Url "$BackendBaseUrl/ontology/extractions/$($stopSeed.taskId)/stop" -Body @{}
Write-Host "stop status=$($stopResp.status), message=$($stopResp.message)"

Write-Step "Done"
Write-Host "Task-based extraction checks passed."
