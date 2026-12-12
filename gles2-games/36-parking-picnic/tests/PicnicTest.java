package com.ksu.phonegames.parking_picnic;
import java.util.*;

public class PicnicTest{
    static final String[] PLANS={
        // PLANS
        "A4",
        "C1A4",
        "B0C3A4",
        "B1C0D1A4",
        "D4E0C0H3A4",
        "D3G1E3F3I0A4",
        "E2C0F0I3J2D3A4",
        "A1H3G2I1D0G4H1A4",
        "C2E2I2H0J2K3G4D2A4",
        "H2G0I3F3C2A3C3F2I2A4",
        "H3I0F4A1D3G1C2B0C4D1A4",
        "I3H3F4D4E2G1E0C0D2I0B0A4",
        "C2D0F4H2G2A2I0B0J2H0F2E1D3A4",
        "G3C1F3B2H3D1I3C0A2E3A0C1I0D0C0A4",
        "I3H0D3K2A1B4G0K0D0H1I4F0E0F1I3H0C2A4",
        "G1A0E2C0B2H1I0F0D2B0C3E4A1G4H0A0E0C1D4A4"
    };
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        Picnic.Solver solver=new Picnic.Solver();
        for(int i=0;i<PLANS.length;i++){
            Picnic p=new Picnic(i);
            Picnic.Lot lot=p.lot();
            String plan=PLANS[i];
            for(int k=0;k<plan.length();k+=2)check(p.move(plan.charAt(k)-'A',plan.charAt(k+1)-48));
            check(Picnic.solved(p.board) && p.moves()==lot.par);
            while(p.undo()){}
            check(p.board==lot.initial);
            int minimum=999,blocks=Long.bitCount(lot.bushes);
            for(int size:lot.size)blocks+=size;
            ArrayList<Long> queue=new ArrayList<>();
            Map<Long,Integer> seen=new HashMap<>();
            seen.put(p.board,0);
            queue.add(p.board);
            for(int j=0;j<queue.size();j++){
                long z=queue.get(j);
                int d=seen.get(z);
                check(Long.bitCount(lot.occupied(z))==blocks);
                if(Picnic.solved(z)){
                    minimum=Math.min(minimum,d);
                    continue;
                }
                for(int v=0;v<lot.count;v++){
                    int start=Picnic.position(z,v);
                    for(int pos=0;pos<=6-lot.size[v];pos++){
                        boolean safe=true;
                        for(int u=Math.min(start,pos);u<Math.max(start,pos)+lot.size[v];u++){
                            int cell=lot.base[v]+u*lot.step[v];
                            int other=lot.at(z,cell);
                            if((other!=-1 && other!=v) || (lot.bushes&(1L<<cell))!=0)safe=false;
                        }
                        check((lot.clamp(z,v,pos)==pos)==safe);
                        if(!safe)continue;
                        long next=Picnic.shifted(z,v,pos);
                        check(lot.clamp(next,v,start)==start);
                        if(seen.putIfAbsent(next,d+1)==null)queue.add(next);
                    }
                }
            }
            check(minimum==lot.par && seen.size()<32768);
            for(int j=0;j<minimum;j++){
                int hint=solver.hint(lot,p.board);
                check(p.move(hint>>3,hint&7));
            }
            check(Picnic.solved(p.board));
            System.out.printf("Picnic %d  optimal moves %d  reachable %d%n",i+1,minimum,seen.size());
        }
    }
}
