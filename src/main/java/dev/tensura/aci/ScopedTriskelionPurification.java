package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.fire.NapalmBurstMagic;
import com.github.hvnbael.trnightmare.ability.skill.unique.triskelion.TriskelionGrace;
import com.github.hvnbael.trnightmare.config.ability.skill.TriskelionConfig;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Second exact mode of the same learned Triskelion: native charged resources and one clipped original beam. */
public enum ScopedTriskelionPurification implements AciApi.Adapter {
    INPUT;
    private static final int MODE=1,CD=8;
    private static final double COST=2_500D,NATIVE_RANGE=32D,RADIUS=1.2D;
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:triskelion");
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Frame{
        final Mob a,t;final ManasSkillInstance i;final int k;final ServerLevel w;final float raw;
        boolean entered,billed,paid,picked,reset,attempted,hit;
        Frame(Mob a,Mob t,ManasSkillInstance i,int k){
            this.a=a;this.t=t;this.i=i;this.k=k;w=(ServerLevel)a.level();raw=(float)(120D*TriskelionGrace.power(i,a));
        }
        boolean live(){return a.level()==w&&ready(a,t,i)&&slot();}
        boolean slot(){var b=TensuraStorages.getAbilityFrom(a);return b!=null&&b.isAbilityInActivePreset(k,i.getSkill(),MODE);}
    }
    static ScopedTriskelionPurification adapter(ManasSkillInstance i){return ScopedBenediction.adapter(i)!=null?INPUT:null;}
    private static boolean configs(Mob a,ManasSkillInstance i){
        var c=TriskelionConfig.get();
        return c!=null&&c.purification!=null&&c.purification.cost==COST&&c.purification.cooldownSeconds==CD
            &&c.purification.range==NATIVE_RANGE&&c.purification.radius==RADIUS&&c.purification.unholyDamage==120D&&c.purification.otherDamage==1D
            &&i.getSkill() instanceof TensuraSkill nativeSkill&&nativeSkill.getMagiculeCost(a,i,MODE)==COST&&nativeSkill.getAuraCost(a,i,MODE)==0D;
    }
    private static boolean ready(Mob a,Mob t,ManasSkillInstance i){
        return ScopedBenediction.pair(a,t,i)&&a.distanceToSqr(t)>=4D&&a.level().getDifficulty()!=Difficulty.HARD
            &&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&TriskelionGrace.unholy(t)&&!i.onCoolDown(MODE)&&i.canActivateSkill(a,MODE)&&configs(a,i);
    }
    private static boolean budget(Mob a){
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())&&Double.isFinite(max)
            &&e.getMagicule()>=COST+Math.max(1D,max*.1D);
    }
    private static AABB line(Mob a,Mob t){
        var w=(ServerLevel)a.level();
        Vec3 start=NapalmBurstMagic.hand(a,1F),dir=a.getLookAngle().normalize(),tip=start.add(dir.scale(NATIVE_RANGE));
        var outer=new AABB(start,tip).inflate(RADIUS+2D);
        if(!w.getWorldBorder().isWithinBounds(outer)||!w.hasChunksAt(BlockPos.containing(outer.minX,outer.minY,outer.minZ),
                BlockPos.containing(outer.maxX,outer.maxY,outer.maxZ)))return null;
        var clip=w.clip(new ClipContext(start,tip,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a));
        Vec3 end=clip.getType()==HitResult.Type.MISS?tip:clip.getLocation();
        var center=t.getBoundingBox().getCenter();var d=end.subtract(start);if(d.lengthSqr()<=0D)return null;
        double projection=center.subtract(start).dot(d)/d.lengthSqr();
        if(projection<=0D||projection>1D||start.add(d.scale(projection)).distanceTo(center)>RADIUS-.1D)return null;
        return new AABB(start,end).inflate(RADIUS);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return a.getTarget() instanceof Mob t&&ready(a,t,i)&&budget(a);}
    static boolean aim(Mob a,LivingEntity x,ManasSkillInstance i){
        if(!(x instanceof Mob t)||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return line(a,t)!=null;
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return MODE;}
    @Override public boolean pressed(){return true;}
    @Override public double range(Mob a,ManasSkillInstance i){return 10D;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public double priority(){return 74D;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean dispatch(Mob a,LivingEntity t,ManasSkillInstance i,int k,BooleanSupplier stock){
        if(ACTIVE.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var f=new Frame(a,foe,i,k);if(!f.live())return false;
        ACTIVE.set(f);
        try{
            boolean used=stock.getAsBoolean()&&f.entered&&f.paid&&f.attempted&&i.getCoolDown(MODE)==CD;
            if(used)Combat.directOutcome(a,t,ID,f.hit);
            return used;
        }catch(Declined ignored){return false;}finally{ACTIVE.remove();}
    }
    public static void enter(ManasSkillInstance i,LivingEntity a,ServerLevel w,Runnable stock){
        var f=ACTIVE.get();if(f==null){stock.run();return;}
        if(f.a!=a||f.i!=i){
            ACTIVE.remove();try{stock.run();}finally{ACTIVE.set(f);}return;
        }
        if(!f.entered&&f.w==w&&f.live()&&budget(f.a)&&line(f.a,f.t)!=null){f.entered=true;stock.run();}
    }
    public static boolean debit(LivingEntity a,double ap,double mp,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.entered||f.billed||ap!=0D||mp!=COST||!f.live()||line(f.a,f.t)==null||!budget(f.a))return true;
        var e=TensuraStorages.getExistenceFrom(a);if(e==null)return true;double old=e.getMagicule(),aura=e.getAura();
        f.billed=true;f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==e
            &&Math.abs(old-e.getMagicule()-mp)<1e-6D&&e.getAura()==aura;
        return !f.paid||!f.live();
    }
    public static <T extends LivingEntity> List<T> roster(ServerLevel world,Class<T> k,AABB box,Predicate<? super T> raw,
                                               Function<Predicate<? super T>,List<T>> stock){
        var f=ACTIVE.get();if(f==null)return stock.apply(raw);
        if(!f.paid||f.picked||world!=f.w||!f.live()||!k.isInstance(f.t)||!box.intersects(f.t.getBoundingBox())||line(f.a,f.t)==null)throw new Declined();
        var only=k.cast(f.t);var list=stock.apply(e->e==only&&raw.test(e));
        if(list.size()!=1||list.getFirst()!=only||!f.live())throw new Declined();
        f.picked=true;return list;
    }
    public static boolean reset(LivingEntity t,int value){
        var f=ACTIVE.get();if(f==null)return true;
        return f.paid&&f.picked&&!f.reset&&!f.attempted&&value==0&&t==f.t&&f.live()&&line(f.a,f.t)!=null&&(f.reset=true);
    }
    public static boolean damage(LivingEntity t,DamageSource d,float raw,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null)return stock.getAsBoolean();
        if(!f.paid||!f.picked||!f.reset||f.attempted||t!=f.t||raw!=f.raw||!Float.isFinite(raw)||raw<=0F||!f.live()||line(f.a,f.t)==null
            ||d==null||d.getEntity()!=f.a||d.getDirectEntity()!=f.a||!d.is(TensuraDamageTypes.HOLY_DAMAGE)
            ||!(d instanceof TensuraDamageSource meta)||meta.tensura$getAbilityInstance()!=f.i||meta.tensura$getAbilityMode()!=MODE)return false;
        f.attempted=true;f.hit=stock.getAsBoolean();return f.hit;
    }
}

