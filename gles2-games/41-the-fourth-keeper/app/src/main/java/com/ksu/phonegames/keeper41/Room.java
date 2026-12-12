package com.ksu.phonegames.keeper41;

import java.util.Arrays;
import java.util.zip.CRC32;
import java.nio.charset.StandardCharsets;

/** Immutable after loading. Cell IDs are row-major. Gates guard edges, never cells. */
final class Room {
    static final int PLATE=1, WINCH=2, RELAY=3, SHUTTER=4, TIDE=5, LIFT=6, BEACON=7;
    static final int RULES=1;
    static final class Node {
        String id,name;
        int kind,cell,other=-1,duration=1,period,phase,decay;
        int[] inputs=new int[0];
    }
    final String title;
    final int floor,w,h,entry,exit,revision;
    final boolean[] walk;
    final Node[] nodes;
    final int[] at;
    private final int[] route,gates;
    int x(int c){return c%w;}
    int y(int c){return c/w;}
    int cell(int x,int y){return y*w+x;}
    int next(int c,int target){return route[c*walk.length+target];}
    int door(int from,int to){return gates[from*walk.length+to];}
    int index(String id){
        for(int i=0;i<nodes.length;i++)if(nodes[i]!=null&&nodes[i].id.equals(id))return i;
        throw new IllegalArgumentException("Unknown apparatus "+id);
    }
    boolean floorCell(int c){return c>=0&&c<walk.length&&walk[c];}
    private static void require(boolean ok,String message){
        if(!ok)throw new IllegalArgumentException(message);
    }
    private static int value(String s,int min,int max){
        int n=Integer.parseInt(s);require(n>=min&&n<=max,"Value out of range "+s);return n;
    }
    private int parseCell(String s){
        String[] p=s.split(",");
        require(p.length==2,"Expected x,y for "+s);
        return cell(value(p[0],0,w-1),value(p[1],0,h-1));
    }
    static Room parse(String data){
        return new Room(data.replace("\r","").trim());
    }
    private Room(String data){
        CRC32 crc=new CRC32();
        crc.update(data.getBytes(StandardCharsets.UTF_8));
        revision=(int)crc.getValue();
        String[] lines=data.split("\n");
        String[] header=lines[0].split(" +",3);
        require(header.length==3&&header[0].equals("tower1"),"Expected tower1 floor title");
        floor=value(header[1],1,999);title=header[2];
        require(lines.length>=4,"Missing map");
        int j=1;
        while(j<lines.length&&!lines[j].equals("--"))j++;
        w=lines[1].length();h=j-1;
        require(w>=2&&w<=9&&h>=1&&h<=8,"Room too large or empty");
        int n=w*h;
        walk=new boolean[n];at=new int[n];Arrays.fill(at,-1);
        route=new int[n*n];Arrays.fill(route,-1);
        gates=new int[n*n];Arrays.fill(gates,-1);
        int clock=-1,lift=-1;
        for(int c=0;c<n;c++){
            String row=lines[1+y(c)];
            require(row.length()==w,"Ragged row "+y(c));
            char s=row.charAt(x(c));
            require("#.@".indexOf(s)>=0,"Unexpected tile "+s);
            walk[c]=s!='#';
            if(s=='@'){require(clock<0,"Duplicate entry");clock=c;}
        }
        require(clock>=0,"Missing clock");entry=clock;
        int count=lines.length-j-1;
        require(count>=1&&count<=32,"Missing -- or invalid apparatus count");
        nodes=new Node[count];
        for(int i=0;i<count;i++){
            String[] p=lines[j+1+i].split(" +");
            require(p.length>=4,"Invalid node on line "+(j+2+i));
            Node a=nodes[i]=new Node();
            a.id=p[1];a.name=p[2].replace('_',' ');
            require(a.id.matches("[A-Za-z][A-Za-z0-9]*")&&index(a.id)==i,"Duplicate or invalid ID "+a.id);
            a.cell=parseCell(p[3]);
            int k=4;
            switch(p[0]){
                case "plate":a.kind=PLATE;break;
                case "winch":
                    require(p.length==6,"Winch requires charge and decay ticks");
                    a.kind=WINCH;a.duration=value(p[k++],1,900);a.decay=value(p[k++],0,900);
                    break;
                case "relay":
                    require(p.length>=6,"Relay requires duration and sources");
                    a.kind=RELAY;a.duration=value(p[k++],1,900);break;
                case "shutter":
                case "tide":
                    a.kind=p[0].equals("shutter")?SHUTTER:TIDE;
                    require(p.length>=(a.kind==TIDE?8:6),"Missing gate parameters");
                    a.other=parseCell(p[k++]);
                    int b=a.other,c=a.cell;
                    require(walk[c]&&walk[b]&&Math.abs(x(c)-x(b))+Math.abs(y(c)-y(b))==1,
                        "Gate requires two adjacent safe tiles "+a.id);
                    require(door(c,b)<0,"Overlapping gates "+a.id);
                    gates[c*n+b]=gates[b*n+c]=i;
                    if(a.kind==TIDE){
                        a.period=value(p[k++],2,900);
                        a.duration=value(p[k++],1,a.period-1);
                        a.phase=value(p[k++],0,a.period-1);
                    }
                    break;
                case "lift":
                case "beacon":
                    a.kind=p[0].equals("lift")?LIFT:BEACON;
                    require(lift<0,"More than one exit");lift=a.cell;break;
                default:throw new IllegalArgumentException("Unknown type "+p[0]);
            }
            if(a.other<0){
                require(at[a.cell]<0&&a.cell!=entry,"Overlapping stations or clock at "+p[3]);
                require(walk[a.cell]!=(a.kind==RELAY),"Impossible apparatus location "+p[3]);
                at[a.cell]=i;
            }
            boolean wired=a.kind==RELAY||a.kind==SHUTTER||a.kind==LIFT||a.kind==BEACON;
            require(wired?p.length>k:p.length==k,"Wrong number of inputs for "+a.id);
            a.inputs=new int[p.length-k];
            for(int m=0;m<a.inputs.length;m++){
                int source=index(p[k+m]);
                require(source<i,"Dependencies must come first for "+a.id);
                for(int l=0;l<m;l++)require(a.inputs[l]!=source,"Duplicate input for "+a.id);
                a.inputs[m]=source;
            }
        }
        require(lift>=0,"Missing exit");exit=lift;
        // Stable north, east, south, west order. Ignore gate state while choosing the route.
        int[] queue=new int[n],dx={0,1,0,-1},dy={-1,0,1,0};
        for(int c=0;c<n;c++)if(walk[c]){
            int read=0,write=0;
            queue[write++]=c;route[c*n+c]=c;
            while(read<write){
                int u=queue[read++];
                for(int dir=0;dir<4;dir++){
                    int x=x(u)+dx[dir],y=y(u)+dy[dir];
                    if(x<0||x>=w||y<0||y>=h)continue;
                    int v=cell(x,y);
                    if(walk[v]&&next(c,v)<0){
                        route[c*n+v]=(u==c?v:next(c,u));queue[write++]=v;
                    }
                }
            }
            require(next(c,clock)>=0,"Unreachable floor at "+x(c)+","+y(c));
        }
        // Necessary geometry check, not a temporal solver. Assume switches stay
        // powered once reached and reject locks even this generous bound cannot open.
        boolean[] reachable=new boolean[n],possible=new boolean[nodes.length];
        reachable[entry]=true;
        boolean changed;
        do{
            changed=false;
            for(int i=0;i<nodes.length;i++)if(!possible[i]){
                Node a=nodes[i];
                boolean ok=a.kind==TIDE||a.inputs.length>0||reachable[a.cell];
                for(int k:a.inputs)ok&=possible[k];
                if(ok){possible[i]=true;changed=true;}
            }
            for(int c=0;c<n;c++)if(reachable[c])for(int dir=0;dir<4;dir++){
                int x=x(c)+dx[dir],y=y(c)+dy[dir];
                if(x<0||x>=w||y<0||y>=h)continue;
                int v=cell(x,y),g=door(c,v);
                if(!reachable[v]&&walk[v]&&(g<0||possible[g])){
                    reachable[v]=true;changed=true;
                }
            }
        }while(changed);
        for(int c=0;c<n;c++)if(walk[c])require(reachable[c],"Self-locked floor at "+x(c)+","+y(c));
    }
}
