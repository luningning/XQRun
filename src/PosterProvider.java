package local.xq.run;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;

public final class PosterProvider extends ContentProvider {
    static Uri uri(String name){return Uri.parse("content://local.xq.run.poster/"+name);}
    public boolean onCreate(){return true;}
    public String getType(Uri uri){return "image/png";}
    public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        if(uri.getLastPathSegment()==null||!uri.getLastPathSegment().matches("[a-f0-9-]{36}\\.png")||!uri(uri.getLastPathSegment()).equals(uri)||!"r".equals(mode))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(new File(getContext().getCacheDir(),uri.getLastPathSegment()),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Cursor query(Uri u,String[] p,String s,String[] args,String sort){return null;}
    public int delete(Uri u,String s,String[] args){return 0;}
    public int update(Uri u,ContentValues v,String s,String[] args){return 0;}
    public Uri insert(Uri u,ContentValues v){return null;}
}
