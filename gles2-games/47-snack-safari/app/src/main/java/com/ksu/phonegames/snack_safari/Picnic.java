package com.ksu.phonegames.snack_safari;

/** A plate holds at most six real pieces. The tray, plates and order bubbles
 * all derive from this inventory. Nothing advances on a timer. */
final class Picnic {
    static final int SERVE=0, PICK=1, SHARE=2;
    static final int NO=0, GIVE=1, BACK=2, TRY=3, FEAST=4;
    static final int LEVELS=20;
    static final String[] NAMES={"Tuli","Pip","Koko","Milo","Zuzu","Dot"};
    static final String[] FOOD={"mango","apple","melon","banana","berry","pear"};
    // mode, first guest, fruit, one order per guest
    static final int[][] LUNCH={
        {SERVE,0,0,2},{SERVE,1,1,3},{SERVE,3,2,1,2},{SERVE,4,5,2,3},
        {PICK,2,4,1},{PICK,0,3,2},{PICK,5,2,3},{PICK,1,0,4},
        {SERVE,2,5,3,1},{SERVE,5,3,2,1,3},{SERVE,1,4,4,2,1},{PICK,4,1,5},
        {SHARE,3,2,1,1},{SHARE,0,3,2,2},{SHARE,5,0,3,3},{SHARE,4,5,1,1,1},
        {SHARE,2,1,2,2,2},{PICK,3,4,6},{SHARE,1,4,4,4},{SHARE,0,0,3,3,3}
    };
    final int[] plate=new int[3],wish=new int[3],guest=new int[3],baskets=new int[3];
    final int[] orders=new int[18];
    int mode,level,seed,fruit,guests,total,remaining,completed,tries,bonus;
    boolean hints;
    Picnic(){start(0,0);}
    void start(int index,int shuffle){
        if(index<0 || index>=LEVELS)return;
        level=index;
        seed=shuffle & 0x7fffffff;
        int[] meal=LUNCH[index];
        mode=meal[0];
        fruit=(meal[2]+(seed>>>5)%6)%6;
        guests=meal.length-3;
        total=tries=0;
        hints=false;
        for(int i=0;i<3;i++){
            plate[i]=wish[i]=0;
            guest[i]=(meal[1]+(seed%6)+i*(index%2==0?1:5))%6;
            if(i>=guests)continue;
            int n=meal[i+3];
            if(seed!=0){
                int limit=mode==PICK?6:guests==3?4:5;
                n=1+(n+(seed>>>(mode==SHARE?6:6+i*3)))%limit;
            }
            wish[i]=n;
            total+=n;
        }
        remaining=total;
        if(mode==PICK){
            int slot=(index*2+(seed>>>8))%3;
            int left=Math.max(1,Math.min(4,wish[0]-1));
            int i=1;
            baskets[slot]=wish[0];
            for(int n=left;n<left+3;n++)if(n!=wish[0])baskets[(slot+i++)%3]=n;
        }
    }
    void another(){
        int next=(seed*1664525+1013904223)&0x7fffffff;
        if(next==0)next=1;
        start((level+1+next%19)%LEVELS,next);
    }
    boolean won(){
        if(remaining!=0)return false;
        for(int i=0;i<guests;i++)if(plate[i]!=wish[i])return false;
        return true;
    }
    boolean needsFood(int seat){
        return seat>=0 && seat<guests && plate[seat]<wish[seat];
    }
    int used(){return total-remaining;}
    int give(int seat){
        if(mode==PICK || seat<0 || seat>=guests || won())return NO;
        if(remaining==0 || plate[seat]>=6 || mode==SERVE && !needsFood(seat)){
            tries++;hints=true;return TRY;
        }
        orders[used()]=seat;
        remaining--;plate[seat]++;
        if(won()){
            if(seed==0)completed|=1<<level;else bonus=Math.min(bonus+1,99999);
            return FEAST;
        }
        if(remaining==0){tries++;hints=true;return TRY;}
        return GIVE;
    }
    int pick(int basket){
        if(mode!=PICK || basket<0 || basket>=3 || won())return NO;
        if(baskets[basket]!=wish[0]){tries++;hints=true;return TRY;}
        while(remaining>0){orders[used()]=0;remaining--;plate[0]++;}
        if(seed==0)completed|=1<<level;else bonus=Math.min(bonus+1,99999);
        return FEAST;
    }
    int take(int seat){
        if(mode==PICK || seat<0 || seat>=guests || won() || plate[seat]==0)return NO;
        int i=used()-1;
        while(orders[i]!=seat)i--;
        System.arraycopy(orders,i+1,orders,i,used()-1-i);
        plate[seat]--;remaining++;
        return BACK;
    }
    int undo(){return used()==0?NO:take(orders[used()-1]);}
    String pack(){
        StringBuilder s=new StringBuilder("1,");
        s.append(level).append(',').append(seed).append(',').append(tries)
            .append(',').append(hints?1:0).append(',');
        for(int i=0;i<used();i++)s.append(orders[i]);
        return s.toString();
    }
    static Picnic restore(String data,int completed,int bonus){
        Picnic b=new Picnic();
        b.completed=completed&((1<<LEVELS)-1);
        b.bonus=Math.max(0,Math.min(99999,bonus));
        if(data==null)return b;
        String[] parts=data.split(",",-1);
        try{
            if(parts.length!=6 || !parts[0].equals("1"))return b;
            int i=Integer.parseInt(parts[1]),seed=Integer.parseInt(parts[2]);
            int tries=Integer.parseInt(parts[3]),hints=Integer.parseInt(parts[4]);
            if(i<0 || i>=LEVELS || seed<0 || tries<0 || hints<0 || hints>1)return b;
            Picnic p=new Picnic();p.start(i,seed);
            p.tries=tries;p.hints=hints>0;
            String steps=parts[5];
            if(steps.length()>p.total || p.mode==PICK && steps.length()!=0 && steps.length()!=p.total)return b;
            for(int j=0;j<steps.length();j++){
                int k=steps.charAt(j)-'0';
                if(k<0 || k>=p.guests || p.plate[k]>=6 || p.mode==SERVE && !p.needsFood(k))return b;
                p.orders[j]=k;p.plate[k]++;p.remaining--;
            }
            p.completed=b.completed;p.bonus=b.bonus;
            return p;
        }catch(NumberFormatException invalid){return b;}
    }
}
