$ErrorActionPreference = 'Stop'
$dir = Join-Path $env:LOCALAPPDATA 'PhoneBox\cpu-sensors'
$exe = Join-Path $dir 'PhoneBoxCpuSensors.exe'
$result = Join-Path $dir 'startup-result.txt'

try {
    $admin = [Security.Principal.WindowsPrincipal]::new([Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
    if (-not $admin) { throw 'Administrator approval is required to register the elevated sensor task.' }
    if (-not (Test-Path -LiteralPath $exe -PathType Leaf)) { throw 'Installed CPU reader is missing.' }

    $name = 'PhoneBox CPU Sensors'
    $user = "$env:USERDOMAIN\$env:USERNAME"
    $action = New-ScheduledTaskAction -Execute $exe -WorkingDirectory $dir
    $trigger = New-ScheduledTaskTrigger -AtLogOn -User $user
    $principal = New-ScheduledTaskPrincipal -UserId $user -LogonType Interactive -RunLevel Highest
    $settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1) -ExecutionTimeLimit ([TimeSpan]::Zero) -MultipleInstances IgnoreNew
    Register-ScheduledTask -TaskName $name -Action $action -Trigger $trigger -Principal $principal -Settings $settings -Force | Out-Null
    Set-Content -LiteralPath $result -Value 'registered' -NoNewline
} catch {
    Set-Content -LiteralPath $result -Value ('failed: ' + $_.Exception.Message) -NoNewline
    exit 1
}
