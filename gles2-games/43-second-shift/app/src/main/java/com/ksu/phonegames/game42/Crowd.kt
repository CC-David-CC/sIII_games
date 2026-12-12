package com.ksu.phonegames.game42

import kotlin.math.*

/** One batch for all visible pedestrians, boarding animations and shop fronts. */
internal class Crowd {
    private val coats=intArrayOf(0xffbe3e,0x21416a,0x224672,0xd8594b,0x4cc2bc,0xc195ca,0x347bb5,0xf58042,0xebe5bb)
    private val skin=intArrayOf(0xa46046,0xe7a078,0x965336,0xffc39b)
    fun draw(b:Batch,d:Shift,m:FloatArray){
        val city=d.city
        val hist=city.history
        val frame=d.frame
        val eye=d.cam
        for(p in city.people){
            val i=p.id
            if(!d.reviewing&&p.door>0){
                val c=city.cars[p.doorCar]
                val side=if(p.doorSeat==1)1 else -1
                val yaw=c.yaw
                val open=side*sin(p.door*Math.PI/18)*1.05
                val x=c.x+side*cos(yaw)*c.width*.5+.89*sin(yaw)
                val z=c.z+side*sin(yaw)*c.width*.5-.89*cos(yaw)
                b.frame(x,c.y,z,yaw-open,0.0,0.0)
                b.box(0.0,.59,-.53,.09,.57,1.06,0xec853b)
                b.box(0.0,1.08,-.53,.055,.39,1.04,0x395062)
            }
            if(d.vehicle(i)>=0)continue
            val x=if(d.reviewing)hist.x(frame,i).toDouble() else p.x
            val y=if(d.reviewing)hist.y(frame,i).toDouble() else p.y
            val z=if(d.reviewing)hist.z(frame,i).toDouble() else p.z
            val depth=m[3]*x+m[7]*y+m[11]*z+m[15]
            if(depth>105||depth<-.6||abs(m[0]*x+m[4]*y+m[8]*z+m[12])>depth+2)continue
            val yaw=if(d.reviewing)hist.yaw(frame,i).toDouble() else p.yaw
            val running=!d.reviewing&&!d.quiet&&p.pace>3.2
            val stride=if(running)1.48 else 1.0
            val motion=if(d.reviewing||d.quiet)0.0 else min(1.0,abs(p.pace))*stride*sin(city.tick*(.17+i%4*.016)*stride+i)
            b.frame(x,y,z,yaw,0.0,0.0)
            val cloth=coats[i%coats.size]
            val h=.72+.022*(i%5)
            val head=h+.77
            b.taper(h,h+.55,.39,.31,0.0,.47,.29,.02,cloth)
            b.box(0.0,head,.035,.325,.36,.32,skin[i%4])
            // Even when many people converge, reserve enough vertices for
            // the remaining figures, opening doors and the destination.
            if(depth>32||b.nv>50000){
                b.box(0.0,h*.5,0.0,.29,h,.22,0x28354d)
                continue
            }
            b.box(-.08,.03,-.12,.59,.013,.52,0x3d5064)
            b.box(0.0,head+.147,.02,.36,.135,.37,if(i%3==0)0x502f2e else 0x20283d)
            b.box(0.0,head-.036,-.107,.34,.27,.14,0x352838)
            if(i%2==0||i<3){
                b.box(0.0,head+.226,.035,.371,.121,.39,cloth)
                b.box(0.0,head+.16,.225,.379,.044,.18,cloth)
            }
            if(i==1||i==2){
                b.box(.118,h+.383,.188,.105,.13,.034,0xffd879)
                b.box(0.0,head+.223,.238,.089,.085,.028,0xffd879)
            }else{
                val scarf=coats[(i+4)%coats.size]
                b.box(0.0,h+.54,.018,.43,.087,.33,scarf)
                b.box(-.108,h+.424,.181,.10,.23,.045,scarf)
            }
            for(s in -1..1 step 2){
                val swing=motion*s
                b.box(.108*s,h*.5,.112*swing,.168,h,.188,0x253955)
                b.box(.108*s,.083+.08*max(0.0,swing),.062+.21*swing,.185,.137,.29,0x142035)
                b.box(.281*s,h+.314,-swing*.11,.125,.47,.19,cloth)
                b.box(.281*s,h+.05,-swing*.17,.12,.13,.145,skin[i%4])
                b.box(.073*s,head+.01,.201,.036,.042,.026,0x242638)
            }
            if(i%3==0){
                b.box(0.0,h+.31,-.218,.32,.437,.17,0x803c31)
                b.box(0.0,h+.25,-.303,.24,.16,.067,0xcc7141)
                b.box(0.0,h+.415,-.31,.108,.039,.015,0xffde86)
            }else if(i%3==1)b.box(.35,h-.141,-motion*.17,.11,.36,.41,0x945435)
            if(d.reviewing&&d.selected==i)b.box(0.0,2.16,0.0,.31,.31,.31,0xffce59)
        }
        if(!d.reviewing&&!city.completed){
            val x=d.goalX;val z=d.goalZ
            val y=d.goalY
            val r=if(city.shift==0&&city.mission==0)2.6 else 5.0
            for(j in 0..19){
                val t=j*Math.PI/10
                b.frame(x+r*sin(t),y+.058,z-r*cos(t),t,0.0,0.0)
                b.box(0.0,0.0,0.0,r*.215,.04,.19,0x80ffcb)
            }
            b.frame(x,y+3.1,z,eye.heading,0.0,0.0)
            b.taper(0.0,.54,.08,.08,0.0,.85,.85,0.0,0x52e5ba)
            b.box(0.0,.67,0.0,.85,.13,.85,0xffda70)
        }
        if(d.quality==0)return
        for(s in city.world.solids){
            if(b.nv>59600)break
            if(s.kind!=World.BUILDING||s.width<10||abs(s.x-eye.x)+abs(s.z-eye.z)>90)continue
            b.frame(s.x,s.bottom+.12,s.z,0.0,0.0,0.0)
            val f=-s.length*.5-.22
            b.box(0.0,1.14,f,2.22,2.28,.19,0x142c43)
            b.box(0.0,1.39,f-.113,1.83,1.32,.05,if(city.shift>=8)0x405160 else 0xffcc76)
            b.box(0.0,1.14,f-.16,.07,2.28,.06,0x22304a)
            for(j in -4..4)b.box(j*.45,2.48,f-.28,.45,.21,1.01,if(j%2==0)0xf4e0b0 else 0xca453c)
        }
    }
}
