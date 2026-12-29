import os, subprocess,tempfile
from pathlib import Path
os.chdir(Path(__file__).parent)
j=Path(os.getenv('XQ_JDK','D:/Android/jdk/jdk-17.0.21.1+2'))/'bin'
with tempfile.TemporaryDirectory() as out:
    subprocess.run([j/'javac.exe','-encoding','UTF-8','-d',out,'src/ScreenStats.java','src/ScreenServer.java','tests/ScreenTest.java','src/EdgeSpace.java','src/PanelState.java','tests/PanelTest.java','src/GoalRun.java','tests/GoalRunTest.java','src/Goals.java','src/ThemePrefs.java','tests/SettingsTest.java','src/History.java','tests/HistoryTest.java','src/Workout.java','src/Course.java','src/Lesson.java','src/DailyTotals.java','src/DurationText.java','src/TrainingSnapshot.java','src/HeartZones.java','src/HeartRate.java','src/HeartAuto.java','src/BackupPolicy.java','src/SyncManifest.java','src/WebDavClient.java','tests/SyncManifestTest.java','tests/HeartAutoTest.java','tests/DurationTextTest.java','tests/TrainingSnapshotTest.java','tests/DailyTotalsTest.java','tests/CourseTest.java','tests/WorkoutTest.java'],check=True)
    subprocess.run([j/'java.exe','-ea','-cp',out,'local.xq.run.ScreenTest'],check=True)
    subprocess.run([j/'java.exe','-ea','-cp',out,'local.xq.run.WorkoutTest'],check=True)

    subprocess.run([j/'java.exe','-ea','-cp',out,'local.xq.run.CourseTest'],check=True)

    subprocess.run([j/'java.exe','-ea','-cp',out,'local.xq.run.HistoryTest'],check=True)

    subprocess.run([j/'java.exe','-ea','-cp',out,'local.xq.run.SettingsTest'],check=True)
    subprocess.run([j/'java.exe','-ea','-cp',out,'local.xq.run.GoalRunTest'],check=True)
    subprocess.run([j/'java.exe','-ea','-cp',out,'local.xq.run.PanelTest'],check=True)
    subprocess.run([j/'java.exe','-ea','-cp',out,'local.xq.run.DailyTotalsTest'],check=True)
    subprocess.run([j/'java.exe','-ea','-cp',out,'local.xq.run.DurationTextTest'],check=True)
    subprocess.run([j/'java.exe','-ea','-cp',out,'local.xq.run.TrainingSnapshotTest'],check=True)
    subprocess.run([j/'java.exe','-ea','-cp',out,'local.xq.run.HeartAutoTest'],check=True)
    subprocess.run([j/'java.exe','-ea','-cp',out,'local.xq.run.SyncManifestTest'],check=True)
subprocess.run(['python','tests/storage.py'],check=True)
