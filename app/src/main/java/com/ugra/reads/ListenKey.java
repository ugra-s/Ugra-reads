package com.ugra.reads;
import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
public final class ListenKey {
    private static final String ALIAS="ugra.listen.key.v1";
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("listen_secret",Context.MODE_PRIVATE);}
    private static SecretKey secret(boolean create)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        if(!create)return null;
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());return g.generateKey();
    }
    public static boolean has(Context c){return prefs(c).contains("cipher")&&prefs(c).contains("iv");}
    public static boolean save(Context c,String value){if(value==null||value.isEmpty())return false;try{Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,secret(true));byte[] encrypted=cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));return prefs(c).edit().putString("cipher",Base64.encodeToString(encrypted,Base64.NO_WRAP)).putString("iv",Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)).commit();}catch(Exception e){return false;}}
    public static String load(Context c){if(!has(c))return "";try{SecretKey key=secret(false);if(key==null)return "";Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,Base64.decode(prefs(c).getString("iv",""),Base64.DEFAULT)));return new String(cipher.doFinal(Base64.decode(prefs(c).getString("cipher",""),Base64.DEFAULT)),StandardCharsets.UTF_8);}catch(Exception e){return "";}}
    public static void clear(Context c){prefs(c).edit().clear().commit();try{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);ks.deleteEntry(ALIAS);}catch(Exception ignored){}}
    private ListenKey(){}
}
