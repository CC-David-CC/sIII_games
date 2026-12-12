package com.ksu.phonegames.game42;

/** Reference tick counts from evidence/tapes/reference.csv, with allowances
 * of 8%, 27% and 65%. Whole-second goals round up in the driver's favor. */
final class Medals {
    private static final int[][] REFERENCE={
        {0,601,1936,3891,3482,3768,5742},
        {0,558,1893,3763,3359,3737,5627},
        {0,658,2071,4237,3799,3986,6142}
    };
    private static final int[] ALLOWANCE={0,165,127,108};
    static final String[] NAME={"Finished","Bronze","Silver","Gold"};
    static int target(int event,int car,int rank){
        return (REFERENCE[car][event]*ALLOWANCE[rank]+5999)/6000*60;
    }
    static int rank(int event,int car,int ticks){
        for(int i=3;i>0;i--)if(ticks<=target(event,car,i))return i;
        return 0;
    }
}
