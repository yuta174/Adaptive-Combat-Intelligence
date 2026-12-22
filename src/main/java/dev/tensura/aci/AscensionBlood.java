package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Skeleton;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Optional exact Ascension provider. Native effects and resource callbacks remain unchanged. */
public final class AscensionBlood {
    private static final String PREFIX="com.simplygray.tensuraaddon.";
    private static final String ENTITY=PREFIX+"entity.BloodSpellEntity";
    private static final String MARK="tensura_aci_blood_effect";
    private static final double TARGET_RANGE=16, NATIVE_RAY=30;
    private enum Spell {
        TENDRIL("blood_tendril","BloodTendrilMagic",20),
        CURDLE("blood_curdle","BloodCurdleMagic",48),
        WAVE("blood_wave","BloodWaveMagic",22),ZONE("blood_zone","BloodZoneMagic",201);
        final String id,type;
        final int lifetimeLimit;
        Spell(String id,String type,int ticks){this.id="ascension:"+id;this.type=PREFIX+"magic."+type;this.lifetimeLimit=ticks;}
        boolean area(){return this==WAVE||this==ZONE;}
        double range(){return this==WAVE?9:this==ZONE?5:TARGET_RANGE;}
        int windup(){return this==WAVE?20:this==ZONE?40:-1;}
        double baseDamage(){return this==WAVE?40:6;}
        double areaCost(){return this==WAVE?1000:4000;}
        int areaCooldown(){return this==WAVE?6:30;}
        final AciApi.Adapter adapter=new StandardCast.Profile(AciApi.Role.DAMAGE,0,68,false,false,
            (actor,skill)->range(),(actor,skill,range)->area()?actor.getTarget():nativeRay(actor),
            (actor,target,skill)->target instanceof Mob foe && candidate(actor,skill) && liveTarget(actor,foe),
            target->null);
    }
    private static final class Provider {
        static final Access ACCESS=resolve();
    }
    private record Access(Method owner,Method target,Method kind,Method size,Method size2,Method element,Field[] damage,Field[] cooldown){}
    private static final class Input {
        final Mob actor,target;final ManasSkillInstance skill;final Spell spell;final int slot;
        boolean attempting,paid,spawned;
        Input(Mob actor,Mob target,ManasSkillInstance skill,Spell spell,int slot){this.actor=actor;this.target=target;this.skill=skill;this.spell=spell;this.slot=slot;}
    }
    private record Effect(WeakReference<Mob> actor,WeakReference<Mob> target,
                          WeakReference<ManasSkillInstance> skill,Spell spell,Vec3 origin,float yaw){}
    private static final ThreadLocal<Input> RELEASING=new ThreadLocal<>();
    private static final Map<Entity,Effect> TRACKED=new WeakHashMap<>();
    private static final Map<Mob,Long> RETRY_AREA=new WeakHashMap<>();
    private static final Map<Mob,WeakReference<Entity>> OWN_EFFECT=new WeakHashMap<>();

    private static Access resolve(){
        try {
            if(!NightmareDiscovery.hasDigest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6"))return null;
            var loader=AscensionBlood.class.getClassLoader();
            var e=Class.forName(ENTITY,false,loader);
            var blood=Class.forName(PREFIX+"util.BloodElement",false,loader);
            var config=Class.forName(PREFIX+"AddonSkillConfig",false,loader);
            var damage=new Field[Spell.values().length];
            var cooldown=new Field[damage.length];
            for(var s:Spell.values()){
                damage[s.ordinal()]=config.getField("BLOOD_"+s.name()+"_DAMAGE");
                cooldown[s.ordinal()]=config.getField("BLOOD_"+s.name()+"_COOLDOWN");
            }
            return new Access(e.getMethod("owner"),e.getMethod("target"),e.getMethod("kind"),e.getMethod("size"),e.getMethod("size2"),
                blood.getMethod("get"),damage,cooldown);
        }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return null;}
    }
    static boolean matches(String id,String type,int modes){
        return shape(id,type,modes)!=null;
    }
    private static Spell shape(String id,String type,int modes){
        if(modes!=1)return null;
        for(var s:Spell.values())if(s.id.equals(id)&&s.type.equals(type))return s;
        return null;
    }
    private static Spell spell(ManasSkillInstance i){
        return i!=null&&i.getSkillId()!=null&&i.getSkill() instanceof SpiritualMagic
            ?shape(i.getSkillId().toString(),i.getSkill().getClass().getName(),i.getModes()):null;
    }
    private static boolean enabled(Spell s){
        return s!=null&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&(s.area()?Settings.scopedAscensionBloodAreas:Settings.ascensionBlood);
    }
    static AciApi.Adapter adapter(ManasSkillInstance i){
        var s=spell(i);
        return enabled(s)&&Provider.ACCESS!=null?s.adapter:null;
    }
    static boolean routed(AciApi.Adapter a){
        return a==Spell.TENDRIL.adapter||a==Spell.CURDLE.adapter||observed(a);
    }
    static boolean observed(AciApi.Adapter a){return a==Spell.WAVE.adapter||a==Spell.ZONE.adapter;}
    static LivingEntity nativeRay(Mob actor){
        return ObjectSelectionHelper.getTargetingEntity(actor,NATIVE_RAY,false);
    }
    private static boolean actorScope(Mob actor,Spell s){
        return enabled(s) && actor.getClass()==Zombie.class && !actor.isBaby() && !actor.isPassenger()
            && !actor.isVehicle() && !actor.isSleeping() && !actor.isUsingItem() && !actor.isNoAi()
            && Combat.owner(actor)==null && OfflinePackProjectileProfile.matches();
    }
    private static boolean liveTarget(Mob actor,Mob foe){
        return Combat.ordinaryMovementMob(foe) && Combat.owner(foe)==null
            && actor.distanceToSqr(foe)<=TARGET_RANGE*TARGET_RANGE
            && Combat.eligibleBaseDelayedAttack(actor,foe) && Combat.stillTargets(actor,foe)
            && NativeOwnership.singleOwnerLane(actor,foe,null);
    }
    private static boolean learned(Mob actor,ManasSkillInstance i){
        var store=SkillAPI.getSkillsFrom(actor);
        return !i.shouldRemove() && !i.isTemporarySkill() && !i.isToggled() && i.getMastery()>=0
            && store!=null && store.getSkill(i.getSkillId()).orElse(null)==i;
    }
    static boolean bounded(double damage,int cooldown){
        return Double.isFinite(damage) && damage>0 && damage<=128 && cooldown>0;
    }
    static boolean candidate(Mob actor,ManasSkillInstance i){
        var s=spell(i);
        if(!actorScope(actor,s)||!(Combat.currentHostile(actor) instanceof Mob foe)||!liveTarget(actor,foe)
            ||s.area()&&!areaReady(actor,foe,i,s))return false;
        var a=Provider.ACCESS;
        if (s==null || a==null || !learned(actor,i) || i.isMastered(actor))return false;
        var active=OWN_EFFECT.get(actor);
        Entity current=active==null?null:active.get();
        if(current!=null&&!current.isRemoved())return false;
        try{
            var magic=(SpiritualMagic)i.getSkill();
            var data=TensuraStorages.getSpiritFrom(actor);
            var element=(Element)a.element.invoke(null);
            var level=data==null||element==null?null:data.getSpiritLevel(element);
            if(level==null||level.compareTo(magic.getLevel())<0)return false;
            var damage=(ModConfigSpec.DoubleValue)a.damage[s.ordinal()].get(null);
            var cooldown=(ModConfigSpec.IntValue)a.cooldown[s.ordinal()].get(null);
            var cost=magic.getMagiculeCost(actor,i,0);
            return s.area()?magic.getCastingTime(i,actor)==s.windup()&&cost==s.areaCost()&&magic.getAuraCost(actor,i,0)==0
                &&damage.get()==s.baseDamage()&&cooldown.get()==s.areaCooldown()
                :Double.isFinite(cost)&&cost>0&&bounded(damage.get(),cooldown.get());
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    static void release(Mob actor,LivingEntity victim,ManasSkillInstance i,Runnable original){
        if(RELEASING.get()!=null || !(victim instanceof Mob foe) || !candidate(actor,i)
                || !liveTarget(actor,foe) || nativeRay(actor)!=foe)return;
        RELEASING.set(new Input(actor,foe,i,spell(i),-1));
        try{original.run();}
        finally{RELEASING.remove();}
    }
    private static boolean validEntity(Access a,Entity e,Mob actor,Mob target,Spell spell) throws ReflectiveOperationException {
        if(a.owner.invoke(e)!=actor||a.target.invoke(e)!=(spell.area()?null:target)
            ||!(a.kind.invoke(e) instanceof Enum<?> kind)||!kind.name().equals(spell.name()))return false;
        if(!spell.area())return spell!=Spell.TENDRIL||Float.valueOf(1f).equals(a.size.invoke(e));
        float size=(Float)a.size.invoke(e),second=(Float)a.size2.invoke(e);
        return spell==Spell.WAVE?size>=12&&size<=18&&second>=4&&second<=6:size>=6&&size<=8&&second>=160&&second<=200;
    }
    static void join(EntityJoinLevelEvent event){
        var e=event.getEntity();
        if(!(e.level() instanceof ServerLevel)||!e.getClass().getName().equals(ENTITY))return;
        if(e.getPersistentData().getBoolean(MARK)){event.setCanceled(true);return;}
        var input=RELEASING.get();
        if(input==null)return;
        var a=Provider.ACCESS;
        try{
            if(a==null){event.setCanceled(true);return;}
            if(a.owner.invoke(e)!=input.actor)return;
            var previous=OWN_EFFECT.get(input.actor);
            Entity current=previous==null?null:previous.get();
            if(current!=null && !current.isRemoved()
                    ||input.spell.area()&&(!input.paid||!areaValid(input.actor,input.target,input.skill,input.spell)||!areaSlot(input))
                    || !liveTarget(input.actor,input.target)
                    || !validEntity(a,e,input.actor,input.target,input.spell)){
                event.setCanceled(true);return;
            }
            e.getPersistentData().putBoolean(MARK,true);
            TRACKED.put(e,new Effect(new WeakReference<>(input.actor),new WeakReference<>(input.target),
                new WeakReference<>(input.skill),input.spell,e.position(),e.getYRot()));
            OWN_EFFECT.put(input.actor,new WeakReference<>(e));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){event.setCanceled(true);}
    }
    static void tick(EntityTickEvent.Pre event){
        var e=event.getEntity();
        if(!e.getClass().getName().equals(ENTITY) || !(e.level() instanceof ServerLevel level)
                || !e.getPersistentData().getBoolean(MARK))return;
        var effect=TRACKED.get(e);
        if(effect!=null && enabled(effect.spell)){
            var actor=effect.actor.get();
            var foe=effect.target.get();
            var skill=effect.skill.get();
            try {
                var a=Provider.ACCESS;
                if(a!=null && actor!=null && foe!=null && skill!=null && e.tickCount<effect.spell.lifetimeLimit
                        && level.getEntity(actor.getUUID())==actor && level.getEntity(foe.getUUID())==foe
                        && actorScope(actor,effect.spell)&&liveTarget(actor,foe)&&learned(actor,skill)
                        &&(!effect.spell.area()||areaValid(actor,foe,skill,effect.spell)&&areaBody(e,effect,actor))
                        && validEntity(a,e,actor,foe,effect.spell))return;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){/* Fail closed. */}
        }
        TRACKED.remove(e);
        e.discard();
        event.setCanceled(true);
    }
    private static boolean areaValid(Mob a,Mob t,ManasSkillInstance i,Spell s){
        if(!s.area()||!actorScope(a,s)||t.getClass()!=Skeleton.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||t.level()!=w
            ||!a.isAlive()||!t.isAlive()||a.getTarget()!=t||t.getTarget()!=a||t.isBaby()||t.isPassenger()||t.isVehicle()
            ||t.isInvulnerable()||t.isNoAi()||!a.hasLineOfSight(t)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.isSubInstance()||i.isMastered(a)||!learned(a,i)||!i.canInteractSkill(a)||!liveTarget(a,t)
            ||a.distanceToSqr(t)>Math.pow(s.range()+2,2)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null)return false;
        return bounds(w,a.position(),s==Spell.WAVE?22:10)&&bounds(w,t.position(),4);
    }
    private static boolean areaReady(Mob a,Mob t,ManasSkillInstance i,Spell s){
        if(!areaValid(a,t,i,s)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||a.distanceToSqr(t)>s.range()*s.range()
            ||a.level().getGameTime()<RETRY_AREA.getOrDefault(a,0L))return false;
        if(s==Spell.WAVE&&(!a.onGround()||!t.onGround()||a.distanceToSqr(t)<9||Math.abs(a.getY()-t.getY())>1.5))return false;
        if(s==Spell.ZONE&&a.getHealth()>=a.getMaxHealth()*.9f)return false;
        var ep=TensuraStorages.getExistenceFrom(a);var max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&ep.getMagicule()>=s.areaCost()+Math.max(1,max*.1);
    }
    private static boolean bounds(ServerLevel w,Vec3 p,double r){
        return p!=null&&Double.isFinite(p.lengthSqr())&&w.hasChunksAt(BlockPos.containing(p.add(-r,-5,-r)),BlockPos.containing(p.add(r,5,r)))
            &&w.getWorldBorder().isWithinBounds(new net.minecraft.world.phys.AABB(p,p).inflate(r,5,r));
    }
    private static boolean areaBody(Entity e,Effect f,Mob a){
        if(e.getYRot()!=f.yaw||!(e.level() instanceof ServerLevel w))return false;
        return f.spell==Spell.WAVE?e.position().equals(f.origin)&&bounds(w,e.position(),22)
            :e.distanceToSqr(a)<=9&&bounds(w,a.position(),10);
    }
    private static boolean areaSlot(Input f){
        var b=TensuraStorages.getAbilityFrom(f.actor);
        return b!=null&&b.isAbilityInActivePreset(f.slot,f.skill.getSkill(),0);
    }
    static boolean areaAim(Mob a,LivingEntity t,ManasSkillInstance i){
        var s=spell(i);if(s==null||!s.area()||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return nativeRay(a)==t;
    }
    static boolean releaseObserved(Mob a,LivingEntity t,ManasSkillInstance i,int slot,Runnable stock){
        if(RELEASING.get()!=null||!(t instanceof Mob foe)||!areaAim(a,t,i))return false;
        var f=new Input(a,foe,i,spell(i),slot);
        if(!areaSlot(f))return false;
        RELEASING.set(f);
        try{stock.run();return f.paid&&f.spawned&&i.onCoolDown(0);}
        finally{
            RELEASING.remove();
            if(f.paid)RETRY_AREA.put(a,a.level().getGameTime()+20L*f.spell.areaCooldown());
        }
    }
    public static boolean areaDebit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativeDebit){
        var f=RELEASING.get();if(f==null||f.actor!=a||!f.spell.area())return nativeDebit.getAsBoolean();
        if(f.attempting||f.paid||f.skill!=i||mode!=0||!areaSlot(f)||!areaAim(f.actor,f.target,i))return true;
        f.attempting=true;try{var fail=nativeDebit.getAsBoolean();f.paid=!fail;return fail;}finally{f.attempting=false;}
    }
    public static boolean areaSpawn(Level level,Entity body,LivingEntity actor,DamageSource d,float damage,float factor,BooleanSupplier stock){
        var f=RELEASING.get();if(f==null||f.actor!=actor||!f.spell.area())return stock.getAsBoolean();
        if(!f.paid||f.spawned||level!=actor.level()||body.level()!=level||!body.getClass().getName().equals(ENTITY)
            ||d==null||d.getEntity()!=actor||!d.is(TensuraDamageTypes.BLOOD_RAY)||!(d instanceof TensuraDamageSource owned)
            ||owned.tensura$getAbilityInstance()!=f.skill||owned.tensura$getAbilityMode()!=0||!areaSlot(f)
            ||!areaValid(f.actor,f.target,f.skill,f.spell)||!Float.isFinite(damage)||damage<f.spell.baseDamage()
            ||damage>f.spell.baseDamage()*1.75||!Float.isFinite(factor)||factor<0||factor>.75f)return false;
        boolean accepted=stock.getAsBoolean();
        if(!accepted){TRACKED.remove(body);return false;}
        var stamp=TRACKED.get(body);
        if(stamp==null||stamp.skill.get()!=f.skill){body.discard();return false;}
        return f.spawned=true;
    }
    private static Effect areaEffect(Entity body){
        var f=TRACKED.get(body);return f!=null&&f.spell.area()?f:null;
    }
    public static boolean areaNoSave(Entity e){return areaEffect(e)!=null;}
    private static boolean validAreaPulse(Entity body,Effect f,LivingEntity target){
        var a=f.actor.get();var i=f.skill.get();var t=f.target.get();
        if(a==null||i==null||t==null||t!=target||!areaValid(a,t,i,f.spell)||!areaBody(body,f,a))return false;
        var w=(ServerLevel)body.level();
        var from=body.position().add(0,.5,0);var to=t.getBoundingBox().getCenter();
        return DirectVoiceCannon.loaded(w,from,to)&&DirectVoiceCannon.clear(w,a,from,to);
    }
    public static <T extends Entity> List<T> areaTargets(Entity body,Supplier<List<T>> stock){
        var f=areaEffect(body);if(f==null)return stock.get();
        var t=f.target.get();
        return t!=null&&validAreaPulse(body,f,t)?stock.get().stream().filter(x->x==t).toList():List.of();
    }
    public static boolean areaWrite(Entity body,LivingEntity target){
        var f=areaEffect(body);return f==null||validAreaPulse(body,f,target);
    }
    public static boolean areaHeal(Entity body,LivingEntity recipient,float amount){
        var f=areaEffect(body);if(f==null)return true;
        var original=f.target.get();
        // Preserve the native life steal on a fatal damage pulse while still disallowing a switched owner/recipient.
        var actor=f.actor.get();var i=f.skill.get();
        return f.spell==Spell.ZONE&&recipient==actor&&actor!=null&&actor.isAlive()&&original!=null
            &&i!=null&&learned(actor,i)&&!StockCastOwnership.blocksAci(actor)&&NativeOwnership.confirmedUnowned(actor)
            &&actor.level()==body.level()&&actor.getTarget()==original&&areaBody(body,f,actor)
            &&Float.isFinite(amount)&&amount>0&&amount<=7.875f;
    }
    private AscensionBlood(){}
}
