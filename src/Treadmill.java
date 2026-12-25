package local.xq.run;

import android.app.Activity;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Context;
import android.os.*;
import android.util.SparseIntArray;
import java.lang.reflect.Proxy;
import java.util.*;

/** Only this adapter knows the vendor API. Call from the main thread. */
final class Treadmill {
    // Device identity is bound at runtime in DeviceBindingStore.
    private static final String B="com.xq.ble.", L=B+"util.BleDevicesAutListener";
    interface Events {
        void data(long time,SparseIntArray frame);
        void changed(String status);
        void event(String name);
    }
    private final Activity activity;
    private final Main a;
    private final DeviceBindingStore bindings;
    private final Events events;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Handler discoveryHandler=new Handler(Looper.getMainLooper());
    private BluetoothLeScanner scanner;
    private ScanCallback callback;
    private BluetoothLeScanner discoveryScanner;
    private ScanCallback discoveryCallback;
    private Object manager;
    private int generation;
    boolean active,received;
    boolean bindingScanning;
    int scanRssi;
    long firstFrame,frameCount;
    static final class Found {
        final String name,address;int rssi;
        Found(String name,String address,int rssi){this.name=name;this.address=address;this.rssi=rssi;}
    }
    private final List<Found> found=new ArrayList<>();
    Treadmill(Main activity,Events events){
        this.activity=activity;a=activity;bindings=activity.bindings;this.events=events;
    }
    String boundName(){String n=bindings.treadmillName();return n.isEmpty()?"未绑定":n;}
    String boundAddress(){String s=bindings.treadmillAddress();return s.isEmpty()?"未绑定":s;}
    private Object instance(String name)throws Exception{
        return Class.forName(name).getField("INSTANCE").get(null);
    }
    void scan(){
        if(active)return;
        final String boundName=bindings.treadmillName(),boundAddress=bindings.treadmillAddress();
        if(boundName.isEmpty()||boundAddress.isEmpty()){events.changed("请先绑定跑步机设备");return;}
        int id=++generation;
        active=true;frameCount=0;firstFrame=0;scanRssi=0;
        try{
            BluetoothAdapter adapter=activity.getSystemService(BluetoothManager.class).getAdapter();
            scanner=adapter==null?null:adapter.getBluetoothLeScanner();
            if(scanner==null){close("请先开启蓝牙");return;}
            events.changed("搜索中");
            callback=new ScanCallback(){
                public void onScanFailed(int code){if(id==generation)close("扫描失败 "+code);}
                public void onScanResult(int type,ScanResult result){
                    if(id!=generation||callback!=this)return;
                    try{
                        BluetoothDevice d=result.getDevice();
                        ScanRecord rec=result.getScanRecord();
                        if(rec==null||!boundAddress.equalsIgnoreCase(d.getAddress()))return;
                        String name=rec.getDeviceName();
                        if(!boundName.equals(name==null?d.getName():name))return;
                        stopScan();
                        scanRssi=result.getRssi();
                        attach(id,d,rec.getBytes());
                    }catch(Throwable ex){fail(ex);}
                }
            };
            scanner.startScan(Collections.singletonList(new ScanFilter.Builder().setDeviceAddress(boundAddress).build()),
                new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),callback);
            main.postDelayed(()->{if(id==generation&&callback!=null)close("未找到设备");},30000);
        }catch(Throwable ex){fail(ex);}
    }
    private void fail(Throwable ex){
        while(ex.getCause()!=null)ex=ex.getCause();
        android.util.Log.e("XQRun","Connection",ex);
        close("连接失败，请重试");
    }
    private void stopScan(){
        ScanCallback old=callback;callback=null;
        if(old!=null&&scanner!=null)try{scanner.stopScan(old);}catch(RuntimeException ignored){}
    }
    private void attach(int id,BluetoothDevice d,byte[] bytes)throws Exception{
        events.changed("连接中");
        Context app=activity.getApplicationContext();
        Class.forName("com.tencent.mmkv.MMKV").getMethod("initialize",Context.class).invoke(null,app);
        Object init=instance(B+"BleContextInit");
        init.getClass().getMethod("init",Context.class,boolean.class,Class.forName(B+"BleParams")).invoke(init,app,false,null);
        Object bus=instance(L);
        listen(bus,id,false);
        listen(bus,id,true);
        Class<?> bean=Class.forName(B+"BleScanDeviceBean");
        Object target=bean.getConstructor(String.class,BluetoothDevice.class,byte[].class,int.class,boolean.class,int.class)
            .newInstance(bindings.treadmillName(),d,bytes,0,false,1);
        manager=instance(B+"BleBikeClientManger");
        manager.getClass().getMethod("initGetClientBle",Context.class,bean,int.class).invoke(manager,activity,target,2);
        main.postDelayed(()->{if(id==generation&&!received)close("连接超时");},20000);
    }
    private void listen(Object bus,int id,boolean data)throws Exception{
        String name=data?"OnBikeAutCallDataListener":"OnBikeConnectStatusListener";
        Class<?> type=Class.forName(L+"$"+name);
        Object listener=Proxy.newProxyInstance(activity.getClassLoader(),new Class[]{type},(p,m,a)->{
            String event=m.getName();
            if(m.getDeclaringClass()==Object.class){
                if(event.equals("hashCode"))return System.identityHashCode(p);
                if(event.equals("equals"))return p==a[0];
                return name;
            }
            if(!data)main.post(()->{if(id==generation)events.event(event);});
            if(data&&a!=null&&a.length>0&&a[0] instanceof SparseIntArray){
                SparseIntArray frame=((SparseIntArray)a[0]).clone();
                long time=SystemClock.elapsedRealtime();
                main.post(()->{
                    if(id!=generation||!active)return;
                    if(!received)firstFrame=time;
                    frameCount++;received=true;
                    events.data(time,frame);
                });
            }else if(event.equals("onUpdateConnectStatus")){
                main.post(()->{if(id==generation&&active)close("蓝牙连接已断开");});
            }else if(event.equals("onConnectErrResult")||event.equals("onBikeAutErr")){
                main.post(()->{if(id==generation)close(received?"蓝牙连接中断":"连接失败，请重试");});
            }
            return null;
        });
        if(data)bus.getClass().getMethod("setOnBikeAutCallDataListener",Object.class,type).invoke(bus,"xqrun",listener);
        else bus.getClass().getMethod("setOnBikeClientStatusListener",type).invoke(bus,listener);
    }
    void send(int action)throws Exception{
        if(!active||!received||manager==null)throw new IllegalStateException("offline");
        Object api=instance(B+"behavior.BleMillSendCommand");
        if(action>0){
            api.getClass().getMethod("sendAddSpeedAttribute",float.class).invoke(api,action/10f);
        }else{
            String verb;
            switch(action){
                case Workout.START:case Workout.RESUME:verb="Start";break;
                case Workout.STOP:verb="Stop";break;
                case Workout.HOLD:verb="Pause";break;
                default:throw new IllegalArgumentException();
            }
            api.getClass().getMethod("send"+verb+"SpeedAttribute").invoke(api);
        }
    }
    void scanNearby(){
        if(active||bindingScanning)return;
        try{
            BluetoothAdapter adapter=activity.getSystemService(BluetoothManager.class).getAdapter();
            if(adapter==null||!adapter.isEnabled()){a.toast("请先开启蓝牙");return;}
            BluetoothLeScanner scanner=adapter.getBluetoothLeScanner();
            if(scanner==null){a.toast("无法开始蓝牙扫描");return;}
            found.clear();bindingScanning=true;discoveryScanner=scanner;
            ScanCallback cb=new ScanCallback(){
                public void onScanFailed(int code){
                    main.post(()->{if(discoveryCallback==this)finishBindingScan();});
                }
                public void onScanResult(int type,ScanResult result){
                    try{
                        BluetoothDevice d=result.getDevice();ScanRecord rec=result.getScanRecord();
                        String name=rec==null?null:rec.getDeviceName();
                        if(name==null||name.trim().isEmpty())name=d.getName();
                        if(name==null||name.trim().isEmpty())return;
                        final String address=d.getAddress(),label=name.trim();final int rssi=result.getRssi();
                        main.post(()->{
                            if(discoveryCallback!=this)return;
                            for(Found f:found)if(f.address.equalsIgnoreCase(address)){f.rssi=rssi;return;}
                            found.add(new Found(label,address,rssi));
                            if(a.profile!=null)a.profile.refreshBindings();
                        });
                    }catch(Throwable ignored){}
                }
            };
            discoveryCallback=cb;
            discoveryScanner.startScan(null,new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),cb);
            discoveryHandler.postDelayed(()->{if(discoveryCallback==cb)finishBindingScan();},12000);
            if(a.profile!=null)a.profile.refreshBindings();
        }catch(Throwable ex){bindingScanning=false;discoveryScanner=null;a.toast("无法开始蓝牙扫描");}
    }
    List<Found> found(){
        List<Found> list=new ArrayList<>(found);
        list.sort((x,y)->Integer.compare(y.rssi,x.rssi));
        return list;
    }
    void stopBindingScan(){
        ScanCallback cb=discoveryCallback;BluetoothLeScanner s=discoveryScanner;
        discoveryCallback=null;discoveryScanner=null;bindingScanning=false;
        discoveryHandler.removeCallbacksAndMessages(null);
        if(cb!=null&&s!=null)try{s.stopScan(cb);}catch(RuntimeException ignored){}
    }
    private void finishBindingScan(){
        stopBindingScan();
        if(a.profile!=null&&!a.isDestroyed())a.profile.refreshBindings();
    }
    void close(String status){
        generation++;active=received=false;stopScan();stopBindingScan();
        main.removeCallbacksAndMessages(null);
        if(manager!=null)try{manager.getClass().getMethod("disconnectDeices").invoke(manager);}
        catch(Exception ex){android.util.Log.w("XQRun","disconnect",ex);}
        manager=null;events.changed(status);
    }
}
