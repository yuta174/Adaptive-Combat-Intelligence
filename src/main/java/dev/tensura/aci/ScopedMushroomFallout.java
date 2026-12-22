package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ZoneArt;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;

/** The provider's actual deferred Fallout Zone, not a recreated field or a burst-only shortcut. */
public final class ScopedMushroomFallout {
    private static final int LIFE=600, PULSES=30;
    private static final double RADIUS=12D;
    public interface Body {
        ServerLevel aci$world();SlayerArts.Striker aci$striker();ZoneArt aci$art();
        Vec3 aci$center();long aci$start();Map<?,?> aci$exposure();
        Mark aci$mark();void aci$mark(Mark m);
    }
    public static final class Mark {
        final LivingEntity foe;
        long pulse=Long.MIN_VALUE;
        Mark(LivingEntity foe){this.foe=foe;}
    }
    private static final ThreadLocal<Body> TICK=new ThreadLocal<>();
    private static final ThreadLocal<Body> STRIKE=new ThreadLocal<>();
    static boolean shape(){
        if(!Settings.scopedMushroomCloud)return false;
        var cfg=SlayerArts.cfg();
        var x=cfg.NuclearGodMushroomFallout;
        return x!=null&&x.getClass()==ZoneArt.class&&x.castTicks==0&&x.magiculeCost==0D&&x.cooldown==0
            &&x.range==0D&&x.radius==RADIUS&&x.durationTicks==LIFE&&x.pulses==PULSES&&x.damage==600F
            &&x.pull==0D&&x.healShare==0D&&x.effectSeconds==4F;
    }
    static boolean loaded(ServerLevel w,Vec3 point,double radius){return loaded(w,new AABB(point,point).inflate(radius));}
    static boolean loadedRay(ServerLevel w,AABB b){return loaded(w,b.inflate(1));}
    private static boolean loaded(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)
        &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static boolean active(Body b){
        if(b==null||b.aci$mark()==null||!shape()||b.aci$art()!=SlayerArts.cfg().NuclearGodMushroomFallout
            ||b.aci$striker().spell()!=ArcaneSpell.NUCLEAR_GOD_MUSHROOM_CLOUD
            ||!b.aci$world().getServer().isSameThread()||!loaded(b.aci$world(),b.aci$center(),RADIUS+2.0)
            ||!ScopedSlayerHazards.ownedMushroom(b.aci$striker())||!ScopedSlayerHazards.late(b.aci$striker(),b.aci$mark().foe))return false;
        long age=b.aci$world().getGameTime()-b.aci$start();
        return age>=0&&age<LIFE;
    }
    public static boolean childAdd(List<?> q,Object value,SlayerArts.Striker k,BooleanSupplier stock){
        if(!ScopedSlayerHazards.ownedMushroom(k))return stock.getAsBoolean();
        if(!(value instanceof Body b)||b.aci$striker()!=k||b.aci$mark()!=null||!shape()
            ||b.aci$art()!=SlayerArts.cfg().NuclearGodMushroomFallout||b.aci$world()!=k.caster().level()
            ||b.aci$start()!=b.aci$world().getGameTime()||!b.aci$exposure().isEmpty())return false;
        var t=SlayerBursts.mushroomSeed(k,b.aci$center());
        if(t==null||q.stream().anyMatch(x->x instanceof Body old&&old.aci$striker()==k)
            ||!loaded(b.aci$world(),b.aci$center(),RADIUS+2))return false;
        var marker=new Mark(t);
        if(!ScopedSlayerHazards.reserveFallout(k))return false;
        b.aci$mark(marker);
        if(stock.getAsBoolean())return true;
        ScopedSlayerHazards.cancelFallout(k);
        return false;
    }
    private static Body marked(){var b=TICK.get();return b!=null&&b.aci$mark()!=null?b:null;}
    public static void tick(List<?> nativeList,MinecraftServer s,Runnable stock){
        if(TICK.get()!=null)return;
        nativeList.removeIf(o->o instanceof Body b&&b.aci$mark()!=null&&b.aci$world().getServer()==s&&!active(b));
        try{stock.run();}finally{TICK.remove();}
    }
    public static Object select(Object value){if(value instanceof Body b)TICK.set(b);else TICK.remove();return value;}
    public static <T extends LivingEntity> List<T> filter(ServerLevel w,Class<T> cl,AABB box,Predicate<? super T> original,
                  Function<Predicate<? super T>,List<T>> stock){
        var b=marked();if(b==null)return stock.apply(original);
        var t=b.aci$mark().foe;
        if(w!=b.aci$world()||!cl.equals(LivingEntity.class)||!active(b)||!loaded(w,box)||!box.intersects(t.getBoundingBox()))return List.of();
        return stock.apply(e->e==t&&active(b)&&original.test(e));
    }
    public static boolean pull(){return marked()==null;} // Exact Fallout has no native pull or healing branch.
    public static void strike(SlayerArts.Striker k,LivingEntity t,float damage,float seconds,Runnable stock){
        var b=marked();
        if(b==null){stock.run();return;}
        if(STRIKE.get()!=null||k!=b.aci$striker()||t!=b.aci$mark().foe||damage!=600F||seconds!=4F||!active(b))return;
        long tick=b.aci$world().getGameTime(),age=tick-b.aci$start();
        if(b.aci$mark().pulse==tick||age<0||age>=LIFE||age%20!=0)return;
        b.aci$mark().pulse=tick;
        STRIKE.set(b);try{stock.run();}finally{STRIKE.remove();}
    }
    static boolean isChildStrike(SlayerArts.Striker k){var b=STRIKE.get();return b!=null&&b.aci$striker()==k;}
    static boolean late(SlayerArts.Striker k,LivingEntity foe){
        var b=STRIKE.get();
        return b==null||b.aci$striker()!=k||active(b)&&b.aci$mark().foe==foe;
    }
    private ScopedMushroomFallout(){}
}

