# Wake the PC from another Android phone

This setup uses a dedicated Android phone at home as the Wake-on-LAN sender. The other phone reaches it through Tailscale. The PC is not involved in relaying the command while asleep.

## Set up

1. Keep the desk phone on the PC's home Wi-Fi and connect both phones to the same Tailscale tailnet. Do not select an exit node unless you specifically need one.
2. Connect the desk phone to the running PhoneBox PC agent by USB once. PhoneBox stores only the PC name, local IP addresses, and eligible LAN MAC addresses as its wake target. The PC agent's credential and Claude credentials are not copied into the relay or caller app.
3. On the desk phone, open **Wake relay setup** and tap **Start wake relay**. Leave its foreground notification enabled. The screen shows its Tailscale IP address and a random wake access key.
4. On the other Android phone, open **PhoneBox Wake** and enter that address and key. Tap **Wake PC**. The caller stores them in its own Android app data and sends the command only to the specified Tailscale IP address.

The desk phone accepts only `POST /wake` on its Tailscale address. It checks the access key before looking up the locally stored PC target. It sends a Wake-on-LAN packet only when its current Wi-Fi subnet contains a previously verified PC address. A 202 response means at least one local Wi-Fi socket accepted a wake packet; it does not prove the PC received it. If the PC agent is offline, the desk phone retries for about one minute and stops when the agent responds over USB or Wi-Fi. The PC sends its current LAN MAC addresses to the desk phone over their authenticated Wi-Fi connection, so the saved wake target can recover after an adapter change.

The PC's firmware and Ethernet adapter must support and be configured for Wake-on-LAN from the desired power state. Keep the PC connected to power and the desk phone powered, on home Wi-Fi, and on Tailscale. This setup does not require router port forwarding or an external wake service.

On Android, the relay service starts after boot once it has been set up. Some phone vendors restrict automatic background starts; if the desk phone's **PhoneBox wake relay** notification is missing after a reboot, open **Wake relay setup** and tap **Start wake relay** again.

To turn off only the desk phone's display after the PC has been unreachable for 15 minutes, set **Settings › Display › Power standby** to **Sleep when the agent stops answering** and **Standby grace** to **900** seconds. Select the desk phone under **Phone connection › Phone to use**. Also set the phone's Android **Display › Sleep** timeout to a short value such as 30 seconds. PhoneBox releases its keep-awake hold after 15 minutes; Android applies its own display timeout afterward. A system timeout set to a very large value can leave the screen lit for days despite standby being active. The wake relay's foreground service remains available while the screen is off. If Android's **Stay awake while charging** developer setting is on, turn it off; the PC agent also clears it for the selected USB phone when it can see that phone through ADB.
