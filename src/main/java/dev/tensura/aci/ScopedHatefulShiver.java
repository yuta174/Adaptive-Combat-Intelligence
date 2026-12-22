package dev.tensura.aci;

import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareWaterMagicConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GreaterDaemonEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Native original windup, pending Shiver row and surviving same-foe Ice Encased. */
public enum ScopedHatefulShiver implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.water.HatefulShiverMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:hateful_shiver");
    private static final int T=80,CD=15,ICE=40;
    private static final float RAW=900F;
    private static final double COST=750000D,RANGE=48D;
    public interface Woven {}
    public interface NativeRow {ServerLevel aci$shiverWorld();LivingEntity aci$shiverTarget();DamageSource aci$shiverSource();
        float aci$shiverRaw();int aci$shiverIce();long aci$shiverLands();}
    private static final class Pin{static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);}
    public static final class Cast {
        final Mob a;final LivingEntity t;final ManasSkillInstance i;final ServerLevel w;final int key,preset;
        final CompoundTag viewTag=new CompoundTag();
        TickingSkill held;AbilitySlot slot;int age=-1,priorIframe;boolean entered,pressed,billed,cooldown,armed,revoked,pendingIframe,writtenIframe,hit,touch;
        Object row;List<?> nativeList;MobEffectInstance applied;
        Cast(Mob a,LivingEntity t,ManasSkillInstance i,int key,int preset){
            this.a=a;this.t=t;this.i=i;this.key=key;this.preset=preset;w=(ServerLevel)a.level();
        }
    }
    private static final class Tick{final MinecraftServer s;Cast row;Tick(MinecraftServer s){this.s=s;}}
    private static final Map<Mob,Cast> HOLDS=new IdentityHashMap<>();
    private static final Map<Object,Cast> SHIVERS=new IdentityHashMap<>();
    private static final ThreadLocal<Cast> PRESS=new ThreadLocal<>(),BODY=new ThreadLocal<>(),HURT=new ThreadLocal<>();
    private static final ThreadLocal<Tick> TICK=new ThreadLocal<>();
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    static ScopedHatefulShiver adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedHatefulShiver
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Magic&&i.getSkill() instanceof Woven&&TYPE.equals(i.getSkill().getClass().getName())?INPUT:null;
    }
    private static boolean resident(LivingEntity e,ServerLevel w){
        return e instanceof Mob mob&&e.isAlive()&&!e.isRemoved()&&e.level()==w&&w.getEntity(e.getId())==e&&w.getEntity(e.getUUID())==e
            &&w.hasChunkAt(e.blockPosition())&&!e.isBaby()&&!e.isInvulnerable()&&!e.isInLiquid()&&!e.isVehicle()&&!e.isPassenger()
            &&!NativeOrigins.changing(mob)&&NativeOwnership.confirmedUnowned(e)&&!SerpentLance.summoned(mob)
            &&w.getNearestPlayer(e,48D)==null;
    }
    private static boolean pair(Cast f){
        if(f.revoked||adapter(f.i)!=INPUT||!f.w.getServer().isSameThread()||!resident(f.a,f.w)||!resident(f.t,f.w)
            ||f.a.getClass()!=GreaterDaemonEntity.class||f.t.getClass()!=Warden.class||!((Mob)f.t).canAttack(f.a)||!f.a.canAttack(f.t)
            ||f.a.getTarget()!=f.t||((Mob)f.t).getTarget()!=f.a||f.a.distanceToSqr(f.t)>RANGE*RANGE
            ||!NativeOwnership.singleOwnerLane(f.a,f.t,null)||StockCastOwnership.blocksAci(f.a)||Combat.operatorDisabled(f.a)
            ||f.a.isNoAi()||((Mob)f.t).isNoAi()||f.a.hasInfiniteMaterials()||f.a.isSleeping()||f.a.isUsingItem()
            ||f.i.isTemporarySkill()||f.i.isSubInstance()||f.i.shouldRemove()||f.i.isToggled()||!f.i.canInteractSkill(f.a)
            ||!Double.isFinite(f.i.getMastery())||f.i.getMastery()<0D||f.t.getAbsorptionAmount()!=0F||!ScopedNuclearProtection.clear(f.t))return false;
        var s=SkillAPI.getSkillsFrom(f.a);return s!=null&&s.getSkill(ID).orElse(null)==f.i;
    }
    private static boolean profile(Cast f){
        var cfg=ConfigRegistry.getConfig(NightmareWaterMagicConfig.class);if(cfg==null||cfg.HatefulShiver==null)return false;
        var c=cfg.HatefulShiver;var m=(Magic)f.i.getSkill();
        return c.castTime*20==T&&c.magiculeCost==COST&&c.spellRadius==RANGE&&c.damage==RAW&&c.encaseSeconds*20==ICE
            &&c.cooldown==CD&&m.getCastingTime(f.i,f.a)==T&&m.getAuraCost(f.a,f.i,0)==0D&&m.getMagiculeCost(f.a,f.i,0)==COST;
    }
    private static boolean clear(Cast f){
        var from=f.a.getEyePosition();var to=f.t.getBoundingBox().getCenter();var box=new AABB(from,to).inflate(2);
        return finite(from)&&finite(to)&&box.minY>=f.w.getMinBuildHeight()&&box.maxY<f.w.getMaxBuildHeight()
            &&f.w.getWorldBorder().isWithinBounds(box)&&f.w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
                BlockPos.containing(box.maxX,box.maxY,box.maxZ))
            &&f.w.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,f.a)).getType()==HitResult.Type.MISS
            &&f.w.getEntitiesOfClass(LivingEntity.class,box,e->e!=f.a&&e!=f.t&&e.isAlive()).isEmpty();
    }
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean health(Cast f){return Float.isFinite(f.t.getHealth())&&f.t.getHealth()>RAW+20F;}
    private static boolean funded(Cast f){
        var ep=TensuraStorages.getExistenceFrom(f.a);double max=EnergyHelper.getMaxMagicule(f.a);
        return ep!=null&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())&&Double.isFinite(max)
            &&ep.getMagicule()>=(f.billed?0D:COST)+Math.max(1D,max*.1D)&&ep.getAura()>=0D;
    }
    private static boolean ready(Cast f){
        return pair(f)&&profile(f)&&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0)&&funded(f)&&health(f)&&clear(f)
            &&!f.t.hasEffect(NightmareMobEffects.ICE_ENCASED);
    }
    private static Cast draft(Mob a,LivingEntity t,ManasSkillInstance i,int key){
        if(t==null||adapter(i)==null||!(a.level() instanceof ServerLevel))return null;
        var s=TensuraStorages.getAbilityFrom(a);return s==null?null:new Cast(a,t,i,key,s.getActivePreset());
    }
    static boolean candidate(Mob a,ManasSkillInstance i){var f=draft(a,a.getTarget(),i,-1);return f!=null&&!HOLDS.containsKey(a)&&ready(f);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){var f=HOLDS.get(a);if(f==null)f=draft(a,t,i,-1);return f!=null&&f.t==t&&f.i==i&&ready(f);}
    public int mode(){return 0;} public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int castTicks(Mob a,ManasSkillInstance i){return T;} public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public double priority(){return 75;}public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Cast f,boolean capture){
        var v=TensuraStorages.getAbilityFrom(f.a);if(v==null||v.getActivePreset()!=f.preset)return false;
        var l=v.getAbilitySlots(f.preset);if(f.key<0||f.key>=l.size())return false;
        if(capture)f.slot=l.get(f.key);
        return f.slot!=null&&l.get(f.key)==f.slot&&v.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        var f=draft(a,t,i,key);var storage=SkillAPI.getSkillsFrom(a);
        if(f==null||storage==null||!storage.getHeldSkills().isEmpty()||PRESS.get()!=null||HOLDS.containsKey(a)
            ||HOLDS.size()+SHIVERS.size()>=12||!slot(f,true)||!ready(f))return false;
        PRESS.set(f);
        try{
            if(!stock.getAsBoolean()||!f.entered||!f.pressed||f.held==null||!ready(f)||!slot(f,false)
                ||storage.getHeldSkills().stream().noneMatch(h->h==f.held))return false;
            HOLDS.put(a,f);return true;
        }catch(Decline veto){return false;}
        finally{PRESS.remove();if(!HOLDS.containsKey(a)&&f.held!=null)storage.getHeldSkills().removeIf(h->h==f.held);}
    }
    public static boolean starting(LivingEntity a){var f=PRESS.get();return f!=null&&f.a==a;}
    public static boolean storage(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=PRESS.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(f.entered||i!=f.i||mode!=0||key!=f.key||!ready(f)||!slot(f,false))return false;
        f.entered=true;return stock.getAsBoolean();
    }
    public static void nativePress(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=PRESS.get();if(f==null||a!=f.a){stock.run();return;}
        if(!f.entered||f.pressed||i!=f.i||key!=f.key||mode!=0||!ready(f)||!slot(f,false))throw new Decline();
        f.pressed=true;stock.run();
    }
    public static void enroll(LivingEntity a,ManasSkill skill,int key,int mode,Runnable stock){
        var f=PRESS.get();if(f==null||a!=f.a){stock.run();return;}
        var storage=SkillAPI.getSkillsFrom(a);
        if(!f.pressed||f.held!=null||storage==null||skill!=f.i.getSkill()||key!=f.key||mode!=0
            ||!storage.getHeldSkills().isEmpty()||!ready(f)||!slot(f,false))throw new Decline();
        stock.run();
        if(storage.getHeldSkills().size()!=1)throw new Decline();
        var h=storage.getHeldSkills().getFirst();
        if(!h.matches(skill,mode,key)||h.getDuration()!=0)throw new Decline();
        f.held=h;
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill h,int key,BooleanSupplier stock){
        var f=HOLDS.get(a);var storage=SkillAPI.getSkillsFrom(a);int age=h.getDuration();
        if(f==null||f.i!=i||f.t!=t||h!=f.held||key!=f.key||storage==null||h.getMode()!=0||h.getKeyNumber()!=key
            ||storage.getHeldSkills().stream().noneMatch(v->v==h)||!slot(f,true)||!ready(f)||BODY.get()!=null
            ||age<0||age>T+1||(f.age==-1?age>1:age!=f.age+1))return false;
        f.age=age;BODY.set(f);
        try{
            boolean keep=stock.getAsBoolean();
            if(age<=T)return keep&&pair(f)&&slot(f,false)&&!f.billed&&f.row==null;
            f.armed=!keep&&f.billed&&f.row!=null&&f.cooldown&&pair(f)&&slot(f,false);return false;
        }catch(Decline no){return false;}finally{BODY.remove();}
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=HOLDS.get(a);if(f==null||f.i!=i)return;
        HOLDS.remove(a,f);if(!f.armed)cancel(f);
    }
    private static void cancel(Cast f){
        f.revoked=true;
        if(f.row!=null&&SHIVERS.remove(f.row,f)&&f.nativeList!=null)f.nativeList.removeIf(r->r==f.row);
    }
    public static CompoundTag cueTag(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var f=BODY.get();return f!=null&&f.i==i?f.viewTag:stock.get();
    }
    public static boolean cue(LivingEntity a,ManasSkillInstance i){var f=BODY.get();return f==null||a!=f.a||i!=f.i;}
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=BODY.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(f.age!=T+1||f.billed||f.i!=i||mode!=0||!slot(f,false)||!ready(f))return true;
        // Same native picker and its true Mob fallback, checked before the stock debit and row insertion.
        var t=ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,RANGE,1.5D,true,true,true);
        if(t!=null&&t!=f.t||t==null&&f.a.getTarget()!=f.t)return true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        if(stock.getAsBoolean())return true;
        if(TensuraStorages.getExistenceFrom(a)!=ep||ep.getMagicule()!=mp-COST||ep.getAura()!=ap||!pair(f)||!slot(f,false))throw new Decline();
        f.billed=true;return false;
    }
    private static boolean source(Cast f,DamageSource s){
        return s!=null&&s.is(TensuraDamageTypes.ICE_ELEMENTAL)&&s.getEntity()==f.a&&s.getDirectEntity()==f.a
            &&s instanceof TensuraDamageSource d&&d.tensura$getAbilityInstance()==f.i&&d.tensura$getAbilityMode()==0;
    }
    public static boolean queue(List<?> list,Object row,ServerLevel w,LivingEntity a,ManasSkillInstance i,LivingEntity target,int mode,BooleanSupplier stock){
        var f=BODY.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(!f.billed||f.age!=T+1||f.row!=null||w!=f.w||i!=f.i||target!=f.t||mode!=0||!ready(f)||!slot(f,false)
            ||!(row instanceof NativeRow n)||n.aci$shiverWorld()!=w||n.aci$shiverTarget()!=f.t||!source(f,n.aci$shiverSource())
            ||n.aci$shiverRaw()!=RAW||n.aci$shiverIce()!=ICE)throw new Decline();
        var from=a.getEyePosition().add(a.getLookAngle().scale(1.2D)).add(0,-.3D,0);
        var end=f.t.getBoundingBox().getCenter();
        if(!finite(from)||!finite(end)||n.aci$shiverLands()!=w.getGameTime()+Mth.clamp(Mth.ceil(from.distanceTo(end)/1.6D),6,40)+6)throw new Decline();
        if(!stock.getAsBoolean()||list.stream().noneMatch(x->x==row))throw new Decline();
        f.row=row;f.nativeList=list;SHIVERS.put(row,f);return true;
    }
    public static boolean output(LivingEntity a,ManasSkillInstance i){var f=BODY.get();return f==null||a!=f.a||i!=f.i||f.billed&&f.row!=null&&slot(f,false);}
    public static void cooldown(ManasSkillInstance i,int cd,int mode,Runnable stock){
        var f=BODY.get();if(f==null||i!=f.i){stock.run();return;}
        if(!output(f.a,i)||f.cooldown||cd!=CD||mode!=0||!pair(f)||i.onCoolDown(0))return;
        stock.run();f.cooldown=i.getCoolDown(0)==CD;
    }
    public static void tickRows(MinecraftServer s,Runnable stock){
        var prev=TICK.get();TICK.set(new Tick(s));
        try{stock.run();}finally{
            if(prev==null)TICK.remove();else TICK.set(prev);
            for(var f:List.copyOf(SHIVERS.values()))if(f.w.getServer()==s){
                if(f.nativeList.stream().noneMatch(q->q==f.row)){SHIVERS.remove(f.row,f);continue;}
                if(!f.armed||!pair(f)||!profile(f)||!clear(f)||f.w.getGameTime()>((NativeRow)f.row).aci$shiverLands()+1)cancel(f);
            }
        }
    }
    public static Object observe(Object row){var t=TICK.get();if(t!=null)t.row=SHIVERS.get(row);return row;}
    private static Cast at(LivingEntity target){
        var t=TICK.get();var f=t==null?null:t.row;return f!=null&&f.t==target?f:null;
    }
    private static boolean late(Cast f,DamageSource d){
        return f.armed&&SHIVERS.get(f.row)==f&&source(f,d)&&((NativeRow)f.row).aci$shiverSource()==d
            &&f.w.getGameTime()==((NativeRow)f.row).aci$shiverLands()&&pair(f)&&clear(f);
    }
    public static void iframeOffer(LivingEntity t,int n,Runnable stock){
        var f=at(t);if(f==null){stock.run();return;}
        if(n==0&&late(f,((NativeRow)f.row).aci$shiverSource())&&health(f)&&!f.hit&&!f.pendingIframe){
            f.priorIframe=t.invulnerableTime;f.pendingIframe=true;
        }
    }
    public static boolean damage(LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var f=at(t);if(f==null)return stock.getAsBoolean();
        if(!f.pendingIframe||f.hit||amount!=RAW||HURT.get()!=null||!late(f,d)||!health(f))return false;
        f.hit=true;HURT.set(f);
        try{return ScopedNativePegasusContactFrame.externalNonlethal(t,d,f.a,amount,()->late(f,d),stock);}
        finally{HURT.remove();}
    }
    public static int iframe(LivingEntity t,DamageSource d,IntSupplier stock){
        var f=HURT.get();if(f==null||f.t!=t||((NativeRow)f.row).aci$shiverSource()!=d)return stock.getAsInt();
        if(!f.writtenIframe&&f.pendingIframe&&late(f,d)&&t.invulnerableTime==f.priorIframe&&health(f)){
            t.invulnerableTime=0;f.writtenIframe=true; // the provider's captured zero at its real later native comparison
        }
        return stock.getAsInt();
    }
    public static boolean commit(LivingEntity t,DamageSource d){
        var f=HURT.get();return f==null||f.t!=t||((NativeRow)f.row).aci$shiverSource()!=d||f.writtenIframe&&late(f,d);
    }
    public static boolean blocked(LivingEntity t,DamageSource d){
        var f=HURT.get();return f!=null&&f.t==t&&((NativeRow)f.row).aci$shiverSource()==d;
    }
    static boolean ownIce(Object token,MobEffectInstance e){return token instanceof Cast&&e!=null&&e.is(NightmareMobEffects.ICE_ENCASED);}
    public static boolean encase(LivingEntity t,MobEffectInstance e,BooleanSupplier stock){
        var f=at(t);if(f==null)return stock.getAsBoolean();
        if(!f.hit||f.touch||!late(f,((NativeRow)f.row).aci$shiverSource())||e==null||!e.is(NightmareMobEffects.ICE_ENCASED)
            ||e.getDuration()!=ICE||e.getAmplifier()!=0||e.isAmbient()||e.isVisible()||e.showIcon()
            ||!(e instanceof TensuraMobEffectInstance source)||source.tensura$getSource()!=null||source.tensura$getSourceAbility()!=null||t.hasEffect(e.getEffect()))return false;
        f.touch=true;f.applied=e;
        return ScopedNativeFrost.install(f,f.a,f.t,t,e,null,ICE,false,()->pair(f)
            &&(TICK.get()==null||TICK.get().row!=f||late(f,((NativeRow)f.row).aci$shiverSource())),stock);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(HOLDS.values()))if(f.a==e.getEntity()||f.t==e.getEntity())f.revoked=true;
        for(var f:List.copyOf(SHIVERS.values()))if(f.a==e.getEntity()||f.t==e.getEntity())f.revoked=true;
    }
    static void stopped(ServerStoppedEvent e){
        HOLDS.values().removeIf(f->f.w.getServer()==e.getServer());
        for(var f:List.copyOf(SHIVERS.values()))if(f.w.getServer()==e.getServer())cancel(f);
    }
}
