package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.level.Level;

/** A single paid native duration-zero aura pulse, followed by native release. */
public final class StagnatorPulse {
    private StagnatorPulse(){}
    public interface Scoped {}
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.CONTROL,0,66,false,false,
        (a,i)->8,(a,i,r)->Combat.currentHostile(a),(a,t,i)->t==Combat.currentHostile(a)&&candidate(a,i),t->null,false,1);
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Frame{
        final Mob actor,foe;final ManasSkillInstance skill;
        boolean claimed,paid,queried;
        Frame(Mob a,Mob t,ManasSkillInstance i){actor=a;foe=t;skill=i;}
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.stagnatorPulse&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&i!=null&&i.getSkillId()!=null&&i.getSkillId().toString().equals("mysticism:stagnator")
            &&i.getSkill() instanceof Scoped&&i.getSkill().getClass().getName().equals("io.github.Memoires.mysticism.ability.skill.unique.StagnatorSkill")
            &&i.getModes()==4&&OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair();
    }
    private static boolean same(Mob a,Mob t,ManasSkillInstance i){
        return matches(i)&&a.getClass()==Zombie.class&&t!=null&&t.getClass()==Skeleton.class&&a.getTarget()==t&&t.getTarget()==a
            &&a.level() instanceof ServerLevel l&&t.level()==l&&l.getServer().isSameThread()
            &&l.getEntity(a.getUUID())==a&&l.getEntity(t.getUUID())==t&&l.getNearestPlayer(a,48)==null
            &&!i.isSubInstance()&&AddonPressLanes.opponent(a,i)==t&&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&!NativeOrigins.changing(a)
            &&!t.isInvulnerable()&&!t.isNoAi()&&!t.isAlliedTo(a)&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=64;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(Combat.currentHostile(a) instanceof Mob t)||!same(a,t,i)||i.onCoolDown(0)
            ||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.SILENCE))
            ||!(i.getSkill() instanceof Skill s)||s.getMagiculeCost(a,i,0)!=250||s.getAuraCost(a,i,0)!=0)return false;
        try{
            var f=s.getClass().getDeclaredField("CONFIG");
            if(!f.trySetAccessible())return false;
            var cfg=f.get(null);var c=cfg.getClass();
            return c.getField("stagnateAuraRadius").getInt(cfg)==25&&c.getField("stagnateAuraCooldown").getInt(cfg)==5
                &&c.getField("stagnateAuraCooldownMastered").getInt(cfg)==3;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    static boolean pulse(Mob a,Mob t,ManasSkillInstance i,int tick,BooleanSupplier held,Runnable release){
        if(tick!=0||ACTIVE.get()!=null||!candidate(a,i)||a.getTarget()!=t)return false;
        var f=new Frame(a,t,i);ACTIVE.set(f);
        try{
            held.getAsBoolean();
        }finally{
            ACTIVE.remove();
            // Even an interrupted native target scan must finish a paid cast.
            if(f.paid)release.run();
        }
        return false;
    }
    public static boolean payment(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=ACTIVE.get();
        if(f==null||a!=f.actor)return original.getAsBoolean();
        if(f.claimed||mode!=0||i!=f.skill||!same(f.actor,f.foe,i))return true;
        f.claimed=true;
        f.paid=!original.getAsBoolean();
        return !f.paid;
    }
    public static List<LivingEntity> scope(Level level,LivingEntity actor,List<LivingEntity> original){
        var f=ACTIVE.get();
        if(f==null||f.actor!=actor)return original;
        if(!f.paid||f.queried||level!=f.actor.level()||!same(f.actor,f.foe,f.skill))return List.of();
        f.queried=true;
        return original.stream().anyMatch(x->x==f.foe)?List.of(f.foe):List.of();
    }
    public static boolean allowed(LivingEntity t,net.minecraft.world.entity.Entity source){
        var f=ACTIVE.get();
        return f==null||source!=f.actor||f.paid&&f.queried&&t==f.foe&&same(f.actor,f.foe,f.skill);
    }
}
