package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.intrinsic.FlameBreathSkill;
import io.github.manasmods.tensura.entity.magic.breath.*;
import io.github.manasmods.tensura.entity.monster.LizardmanEntity;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.neoforged.fml.ModList;

/** Preview only: short held native Flame Breath, with an original-target-only native contact. */
public final class FlameBreathChannel {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:flame_breath");
    static final int TICKS=12;
    private static final String NATIVE_ENTITY_TAG="BreathEntity";
    private static final ThreadLocal<Start> START=new ThreadLocal<>();
    private static final ThreadLocal<Pulse> PULSE=new ThreadLocal<>();
    private static final class Stack {
        static final boolean VALID=verify();
        static boolean verify(){
            if(!ScopedFields.baseVersion())return false;
            // No optional provider in this pilot. Keep authority local and explicit.
            var allowed=java.util.Set.of("minecraft","neoforge","architectury","geckolib","smartbrainlib","terrablender",
                "tensura","tensura_aci","aci_fixture","manascore","manascore_architectury","manascore_attribute",
                "manascore_command","manascore_config","manascore_inventory","manascore_keybind","manascore_network",
                "manascore_race","manascore_skill","manascore_storage");
            if(ModList.get().getMods().stream().anyMatch(x->!allowed.contains(x.getModId())))return false;
            try{return NightmareDiscovery.hasDigest("tensura",
                "e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException ex){return false;}
        }
    }
    static final class Channel {
        WeakReference<BreathEntity> body=new WeakReference<>(null);
        boolean revoked,spawnTried;
        io.github.manasmods.tensura.storage.ability.AbilitySlot scopedSlot;
        void stop(boolean discard){
            revoked=true;
            var breath=body.get();
            if(breath==null)return;
            var m=mark(breath);
            var i=m==null?null:m.skill.get();
            if(i!=null&&i.getTag()!=null&&i.getTag().getInt(NATIVE_ENTITY_TAG)==breath.getId()){
                i.getTag().remove(NATIVE_ENTITY_TAG);i.markDirty();
            }
            if(discard)breath.discard();
        }
    }
    private static final class Start {
        final Mob actor;final ManasSkillInstance skill;final int key;
        boolean storing,dispatching,entered;
        Start(Mob a,ManasSkillInstance s,int k){actor=a;skill=s;key=k;}
    }
    private static final class Pulse {
        final Channel channel;final Combat.FieldInput input;
        boolean entered;
        Pulse(Channel c,Combat.FieldInput i){channel=c;input=i;}
    }
    static boolean press(Mob a,ManasSkillInstance s,int key,BooleanSupplier original){
        if(START.get()!=null||PULSE.get()!=null||!starting(a,s))return false;
        var start=new Start(a,s,key);START.set(start);
        try{return original.getAsBoolean()&&start.entered;}
        finally{START.remove();}
    }
    public static boolean startingScope(LivingEntity a){var start=START.get();return start!=null&&start.actor==a;}
    public static boolean pulsingScope(LivingEntity a){var pulse=PULSE.get();return pulse!=null&&pulse.input.actor()==a;}
    public static boolean storage(LivingEntity a,ManasSkillInstance s,int k,int m,BooleanSupplier original){
        if(pulsingScope(a)||Combat.breathBusy(a))return false;
        var start=START.get();
        if(start==null||start.actor!=a||start.storing||start.skill!=s||start.key!=k||m!=0)return false;
        start.storing=true;
        try{return original.getAsBoolean();}
        finally{start.storing=false;}
    }
    public static void dispatch(LivingEntity a,ManasSkillInstance s,int k,int m,Runnable original){
        var start=START.get();
        if(start==null||start.actor!=a||!start.storing||start.dispatching||start.skill!=s||start.key!=k||m!=0)return;
        start.dispatching=true;
        try{original.run();}
        finally{start.dispatching=false;}
    }
    public static boolean enterPressed(LivingEntity a,ManasSkillInstance s,int k,int m){
        if(pulsingScope(a)||Combat.breathBusy(a))return false;
        if(!startingScope(a))return true;
        var start=START.get();
        if(!start.dispatching||start.entered||start.skill!=s||start.key!=k||m!=0)return false;
        start.entered=true;return true;
    }
    public static boolean enterHeld(LivingEntity a,ManasSkillInstance s,int mode){
        if(!pulsingScope(a))return !startingScope(a)&&!Combat.breathBusy(a);
        var pulse=PULSE.get();
        if(pulse.entered||pulse.input.skill()!=s||mode!=0||!Combat.breathAuthority(pulse.channel,pulse.input))return false;
        pulse.entered=true;return true;
    }
    public record Mark(Channel channel,WeakReference<Mob> actor,WeakReference<LivingEntity> target,
                       WeakReference<ManasSkillInstance> skill,UUID owner) {}
    public interface Carrier {
        Mark aci$breathMark();
        void aci$breathMark(Mark mark);
        boolean aci$breathOrphan();
    }
    private static final StandardCast.Profile ADAPTER=new StandardCast.Profile(AciApi.Role.DAMAGE,0,70,false,false,
        (a,s)->6,(a,s,r)->ObjectSelectionHelper.getTargetingEntity(a,r,false),
        FlameBreathChannel::eligible,t->null,false,TICKS);
    static boolean tracked(AciApi.Adapter adapter){return adapter==ADAPTER;}
    static AciApi.Adapter adapter(ManasSkillInstance s){return exact(s)&&Stack.VALID?ADAPTER:null;}
    static boolean exact(ManasSkillInstance s){
        return s!=null&&ID.equals(s.getSkillId())&&s.getSkill().getClass()==FlameBreathSkill.class&&s.getModes()==1;
    }
    static boolean enabled(Mob a,ManasSkillInstance s){
        return (LegacyConfig.enables(LegacyConfig.Lane.FLAME)&&Settings.flameBreath)||VerifiedLanes.flame(a,s,0);
    }
    static boolean eligible(Mob a,LivingEntity t,ManasSkillInstance s){
        if(!enabled(a,s)||!Stack.VALID||!exact(s)||!(a instanceof LizardmanEntity l)||a.getClass()!=LizardmanEntity.class
            ||l.getCurrentEvolutionState()<=0||s.isMastered(a)||s.isToggled()||!(t instanceof Mob)
            ||a.isPassenger()||a.isShiftKeyDown()||!(a.level() instanceof ServerLevel world)
            ||t.level()!=world||a.distanceTo(t)<2||a.distanceTo(t)>6||!a.hasLineOfSight(t))return false;
        if(s.getSkill() instanceof FlameBreathSkill f&&f.getMagiculeCost(a,s,0)!=30.0)return false;
        int minX=Math.min(a.blockPosition().getX(),t.blockPosition().getX())-1;
        int maxX=Math.max(a.blockPosition().getX(),t.blockPosition().getX())+1;
        int minZ=Math.min(a.blockPosition().getZ(),t.blockPosition().getZ())-1;
        int maxZ=Math.max(a.blockPosition().getZ(),t.blockPosition().getZ())+1;
        for(int x:new int[]{minX,maxX})for(int z:new int[]{minZ,maxZ})
            if(!world.hasChunkAt(new BlockPos(x,a.blockPosition().getY(),z)))return false;
        return true;
    }
    static boolean starting(Mob a,ManasSkillInstance s){
        int id=s.getTag()==null?0:s.getTag().getInt(NATIVE_ENTITY_TAG);
        return id==0||!(a.level().getEntity(id) instanceof BreathEntity b)||b.isRemoved();
    }
    static boolean pulse(Channel c,Combat.FieldInput in,BooleanSupplier original){
        if(PULSE.get()!=null||c.revoked||!Combat.breathAuthority(c,in))return false;
        PULSE.set(new Pulse(c,in));
        try {
            boolean keep=original.getAsBoolean();
            if(!keep||!Combat.breathAuthority(c,in)||c.body.get()==null||c.body.get().isRemoved())return false;
            return true;
        } catch(Declined decline){return false;}
        finally{PULSE.remove();}
    }
    private static final class Declined extends RuntimeException { Declined(){super(null,null,false,false);} }
    public static boolean insert(Entity e,LivingEntity a,ManasSkillInstance s,int mode,BooleanSupplier original){
        var p=PULSE.get();
        if(p==null||p.input.actor()!=a)return original.getAsBoolean();
        if(!(e instanceof FlameBreathProjectile b)||mode!=0||!p.entered||p.input.skill()!=s||p.channel.spawnTried
                ||!Combat.breathAuthority(p.channel,p.input))throw new Declined();
        p.channel.spawnTried=true;
        ((Carrier)b).aci$breathMark(new Mark(p.channel,new WeakReference<>(p.input.actor()),new WeakReference<>(p.input.target()),
            new WeakReference<>(s),p.input.owner()));
        p.channel.body=new WeakReference<>(b);
        if(!original.getAsBoolean()||!Combat.breathAuthority(p.channel,p.input)||b.isRemoved()){
            b.discard();throw new Declined();
        }
        return true;
    }
    public static Mark mark(BreathEntity b){return ((Carrier)b).aci$breathMark();}
    public static boolean scoped(BreathEntity b){var c=(Carrier)b;return c.aci$breathMark()!=null||c.aci$breathOrphan();}
    public static boolean contact(BreathEntity body,Entity e){
        if(!scoped(body))return true;
        var m=mark(body);if(m==null)return false;
        var a=m.actor.get();var t=m.target.get();var s=m.skill.get();
        return a!=null&&t!=null&&s!=null&&e==t&&m.channel.body.get()==body&&body.getOwner()==a
            &&!body.isRemoved()&&Combat.breathAuthority(m.channel,new Combat.FieldInput(a,t,s,m.owner));
    }
    public static void tick(BreathEntity b,Runnable original){
        if(!scoped(b)){original.run();return;}
        var m=mark(b);
        if(m==null||!contact(b,m.target.get())){b.discard();return;}
        var a=m.actor.get();var t=m.target.get();
        float x=a.getXRot(),y=a.getYRot(),head=a.getYHeadRot();
        try{
            a.lookAt(Anchor.EYES,t.getEyePosition());a.setYHeadRot(a.getYRot());
            original.run();
        }finally{a.setXRot(x);a.setYRot(y);a.setYHeadRot(head);}
    }
}
