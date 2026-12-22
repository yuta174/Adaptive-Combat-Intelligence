package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.intrinsic.FlameBreathSkill;
import io.github.manasmods.tensura.entity.magic.breath.*;
import io.github.manasmods.tensura.entity.monster.LizardmanEntity;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.world.phys.Vec3;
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
        boolean revoked,spawnTried,motionOffered;
        int nativeMeter;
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
        final Mob actor;final LivingEntity foe;final ManasSkillInstance skill;final int key;
        boolean storing,dispatching,entered;
        Start(Mob a,LivingEntity t,ManasSkillInstance s,int k){actor=a;foe=t;skill=s;key=k;}
    }
    private static final class Pulse {
        final Channel channel;final Combat.FieldInput input;
        final int tick;
        boolean entered;
        Pulse(Channel c,Combat.FieldInput i,int tick){channel=c;input=i;this.tick=tick;}
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance s,int key,BooleanSupplier original){
        if(START.get()!=null||PULSE.get()!=null||!starting(a,s))return false;
        if(ScopedAddonBreaths.shape(s)!=null&&(!(t instanceof Mob f)||!ScopedAddonBreaths.ready(a,f,s)))return false;
        var start=new Start(a,t,s,key);START.set(start);
        try{return original.getAsBoolean()&&start.entered;}
        finally{START.remove();}
    }
    public static boolean startingScope(LivingEntity a){var start=START.get();return start!=null&&start.actor==a;}
    public static boolean pulsingScope(LivingEntity a){var pulse=PULSE.get();return pulse!=null&&pulse.input.actor()==a;}
    public static boolean storage(LivingEntity a,ManasSkillInstance s,int k,int m,BooleanSupplier original){
        if(pulsingScope(a)||Combat.breathBusy(a))return false;
        var start=START.get();
        if(start==null||start.actor!=a||start.storing||start.skill!=s||start.key!=k||m!=mode(s))return false;
        start.storing=true;
        try{return original.getAsBoolean();}
        finally{start.storing=false;}
    }
    public static void dispatch(LivingEntity a,ManasSkillInstance s,int k,int m,Runnable original){
        var start=START.get();
        if(start==null||start.actor!=a||!start.storing||start.dispatching||start.skill!=s||start.key!=k||m!=mode(s))return;
        start.dispatching=true;
        try{
            // These exact two classes inherit ManasSkill.onPressed, an empty native method.
            if(ScopedSharedFlameBreath.matches(s)){
                if(start.entered||start.actor.getTarget()!=start.foe||!ScopedSharedFlameBreath.ready(start.actor,s))return;
                start.entered=true; // pinned Flame Domination inherits a no-op press
            }
            var route=MysticismBreathRoutes.match(s);
            if(route!=null&&route.inheritedPress()){
                if(start.entered||!MysticismBreathRoutes.ready(start.actor,s))return;
                start.entered=true;
            }
            original.run();
        }finally{start.dispatching=false;}
    }
    public static boolean enterPressed(LivingEntity a,ManasSkillInstance s,int k,int m){
        if(pulsingScope(a)||Combat.breathBusy(a))return false;
        if(!startingScope(a))return true;
        var start=START.get();
        if(!start.dispatching||start.entered||start.skill!=s||start.key!=k||m!=mode(s))return false;
        if(SalamanderFlameCounter.exact(s)&&(start.actor.getTarget()!=start.foe||!SalamanderFlameCounter.ready(start.actor,s)))return false;
        if(SerpentFireBreak.shape(s)&&(start.actor.getTarget()!=start.foe||!SerpentFireBreak.ready(start.actor,s)))return false;
        if(MysticismBreathRoutes.match(s)!=null&&!MysticismBreathRoutes.ready(start.actor,s))return false;
        if(ScopedAddonBreaths.shape(s)!=null&&(!(start.foe instanceof Mob t)||!ScopedAddonBreaths.ready(start.actor,t,s)))return false;
        start.entered=true;return true;
    }
    public static boolean enterHeld(LivingEntity a,ManasSkillInstance s,int mode){
        if(!pulsingScope(a))return !startingScope(a)&&!Combat.breathBusy(a);
        var pulse=PULSE.get();
        if(pulse.entered||pulse.input.skill()!=s||mode!=mode(s)||!Combat.breathAuthority(pulse.channel,pulse.input))return false;
        pulse.entered=true;return true;
    }
    public static boolean sharedFlameInput(LivingEntity a,ManasSkillInstance i){
        var start=START.get();var pulse=PULSE.get();
        return Combat.ownsSharedFlameHold(a,i)||ScopedSharedFlameBreath.matches(i)
            &&(start!=null&&start.actor==a&&start.skill==i||pulse!=null&&pulse.input.actor()==a&&pulse.input.skill()==i);
    }
    public static boolean enterSharedFlameHeld(LivingEntity a,ManasSkillInstance i,int tick,int mode){
        if(!sharedFlameInput(a,i))return true;
        var p=PULSE.get();
        return p!=null&&p.input.actor()==a&&p.input.skill()==i&&p.tick==0&&tick==0&&mode==0&&enterHeld(a,i,mode);
    }
    public static boolean mysticismScope(LivingEntity a){
        return a instanceof Mob&&MysticismBreathRoutes.enabled()
            &&(startingScope(a)||pulsingScope(a)||Combat.breathBusy(a));
    }
    public static boolean enterMysticismHeld(LivingEntity a,ManasSkillInstance i,int tick,int mode){
        if(!mysticismScope(a))return true;
        var pulse=PULSE.get();
        return pulse!=null&&pulse.input.actor()==a&&pulse.tick==tick&&MysticismBreathRoutes.match(i)!=null
            &&enterHeld(a,i,mode);
    }
    public static boolean meterMysticism(LivingEntity a,ManasSkillInstance i,int expectedMode,BooleanSupplier original){
        if(!mysticismScope(a))return original.getAsBoolean();
        var p=PULSE.get();
        if(p==null||p.input.actor()!=a||p.input.skill()!=i||!p.entered||p.tick!=0||p.channel.nativeMeter!=0
            ||!Combat.breathAuthority(p.channel,p.input))return true;
        var route=MysticismBreathRoutes.match(i);
        if(route==null||route.mode!=expectedMode||!MysticismBreathRoutes.canAfford(p.input.actor(),i,route))return true;
        p.channel.nativeMeter=-1;
        if(original.getAsBoolean())return true;
        p.channel.nativeMeter=1;
        return false;
    }
    public record Mark(Channel channel,WeakReference<Mob> actor,WeakReference<LivingEntity> target,
                       WeakReference<ManasSkillInstance> skill,UUID owner,boolean sharedFlame) {}
    public interface Carrier {
        Mark aci$breathMark();
        void aci$breathMark(Mark mark);
        boolean aci$breathOrphan();
    }
    private static final StandardCast.Profile ADAPTER=new StandardCast.Profile(AciApi.Role.DAMAGE,0,70,false,false,
        (a,s)->6,(a,s,r)->ObjectSelectionHelper.getTargetingEntity(a,r,false),
        FlameBreathChannel::eligible,t->null,false,TICKS);
    static final AciApi.Adapter SPIRITUAL=new StandardCast.Profile(AciApi.Role.DAMAGE,0,73,false,false,
        (a,s)->SalamanderFireBreath.RANGE,(a,s,r)->a.getTarget(),FlameBreathChannel::eligible,t->null,false,SalamanderFireBreath.LIMIT);
    static final AciApi.Adapter WIND=new StandardCast.Profile(AciApi.Role.CONTROL,1,83,false,false,
        (a,s)->DaemonWindGuard.RANGE,(a,s,r)->a.getTarget(),FlameBreathChannel::eligible,t->null,false,DaemonWindGuard.LIMIT);
    static final AciApi.Adapter COUNTER=new StandardCast.Profile(AciApi.Role.DAMAGE,0,85,false,true,
        (a,s)->SalamanderFlameCounter.RANGE,(a,s,r)->a.getTarget(),FlameBreathChannel::eligible,t->null,false,SalamanderFlameCounter.TICKS);
    static final AciApi.Adapter FIREBREAK=new StandardCast.Profile(AciApi.Role.DAMAGE,0,86,false,true,
        (a,s)->SerpentFireBreak.RANGE,(a,s,r)->a.getTarget(),FlameBreathChannel::eligible,t->null,false,SerpentFireBreak.LIMIT);
    static boolean tracked(AciApi.Adapter adapter){return adapter instanceof ScopedAddonBreaths||adapter==ScopedSharedFlameBreath.INPUT||MysticismBreathRoutes.tracked(adapter)||adapter==IntrinsicBreaths.INPUT||adapter==ADAPTER||adapter==SPIRITUAL||adapter==WIND||adapter==COUNTER||adapter==FIREBREAK;}
    static int mode(ManasSkillInstance i){var r=MysticismBreathRoutes.match(i);return r!=null?r.mode:DaemonWindGuard.shape(i)?DaemonWindGuard.MODE:0;}
    static int ticks(ManasSkillInstance i){if(ScopedAddonBreaths.shape(i)!=null)return ScopedAddonBreaths.TICKS;if(SerpentFireBreak.shape(i))return SerpentFireBreak.LIMIT;return SalamanderFlameCounter.exact(i)?SalamanderFlameCounter.TICKS:DaemonWindGuard.shape(i)?DaemonWindGuard.LIMIT:SalamanderFireBreath.shape(i)?SalamanderFireBreath.LIMIT:TICKS;}
    static AciApi.Adapter adapter(ManasSkillInstance s){return exact(s)&&Stack.VALID?ADAPTER:null;}
    static boolean exact(ManasSkillInstance s){
        return s!=null&&ID.equals(s.getSkillId())&&s.getSkill().getClass()==FlameBreathSkill.class&&s.getModes()==1;
    }
    static boolean enabled(Mob a,ManasSkillInstance s){
        return (LegacyConfig.enables(LegacyConfig.Lane.FLAME)&&Settings.flameBreath)||VerifiedLanes.flame(a,s,0);
    }
    static boolean eligible(Mob a,LivingEntity t,ManasSkillInstance s){
        if(ScopedAddonBreaths.shape(s)!=null)return t instanceof Mob f&&ScopedAddonBreaths.stable(a,f,s);
        if(ScopedSharedFlameBreath.matches(s))return t instanceof Mob f&&ScopedSharedFlameBreath.stable(a,f,s);
        if(MysticismBreathRoutes.match(s)!=null)return t instanceof Mob f&&MysticismBreathRoutes.stable(a,f,s);
        if(IntrinsicBreaths.shape(s))return t instanceof Mob f&&IntrinsicBreaths.stable(a,f,s);
        if(SalamanderFlameCounter.exact(s))return t instanceof Mob f&&SalamanderFlameCounter.stable(a,f,s);
        if(SerpentFireBreak.shape(s))return t instanceof Mob f&&SerpentFireBreak.stable(a,f,s);
        if(SalamanderFireBreath.shape(s))return t instanceof Mob f&&SalamanderFireBreath.eligible(a,f,s);
        if(DaemonWindGuard.shape(s))return t instanceof Mob f&&DaemonWindGuard.eligible(a,f,s);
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
    static boolean pulse(Channel c,Combat.FieldInput in,int tick,BooleanSupplier original){
        if(PULSE.get()!=null||c.revoked||c.motionOffered||!Combat.breathAuthority(c,in))return false;
        if(ScopedSharedFlameBreath.matches(in.skill())&&tick>0){
            var body=c.body.get();
            return body!=null&&!body.isRemoved(); // no synthetic renew; native five-tick body expires normally
        }
        // This native response spends the caster's existing Black Burn on its first held tick.
        // Let that exact short-lived body finish naturally; never synthetically renew it.
        if(SalamanderFlameCounter.exact(in.skill())){
            if(tick>0){var b=c.body.get();return b!=null&&!b.isRemoved();}
            if(!SalamanderFlameCounter.primed(in.actor()))return false;
        }
        if(SerpentFireBreak.shape(in.skill())){
            if(tick>0){var b=c.body.get();return b!=null&&!b.isRemoved();}
            if(!SerpentFireBreak.ready(in.actor(),in.skill()))return false;
        }
        PULSE.set(new Pulse(c,in,tick));
        try {
            boolean keep=original.getAsBoolean();
            if(!keep||!Combat.breathAuthority(c,in))return false;
            if((SalamanderFireBreath.shape(in.skill())&&tick<10)||(DaemonWindGuard.shape(in.skill())&&tick<DaemonWindGuard.windup(in.actor(),in.skill())))return c.body.get()==null&&!c.spawnTried;
            if(c.body.get()==null||c.body.get().isRemoved())return false;
            if(ScopedAddonBreaths.shape(in.skill())!=null&&!ScopedAddonBreaths.accepts(c.body.get(),in.actor(),in.skill(),true))return false;
            return true;
        } catch(Declined decline){return false;}
        finally{PULSE.remove();}
    }
    public static boolean enterAddonHeld(LivingEntity a,ManasSkillInstance s,int tick,int mode){
        var p=PULSE.get();
        if(p==null||p.input.actor()!=a)return !startingScope(a)&&!Combat.ownsAddonBreathHold(a,s);
        return p.input.skill()==s&&p.tick==tick&&ScopedAddonBreaths.adapter(s)!=null&&mode==0&&enterHeld(a,s,mode);
    }
    public static boolean payAddon(LivingEntity a,ManasSkillInstance s,int mode,BooleanSupplier original){
        var p=PULSE.get();if(p==null||p.input.actor()!=a)return original.getAsBoolean();
        var route=ScopedAddonBreaths.adapter(s);
        if(route==null||p.input.skill()!=s||mode!=0||p.tick!=0||p.channel.nativeMeter!=0||!p.entered
            ||!Combat.breathAuthority(p.channel,p.input)||!ScopedAddonBreaths.funded(p.input.actor(),s))return true;
        var x=io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(a);
        if(x==null)return true;
        var mp=x.getMagicule();var ap=x.getAura();p.channel.nativeMeter=-1;ScopedAddonBreaths.spent(p.input.actor());
        if(original.getAsBoolean()||io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(a)!=x
            ||Math.abs(mp-x.getMagicule()-route.mp)>1e-6||x.getAura()!=ap)return true;
        p.channel.nativeMeter=1;return !Combat.breathAuthority(p.channel,p.input);
    }
    public static boolean addonPush(LivingEntity actor,LivingEntity t){
        var p=PULSE.get();if(p==null||p.input.actor()!=actor)return true;
        var b=p.channel.body.get();
        return p.input.target()==t&&p.channel.nativeMeter==1&&ScopedAddonBreaths.shape(p.input.skill())==ScopedAddonBreaths.VELDORA
            &&b!=null&&contact(b,t);
    }
    public static boolean meter(LivingEntity a,ManasSkillInstance s,int mode,int tick,BooleanSupplier original){
        var p=PULSE.get();
        if(p==null||p.input.actor()!=a||!SalamanderFireBreath.shape(s))return original.getAsBoolean();
        if(p.input.skill()!=s||!p.entered||p.tick!=tick||mode!=0||tick!=0&&tick!=10||p.channel.nativeMeter!=tick/10
            ||!Combat.breathAuthority(p.channel,p.input))return true;
        if(original.getAsBoolean())return true; // native insufficient-resource rejection
        p.channel.nativeMeter++;
        if(tick==0)SalamanderFireBreath.LAST_METER.put(p.input.actor(),a.level().getGameTime());
        return false;
    }
    public static boolean payFireBreak(LivingEntity a,ManasSkillInstance s,int mode,BooleanSupplier original){
        var p=PULSE.get();
        if(p==null||p.input.actor()!=a)return original.getAsBoolean();
        if(!SerpentFireBreak.shape(s)||p.input.skill()!=s||mode!=0||!p.entered||p.tick!=0||p.channel.nativeMeter!=0
                ||!SerpentFireBreak.ready(p.input.actor(),s)||!Combat.breathAuthority(p.channel,p.input))return true;
        p.channel.nativeMeter=-1;
        var data=io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(a);
        double mp=data.getMagicule(),ap=data.getAura();
        if(original.getAsBoolean())return true;
        if(Math.abs(mp-data.getMagicule()-SerpentFireBreak.MP)>1e-6||data.getAura()!=ap)return true;
        p.channel.nativeMeter=1;
        SerpentFireBreak.paid(p.input.actor());
        return false;
    }
    private static final class Declined extends RuntimeException { Declined(){super(null,null,false,false);} }
    public static boolean insert(Entity e,LivingEntity a,ManasSkillInstance s,int mode,BooleanSupplier original){
        var p=PULSE.get();
        if(p==null||p.input.actor()!=a)return original.getAsBoolean();
        if(!(e instanceof BreathEntity b)||mode!=mode(s)||!p.entered||p.input.skill()!=s||p.channel.spawnTried
                ||SalamanderFireBreath.shape(s)&&(p.tick!=10||p.channel.nativeMeter!=2||b.getClass()!=FlameBreathProjectile.class
                ||b.getOwner()!=a||!sameSource(b,s)||b.getMode()!=0||b.getDamage()!=15F||b.getApCost()!=0D||b.getMpCost()!=200D)
                ||DaemonWindGuard.shape(s)&&(b.getClass()!=WindBreathProjectile.class||p.tick!=DaemonWindGuard.windup(p.input.actor(),s)
                ||b.getOwner()!=a||!sameSource(b,s)||b.getMode()!=DaemonWindGuard.MODE||b.getDamage()!=0F||b.getApCost()!=0D
                ||b.getMpCost()!=100D)
                ||SalamanderFlameCounter.exact(s)&&(!SalamanderFlameCounter.accepts(b,p.input.actor(),p.tick)||!sameSource(b,s))
                ||SerpentFireBreak.shape(s)&&(p.channel.nativeMeter!=1||!SerpentFireBreak.accepts(b,p.input.actor(),p.tick)||!sameSource(b,s))
                ||ScopedSharedFlameBreath.matches(s)&&(p.tick!=0||p.channel.nativeMeter!=0
                    ||!ScopedSharedFlameBreath.shape(b,p.input.actor(),s)||!sameSource(b,s))
                ||IntrinsicBreaths.shape(s)&&(!IntrinsicBreaths.accepts(b,p.input.actor(),s,p.tick)||!sameSource(b,s))
                ||ScopedAddonBreaths.shape(s)!=null&&(p.tick!=0||p.channel.nativeMeter!=1
                    ||!ScopedAddonBreaths.accepts(b,p.input.actor(),s,false)||!sameSource(b,s))
                ||MysticismBreathRoutes.match(s)!=null&&(p.channel.nativeMeter!=1||!MysticismBreathRoutes.accepts(b,p.input.actor(),s,mode,p.tick))
                ||MysticismBreathRoutes.match(s)==null&&ScopedAddonBreaths.shape(s)==null&&!IntrinsicBreaths.shape(s)&&!DaemonWindGuard.shape(s)&&!SalamanderFlameCounter.exact(s)&&!SerpentFireBreak.shape(s)&&!(b instanceof FlameBreathProjectile)
                ||!Combat.breathAuthority(p.channel,p.input))throw new Declined();
        p.channel.spawnTried=true;
        if(SalamanderFlameCounter.exact(s))SalamanderFlameCounter.attempted(p.input.actor());
        if(DaemonWindGuard.shape(s))DaemonWindGuard.recordAttempt(p.input.actor());
        ((Carrier)b).aci$breathMark(new Mark(p.channel,new WeakReference<>(p.input.actor()),new WeakReference<>(p.input.target()),
            new WeakReference<>(s),p.input.owner(),ScopedSharedFlameBreath.matches(s)));
        p.channel.body=new WeakReference<>(b);
        if(!original.getAsBoolean()||!Combat.breathAuthority(p.channel,p.input)||b.isRemoved()){
            b.discard();throw new Declined();
        }
        return true;
    }
    private static boolean sameSource(BreathEntity b,ManasSkillInstance source){
        // Native projectiles store a serialized copy, not the live learned instance.
        var projected=b.getSkill();
        return projected!=null&&projected.getSkill()==source.getSkill()&&projected.getSkillId().equals(source.getSkillId())
            &&projected.getMastery()==source.getMastery();
    }
    public static Mark mark(BreathEntity b){return ((Carrier)b).aci$breathMark();}
    public static boolean scoped(BreathEntity b){var c=(Carrier)b;return c.aci$breathMark()!=null||c.aci$breathOrphan();}
    public static boolean contact(BreathEntity body,Entity e){
        if(!scoped(body))return true;
        var m=mark(body);if(m==null)return false;
        var a=m.actor.get();var t=m.target.get();var s=m.skill.get();
        return a!=null&&t!=null&&s!=null&&e==t&&m.channel.body.get()==body&&body.getOwner()==a
            &&!body.isRemoved()&&(!m.sharedFlame()||ScopedSharedFlameBreath.shape(body,a,s)&&ScopedFlameBurn.permitsCounter(body,e))
            &&(ScopedAddonBreaths.shape(s)==null||ScopedAddonBreaths.accepts(body,a,s,true)&&sameSource(body,s))
            &&MysticismBreathRoutes.readyBodyForImpact(body,s)&&Combat.breathAuthority(m.channel,new Combat.FieldInput(a,t,s,m.owner));
    }
    public static void tick(BreathEntity b,Runnable original){
        if(!scoped(b)){original.run();return;}
        var m=mark(b);
        if(m==null||!contact(b,m.target.get())){b.discard();return;}
        var a=m.actor.get();var t=m.target.get();
        float x=a.getXRot(),y=a.getYRot(),head=a.getYHeadRot();
        try{
            if(m.sharedFlame()||ScopedAddonBreaths.shape(m.skill.get())!=null||MysticismBreathRoutes.match(m.skill.get())!=null||SalamanderFireBreath.shape(m.skill.get())||DaemonWindGuard.shape(m.skill.get())||SalamanderFlameCounter.exact(m.skill.get())||SerpentFireBreak.shape(m.skill.get())){
                Vec3 center=t.getBoundingBox().getCenter();
                a.lookAt(Anchor.EYES,center.add(0,a.getEyeHeight()-a.getBbHeight()/2D,0));
            }else a.lookAt(Anchor.EYES,t.getEyePosition());
            a.setYHeadRot(a.getYRot());
            original.run();
        }finally{a.setXRot(x);a.setYRot(y);a.setYHeadRot(head);}
    }
}
