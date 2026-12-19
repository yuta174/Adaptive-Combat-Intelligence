package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.misc.MiscSpellTargets;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmarePaperMagicConfig;
import dev.tensura.aci.mixin.ScopedPaperState;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Scoped views of native finite paper records, retaining native movement and collision. */
public enum ScopedPaper implements AciApi.Adapter {
    INPUT;
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.misc.paper.";
    public static final String ART=PKG+"PaperArt";
    public static final String SHURIKEN=ART+"$Shuriken", BUTTERFLY=ART+"$Butterfly", SEA=ART+"$Sea";
    private enum Lane {
        SHOT("paper_shuriken","PaperShurikenMagic",ScopedPaper.SHURIKEN,0,600,18,23,5),
        SEEK("paper_butterflies","PaperButterfliesMagic",ScopedPaper.BUTTERFLY,10,1000,14,102,8),
        FIELD("paper_sea","PaperSeaMagic",ScopedPaper.SEA,60,70000,22,67,1);
        final String id,type,record;final int ticks,mp,range,life,count;
        Lane(String id,String type,String record,int ticks,int mp,int range,int life,int count){
            this.id=id;this.type=PKG+type;this.record=record;this.ticks=ticks;this.mp=mp;this.range=range;this.life=life;this.count=count;
        }
    }
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    public interface Carrier {
        LivingEntity aci$paperOwner();
        Lease aci$paperLease();
        void aci$paperLease(Lease lease);
    }
    static final class Rejected extends RuntimeException {Rejected(){super(null,null,false,false);}}
    public static final class Lease {
        final Mob actor,foe;final ManasSkillInstance skill;final Lane lane;final int key;final ServerLevel world;final long born;
        boolean paying,paid,entered,committed,revoked;int admitted;float damage;Vec3 center;
        Lease(Mob a,Mob t,ManasSkillInstance i,Lane l,int key){
            actor=a;foe=t;skill=i;lane=l;this.key=key;world=(ServerLevel)a.level();born=world.getGameTime();
        }
        boolean living(){
            long dt=world.getGameTime()-born;
            return !revoked&&dt>=0&&dt<lane.life&&valid(actor,foe,skill,lane);
        }
        boolean armed(){
            var slots=TensuraStorages.getAbilityFrom(actor);
            return living()&&slots!=null&&slots.isAbilityInActivePreset(key,skill.getSkill(),0);
        }
        boolean target(LivingEntity t){return t==foe&&committed&&living()&&(center==null||loaded(world,center,14));}
    }
    private static final ThreadLocal<Lease> ACTIVE=new ThreadLocal<>(), HIT=new ThreadLocal<>();
    private record Split(Lease owner,Entity target,DamageSource first,DamageSource second){}
    private static final ThreadLocal<Split> SPLIT=new ThreadLocal<>();
    private static final Map<Mob,WeakReference<Lease>> PENDING=new WeakHashMap<>();
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedPaper
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair();}
    private static Lane shape(Mob a,ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!enabled()||i.getModes()!=1||!"trnightmare".equals(i.getSkillId().getNamespace())
            ||!(i.getSkill() instanceof Magic m))return null;
        try{
            Lane f=null;for(var k:Lane.values())if(k.id.equals(i.getSkillId().getPath())&&k.type.equals(m.getClass().getName()))f=k;
            if(f==null||a!=null&&(m.getCastingTime(i,a)!=f.ticks||m.getMagiculeCost(a,i,0)!=f.mp||m.getAuraCost(a,i,0)!=0))return null;
            var cfg=NightmarePaperMagicConfig.get();
            return switch(f){
                case SHOT->{var c=cfg.PaperShuriken;yield c.count==5&&c.cooldown==2&&c.damage==25.31f&&c.spreadDegrees==40
                    &&c.speed==1.8&&c.range==32?f:null;}
                case SEEK->{var c=cfg.PaperButterflies;yield c.count==8&&c.cooldown==6&&c.range==20&&c.lifetimeTicks==100
                    &&c.damage==20.25f&&c.blindnessTicks==40&&c.speed==.55?f:null;}
                case FIELD->{var c=cfg.PaperSea;yield c.cooldown==90&&c.aimRange==40&&c.radius==12&&c.waves==3&&c.armTicks==40
                    &&c.waveInterval==12&&c.height==6&&c.knockback==.5&&c.damage==300?f:null;}
            };
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    static ScopedPaper adapter(ManasSkillInstance i){return shape(null,i)==null?null:INPUT;}
    private static boolean loaded(ServerLevel w,Vec3 p,double radius){
        if(p==null||!Double.isFinite(p.x+p.y+p.z))return false;
        var b=new AABB(p,p).inflate(radius);
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),
            BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean valid(Mob a,LivingEntity t,ManasSkillInstance i,Lane f){
        if(f==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||a.isBaby()||t.isBaby()||a.isSleeping()||a.isUsingItem()||!a.hasLineOfSight(t)||a.distanceToSqr(t)>f.range*f.range
            ||w.getNearestPlayer(a,48)!=null||NativeOrigins.changing(a)||DragonForceModes.carrying(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||shape(a,i)!=f||!loaded(w,a.getEyePosition(),f==Lane.FIELD?42:36))return false;
        var s=SkillAPI.getSkillsFrom(a);return s!=null&&s.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane f){
        var v=TensuraStorages.getExistenceFrom(a);double m=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return v!=null&&Double.isFinite(m)&&m>0&&Double.isFinite(v.getMagicule())
            &&v.getMagicule()>=f.mp+.1*m&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean vacant(Mob a){
        return ScopedPaperState.aci$shots().stream().noneMatch(o->!(o instanceof Carrier c)||c.aci$paperOwner()==a)
            &&ScopedPaperState.aci$seekers().stream().noneMatch(o->!(o instanceof Carrier c)||c.aci$paperOwner()==a)
            &&ScopedPaperState.aci$fields().stream().noneMatch(o->!(o instanceof Carrier c)||c.aci$paperOwner()==a);
    }
    private static boolean precise(Mob a,LivingEntity t,Lane f){
        double range=f==Lane.FIELD?40:f==Lane.SEEK?20:32;
        return ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,range,1,true,true,true)==t
            &&(f==Lane.SHOT||MiscSpellTargets.aimedEnemy(a,range)==t);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){var f=shape(a,i);return valid(a,a.getTarget(),i,f)&&vacant(a)&&budget(a,i,f);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        var f=shape(a,i);return f!=null&&precise(a,t,f);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 83;}
    public double range(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?0:f.range;}
    public int castTicks(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?-1:f.ticks;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!(t instanceof Mob mob)||!aim(a,t,i))return false;
        var f=shape(a,i);if(f==null)return false;
        var x=new Lease(a,mob,i,f,key);ACTIVE.set(x);
        try{stock.run();x.committed=x.paid&&x.entered&&x.admitted==f.count&&i.onCoolDown(0);return x.committed;}
        catch(Rejected stopped){return false;}finally{if(!x.committed)x.revoked=true;ACTIVE.remove();}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.actor!=a)return stock.getAsBoolean();
        if(x.skill!=i||mode!=0||x.paid||x.paying||x.entered||!x.armed()||!vacant(x.actor)||!precise(x.actor,x.foe,x.lane)
            ||!budget(x.actor,i,x.lane))return true;
        x.paying=true;try{boolean denied=stock.getAsBoolean();x.paid=!denied;return denied;}finally{x.paying=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.actor!=a){stock.run();return;}
        if(x.skill!=i||mode!=0||x.entered||!x.paid||!x.armed()||!vacant(x.actor)||!precise(x.actor,x.foe,x.lane))throw new Rejected();
        x.entered=true;stock.run();if(x.admitted!=x.lane.count)throw new Rejected();
    }
    private static boolean source(DamageSource d,Lease x){return d!=null&&d.getEntity()==x.actor&&d instanceof TensuraDamageSource n
        &&n.tensura$getAbilityInstance()==x.skill&&n.tensura$getAbilityMode()==0;}
    public static boolean admit(Object record,ServerLevel w,LivingEntity a,DamageSource d,float damage,Vec3 center,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.actor!=a)return stock.getAsBoolean();
        if(!x.entered||!x.paid||!x.armed()||w!=x.world||!source(d,x)||x.admitted>=x.lane.count
            ||!(record instanceof Carrier c)||c.aci$paperOwner()!=a||!record.getClass().getName().equals(x.lane.record)
            ||!Float.isFinite(damage)||damage<=0||damage>1200||x.admitted>0&&damage!=x.damage)throw new Rejected();
        if(x.lane==Lane.FIELD&&(center==null||!loaded(w,center,14)
            ||Math.abs(center.x-x.foe.getX())>.001||Math.abs(center.z-x.foe.getZ())>.001
            ||Math.abs(center.y-x.foe.getY())>3))throw new Rejected();
        c.aci$paperLease(x);if(!stock.getAsBoolean()){c.aci$paperLease(null);throw new Rejected();}
        x.admitted++;x.damage=damage;x.center=center;
        if(x.admitted==1)PENDING.put(x.actor,new WeakReference<>(x));
        return true;
    }
    public static List<LivingEntity> seekers(LivingEntity a,List<LivingEntity> original){
        var x=ACTIVE.get();if(x==null||x.actor!=a)return original;
        return x.lane==Lane.SEEK&&x.entered&&x.armed()?
            new ArrayList<>(original.stream().filter(t->t==x.foe).toList()):new ArrayList<>();
    }
    public static LivingEntity acquire(Lease x,Supplier<LivingEntity> stock){return x==null?stock.get():null;}
    public static <T extends Entity> List<T> fieldTargets(Lease x,List<T> original){
        return x==null?original:original.stream().filter(t->t==x.foe&&x.target(x.foe)).toList();
    }
    public static boolean hurt(Lease x,LivingEntity t,DamageSource d,float damage,BooleanSupplier stock){
        if(x==null)return stock.getAsBoolean();
        if(!x.target(t)||!source(d,x)||x.damage!=damage)return false;
        var prev=HIT.get();HIT.set(x);
        try{return stock.getAsBoolean();}finally{if(prev==null)HIT.remove();else HIT.set(prev);}
    }
    public static boolean blind(Lease x,LivingEntity t,MobEffectInstance v,Entity a){
        return x==null||x.lane==Lane.SEEK&&x.actor==a&&x.target(t)&&v.is(MobEffects.BLINDNESS)&&v.getDuration()==40&&v.getAmplifier()==0;
    }
    public static boolean push(Lease x,LivingEntity t,double amount){
        return x==null||x.lane==Lane.FIELD&&x.target(t)&&amount==.5;
    }
    public static boolean split(Entity t,DamageSource first,DamageSource second,BooleanSupplier stock){
        var x=HIT.get();if(x==null||x.foe!=t||!source(first,x)||!source(second,x))return stock.getAsBoolean();
        if(!x.target(x.foe))return false;
        var prev=SPLIT.get();SPLIT.set(new Split(x,t,first,second));
        try{return stock.getAsBoolean();}finally{if(prev==null)SPLIT.remove();else SPLIT.set(prev);}
    }
    public static boolean splitFollowup(Entity t,DamageSource first,DamageSource second){
        var s=SPLIT.get();return s==null||s.target!=t||s.first!=first||s.second!=second||s.owner.target(s.owner.foe);
    }
    public static void prune(net.minecraft.server.MinecraftServer server){
        if(!server.isSameThread()||PENDING.isEmpty())return;
        Predicate<Object> retire=record->record instanceof Carrier c&&c.aci$paperLease()!=null
            &&c.aci$paperLease().world.getServer()==server&&!c.aci$paperLease().living();
        ScopedPaperState.aci$shots().removeIf(retire);
        ScopedPaperState.aci$seekers().removeIf(retire);
        ScopedPaperState.aci$fields().removeIf(retire);
        PENDING.entrySet().removeIf(e->{var x=e.getValue().get();return x==null||x.world.getServer()==server&&!x.living();});
    }
    private static void invalidate(Entity who,Predicate<Lease> condition){
        var act=ACTIVE.get();if(act!=null&&condition.test(act))act.revoked=true;
        for(var ref:PENDING.values()){var l=ref.get();if(l!=null&&l.world==who.level()&&condition.test(l))l.revoked=true;}
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread()){
            var who=e.getEntity();invalidate(who,l->l.actor==who||l.foe==who);
        }
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var who=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        invalidate(who,l->l.actor==who&&next!=l.foe||l.foe==who&&next!=l.actor);
    }
}
