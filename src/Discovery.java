import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;

public class Discovery{
    private static final int DISCOVERY_PORT = 48888;
    private static final String MAGIC = "DROPLINK_V1";

    public static void startAsync(int tcpPort) {
        Thread beaconThread = new Thread(() -> {
            String hostName;
            try {
                hostName = InetAddress.getLocalHost().getHostName();
            } catch (Exception e) {
                hostName = "Desktop-Receiver";
            }

            byte[] payload = (MAGIC + "|" + hostName + "|" + tcpPort)
                    .getBytes(StandardCharsets.UTF_8);

            try (DatagramSocket udp = new DatagramSocket()) {
                udp.setBroadcast(true);

                while (!Thread.currentThread().isInterrupted()) {
                    broadcastToAllInterfaces(udp, payload);
                    Thread.sleep(1500);
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                System.err.println("Discovery beacon error: " + e.getMessage());
            }
        }, "udp-discovery-beacon");

        beaconThread.setDaemon(true); // Stops automatically when Server exits
        beaconThread.start();
    }

    private static void broadcastToAllInterfaces(DatagramSocket udp, byte[] payload) {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface netIf = interfaces.nextElement();
                if (!netIf.isUp() || netIf.isLoopback()) continue;

                for (InterfaceAddress addr : netIf.getInterfaceAddresses()) {
                    InetAddress broadcast = addr.getBroadcast();
                    if (broadcast != null) {
                        DatagramPacket packet = new DatagramPacket(
                                payload, payload.length, broadcast, DISCOVERY_PORT);
                        try {
                            udp.send(packet);
                        } catch (Exception ignored) {
                            // Skip virtual interfaces that reject broadcast
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
    }
}