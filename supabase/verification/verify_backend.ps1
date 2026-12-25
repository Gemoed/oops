# Oops anonymous telemetry backend verification (matrix V1-V14).
# Feature: specs/045-anonymous-telemetry-self-update
# Contract: specs/045-anonymous-telemetry-self-update/contracts/supabase-backend-contract.md section7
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

function New-AttrString {
    param([string]$Key, [string]$Value)
    return @{ key = $Key; value = @{ stringValue = $Value } }
}

function New-AttrInt {
    param([string]$Key, [string]$Value)
    return @{ key = $Key; value = @{ intValue = $Value } }
}

function New-AttrBool {
    param([string]$Key, [bool]$Value)
    return @{ key = $Key; value = @{ boolValue = $Value } }
}

function New-OtlpRecord {
    param(
        [string]$EventId,
        [string]$EventName,
        [object[]]$Attributes
    )
    $nowMs = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
    $timeUnixNano = [string]($nowMs * 1000000)
    $allAttributes = New-Object System.Collections.ArrayList
    [void]$allAttributes.Add((New-AttrString -Key "event_id" -Value $EventId))
    foreach ($attr in $Attributes) {
        [void]$allAttributes.Add($attr)
    }
    return @{
        timeUnixNano = $timeUnixNano
        observedTimeUnixNano = $timeUnixNano
        body = @{ stringValue = $EventName }
        attributes = @($allAttributes.ToArray())
    }
}

function New-UsageCountRecord {
    param(
        [string]$EventId,
        [string]$Action,
        [string]$Day
    )
    return New-OtlpRecord -EventId $EventId -EventName "usage_counts" -Attributes @(
        (New-AttrString -Key "day" -Value $Day),
        (New-AttrString -Key "action" -Value $Action),
        (New-AttrInt -Key "count" -Value "1")
    )
}

function New-OtlpPayload {
    param(
        [string]$InstallId,
        [string]$SessionId,
        [object[]]$Records
    )
    return @{
        resourceLogs = @(
            @{
                resource = @{
                    attributes = @(
                        (New-AttrString -Key "service.name" -Value "oops-android"),
                        (New-AttrString -Key "distinct_id" -Value $InstallId),
                        (New-AttrString -Key "`$session_id" -Value $SessionId),
                        (New-AttrString -Key "app_version" -Value "0.1.0"),
                        (New-AttrInt -Key "app_build" -Value "1"),
                        (New-AttrString -Key "os_version" -Value "15 (API 35)"),
                        (New-AttrString -Key "environment" -Value $Environment),
                        (New-AttrBool -Key "`$process_person_profile" -Value $false),
                        (New-AttrBool -Key "`$geoip_disable" -Value $true)
                    )
                }
                scopeLogs = @(
                    @{
                        scope = @{ name = "oops.android.telemetry"; version = "1" }
                        logRecords = @($Records)
                    }
                )
            }
        )
    }
}

function Send-Ingest {
    param(
        [string]$Url,
        [string]$Key,
        [hashtable]$Headers,
        [object]$Payload
    )
    $envelope = @{ payload = $Payload }
    $json = ConvertTo-Json -InputObject $envelope -Depth 20 -Compress
    return Invoke-Api -Method "POST" -Url "$Url/rest/v1/rpc/ingest_otlp" -Headers $Headers -Body $json
}

$BaseUrl = $ProjectUrl.TrimEnd('/')
$Headers = @{
    "apikey" = $PublishableKey
    "Authorization" = "Bearer $PublishableKey"
    "Accept" = "application/json"
}
$SelectHeaders = @{
    "apikey" = $PublishableKey
    "Authorization" = "Bearer $PublishableKey"
}
$TableHeadersProfile = @{
    "apikey" = $PublishableKey
    "Authorization" = "Bearer $PublishableKey"
    "Accept-Profile" = "telemetry"
    "Content-Profile" = "telemetry"
}

$today = [DateTimeOffset]::UtcNow.ToString("yyyy-MM-dd")
$installA = [guid]::NewGuid().ToString()
$sessionA = [guid]::NewGuid().ToString()
$eventA1 = [guid]::NewGuid().ToString()
$eventA2 = [guid]::NewGuid().ToString()
$validRecords = @(
    (New-OtlpRecord -EventId $eventA1 -EventName "app_launched" -Attributes @(
        (New-AttrString -Key "previous_session" -Value "clean")
    )),
    (New-OtlpRecord -EventId $eventA2 -EventName "usage_counts" -Attributes @(
        (New-AttrString -Key "day" -Value $today),
        (New-AttrString -Key "action" -Value "searches"),
        (New-AttrInt -Key "count" -Value "1")
    ))
)
$validPayload = New-OtlpPayload -InstallId $installA -SessionId $sessionA -Records $validRecords

# V1 - valid insert
$v1 = Send-Ingest -Url $BaseUrl -Key $PublishableKey -Headers $Headers -Payload $validPayload
$v1Pass = $v1.Status -eq 200 -and ($v1.Body -match '"accepted"\s*:\s*2')
Write-Result -Id "V1" -Description "Valid OTLP insert" -Status $(if ($v1Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0} {1}" -f $v1.Status, $v1.Body.Trim())
if (-not $v1Pass) { $script:Failures++ }

# V2 - replay dedupe
$v2 = Send-Ingest -Url $BaseUrl -Key $PublishableKey -Headers $Headers -Payload $validPayload
$v2Pass = $v2.Status -eq 200 -and ($v2.Body -match '"accepted"\s*:\s*0') -and ($v2.Body -match '"duplicates"\s*:\s*2')
Write-Result -Id "V2" -Description "Replay dedupe" -Status $(if ($v2Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0} {1}" -f $v2.Status, $v2.Body.Trim())
if (-not $v2Pass) { $script:Failures++ }

# V3 - SELECT denied
$v3a = Invoke-Api -Method "GET" -Url "$BaseUrl/rest/v1/log_records?select=id" -Headers $SelectHeaders
$v3b = Invoke-Api -Method "GET" -Url "$BaseUrl/rest/v1/event_catalog?select=event_name" -Headers $TableHeadersProfile
$v3c = Invoke-Api -Method "GET" -Url "$BaseUrl/rest/v1/install_rate_buckets?select=install_id" -Headers $TableHeadersProfile
$v3Pass = ($v3a.Status -ge 400 -or $v3a.Body.Trim() -eq "[]") -and
    ($v3b.Status -ge 400 -or $v3b.Body.Trim() -eq "[]") -and
    ($v3c.Status -ge 400 -or $v3c.Body.Trim() -eq "[]")
Write-Result -Id "V3" -Description "SELECT denied" -Status $(if ($v3Pass) { "PASS" } else { "FAIL" }) -Detail ("log_records={0}, event_catalog={1}, install_rate_buckets={2}" -f $v3a.Status, $v3b.Status, $v3c.Status)
if (-not $v3Pass) { $script:Failures++ }

# V4 - direct INSERT denied
$insertBody = ConvertTo-Json -InputObject @{
    event_id = [guid]::NewGuid().ToString()
    install_id = [guid]::NewGuid().ToString()
    session_id = [guid]::NewGuid().ToString()
    event_name = "app_launched"
    environment = $Environment
    occurred_at = [DateTimeOffset]::UtcNow.ToString("o")
    app_version = "0.1.0"
    app_build = 1
    os_version = "15 (API 35)"
    attributes = @{ previous_session = "clean" }
} -Compress
$v4 = Invoke-Api -Method "POST" -Url "$BaseUrl/rest/v1/log_records" -Headers ($TableHeadersProfile + @{ "Prefer" = "return=minimal" }) -Body $insertBody
$v4Pass = $v4.Status -ge 400
Write-Result -Id "V4" -Description "Direct INSERT denied" -Status $(if ($v4Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0}" -f $v4.Status)
if (-not $v4Pass) { $script:Failures++ }

# V5 - UPDATE/DELETE denied
$v5a = Invoke-Api -Method "PATCH" -Url "$BaseUrl/rest/v1/log_records?id=eq.1" -Headers ($TableHeadersProfile + @{ "Prefer" = "return=minimal" }) -Body '{"event_name":"app_launched"}'
$v5b = Invoke-Api -Method "DELETE" -Url "$BaseUrl/rest/v1/log_records?id=eq.1" -Headers $TableHeadersProfile
$v5Pass = ($v5a.Status -ge 400) -and ($v5b.Status -ge 400)
Write-Result -Id "V5" -Description "UPDATE/DELETE denied" -Status $(if ($v5Pass) { "PASS" } else { "FAIL" }) -Detail ("UPDATE={0}, DELETE={1}" -f $v5a.Status, $v5b.Status)
if (-not $v5Pass) { $script:Failures++ }

# V6 - DDL via exposed API denied (no SQL RPC exposed)
$v6 = Invoke-Api -Method "POST" -Url "$BaseUrl/rest/v1/rpc/exec_sql" -Headers $Headers -Body '{"query":"select 1"}'
$v6Pass = $v6.Status -ge 400 -and $v6.Status -ne 500
Write-Result -Id "V6" -Description "DDL route absent/denied" -Status $(if ($v6Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0}" -f $v6.Status)
if (-not $v6Pass) { $script:Failures++ }

# V7 - other public table denied
$v7 = Invoke-Api -Method "GET" -Url "$BaseUrl/rest/v1/other_public_table?select=*" -Headers $SelectHeaders
$v7Pass = $v7.Status -ge 400 -and $v7.Status -ne 500
Write-Result -Id "V7" -Description "Unknown/other table denied" -Status $(if ($v7Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0}" -f $v7.Status)
if (-not $v7Pass) { $script:Failures++ }

# V8 - unknown event / unknown attribute rejected
$badInstall = [guid]::NewGuid().ToString()
$badSession = [guid]::NewGuid().ToString()
$unknownEvent = New-OtlpPayload -InstallId $badInstall -SessionId $badSession -Records @(
    (New-OtlpRecord -EventId ([guid]::NewGuid().ToString()) -EventName "not_a_real_event" -Attributes @())
)
$badAttr = New-OtlpPayload -InstallId $badInstall -SessionId $badSession -Records @(
    (New-OtlpRecord -EventId ([guid]::NewGuid().ToString()) -EventName "app_launched" -Attributes @(
        (New-AttrString -Key "previous_session" -Value "clean"),
        (New-AttrString -Key "url" -Value "https://example.invalid")
    ))
)
$v8a = Send-Ingest -Url $BaseUrl -Key $PublishableKey -Headers $Headers -Payload $unknownEvent
$v8b = Send-Ingest -Url $BaseUrl -Key $PublishableKey -Headers $Headers -Payload $badAttr
$v8Pass = ($v8a.Status -eq 400) -and ($v8b.Status -eq 400)
Write-Result -Id "V8" -Description "Unknown event/attribute rejected" -Status $(if ($v8Pass) { "PASS" } else { "FAIL" }) -Detail ("event={0}, attribute={1}" -f $v8a.Status, $v8b.Status)
if (-not $v8Pass) { $script:Failures++ }

# V9 - oversized payload rejected
$oversizedPayload = @{
    resourceLogs = $validPayload.resourceLogs
    padding = ("x" * 70000)
}
$v9 = Send-Ingest -Url $BaseUrl -Key $PublishableKey -Headers $Headers -Payload $oversizedPayload
$v9Pass = $v9.Status -eq 400
Write-Result -Id "V9" -Description "Oversized payload rejected" -Status $(if ($v9Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0}" -f $v9.Status)
if (-not $v9Pass) { $script:Failures++ }

# V10 - >60 records rejected
$manyInstall = [guid]::NewGuid().ToString()
$manySession = [guid]::NewGuid().ToString()
$manyRecords = New-Object System.Collections.ArrayList
for ($i = 0; $i -lt 61; $i++) {
    [void]$manyRecords.Add((New-UsageCountRecord -EventId ([guid]::NewGuid().ToString()) -Action "onboarding_completed" -Day $today))
}
$manyPayload = New-OtlpPayload -InstallId $manyInstall -SessionId $manySession -Records @($manyRecords.ToArray())
$v10 = Send-Ingest -Url $BaseUrl -Key $PublishableKey -Headers $Headers -Payload $manyPayload
$v10Pass = $v10.Status -eq 400
Write-Result -Id "V10" -Description ">60 records rejected" -Status $(if ($v10Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0}" -f $v10.Status)
if (-not $v10Pass) { $script:Failures++ }

# V11 - hourly rate limit (240/hour per install)
$rateInstall = [guid]::NewGuid().ToString()
$rateSession = [guid]::NewGuid().ToString()
$rateOk = $true
for ($batch = 0; $batch -lt 4; $batch++) {
    $batchRecords = New-Object System.Collections.ArrayList
    for ($i = 0; $i -lt 60; $i++) {
        [void]$batchRecords.Add((New-UsageCountRecord -EventId ([guid]::NewGuid().ToString()) -Action "onboarding_completed" -Day $today))
    }
    $batchPayload = New-OtlpPayload -InstallId $rateInstall -SessionId $rateSession -Records @($batchRecords.ToArray())
    $batchResponse = Send-Ingest -Url $BaseUrl -Key $PublishableKey -Headers $Headers -Payload $batchPayload
    if ($batchResponse.Status -ne 200) {
        $rateOk = $false
        Write-Host ("  rate batch {0} failed: HTTP {1} {2}" -f $batch, $batchResponse.Status, $batchResponse.Body)
        break
    }
}
$overRecord = New-OtlpPayload -InstallId $rateInstall -SessionId $rateSession -Records @(
    (New-UsageCountRecord -EventId ([guid]::NewGuid().ToString()) -Action "onboarding_completed" -Day $today)
)
$v11 = Send-Ingest -Url $BaseUrl -Key $PublishableKey -Headers $Headers -Payload $overRecord
$v11Pass = $rateOk -and $v11.Status -eq 400 -and ($v11.Body -match "rate_limited")
Write-Result -Id "V11" -Description "Over 240 records/hour rejected" -Status $(if ($v11Pass) { "PASS" } else { "FAIL" }) -Detail ("HTTP {0} {1}" -f $v11.Status, $v11.Body.Trim())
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
