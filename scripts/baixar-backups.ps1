# Copia os backups do banco da VPS para este PC: uma cópia FORA do servidor.
# Se a VPS sumir, os dados continuam aqui.
#
# Usa o apelido "vps-gastos" do arquivo ~/.ssh/config e a chave do ssh-agent.
# Uso: powershell -ExecutionPolicy Bypass -File scripts\baixar-backups.ps1

$destino = Join-Path $env:USERPROFILE "Backups\app-gastos"
$manter = 30

New-Item -ItemType Directory -Force -Path $destino | Out-Null

scp "vps-gastos:backups/app-gastos_*.dump" $destino
if ($LASTEXITCODE -ne 0) {
    Write-Error "Não consegui copiar os backups da VPS (o ssh-agent está com a chave?)"
    exit 1
}

# Guarda só os $manter mais recentes no PC
Get-ChildItem $destino -Filter "app-gastos_*.dump" |
    Sort-Object Name -Descending |
    Select-Object -Skip $manter |
    Remove-Item

$total = (Get-ChildItem $destino -Filter "app-gastos_*.dump").Count
Write-Output "$(Get-Date -Format 'yyyy-MM-dd HH:mm') $total backups em $destino"
