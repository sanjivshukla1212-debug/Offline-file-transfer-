import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.StandardCopyOption;

public class Server{
    private static final int port_num = 8080;
    private static final int buffer_size = 64*1024;
    private static final Path SAVE_Dir = Path.of("received_files");

    public static void main(String args[]){
        byte[] buffer = new byte[buffer_size];

        try(ServerSocket sock = new ServerSocket(port_num)){
            //Create a folder for received files if it does not already exist.
            Files.createDirectories(SAVE_Dir);
            System.out.println("Waiting for connection on port: "+port_num+"....");

            //Safely accept the connection..
            try(Socket socket = sock.accept();
                DataInputStream DIS = new DataInputStream(new BufferedInputStream(socket.getInputStream(),buffer_size));
                DataOutputStream DOS = new DataOutputStream(socket.getOutputStream())){

                System.out.println("Client connected.");

                String rawName = DIS.readUTF();
                long fileSize = DIS.readLong();

                String fileName = Path.of(rawName).getFileName().toString();

                Path partFile = SAVE_Dir.resolve(fileName+".part");
                Path finalFile = SAVE_Dir.resolve(fileName);

                //add a variable contaning number of bytes the receiver has already received and the sender has to skip...
                long offset =0;
                if(Files.exists(partFile)){
                    long existingSize = Files.size(partFile);
                    if(existingSize <= fileSize){
                        offset = existingSize;
                    }else{
                        Files.delete(partFile);
                    }
                }

                //Tell the sender where to start sending from...
                DOS.writeLong(offset);
                DOS.flush();

                Path outputFile = SAVE_Dir.resolve(fileName);
                try(OutputStream fileOut = Files.newOutputStream(partFile, StandardOpenOption.CREATE, StandardOpenOption.APPEND);) {


                    System.out.printf("Receiving '%s' (%d bytes) | Resuming from: %d bytes....%n", fileName, fileSize, offset);

                    long remaining = fileSize - offset;
                    long receivedThisSession = 0;
                    long startNanos = System.nanoTime();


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


                    //Rename the temporary .part file to permanant saved disc file...
                    Files.move(partFile, finalFile, StandardCopyOption.REPLACE_EXISTING);
                    DOS.writeByte(1);
                    DOS.flush();

                    long endNanos = System.nanoTime();
                    double elapsedSec = (endNanos - startNanos) / 1_000_000_000.0;
                    double megabytes = receivedThisSession / (1024.0 * 1024.0);
                    double speedMBps = (elapsedSec > 0) ? (megabytes / elapsedSec) : 0;
                    System.out.printf("File Received in %.3f s (%.2f MB/s). Saved to: %s%n",
                            elapsedSec, speedMBps, outputFile.toAbsolutePath());
                }catch(Exception e){
                    System.out.println(e.getMessage());
                }
            }catch(Exception e){
                System.out.println(e.getMessage()+" An error");
            }
        } catch (IOException e) {
            System.out.println("Server error: "+e.getMessage());
        }
    }
}