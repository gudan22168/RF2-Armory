package rf2.reticles;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** Slanted plates and a six-sector sight. One GUI buffer for all the untextured geometry. */
final class FieldDial {
    static final int WHITE=0xffedece6, GOLD=0xffffdf64, RED=0xfff97460, EDGE=0xffacb0af;
    private final GuiGraphics gui;
    private final VertexConsumer out;
    private final Matrix4f m;
    FieldDial(GuiGraphics g){
        gui=g;
        m=g.m_280168_().m_85850_().m_252922_();
        out=g.m_280091_().m_6299_(RenderType.m_285907_());
    }
    void finish(){gui.m_280262_();}
    private void vertex(float x,float y,int c){
        out.m_252986_(m,x,y,0).m_193479_(c).m_5752_();
    }
    void quad(float x1,float y1,float x2,float y2,float x3,float y3,float x4,float y4,int c){
        vertex(x1,y1,c);vertex(x2,y2,c);vertex(x3,y3,c);vertex(x4,y4,c);
    }
    void bar(float l,float y,float r,float b,float slope,int c){
        quad(l+slope,y,l,b,r,b,r+slope,y,c);
    }
    void plate(float l,float y,float r,float b,float slope,int edge,int top,int bottom){
        bar(l+1,y+1.5f,r+1,b+1.5f,slope,0x8e000000);
        // Draw the frame around the glass so the view behind it remains translucent.
        float k=slope/(b-y);
        vertex(l+slope,y,top);vertex(l,b,bottom);
        vertex(r,b,bottom);vertex(r+slope,y,top);
        bar(l+slope-k,y,r+slope-k,y+1,k,edge);
        bar(l,b-1,r,b,k,edge);
        bar(l,y,l+1.1f,b,slope,edge);
        bar(r-1.1f,y,r,b,slope,edge);
    }
    private static final float[] COS=new float[49],SIN=new float[49];
    static {for(int j=0;j<49;j++){
        double a=j*Math.PI/24-Math.PI/2;
        COS[j]=(float)Math.cos(a);SIN[j]=(float)Math.sin(a);
    }}
    private void arc(int cx,int cy,int start,int end,float lo,float hi,int color){
        for(int j=start+48;j<end+48;j++){
            int a=j%48,b=a+1;
            quad(cx+COS[a]*lo,cy+SIN[a]*lo,cx+COS[b]*lo,cy+SIN[b]*lo,
                    cx+COS[b]*hi,cy+SIN[b]*hi,cx+COS[a]*hi,cy+SIN[a]*hi,color);
        }
    }
    void sight(int cx,int cy,int sector,int color,int visible){
        arc(cx,cy,0,48,0,22,0xda0e1013);
        arc(cx,cy,0,48,14.5f,15.3f,0xb79ca1a0);
        for(int i=0;i<6;i++){
            if((visible & 1<<i)==0)continue;
            int a=i*8;
            boolean selected=sector==i;
            arc(cx,cy,a-3,a+3,18,21,selected?GOLD:0xff6c7475);
            arc(cx,cy,a-3,a+3,22,23,selected?WHITE:0x9eabb2b2);
            float x=COS[a],y=SIN[a],r=selected?30:26;
            quad(cx+x*24+y*3,cy+y*24-x*3,cx+x*24-y*3,cy+y*24+x*3,
                    cx+x*r,cy+y*r,cx+x*r,cy+y*r,selected?color:EDGE);
        }
    }
    // Double slash in the receiver's red enamel.
    void mark(float x,float y,float h,int c){
        float s=h*.32f;
        bar(x,y,x+2.8f,y+h,s,c);bar(x+4.2f,y,x+7,y+h,s,c);
    }
}
