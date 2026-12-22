package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.ZinthosConfig;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Original combat recovery through authentic ten-second Zinthos meditation. */
public enum ScopedZinthosMeditation implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.skill.unique.ZinthosSkill";
    public static final String BODY="com.github.hvnbael.trnightmare.ability.skill.unique.zinthos.ZinthosCombat";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:zinthos");
    private static final int MODE=4,SPAN=200,CD=15;
    public interface Woven{}
    public interface NativeRow {double aci$y();long aci$start();}
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);}
    private static final class Stop extends RuntimeException{Stop(){super(null,null,false,false);}}
    private static final class Flow {
        final GoblinEntity a;final Warden foe;final ManasSkillInstance i;final ServerLevel w;final Vec3 anchor;final int key,preset;
        AbilitySlot slot;TickingSkill held;Map<?,?> map;Object row;
        int last=-1,pulses;long lastPulse=Long.MIN_VALUE;
        boolean entered,pressed,motion,release,removed,cooldown,complete,failed,wholly;
        Flow(GoblinEntity a,Warden t,ManasSkillInstance i,int key,int preset){
            this.a=a;foe=t;this.i=i;w=(ServerLevel)a.level();anchor=a.position();this.key=key;this.preset=preset;
        }
    }
    private static final Map<Mob,Flow> RUN=new IdentityHashMap<>();
    private static final ThreadLocal<Flow> PRESS=new ThreadLocal<>(),HELD=new ThreadLocal<>(),RELEASE=new ThreadLocal<>();
    static ScopedZinthosMeditation adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedZinthosMeditation&&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null
            &&ID.equals(i.getSkillId())&&i.getModes()==5&&i.getSkill() instanceof TensuraSkill&&i.getSkill() instanceof Woven
            &&TYPE.equals(i.getSkill().getClass().getName())?INPUT:null;
    }
    private static boolean config(Flow f){
        var c=ZinthosConfig.get();var i=f.i;var k=(TensuraSkill)i.getSkill();
        return c!=null&&c.meditateSeconds*20==SPAN&&c.meditateComposurePerSecond==10D&&c.meditateMagiculeShare==.02D
            &&c.meditateCooldownSeconds==CD&&k.getMagiculeCost(f.a,i,MODE)==0D&&k.getAuraCost(f.a,i,MODE)==0D;
    }
    private static boolean resident(Mob a,ServerLevel w){
        return a.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(a.getId())==a&&a.isAlive()&&!a.isRemoved()&&!a.isNoAi()
            &&!a.isInvulnerable()&&!a.isInLiquid()&&!a.isPassenger()&&!a.isVehicle()&&!a.isBaby()&&w.hasChunkAt(a.blockPosition())
            &&NativeOwnership.confirmedUnowned(a)&&!NativeOrigins.changing(a)&&!SerpentLance.summoned(a)&&w.getNearestPlayer(a,48D)==null;
    }
    private static boolean original(Flow f){
        var a=f.a;var t=f.foe;var i=f.i;var w=f.w;var b=SkillAPI.getSkillsFrom(a);
        return !f.failed&&adapter(i)!=null&&config(f)&&w.getServer().isSameThread()&&a.getClass()==GoblinEntity.class&&t.getClass()==Warden.class
            &&resident(a,w)&&resident(t,w)&&a.canAttack(t)&&t.canAttack(a)&&a.getTarget()==t&&t.getTarget()==a
            &&a.distanceToSqr(t)>=16D&&a.distanceToSqr(t)<=324D&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()
            &&!a.hasInfiniteMaterials()&&!Combat.operatorDisabled(a)&&!StockCastOwnership.blocksAci(a)&&!SpellcraftPriority.blocks(a)
            &&NativeOwnership.singleOwnerLane(a,t,null)&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&i.getParentSkill()==null
            &&i.canInteractSkill(a)&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static boolean arena(Flow f,Vec3 change){
        var a=f.a;var p=a.position();var from=f.anchor;var b=a.getBoundingBox().expandTowards(change).inflate(.3D);
        return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z)&&Math.abs(p.x-from.x)<.85D&&Math.abs(p.z-from.z)<.85D
            &&p.y>from.y-.75D&&p.y<from.y+1.75D&&b.minY>=f.w.getMinBuildHeight()&&b.maxY<f.w.getMaxBuildHeight()
            &&f.w.getWorldBorder().isWithinBounds(b)&&f.w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ))
            &&(change.y<=0D||f.w.noCollision(a,a.getBoundingBox().expandTowards(change).deflate(.001D)))
            &&f.w.getEntitiesOfClass(LivingEntity.class,b,e->e!=a&&e.isAlive()).isEmpty();
    }
    private static boolean needy(Flow f){
        var e=TensuraStorages.getExistenceFrom(f.a);double max=EnergyHelper.getBaseMaxMagicule(f.a);
        return e!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(e.getMagicule())&&e.getMagicule()>=0D&&e.getMagicule()<max*.85D
            &&f.a.getHealth()>0F&&f.a.distanceToSqr(f.foe)>225D&&!f.i.onCoolDown(MODE)&&f.i.canActivateSkill(f.a,MODE)&&f.a.onGround()
            &&(f.i.getTag()==null||f.i.getTag().getInt("ZinthosWord")<2)&&arena(f,new Vec3(0,.1,0));
    }
    private static Flow draft(Mob a,LivingEntity t,ManasSkillInstance i,int key){
        if(!(a instanceof GoblinEntity g)||!(t instanceof Warden w)||!(a.level() instanceof ServerLevel)||adapter(i)==null)return null;
        var s=TensuraStorages.getAbilityFrom(a);return s==null?null:new Flow(g,w,i,key,s.getActivePreset());
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=draft(a,a.getTarget(),i,-1);return f!=null&&!RUN.containsKey(a)&&original(f)&&needy(f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a)return false;var f=RUN.get(a);if(f==null)f=draft(a,a.getTarget(),i,-1);return f!=null&&f.i==i&&original(f);
    }
    public int mode(){return MODE;} public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int castTicks(Mob a,ManasSkillInstance i){return SPAN;} public double range(Mob a,ManasSkillInstance i){return 18D;}
    public double priority(){return 67D;} public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&candidate(a,i);}
    private static boolean slot(Flow f,boolean set){
        var a=TensuraStorages.getAbilityFrom(f.a);if(a==null||a.getActivePreset()!=f.preset)return false;
        var l=a.getAbilitySlots(f.preset);if(f.key<0||f.key>=l.size())return false;
        if(set)f.slot=l.get(f.key);
        return f.slot!=null&&f.slot==l.get(f.key)&&a.isAbilityInActivePreset(f.key,f.i.getSkill(),MODE);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(t!=a)return false;var f=draft(a,a.getTarget(),i,key);var b=SkillAPI.getSkillsFrom(a);
        if(f==null||b==null||!original(f)||!needy(f)||!slot(f,true)||PRESS.get()!=null||RUN.size()>=12
            ||RUN.containsKey(a)||!b.getHeldSkills().isEmpty())return false;
        PRESS.set(f);
        try{
            if(!stock.getAsBoolean()||!f.entered||!f.pressed||f.held==null||!slot(f,false)||!original(f)
                ||b.getHeldSkills().stream().noneMatch(h->h==f.held))return false;
            RUN.put(a,f);return true;
        }catch(Stop no){return false;}
        finally{PRESS.remove();if(RUN.get(a)!=f&&f.held!=null)b.getHeldSkills().removeIf(h->h==f.held);}
    }
    public static boolean starting(LivingEntity a){var f=PRESS.get();return f!=null&&f.a==a;}
    public static boolean storage(LivingEntity a,ManasSkillInstance i,int k,int m,BooleanSupplier stock){
        var f=PRESS.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.entered||i!=f.i||k!=f.key||m!=MODE||!slot(f,false)||!original(f))return false;
        f.entered=true;return stock.getAsBoolean();
    }
    public static void actualPress(LivingEntity a,ManasSkillInstance i,int k,int m,Runnable stock){
        var f=PRESS.get();if(f==null||f.a!=a){stock.run();return;}
        if(!f.entered||f.pressed||i!=f.i||k!=f.key||m!=MODE||!slot(f,false)||!original(f))throw new Stop();
        f.pressed=true;stock.run();
    }
    public static void enroll(LivingEntity a,ManasSkill k,int key,int mode,Runnable stock){
        var f=PRESS.get();if(f==null||f.a!=a){stock.run();return;}
        var b=SkillAPI.getSkillsFrom(a);
        if(!f.pressed||f.held!=null||k!=f.i.getSkill()||key!=f.key||mode!=MODE||b==null||!b.getHeldSkills().isEmpty()
            ||!slot(f,false)||!original(f))throw new Stop();
        stock.run();
        if(b.getHeldSkills().size()!=1)throw new Stop();
        var e=b.getHeldSkills().getFirst();if(e.getDuration()!=0||!e.matches(k,mode,key))throw new Stop();
        f.held=e;
    }
    static boolean hold(Mob a,LivingEntity foe,ManasSkillInstance i,TickingSkill h,int key,BooleanSupplier stock,Runnable withdraw){
        var f=RUN.get(a);var b=SkillAPI.getSkillsFrom(a);int n=h.getDuration();
        if(f==null||b==null||f.i!=i||foe!=a||f.held!=h||key!=f.key||h.getMode()!=MODE||h.getKeyNumber()!=key
            ||!slot(f,true)||b.getHeldSkills().stream().noneMatch(q->q==h)||HELD.get()!=null)return false;
        if(n!=f.last+1||n<0||n>SPAN+2||!original(f)||!arena(f,Vec3.ZERO)||f.row!=null&&!present(f)){
            close(f,withdraw);return false;
        }
        f.last=n;f.motion=false;HELD.set(f);
        try{
            var out=stock.getAsBoolean();
            if(f.complete)return false;
            if(!out||!f.motion||!present(f)||!original(f)){close(f,withdraw);return false;}
            return true;
        }catch(Stop stop){close(f,withdraw);return false;}
        finally{HELD.remove();}
    }
    private static void close(Flow f,Runnable stock){
        if(f.row==null||!present(f)||!slot(f,false)||f.release||RELEASE.get()!=null)return;
        f.release=true;RELEASE.set(f);try{stock.run();}catch(Stop no){}finally{RELEASE.remove();}
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=RUN.get(a);if(f==null||f.i!=i)return;
        RUN.remove(a,f);if(present(f))f.map.remove(a.getUUID());f.failed=!f.complete;
    }
    public static void nativeReleaseGuard(LivingEntity a,ManasSkillInstance i,int age,int key,int mode){
        var f=RELEASE.get();if(f==null||f.a!=a)return;
        if(f.i!=i||key!=f.key||mode!=MODE||age!=f.held.getDuration()||!present(f)||!slot(f,false))throw new Stop();
    }
    private static boolean present(Flow f){return f.row!=null&&f.map!=null&&f.map.get(f.a.getUUID())==f.row;}
    public static Object startMeditation(Map<?,?> map,Object key,Object row,ManasSkillInstance i,LivingEntity a,int modeAge,Supplier<Object> stock){
        var f=HELD.get();if(f==null||a!=f.a)return stock.get();
        if(i!=f.i||modeAge!=0||f.last!=0||f.row!=null||!original(f)||!slot(f,false)||!f.a.getUUID().equals(key)||map.containsKey(key)
            ||!(row instanceof NativeRow n)||n.aci$y()!=a.getY()||n.aci$start()!=f.w.getGameTime())throw new Stop();
        var old=stock.get();if(old!=null||map.get(key)!=row)throw new Stop();
        f.row=row;f.map=map;return null;
    }
    public static void move(LivingEntity a,double x,double y,double z,Runnable stock){
        var f=HELD.get();if(f==null||f.a!=a){stock.run();return;}
        if(!present(f)||!original(f)||!slot(f,false)||f.motion||x!=0D||z!=0D||!Double.isFinite(y)||Math.abs(y)>.1000001D
            ||!arena(f,new Vec3(x,y,z)))throw new Stop();
        f.motion=true;stock.run();
    }
    public static boolean afterMove(LivingEntity a){var f=HELD.get();return f==null||f.a!=a||f.motion&&present(f)&&original(f)&&slot(f,false);}
    public static void credit(IExistence ep,double value,Runnable stock,LivingEntity a){
        var f=HELD.get();if(f==null||f.a!=a){stock.run();return;}
        long now=f.w.getGameTime(),dt=now-((NativeRow)f.row).aci$start();double before=ep.getMagicule(),max=EnergyHelper.getBaseMaxMagicule(a);
        if(!afterMove(a)||TensuraStorages.getExistenceFrom(a)!=ep||!Double.isFinite(before)||!Double.isFinite(max)
            ||before<0D||value!=Math.min(max,before+max*.02D)||value<before||dt<=0||dt>SPAN||dt%20!=0||f.lastPulse==now)
            throw new Stop();
        f.lastPulse=now;stock.run();if(ep.getMagicule()!=value)throw new Stop();if(value>before)f.pulses++;
    }
    public static Object remove(Map<?,?> map,Object key,ManasSkillInstance i,LivingEntity a,Supplier<Object> stock){
        var f=RELEASE.get();if(f==null)f=HELD.get();if(f==null||f.a!=a)return stock.get();
        if(i!=f.i||map!=f.map||!f.a.getUUID().equals(key)||!present(f)||f.removed||!slot(f,false))return null;
        if(!f.release){
            long elapsed=f.w.getGameTime()-((NativeRow)f.row).aci$start();
            if(!afterMove(a)||elapsed<SPAN||elapsed>SPAN+1)throw new Stop();
            f.wholly=true;
        }
        var out=stock.get();f.removed=out==f.row&&!map.containsKey(key);return out;
    }
    public static void composure(ManasSkillInstance i,double value,LivingEntity a,Runnable stock){
        var f=HELD.get();if(f==null||f.a!=a){stock.run();return;}
        if(i!=f.i||!afterMove(a)||!Double.isFinite(value))throw new Stop();stock.run();
    }
    public static void cooldown(ManasSkillInstance i,int cd,int mode,Runnable stock,LivingEntity a){
        var f=RELEASE.get();if(f==null)f=HELD.get();if(f==null||f.a!=a){stock.run();return;}
        if(i!=f.i||!f.removed||f.cooldown||cd!=CD||mode!=MODE||!slot(f,false))return;
        stock.run();f.cooldown=i.getCoolDown(MODE)==CD;
        f.complete=f.wholly&&f.cooldown&&f.pulses>0&&i.getTag()!=null&&i.getTag().getInt("ZinthosWord")==2
            &&i.getTag().getLong("ZinthosLastWord")==f.w.getGameTime();
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(RUN.values()))if(f.a==e.getEntity()||f.foe==e.getEntity())finish(f.a,f.i);
    }
    static void stopped(ServerStoppedEvent e){
        for(var f:List.copyOf(RUN.values()))if(f.w.getServer()==e.getServer())finish(f.a,f.i);
    }
}
