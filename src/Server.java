import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import Hasher.FileCheck;


public class Server {
    private static final int port_num = 8080;
    private static final int buffer_size = 64 * 1024;
    private static final Path SAVE_Dir = Path.of("received_files");

    public static void main(String[] args) {
        byte[] buffer = new byte[buffer_size];

        try (ServerSocket sock = new ServerSocket(port_num)) {
            Discovery.startAsync(port_num);
            Files.createDirectories(SAVE_Dir);
            System.out.println("Waiting for connection on port: " + port_num + "....");

            try (Socket socket = sock.accept();
                 DataInputStream DIS = new DataInputStream(new BufferedInputStream(socket.getInputStream(), buffer_size));
                 DataOutputStream DOS = new DataOutputStream(socket.getOutputStream())) {

                System.out.println("Client connected.");

                String rawName = DIS.readUTF();
                long fileSize = DIS.readLong();

                String fileName = Path.of(rawName).getFileName().toString();
                Path partFile = SAVE_Dir.resolve(fileName + ".part");
                Path finalFile = SAVE_Dir.resolve(fileName);

                long offset = 0;
                if (Files.exists(partFile)) {
                    long existingSize = Files.size(partFile);
                    if (existingSize <= fileSize) {
                        offset = existingSize;
                    } else {
                        Files.delete(partFile);
                    }
                }

                // Tell the sender where to start sending from
                DOS.writeLong(offset);
                DOS.flush();

                System.out.printf("Receiving '%s' (%d bytes) | Resuming from: %d bytes....%n",
                        fileName, fileSize, offset);

                long remaining = fileSize - offset;
                long receivedThisSession = 0;
                long startNanos = System.nanoTime();

                // Inner try ONLY wraps writing so fileOut flushes and unlocks partFile immediately
                try (OutputStream fileOut = Files.newOutputStream(
                        partFile, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {

                    while (remaining > 0) {
                        int toRead = (int) Math.min(buffer.length, remaining);
                        int bytesRead = DIS.read(buffer, 0, toRead);
                        if (bytesRead == -1) {
                            throw new EOFException("Connection closed early with " + remaining + " bytes left");
                        }
                        fileOut.write(buffer, 0, bytesRead);
                        remaining -= bytesRead;
                        receivedThisSession += bytesRead;
                    }
                } // fileOut is now flushed and closed

                // Stop network timer before hashing
                long endNanos = System.nanoTime();

                // Read client's 32-byte SHA-256 trailer and hash partFile ONCE
                byte[] clientHash = new byte[32];
                DIS.readFully(clientHash);
                byte[] serverHash = FileCheck.sha256Bytes(partFile);

                String serverHex = HexFormat.of().formatHex(serverHash);
                String clientHex = HexFormat.of().formatHex(clientHash);

                if (MessageDigest.isEqual(serverHash, clientHash)) {
                    Files.move(partFile, finalFile, StandardCopyOption.REPLACE_EXISTING);
                    DOS.writeByte(1); // VERIFIED_OK
                    DOS.flush();

                    double elapsedSec = (endNanos - startNanos) / 1_000_000_000.0;
                    double megabytes = receivedThisSession / (1024.0 * 1024.0);
                    double speedMBps = (elapsedSec > 0) ? (megabytes / elapsedSec) : 0;

                    System.out.println("SHA-256 verified OK: " + serverHex);
                    System.out.printf("File Received in %.3f s (%.2f MB/s). Saved to: %s%n",
                            elapsedSec, speedMBps, finalFile.toAbsolutePath());
                } else {
                    Files.deleteIfExists(partFile);
                    DOS.writeByte(2); // HASH_MISMATCH
                    DOS.flush();

                    System.out.println("SHA-256 MISMATCH! Deleted " + partFile.getFileName());
                    System.out.println("Expected: " + clientHex);
                    System.out.println("Actual:   " + serverHex);
                }

            } catch (Exception e) {
                System.out.println("Transfer error: " + e.getMessage());
            }
        } catch (IOException e) {
            System.out.println("Server error: " + e.getMessage());
        }
    }
}