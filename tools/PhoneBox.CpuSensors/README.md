# Local CPU sensor reader for PhoneBox

Windows does not provide PhoneBox with the CPU package temperature, package power, or live core clocks. This small reader uses LibreHardwareMonitorLib 0.9.6 and serves only `http://127.0.0.1:8085/data.json`. It does not read credentials or make outbound requests. PhoneBox reads that address every two seconds when it is available.

The PawnIO driver and administrator rights are required for the Ryzen 7 5800H sensors on this PC. Running the reader without elevation can return an empty sensor list.

Build with the .NET 10 SDK:

```powershell
dotnet publish tools/PhoneBox.CpuSensors -c Release -r win-x64 --self-contained true -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true -o "$env:LOCALAPPDATA\PhoneBox\cpu-sensors"
```

Run `Register-Startup.ps1` from an elevated PowerShell to create a **highest privileges** task at user logon. It uses interactive logon and requires no stored password. The task's action is `%LOCALAPPDATA%\PhoneBox\cpu-sensors\PhoneBoxCpuSensors.exe`. PhoneBox's `libreHardwareMonitorPort` must be `8085`.

Verify `http://127.0.0.1:8085/data.json` has nonempty CPU sensors, then check `/api/state` on PhoneBox's local settings port for `pc.cpuTemp`, `pc.cpuPower`, and `pc.cpuClock`. The sensor listener must remain on loopback; do not open it in Windows Firewall.
