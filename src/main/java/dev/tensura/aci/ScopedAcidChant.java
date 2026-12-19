package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Exact native water/earth chant custody; only ACI's ephemeral native circle context is substituted. */
public final class ScopedAcidChant {
    public static final String NATIVE="com.github.hvnbael.trnightmare.ability.magic.water.poison.AbstractPoisonMagic";
    public static final String STEEL=ScopedChantedSteel.PKG+"AbstractSteelMagic", LAVA=ScopedLavaAssault.L+"AbstractLavaMagic";
    private static boolean acid(ManasSkillInstance i){return i!=null&&NightmaresQueuedFields.ACID_ID.equals(i.getSkillId());}
    private static boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){
        return acid(i)?NightmaresQueuedFields.acidReady(a,t,i):ScopedLavaAssault.identity(i)!=null?ScopedLavaAssault.ready(a,t,i):ScopedChantedSteel.logsReady(a,t,i);
    }
    private static final String CIRCLE="MagicCircleID";
    private static final Map<Mob,Hold> HOLDS=new IdentityHashMap<>();
    private static final Set<Entity> MARKS=Collections.newSetFromMap(new WeakHashMap<>());
    private static final ThreadLocal<Hold> SAFE=new ThreadLocal<>(),SPAWNING=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final class Hold {
        final Combat.FieldInput in; final ServerLevel world; final int key; final long start;
        final CompoundTag circleTag=new CompoundTag();
        final int length;final float size;final MagicCircleVariant variant;final double mp;
        int next; boolean called,revoked; long last;
        MagicCircle circle;
        Hold(Mob a,LivingEntity t,ManasSkillInstance i,int key){
            in=new Combat.FieldInput(a,t,i,null);world=(ServerLevel)a.level();start=world.getGameTime();last=start;this.key=key;
            var lava=ScopedLavaAssault.identity(i);boolean acid=acid(i);
            length=lava!=null?lava.ticks:acid?60:40;size=lava!=null?lava.size:acid?3F:3.5F;
            variant=lava!=null?MagicCircleVariant.FLAME:acid?MagicCircleVariant.WATER:MagicCircleVariant.EARTH;
            mp=lava!=null?lava.fee:acid?52500D:75000D;
        }
        boolean live(){
            return !revoked&&HOLDS.get(in.actor())==this&&world.getGameTime()<=start+length+4&&world.getGameTime()<=last+2
                &&world.getServer().isSameThread()&&eligible(in.actor(),in.target(),in.skill())
                &&in.skill().getOrCreateTag().getInt(CIRCLE)==0;
        }
        boolean slot(){
            var slots=TensuraStorages.getAbilityFrom(in.actor());
            return slots!=null&&slots.isAbilityInActivePreset(key,in.skill().getSkill(),0);
        }
        boolean body(){
            return circle!=null&&!circle.isRemoved()&&MARKS.contains(circle)&&matches(circle,in.skill())&&world.getEntity(circle.getUUID())==circle
                &&circleTag.getInt(CIRCLE)==circle.getId()&&circle.getOwner()==in.actor();
        }
    }
    private static boolean matches(MagicCircle body,ManasSkillInstance i){
        var stored=body.getSkill();
        return stored!=null&&stored.getSkill()==i.getSkill()&&i.getSkillId().equals(stored.getSkillId());
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier original){
        var lava=ScopedLavaAssault.identity(i);if(SAFE.get()!=null||tick<0||tick>=(lava!=null?lava.ticks:acid(i)?60:40)||!eligible(a,t,i))return false;
        var h=HOLDS.get(a);
        if(h==null){
            if(tick!=0||HOLDS.size()>=32||i.getOrCreateTag().getInt(CIRCLE)!=0)return false;
            h=new Hold(a,t,i,key);HOLDS.put(a,h);
        }
        if(h.in.target()!=t||h.in.skill()!=i||h.key!=key||h.next!=tick||!h.live()||!h.slot()
            ||tick>0&&!h.body()){finish(a);return false;}
        h.called=false;h.last=h.world.getGameTime();SAFE.set(h);
        try{
            if(!original.getAsBoolean()||!h.called||!h.live()||!h.body()){finish(a);return false;}
            h.next++;return true;
        }catch(Declined invalid){finish(a);return false;}
        finally{SAFE.remove();}
    }
    static boolean ready(Mob a,LivingEntity t,ManasSkillInstance i,int key){
        var h=HOLDS.get(a);
        return h!=null&&h.key==key&&h.in.target()==t&&h.in.skill()==i&&h.next==h.length&&h.live()&&h.slot()&&h.body();
    }
    public static void nativeCircle(LivingEntity a,ManasSkillInstance i,int mode,CompoundTag tag,
                                    float visualSize,int life,MagicCircleVariant variant,float follow,Vec3 offset,
                                    double aura,double mp,Function<CompoundTag,MagicCircle> nativeCall){
        var h=SAFE.get();
        if(h==null||h.in.actor()!=a||h.in.skill()!=i){
            if(a instanceof Mob m&&(acid(i)||ScopedChantedSteel.logsKey(i)||ScopedLavaAssault.identity(i)!=null))finish(m);
            nativeCall.apply(tag);return;
        }
        double y=(double)(a.getBbHeight()*3F/4F-a.getEyeHeight());
        if(mode!=0||tag!=i.getOrCreateTag()||visualSize!=h.size||life!=25||variant!=h.variant
            ||follow!=.5F||!offset.equals(new Vec3(0,y,0))||aura!=0||mp!=h.mp||h.called||SPAWNING.get()!=null
            ||!h.live()||!h.slot()||(h.circle==null?h.circleTag.getInt(CIRCLE)!=0:!h.body()))throw new Declined();
        h.called=true;SPAWNING.set(h);
        try{
            var body=nativeCall.apply(h.circleTag);
            if(!h.live()||!h.body()||body!=h.circle)throw new Declined();
        }finally{SPAWNING.remove();}
    }
    public static boolean insertCircle(Level world,Entity entity,BooleanSupplier actual){
        var h=SPAWNING.get();
        if(h==null||h.circle!=null||!(entity instanceof MagicCircle b)||b.getOwner()!=h.in.actor())return actual.getAsBoolean();
        if(b.getClass()!=MagicCircle.class||world!=h.world||!h.live()||!h.slot()||b.getMode()!=0||b.getLife()!=25
            ||!matches(b,h.in.skill())||b.getMpCost()!=h.mp||b.getApCost()!=0D||!h.world.hasChunkAt(b.blockPosition()))throw new Declined();
        h.circle=b;MARKS.add(b);
        boolean inserted=false;
        try{
            inserted=actual.getAsBoolean()&&h.world.getEntity(b.getUUID())==b&&!b.isRemoved()&&h.live();
            if(!inserted)throw new Declined();
            return true;
        }finally{if(!inserted){h.revoked=true;b.discard();}}
    }
    static void finish(Mob a){
        var h=HOLDS.remove(a);if(h==null)return;
        h.revoked=true;
        if(h.circle!=null&&!h.circle.isRemoved())h.circle.discard();
    }
    static void invalidate(Entity e,Predicate<Combat.FieldInput> invalid){
        for(var h:List.copyOf(HOLDS.values()))if(h.world==e.level()&&invalid.test(h.in))h.revoked=true;
    }
    static void tick(MinecraftServer server){
        for(var h:List.copyOf(HOLDS.values()))if(h.world.getServer()==server&&(!h.live()||!h.body()))finish(h.in.actor());
    }
    static void stop(MinecraftServer server){
        for(var h:List.copyOf(HOLDS.values()))if(h.world.getServer()==server)finish(h.in.actor());
    }
    public static boolean marked(Entity body){return MARKS.contains(body);}
    public static boolean retireCircle(Entity body){
        if(!MARKS.contains(body))return false;
        var h=body instanceof MagicCircle c?HOLDS.get(c.getOwner()):null;
        if(h!=null&&h.circle==body&&h.live()&&h.body())return false;
        if(h!=null&&h.circle==body)finish(h.in.actor());
        if(!body.isRemoved())body.discard();return true;
    }
    private ScopedAcidChant(){}
}
