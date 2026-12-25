package local.xq.run;
import android.content.*;
import android.security.keystore.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Base64;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** NAS configuration is local-only. The WebDAV password is wrapped by an Android Keystore AES key. */
final class NasStore {
    private static final String KEY_ALIAS="xqrun-nas-webdav";
    private final SharedPreferences p;
    NasStore(Context context){p=context.getSharedPreferences("nas-sync",0);}
    String url(){return p.getString("url","");}
    String user(){return p.getString("user","");}
    String pin(){return p.getString("pin","");}
    String lastId(){return p.getString("lastId","");}
    long lastSync(){return p.getLong("lastSync",0);}
    boolean configured(){return !url().isEmpty()&&!user().isEmpty();}
    private SecretKey key()throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias(KEY_ALIAS)){
            KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            kg.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            kg.generateKey();
        }
        return (SecretKey)ks.getKey(KEY_ALIAS,null);
    }
    private String seal(String text)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
        byte[] iv=c.getIV(),enc=c.doFinal(text.getBytes(StandardCharsets.UTF_8));
        byte[] both=new byte[iv.length+enc.length];System.arraycopy(iv,0,both,0,iv.length);System.arraycopy(enc,0,both,iv.length,enc.length);
        return Base64.getEncoder().encodeToString(both);
    }
    private String open(String data){
        if(data==null||data.isEmpty())return "";
        try{
            byte[] both=Base64.getDecoder().decode(data);
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,both,0,12));
            return new String(c.doFinal(both,12,both.length-12),StandardCharsets.UTF_8);
        }catch(Exception ex){android.util.Log.w("XQRun","nas credentials");return "";}
    }
    boolean save(String url,String user,String password,String pin){
        try{
            SharedPreferences.Editor e=p.edit().putString("url",url).putString("user",user).putString("pin",pin==null?"":pin);
            if(password==null||password.isEmpty())e.remove("password");else e.putString("password",seal(password));
            e.commit();return true;
        }catch(Exception ex){android.util.Log.w("XQRun","nas save");return false;}
    }
    String password(){return open(p.getString("password",""));}
    void synced(String id){p.edit().putString("lastId",id).putLong("lastSync",System.currentTimeMillis()).apply();}
    void clear(){p.edit().remove("url").remove("user").remove("password").remove("pin").remove("lastId").remove("lastSync").apply();}
}
