package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.earth.steel.SteelMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSteelMagicConfig.SteelThornField;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmarePoisonMagicConfig;
import dev.tensura.aci.mixin.NightmaresMiasmaQueue;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.race.RaceUtils;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import dev.tensura.aci.mixin.NightmaresSteelConfig;
import dev.tensura.aci.mixin.NightmaresSteelQueue;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Adapter for an exact, transient native queue record, not a general AoE caster. */
public final class NightmaresQueuedFields {
    public static final String STEEL="com.github.hvnbael.trnightmare.ability.magic.earth.steel.SteelMagic";
    public static final String SPELL="com.github.hvnbael.trnightmare.ability.magic.earth.steel.SteelThornFieldMagic";
    public static final String POISON="com.github.hvnbael.trnightmare.ability.magic.water.poison.PoisonMagic";
    public static final String MIASMA="com.github.hvnbael.trnightmare.ability.magic.water.poison.MiasmaCloudMagic";
    public static final String SCALE="com.github.hvnbael.trnightmare.ability.magic.water.poison.PoisonDragonScaleMagic";
    public static final String ACID="com.github.hvnbael.trnightmare.ability.magic.water.poison.AcidRainMagic";
    static final ResourceLocation ACID_ID=ResourceLocation.parse("trnightmare:acid_rain");
    static final ResourceLocation SCALE_ID=ResourceLocation.parse("trnightmare:poison_dragon_scale");
    static final ResourceLocation MIASMA_ID=ResourceLocation.parse("trnightmare:miasma_cloud");
    static final ResourceLocation ID=ResourceLocation.parse("trnightmare:steel_thorn_field");
    private static final WeakHashMap<Mob,WeakReference<Commit>> CASTERS=new WeakHashMap<>();
    private static final WeakHashMap<LivingEntity,WeakReference<Commit>> TARGETS=new WeakHashMap<>();
    private static final ThreadLocal<Launch> LAUNCH=new ThreadLocal<>();
    private static final ThreadLocal<Commit> HIT=new ThreadLocal<>();
    private static final ThreadLocal<Commit> POISON_EFFECT=new ThreadLocal<>();
    private static final ThreadLocal<Commit> ACID_EFFECT=new ThreadLocal<>();
    private static final ThreadLocal<Commit> ARMOR_REQUEST=new ThreadLocal<>();
    private static final ThreadLocal<Commit> ARMOR_TICK=new ThreadLocal<>();
    // Field expiry and the last native five-second Corrosion effect are distinct lifetimes.
    private static final Set<Commit> ACID_RESIDUES=new HashSet<>();
    private record Split(Commit field,DamageSource first,DamageSource second){}
    private static final ThreadLocal<Split> SPLIT=new ThreadLocal<>();
    private static final int MAX_PENDING=32;
    private static final ThreadLocal<Payment> PAYMENT=new ThreadLocal<>();
    private record StatusWrite(Commit field,MobEffectInstance effect){}
    private static final ThreadLocal<StatusWrite> STATUS=new ThreadLocal<>();
    private static final ThreadLocal<Set<Commit>> STATUS_OWNERS=new ThreadLocal<>();
    private static final class Profile {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static boolean experimentEnabled(Family family){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&family!=null
            &&(family==Family.ACID?Settings.scopedAcidRain&&VerifiedLanes.pinnedCore()&&ScopedFields.baseVersion():Settings.nativePoisonFields)
            &&!Settings.legacyNativeAdapters&&Profile.EXACT&&StockCastOwnership.pinnedPair();
    }
    private static final class Payment {
        final Combat.FieldInput in; final Family family; final Tuning tuning;
        final int slot; boolean measuring,attempted,paid,revoked; Commit field;
        Payment(Combat.FieldInput in,Family family,Tuning tuning,int slot){
            this.in=in;this.family=family;this.tuning=tuning;this.slot=slot;
        }
        boolean armed(){
            var a=in.actor();var i=in.skill();var slots=TensuraStorages.getAbilityFrom(a);
            return !revoked&&in.owner()==null&&live(family,a,in.target(),i,tuning)
                &&slots!=null&&slots.isAbilityInActivePreset(slot,i.getSkill(),0);
        }
    }
    private static final Set<Commit> ACTIVE=new HashSet<>();
    public enum Family {
        STEEL(ID,SPELL,0,8,6,2.5,1),
        MIASMA(MIASMA_ID,NightmaresQueuedFields.MIASMA,1,10,6,3,1.5),
        SCALE(SCALE_ID,NightmaresQueuedFields.SCALE,0,10,7,3,1.5),
        ACID(ACID_ID,NightmaresQueuedFields.ACID,2,8,12,14,1.5);
        final ResourceLocation id;
        final String type;
        final int kind,maxSeconds;
        final double maxRadius,above,below;
        Family(ResourceLocation id,String type,int kind,int maxSeconds,double maxRadius,double above,double below){
            this.id=id;this.type=type;this.kind=kind;this.maxSeconds=maxSeconds;this.maxRadius=maxRadius;this.above=above;this.below=below;
        }
        boolean poisonQueue(){return this!=STEEL;}
    }
    private record Tuning(int cast,double cost,int cooldown,double aim,double radius,int seconds,float damage,int weakness,int slow,
                          int poisonSeconds,int poisonAmplifier) {
        boolean bounded(Family family){
            return cast>=0&&cast<=100&&cost>0&&cost<=100_000&&cooldown>=0&&cooldown<=1200
                &&aim>0&&aim<=(family==Family.ACID?40:32)&&radius>0&&radius<=family.maxRadius&&seconds>=1&&seconds<=family.maxSeconds
                &&damage>0&&damage<=100&&weakness>=-1&&weakness<=2&&slow>=-1&&slow<=2
                &&(family!=Family.MIASMA||poisonSeconds>=1&&poisonSeconds<=30&&poisonAmplifier>=0&&poisonAmplifier<=3);
        }
        double reach(){return Math.min(24,aim);}
    }
    private static Tuning tuning(Family family){
        Tuning t;
        if(family==Family.STEEL){
            SteelThornField c=NightmaresSteelConfig.aci$config();
            if(c==null)return null;
            t=new Tuning(c.castTicks,c.magiculeCost,c.cooldown,c.aimRange,c.radius,c.durationSeconds,c.damagePerSecond,-1,c.slownessAmplifier,0,0);
        }else if(family==Family.MIASMA){
            var root=NightmarePoisonMagicConfig.get();
            if(root==null||root.MiasmaCloud==null||root.Toxins==null)return null;
            var c=root.MiasmaCloud;var toxin=root.Toxins;
            t=new Tuning(c.castTicks,c.magiculeCost,c.cooldown,c.aimRange,c.radius,c.durationSeconds,c.damagePerSecond,c.weaknessAmplifier,
                -1,toxin.poisonSeconds,toxin.maxPoisonAmplifier);
        }else if(family==Family.ACID){
            var root=NightmarePoisonMagicConfig.get();
            if(root==null||root.AcidRain==null||root.Toxins==null)return null;
            var c=root.AcidRain;
            if(c.armorShredPerSecond!=6||root.Toxins.corrosionSeconds!=5||root.Toxins.corrosionAmplifier!=0)return null;
            t=new Tuning(c.castTicks,c.magiculeCost,c.cooldown,c.aimRange,c.radius,c.durationSeconds,c.damagePerSecond,-1,-1,0,0);
        }else{
            var root=NightmarePoisonMagicConfig.get();
            if(root==null||root.PoisonDragonScale==null)return null;
            var c=root.PoisonDragonScale;
            t=new Tuning(c.castTicks,c.magiculeCost,c.cooldown,c.aimRange,c.radius,c.durationSeconds,c.damagePerSecond,
                c.weaknessAmplifier,c.slownessAmplifier,0,0);
        }
        return t.bounded(family)?t:null;
    }
    private static StandardCast.Profile profile(Family family,int priority){
        return new StandardCast.Profile(AciApi.Role.CONTROL,0,priority,false,false,
            (actor,skill)->{var c=tuning(family);return c==null?0:c.reach();},
            (actor,skill,range)->{var c=tuning(family);return c==null?null:ray(actor,c.aim);},
            (actor,target,skill)->{
                var c=tuning(family);
                return c!=null&&available(actor,target)&&valid(family,actor,target,c);
            },ignored->null);
    }
    private static final StandardCast.Profile STEEL_PROFILE=profile(Family.STEEL,66), MIASMA_PROFILE=profile(Family.MIASMA,65), SCALE_PROFILE=profile(Family.SCALE,64);
    private static Family family(ManasSkillInstance skill){
        if(skill==null)return null;var id=skill.getSkillId(); var f=ID.equals(id)?Family.STEEL:MIASMA_ID.equals(id)?Family.MIASMA:SCALE_ID.equals(id)?Family.SCALE:ACID_ID.equals(id)?Family.ACID:null;
        return f!=null&&f.type.equals(skill.getSkill().getClass().getName())?f:null;
    }
    static List<AciApi.Adapter> get(ManasSkillInstance skill){
        var f=family(skill);
        if(f==null||f==Family.ACID||!NightmaresSupport.matched()||!ScopedFields.baseVersion())return List.of();
        return List.of(f==Family.STEEL?STEEL_PROFILE:f==Family.MIASMA?MIASMA_PROFILE:SCALE_PROFILE);
    }
    private static StandardCast.Profile experimentalProfile(Family f,int priority){
        return new StandardCast.Profile(AciApi.Role.CONTROL,0,priority,false,false,
            (a,i)->24,(a,i,r)->a.getTarget(),(a,t,i)->t==a.getTarget()&&candidate(a,i),ignored->null);
    }
    private static final StandardCast.Profile NATIVE_MIASMA=experimentalProfile(Family.MIASMA,65),
        NATIVE_SCALE=experimentalProfile(Family.SCALE,64),NATIVE_ACID=experimentalProfile(Family.ACID,64);
    static boolean experiment(AciApi.Adapter a){return a==NATIVE_MIASMA||a==NATIVE_SCALE||a==NATIVE_ACID;}
    static boolean tracked(AciApi.Adapter a){return a==STEEL_PROFILE||a==MIASMA_PROFILE||a==SCALE_PROFILE||experiment(a);}
    static AciApi.Adapter experiment(ManasSkillInstance i){
        if(i==null||i.getModes()!=1)return null;
        var f=family(i);
        if(!experimentEnabled(f))return null;
        return f==Family.MIASMA?NATIVE_MIASMA:f==Family.SCALE?NATIVE_SCALE:f==Family.ACID?NATIVE_ACID:null;
    }
    private static boolean pinned(Family f,Tuning c){
        return f==Family.MIASMA&&new Tuning(30,12000,20,32,6,10,18.13F,0,-1,6,3).equals(c)
            ||f==Family.SCALE&&new Tuning(30,16000,25,32,7,10,10.88F,1,0,0,0).equals(c)
            ||f==Family.ACID&&new Tuning(60,52500,60,40,12,8,40F,-1,-1,0,0).equals(c);
    }
    private static boolean live(Family f,Mob a,LivingEntity t,ManasSkillInstance i,Tuning c){
        boolean pair=t instanceof Mob m&&m.getTarget()==a&&(
            (f!=Family.ACID&&a.getClass()==Zombie.class&&t.getClass()==GoblinEntity.class)
             ||((f==Family.SCALE||f==Family.ACID)&&a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class));
        if(!pair||a.getTarget()!=t||experiment(i)==null||family(i)!=f||!pinned(f,c)||!c.equals(tuning(f))
            ||!(a.level() instanceof ServerLevel w)||t.level()!=w||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.isNoAi()||((Mob)t).isNoAi()||a.isBaby()||t.isBaby()||!t.isPickable()||t.isInvulnerable()
            ||a.distanceToSqr(t)>576||Math.abs(a.getY()-t.getY())>1.5||!a.hasLineOfSight(t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)t)||NativeOrigins.changing(a)||DragonForceModes.carrying(a)
            ||f==Family.ACID&&(i.isMastered(a)||RaceUtils.isSpiritual(t)||!(i.getSkill() instanceof AcidHook))
            ||w.getNearestPlayer(a,32)!=null||w.getNearestPlayer(t,32)!=null||!SteelMagic.enemy(a,t)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!i.canInteractSkill(a)
            ||!(i.getSkill() instanceof Magic magic)||magic.getCastingTime(i,a)!=c.cast
            ||magic.getMagiculeCost(a,i,0)!=c.cost||magic.getAuraCost(a,i,0)!=0D)return false;
        var s=SkillAPI.getSkillsFrom(a);
        var box=new AABB(a.getEyePosition(),t.getEyePosition()).inflate(c.radius+1,3,c.radius+1);
        return s!=null&&s.getSkill(f.id).orElse(null)==i&&w.getWorldBorder().isWithinBounds(box)
            &&loaded(w,a.getEyePosition(),t.getEyePosition(),c.radius+1);
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Tuning c){
        var e=TensuraStorages.getExistenceFrom(a);
        if(e==null||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(max)&&max>0&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=c.cost+Math.max(1,max*.1);
    }
    private static boolean noOwnField(Mob a){
        return NightmaresMiasmaQueue.aci$fields().stream().noneMatch(o->!(o instanceof FieldAccess f)||f.aci$caster()==a);
    }
    public interface AcidHook {}
    static boolean acid(AciApi.Adapter a){return a==NATIVE_ACID;}
    static boolean acidReady(Mob a,LivingEntity t,ManasSkillInstance i){
        return t==a.getTarget()&&family(i)==Family.ACID&&candidate(a,i);
    }
    private static net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> corrosion(){
        return TensuraMobEffects.getReference(TensuraMobEffects.CORROSION);
    }
    private static boolean acidAvailable(Family f,LivingEntity t){
        return f!=Family.ACID||ACID_RESIDUES.size()<MAX_PENDING&&!t.hasEffect(corrosion());
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(experiment(i)==null)return false;var f=family(i);var c=tuning(f);var t=a.getTarget();
        return live(f,a,t,i,c)&&budget(a,i,c)&&available(a,t)&&noOwnField(a)&&acidAvailable(f,t);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return ray(a,tuning(family(i)).aim)==t;
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable action){
        if(PAYMENT.get()!=null||!aim(a,t,i))return false;
        var p=new Payment(new Combat.FieldInput(a,t,i,null),family(i),tuning(family(i)),key);
        if(!p.armed()||p.family==Family.ACID&&!ScopedAcidChant.ready(a,t,i,key))return false;
        PAYMENT.set(p);
        try{
            action.run();
            if(!p.paid||p.field==null||p.field.closed||i.getCoolDown(0)!=p.tuning.cooldown||!p.armed())return false;
            p.field.committed=true;
            var owners=STATUS_OWNERS.get();
            if(owners==null){owners=new HashSet<>();STATUS_OWNERS.set(owners);}
            owners.add(p.field);return true;
        }finally{
            if(p.field!=null&&!p.field.committed)p.field.closed=true;
            PAYMENT.remove();
        }
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier actual){
        var p=PAYMENT.get();
        if(p==null||p.in.actor()!=a)return !beforeDebit(a,i,mode)||actual.getAsBoolean();
        if(p.measuring||p.attempted||p.in.skill()!=i||mode!=0||!p.armed()||!budget(p.in.actor(),i,p.tuning)||!acidAvailable(p.family,p.in.target())
            ||!available(p.in.actor(),p.in.target())||!noOwnField(p.in.actor())||ray(p.in.actor(),p.tuning.aim)!=p.in.target())return true;
        var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        p.measuring=true;p.attempted=true;
        try{
            if(actual.getAsBoolean())return true;
            p.paid=TensuraStorages.getExistenceFrom(a)==e&&Math.abs(mp-e.getMagicule()-p.tuning.cost)<1e-5&&ap==e.getAura();
            return !p.paid||!p.armed();
        }finally{p.measuring=false;}
    }
    public static boolean experimentInput(LivingEntity a,ManasSkillInstance i,int mode){
        var p=PAYMENT.get();return p!=null&&p.in.actor()==a&&p.in.skill()==i&&mode==0;
    }
    private static void invalidate(Entity who,java.util.function.Predicate<Combat.FieldInput> test){
        ScopedAcidChant.invalidate(who,test);
        var p=PAYMENT.get();
        if(p!=null&&p.in.actor().level()==who.level()&&test.test(p.in))p.revoked=true;
        for(var c:ACTIVE)if(c.experimental&&c.level==who.level()&&test.test(c.input)){c.closed=true;c.revoked=true;}
        for(var c:ACID_RESIDUES)if(c.level==who.level()&&test.test(c.input))c.revoked=true;
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        var who=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        if(!e.isCanceled()&&who.level() instanceof ServerLevel w&&w.getServer().isSameThread())
            invalidate(who,i->who==i.actor()&&next!=i.target()||who==i.target()&&next!=i.actor());
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var who=e.getEntity();if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())
            invalidate(who,i->who==i.actor()||who==i.target());
    }
    private static boolean available(Mob caster,LivingEntity target){
        return ACTIVE.size()<MAX_PENDING&&vacant(CASTERS.get(caster))&&vacant(TARGETS.get(target));
    }
    private static boolean vacant(WeakReference<Commit> ref){
        var field=ref==null?null:ref.get();
        return field==null||field.closed||field.level.getGameTime()>=field.until;
    }
    private static boolean valid(Family family,Mob actor,LivingEntity target,Tuning c){
        if(!Settings.nightmaresMagic||actor==null||target==null||!(actor.level() instanceof ServerLevel level)
            ||target.level()!=level||!level.getServer().isSameThread()||actor.distanceToSqr(target)>c.reach()*c.reach()
            ||!loaded(level,actor.getEyePosition(),target.getEyePosition(),0))return false;
        return ScopedFields.allowed(family.id,actor,target,c.reach())
            &&SteelMagic.enemy(actor,target);
    }
    private static boolean loaded(ServerLevel level,Vec3 a,Vec3 b,double margin){
        int minX=BlockPos.containing(Math.min(a.x,b.x)-margin,0,0).getX()>>4;
        int maxX=BlockPos.containing(Math.max(a.x,b.x)+margin,0,0).getX()>>4;
        int minZ=BlockPos.containing(0,0,Math.min(a.z,b.z)-margin).getZ()>>4;
        int maxZ=BlockPos.containing(0,0,Math.max(a.z,b.z)+margin).getZ()>>4;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)if(!level.hasChunk(x,z))return false;
        return true;
    }
    private static LivingEntity ray(Mob actor,double range){
        if(!(actor.level() instanceof ServerLevel level))return null;
        var eye=actor.getEyePosition();
        if(!loaded(level,eye,eye.add(actor.getLookAngle().scale(range)),2))return null;
        return ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,actor,range,1.5,true,true,true);
    }
    public static boolean scoped(LivingEntity caster,ManasSkillInstance skill,int mode){
        return Combat.activeQueuedField(caster,skill,mode)!=null;
    }
    public static LivingEntity lockedRay(LivingEntity caster,ManasSkillInstance skill,int mode,double aim){
        var input=Combat.activeQueuedField(caster,skill,mode);
        if(input==null)return null;
        var f=family(skill);
        var c=f==null?null:tuning(f);
        if(experimentInput(caster,skill,mode)){
            var p=PAYMENT.get();
            return p.paid&&p.armed()&&aim==p.tuning.aim&&p.field==null&&ray(p.in.actor(),aim)==p.in.target()?p.in.target():null;
        }
        return c!=null&&aim==c.aim&&available(input.actor(),input.target())&&valid(f,input.actor(),input.target(),c)
            &&Objects.equals(input.owner(),Combat.owner(input.actor()))&&Combat.stillTargets(input.actor(),input.target())
            &&ray(input.actor(),aim)==input.target()?input.target():null;
    }
    public static boolean beforeDebit(LivingEntity caster,ManasSkillInstance skill,int mode){
        var input=Combat.activeQueuedField(caster,skill,mode);
        if(input==null)return true;
        var f=family(skill);
        var c=f==null?null:tuning(f);
        return c!=null&&lockedRay(caster,skill,mode,c.aim)!=null;
    }
    private static boolean inside(Family family,LivingEntity target,Vec3 center,double radius){
        var p=target.position();
        double x=p.x-center.x,z=p.z-center.z,r=radius+target.getBbWidth()*.5;
        return x*x+z*z<=r*r&&p.y<=center.y+family.above&&p.y+target.getBbHeight()>=center.y-family.below;
    }

    private static final class Launch {
        final Commit commit;
        boolean admitted;
        Launch(Commit commit){this.commit=commit;}
    }
    public interface FieldAccess {
        Commit aci$commit();
        void aci$commit(Commit commit);
        default LivingEntity aci$caster(){return null;}
    }
    public static final class Commit {
        private final Combat.FieldInput input;
        private final ServerLevel level;
        private final DamageSource source;
        private final Vec3 center;
        private final Tuning config;
        private final Family family;
        private final long until;
        private final boolean experimental;
        private boolean credited,sounded,closed,committed,revoked;
        private MobEffectInstance poison,weakness,slow;
        private Commit(Combat.FieldInput input,ServerLevel level,DamageSource source,Vec3 center,Tuning config,long until,Family family,boolean experimental){
            this.input=input;this.level=level;this.source=source;this.center=center;this.config=config;this.until=until;this.family=family;this.experimental=experimental;
        }
        public LivingEntity target(){return input.target();}
        public boolean alive(){
            if(closed)return false;
            if(experimental){
                boolean permitted=committed&&!revoked&&authorized();
                boolean ok=permitted&&level.getGameTime()<until;
                if(!permitted)revoked=true;
                if(!ok)closed=true;return ok;
            }
            var actor=input.actor();
            // Fast, no ray on the nine intervening ticks; native removes us on the next pulse.
            boolean good=level.getGameTime()<until&&actor.isAlive()&&input.target().isAlive()&&actor.level()==level
                &&input.target().level()==level&&Settings.nightmaresMagic&&Settings.areaFields&&Settings.enabled;
            if(good&&level.getGameTime()%10==0)good=authorized();
            if(!good)closed=true;
            return good;
        }
        private boolean authorized(){
            var actor=input.actor();
            if(experimental)return live(family,actor,input.target(),input.skill(),config)
                &&loaded(level,center,center,config.radius+1)
                &&(family!=Family.ACID||level.getWorldBorder().isWithinBounds(new AABB(center,center)
                     .inflate(config.radius+1,1.5,config.radius+1).expandTowards(0,14,0)));
            return level.getServer().isSameThread()&&level.hasChunkAt(BlockPos.containing(center))
                &&Objects.equals(input.owner(),Combat.owner(actor))&&config.equals(tuning(family))&&valid(family,actor,input.target(),config)
                &&SkillAPI.getSkillsFrom(actor).getSkill(family.id).orElse(null)==input.skill()&&!input.skill().shouldRemove();
        }
        public boolean allows(LivingEntity target){
            return !closed&&!revoked&&(!experimental||committed)&&target==input.target()&&level.getGameTime()<until&&inside(family,target,center,config.radius)&&authorized();
        }
        public boolean sound(){
            if(sounded||!allows(input.target()))return false;
            sounded=true;return true;
        }
        public boolean damage(LivingEntity target,DamageSource actual,float amount,BooleanSupplier call){
            if(actual!=source||experimental&&amount!=config.damage*.5F||!allows(target))return false;
            var previous=HIT.get();HIT.set(this);
            float hp=target.getHealth();
            double spirit=NightmaresLances.spiritual(target);
            try {
                boolean result=call.getAsBoolean();
                if(target.getHealth()<hp||NightmaresLances.spiritual(target)<spirit||!target.isAlive())credit();
                return result;
            } finally {
                if(previous==null)HIT.remove();else HIT.set(previous);
            }
        }
        public boolean status(LivingEntity target,MobEffectInstance effect,LivingEntity caster){
            if(caster!=input.actor()||effect.getDuration()!=30)return false;
            int expected=effect.is(MobEffects.WEAKNESS)?config.weakness:
                effect.is(MobEffects.MOVEMENT_SLOWDOWN)?config.slow:-1;
            return expected>=0&&effect.getAmplifier()==expected&&allows(target);

        }
        public boolean statusWrite(LivingEntity target,MobEffectInstance effect,LivingEntity caster,BooleanSupplier call){
            return status(target,effect,caster)&&(experimental?effectWrite(target,effect,call):call.getAsBoolean());
        }
        private MobEffectInstance known(MobEffectInstance e){
            return e.is(MobEffects.POISON)?poison:e.is(MobEffects.WEAKNESS)?weakness:slow;
        }
        private void track(MobEffectInstance e,MobEffectInstance v){
            if(e.is(MobEffects.POISON))poison=v;else if(e.is(MobEffects.WEAKNESS))weakness=v;else slow=v;
        }
        private boolean effectWrite(LivingEntity t,MobEffectInstance incoming,BooleanSupplier original){
            var existing=t.getEffect(incoming.getEffect());
            if(!allows(t)||STATUS.get()!=null||existing!=null&&existing!=known(incoming))return false;
            STATUS.set(new StatusWrite(this,incoming));
            try{
                boolean changed=original.getAsBoolean();var current=t.getEffect(incoming.getEffect());
                if(current==incoming||existing!=null&&current==existing&&known(incoming)==existing)track(incoming,current);
                return changed;
            }finally{STATUS.remove();}
        }
        public boolean poison(LivingEntity target,LivingEntity caster,Runnable call){
            if(family!=Family.MIASMA||caster!=input.actor()||!allows(target))return false;
            var old=target.getEffect(MobEffects.POISON);
            if(experimental&&old!=null&&old!=poison)return false;
            int duration=old==null?0:old.getDuration(),amp=old==null?-1:old.getAmplifier();
            // Native refresh retains the larger incoming duration and can upgrade the existing amplifier.
            if(duration<0||duration>config.poisonSeconds*20||amp>config.poisonAmplifier)return false;
            var previous=POISON_EFFECT.get();
            POISON_EFFECT.set(this);
            try{call.run();}
            finally{if(previous==null)POISON_EFFECT.remove();else POISON_EFFECT.set(previous);}
            var current=target.getEffect(MobEffects.POISON);
            if(current!=null&&(current.getDuration()>duration||current.getAmplifier()>amp))credit();
            return true;
        }
        private boolean acidResidue(){
            return family==Family.ACID&&committed&&!revoked&&level.getGameTime()<=until+100&&authorized();
        }
        public void corrode(LivingEntity target,LivingEntity caster,Runnable call){
            if(family!=Family.ACID||caster!=input.actor()||!allows(target)||level.getGameTime()%20!=0
                ||!ScopedNightmareHybridStatus.availablePlain(this,target,corrosion())||ACID_EFFECT.get()!=null)return;
            ACID_EFFECT.set(this);
            try{call.run();}finally{ACID_EFFECT.remove();}
        }
        public void armor(LivingEntity target,int amount,Runnable call){
            if(family!=Family.ACID||amount!=6||!allows(target)||level.getGameTime()%20!=0||ARMOR_REQUEST.get()!=null)return;
            ARMOR_REQUEST.set(this);
            try{call.run();}finally{ARMOR_REQUEST.remove();}
        }
        public void credit(){
            if(!credited){credited=true;Combat.fieldOutcome(input.actor(),input.target(),family.id);}
        }
    }
    /** Verify what the native helper actually constructed before calling the effect API. */
    public static boolean nativePoisonEffect(LivingEntity target,MobEffectInstance effect,
                                             net.minecraft.world.entity.Entity caster,BooleanSupplier call){
        var c=POISON_EFFECT.get();
        if(c==null)return call.getAsBoolean();
        if(c.target()!=target||caster!=c.input.actor()||!effect.is(MobEffects.POISON)
            ||effect.getDuration()<1||effect.getDuration()>c.config.poisonSeconds*20
            ||effect.getAmplifier()<0||effect.getAmplifier()>c.config.poisonAmplifier||!c.allows(target))return false;
        POISON_EFFECT.remove(); // Do not capture unrelated effects triggered by callbacks.
        try{return c.experimental?c.effectWrite(target,effect,call):call.getAsBoolean();}
        finally{POISON_EFFECT.set(c);}
    }
    public static boolean nativeAcidEffect(LivingEntity t,MobEffectInstance status,Entity actor,BooleanSupplier nativeAdd){
        var c=ACID_EFFECT.get();
        if(c==null)return nativeAdd.getAsBoolean();
        if(t!=c.target()||actor!=c.input.actor()||!status.is(corrosion())||!c.allows(t))return false;
        ACID_EFFECT.remove();
        try{
            boolean valid=ScopedNightmareHybridStatus.acidRefresh(c,t,status,c::acidResidue,nativeAdd);
            if(valid){ACID_RESIDUES.add(c);c.credit();}
            return valid;
        }finally{ACID_EFFECT.set(c);}
    }
    public static void nativeAcidArmor(LivingEntity t,int amount,Runnable nativeLoop){
        var owned=ARMOR_REQUEST.get();
        var outer=ARMOR_TICK.get();
        ARMOR_REQUEST.remove();
        if(owned==null)ARMOR_TICK.remove();else ARMOR_TICK.set(owned);
        try{
            if(owned==null||owned.target()==t&&amount==6&&owned.allows(t))nativeLoop.run();
        }finally{
            if(outer==null)ARMOR_TICK.remove();else ARMOR_TICK.set(outer);
            if(owned!=null)ARMOR_REQUEST.set(owned);
        }
    }
    public static boolean nativeAcidWear(ItemStack item,LivingEntity t,int amount,EquipmentSlot slot){
        var c=ARMOR_TICK.get();
        if(c==null)return true;
        if(t!=c.target()||amount!=6||!c.allows(t)||!item.isDamageableItem()||item.isEmpty()||t.getItemBySlot(slot)!=item)return false;
        return slot==EquipmentSlot.HEAD||slot==EquipmentSlot.CHEST||slot==EquipmentSlot.LEGS||slot==EquipmentSlot.FEET;
    }
    static void acidTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        ScopedAcidChant.tick(e.getServer());
        // Revoke at a safe server boundary and keep native unmarked Corrosion unaffected.
        java.util.ArrayList<Commit> expired=new java.util.ArrayList<>();
        for(var c:ACID_RESIDUES)if(c.level.getServer()==e.getServer()&&!c.acidResidue())expired.add(c);
        for(var c:expired)if(ACID_RESIDUES.remove(c))ScopedNightmareHybridStatus.revoke(c);
    }
    public static void foreignEffectMerge(MobEffectInstance current,MobEffectInstance incoming){
        var write=STATUS.get();
        var owners=STATUS_OWNERS.get();if(owners==null)return;
        for(var c:owners)if(current==c.known(incoming)
            &&(write==null||write.field!=c||write.effect!=incoming))c.track(incoming,null);
    }
    public static boolean split(net.minecraft.world.entity.Entity target,DamageSource first,DamageSource second,BooleanSupplier call){
        var c=HIT.get();
        if(c==null||c.family!=Family.STEEL||c.target()!=target||!sourceMatches(first,c)||!sourceMatches(second,c))return call.getAsBoolean();
        if(!c.allows(c.target()))return false;
        var old=SPLIT.get();
        SPLIT.set(new Split(c,first,second));
        try{return call.getAsBoolean();}
        finally{if(old==null)SPLIT.remove();else SPLIT.set(old);}
    }
    public static boolean allowSplitFollowup(net.minecraft.world.entity.Entity target,DamageSource first,DamageSource second){
        var s=SPLIT.get();
        return s==null||s.field.target()!=target||s.first!=first||s.second!=second||s.field.allows(s.field.target());
    }
    public static void retire(Commit commit){
        if(commit==null)return;
        commit.closed=true;ACTIVE.remove(commit);
        var owners=STATUS_OWNERS.get();
        if(owners!=null){owners.remove(commit);if(owners.isEmpty())STATUS_OWNERS.remove();}
    }
    static void serverStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        var server=e.getServer();
        ScopedAcidChant.stop(server);
        var matching=ACID_RESIDUES.stream().filter(c->c.level.getServer()==server).toList();
        for(var c:matching)if(ACID_RESIDUES.remove(c)){c.revoked=true;ScopedNightmareHybridStatus.dropIf(o->o==c);}
        if(ACTIVE.isEmpty())return;
        if(ACTIVE.stream().anyMatch(c->c.family==Family.STEEL))retireServer(server,NightmaresSteelQueue.aci$fields());
        if(ACTIVE.stream().anyMatch(c->c.family.poisonQueue()))retireServer(server,NightmaresMiasmaQueue.aci$fields());
    }
    private static void retireServer(net.minecraft.server.MinecraftServer server,List<?> fields){
        fields.removeIf(field->{
            var c=((FieldAccess)field).aci$commit();
            if(c==null||c.level.getServer()!=server)return false;
            retire(c);return true;
        });
    }
    private static boolean sourceMatches(DamageSource source,Commit c){
        return source.getEntity()==c.input.actor()&&source instanceof TensuraDamageSource td
            &&td.tensura$getAbilityInstance()==c.input.skill()&&td.tensura$getAbilityMode()==0;
    }
    public static boolean launchPoison(int kind,double radius,LivingEntity caster,ManasSkillInstance skill,int mode,ServerLevel level,
                                       DamageSource source,Vec3 center,int duration,Runnable call){
        if(!scoped(caster,skill,mode)){call.run();return true;}
        var f=family(skill);
        return f!=null&&f.poisonQueue()&&launch(f,kind,radius,caster,skill,mode,level,source,center,duration,call);
    }
    public static boolean launch(Family family,int kind,double radius,LivingEntity caster,ManasSkillInstance skill,int mode,ServerLevel level,DamageSource source,
                                 Vec3 center,int duration,Runnable call){
        var input=Combat.activeQueuedField(caster,skill,mode);
        if(input==null){call.run();return true;}
        if(family(skill)!=family||kind!=family.kind||family==Family.ACID&&!experimentInput(caster,skill,mode))return false;
        var c=tuning(family);
        boolean experimental=experimentInput(caster,skill,mode);
        var p=experimental?PAYMENT.get():null;
        if(experimental&&(!p.paid||p.field!=null||!p.armed()||!noOwnField(input.actor())))return false;
        if(c==null||source==null||(family.poisonQueue()&&(radius!=c.radius
             ||!source.is(family==Family.ACID?TensuraDamageTypes.CORROSION:TensuraDamageTypes.POISONOUS_BREATH)))
            ||center==null||caster.level()!=level||duration!=c.seconds*20||LAUNCH.get()!=null
            ||!inside(family,input.target(),center,c.radius)||Math.abs(center.x-input.target().getX())>.001
            ||Math.abs(center.z-input.target().getZ())>.001||!available(input.actor(),input.target())
            ||!(experimental?p.armed():valid(family,input.actor(),input.target(),c)))return false;
        var commit=new Commit(input,level,source,center,c,level.getGameTime()+duration,family,experimental);
        if(!sourceMatches(source,commit)||!commit.authorized())return false;
        var token=new Launch(commit);
        LAUNCH.set(token);
        try{call.run();if(experimental&&token.admitted)p.field=commit;return token.admitted;}
        finally{LAUNCH.remove();}
    }
    public static boolean queue(boolean poisonQueue,int kind,double radius,FieldAccess field,ServerLevel level,LivingEntity caster,DamageSource source,Vec3 center,int duration,
                                BooleanSupplier insert){
        var token=LAUNCH.get();
        if(token==null)return insert.getAsBoolean();
        var c=token.commit;
        if(c.family.poisonQueue()!=poisonQueue)return insert.getAsBoolean();
        if(kind!=c.family.kind||poisonQueue&&radius!=c.config.radius||token.admitted||c.source!=source||c.level!=level||c.input.actor()!=caster||!c.center.equals(center)
            ||ACTIVE.size()>=MAX_PENDING||c.until!=level.getGameTime()+duration||!c.authorized()
            ||c.experimental&&(field.aci$caster()!=caster||!noOwnField(c.input.actor())))return false;
        field.aci$commit(c);
        if(!insert.getAsBoolean())return false;
        token.admitted=true;ACTIVE.add(c);
        var reference=new WeakReference<>(c);
        CASTERS.put(c.input.actor(),reference);TARGETS.put(c.target(),reference);
        return true;
    }
    private NightmaresQueuedFields(){}
}
