package com.ksu.phonegames.hide_and_peep;

import java.util.Random;

/** A habitat has a discovery page, four single calls and three duets. */
final class Meadow {
    static final int PEEK=0,CALL=1,DUET=2;
    static final int IGNORE=0, SING=1, RIGHT=2, WRONG=3, COMPLETE=4;
    static final int STAGES=12;
    static final String[] PLACES={"Clover Farm","Lily Pond","Moon Wood","Picnic Hill"};
    static final String[] NAMES={"cow","dog","sheep","chick","duck","frog","cricket","bird","owl","cat","fox","mouse"};
    final int[] animals=new int[4], tune=new int[6];
    int stage,visit,found,answer,book;
    Meadow(int stage,int visit,int found,int answer,int book){
        this.stage=stage>=0 && stage<STAGES?stage:0;
        this.visit=visit>=0 && visit<100000?visit:0;
        this.book=book&((1<<STAGES)-1);
        this.found=mode()==PEEK && found>=0 && found<=15?found:0;
        this.answer=mode()!=PEEK && answer>=0 && answer<=length()?answer:0;
        compose();
        if(done() && !solved(this.stage)){this.found=0;this.answer=0;}
    }
    private static void shuffle(int[] a, int n, Random rng){
        for(int i=n-1;i>0;i--){
            int j=rng.nextInt(i+1);
            int v=a[i];a[i]=a[j];a[j]=v;
        }
    }
    private void compose(){
        // A new visit changes seating and the music. Restoring uses the old seed.
        Random rng=new Random(339979L+2137L*visit+71L*stage);
        for(int i=0;i<4;i++)animals[i]=4*place()+i;
        if(place()==3){
            for(int i=0;i<3;i++)animals[i]=4*i+rng.nextInt(4);
            int source=rng.nextInt(3);
            animals[3]=4*source+(animals[source]+1+rng.nextInt(3))%4;
        }
        if(stage!=0 || visit>0)shuffle(animals,4,rng);
        for(int i=0;i<4;i++)tune[i]=animals[i];
        shuffle(tune,4,rng);
        tune[4]=tune[2];tune[5]=tune[0];
    }
    int place(){return stage/3;}
    int mode(){return stage%3;}
    int length(){return mode()==DUET?6:4;}
    int count(){return mode()==PEEK?Integer.bitCount(found):answer;}
    boolean done(){return count()==length();}
    boolean solved(int page){return (book&(1<<page))!=0;}
    boolean visible(int position){return mode()!=PEEK || (found&(1<<position))!=0;}
    int need(){return done() || mode()==PEEK?-1:tune[answer];}
    // Rehearsal starts with the still-unanswered note, never a completed one.
    int phraseEnd(){return mode()==DUET?Math.min(length(),(answer/2+1)*2):Math.min(length(),answer+1);}
    int press(int slot){
        if(slot<0 || slot>=4)return IGNORE;
        if(done())return SING;
        if(mode()==PEEK){
            if(visible(slot))return SING;
            found|=1<<slot;
        }else if(animals[slot]!=need())return WRONG;
        else answer++;
        if(!done())return RIGHT;
        book|=1<<stage;
        return COMPLETE;
    }
    void open(int index){
        if(index<0 || index>=STAGES)return;
        stage=index;visit=(visit+1)%100000;answer=found=0;
        compose();
    }
    static int hit(float x,float y){
        if(x<4 || x>356 || y<149 || y>515)return -1;
        return (x>=180?1:0)+(y>=331?2:0);
    }
}
