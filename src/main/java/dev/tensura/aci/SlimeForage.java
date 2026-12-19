package dev.tensura.aci;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.minecraft.world.phys.Vec3;
/** Only specific real, transient leaf-decay drops. Unknown sources, restored entities and merged stacks fail closed. */
public final class SlimeForage{
    private record Source(ItemStack original, long tick,Vec3 origin){}
    private static final Map<ItemEntity,Source> origin=new WeakHashMap<>();
    private static final class Meal {final Mob eater; final ItemEntity drop; final ItemStack food; boolean reserved; Meal(Mob a,ItemEntity d){eater=a;drop=d;food=d.getItem();}}
    private static final ThreadLocal<Meal> MEAL=new ThreadLocal<>();
    static ItemStack selected(Mob a){var m=MEAL.get();
        return m!=null&&m.eater==a&&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()&&eligible(a,m.drop)&&m.food==m.drop.getItem()?m.food:a.getMainHandItem();}
    static boolean borrowed(Mob a,ItemStack h){var m=MEAL.get();return m!=null&&m.eater==a&&m.food==h;}
    static ItemStack nativeItem(LivingEntity actor){
        var m=MEAL.get();if(m==null||m.eater!=actor)return actor.getMainHandItem();
        if(m.reserved||!actor.getMainHandItem().isEmpty()||!actor.getOffhandItem().isEmpty()||!eligible(m.eater,m.drop)||m.drop.getItem()!=m.food)return ItemStack.EMPTY;
        m.reserved=true;origin.remove(m.drop);m.drop.setItem(ItemStack.EMPTY);return m.food;
    }
    private static boolean plain(ItemStack s){return s.is(Items.APPLE)&&s.getCount()==1&&s.getComponentsPatch().isEmpty();}
    private static final class Decay{final ServerLevel level;final net.minecraft.core.BlockPos pos;final net.minecraft.world.level.block.state.BlockState state;boolean seen;
        Decay(ServerLevel l,net.minecraft.core.BlockPos p,net.minecraft.world.level.block.state.BlockState s){level=l;pos=p.immutable();state=s;}}
    private static final ThreadLocal<Decay> DECAY=new ThreadLocal<>();
    public static void decay(net.minecraft.world.level.block.state.BlockState state,net.minecraft.world.level.Level level,net.minecraft.core.BlockPos pos,Runnable original){
        if(!Settings.enabled||!Settings.slimeForage||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!(level instanceof ServerLevel l)||!l.getServer().isSameThread()
                ||!(state.is(Blocks.OAK_LEAVES)||state.is(Blocks.DARK_OAK_LEAVES))||state.getValue(LeavesBlock.PERSISTENT)||!OfflinePackProjectileProfile.matches()){original.run();return;}
        var previous=DECAY.get();DECAY.set(new Decay(l,pos,state));
        try{original.run();}finally{if(previous==null)DECAY.remove();else DECAY.set(previous);}
    }
    static void naturalDrops(BlockDropsEvent e){
        if(DECAY.get()==null||!Settings.enabled||!Settings.slimeForage||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||e.isCanceled()
                ||e.getBreaker()!=null||!e.getTool().isEmpty()||!(e.getState().is(Blocks.OAK_LEAVES)||e.getState().is(Blocks.DARK_OAK_LEAVES))
                ||e.getState().getValue(LeavesBlock.PERSISTENT)||!OfflinePackProjectileProfile.matches())return;
        var proof=DECAY.get();if(proof==null||proof.seen||proof.level!=e.getLevel()||proof.state!=e.getState()||!proof.pos.equals(e.getPos()))return;
        proof.seen=true;
        for(var d:e.getDrops())if(plain(d.getItem())&&d.level()==e.getLevel()&&d.position().distanceToSqr(e.getPos().getCenter())<4)
            origin.put(d,new Source(d.getItem(),e.getLevel().getGameTime(),e.getPos().getCenter()));
    }
    private static boolean eligible(Mob a,ItemEntity d){
        var s=origin.get(d);
        if(s==null||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||d.level()!=l||l.getEntity(d.getUUID())!=d||!d.isAlive()||d.isRemoved()
                ||l.getGameTime()<s.tick()||l.getGameTime()-s.tick()>600||d.position().distanceToSqr(s.origin())>144
                ||d.hasPickUpDelay()||d.getTarget()!=null||d.getOwner()!=null||d.getItem()!=s.original()||!plain(d.getItem())||a.distanceToSqr(d)>2.25||!a.hasLineOfSight(d))return false;
        return l.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)&&l.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)
            &&net.neoforged.neoforge.event.EventHooks.canEntityGrief(l,a);
    }
    static ItemEntity find(Mob a){
        if(!Settings.slimeForage||!a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()||a.getHealth()>=a.getMaxHealth()*.75||origin.isEmpty()||!(a.level() instanceof ServerLevel l))return null;
        return l.getEntitiesOfClass(ItemEntity.class,a.getBoundingBox().inflate(1.5),d->eligible(a,d)).stream()
              .min(Comparator.comparingDouble((ItemEntity d)->a.distanceToSqr(d)).thenComparingInt(Entity::getId)).orElse(null);
    }
    static boolean feed(Mob a,BooleanSupplier consume){
        if(MEAL.get()!=null||!a.getMainHandItem().isEmpty())return false;
        var d=find(a);if(d==null||!eligible(a,d))return false;
        // The skill consumes the actual item without equipping or overwriting either hand.
        var meal=new Meal(a,d);MEAL.set(meal);
        try{return consume.getAsBoolean();}
        finally{
            MEAL.remove();
            if(meal.reserved&&d.isAlive()&&d.getItem().isEmpty()){
                if(meal.food.isEmpty())d.discard();else d.setItem(meal.food);
            }
        }
    }
    private SlimeForage(){}
}
