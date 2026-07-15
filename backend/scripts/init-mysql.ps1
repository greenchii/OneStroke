param(
    [string]$User = 'root',
    [string]$Database = 'onestroke'
)

$ErrorActionPreference = 'Stop'

if ($Database -notmatch '^[A-Za-z0-9_]+$') {
    throw 'Database name may contain only letters, numbers, and underscores.'
}

$mysql = Get-Command mysql -ErrorAction SilentlyContinue
if (-not $mysql) {
    throw 'mysql command was not found. Add the MySQL 8 bin directory to PATH and retry.'
}

$resources = Join-Path $PSScriptRoot '..\src\main\resources\db'
$schemaPath = (Resolve-Path (Join-Path $resources 'schema.sql')).Path.Replace('\', '/')
$dataPath = (Resolve-Path (Join-Path $resources 'data.sql')).Path.Replace('\', '/')
$statement = "CREATE DATABASE IF NOT EXISTS ``$Database`` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; USE ``$Database``; SOURCE $schemaPath; SOURCE $dataPath;"

Write-Host "Initializing MySQL database '$Database' as '$User'."
Write-Host 'MySQL will ask for the password without saving it to the project.'

& $mysql.Source `
    '--default-character-set=utf8mb4' `
    "--user=$User" `
    '--password' `
    "--execute=$statement"

if ($LASTEXITCODE -ne 0) {
    throw "MySQL initialization failed with exit code $LASTEXITCODE."
}

Write-Host "MySQL database '$Database' was initialized successfully."
