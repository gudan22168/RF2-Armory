package rf2.reticles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Shared drawing primitives for the armoury and the field selector. Coordinates in GUI pixels. */
final class FieldPanel {
    static final int PAPER=0xfff6f6f6,ACCENT=0xff6dfff4,MUTED=0xffd0d0d0,
            INK=0xff1a1a1a,RULE=0xff626262,ALERT=0xffff8671;
    private static final net.minecraft.resources.ResourceLocation SYMBOLS=
            new net.minecraft.resources.ResourceLocation(FieldKit.MOD,"textures/gui/loadout.png");
    private FieldPanel(){}
    static void glyph(GuiGraphics g,FieldKit.Kind k,int x,int y){
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.m_280163_(SYMBOLS,x,y,k.ordinal()*16,0,16,16,128,16);
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
    }
    static String tr(String key,Object...args){return Component.m_237110_("screen.rf2_reticles."+key,args).getString();}
    static void text(GuiGraphics g,String s,int x,int y,int width,int color){
        FieldClient.fitted(g,s,x,y,Math.max(1,width),color,false);
    }
    static void right(GuiGraphics g,String s,int x,int y,int width,int color){
        text(g,s,x-Math.min(Minecraft.m_91087_().f_91062_.m_92895_(s),width),y,width,color);
    }
    static void centered(GuiGraphics g,String s,int x,int y,int width,int color){
        FieldClient.fitted(g,s,x,y,Math.max(1,width),color,true);
    }
    static void box(GuiGraphics g,int x,int y,int w,int h,int c){g.m_280509_(x,y,x+w,y+h,c);}
    static void frame(GuiGraphics g,int x,int y,int w,int h,int edge,int surface){
        box(g,x,y,w,h,edge);box(g,x+1,y+1,w-2,h-2,surface);
    }
    static void icon(GuiGraphics g,ItemStack stack,int cx,int cy,int size){
        var pose=g.m_280168_();pose.m_85836_();
        try{
            pose.m_252880_(cx-size/2,cy-size/2,0);
            pose.m_85841_(size/16f,size/16f,1);
            g.m_280480_(stack,0,0);
        }finally{pose.m_85849_();}
    }
    static boolean over(double mx,double my,int x,int y,int w,int h){
        return mx>=x && mx<x+w && my>=y && my<y+h;
    }
}
