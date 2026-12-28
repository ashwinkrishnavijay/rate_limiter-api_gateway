package com.example.gateway.security;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;
public final class Secrets {
 private Secrets(){}
 public static String hash(String value){return HexFormat.of().formatHex(digest(value));}
 public static byte[] digest(String value){try{return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
 public static boolean equal(String a,String b){return b!=null&&MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),b.getBytes(StandardCharsets.UTF_8));}
}
