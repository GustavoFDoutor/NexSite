# ---------------------------------------------------------------
# Backup do banco do NexSite com o pg_dump (vem junto com o PostgreSQL).
#
# Gera um arquivo em backups\ no formato do próprio PostgreSQL (-Fc: compactado, e dá para restaurar
# só uma tabela se precisar). Guarda os 10 mais novos e apaga os mais antigos.
#
# De onde vem a conexão (nenhuma senha fica neste arquivo):
#   1) -Url e -Usuario, se você passar (a senha é perguntada sem aparecer na tela);
#   2) senão, as variáveis de ambiente DB_URL, DB_USER e DB_PASSWORD;
#   3) senão, o arquivo backend\.env (o mesmo que a API usa no PC).
#
# Exemplos (na pasta do projeto):
#   powershell -ExecutionPolicy Bypass -File scripts\backup-banco.ps1
#       -> banco do PC (backend\.env)
#   powershell -ExecutionPolicy Bypass -File scripts\backup-banco.ps1 -Url "jdbc:postgresql://HOST/neondb?sslmode=require" -Usuario USUARIO
#       -> banco publicado (Neon); a senha é perguntada
# Para voltar um backup: scripts\restaurar-banco.ps1
# ---------------------------------------------------------------
param(
    [string]$Url,
    [string]$Usuario,
    [int]$Manter = 10
)
$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot

function Ler-Env([string]$arquivo) {
    $valores = @{}
    if (Test-Path $arquivo) {
        foreach ($linha in Get-Content $arquivo) {
            if ($linha -match '^\s*([A-Z_]+)\s*=\s*(.*)\s*$') { $valores[$Matches[1]] = $Matches[2].Trim('"') }
        }
    }
    return $valores
}

function Achar-Programa([string]$nome) {
    $no_path = Get-Command $nome -ErrorAction SilentlyContinue
    if ($no_path) { return $no_path.Source }
    $instalado = Get-ChildItem "C:\Program Files\PostgreSQL\*\bin\$nome.exe" -ErrorAction SilentlyContinue |
        Sort-Object { [int]$_.Directory.Parent.Name } -Descending | Select-Object -First 1
    if ($instalado) { return $instalado.FullName }
    throw "Não achei o $nome. Instale o PostgreSQL ou coloque a pasta bin dele no PATH."
}

# ----- conexão -----
$env_arquivo = Ler-Env (Join-Path $raiz 'backend\.env')
$senha = $null
if ($Url) {
    if (-not $Usuario) { throw 'Com -Url, informe também -Usuario.' }
    $seguro = Read-Host "Senha do usuário $Usuario" -AsSecureString
    $senha = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($seguro))
} else {
    $Url     = if ($env:DB_URL)  { $env:DB_URL }  elseif ($env_arquivo.DB_URL)  { $env_arquivo.DB_URL }  else { 'jdbc:postgresql://localhost:5432/nexsite_db' }
    $Usuario = if ($env:DB_USER) { $env:DB_USER } elseif ($env_arquivo.DB_USER) { $env_arquivo.DB_USER } else { 'postgres' }
    $senha   = if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { $env_arquivo.DB_PASSWORD }
    if (-not $senha) { throw 'Senha do banco não encontrada: defina DB_PASSWORD ou crie o backend\.env.' }
}

# jdbc:postgresql://HOST[:PORTA]/BANCO[?sslmode=...]
if ($Url -notmatch '^(jdbc:)?postgres(ql)?://([^/:?]+)(:(\d+))?/([^?]+)(\?(.*))?$') { throw "Endereço do banco em formato inesperado: $Url" }
$servidor = $Matches[3]
$porta    = if ($Matches[5]) { $Matches[5] } else { '5432' }
$banco    = $Matches[6]
$sslmode  = if ($Matches[8] -match 'sslmode=([a-z-]+)') { $Matches[1] } else { 'prefer' }

# ----- backup -----
$pasta = Join-Path $raiz 'backups'
New-Item -ItemType Directory -Force $pasta | Out-Null
$arquivo = Join-Path $pasta ("nexsite-{0}-{1}.dump" -f $banco, (Get-Date -Format 'yyyyMMdd-HHmmss'))
$pg_dump = Achar-Programa 'pg_dump'

Write-Host "Fazendo backup do banco '$banco' em $servidor ..."
$env:PGPASSWORD = $senha      # só para este processo; não aparece na tela nem fica salvo
$env:PGSSLMODE  = $sslmode
try {
    & $pg_dump --host $servidor --port $porta --username $Usuario --dbname $banco --format custom --no-owner --no-privileges --file $arquivo
    if ($LASTEXITCODE -ne 0) { throw "O pg_dump falhou (código $LASTEXITCODE)." }
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    Remove-Item Env:PGSSLMODE -ErrorAction SilentlyContinue
}

$tamanho = [math]::Round((Get-Item $arquivo).Length / 1KB, 1)
Write-Host "Pronto: $arquivo ($tamanho KB)"

# ----- guarda só os mais novos de cada banco -----
Get-ChildItem $pasta -Filter "nexsite-$banco-*.dump" | Sort-Object Name -Descending |
    Select-Object -Skip $Manter | ForEach-Object { Remove-Item $_.FullName; Write-Host "Apagado o backup antigo $($_.Name)" }
