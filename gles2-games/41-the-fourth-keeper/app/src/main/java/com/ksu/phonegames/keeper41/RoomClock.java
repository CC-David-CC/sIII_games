package com.ksu.phonegames.keeper41;

/** Elapsed active time in exact 30ths of a second. The owner resets on pause and seek. */
final class RoomClock {
    interface Listener {void afterTick(Session session);}
    long last=-1,rem;
    void reset(){last=-1;rem=0;}
    int pump(long frameNs,Session session){return pump(frameNs,session,null);}
    int pump(long frameNs,Session session,Listener listener){
        if(!session.started||session.world.won||session.world.timeout){reset();return 0;}
        if(last<0){last=frameNs;return 0;}
        if(frameNs<=last)return 0;
        rem+=Math.min(frameNs-last,30_000_000_000L)*30;
        last=frameNs;
        int count=0;
        while(rem>=1_000_000_000L){
            rem-=1_000_000_000L;
            session.advance();count++;
            if(listener!=null)listener.afterTick(session);
            if(session.world.won||session.world.timeout||!session.started){reset();break;}
        }
        return count;
    }
}
