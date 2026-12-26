# Oops anonymous telemetry backend verification (matrix V1-V14) for direct PostgREST inserts.
# Feature: specs/045-anonymous-telemetry-self-update
# Contract: specs/045-anonymous-telemetry-self-update/contracts/supabase-backend-contract.md section 7
#
# Uses only the project publishable/anon key for V1-V11 and REST-observable V12 probes.
# V12 catalog/privilege checks, V13 retention execution, and V14 security advisors require
# service-level access and are verified via Supabase MCP and recorded in supabase/README.md;
# this script reports them as SKIP with the reason so the matrix stays complete.

param(
    [Parameter(Mandatory = $true)]
    [string]$ProjectUrl,

    [Parameter(Mandatory = $true)]
    [string]$PublishableKey,

    [Parameter(Mandatory = $false)]
    [ValidateSet("dev", "test", "production")]
    [string]$Environment = "test"
)

$ErrorActionPreference = "Stop"
$script:Failures = 0
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
Add-Type -AssemblyName System.Net.Http
$script:HttpClient = New-Object System.Net.Http.HttpClient
$script:HttpClient.Timeout = [TimeSpan]::FromSeconds(60)

function Write-Result {
    param(
        [string]$Id,
        [string]$Description,
        [string]$Status,
        [string]$Detail
    )
    Write-Host ("[{0}] {1,-4} {2}{3}" -f $Status, $Id, $Description, $(if ($Detail) { " - $Detail" } else { "" }))
}

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Url,
        [hashtable]$Headers,
        [string]$Body = ""
    )
    $request = New-Object System.Net.Http.HttpRequestMessage
    try {
        $request.Method = New-Object System.Net.Http.HttpMethod($Method)
        $request.RequestUri = [Uri]$Url
        foreach ($headerName in $Headers.Keys) {
            [void]$request.Headers.TryAddWithoutValidation($headerName, [string]$Headers[$headerName])
        }
        if ($Body -ne "") {
            $request.Content = New-Object System.Net.Http.StringContent($Body, [System.Text.Encoding]::UTF8, "application/json")
        }
        $response = $script:HttpClient.SendAsync($request).GetAwaiter().GetResult()
        $content = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        return @{ Status = [int]$response.StatusCode; Body = [string]$content }
    } catch {
        return @{ Status = 0; Body = $_.Exception.Message }
    } finally {
        $request.Dispose()
    }
}

function New-EventRow {
    param(
        [guid]$EventId = [guid]::NewGuid(),
        [guid]$InstallId,
        [guid]$SessionId,
        [string]$EventName = "app_launched",
        [hashtable]$Attributes,
        [string]$OccurredAt = "",
        [string]$AppVersion = "0.1.0",
        [string]$OsVersion = "15 (API 35)"
    )
    if ([string]::IsNullOrEmpty($OccurredAt)) {
        $OccurredAt = [DateTimeOffset]::UtcNow.ToString("o")
    }
    return [ordered]@{
        event_id = $EventId.ToString()
        install_id = $InstallId.ToString()
        session_id = $SessionId.ToString()
        event_name = $EventName
        environment = $Environment
        occurred_at = $OccurredAt
        app_version = $AppVersion
        app_build = 1
        os_version = $OsVersion
        attributes = $Attributes
    }
}

$BaseUrl = $ProjectUrl.TrimEnd('/')
$Headers = @{
    "apikey" = $PublishableKey
    "Authorization" = "Bearer $PublishableKey"
    "Accept" = "application/json"
}
$InsertHeaders = $Headers + @{ "Prefer" = "return=minimal" }

function Send-Insert {
    param([object[]]$Rows)
    $json = ConvertTo-Json -InputObject @($Rows) -Depth 12 -Compress
    return Invoke-Api -Method "POST" -Url "$BaseUrl/rest/v1/telemetry_events" -Headers $InsertHeaders -Body $json
}

$today = [DateTimeOffset]::UtcNow.ToString("yyyy-MM-dd")
$installA = [guid]::NewGuid()
$sessionA = [guid]::NewGuid()
$eventA1 = [guid]::NewGuid()
$eventA2 = [guid]::NewGuid()
$validRows = @(
    (New-EventRow -EventId $eventA1 -InstallId $installA -SessionId $sessionA -EventName "app_launched" -Attributes @{ previous_session = "clean" }),
    (New-EventRow -EventId $eventA2 -InstallId $installA -SessionId $sessionA -EventName "usage_counts" -Attributes @{ day = $today; action = "searches"; count = 1 })
)

# V1 - valid direct insert
$v1 = Send-Insert -Rows $validRows
$v1Pass = $v1.Status -eq 201
Write-Result -Id "V1" -Description "Valid direct INSERT" -Status $(if ($v1Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0} {1}" -f $v1.Status, $v1.Body.Trim())
if (-not $v1Pass) { $script:Failures++ }

# V2 - replay is rejected as duplicate conflict (PK unique) and stores no duplicate rows
$v2 = Send-Insert -Rows $validRows
$v2Pass = $v2.Status -eq 409 -and ($v2.Body -match "23505")
Write-Result -Id "V2" -Description "Replay duplicate rejected" -Status $(if ($v2Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0} {1}" -f $v2.Status, $v2.Body.Trim())
if (-not $v2Pass) { $script:Failures++ }

# V3 - SELECT denied
$v3 = Invoke-Api -Method "GET" -Url "$BaseUrl/rest/v1/telemetry_events?select=event_id" -Headers $Headers
$v3Pass = $v3.Status -ge 400 -or $v3.Body.Trim() -eq "[]"
Write-Result -Id "V3" -Description "SELECT denied" -Status $(if ($v3Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0}" -f $v3.Status)
if (-not $v3Pass) { $script:Failures++ }

# V4 - oversized attributes rejected by CHECK constraint
$oversized = New-EventRow -InstallId ([guid]::NewGuid()) -SessionId ([guid]::NewGuid()) -EventName "app_launched" -Attributes @{ previous_session = "clean"; padding = ("x" * 3000) }
$v4 = Send-Insert -Rows @($oversized)
$v4Pass = $v4.Status -eq 400 -and ($v4.Body -match "23514|violates check constraint")
Write-Result -Id "V4" -Description "Oversized attributes rejected" -Status $(if ($v4Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0}" -f $v4.Status)
if (-not $v4Pass) { $script:Failures++ }

# V5 - UPDATE/DELETE denied
$v5a = Invoke-Api -Method "PATCH" -Url "$BaseUrl/rest/v1/telemetry_events?event_id=eq.$eventA1" -Headers $InsertHeaders -Body '{"event_name":"app_launched"}'
$v5b = Invoke-Api -Method "DELETE" -Url "$BaseUrl/rest/v1/telemetry_events?event_id=eq.$eventA1" -Headers $Headers
$v5Pass = ($v5a.Status -ge 400) -and ($v5b.Status -ge 400)
Write-Result -Id "V5" -Description "UPDATE/DELETE denied" -Status $(if ($v5Pass) { "PASS" } else { "FAIL" }) -Detail ("UPDATE={0}, DELETE={1}" -f $v5a.Status, $v5b.Status)
if (-not $v5Pass) { $script:Failures++ }

# V6 - DDL via exposed API denied (no SQL RPC exposed)
$v6 = Invoke-Api -Method "POST" -Url "$BaseUrl/rest/v1/rpc/exec_sql" -Headers $Headers -Body '{"query":"select 1"}'
$v6Pass = $v6.Status -ge 400 -and $v6.Status -ne 500
Write-Result -Id "V6" -Description "DDL route absent/denied" -Status $(if ($v6Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0}" -f $v6.Status)
if (-not $v6Pass) { $script:Failures++ }

# V7 - other public table denied
$v7 = Invoke-Api -Method "GET" -Url "$BaseUrl/rest/v1/other_public_table?select=*" -Headers $Headers
$v7Pass = $v7.Status -ge 400 -and $v7.Status -ne 500
Write-Result -Id "V7" -Description "Unknown/other table denied" -Status $(if ($v7Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0}" -f $v7.Status)
if (-not $v7Pass) { $script:Failures++ }

# V8 - unknown event / unknown attribute rejected
$badInstall = [guid]::NewGuid()
$badSession = [guid]::NewGuid()
$unknownEvent = New-EventRow -InstallId $badInstall -SessionId $badSession -EventName "not_a_real_event" -Attributes @{}
$badAttr = New-EventRow -InstallId $badInstall -SessionId $badSession -EventName "app_launched" -Attributes @{ previous_session = "clean"; url = "https://example.invalid" }
$v8a = Send-Insert -Rows @($unknownEvent)
$v8b = Send-Insert -Rows @($badAttr)
$v8Pass = ($v8a.Status -eq 400) -and ($v8b.Status -eq 400)
Write-Result -Id "V8" -Description "Unknown event/attribute rejected" -Status $(if ($v8Pass) { "PASS" } else { "FAIL" }) -Detail ("event={0}, attribute={1}" -f $v8a.Status, $v8b.Status)
if (-not $v8Pass) { $script:Failures++ }

# V9 - oversized text columns rejected
$longText = New-EventRow -InstallId $badInstall -SessionId $badSession -EventName "app_launched" -Attributes @{ previous_session = "clean" } -AppVersion ("v" * 33) -OsVersion ("o" * 33)
$v9 = Send-Insert -Rows @($longText)
$v9Pass = $v9.Status -eq 400
Write-Result -Id "V9" -Description "Oversized text rejected" -Status $(if ($v9Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0}" -f $v9.Status)
if (-not $v9Pass) { $script:Failures++ }

# V10 - timestamp outside allowed window rejected
$oldTime = [DateTimeOffset]::UtcNow.AddDays(-8).ToString("o")
$badTime = New-EventRow -InstallId $badInstall -SessionId $badSession -EventName "app_launched" -Attributes @{ previous_session = "clean" } -OccurredAt $oldTime
$v10 = Send-Insert -Rows @($badTime)
$v10Pass = $v10.Status -eq 400
Write-Result -Id "V10" -Description "Stale timestamp rejected" -Status $(if ($v10Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0}" -f $v10.Status)
if (-not $v10Pass) { $script:Failures++ }

# V11 - invalid usage shape (missing required detail) rejected
$badUsage = New-EventRow -InstallId $badInstall -SessionId $badSession -EventName "usage_counts" -Attributes @{ day = $today; action = "settings_pane_opened"; count = 1 }
$v11 = Send-Insert -Rows @($badUsage)
$v11Pass = $v11.Status -eq 400 -and ($v11.Body -match "telemetry_events_attributes_shape_check")
Write-Result -Id "V11" -Description "Invalid usage attributes rejected" -Status $(if ($v11Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0}" -f $v11.Status)
if (-not $v11Pass) { $script:Failures++ }

# V12 - RLS/grants catalog check (service-level, via Supabase MCP)
Write-Result -Id "V12" -Description "RLS/grants catalog check" -Status "SKIP" -Detail "verified via Supabase MCP catalog queries; REST denial probes covered by V3-V7"
# V13 - retention purge execution (service-level, via Supabase MCP)
Write-Result -Id "V13" -Description "Retention purge" -Status "SKIP" -Detail "verified via Supabase MCP telemetry.purge_expired() test; pg_cron/operator schedule recorded in README"
# V14 - security advisors (via Supabase MCP)
Write-Result -Id "V14" -Description "Security advisors" -Status "SKIP" -Detail "verified via Supabase MCP get_advisors(security); results recorded in README"

if ($script:Failures -gt 0) {
    Write-Host ""
    Write-Host ("FAILED: {0} verification check(s) failed." -f $script:Failures)
    exit 1
}
Write-Host ""
Write-Host "PASSED: all REST verification checks passed (V12-V14 require MCP evidence)."
exit 0
