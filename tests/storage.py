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
assert '0.3 km/h' in profile_src and '0.8 km/h' in profile_src
tm_src=pathlib.Path('src/Treadmill.java').read_text('utf8')
assert 'onUpdateConnectStatus' in tm_src and '蓝牙连接已断开' in tm_src
assert 'profile.refreshBindings()' in main_src and 'onUpdateConnectStatus' not in pathlib.Path('src/Profile.java').read_text('utf8')
manual_block=training[training.index('    void manual(int value){'):training.index('    void interrupt(String why){')]
assert 'cancelHeartAuto' not in manual_block and 'heartAuto.rearm(now())' in manual_block
assert 'heartAuto.rearm(t)' in training
assert 'LinearLayout first=u.row(info,44)' in training
assert 'info.addView(first' not in training
assert 'info.addView(hrNote' in training
assert 'hrCard=u.row(c.body,78)' in training
assert 'c.body.addView(hrCard' not in training
assert 'u.space(c.body,12);\n            hrCard=u.row(c.body,78)' in training
wide_src=pathlib.Path('src/WidePanel.java').read_text('utf8')
assert 'goalScroll.setVerticalScrollBarEnabled(false)' in wide_src
assert 'goalScroll.setVisibility(timed?View.VISIBLE:View.GONE)' in wide_src
assert 'goalHeartValue=text(38,0xffff6b81)' in wide_src
assert 'goalHeartValue.setText("♥ "+hb+" bpm")' in wide_src
assert 'goalStats[0].setText(clock(w.activeMs/1000))' in wide_src and 'goalLabels[0].setText("已用时间")' in wide_src
assert 'goalStats[1].setText(w.metric(1,a.weight,live)+" km")' in wide_src and 'goalLabels[1].setText("已跑距离")' in wide_src
assert 'goalStats[2].setText(pace(v/10.))' in wide_src and 'goalLabels[2].setText("实时配速")' in wide_src
assert 'goalStats[3].setText(Records.power(live&&!sim?w.watts:-1))' in wide_src and 'goalLabels[3].setText("设备功率")' in wide_src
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
assert 'setVerticalScrollBarEnabled(false)' in wide_src
manifest_src=pathlib.Path('AndroidManifest.xml').read_text('utf8')
assert 'android.permission.INTERNET' in manifest_src
assert "b'android.permission.INTERNET' not in perms" in pathlib.Path('build.py').read_text('utf8')
print('PASS settings whitelist, transient training state and local-only device bindings stay separate')
