import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Scanner;

public class FileCheck{
    public static void main(String[]args) throws Exception{
        Scanner sc = new Scanner(System.in);
        System.out.println("Enter file path: ");
        String inputPath = sc.nextLine().trim().replace("\"","");
        long startnanos = System.nanoTime();
        Path file = Path.of(inputPath);
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[64*1024];

        try(InputStream in = Files.newInputStream(file)){
            int bytesRead;
            while((bytesRead = in.read(buffer)) !=-1){
                md.update(buffer, 0, bytesRead);
            }
        }
        String fingerprint = HexFormat.of().formatHex(md.digest());
        long endnanos = System.nanoTime();
        System.out.println("SHA-256: "+fingerprint);
        System.out.println("time = "+((endnanos-startnanos)/1_000_000_000.0)+" s");
    }
}