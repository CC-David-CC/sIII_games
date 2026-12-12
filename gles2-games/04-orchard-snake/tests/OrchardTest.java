package com.ksu.phonegames.orchard_snake;
public class OrchardTest {
    // Right, down, left and up, one letter per normal tick.
    static final String[] PATH={
        "RRDDLLLLUUUURRRRRDDDDDLLLLLLUUUUUU",
        "RRRUUULLLLLLDDDDDRRRRURRDDLLLLLUUU",
        "RRRUUUULLLLLDDDLDDDRRRRDDRRUUUULLLLU"
    };
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    public static void main(String[] args){
        for(int n=0;n<3;n++){
            Orchard g=new Orchard(n,false,false,0);
            for(char move:PATH[n].toCharArray()){
                if(g.done())break;
                check(g.free(g.apple),"spawn");
                g.turn("RDLU".indexOf(move));
                g.step();
                check(g.size==3+g.count,"growth");
            }
            System.out.println(n+" apples "+g.count+" moves "+g.moves+" reason "+g.reason);
            check(g.won(),"unreachable");
        }
        Orchard g=new Orchard(0,false,false,1);
        check(!g.turn(2) && g.turn(1) && !g.turn(3),"turn lock");
        g.step();
        check(g.dir==1,"pending turn");
        Orchard corner=new Orchard(0,false,false,1);
        check(corner.turn(1)&&corner.turn(2)&&!corner.turn(3),"buffer limit");
        check(corner.nextCell()==49,"first preview");
        corner.step();
        check(corner.body[0]==49&&corner.nextCell()==48,"second preview");
        corner.step();
        check(corner.body[0]==48&&corner.queued<0&&corner.second==0,"buffer consumed");
        for(int i=0;i<5;i++)g.step();
        check(g.done() && !g.won(),"fence");
        g=new Orchard(1,false,false,1);
        g.turn(3);g.step();
        check(g.crash==31,"tree");
        g=new Orchard(0,false,false,0);
        g.body[1]=39;g.body[2]=48;g.body[3]=49;g.size=4;
        g.turn(1);g.step();
        check(g.body[0]==49 && !g.done(),"vacating tail");
        g.body[4]=39;g.size=5;
        g.turn(2);g.step();
        check(g.done(),"body");
        for(int i=0;i<5000;i++){
            g=new Orchard(i%3,true,true,i);
            check(g.free(g.apple),"shuffle spawn");
        }
    }
}
