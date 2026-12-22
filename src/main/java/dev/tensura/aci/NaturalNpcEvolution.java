package dev.tensura.aci;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.IntSupplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Normal race progression for loaded mobs only. No world scan, admin mutation or synthetic player. */
final class NaturalNpcEvolution {
    private static final int PERIOD=200, MAX_PENDING=2048, PER_TICK=4;
    private static final long WORK_NS=1_000_000L; // Soft limit between provider calls, not a preemption deadline.
    private static final Map<MinecraftServer,LinkedHashSet<Ticket>> QUEUES=new WeakHashMap<>();
    private static final Map<Mob,Long> LAST_CHANGE=new WeakHashMap<>();
    private static final ThreadLocal<Mob> ACTIVE=new ThreadLocal<>();
    private static final System.Logger LOG=System.getLogger("TensuraACI");
    private static final java.util.Set<String> WARNED=new java.util.HashSet<>();
    private record Ticket(ResourceKey<Level> dimension,UUID uuid){}
    static boolean activeFor(Mob mob){return ACTIVE.get()==mob;}
    static int manual(CommandSourceStack source,Mob mob,IntSupplier action){
        if(!source.hasPermission(2)||!Settings.enabled||!Settings.manualNpcRaceAccess){
            source.sendFailure(Component.literal("Manual NPC race access is disabled or operator permission is missing."));return 0;
        }
        if(ACTIVE.get()!=null)return 0;
        ACTIVE.set(mob);
        try{return action.getAsInt();}finally{ACTIVE.remove();}
    }
    static void observe(Mob actor){
        if(!Settings.enabled||!Settings.naturalNpcRaceEvolution||!(actor.level() instanceof ServerLevel l)||
                !l.getServer().isSameThread()||actor.tickCount<200||!actor.isAlive()||actor.isRemoved()||actor.isNoAi())return;
        long tick=l.getGameTime();
        // Rotate the phase across periods as well as across actors so crowded cohorts are not always dropped first.
        long phase=Integer.toUnsignedLong(actor.getUUID().hashCode()) ^ ((tick/PERIOD)*0x9E3779B97F4A7C15L);
        phase^=phase>>>32;
        if(Math.floorMod(phase,PERIOD)!=Math.floorMod(tick,PERIOD))return;
        if(actor.isBaby()||actor.getTarget()!=null||actor.isPassenger()||actor.isVehicle()||actor.hurtTime>0||
                actor.isUsingItem()||actor.isSleeping()||actor.getHealth()<actor.getMaxHealth()||Combat.operatorDisabled(actor))return;
        var q=QUEUES.computeIfAbsent(l.getServer(),unused->new LinkedHashSet<>());
        if(q.size()<MAX_PENDING)q.add(new Ticket(l.dimension(),actor.getUUID()));
    }
    static void drain(ServerTickEvent.Post event){
        var server=event.getServer();if(!server.isSameThread())return;
        var q=QUEUES.get(server);if(q==null||q.isEmpty())return;
        if(!Settings.enabled||!Settings.naturalNpcRaceEvolution){q.clear();return;}
        long start=System.nanoTime();
        for(int i=0;i<PER_TICK&&!q.isEmpty();i++){
            if(i>0&&System.nanoTime()-start>=WORK_NS)break;
            var ticket=q.removeFirst();var level=server.getLevel(ticket.dimension());
            // Never force-load a chunk. Re-resolve the exact entity and its current state at execution time.
            if(level==null||!(level.getEntity(ticket.uuid()) instanceof Mob a)||a.tickCount<200||!a.isAlive()||a.isRemoved())continue;
            var last=LAST_CHANGE.get(a);
            if(last!=null&&level.getGameTime()>=last&&level.getGameTime()-last<PERIOD)continue;
            if(ACTIVE.get()!=null)continue;
            ACTIVE.set(a);
            try{
                if(ManualRaceEvolution.naturalStep(a)){
                    LAST_CHANGE.put(a,level.getGameTime());
                    if(Settings.debug)LOG.log(System.Logger.Level.DEBUG,"ACI natural NPC race step accepted for "+a.getStringUUID());
                }
            }catch(RuntimeException|LinkageError e){
                // Limit diagnostics per error class across mobs; never retry an unqualified target inside this tick.
                if(WARNED.add(e.getClass().getName()))
                    LOG.log(System.Logger.Level.WARNING,"ACI could not evaluate a provider's natural NPC evolution on "+a.getStringUUID(),e);
            }finally{ACTIVE.remove();}
        }
    }
    private NaturalNpcEvolution(){}
}
