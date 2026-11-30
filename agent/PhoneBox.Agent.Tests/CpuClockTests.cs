using System.Text.Json;
using PhoneBox.Agent;
using Xunit;

public sealed class CpuClockTests
{
    [Fact]
    public void AveragesReportedCoreClocksInMhz()
    {
        using var sensors = JsonDocument.Parse("""
            {"Children":[
              {"HardwareId":"/amdcpu/0","Children":[null,{"Text":"Clocks","Children":[
                {"Text":"Core #1","Type":"Clock","Value":"3,8 GHz"},
                {"Text":"CPU Core #2","Value":"4200 MHz"},
                {"Text":"Bus Speed","Type":"Clock","Value":"100 MHz"},
                {"Text":"Core #1 (Effective)","Type":"Clock","Value":"600 MHz"},
                {"Text":"Core #3","Type":"Temperature","Value":"50 MHz"},
                {"Text":"Core #1","Type":"Temperature","Value":"60 °C"},
                {"Text":"Core #4","Type":"Clock","Value":"0 MHz"}
              ]}]},
              {"HardwareId":"/gpu-nvidia/0","Children":[{"Text":"Core #1","Type":"Clock","Value":"210 MHz"}]}
            ]}
            """);

        Assert.Equal(4000, SystemMonitor.FindCpuClock(sensors.RootElement));
    }

    [Fact]
    public void NoCoreClockLeavesTheReadingUnavailable()
    {
        using var sensors = JsonDocument.Parse("""
            {"Children":[{"HardwareId":"/intelcpu/0","Children":[{"Text":"Bus Speed","Value":"100 MHz"}]}]}
            """);

        Assert.Null(SystemMonitor.FindCpuClock(sensors.RootElement));
    }
}
