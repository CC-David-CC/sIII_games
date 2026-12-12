package com.ksu.phonegames.game42;
import android.content.Context;
import android.util.Log;
import java.io.DataInputStream;

/** Optional scripted campaign in the Android VM with the real ordered database.
 * No display loop, gesture input, or performance qualification. */
final class PhoneCampaign extends Trip {
    private final CityStore store;
    PhoneCampaign(Context app)throws Exception{
        String file="trip.db";
        app.deleteDatabase(file);
        store=new CityStore(app,1,file);
        try(DataInputStream in=new DataInputStream(app.getAssets().open("city.nn"))){
            bytes=new byte[PolicyBank.BYTES];
            in.readFully(bytes);
        }
    }
    @Override void run(int ticks){
        for(int i=0;i<ticks;i++){
            c.step();
            StreetChecks.check(c);
            if(c.ledger.pending()>0||c.tick%300==0)store.save(c);
        }
    }
    @Override void collect(){
        store.save(c);
        store.flush();
        if(store.getError()!=null)throw new AssertionError(store.getError());
        if(store.getDurableTick()!=c.tick)throw new AssertionError("stale checkpoint");
        c=City.restore(PolicyBank.read(bytes),store.load());
        Log.i("ShiftTrip","tick "+c.tick+" objectives "+c.completedMask+" total "+c.score);
    }
    @Override void play()throws Exception{
        try{super.play();}finally{store.close();}
    }
}
