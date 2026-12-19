package dev.tensura.aci;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Pinned Mysticism holder; qualification does not opt in any other boss, clone, or ability. */
final class MemoiresSteel {
    private static final String TYPE="io.github.Memoires.mysticism.entity.boss.memoires.MemoiresEntity";
    static final ResourceLocation ID=ResourceLocation.parse("mysticism:memoires");
    private record Wound(WeakReference<Mob> foe,long at){}
    private static final Map<Mob,Wound> WOUNDS=new WeakHashMap<>();
    private record Methods(java.lang.reflect.Method dying,java.lang.reflect.Method phase,java.lang.reflect.Method recursion,
                           java.lang.reflect.Field fighter){}
    private static final ClassValue<Methods> API=new ClassValue<>() {
        @Override protected Methods computeValue(Class<?> c){
            if(!TYPE.equals(c.getName()))return null;
            try{
                var dying=c.getDeclaredMethod("isDying");var phase=c.getDeclaredMethod("getPhase");
                var recursion=c.getDeclaredMethod("isRecursionDepthActive");var fighter=c.getDeclaredField("lockedFighterUuid");
                if(dying.getReturnType()!=boolean.class||phase.getReturnType()!=int.class||recursion.getReturnType()!=boolean.class
                        ||fighter.getType()!=java.util.UUID.class||!fighter.trySetAccessible())return null;
                return new Methods(dying,phase,recursion,fighter);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError failure){return null;}
        }
    };
    static boolean identified(Mob a){
        return Settings.memoiresSteel&&TYPE.equals(a.getClass().getName())
            &&ID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()));
    }
    static boolean qualified(Mob a,Mob f,ServerLevel l){
        if(!identified(a)||a.getHealth()<a.getMaxHealth()*.55F
            ||a.isInWaterOrBubble()||a.isInLava()||!a.onGround()||a.isOnFire()||Combat.progressionBusy(a)
            ||Combat.operatorDisabled(f)||f.getTarget()!=a
            ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<1024||p.distanceToSqr(f)<1024))return false;
        var hit=WOUNDS.get(a);
        if(hit==null||hit.foe.get()!=f)return false;
        long age=l.getGameTime()-hit.at;// Mysticism may heal minor hits before the next ACI decision. Only the
        // actual recent accepted damage event is authority, not a missing-HP guess.
        if(age<0||age>24)return false;
        var m=API.get(a.getClass());if(m==null)return false;
        try {
            int phase=(int)m.phase.invoke(a);
            return phase>=0&&phase<=1&&!(boolean)m.dying.invoke(a)&&!(boolean)m.recursion.invoke(a)&&m.fighter.get(a)==null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError failure){return false;}
    }
    static void wounded(LivingDamageEvent.Post event){
        if(event.getNewDamage()<.5F||!(event.getEntity() instanceof Mob a)||!identified(a)
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!(event.getSource().getEntity() instanceof Mob f)||a.getTarget()!=f||f.getTarget()!=a
            ||!BuiltInRegistries.ENTITY_TYPE.getKey(f.getType()).getNamespace().equals("minecraft"))return;
        WOUNDS.put(a,new Wound(new WeakReference<>(f),l.getGameTime()));
    }
    static void readied(Mob a){WOUNDS.remove(a);}
    private MemoiresSteel(){}
}
