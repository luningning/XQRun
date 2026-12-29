package local.xq.run;

final class BackupPolicy {
    static boolean due(long now,long previous){
        return previous>0&&now-previous>86400000L;
    }
    static boolean changed(String previous,String current){return !current.equals(previous);}
    static boolean safe(String last,String remote){
        return remote==null?last.isEmpty():remote.equals(last);
    }
}
