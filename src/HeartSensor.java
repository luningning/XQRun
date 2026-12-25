package local.xq.run;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Context;
import android.os.*;
import java.util.*;

/** Standard BLE Heart Rate Service central. Read-only notifications; never writes to the sensor. */
final class HeartSensor {
    static final UUID SERVICE=UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb");
    static final UUID MEASUREMENT=UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb");
    static final UUID CCCD=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    static final class Entry {
        final String name,address;final int rssi;final boolean hr;
        Entry(String name,String address,int rssi,boolean hr){this.name=name;this.address=address;this.rssi=rssi;this.hr=hr;}
    }
    final Main a;
    final HeartRate state;
    final Handler handler=new Handler(Looper.getMainLooper());
    final List<Entry> found=new ArrayList<>();
    private BluetoothLeScanner scanner;
    private ScanCallback scanCallback;
    private BluetoothGatt gatt;
    private int generation;
    private boolean pendingBind;
    private String pendingName="",pendingAddress="";
    boolean scanning,connecting,connected;
    HeartSensor(Main activity){a=activity;state=a.heart;}
    boolean ready(){return connected&&state.fresh(SystemClock.elapsedRealtime());}
    String status(){
        if(connecting)return "正在连接…";
        if(connected)return "已连接";
        return scanning?"正在扫描附近蓝牙设备…":"未连接";
    }
    List<Entry> found(){
        List<Entry> list=new ArrayList<>(found);
        list.sort((x,y)->x.hr!=y.hr?(x.hr?-1:1):Integer.compare(y.rssi,x.rssi));
        return list;
    }
    void scan(){
        if(scanning||connecting)return;
        if(connected)close();
        BluetoothAdapter adapter=a.getSystemService(BluetoothManager.class).getAdapter();
        if(adapter==null||!adapter.isEnabled()){a.toast("请先开启蓝牙");return;}
        BluetoothLeScanner sc=adapter.getBluetoothLeScanner();
        if(sc==null){a.toast("无法开始蓝牙扫描");return;}
        found.clear();scanning=true;scanner=sc;
        ScanCallback cb=new ScanCallback(){
            public void onScanFailed(int code){handler.post(()->{if(scanCallback==this)finishScan();});}
            public void onScanResult(int type,ScanResult result){
                try{
                    BluetoothDevice d=result.getDevice();ScanRecord rec=result.getScanRecord();
                    boolean hr=false;
                    if(rec!=null&&rec.getServiceUuids()!=null)for(ParcelUuid uuid:rec.getServiceUuids())if(SERVICE.equals(uuid.getUuid()))hr=true;
                    String name=rec==null?null:rec.getDeviceName();
                    if(name==null||name.trim().isEmpty())name=d.getName();
                    if((name==null||name.trim().isEmpty())&&!hr)return;
                    final String address=d.getAddress(),label=name==null||name.trim().isEmpty()?address:name.trim();
                    final int rssi=result.getRssi();final boolean service=hr;
                    handler.post(()->{
                        if(scanCallback!=this)return;
                        for(Entry e:found)if(e.address.equalsIgnoreCase(address))return;
                        found.add(new Entry(label,address,rssi,service));
                        if(a.profile!=null)a.profile.refreshBindings();
                    });
                }catch(Throwable ignored){}
            }
        };
        scanCallback=cb;
        sc.startScan(null,new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),cb);
        handler.postDelayed(()->{if(scanCallback==cb)finishScan();},12000);
        if(a.profile!=null)a.profile.refreshBindings();
    }
    private void finishScan(){
        stopScan();
        if(a.profile!=null&&!a.isDestroyed())a.profile.refreshBindings();
    }
    void stopScan(){
        ScanCallback cb=scanCallback;scanCallback=null;scanning=false;
        handler.removeCallbacksAndMessages(null);
        if(cb!=null&&scanner!=null)try{scanner.stopScan(cb);}catch(RuntimeException ignored){}
    }
    void connectBound(){
        String address=a.bindings.heartAddress(),name=a.bindings.heartName();
        if(address.isEmpty()){a.toast("请先绑定心率设备");return;}
        connect(address,name,false);
    }
    void connectCandidate(String address,String name){connect(address,name,true);}
    private void connect(String address,String name,boolean bind){
        stopScan();
        closeConnection(false);
        BluetoothAdapter adapter=a.getSystemService(BluetoothManager.class).getAdapter();
        if(adapter==null||!adapter.isEnabled()){a.toast("请先开启蓝牙");return;}
        final int id=++generation;
        pendingBind=bind;pendingName=name;pendingAddress=address;connecting=true;connected=false;
        state.clear();
        try{
            gatt=adapter.getRemoteDevice(address).connectGatt(a,false,new BluetoothGattCallback(){
                public void onConnectionStateChange(BluetoothGatt g,int status,int newState){
                    handler.post(()->{
                        if(id!=generation)return;
                        if(newState==BluetoothProfile.STATE_CONNECTED){
                            if(!g.discoverServices())fail(id,"服务发现失败");
                        }else if(newState==BluetoothProfile.STATE_DISCONNECTED)fail(id,null);
                    });
                }
                public void onServicesDiscovered(BluetoothGatt g,int status){
                    handler.post(()->{
                        if(id!=generation)return;
                        if(status!=BluetoothGatt.GATT_SUCCESS){fail(id,"服务发现失败");return;}
                        BluetoothGattService svc=g.getService(SERVICE);
                        BluetoothGattCharacteristic ch=svc==null?null:svc.getCharacteristic(MEASUREMENT);
                        if(ch==null||!g.setCharacteristicNotification(ch,true)){fail(id,"不是标准心率设备");return;}
                        BluetoothGattDescriptor d=ch.getDescriptor(CCCD);
                        if(d==null){fail(id,"心率设备不支持通知");return;}
                        d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                        if(!g.writeDescriptor(d))fail(id,"无法订阅心率");
                    });
                }
                public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int status){
                    handler.post(()->{
                        if(id!=generation)return;
                        if(status!=BluetoothGatt.GATT_SUCCESS){fail(id,"无法订阅心率");return;}
                        connecting=false;connected=true;
                        if(a.profile!=null)a.profile.refreshBindings();
                        a.heartChanged();
                    });
                }
                public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c){
                    byte[] value=c.getValue();
                    handler.post(()->{if(id==generation)handle(value);});
                }
                public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value){
                    final byte[] data=value;
                    handler.post(()->{if(id==generation)handle(data);});
                }
            },BluetoothDevice.TRANSPORT_LE);
        }catch(Throwable ex){connecting=false;gatt=null;pendingBind=false;a.toast("无法连接心率设备");return;}
        if(gatt==null){connecting=false;pendingBind=false;a.toast("无法连接心率设备");return;}
        if(a.profile!=null)a.profile.refreshBindings();
    }
    private void handle(byte[] value){
        int bpm=HeartRate.parse(value);
        if(bpm<0){state.clear();a.heartChanged();return;}
        state.sample(SystemClock.elapsedRealtime(),bpm,true);
        if(pendingBind){
            a.bindings.bindHeart(pendingName,pendingAddress);pendingBind=false;
            if(a.profile!=null)a.profile.refreshBindings();
        }
        a.heartChanged();
    }
    private void fail(int id,String message){
        if(id!=generation)return;
        generation++;
        BluetoothGatt old=gatt;gatt=null;
        connecting=false;connected=false;pendingBind=false;
        state.clear();
        if(old!=null)try{old.disconnect();old.close();}catch(Throwable ignored){}
        if(message!=null)a.toast(message);
        if(a.profile!=null&&!a.isDestroyed())a.profile.refreshBindings();
        if(!a.isDestroyed())a.heartChanged();
    }
    private void closeConnection(boolean notify){
        generation++;BluetoothGatt old=gatt;gatt=null;
        connecting=false;connected=false;pendingBind=false;state.clear();
        if(old!=null)try{old.disconnect();old.close();}catch(Throwable ignored){}
        if(notify){if(a.profile!=null)a.profile.refreshBindings();if(!a.isDestroyed())a.heartChanged();}
    }
    void disconnect(){
        stopScan();closeConnection(true);
    }
    void close(){
        stopScan();closeConnection(false);
    }
}
