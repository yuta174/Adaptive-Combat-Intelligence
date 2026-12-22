package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.unique.MusicianSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Two synchronous native Musician modes, one paid press and only its original mob recipient. */
public enum ScopedCoreMusician implements AciApi.Adapter {
    BLAST(0,8,50,75,.02F), WAVE(1,5,100,40,.01F);
    public interface Woven {}
    static final ResourceLocation ID=ResourceLocation.parse("tensura:musician");
    private final int mode, size, cost, damage;
    private final float shake;
    ScopedCoreMusician(int mode,int size,int cost,int damage,float shake){
        this.mode=mode;this.size=size;this.cost=cost;this.damage=damage;this.shake=shake;
    }
    private static final class Profile { static final boolean MATCH=OfflinePackProjectileProfile.matches(); }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final ScopedCoreMusician r;final ServerLevel w;
        final int k;final List<AABB> boxes;
        DamageSource contact;
        int virtuosoCancelCooldown;
        boolean entered,tried,paid,picked,struck,accepted,revoked;
        Frame(Mob a,Mob t,ManasSkillInstance i,ScopedCoreMusician r,int k,List<AABB> boxes){
            this.a=a;this.t=t;this.i=i;this.r=r;this.k=k;this.boxes=boxes;w=(ServerLevel)a.level();
        }
    }
    static List<AciApi.Adapter> adapters(ManasSkillInstance i){
        return shape(i)?List.of(BLAST,WAVE):List.of();
    }
    private static boolean shape(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getSkill().getClass()==MusicianSkill.class&&i.getSkill() instanceof Woven
            &&i.getModes()==3&&Settings.enabled&&Settings.verifiedDefaults&&Settings.coreMusician
            &&!Settings.legacyNativeAdapters&&Profile.MATCH&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private boolean config(Mob a,ManasSkillInstance i){
        var c=ConfigRegistry.getConfig(UniqueSkillConfig.class).Musician;
        var s=(MusicianSkill)i.getSkill();
        return c!=null&&c.blastRange==8&&c.blastRangeMastered==12&&c.blastDamage==75&&c.blastDamageMastered==150
            &&c.waveRadius==5&&c.waveDamage==40&&c.waveDamageMastered==75&&c.blastCooldown==1&&c.waveCooldown==1
            &&s.getMagiculeCost(a,i,mode)==cost&&s.getAuraCost(a,i,mode)==0;
    }
    private boolean live(Mob a,Mob t, ManasSkillInstance i){
        if(!shape(i)||(a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldInput(a,t,i))||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||!t.isPickable()||t.isInvulnerable()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isUsingItem()||a.isSleeping()
            ||a.isInLiquid()||t.isInLiquid()||a.isShiftKeyDown()||a.isAlliedTo(t)||t.isAlliedTo(a)
            ||a.getTarget()!=t||t.getTarget()!=a||!a.hasLineOfSight(t)||RaceUtils.isSpiritual(t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||a.distanceToSqr(t)<1D||a.distanceToSqr(t)>size*size||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||i.isToggled()||i.isMastered(a)||!i.canInteractSkill(a)||!config(a,i))return false;
        var holder=SkillAPI.getSkillsFrom(a);
        return holder!=null&&holder.getSkill(ID).orElse(null)==i;
    }
    private boolean ready(Mob a,Mob t,ManasSkillInstance i){
        if(!live(a,t,i)||i.getMastery()<0||!Double.isFinite(i.getMastery())||i.onCoolDown(mode)||!i.canActivateSkill(a,mode)
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        if(!a.getAttributes().hasAttribute(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.ABILITY_MASTERY_GAIN))return false;
        double gain=a.getAttributeValue(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.ABILITY_MASTERY_GAIN);
        if(!Double.isFinite(gain)||gain<0||i.getMastery()+gain>=i.getMaxMastery())return false;
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=cost+Math.max(1,max*.1D);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&(BLAST.ready(a,t,i)||WAVE.ready(a,t,i));
    }
    private static boolean spatial(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private List<AABB> geometry(Mob a,Mob t){
        var w=(ServerLevel)a.level();
        if(this==WAVE){
            var box=a.getBoundingBox().inflate(size);
            return spatial(w,box)&&box.intersects(t.getBoundingBox())?List.of(box):List.of();
        }
        var end=a.position().add(a.getLookAngle().scale(size));
        var start=a.position().add(0,1.6F,0);
        var segment=end.subtract(start);int count=Mth.floor(segment.length());
        if(count<2||count>10||!spatial(w,new AABB(start,end).inflate(4)))return List.of();
        var dir=segment.normalize();var boxes=new ArrayList<AABB>();
        for(int n=1;n<count;n++)boxes.add(new AABB(ObjectSelectionHelper.getBlockPos(start.add(dir.scale(n)))).inflate(2D));
        return boxes.stream().anyMatch(b->b.intersects(t.getBoundingBox()))?List.copyOf(boxes):List.of();
    }
    boolean aim(Mob a,LivingEntity target,ManasSkillInstance i){
        if(!(target instanceof Mob t)||!ready(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return !geometry(a,t).isEmpty();
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return mode;}
    public double priority(){return this==BLAST?62:64;}
    public double range(Mob a,ManasSkillInstance i){return size;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public boolean pressed(){return true;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity target,ManasSkillInstance i){return target instanceof Mob t&&ready(a,t,i);}
    private static boolean slot(Frame f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return slots!=null&&slots.isAbilityInActivePreset(f.k,f.i.getSkill(),f.r.mode);
    }
    private static boolean live(Frame f){
        return !f.revoked&&f.w==f.a.level()&&f.r.live(f.a,f.t,f.i)&&slot(f);
    }
    boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int k,BooleanSupplier original){
        if(ACTIVE.get()!=null||!(target instanceof Mob t)||!aim(a,t,i))return false;
        var boxes=geometry(a,t);if(boxes.isEmpty())return false;
        var f=new Frame(a,t,i,this,k,boxes);if(!slot(f))return false;
        ACTIVE.set(f);
        try{return original.getAsBoolean()&&f.entered&&f.paid&&f.struck&&i.getCoolDown(mode)==(f.virtuosoCancelCooldown==0?1:f.virtuosoCancelCooldown);}
        finally{ACTIVE.remove();if(f.tried)NEXT.put(a,f.w.getGameTime()+24);}
    }
    private static Frame onCaster(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    public static boolean entry(LivingEntity a,ManasSkillInstance i,int key,int m){
        var f=onCaster(a);if(f==null)return true;
        if(f.entered||f.i!=i||f.k!=key||f.r.mode!=m||!live(f)||!f.r.ready(f.a,f.t,i))return false;
        f.entered=true;return true;
    }
    public static boolean payment(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=onCaster(a);if(f==null)return original.getAsBoolean();
        if(!f.entered||f.tried||f.i!=i||f.r.mode!=mode||!live(f)||!f.r.ready(f.a,f.t,i)
            ||f.r.geometry(f.a,f.t).isEmpty())return true;
        var ep=TensuraStorages.getExistenceFrom(a);double before=ep.getMagicule(),aura=ep.getAura();
        f.tried=true;
        if(original.getAsBoolean())return true;
        f.paid=ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(before-ep.getMagicule()-f.r.cost)<1e-6&&ep.getAura()==aura;
        return !f.paid||!live(f);
    }
    private static boolean bounds(AABB a,AABB b){
        return a.minX==b.minX&&a.minY==b.minY&&a.minZ==b.minZ&&a.maxX==b.maxX&&a.maxY==b.maxY&&a.maxZ==b.maxZ;
    }
    public static <T extends LivingEntity> List<T> roster(Level w,Class<T> type,AABB box,Predicate<? super T> filter,
            ManasSkillInstance i,LivingEntity a,int mode,Function<Predicate<? super T>,List<T>> original){
        var f=onCaster(a);if(f==null)return original.apply(filter);
        if(!f.paid||f.picked||f.i!=i||f.r.mode!=mode||f.w!=w||!live(f)||!type.isInstance(f.t)
            ||!box.intersects(f.t.getBoundingBox())||!spatial(f.w,box)||f.boxes.stream().noneMatch(b->bounds(b,box)))return List.of();
        var target=type.cast(f.t);var chosen=original.apply(pick->pick==target&&filter.test(pick));
        f.picked=chosen.size()==1&&chosen.getFirst()==target&&live(f);
        return f.picked?chosen:List.of();
    }
    public static boolean hurt(LivingEntity target,DamageSource source,float n,ManasSkillInstance i,LivingEntity a,int mode,
            BooleanSupplier original){
        var f=onCaster(a);if(f==null)return original.getAsBoolean();
        if(!f.paid||!f.picked||f.struck||target!=f.t||i!=f.i||mode!=f.r.mode||n!=f.r.damage||!live(f)
            ||source.getEntity()!=a||source.getDirectEntity()!=a||!source.is(TensuraDamageTypes.SOUND_BLAST)
            ||!(source instanceof TensuraDamageSource nativeSource)||nativeSource.tensura$getAbilityInstance()!=i||nativeSource.tensura$getAbilityMode()!=mode)return false;
        f.struck=true;
        f.contact=source;
        try{f.accepted=original.getAsBoolean();return f.accepted;}
        finally{f.contact=null;}
    }
    // Sonic Blast alone sets its own native one-second cooldown before contacting the original.
    // Sound Wave sets its cooldown after hurt and is deliberately not admitted here.
    static boolean exactVirtuosoContact(LivingEntity defender,Mob attacker,ManasSkillInstance i,DamageSource d){
        var f=onCaster(attacker);
        return f!=null&&f.r==BLAST&&f.paid&&f.picked&&f.struck&&f.virtuosoCancelCooldown==0
            &&f.t==defender&&f.i==i&&f.contact==d&&live(f);
    }
    static boolean receiveVirtuosoCancel(LivingEntity defender,Mob attacker,ManasSkillInstance i,DamageSource d,int cooldown){
        if(!exactVirtuosoContact(defender,attacker,i,d)||cooldown!=300||i.getCoolDown(0)!=cooldown)return false;
        ACTIVE.get().virtuosoCancelCooldown=cooldown;return true;
    }
    public static boolean camera(LivingEntity target,float strength,int duration,LivingEntity actor,int mode){
        var f=onCaster(actor);
        return f==null||f.t==target&&f.accepted&&strength==f.r.shake&&duration==10&&f.r.mode==mode&&live(f);
    }
    static void target(LivingChangeTargetEvent event){
        var f=ACTIVE.get();if(f!=null&&!event.isCanceled()
            &&(event.getEntity()==f.a&&event.getNewAboutToBeSetTarget()!=f.t||event.getEntity()==f.t&&event.getNewAboutToBeSetTarget()!=f.a))f.revoked=true;
    }
}
