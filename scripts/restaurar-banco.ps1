# ---------------------------------------------------------------
# Restaura um backup feito pelo backup-banco.ps1 num banco do PostgreSQL DO PC.
#
# Por segurança, só restaura no servidor local (localhost) e num banco com nome diferente do
# nexsite_db, a não ser que você confirme: a restauração apaga as tabelas do banco de destino.
# O banco publicado (Neon) não é tocado por este script. Para voltar o banco publicado, use o
# "Restore" do painel do Neon (ele volta o banco a um momento recente).
#
# Usuário e senha do PostgreSQL local vêm do backend\.env (DB_USER e DB_PASSWORD).
#
# Exemplo (na pasta do projeto):
#   powershell -ExecutionPolicy Bypass -File scripts\restaurar-banco.ps1 -Arquivo backups\nexsite-neondb-20261203-150000.dump -Destino nexsite_restaurado
#   -> cria o banco nexsite_restaurado (se não existir) e coloca nele as tabelas e os dados do backup
# ---------------------------------------------------------------
param(
    [Parameter(Mandatory = $true)][string]$Arquivo,
    [Parameter(Mandatory = $true)][string]$Destino
)
$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot

if (-not (Test-Path $Arquivo)) { throw "Arquivo não encontrado: $Arquivo" }
if ($Destino -notmatch '^[a-z_][a-z0-9_]*$') { throw 'Nome do banco de destino: só letras minúsculas, números e _.' }
if ($Destino -like '*_test') { throw 'O nexsite_test é dos testes automáticos (eles apagam tudo). Escolha outro nome.' }
if ($Destino -eq 'nexsite_db') {
    $ok = Read-Host 'Isso APAGA os dados atuais do nexsite_db (o banco que a API usa no PC). Digite nexsite_db para confirmar'
    if ($ok -ne 'nexsite_db') { Write-Host 'Cancelado.'; exit 1 }
}

$env_arquivo = @{}
$caminho_env = Join-Path $raiz 'backend\.env'
if (Test-Path $caminho_env) {
    foreach ($linha in Get-Content $caminho_env) {
        if ($linha -match '^\s*([A-Z_]+)\s*=\s*(.*)\s*$') { $env_arquivo[$Matches[1]] = $Matches[2].Trim('"') }
    }
}
$usuario = if ($env_arquivo.DB_USER) { $env_arquivo.DB_USER } else { 'postgres' }
if (-not $env_arquivo.DB_PASSWORD) { throw 'Senha do PostgreSQL local não encontrada no backend\.env (DB_PASSWORD).' }

function Achar-Programa([string]$nome) {
    $no_path = Get-Command $nome -ErrorAction SilentlyContinue
    if ($no_path) { return $no_path.Source }
    $instalado = Get-ChildItem "C:\Program Files\PostgreSQL\*\bin\$nome.exe" -ErrorAction SilentlyContinue |
        Sort-Object { [int]$_.Directory.Parent.Name } -Descending | Select-Object -First 1
    if ($instalado) { return $instalado.FullName }
    throw "Não achei o $nome. Instale o PostgreSQL ou coloque a pasta bin dele no PATH."
}
$psql = Achar-Programa 'psql'
$pg_restore = Achar-Programa 'pg_restore'

$env:PGPASSWORD = $env_arquivo.DB_PASSWORD   # só para este processo
try {
    $existe = & $psql --host localhost --username $usuario --dbname postgres --tuples-only --no-align `
        --command "SELECT 1 FROM pg_database WHERE datname = '$Destino'"
    if ($existe -ne '1') {
        Write-Host "Criando o banco $Destino ..."
        & $psql --host localhost --username $usuario --dbname postgres --quiet --command "CREATE DATABASE $Destino"
        if ($LASTEXITCODE -ne 0) { throw 'Não consegui criar o banco.' }
    }
    Write-Host "Restaurando $Arquivo em $Destino ..."
    & $pg_restore --host localhost --username $usuario --dbname $Destino --clean --if-exists --no-owner --no-privileges $Arquivo
    if ($LASTEXITCODE -ne 0) { throw "O pg_restore terminou com erro (código $LASTEXITCODE)." }

    Write-Host 'Pronto. Linhas em cada tabela:'
    & $psql --host localhost --username $usuario --dbname $Destino --command `
        ("SELECT table_name AS tabela, (xpath('/row/c/text()', query_to_xml(format('SELECT count(*) AS c FROM %I', table_name), false, true, '')))[1]::text::int AS linhas " +
         "FROM information_schema.tables WHERE table_schema = 'public' ORDER BY table_name")
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}
