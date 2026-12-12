package com.ksu.phonegames.game42;

import java.io.*;
import java.util.zip.CRC32;

/** Fixed, endian-independent format. Excludes the transient Street Replay and writer queue.
 * The outer save embeds one non-recursive shift-opening image for alternate-role play. */
final class CitySnapshot {
    private static final int MAGIC=0x53430004;
    private int version=MAGIC;
    private DataInputStream in;
    private DataOutputStream out;
    private int number(int v)throws IOException{if(in!=null)return in.readInt();out.writeInt(v);return v;}
    private boolean flag(boolean v)throws IOException{if(in!=null)return in.readBoolean();out.writeBoolean(v);return v;}
    private double real(double v)throws IOException{
        if(in!=null)v=in.readDouble();else out.writeDouble(v);
        if(!Double.isFinite(v))throw new IOException("Position");
        return v;
    }
    private String text(String v)throws IOException{if(in!=null)return in.readUTF();out.writeUTF(v==null?"":v);return v;}
    private void fields(City c)throws IOException{
        if(version>=0x53430004){
        c.hail=number(c.hail);c.rideStart=number(c.rideStart);c.customer=number(c.customer);
        c.garageVisit=number(c.garageVisit);c.flashUntil=number(c.flashUntil);
        }
        c.tick=number(c.tick);c.player=number(c.player);c.shift=number(c.shift);c.shiftStart=number(c.shiftStart);
        c.score=number(c.score);c.stage=number(c.stage);c.reported=number(c.reported);c.incident=number(c.incident);
        c.crash=number(c.crash);c.assignedAt=number(c.assignedAt);c.correctAt=number(c.correctAt);c.arrived=number(c.arrived);
        c.nextEvent=number(c.nextEvent);c.mission=number(c.mission);c.ride=number(c.ride);c.follow=number(c.follow);
        c.followUntil=number(c.followUntil);c.disruption=number(c.disruption);c.previous=number(c.previous);
        c.contactTick=number(c.contactTick);c.secondCaller=number(c.secondCaller);c.revision=number(c.revision);
        c.collisionCount=number(c.collisionCount);c.completedMask=number(c.completedMask);c.lateMask=number(c.lateMask);
        c.missedMask=number(c.missedMask);c.corrected=flag(c.corrected);c.completed=flag(c.completed);
        c.pursuit=flag(c.pursuit);c.statement=flag(c.statement);c.secondary=flag(c.secondary);c.secondDone=flag(c.secondDone);
        c.disputed=flag(c.disputed);c.notice=text(c.notice);c.bulletin=text(c.bulletin);
        for(Person p:c.people){
            p.car=number(p.car);p.seat=number(p.seat);p.deck=number(p.deck);p.action=number(p.action);
            p.door=number(p.door);p.doorCar=number(p.doorCar);p.doorSeat=number(p.doorSeat);
            p.due=number(p.due);p.rest=number(p.rest);p.leg=number(p.leg);p.assigned=number(p.assigned);
            p.seen=number(p.seen);p.told=number(p.told);p.informed=number(p.informed);p.lastAction=number(p.lastAction);
            p.reports=number(p.reports);p.count=number(p.count);
            p.x=real(p.x);p.y=real(p.y);p.z=real(p.z);p.yaw=real(p.yaw);p.pace=real(p.pace);
            p.homeX=real(p.homeX);p.homeZ=real(p.homeZ);p.workX=real(p.workX);p.workZ=real(p.workZ);
            p.stress=real(p.stress);p.near=flag(p.near);p.goal=text(p.goal);p.reason=text(p.reason);
            for(int j=0;j<Math.min(8,p.count);j++)p.memories[j]=text(p.memories[j]);
        }
        for(int v=0;v<c.cars.length;v++){
            c.driver[v]=number(c.driver[v]);c.passenger[v]=number(c.passenger[v]);c.wear[v]=number(c.wear[v]);
            c.index[v]=number(c.index[v]);c.lane[v]=number(c.lane[v]);c.service[v]=number(c.service[v]);
            c.lastHit[v]=number(c.lastHit[v]);c.jam[v]=number(c.jam[v]);c.backup[v]=number(c.backup[v]);
            c.cruise[v]=real(c.cruise[v]);c.gap[v]=real(c.gap[v]);c.turn[v]=real(c.turn[v]);
            c.look[v]=real(c.look[v]);c.target[v]=real(c.target[v]);c.near[v]=flag(c.near[v]);
            Car a=c.cars[v];
            a.x=real(a.x);a.y=real(a.y);a.z=real(a.z);a.yaw=real(a.yaw);a.vx=real(a.vx);a.vy=real(a.vy);a.vz=real(a.vz);
            a.yawRate=real(a.yawRate);a.pitch=real(a.pitch);a.roll=real(a.roll);
            a.pitchRate=real(a.pitchRate);a.rollRate=real(a.rollRate);
            a.steering=real(a.steering);a.gas=real(a.gas);a.brake=real(a.brake);a.hand=real(a.hand);a.reverse=flag(a.reverse);
            a.steer=real(a.steer);a.spin=real(a.spin);a.slip=real(a.slip);a.impact=real(a.impact);
            a.longitudinal=real(a.longitudinal);a.lateral=real(a.lateral);a.airtime=real(a.airtime);
            a.deck=number(a.deck);a.material=number(a.material);
            if(in!=null)a.axis();
            for(int k=0;k<4;k++){
                a.wx[k]=real(a.wx[k]);a.wy[k]=real(a.wy[k]);a.wz[k]=real(a.wz[k]);
                a.compression[k]=real(a.compression[k]);a.supported[k]=flag(a.supported[k]);
            }
        }
    }
    static byte[] write(City c,boolean include){
        try{
            CitySnapshot s=new CitySnapshot();ByteArrayOutputStream b=new ByteArrayOutputStream(32768);
            s.out=new DataOutputStream(b);s.out.writeInt(MAGIC);s.out.writeLong(c.seed);s.fields(c);
            int n=include&&c.opening!=null?c.opening.length:0;s.out.writeInt(n);if(n>0)s.out.write(c.opening);
            CRC32 crc=new CRC32();crc.update(b.toByteArray());s.out.writeInt((int)crc.getValue());return b.toByteArray();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    static City read(PolicyBank policies,byte[] bytes){
        try{
            if(bytes==null||bytes.length<20||bytes.length>262144)throw new IOException("Size");
            CRC32 crc=new CRC32();crc.update(bytes,0,bytes.length-4);
            CitySnapshot s=new CitySnapshot();s.in=new DataInputStream(new ByteArrayInputStream(bytes));
            s.version=s.in.readInt();if(s.version>MAGIC||s.version<0x53430003)throw new IOException("Version");
            City c=new City(policies,s.in.readLong());s.fields(c);
            int n=s.in.readInt();
            if(n<0||n+4!=s.in.available())throw new IOException("Boundary");
            if(n>0){c.opening=new byte[n];s.in.readFully(c.opening);}
            if(s.in.readInt()!=(int)crc.getValue())throw new IOException("Checksum");
            if(c.shift<0||c.shift>=12||c.player< -1||c.player>=64||c.tick<0||c.stage<0||c.stage>7)throw new IOException("Shift");
            for(Person p:c.people){
                if(p.car< -1||p.car>=24||p.car>=0&&(p.seat<0||p.seat>1||(p.seat==0?c.driver:c.passenger)[p.car]!=p.id)
                    ||p.door>0&&(p.doorCar<0||p.doorCar>=24))throw new IOException("Seat");
            }
            c.goals();return c;
        }catch(IOException e){throw new IllegalArgumentException("Invalid city checkpoint",e);}
    }
}
