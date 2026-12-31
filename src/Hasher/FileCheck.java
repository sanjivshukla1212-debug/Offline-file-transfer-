package Hasher;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.io.IOException;

public class FileCheck{
    public static byte[] sha256Bytes(Path file) throws IOException{
        MessageDigest md;
        try{
            md = MessageDigest.getInstance("SHA-256");
        }catch(NoSuchAlgorithmException e){
            throw new IllegalStateException("SHA-256 not available",e);

        }
        byte[] buffer = new byte[64 *1024];
        try (InputStream in = Files.newInputStream(file)){
            int bytesRead;
            while((bytesRead = in.read(buffer)) != -1){
                md.update(buffer, 0, bytesRead);
            }
        }
        return md.digest();
    }
    public static String sha256Hex(Path file) throws IOException{
        return HexFormat.of().formatHex(sha256Bytes(file));
    }
}
