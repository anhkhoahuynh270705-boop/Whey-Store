param([string]$ComposeFile = 'docker-compose.yml')
$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $configText = docker compose -f $ComposeFile config --format json
    if ($LASTEXITCODE -ne 0) { throw 'Cannot resolve Docker Compose configuration.' }
    $config = ($configText -join "`n") | ConvertFrom-Json
    $container = $config.services.postgres.container_name
    $password = $config.services.'branch-service'.environment.DB_PASSWORD
    if (!$container -or !$password) { throw 'Missing Postgres container or branch password.' }
    $script = [System.IO.File]::ReadAllText((Join-Path $PSScriptRoot 'migrate-branches.sh'))
    $script | docker exec -i -e "BRANCH_DB_PASSWORD=$password" $container sh -c "tr -d '\r' | sh -s"
    if ($LASTEXITCODE -ne 0) { throw 'Branch migration failed. Do not switch the gateway yet.' }
} finally {
    Pop-Location
}
