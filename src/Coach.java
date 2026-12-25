package local.xq.run;

import android.content.Context;
import android.speech.tts.*;

final class Coach {
    private TextToSpeech tts;
    volatile boolean ready;
    boolean enabled;
    private volatile boolean closed;
    Coach(Context c,boolean enabled){
        this.enabled=enabled;
        try{
            tts=new TextToSpeech(c.getApplicationContext(),status->{
                if(closed||status!=TextToSpeech.SUCCESS||tts==null)return;
                try{
                    for(Voice v:tts.getVoices()){
                        if(v.isNetworkConnectionRequired()||!v.getLocale().getLanguage().equals("zh")||
                            v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))continue;
                        if(tts.setVoice(v)==TextToSpeech.SUCCESS){ready=true;return;}
                    }
                }catch(RuntimeException ignored){ready=false;}
            });
        }catch(RuntimeException ignored){ready=false;}
    }
    void say(String s){
        if(enabled&&ready&&!closed&&tts.speak(s,TextToSpeech.QUEUE_FLUSH,null,"xq-course")==TextToSpeech.ERROR)ready=false;
    }
    void silence(){if(tts!=null)tts.stop();}
    void close(){closed=true;silence();if(tts!=null)tts.shutdown();}
}
