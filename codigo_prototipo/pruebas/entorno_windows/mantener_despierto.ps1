# Impide que Windows se suspenda mientras dura la medicion. Lo lanza medir.bat en segundo plano.
# Usa SetThreadExecutionState(ES_CONTINUOUS | ES_SYSTEM_REQUIRED): no cambia la configuracion de
# energia del sistema; el pedido solo vale mientras este proceso vive (la pantalla si puede apagarse).
# Termina, y Windows vuelve a su comportamiento normal, cuando medir.bat borra la marca o cuando se
# cierra su ventana.
param([Parameter(Mandatory = $true)][string]$Marca)

$ventana = (Get-CimInstance Win32_Process -Filter "ProcessId=$PID").ParentProcessId   # cmd.exe de medir.bat
Add-Type -Namespace Tesis -Name Energia -MemberDefinition @'
[DllImport("kernel32.dll")] public static extern uint SetThreadExecutionState(uint estado);
'@
$ES_CONTINUOUS = [uint32]2147483648      # 0x80000000
$ES_SYSTEM_REQUIRED = [uint32]1

if ([Tesis.Energia]::SetThreadExecutionState($ES_CONTINUOUS -bor $ES_SYSTEM_REQUIRED) -eq 0) {
    Write-Host "Aviso: no se pudo impedir la suspension. Configure Energia en 'Nunca' durante la medicion."
    exit 1
}
try {
    while ((Test-Path -LiteralPath $Marca) -and (Get-Process -Id $ventana -ErrorAction SilentlyContinue)) {
        Start-Sleep -Seconds 5
    }
} finally {
    [void][Tesis.Energia]::SetThreadExecutionState($ES_CONTINUOUS)   # devuelve el control a Windows
}
