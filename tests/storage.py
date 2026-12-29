"""Host SQLite contract tests, using statements from the Android implementation."""
import pathlib, re, sqlite3
db = sqlite3.connect(':memory:')
source = pathlib.Path('src/Journal.java').read_text('utf8')
queries = re.findall(r'"((?:CREATE TABLE|UPDATE|INSERT|SELECT)[^"]+)"',source)
def sql(prefix):
    return next(q for q in queries if q.startswith(prefix))
for q in queries:
    if q.startswith('CREATE TABLE'): db.execute(q)
db.execute(sql('INSERT INTO baseline'),(1000000,600000))
def total():
    return db.execute(sql('SELECT mm')).fetchone()
assert total() == (1000,600000)
row=('a',1,'自由跑',70,60000,60000,100,0,60,120,130,'',0,0)
for i in range(2):
    db.execute(sql('INSERT OR REPLACE INTO runs'),row)
    db.execute(sql('INSERT OR REPLACE INTO points'),('a',60000,60000,100,3,60,120,-1))
db.execute(sql('UPDATE runs SET status'))
assert db.execute('SELECT status FROM runs').fetchall()==[(2,)]
assert total()==(1100,660000)
db.execute(sql('UPDATE runs SET test'),('a',))
assert total()==(1000,600000)
db.commit()
archive=pathlib.Path('src/Archive.java').read_text('utf8')
def merge(key):
    if db.execute('SELECT count(*) FROM runs WHERE id=?',(key,)).fetchone()[0]: return
    db.execute(re.search(r'"(INSERT INTO runs VALUES[^"]+)"',archive)[1],(key,*row[1:-1],1,0))
with db:
    merge('b')
    merge('b')
assert total()==(1100,660000)
try:
    with db:
        merge('c')
        db.execute('INSERT INTO points VALUES(1)')
except sqlite3.OperationalError:
    pass
assert total()==(1100,660000)
print('PASS SQLite: baseline, checkpoint, interrupted recovery, test exclusion, merge, rollback')

db.execute("UPDATE runs SET status=3 WHERE id='b'")
assert total()==(1000,600000)
records=pathlib.Path('src/Records.java').read_text('utf8')
batch=re.search(r'"(UPDATE runs SET test=\?,status=[^"]+)"',records)[1]
db.execute(batch,(0,'b'))
assert total()==(1100,660000)
assert db.execute("SELECT status FROM runs WHERE id='b'").fetchone()==(1,)
assert 'putBoolean("auto",false)' in pathlib.Path('src/Extras.java').read_text('utf8')
print('PASS pending run exclusion, batch promotion and restore default guard')

extras=pathlib.Path('src/Extras.java').read_text('utf8')
goals=pathlib.Path('src/Goals.java').read_text('utf8')
training=pathlib.Path('src/Training.java').read_text('utf8')
assert 'todayTime' in extras and 'on[0-4]' in extras
assert 'goal[0-4]' in goals
assert 'training-state' in training and 'clearCheckpoint' in training
assert 'hrLow' in goals and 'hrMaxSpeed' in goals and 'hrStep' in goals
assert 'device-bindings' not in extras
assert 'device-bindings' in pathlib.Path('src/DeviceBindingStore.java').read_text('utf8')
assert 'a.bindings.heartAddress' in pathlib.Path('src/HeartSensor.java').read_text('utf8')
assert 'DeviceBindingStore' in pathlib.Path('src/Main.java').read_text('utf8')
main_src=pathlib.Path('src/Main.java').read_text('utf8')
assert 'pendingPermissionAction=action;requestPermissions(list,1);return false;}' in main_src
assert '        action.run();\n        return true;' in main_src
assert 'ensureBluetooth(()->ble.scan());' in main_src
assert 'ensureBluetooth(this::connection)' not in main_src
profile_src=pathlib.Path('src/Profile.java').read_text('utf8')
assert 'a.ensureBluetooth(()->a.ble.scanNearby())' in profile_src
assert 'a.ensureBluetooth(()->a.heartSensor.scan())' in profile_src
assert 'a.ensureBluetooth(()->a.heartSensor.connectBound())' in profile_src
assert profile_src.count('stepLabels()')==3 and 'Workout.STEPS' in profile_src
tm_src=pathlib.Path('src/Treadmill.java').read_text('utf8')
assert 'onUpdateConnectStatus' in tm_src and '蓝牙连接已断开' in tm_src
assert 'profile.refreshBindings()' in main_src and 'onUpdateConnectStatus' not in pathlib.Path('src/Profile.java').read_text('utf8')
manual_block=training[training.index('    void manual(int value){'):training.index('    void interrupt(String why){')]
assert 'cancelHeartAuto' not in manual_block and 'heartAuto.rearm(now())' in manual_block
assert 'heartAuto.rearm(t)' in training
card=pathlib.Path('src/HeartCard.java').read_text('utf8')
assert 'hrCard=new HeartCard(this)' in training and training.count('c.body.addView(hrCard')==2 and 'new HeartCard(this,true)' in training
assert 'owner.syncHeartSwitch(auto,now,blocked)' in card
assert 'scale.invalidate()' in card and 'if(bpm<0)return;' in card
wide_src=pathlib.Path('src/WidePanel.java').read_text('utf8')
assert 'setColumns(' in wide_src and 'goalBottom' in wide_src
assert 'goalHeart=new HeartCard(training)' in wide_src and 'goalHeart.render(now,state.locked||sim)' in wide_src
assert 'training.todayValueText()' in wide_src and '人体检测' in wide_src and '设备功率' in wide_src
assert 'goalBottom=u.row(panel,50)' in wide_src and 'viewport.addView(goalContent' in wide_src
assert 'addView(auto,-1,u.dp(48))' in card and 'row.addView(auto' not in card
workout_src=pathlib.Path('src/Workout.java').read_text('utf8')
assert 'STOPPING=2' in workout_src and 'case STOPPING:return "停止中"' in workout_src
home_src=pathlib.Path('src/Home.java').read_text('utf8')
assert 'w.phase==Workout.STOPPING' in home_src and 'w.phase==Workout.STOPPING' in training
assert 'restore(JsonReader in,boolean replace)' in pathlib.Path('src/Archive.java').read_text('utf8')
assert 'DELETE FROM runs' in pathlib.Path('src/Archive.java').read_text('utf8') and 'DELETE FROM points' in pathlib.Path('src/Archive.java').read_text('utf8')
extras_src=pathlib.Path('src/Extras.java').read_text('utf8')
assert 'merge(Main a,SQLiteDatabase db,boolean replace)' in extras_src and 'DELETE FROM plans' in extras_src and 'if(replace)goals.clear()' in extras_src
nas_src=pathlib.Path('src/NasSnapshot.java').read_text('utf8')
assert 'treadmillAddress' in nas_src and 'heartAddress' in nas_src and 'restoreText(backup.toString(),true)' in nas_src
assert 'readOnly' in card and 'new HeartCard(a.courses.training,true)' in home_src
window=pathlib.Path('src/WindowLayout.java').read_text('utf8')
assert 'getInsetsIgnoringVisibility' not in main_src+window
assert 'setDecorFitsSystemWindows(false)' in window and 'displayCutout()' in window
assert 'a.send(' not in window and 'a.write(' not in window
assert 'layout.apply()' in main_src and 'Workout.km(step)' in wide_src
assert 'StageStrip' in training and 'StageStrip' in wide_src
manifest_src=pathlib.Path('AndroidManifest.xml').read_text('utf8')
assert 'android.permission.INTERNET' in manifest_src
assert "b'android.permission.INTERNET' not in perms" in pathlib.Path('build.py').read_text('utf8')
print('PASS settings whitelist, transient training state and local-only device bindings stay separate')
assert 'goalHeart.auto.setOnClickListener' in wide_src
assert 'if(visible&&!state.locked&&current==training.lesson)' in wide_src

assert '外观设置' in profile_src and 'new Appearance(this)' in profile_src
assert 'ThemePrefs.export' in extras and 'ThemePrefs.restore' in extras
assert 'obj.put("appearance"' in extras and 'ThemePrefs.isKey(key)' in extras
appearance=pathlib.Path('src/Appearance.java').read_text('utf8')
assert 'recreate(' not in appearance and 'a.send(' not in appearance
assert 'glassOpacity' in appearance and '恢复默认外观' in appearance

# Synthetic wire fixtures for both containers. No BLE, disk database or WebDAV.
import json
assert 'obj.put("defaultGrid"' in extras and 'if(defaultGrid)' in extras
assert 'if(!ThemePrefs.isKey(key)' in extras
assert 'XQRun-NAS-1' in nas_src and 'root.put("backup",backup)' in nas_src
assert 'tag.equals("XQRun-1")' in pathlib.Path('src/Archive.java').read_text('utf8')
style=dict(glass=True,glassOpacity=63,glow=False,motion=True,reduceMotion=False,systemFont=True,immersive=True,hideNavigation=False,hideStatus=True,useCutout=True,compactCards=False)
for current in (False,True):
    for default in (False,True):
        settings={'slot'+str(i):i for i in range(21)}
        settings.update(step=2,hrStep=5,allCards=True)
        meta=dict(settings=settings,voice=True,runGoals={'time':30},plans=[],stars=[],baseline=[0,0])
        if current:meta.update(appearance=style,defaultGrid=default)
        backup=['XQRun-2',json.dumps(meta)]
        snap=dict(format='XQRun-NAS-1',snapshotId='sample-01',backup=backup,treadmillName='',treadmillAddress='',heartName='',heartAddress='')
        for payload in [backup,snap]:
            decoded=json.loads(json.dumps(payload))
            inner=decoded if isinstance(decoded,list) else decoded['backup']
            assert inner[0]=='XQRun-2'
            restored=json.loads(inner[1])
            assert restored['settings']==settings and not set(style).intersection(restored['settings'])
            assert restored.get('appearance')==(style if current else None)
            assert restored.get('defaultGrid',False)==(current and default)
            assert not {'treadmillAddress','heartAddress'}.intersection(restored)
job=pathlib.Path("src/NasJob.java").read_text("utf8")
assert "BackupPolicy.changed" in job and "BackupPolicy.safe" in job and "uploadAutomatic" in job
assert "Treadmill" not in job and "new Journal(" not in nas_src
assert "setPersisted(true)" in job and "RECEIVE_BOOT_COMPLETED" in manifest_src
dav=pathlib.Path("src/WebDavClient.java").read_text("utf8")
assert "If-Match: " in dav and "If-None-Match: *" in dav
print('PASS synthetic local V2 / NAS-1 metadata containers, legacy and themed grids')
