package rf2.reticles;

import com.tacz.guns.api.entity.ReloadState;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;

/** Synchronized third-person slide and cell motion. Times are milliseconds from reload start. */
public final class RailDock {
    private final BedrockPart front,rear;
    private final float fz,rz;
    private RailDock(BedrockPart f,BedrockPart r) {
        front=f;rear=r;fz=f.offsetZ;rz=r.offsetZ;
    }
    private static final int FEED=2500;
    private static final float[][] CELL={
        {0,0,0,0},{785,0,0,0},{835,.19f,0,0},{970,2.52f,0,0},{1070,3.43f,-.52f,.12f},
        {1250,4.45f,-4.93f,.45f},{1350,4.49f,-5.52f,.49f},{1550,4.49f,-5.52f,.49f},
        {1660,4.28f,-4.83f,.41f},{1850,3.28f,-.62f,.09f},{1940,2.53f,0,0},{2010,2.24f,0,0},
        {2120,.41f,0,0},{2160,0,0,0},{2200,.05f,0,0},{2230,0,0,0},{3100,0,0,0}};
    private static final float[][] LOCK={
        {0,0},{400,0},{448,.032f},{540,.493f},{601,.659f},{656,.635f},{2200,.635f},
        {2260,.664f},{2350,.44f},{2420,-.024f},{2460,.018f},{2500,0},{3100,0}};
    static float at(float[][] keys,int time,int col) {
        for(int i=1;i<keys.length;i++) {
            float[] l=keys[i-1],r=keys[i];
            if(time<=r[0])return l[col]+(r[col]-l[col])*((time-l[0])/(r[0]-l[0]));
        }
        return keys[keys.length-1][col];
    }
    public static RailDock apply(BedrockGunModel model,BedrockPart cell,ReloadState reload) {
        if(reload==null || !reload.getStateType().isReloading() || reload.getStateType().isReloadFinishing())return null;
        int time=(int)Math.max(0,Math.min(FEED,FEED-reload.getCountDown()));
        cell.offsetX+=at(CELL,time,1)/16f;
        cell.offsetY-=at(CELL,time,2)/16f;
        cell.offsetZ+=at(CELL,time,3)/16f;
        float shift=at(LOCK,time,1)/16f;
        if(shift==0)return null;
        var front=model.getNode("dock_front");
        var rear=model.getNode("dock_rear");
        if(front==null || rear==null)return null;
        RailDock saved=new RailDock(front,rear);
        front.offsetZ-=shift; rear.offsetZ+=shift;
        return saved;
    }
    public static void restore(RailDock d) {
        if(d!=null){ d.front.offsetZ=d.fz; d.rear.offsetZ=d.rz; }
    }
}
