package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.battlewill.BattlewillHelper;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Native Nightmare battlewill presses, actual debit path, single authority for synchronous hits/advance. */
public enum ScopedBattlewillStrikes implements AciApi.Adapter {
    AIR("air_palm",ScopedBattlewillStrikes.AIR_CLASS,2500,8,16,14,
        new String[]{"learningAuraCost","auraCost","cooldownSeconds","damageMultiplier","range","width"},
        new double[]{10000,2500,8,3,16,2}),
    BARRAGE("barrage_strike",ScopedBattlewillStrikes.BARRAGE_CLASS,0,10,12,10,
        new String[]{"epAcquirement","learningAuraCost","auraCost","cooldownSeconds","hits","hitsMastered","baseDamageMultiplier","masteredDamageMultiplier","range"},
        new double[]{400000,10000,0,10,4,8,1,2,12});
    public static final String AIR_CLASS="com.github.hvnbael.trnightmare.ability.battlewill.AirPalmSkill",BARRAGE_CLASS="com.github.hvnbael.trnightmare.ability.battlewill.BarrageStrikeSkill";
    public interface Woven {}
    final ResourceLocation id;
    final String clazz;
    final int aura, cooldown;
    final double nativeReach,reach;
    final String[] configKeys;
    final double[] configExpected;
    ScopedBattlewillStrikes(String id,String clazz,int aura,int cooldown,double nativeReach,double reach,String[] keys,double[] expected){
        this.id=ResourceLocation.parse("trnightmare:"+id);this.clazz=clazz;this.aura=aura;this.cooldown=cooldown;
        this.nativeReach=nativeReach;this.reach=reach;configKeys=keys;configExpected=expected;
    }
    private static final class Install{static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private record Fields(Field config,Field[] numbers){}
    private static final ClassValue<Optional<Fields>> CONFIG=new ClassValue<>(){
        @Override protected Optional<Fields> computeValue(Class<?> c){
            for(var r:values())if(r.clazz.equals(c.getName()))try{
                var config=c.getDeclaredField("CONFIG");if(!config.trySetAccessible())return Optional.empty();
                var values=new Field[r.configKeys.length];
                for(int n=0;n<values.length;n++)values[n]=config.getType().getField(r.configKeys[n]);
                return Optional.of(new Fields(config,values));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unsupported){return Optional.empty();}
            return Optional.empty();
        }
    };
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Frame {
        final Mob actor,foe; final ManasSkillInstance skill;
        final ServerLevel world; final ScopedBattlewillStrikes lane; final int key;
        final float hit;
        boolean entered,queried,selected,billing,billed,drained,translated,revoked,skipWrites;
        int writes,hits;
        Frame(Mob a,Mob t,ManasSkillInstance i,ScopedBattlewillStrikes s,int key){
            actor=a;foe=t;skill=i;world=(ServerLevel)a.level();lane=s;this.key=key;
            hit=s==AIR?(float)(a.getAttributeValue(Attributes.ATTACK_DAMAGE)*3D)/2F:(float)a.getAttributeValue(Attributes.ATTACK_DAMAGE);
        }
        boolean armed(){
            var active=TensuraStorages.getAbilityFrom(actor);
            return !revoked&&actor.level()==world&&live(lane,actor,foe,skill)
                &&Combat.authorizesDirectPress(actor,foe,skill,0)&&active!=null&&active.isAbilityInActivePreset(key,skill.getSkill(),0);
        }
    }
    static ScopedBattlewillStrikes adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic||!Settings.nightmareBattlewillStrikes
            ||Settings.legacyNativeAdapters||!Install.EXACT||!StockCastOwnership.pinnedPair()
            ||i==null||i.getModes()!=1||!(i.getSkill() instanceof Woven)||!(i.getSkill() instanceof TensuraSkill))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.clazz.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static boolean config(ScopedBattlewillStrikes r,Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill s)||s.getMagiculeCost(a,i,0)!=0D||s.getAuraCost(a,i,0)!=r.aura)return false;
        try{
            var refs=CONFIG.get(s.getClass()).orElse(null);if(refs==null)return false;
            var config=refs.config.get(null);if(config==null)return false;
            for(int n=0;n<refs.numbers.length;n++)
                if(!(refs.numbers[n].get(config) instanceof Number v)||v.doubleValue()!=r.configExpected[n])return false;
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unsupported){return false;}
    }
    private static boolean live(ScopedBattlewillStrikes r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isNoAi()||t.isNoAi()||a.isBaby()||t.isBaby()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||!a.hasLineOfSight(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||DragonForceModes.carrying(a)
            ||!DragonDashes.floorPose(a)||!DragonDashes.floorPose(t)||!a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()
            ||w.getNearestPlayer(a,40)!=null||w.getNearestPlayer(t,40)!=null||a.distanceToSqr(t)>r.reach*r.reach
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||!config(r,a,i))return false;
        var s=SkillAPI.getSkillsFrom(a);double attack=a.getAttributeValue(Attributes.ATTACK_DAMAGE);
        return s!=null&&s.getSkill(r.id).orElse(null)==i&&Double.isFinite(attack)&&attack>0&&attack<=96;
    }
    private static boolean funded(ScopedBattlewillStrikes r,Mob a,ManasSkillInstance i){
        var s=TensuraStorages.getExistenceFrom(a);var max=EnergyHelper.getMaxAura(a);
        return s!=null&&Double.isFinite(s.getAura())&&Double.isFinite(s.getMagicule())&&Double.isFinite(max)&&max>0
            &&s.getAura()>=r.aura*(r==AIR?2:1)+Math.max(1,max*.1)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);return r!=null&&a.getTarget() instanceof Mob t&&a.distanceToSqr(t)>=4D
            &&live(r,a,t,i)&&funded(r,a,i);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public boolean pressed(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double priority(){return 71;}
    public double range(Mob a,ManasSkillInstance i){return reach;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double advertised){return 0D;}
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static AABB airBox(Mob a){
        var from=a.getEyePosition();return new AABB(from,from.add(a.getLookAngle().scale(16D))).inflate(2D);
    }
    private static Vec3 landing(Mob a,Mob t){
        var look=a.getLookAngle();return new Vec3(t.getX()-look.x*.75D,t.getY(),t.getZ()-look.z*.75D);
    }
    private static boolean floor(ServerLevel w,Mob a,Vec3 at){
        var cell=BlockPos.containing(at.add(0,.01,0));var soil=cell.below();
        var box=a.getBoundingBox().move(at.subtract(a.position()));
        return loaded(w,box.inflate(.05))&&w.getFluidState(cell).isEmpty()&&w.getFluidState(soil).isEmpty()
            &&!w.getBlockState(cell).is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)
            &&!w.getBlockState(soil).is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)
            &&w.getBlockState(soil).isFaceSturdy(w,soil,Direction.UP)
            &&!w.getBlockCollisions(a,box.deflate(.001)).iterator().hasNext();
    }
    private static boolean clearLanding(ServerLevel w,Mob a,Mob t,Vec3 to){
        if(Math.abs(to.y-a.getY())>.10D||!loaded(w,new AABB(a.position(),to).inflate(2)))return false;
        for(int k=1,n=(int)Math.ceil(a.position().distanceTo(to)*2D);k<=n;k++)
            if(!floor(w,a,a.position().lerp(to,k/(double)n)))return false;
        var body=a.getBoundingBox().move(to.subtract(a.position()));
        return floor(w,a,to)&&w.noCollision(a,body)&&!body.intersects(t.getBoundingBox())
            &&w.getEntitiesOfClass(LivingEntity.class,body.inflate(.1),e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    private static boolean geometry(ScopedBattlewillStrikes r,Mob a,Mob t){
        var w=(ServerLevel)a.level();
        if(r==AIR){var box=airBox(a);return loaded(w,box)&&box.intersects(t.getBoundingBox())&&!t.isAlliedTo(a);}
        var eye=a.getEyePosition();return loaded(w,new AABB(eye,eye.add(a.getLookAngle().scale(12))).inflate(1))
            &&BattlewillHelper.getTarget(a,12D)==t&&clearLanding(w,a,t,landing(a,t));
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i)||!(t instanceof Mob foe))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return geometry(adapter(i),a,foe);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier nativeInput){
        if(ACTIVE.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var lane=adapter(i);if(lane==null)return false;
        var f=new Frame(a,foe,i,lane,key);ACTIVE.set(f);
        try{return nativeInput.getAsBoolean()&&f.hits>0&&f.billed&&i.getCoolDown(0)==lane.cooldown;}
        finally{ACTIVE.remove();}
    }
    private static Frame origin(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.actor==a?f:null;}
    public static boolean enter(ScopedBattlewillStrikes r,LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=origin(a);if(f==null)return true;
        return f.lane==r&&f.skill==i&&f.key==key&&mode==0&&!f.entered&&f.armed()&&(f.entered=true);
    }
    public static List<LivingEntity> scan(LivingEntity a,AABB box,Supplier<List<LivingEntity>> nativeQuery){
        var f=origin(a);if(f==null)return nativeQuery.get();
        if(f.lane!=AIR||!f.entered||f.queried||!f.armed()||!box.equals(airBox(f.actor))||!loaded(f.world,box))return List.of();
        f.queried=true;
        for(var e:nativeQuery.get())if(e==f.foe&&f.armed()){f.selected=true;return List.of(f.foe);}
        return List.of();
    }
    public static LivingEntity ray(LivingEntity a,double reach,Supplier<LivingEntity> nativeRay){
        var f=origin(a);if(f==null)return nativeRay.get();
        if(f.lane!=BARRAGE||!f.entered||!f.billed||f.queried||reach!=12D||!f.armed())return null;
        f.queried=true;
        return nativeRay.get()==f.foe&&(f.selected=true)?f.foe:null;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativeFee){
        var f=origin(a);if(f==null)return nativeFee.getAsBoolean();
        if(f.skill!=i||mode!=0||!f.entered||f.billing||f.billed||!f.armed()||!funded(f.lane,f.actor,i)
            ||(f.lane==AIR?!f.selected:!geometry(BARRAGE,f.actor,f.foe)))return true;
        var s=TensuraStorages.getExistenceFrom(a);double aura=s.getAura(),mp=s.getMagicule();
        f.billing=true;
        try{
            if(nativeFee.getAsBoolean())return true;
            f.billed=TensuraStorages.getExistenceFrom(a)==s&&Math.abs(aura-s.getAura()-f.lane.aura)<1e-5&&mp==s.getMagicule();
            return !f.billed||!f.armed();
        } finally{f.billing=false;}
    }
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    public static void boundary(Runnable nativePress){try{nativePress.run();}catch(Declined ignored){}}
    public static boolean extraDrain(LivingEntity a,Entity recipient,double amount,boolean modality,
                                     EnergyHelper.DrainType type,EnergyHelper.GainType gain,BooleanSupplier nativeDrain){
        var f=origin(a);if(f==null)return nativeDrain.getAsBoolean();
        var s=TensuraStorages.getExistenceFrom(a);
        if(f.lane!=AIR||s==null||!f.armed()||!f.billed||!f.selected||f.drained||f.billing||recipient!=null
            ||amount!=2500D||modality||type!=EnergyHelper.DrainType.AURA||gain!=EnergyHelper.GainType.NONE
            ||!Double.isFinite(s.getAura())||s.getAura()<amount)throw new Declined();
        double mp=s.getMagicule(),aura=s.getAura();f.billing=true;
        try{
            boolean result=nativeDrain.getAsBoolean();
            if(TensuraStorages.getExistenceFrom(a)!=s||Math.abs(aura-s.getAura()-amount)>=1e-5||mp!=s.getMagicule())throw new Declined();
            f.drained=true;return result;
        }finally{f.billing=false;}
    }
    public static void move(LivingEntity a,double x,double y,double z,Runnable nativeMove){
        var f=origin(a);if(f==null){nativeMove.run();return;}
        var to=new Vec3(x,y,z);
        if(f.lane!=BARRAGE||!f.selected||!f.billed||f.translated||!f.armed()||!landing(f.actor,f.foe).equals(to)
            ||!clearLanding(f.world,f.actor,f.foe,to))throw new Declined();
        nativeMove.run();f.translated=a.position().distanceToSqr(to)<1e-6D;
        if(!f.translated||!f.armed())throw new Declined();
    }
    private static boolean canStrike(Frame f,LivingEntity t){
        return t==f.foe&&f.selected&&f.billed&&(f.lane==AIR?f.drained:f.translated)&&f.armed();
    }
    public static void frames(LivingEntity a,LivingEntity t,int value,Runnable write){
        var f=origin(a);if(f==null){write.run();return;}
        if(value!=0||t!=f.foe)throw new Declined();
        if(f.skipWrites||!canStrike(f,t)){f.skipWrites=true;return;}
        if(f.writes!=f.hits||f.writes>=(f.lane==AIR?2:4))throw new Declined();
        f.writes++;write.run();
    }
    public static boolean hit(LivingEntity a,LivingEntity t,DamageSource src,float amount,BooleanSupplier original){
        var f=origin(a);if(f==null)return original.getAsBoolean();
        if(t==f.foe&&(f.skipWrites||!canStrike(f,t))){f.skipWrites=true;return false;}
        if(t!=f.foe||src==null||src.getEntity()!=a||!(src instanceof TensuraDamageSource d)||d.tensura$getAbilityInstance()!=f.skill
            ||d.tensura$getAbilityMode()!=0||amount!=f.hit||f.writes!=f.hits+1
            ||(f.lane==AIR?!src.is(f.hits==0?TensuraDamageTypes.WIND_ELEMENTAL:TensuraDamageTypes.GRAVITY_ELEMENTAL):!src.is(DamageTypes.MOB_ATTACK)))
            throw new Declined();
        f.hits++;return original.getAsBoolean();
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        var f=ACTIVE.get();if(f==null||e.isCanceled())return;
        var actor=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        if(actor==f.actor&&next!=f.foe||actor==f.foe&&next!=f.actor)f.revoked=true;
    }
}
