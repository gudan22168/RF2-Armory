package rf2.reticles;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Vector3f;
import rf2.reticles.FieldKit.Kind;

/** Visuals are local to a tracking client. A burst costs one entity event. */
final class GrenadeFx {
    private static DustParticleOptions dust(float r,float g,float b,float size){
        return new DustParticleOptions(new Vector3f(r,g,b),size);
    }
    private static final DustParticleOptions GREEN=dust(.48f,1,.25f,.54f),ORANGE=dust(1,.29f,.045f,.58f),
            BLUE=dust(.17f,.85f,1,.57f);
    private static SimpleParticleType particle(String name){
        return (SimpleParticleType)ForgeRegistries.PARTICLE_TYPES.getValue(new ResourceLocation("minecraft",name));
    }
    private static final SimpleParticleType SMOKE=particle("smoke"),SOOT=particle("large_smoke"),
        FLASH=particle("explosion"),FIRE=particle("flame"),SPARK=particle("electric_spark"),CHIP=particle("crit"),BUBBLE=particle("bubble");

    static void spider(Level level,Vec3 p,boolean broken){
        var random=level.m_213780_();
        var fragments=new net.minecraft.core.particles.BlockParticleOption(
            net.minecraft.core.particles.ParticleTypes.f_123794_,net.minecraft.world.level.block.Blocks.f_50706_.m_49966_());
        double x=p.f_82479_,y=p.f_82480_,z=p.f_82481_;
        if(broken)GrenadeLight.pulse(level,Kind.SPIDER,p.m_82520_(0,-.15,0));
        else {
            GrenadeLight.pulse(level,Kind.FRAG,p.m_82520_(0,-.34,0));
            level.m_7106_(FLASH,x,y,z,0,0,0);
        }
        for(int i=0;i<(broken?15:38);i++){
            double a=i*2.39996,c=Math.cos(a),s=Math.sin(a);
            double v=.073+random.m_188500_()*(broken?.16:.25);
            double h=(random.m_188500_()-.27)*.34;
            level.m_7106_(broken?SPARK:FIRE,x+.14*c,y,z+.14*s,c*v,h,s*v);
            if(i%(broken?3:2)==0)level.m_7106_(fragments,x+c*.15,y+.03,z+s*.15,c*v,h+.13,s*v);
            if(i%(broken?8:3)==0)level.m_7106_(broken?SMOKE:SOOT,x+.21*c,y,z+.21*s,c*.05,h*.8,s*.05);
        }
    }

    static void trail(Level level,Kind k,Vec3 a,Vec3 b){
        Vec3 d=b.m_82546_(a);
        if(d.m_82556_()>4)return;
        int count=Math.min(2,1+(int)(d.m_82553_()*1.5));
        var color=k==Kind.FRAG?GREEN:k==Kind.FIRE?ORANGE:BLUE;
        for(int i=0;i<count;i++){
            Vec3 p=a.m_82549_(d.m_82490_(i/(double)count));
            level.m_7106_(color,p.f_82479_,p.f_82480_,p.f_82481_,0,0,0);
        }
        if(k==Kind.FIRE)level.m_7106_(FIRE,b.f_82479_,b.f_82480_,b.f_82481_,0,.01,0);
    }
    static void burst(Level level,Kind k,Vec3 p,boolean wet){
        double x=p.f_82479_,y=p.f_82480_,z=p.f_82481_;
        var random=level.m_213780_();
        if(!wet || k!=Kind.FIRE)GrenadeLight.pulse(level,k,p);
        if(k==Kind.FRAG || k==Kind.FIRE && !wet)level.m_7106_(FLASH,x,y+.17,z,0,0,0);
        int n=k==Kind.SHOCK?23:k==Kind.FIRE?52:35;
        for(int i=0;i<n;i++){
            double phi=i*2.39996;
            double speed=.03+random.m_188500_()*(k==Kind.FRAG?.34:.17);
            double a=Math.cos(phi),b=Math.sin(phi);
            double dy=.02+random.m_188500_()*.22;
            var type=k==Kind.SHOCK?SPARK:wet?BUBBLE:k==Kind.FIRE?FIRE:CHIP;
            level.m_7106_(type,x+a*.18,y+.14,z+b*.18,a*speed,dy,b*speed);
            if(!wet && i%(k==Kind.SHOCK?6:3)==0)level.m_7106_(k==Kind.SHOCK?SMOKE:SOOT,x+a*.42,y+.11,z+b*.42,a*.046,dy*.73,b*.046);
        }
    }
}

