using System.Globalization;
using System.Net;
using LibreHardwareMonitor.Hardware;

var builder = WebApplication.CreateSlimBuilder(args);
builder.WebHost.ConfigureKestrel(k => k.Listen(IPAddress.Loopback, 8085));
var app = builder.Build();
var computer = new Computer { IsCpuEnabled = true };
computer.Open();
app.Lifetime.ApplicationStopped.Register(computer.Close);

var cpu = computer.Hardware.Where(d => d.HardwareType == HardwareType.Cpu).ToArray();
var sensorLock = new Lock();
app.MapGet("/data.json", () =>
{
    lock (sensorLock)
    {
        foreach (var device in cpu) device.Update();

        var devices = cpu.Select(device => new
        {
            device.Name,
            HardwareId = device.Identifier.ToString(),
            Children = device.Sensors
                .Where(sensor => sensor.Value is > 0 && sensor.SensorType is SensorType.Temperature or SensorType.Power or SensorType.Clock)
                .Select(sensor => new
                {
                    Text = sensor.Name,
                    Type = sensor.SensorType.ToString(),
                    Value = sensor.Value!.Value.ToString("0.0", CultureInfo.InvariantCulture) +
                        (sensor.SensorType switch { SensorType.Temperature => " °C", SensorType.Clock => " MHz", _ => " W" }),
                }).ToArray(),
        }).ToArray();
        return Results.Json(new { Children = devices }, new System.Text.Json.JsonSerializerOptions());
    }
});
app.Run();
