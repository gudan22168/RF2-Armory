package rf2.reticles;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import static rf2.reticles.FieldPanel.box;
import static rf2.reticles.WorkbenchGui.*;

/** Native text editing in the table's coordinate system. A draft is never a server quote. */
final class BatchInput {
    static final int X=262,Y=162,W=19,H=18;
    private static final float SIZE=.8f;
    private final EditBox edit;
    BatchInput(Font font){
        edit=new EditBox(font,0,0,23,10,Component.m_237115_("screen.rf2_reticles.quantity"));
        edit.m_94182_(false);
        edit.m_94202_(WHITE);
        edit.m_94153_(s->s.length()<=2 && s.chars().allMatch(c->c>='0' && c<='9'));
        reset(1);
    }
    void tick(){edit.m_94120_();}
    boolean editing(){return edit.m_93696_();}
    private String value(){return edit.m_94155_();}
    int number(){return value().isEmpty()?0:Integer.parseInt(value());}
    boolean valid(){int n=number();return n>=1 && n<=Refit.BATCH;}
    void reset(int number){
        edit.m_93692_(false);
        edit.m_94144_(Integer.toString(number));
    }
    void blur(){
        if(editing() && valid())reset(number());
        else edit.m_93692_(false);
    }
    void select(){
        edit.m_93692_(true);
        edit.m_94196_(value().length());
        edit.m_94208_(0);
    }
    void click(double relativeX){
        if(!editing()){select();return;}
        int n=value().length();
        int pos=(int)Math.round((relativeX-W/2.0)/(width("0")*SIZE)+n/2.0);
        pos=Math.max(0,Math.min(n,pos));
        edit.m_94196_(pos);edit.m_94208_(pos);
    }
    void type(char c,int mods){
        if(c>='0' && c<='9')edit.m_5534_(c,mods);
    }
    void key(int code,int scan,int mods){
        if(code==GLFW.GLFW_KEY_A && (mods&GLFW.GLFW_MOD_CONTROL)!=0)select();
        else edit.m_7933_(code,scan,mods);
    }
    void draw(GuiGraphics g,boolean hot){
        int edge=!valid()?0xffff866f:hot || editing()?TRIM:0xff959595;
        box(g,X,Y,W,H,0xff252525);
        box(g,X+1,Y+H-3,W-2,1,edge);
        float x=X+(W-width(value())*SIZE)/2;
        var pose=g.m_280168_();pose.m_85836_();
        try{
            pose.m_252880_(x,Y+6,0);
            pose.m_85841_(SIZE,SIZE,1);
            edit.m_88315_(g,-1,-1,0);
        }finally{pose.m_85849_();}
    }
}
