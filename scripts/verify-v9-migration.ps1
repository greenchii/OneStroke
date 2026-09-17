param(
    [int]$StartupTimeoutSeconds = 30
)

$ErrorActionPreference = 'Stop'

$repositoryRoot = Resolve-Path (Join-Path $PSScriptRoot '..')
$migrationDirectory = Join-Path $repositoryRoot 'backend/src/main/resources/db/migration'
$mysqld = (Get-Command mysqld -ErrorAction Stop).Source
$mysql = (Get-Command mysql -ErrorAction Stop).Source
$mysqlAdmin = (Get-Command mysqladmin -ErrorAction Stop).Source
$mysqlBaseDirectory = Split-Path (Split-Path $mysqld -Parent) -Parent
$temporaryRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath())
$dataDirectory = Join-Path $temporaryRoot ("onestroke-v9-mysql-" + [guid]::NewGuid().ToString('N'))
$logPath = Join-Path $dataDirectory 'mysql-error.log'
$pidPath = Join-Path $dataDirectory 'mysql.pid'
$serverProcess = $null

$listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
$listener.Start()
$port = ([Net.IPEndPoint]$listener.LocalEndpoint).Port
$listener.Stop()

New-Item -ItemType Directory -Path $dataDirectory | Out-Null

try {
    & $mysqld --no-defaults "--basedir=$mysqlBaseDirectory" "--datadir=$dataDirectory" --initialize-insecure --console
    if ($LASTEXITCODE -ne 0) {
        throw "MySQL initialization failed with exit code $LASTEXITCODE"
    }

    $serverArguments = @(
        '--no-defaults',
        "--basedir=`"$mysqlBaseDirectory`"",
        "--datadir=`"$dataDirectory`"",
        '--bind-address=127.0.0.1',
        "--port=$port",
        "--log-error=`"$logPath`"",
        "--pid-file=`"$pidPath`""
    )
    $serverProcess = Start-Process -FilePath $mysqld -ArgumentList $serverArguments -WindowStyle Hidden -PassThru

    $clientArguments = @(
        '--protocol=TCP',
        '--host=127.0.0.1',
        "--port=$port",
        '--user=root',
        '--default-character-set=utf8mb4'
    )
    $deadline = [DateTime]::UtcNow.AddSeconds($StartupTimeoutSeconds)
    $ready = $false
    while ([DateTime]::UtcNow -lt $deadline) {
        & $mysqlAdmin @clientArguments ping 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) {
            $ready = $true
            break
        }
        if ($serverProcess.HasExited) {
            throw "Temporary MySQL exited during startup. See $logPath"
        }
        Start-Sleep -Milliseconds 250
    }
    if (-not $ready) {
        throw "Temporary MySQL did not become ready within $StartupTimeoutSeconds seconds"
    }

    & $mysql @clientArguments --execute='create database onestroke_learning character set utf8mb4;'
    if ($LASTEXITCODE -ne 0) {
        throw 'Could not create temporary validation database'
    }

    $legacySchema = @'
create table users (
    id bigint primary key auto_increment
);

create table practice_records (
    id bigint primary key auto_increment,
    user_id bigint not null,
    constraint fk_learning_practice_user foreign key (user_id) references users(id)
);
'@
    $legacySchema | & $mysql @clientArguments onestroke_learning
    if ($LASTEXITCODE -ne 0) {
        throw 'Could not create the legacy schema used for migration validation'
    }

    foreach ($migrationName in @(
        'V6__practice_evaluations.sql',
        'V7__practice_record_analysis_context.sql',
        'V8__calligraphy_course_catalog.sql'
    )) {
        $migrationPath = Join-Path $migrationDirectory $migrationName
        Get-Content -Raw -Encoding utf8 $migrationPath | & $mysql @clientArguments onestroke_learning
        if ($LASTEXITCODE -ne 0) {
            throw "Migration failed: $migrationName"
        }
        Write-Output "Applied $migrationName"
    }

    $legacyData = @'
insert into users (id) values (1);
insert into practice_records (id, user_id, target_char, target_style_id)
values (10, 1, 'A', 'ouyang_xun_regular_calli_tongji_beta');
insert into practice_evaluations (
    task_id, user_id, practice_id, status, target_char, target_style_id,
    reference_id, canvas_width, canvas_height, image_url, schema_version,
    model_version, capabilities_json, result_json, latency_ms
) values (
    'legacy-task', 1, 10, 'queued', 'A', 'ouyang_xun_regular_calli_tongji_beta',
    'legacy-reference', 1024, 1024, '/uploads/practice/legacy.png', 1,
    'legacy-model', '{}', '{}', 0
);
'@
    $legacyData | & $mysql @clientArguments onestroke_learning
    if ($LASTEXITCODE -ne 0) {
        throw 'Could not seed the legacy row used for migration validation'
    }

    $v9Path = Join-Path $migrationDirectory 'V9__async_course_practice_analysis.sql'
    Get-Content -Raw -Encoding utf8 $v9Path | & $mysql @clientArguments onestroke_learning
    if ($LASTEXITCODE -ne 0) {
        throw 'Migration failed: V9__async_course_practice_analysis.sql'
    }
    Write-Output 'Applied V9__async_course_practice_analysis.sql'

    $verificationSql = @'
select concat('status_default=', column_default)
from information_schema.columns
where table_schema = database() and table_name = 'practice_evaluations' and column_name = 'status';
select concat('idempotency_index=', count(*))
from information_schema.statistics
where table_schema = database() and table_name = 'practice_evaluations'
  and index_name = 'uk_practice_evaluations_idempotency';
select concat('due_index=', count(*))
from information_schema.statistics
where table_schema = database() and table_name = 'practice_evaluations'
  and index_name = 'idx_practice_evaluations_due';
select concat('legacy_status=', status, ',legacy_course=', course_id)
from practice_evaluations where task_id = 'legacy-task';
select concat('record_status=', analysis_status, ',record_course=', course_id)
from practice_records where id = 10;
'@
    $verificationOutput = @($verificationSql | & $mysql @clientArguments --batch --skip-column-names onestroke_learning)
    if ($LASTEXITCODE -ne 0) {
        throw 'Post-migration verification query failed'
    }
    $verificationOutput | ForEach-Object { Write-Output $_ }
    foreach ($expectedLine in @(
        'status_default=pending',
        'idempotency_index=1',
        'due_index=2',
        'legacy_status=pending,legacy_course=ouyang_xun_regular_100_beta',
        'record_status=pending,record_course=ouyang_xun_regular_100_beta'
    )) {
        if ($verificationOutput -notcontains $expectedLine) {
            throw "Post-migration invariant missing: $expectedLine"
        }
    }

    Write-Output "V9 migration verified on temporary MySQL at port $port."
}
finally {
    if ($serverProcess -and -not $serverProcess.HasExited) {
        $previousErrorAction = $ErrorActionPreference
        $ErrorActionPreference = 'SilentlyContinue'
        & $mysqlAdmin --protocol=TCP --host=127.0.0.1 "--port=$port" --user=root shutdown 2>$null | Out-Null
        $ErrorActionPreference = $previousErrorAction
        if (-not $serverProcess.WaitForExit(5000)) {
            Stop-Process -Id $serverProcess.Id -Force
        }
    }

    $resolvedDataDirectory = [IO.Path]::GetFullPath($dataDirectory)
    $safePrefix = $temporaryRoot.TrimEnd([IO.Path]::DirectorySeparatorChar) + [IO.Path]::DirectorySeparatorChar
    $safeLeaf = Split-Path $resolvedDataDirectory -Leaf
    if (-not $resolvedDataDirectory.StartsWith($safePrefix, [StringComparison]::OrdinalIgnoreCase) `
            -or -not $safeLeaf.StartsWith('onestroke-v9-mysql-', [StringComparison]::OrdinalIgnoreCase)) {
        throw "Refusing to remove unexpected temporary path: $resolvedDataDirectory"
    }
    if (Test-Path -LiteralPath $resolvedDataDirectory) {
        Remove-Item -LiteralPath $resolvedDataDirectory -Recurse -Force
    }
}
