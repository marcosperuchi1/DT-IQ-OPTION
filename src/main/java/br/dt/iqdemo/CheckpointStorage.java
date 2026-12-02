package br.dt.iqdemo;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Transport encoding only. The signed canonical format and validation remain unchanged. */
final class CheckpointStorage{
    static final String PREFIX="DTB64v1:";
    static boolean signed(String raw){
        return raw!=null&&raw.length()>=66&&raw.charAt(64)=='\n'&&raw.substring(0,64).matches("[a-f0-9]{64}")&&RecentM1.sha(raw.substring(65)).equals(raw.substring(0,64));
    }
    static String pack(String raw){
        if(!signed(raw))throw new IllegalArgumentException("Checkpoint sem integridade");
        return PREFIX+Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
    static String unpack(String stored){
        if(stored==null||stored.isEmpty())return stored;
        if(stored.length()>5600000)throw new IllegalArgumentException("Checkpoint acima do limite");
        if(stored.startsWith(PREFIX)){
            String raw=new String(Base64.getDecoder().decode(stored.substring(PREFIX.length())),StandardCharsets.UTF_8);
            if(!signed(raw)||!pack(raw).equals(stored))throw new IllegalArgumentException("Integridade do envelope");
            return raw;
        }
        if(signed(stored))return stored;
        // Only accept a reversible representation change when the ORIGINAL checksum matches.
        String normalized=stored.replace("\r\n","\n").replace('\r','\n');
        if(!normalized.equals(stored)&&signed(normalized))return normalized;
        normalized=stored.replace("\\n","\n");
        if(!normalized.equals(stored)&&signed(normalized))return normalized;
        return stored; // The canonical decoder must reject an invalid checksum.
    }
    static String backupOriginal(String raw){
        byte[] bytes=new byte[Math.multiplyExact(raw.length(),2)];
        for(int i=0;i<raw.length();i++){char c=raw.charAt(i);bytes[2*i]=(byte)(c>>>8);bytes[2*i+1]=(byte)c;}
        return "DTUTF16BEv1:"+Base64.getEncoder().encodeToString(bytes);
    }
}
