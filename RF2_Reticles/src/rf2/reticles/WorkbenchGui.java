package rf2.reticles;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import static rf2.reticles.FieldPanel.box;

/** The required TaCZ dependency supplies the same two sheets to its own table.
 * All UVs are logical 256px coordinates so resource-pack replacements also apply here. */
final class WorkbenchGui {
    static final int W=344,H=187;
    static final int INK=0xff232323,SUB=0xff373737,WHITE=0xffffffff,ERROR=0xff7b0b0b,
            CHECK=0xff004546,TRIM=0xff00fafa,SEAM=0xff6d6d6d;
    private static final ResourceLocation MAIN=new ResourceLocation("tacz","textures/gui/gun_smith_table.png");
    private static final ResourceLocation SIDE=new ResourceLocation("tacz","textures/gui/gun_smith_table_side.png");
    private WorkbenchGui(){}
    static void piece(GuiGraphics g,int x,int y,int u,int v,int w,int h){
        g.m_280218_(MAIN,x,y,u,v,w,h);
    }
    static void plate(GuiGraphics g){
        g.m_280218_(SIDE,0,0,0,0,134,187);
        // Make room for three short lines without printing over the native wordmark.
        g.m_280218_(SIDE,3,155,3,145,128,27);
        piece(g,136,27,0,0,208,160);
    }
    static int width(String s){return Minecraft.m_91087_().f_91062_.m_92895_(s);}
    static void type(GuiGraphics g,String s,int x,int y,int space,int color){
        if(space<=0 || s.isEmpty())return;
        int len=width(s);
        float scale=len<=space?1f:(float)space/len;
        var pose=g.m_280168_();
        pose.m_85836_();
        try{
            pose.m_252880_(x,y+4*(1-scale),0);
            pose.m_85841_(scale,scale,1);
            g.m_280056_(Minecraft.m_91087_().f_91062_,s,0,0,color,false);
        }finally{pose.m_85849_();}
    }
    static void mid(GuiGraphics g,String s,int x,int y,int space,int color){
        type(g,s,x-Math.min(space,width(s))/2,y,space,color);
    }
    static void end(GuiGraphics g,String s,int x,int y,int space,int color){
        type(g,s,x-Math.min(space,width(s)),y,space,color);
    }
    static void pair(GuiGraphics g,int x,int y,int w,String name,String value,int color){
        int a=Math.max(1,width(name)),b=width(value);
        int right=Math.min(b,Math.round((w-5)*(float)b/(a+b)));
        type(g,name,x,y,w-5-right,SUB);
        end(g,value,x+w,y,right,color);
    }
    /** Balance short labels on two or three lines before fitting long translations.
     * Spaceless writing systems allow breaks between glyphs, except after opening punctuation. */
    static void lines(GuiGraphics g,String s,int x,int y,int w,int rows,int color){
        if(rows<=1 || width(s)<=w){type(g,s,x,y,w,color);return;}
        int n=Math.min(rows,(width(s)+w-1)/w);
        int target=(width(s)+n-1)/n,split=-1,best=Integer.MAX_VALUE;
        for(int i=1;i<s.length();i++){
            char c=s.charAt(i),p=s.charAt(i-1);
            if(Character.isLowSurrogate(c) || "，。！？、）》：；".indexOf(c)>=0 || "（《".indexOf(p)>=0)continue;
            if(c!=' ' && c<0x2e80 && p<0x2e80)continue;
            int first=width(s.substring(0,i));
            int distance=Math.abs(first-target);
            if(first<=w && "，。！？、.；;,".indexOf(p)>=0)distance-=Math.min(32,w/3);
            if(distance<best){best=distance;split=i;}
        }
        if(split<=0){type(g,s,x,y,w,color);return;}
        type(g,s.substring(0,split).strip(),x,y,w,color);
        lines(g,s.substring(split).strip(),x,y+10,w,rows-1,color);
    }
    /** The native item recipe button has fixed-size end caps and a flat centre. */
    static void key(GuiGraphics g,int x,int y,int w,String text,boolean hover,boolean on){
        int v=hover?182:164;
        piece(g,x,y,138,v,4,18);
        for(int dx=4;dx<w-4;dx+=40)piece(g,x+dx,y,142,v,Math.min(40,w-4-dx),18);
        piece(g,x+w-4,y,182,v,4,18);
        if(!on)box(g,x+1,y+1,w-2,16,0x66585858);
        mid(g,text,x+w/2,y+5,w-6,!on?0xffbabab9:hover?INK:WHITE);
    }
    static void smallKey(GuiGraphics g,int x,int y,int w,String text,boolean hover,boolean on){
        key(g,x,y,w,"",hover,on);
        float size=Math.min(.8f,(w-4f)/Math.max(1,width(text)));
        var pose=g.m_280168_();pose.m_85836_();
        try{
            pose.m_252880_(x+(w-width(text)*size)/2,y+9-4*size,0);
            pose.m_85841_(size,size,1);
            g.m_280056_(Minecraft.m_91087_().f_91062_,text,0,0,!on?0xffbabab9:hover?INK:WHITE,false);
        }finally{pose.m_85849_();}
    }
    static void segment(GuiGraphics g,int x,int y,int w,int h,boolean hover){
        // Use the flat metal inset of the gun table, not a copy of the sheet.
        piece(g,x,y,113,35,w,h);
        box(g,x,y,w,1,0xffe3e3e3);box(g,x,y,1,h,0xffe3e3e3);
        box(g,x+w-1,y+1,1,h-1,SEAM);
        if(hover)box(g,x+1,y+1,w-2,h-2,0x6c00ffff);
    }
    static void model(GuiGraphics g,ItemStack stack,boolean gun,float scale,float pitch,float yaw,int l,int t,int r,int b){
        var mc=Minecraft.m_91087_();
        var buffers=mc.m_91269_().m_110104_();
        var pose=g.m_280168_();
        g.m_280262_();
        g.m_280588_(l,t,r,b);
        pose.m_85836_();
        try{
            pose.m_252880_(67,65,166);
            pose.m_85841_(scale,-scale,scale);
            pose.m_252781_(new Quaternionf().rotationXYZ(pitch,yaw,0));
            RenderSystem.enableDepthTest();
            Lighting.m_84930_();
            mc.m_91291_().m_269128_(stack,gun?ItemDisplayContext.FIXED:ItemDisplayContext.NONE,
                    15728880,OverlayTexture.f_118083_,pose,buffers,mc.f_91073_,0);
            buffers.m_109911_();
        }finally{
            pose.m_85849_();
            Lighting.m_84931_();
            g.m_280618_();
        }
    }
}
