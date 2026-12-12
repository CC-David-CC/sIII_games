package com.ksu.phonegames.game42;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

import static com.ksu.phonegames.game42.Observation.*;
import static java.lang.Math.*;

/** Single-threaded policy bank. All scratch, counters and history have a fixed bound. */
public final class PolicyBank {
    static final int COUNT=88, H=20, OUT=15, PARAM=(WIDTH+1)*H+(H+1)*OUT;
    static final int HEADER=32, BYTES=HEADER+4*COUNT*PARAM+32, SCHEMA=0x43010001;
    private static final int HISTORY=32;
    private final Observation[] inputs=new Observation[COUNT];
    private final float[][] scores=new float[COUNT][OUT];
    private final int[] tick=new int[COUNT];
    private final long[] count=new long[COUNT];
    private final float[] hidden=new float[H];
    private final float[][] history=new float[64][HISTORY*(WIDTH+2)];
    private final float[][] weights;
    private final int version;

    public PolicyBank(){this(null,0);}
    private PolicyBank(float[][] weights,int version){
        this.weights=weights;
        this.version=version;
        Arrays.fill(tick,-1);
        for(int i=0;i<COUNT;i++)inputs[i]=new Observation();
    }

    static byte[] digest(byte[] bytes,int size){
        try {
            MessageDigest md=MessageDigest.getInstance("SHA-256");
            md.update(bytes,0,size);
            return md.digest();
        } catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public static PolicyBank read(byte[] bytes){
        if(bytes==null||bytes.length!=BYTES)throw new IllegalArgumentException("bundle length");
        ByteBuffer buf=ByteBuffer.wrap(bytes);
        int[] spec={0x53533433,SCHEMA,COUNT,WIDTH,H,OUT,PARAM};
        for(int v:spec)if(v!=buf.getInt())throw new IllegalArgumentException("schema or action order");
        int version=buf.getInt();
        if(version<=0||!MessageDigest.isEqual(digest(bytes,BYTES-32),Arrays.copyOfRange(bytes,BYTES-32,BYTES)))
            throw new IllegalArgumentException("generation or digest");
        float[][] w=new float[COUNT][PARAM];
        for(float[] a:w)for(int i=0;i<PARAM;i++){
            a[i]=buf.getFloat();
            if(!(abs(a[i])<=128))throw new IllegalArgumentException("invalid parameter");
        }
        return new PolicyBank(w,version);
    }

    // Share immutable parameters only. Alternate-role runs get isolated observer state.
    PolicyBank fork(){return new PolicyBank(weights,version);}
    public int generation(){return version;}
    public int modelBytes(){return weights==null?0:4*COUNT*PARAM;}
    public long passes(int i){return count[i];}
    public int lastTick(int i){return tick[i];}
    public Observation observe(int i){return inputs[i];}
    public float[] scores(int i){return scores[i];}

    public Observation input(int i,int role,int t){
        if((role==VEHICLE)!=(i>=64))throw new IllegalArgumentException("role");
        inputs[i].reset(role);
        tick[i]=t;
        return inputs[i];
    }
    private void evaluate(int i){
        count[i]++;
        Observation o=inputs[i];
        o.finish();
        float[] y=scores[i];
        if(weights==null){
            Arrays.fill(y,0);
            teach(o,y);
            return;
        }
        float[] w=weights[i];
        int k=0;
        for(int j=0;j<H;j++){
            float sum=w[k++];
            for(int a=0;a<WIDTH;a++)sum+=o.x[a]*w[k++];
            hidden[j]=max(0,sum);
        }
        for(int j=0;j<(i<64?OUT:3);j++){
            float sum=w[k++];
            for(int a=0;a<H;a++)sum+=hidden[a]*w[k++];
            y[j]=sum;
        }
    }
    public int decide(int i){
        evaluate(i);
        int best=0;
        for(int j=1;j<OUT;j++)if(scores[i][j]>scores[i][best])best=j;
        int offset=(int)((count[i]-1)%HISTORY)*(WIDTH+2);
        history[i][offset]=tick[i];
        history[i][offset+1]=best;
        System.arraycopy(inputs[i].x,0,history[i],offset+2,WIDTH);
        return best;
    }
    public void motion(int i,Controls c){
        evaluate(i);
        float[] y=scores[i];
        c.set(y[0],y[1],y[2],0,false,false);
    }
    public String lesson(int i){
        StringBuilder b=new StringBuilder("SS43\t"+SCHEMA+"\t"+version+"\t"+i+"\n");
        for(long row=max(0,count[i]-HISTORY);row<count[i];row++){
            int off=(int)(row%HISTORY)*(WIDTH+2);
            for(int j=0;j<WIDTH+2;j++)b.append(j==0?"":"\t").append(history[i][off+j]);
            b.append('\n');
        }
        return b.toString();
    }
    /** Host imitation teacher. Only the same masked, bounded observations are visible. */
    static void teach(Observation o,float[] y){
        int a=PROCEED;
        switch(o.role){
            case VEHICLE:
                float e=o.x[WIDTH-2]*4;
                y[0]=max(-1,min(1,o.x[WIDTH-3]*1.87f));
                y[1]=o.x[WIDTH-1]>0?0:max(0,min(1,.12f+e*.48f));
                y[2]=o.x[WIDTH-1]>0?.94f:max(0,min(1,-e*.44f));
                return;
            case WALKER:
                if(o.value(HAZARD)>.5)a=o.value(STRESS)>.65?RUN:o.value(STRESS)>.25?REPORT:PROCEED;
                else if(o.known(GAP)&&o.value(GAP)<2)a=WAIT;
                else if(o.value(TASK)>.5&&o.value(DISTANCE)<2)a=ENTER;
                break;
            case DRIVER: if(o.known(GAP)&&o.value(GAP)<5)a=YIELD;break;
            case OFFICER: if(o.value(DUTY)>.5)a=o.value(TASK)<.5?ACK:o.value(DISTANCE)<10?HELP:FOLLOW;break;
            case DISPATCHER: a=o.value(CORRECTION)>.5?CORRECT:o.value(DUTY)>.5?ASSIGN:WAIT;break;
            case PASSENGER: a=o.value(REQUEST)>.5?STOP:WAIT;break;
        }
        y[a]=1;
    }
}
