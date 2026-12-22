package dev.tensura.aci;

import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Exact provider-press stances with private native tags and exact, transient native modifiers. */
public enum ScopedNativeSelfStance implements AciApi.Adapter {
    BUTCHER;
    public interface Woven {}
    public static final String BUTCHER_IMPL="io.github.Memoires.mysticism.ability.skill.unique.ButcherSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("mysticism:butcher");
    private static final String CARRIER="HeightenActivated";
    private static final long WINDOW=40L, RETRY=120L;
    private static final int MODE=0;
    private static final double PRICE=1500D;
    private static final Map<Mob,Lease> LIVE=new IdentityHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Press> FRAME=new ThreadLocal<>();
    private static final class Denied extends RuntimeException{Denied(){super(null,null,false,false);}}
    private static final class Profile {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Lease {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int preset;
        final long end;final AttributeInstance move,speed,step;
        final CompoundTag nativeTag=new CompoundTag();
        final Map<AttributeInstance,AttributeModifier> modifiers=new IdentityHashMap<>();
        Lease(Mob a,Mob t,ManasSkillInstance i,int preset){
            this.a=a;this.t=t;this.i=i;this.preset=preset;w=(ServerLevel)a.level();end=w.getGameTime()+WINDOW;
            move=a.getAttribute(Attributes.MOVEMENT_SPEED);speed=a.getAttribute(Attributes.ATTACK_SPEED);step=a.getAttribute(Attributes.STEP_HEIGHT);
        }
    }
    private static final class Press {
        final Lease l;final int key;final boolean close;boolean call,entered,attempted,paid;
        Press(Lease l,int key,boolean close){this.l=l;this.key=key;this.close=close;}
    }
    static ScopedNativeSelfStance adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedButcherStance&&!Settings.legacyNativeAdapters
            &&Profile.EXACT&&VerifiedLanes.pinnedCore()&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==3
            &&i.getSkill() instanceof Woven&&BUTCHER_IMPL.equals(i.getSkill().getClass().getName())?BUTCHER:null;
    }
    static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(t==null||adapter(i)!=BUTCHER||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||t.level()!=w||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!ScopedNightmareSlotReactions.ordinary(a,t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||a.isBaby()||t.isBaby()||a.isPassenger()||a.isVehicle()
            ||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()||a.isUsingItem()||a.isSleeping()
            ||a.isShiftKeyDown()||a.isNoAi()||a.distanceToSqr(t)>100D||!a.hasLineOfSight(t))return false;
        var b=SkillAPI.getSkillsFrom(a);var tag=i.getTag();
        if(b==null||b.getSkill(ID).orElse(null)!=i||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.shouldRemove()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||tag!=null&&tag.contains(CARRIER)||!i.canInteractSkill(a))return false;
        var corridor=new AABB(a.position(),t.position()).inflate(2D,1D,2D);
        return w.getWorldBorder().isWithinBounds(corridor)
            &&w.hasChunksAt(BlockPos.containing(corridor.minX,corridor.minY,corridor.minZ),BlockPos.containing(corridor.maxX,corridor.maxY,corridor.maxZ))
            &&w.getNearestPlayer(a,40)==null&&w.getEntitiesOfClass(LivingEntity.class,corridor,e->e!=a&&e!=t&&e.isAlive()).isEmpty();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!pair(a,t,i)||LIVE.containsKey(a)||LIVE.size()>=12
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L)||a.distanceToSqr(t)<9D||!a.onGround()||!t.onGround()
            ||i.onCoolDown(MODE)||!i.canActivateSkill(a,MODE)||a.hasInfiniteMaterials())return false;
        var e=TensuraStorages.getExistenceFrom(a);var skill=(TensuraSkill)i.getSkill();
        if(e==null||!Double.isFinite(e.getMagicule())||e.getMagicule()<PRICE||!Double.isFinite(e.getAura())
            ||skill.getMagiculeCost(a,i,MODE)!=PRICE||skill.getAuraCost(a,i,MODE)!=0D)return false;
        for(var h:java.util.List.of(Attributes.MOVEMENT_SPEED,Attributes.ATTACK_SPEED,Attributes.STEP_HEIGHT)){
            var x=a.getAttribute(h);
            if(x==null){if(h==Attributes.ATTACK_SPEED)continue;return false;}
            if(x.getModifier(ID)!=null||!Double.isFinite(x.getValue())||x.getValue()<=0D)return false;
        }
        return !a.getNavigation().isDone();
    }
    @Override public AciApi.Role role(){return AciApi.Role.BUFF;}
    @Override public int mode(){return MODE;}
    @Override public double range(Mob a,ManasSkillInstance i){return 1D;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public double priority(){return 82D;}
    @Override public boolean pressed(){return true;}
    @Override public boolean selfOnly(){return true;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&candidate(a,i);}
    private static boolean slotted(Lease l,int key){
        var s=TensuraStorages.getAbilityFrom(l.a);
        return s!=null&&s.getActivePreset()==l.preset&&s.isAbilityInActivePreset(key,l.i.getSkill(),MODE);
    }
    private static boolean own(Lease l){
        return l.modifiers.size()==(l.speed==null?2:3)&&l.modifiers.entrySet().stream().allMatch(e->e.getKey().getModifier(ID)==e.getValue());
    }
    static boolean start(Mob a,ManasSkillInstance i,int key){
        if(FRAME.get()!=null||!candidate(a,i)||!(a.getTarget() instanceof Mob t))return false;
        var s=TensuraStorages.getAbilityFrom(a);var book=SkillAPI.getSkillsFrom(a);
        if(s==null||book==null||!book.getHeldSkills().isEmpty())return false;
        var l=new Lease(a,t,i,s.getActivePreset());
        var f=new Press(l,key,false);FRAME.set(f);
        boolean committed=false;
        try{
            var selected=Changeable.of(i);
            if(!slotted(l,key)||SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(selected,a,key,MODE).isFalse()
                ||selected.get()!=i||!book.getHeldSkills().isEmpty()||!candidate(a,i)||!slotted(l,key))return false;
            f.call=true;try{i.onPressed(a,key,MODE);}finally{f.call=false;}
            if(!f.entered||!f.paid||!l.nativeTag.getBoolean(CARRIER)||!own(l)||!pair(a,t,i))return false;
            LIVE.put(a,l);NEXT.put(a,l.w.getGameTime()+RETRY);committed=true;return true;
        }catch(Denied nope){if(f.attempted)NEXT.put(a,l.w.getGameTime()+RETRY);return false;}
        finally{
            FRAME.remove();
            if(f.attempted)NEXT.put(a,l.w.getGameTime()+RETRY);
            if(!committed)removeExact(l);
        }
    }
    public static CompoundTag nativeTag(ManasSkillInstance i,LivingEntity a,int key,int mode,Supplier<CompoundTag> stock){
        var f=FRAME.get();
        if(f==null||f.l.a!=a){
            if(mode==MODE&&a instanceof Mob m){var old=LIVE.get(m);if(old!=null)removeExact(old);}
            return stock.get();
        }
        if(!f.call||f.entered||f.l.i!=i||f.key!=key||mode!=MODE||!pair(f.l.a,f.l.t,i)||!slotted(f.l,key))throw new Denied();
        if(f.close?!own(f.l)||!f.l.nativeTag.getBoolean(CARRIER):!candidate(f.l.a,i))throw new Denied();
        f.entered=true;return f.l.nativeTag;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=FRAME.get();if(f==null||f.l.a!=a)return stock.getAsBoolean();
        if(!f.entered||f.close||f.attempted||f.l.i!=i||mode!=MODE||!candidate(f.l.a,i)||!slotted(f.l,f.key))throw new Denied();
        var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        f.attempted=true;
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==e&&Math.abs(mp-e.getMagicule()-PRICE)<=1.e-6D&&e.getAura()==ap
            &&pair(f.l.a,f.l.t,i)&&slotted(f.l,f.key);
        return !f.paid;
    }
    public static void write(LivingEntity a,AttributeInstance attr,AttributeModifier m,Runnable stock){
        var f=FRAME.get();if(f==null||f.l.a!=a){stock.run();return;}
        var l=f.l;
        boolean speed=attr==l.move||attr==l.speed, step=attr==l.step;
        if(!f.entered||!f.paid||f.close||!ID.equals(m.id())||!l.nativeTag.getBoolean(CARRIER)||(!speed&&!step)
            ||m.amount()!=(step?.5D:1D)||m.operation()!=(step?AttributeModifier.Operation.ADD_VALUE:AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            ||!pair(l.a,l.t,l.i)||!slotted(l,f.key)||attr.getModifier(ID)!=null||l.modifiers.containsKey(attr))throw new Denied();
        attr.addTransientModifier(m); l.modifiers.put(attr,m);
    }
    public static boolean remove(LivingEntity a,AttributeInstance attr,ResourceLocation id,BooleanSupplier stock){
        var f=FRAME.get();if(f==null||f.l.a!=a)return stock.getAsBoolean();
        var expected=f.l.modifiers.get(attr);
        if(!f.entered||!f.close||f.l.nativeTag.getBoolean(CARRIER)||!ID.equals(id)||expected==null||attr.getModifier(id)!=expected
            ||!pair(f.l.a,f.l.t,f.l.i)||!slotted(f.l,f.key))throw new Denied();
        return stock.getAsBoolean();
    }
    private static void removeExact(Lease l){
        LIVE.remove(l.a,l);
        for(var m:l.modifiers.entrySet())if(m.getKey().getModifier(ID)==m.getValue())m.getKey().removeModifier(ID);
        l.modifiers.clear();
    }
    private static void close(Lease l){
        if(FRAME.get()!=null||!pair(l.a,l.t,l.i)||!own(l)){removeExact(l);return;}
        try{
            var slot=NativeSlot.choose(l.a,l.i,MODE,true);
            if(slot==null||!slot.temporary()||slot.preset()!=l.preset)return;
            slot.perform(l.a,l.i,MODE,()->{
                var f=new Press(l,slot.index(),true);FRAME.set(f);
                try{
                    var selected=Changeable.of(l.i);
                    if(slotted(l,f.key)&&!SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(selected,l.a,f.key,MODE).isFalse()
                        &&selected.get()==l.i&&pair(l.a,l.t,l.i)&&own(l)&&slotted(l,f.key)){
                        f.call=true;try{l.i.onPressed(l.a,f.key,MODE);}finally{f.call=false;}
                    }
                    return f.entered&&!l.nativeTag.getBoolean(CARRIER);
                }catch(Denied nope){return false;}finally{FRAME.remove();}
            });
        }finally{removeExact(l);}
    }
    static void tick(EntityTickEvent.Pre e){
        if(!(e.getEntity() instanceof Mob m))return;
        var l=LIVE.get(m);if(l==null)return;
        if(!pair(l.a,l.t,l.i)||!own(l))removeExact(l);
        else if(l.w.getGameTime()>=l.end)close(l);
    }
    static void target(LivingChangeTargetEvent e){
        for(var l:java.util.List.copyOf(LIVE.values()))
            if(e.getEntity()==l.a&&e.getNewAboutToBeSetTarget()!=l.t||e.getEntity()==l.t&&e.getNewAboutToBeSetTarget()!=l.a)removeExact(l);
    }
    static void leave(EntityLeaveLevelEvent e){
        for(var l:java.util.List.copyOf(LIVE.values()))if(e.getEntity()==l.a||e.getEntity()==l.t)removeExact(l);
        if(e.getEntity() instanceof Mob m)NEXT.remove(m);
    }
    static void stopped(ServerStoppedEvent e){
        for(var l:java.util.List.copyOf(LIVE.values()))if(l.w.getServer()==e.getServer())removeExact(l);
        NEXT.keySet().removeIf(m->m.level().getServer()==e.getServer());
    }
}
