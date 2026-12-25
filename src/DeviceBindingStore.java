package local.xq.run;
import android.content.*;

/** Device identities are local-only runtime bindings; never copy them into backups or logs. */
final class DeviceBindingStore {
    private final SharedPreferences p;
    DeviceBindingStore(Context context){p=context.getSharedPreferences("device-bindings",0);}
    String treadmillName(){return p.getString("treadmillName","");}
    String treadmillAddress(){return p.getString("treadmillAddress","");}
    void bindTreadmill(String name,String address){
        p.edit().putString("treadmillName",name==null?"":name).putString("treadmillAddress",address==null?"":address).commit();
    }
    void clearTreadmill(){p.edit().remove("treadmillName").remove("treadmillAddress").commit();}
    String heartName(){return p.getString("heartName","");}
    String heartAddress(){return p.getString("heartAddress","");}
    void bindHeart(String name,String address){
        p.edit().putString("heartName",name==null?"":name).putString("heartAddress",address==null?"":address).commit();
    }
    void clearHeart(){p.edit().remove("heartName").remove("heartAddress").commit();}
}
