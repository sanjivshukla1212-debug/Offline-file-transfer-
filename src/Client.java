import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.Socket;
import java.io.DataInputStream;

class Client{
    private static final String HOST ="10.102.64.68";
    private static final int PORT = 8080;
    private static final int BUFFER_SIZE = 64*1024;

    public static void main(String args[]){
        Path fileToSend = Path.of("src/sample.txt");

        try{
            long file_size = Files.size(fileToSend);
            String fileName = fileToSend.getFileName().toString();

            try(Socket s = new Socket();){
                s.connect(new InetSocketAddress(HOST,PORT), 5000);
                s.setSoTimeout(15000);
                try(InputStream fileIn = Files.newInputStream(fileToSend);
                DataOutputStream out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream(),BUFFER_SIZE));
                DataInputStream in = new DataInputStream(s.getInputStream())){


                    //sending tiny file header.
                    out.writeUTF(fileName);
                    out.writeLong(file_size);
                    out.flush();

                    long offset = in.readLong();
                    if(offset > file_size){
                        throw new IllegalStateException("Server offset("+offset+") exceeds file size ("+ file_size +")");
                    }
                    if(offset>0){
                        System.out.printf("Resuming '%s' from byte %d / %d%n", fileName,offset,file_size);
                        fileIn.skipNBytes(offset);
                    }

                    byte[] buffer = new byte[BUFFER_SIZE];
                    long sentThisSession = 0;
                    long totalSent =0 ;
                    int bytesRead;
                    while((bytesRead = fileIn.read(buffer)) != -1){
                        out.write(buffer, 0, bytesRead);
                        totalSent += bytesRead;
                        sentThisSession += bytesRead;
                    }
                    out.flush();

                    byte ack = in.readByte();
                    if(ack ==1){
                        System.out.printf("Confirmed '%s' (sent %d bytes this session, total %d/%d bytes)%n",fileName, sentThisSession, offset+sentThisSession,file_size);
                    }else{
                        System.out.println("Unexpected server ACK: "+ack);
                    }
                    System.out.printf("Sent '%s'(%d / %d bytes)%n",fileName,totalSent,file_size);
                } catch (Exception e) {
                    System.out.println(e.getMessage());
                }
            }catch(Exception e){
                System.out.println(e.getMessage());
            }
        }catch (Exception e){
            System.out.println(e.getMessage());
        }
    }
}