package dev.tensura.aci;

import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;

/** Identity custody of one real vanilla fire counter, not a substitute effect. */
public final class ScopedFlameBurn {
    public interface CounterHook {}
    public interface RelayHook {}
    private record Burn(Object body,LivingEntity target,ServerLevel world,BooleanSupplier provenance,int expected,long expires){}
    private static final int LIMIT=64, TICKS=100;
    private static final Map<LivingEntity,Burn> OWNED=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final class Write {
        final Entity target; final int value;
        boolean observed, foreign;
        Write(Entity target,int value){this.target=target;this.value=value;}
    }
    private static final ThreadLocal<Write> WRITE=new ThreadLocal<>();

    private static Burn owned(Entity e) {return e instanceof LivingEntity t?OWNED.get(t):null;}
    private static boolean exact(Burn b) {return b.target.getRemainingFireTicks()==b.expected&&b.expected>0;}
    private static boolean noGrief(ServerLevel w) {
        return !w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }
    private static boolean live(Burn b) {
        return b.target.level()==b.world&&b.world.getServer().isSameThread()&&b.target.isAlive()
            &&!b.target.isRemoved()&&b.world.getEntity(b.target.getUUID())==b.target
            &&b.world.getGameTime()<b.expires&&noGrief(b.world)&&b.provenance.getAsBoolean();
    }
    private static List<Burn> snapshot() {
        synchronized(OWNED) {return List.copyOf(OWNED.values());}
    }

    // A setter invocation at any other call site transfers control to the foreign writer,
    // even when it writes the same value. Never restore over that write.
    public static void observeSetter(Entity destination,int ticks) {
        ScopedMysticSpark.observeFire(destination,ticks,false);
        var w=WRITE.get();
        if(w!=null&&w.target==destination){
            if(!w.observed&&w.value==ticks){w.observed=true;return;}
            w.foreign=true;
        }
        var previous=owned(destination);
        if(previous!=null) OWNED.remove(previous.target,previous);
    }
    private static boolean write(Entity t,int value,Runnable stock) {
        if(WRITE.get()!=null) return false;
        var slot=new Write(t,value);WRITE.set(slot);
        try {stock.run();return slot.observed&&!slot.foreign&&t.getRemainingFireTicks()==value;}
        finally {WRITE.remove();}
    }
    private static void relinquish(Burn b,boolean clear) {
        if(!b.world.getServer().isSameThread()||!OWNED.remove(b.target,b)) return;
        // Any mismatch is ambiguous or foreign; there must not be an extinguishing fallback.
        if(clear&&exact(b)) b.target.setRemainingFireTicks(0);
    }
    private static Burn valid(Entity t) {
        var b=owned(t);if(b==null) return null;
        if(!b.world.getServer().isSameThread()) return null;
        if(!exact(b)){relinquish(b,false);return null;}
        if(!live(b)){relinquish(b,true);return null;}
        return b;
    }
    public static boolean accepts(Entity body,Entity t) {
        if(ScopedSharedFlameBreath.marked(body))return ScopedSharedFlameBreath.allowBurn(body,t);
        if(!ScopedFlameJails.marked(body))return true;
        return ScopedFlameJails.allow(body,t)&&permitsCounter(body,t);
    }
    static boolean permitsCounter(Object body,Entity t){
        if(t==null||!(t instanceof CounterHook)||!((t.getClass()==Zombie.class&&t instanceof RelayHook)||ScopedSwordHorn.ownBurn(body,t)||ScopedBrilliantFlame.ownBurn(body,t)||ScopedSunCircle.ownBurn(body,t))
            ||!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||!noGrief(w)||t.fireImmune())return false;
        var previous=valid(t);
        if(previous!=null)return previous.body==body;
        return vacant(t);
    }
    static boolean vacant(Entity t){return OWNED.size()<LIMIT&&t.getRemainingFireTicks()<=0&&owned(t)==null;}
    static void revokeSharedBreath(Entity changed,Entity next){
        for(var b:snapshot())if(b.body instanceof io.github.manasmods.tensura.entity.magic.breath.BreathEntity breath
                &&ScopedSharedFlameBreath.marked(breath)){
            var m=FlameBreathChannel.mark(breath);
            var actor=m.actor().get();
            if(changed==actor&&next!=b.target||changed==b.target&&next!=actor)relinquish(b,true);
        }
    }
    static void revokeSpark(Entity changed,Entity next){
        for(var b:snapshot())if(b.body instanceof ScopedMysticSpark.BurnOwner owner&&owner.affected(changed,next))
            relinquish(b,true);
    }
    static void nativeIgnition(Object body,LivingEntity t,int ticks,BooleanSupplier provenance,Runnable stock){
        if(ticks<1||ticks>200||!permitsCounter(body,t)||provenance==null||!provenance.getAsBoolean())return;
        var w=(ServerLevel)t.level();var previous=owned(t);
        if(previous!=null&&previous.expected>=ticks)return; // Native ignition would not write.
        var fresh=new Burn(body,t,w,provenance,ticks,w.getGameTime()+ticks);
        if(write(t,ticks,stock)){
            OWNED.put(t,fresh);
            if(!live(fresh))relinquish(fresh,true);
        }
    }
    public static void nativeSet(Entity body,Entity target,int ticks,Runnable stock) {
        if(ScopedMagmaSurge.marked(body)){ScopedMagmaSurge.fire(body,target,ticks,stock);return;}
        boolean breath=ScopedSharedFlameBreath.marked(body);
        if(!breath&&!ScopedFlameJails.marked(body)){stock.run();return;}
        if(ticks!=TICKS||!(target instanceof LivingEntity t)||!accepts(body,t)) return;
        var provenance=breath?ScopedSharedFlameBreath.provenance(body,t):ScopedFlameJails.provenance(body,t);
        if(provenance==null||!provenance.getAsBoolean()) return;
        var w=(ServerLevel)t.level();var previous=owned(t);
        if(previous!=null&&previous.expected==ticks) return; // exact same live native value
        var fresh=new Burn(body,t,w,provenance,ticks,w.getGameTime()+TICKS);
        if(write(t,ticks,stock)){
            OWNED.put(t,fresh);
            if(!live(fresh)) relinquish(fresh,true);
        }
    }
    public static void externalLoad(Entity e){
        ScopedMysticSpark.observeFire(e,0,true);
        var b=owned(e);if(b!=null)OWNED.remove(b.target,b);
        var w=WRITE.get();if(w!=null&&w.target==e)w.foreign=true;
    }
    public static void beforeEntityTick(Entity e) {valid(e);}
    public static void nativeDecay(Entity e,int after,Runnable stock) {
        var prior=owned(e);
        if(prior==null){stock.run();return;}
        var before=valid(e);
        if(before!=prior||after!=before.expected-1) return;
        if(write(e,after,stock)){
            if(after<=0) OWNED.remove(before.target,before);
            else OWNED.replace(before.target,before,new Burn(before.body,before.target,before.world,
                before.provenance,after,before.expires));
        }
    }
    public static boolean periodic(Entity e,DamageSource source,float damage,BooleanSupplier stock) {
        var previous=owned(e);
        if(previous==null) return stock.getAsBoolean();
        return valid(e)==previous&&source.is(DamageTypes.ON_FIRE)&&source.getEntity()==null
            &&source.getDirectEntity()==null&&damage==1f&&stock.getAsBoolean();
    }
    public static boolean relay(Entity burning) {
        var b=owned(burning);
        // This guard is sampled at the native Zombie ignition call, not its melee hit.
        // If validation clears an owned burn, this already-selected relay still must not run.
        if(b==null) return true;
        valid(burning);
        return false;
    }
    public static boolean snowFire(Entity burning,BooleanSupplier stock) {
        var b=owned(burning);if(b==null) return stock.getAsBoolean();
        valid(burning);
        return false;
    }
    public static void stripSave(Entity e,CompoundTag nbt) {
        var b=owned(e);
        if(b!=null&&nbt!=null&&exact(b)&&nbt.getShort("Fire")==b.expected) nbt.putShort("Fire",(short)0);
    }
    public static void revokeByBody(Object body) {
        for(var b:snapshot()) if(b.body==body) relinquish(b,true);
    }
    public static void leave(Entity e) {
        var b=owned(e); if(b!=null) relinquish(b,true);
    }
    public static void tick(MinecraftServer server) {
        for(var b:snapshot()) if(b.world.getServer()==server) valid(b.target);
    }
    public static void stopped(MinecraftServer server) {
        for(var b:snapshot()) if(b.world.getServer()==server) OWNED.remove(b.target,b);
    }
    private ScopedFlameBurn() {}
}
