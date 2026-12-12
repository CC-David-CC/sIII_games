package com.ksu.phonegames.clockwork_workshop;
class ShopTest {
    static void check(boolean b) {
        if(!b)throw new AssertionError();
    }
    public static void main(String[] args) {
        Shop s=new Shop();
        check(s.press()!=null && s.tier==0);
        for(int i=0;i<5;i++)check(s.craft()==1);
        check(s.press()==null && s.balance==0 && s.tier==1);
        s.tick(.4);
        check(s.balance==0);
        s.tick(.6);
        check(s.balance==1);
        s.tick(11);
        check(s.deliver()==null && s.complete);
        s.tick(90);
        check(s.balance==0 && s.craft()==0);
        s.next();
        s.tick(8);
        check(s.press()==null && s.balance==0 && s.tier==2);
        s.tick(.25);
        check(s.balance==0);
        s.tick(.25);
        check(s.balance==1);
        s=new Shop();
        for(int i=0;i<5;i++){
            check(s.level==i && !s.complete);
            while(s.balance<Shop.GEARS[i])s.craft();
            if(i>0)check(s.deliver()!=null);
            for(int j=0;j<s.springGoal();j++)check(s.wind()==null);
            for(int j=0;j<s.faceGoal();j++)check(s.face()==null);
            while(s.balance<s.needed())s.craft();
            check(s.deliver()==null && s.complete && s.balance==0);
            check(s.deliver()!=null);
            s.next();
        }
        check(s.level==4 && s.complete);
        System.out.println("All five commissions by hand, timing and purchases passed");
    }
}
