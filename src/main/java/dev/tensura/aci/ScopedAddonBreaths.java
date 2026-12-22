package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.magic.breath.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Exact native mode-zero Ascension and Fox breath family. Source only. */
public enum ScopedAddonBreaths implements AciApi.Adapter {
    JESTER("ascension:imprisoned_jester","com.simplygray.tensuraaddon.skill.ImprisonedJesterSkill",2,0,10),
    VELDORA("foxablazeultimate:veldora","com.foxablazeultimate.ability.skill.veldora.VeldoraSkill",4,350,24);
    public interface Woven {}
    final ResourceLocation id;final String impl;final int modes;final double mp;final float length;
    ScopedAddonBreaths(String id,String impl,int modes,double mp,float length){
        this.id=ResourceLocation.parse(id);this.impl=impl;this.modes=modes;this.mp=mp;this.length=length;
    }
    static final int TICKS=12;
    private static final class Pins{
        static final boolean STACK=OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
        static final boolean ASCENSION=digest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6"),
            FOX=digest("foxablazeultimate","90cab0f9274f804e2e6eafac15dd1521385d317a563a0583661e089d911e5472");
        private static boolean digest(String m,String sha){
            if(!STACK)return false;try{return NightmareDiscovery.hasDigest(m,sha);}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
    }
    static ScopedAddonBreaths shape(ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof Woven)||!(i.getSkill() instanceof Skill))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.impl.equals(i.getSkill().getClass().getName())&&i.getModes()==r.modes)return r;
        return null;
    }
    static ScopedAddonBreaths adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters)return null;
        var r=shape(i);
        return r==JESTER&&Settings.ascensionJesterBreath&&Pins.ASCENSION||r==VELDORA&&Settings.foxVeldoraBreath&&Pins.FOX?r:null;
    }
    private boolean config(){
        try{
            if(this==VELDORA){
                var c=Class.forName("com.foxablazeultimate.config.VeldoraConfig",false,ScopedAddonBreaths.class.getClassLoader());
                var v=c.getMethod("settings").invoke(null);var k=v.getClass();
                return k.getField("magiculeCostBreath").getDouble(v)==350&&k.getField("breathDamage").getDouble(v)==28
                    &&k.getField("breathRange").getFloat(v)==24f&&k.getField("breathCooldown").getInt(v)==3;
            }
            var c=Class.forName("com.simplygray.tensuraaddon.AddonSkillConfig",false,ScopedAddonBreaths.class.getClassLoader());
            return ((ModConfigSpec.BooleanValue)c.getField("IMPRISONED_JESTER_ENABLED").get(null)).get()
                &&((ModConfigSpec.DoubleValue)c.getField("IMPRISONED_JESTER_CHAOS_EP_CAP").get(null)).get()==10_000_000
                &&((ModConfigSpec.DoubleValue)c.getField("IMPRISONED_JESTER_CHAOS_EP_FACTOR").get(null)).get()==.001;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private float damage(Mob a){
        if(this==VELDORA)return 28f;
        try{
            var c=Class.forName("com.simplygray.tensuraaddon.util.EpUtil",false,ScopedAddonBreaths.class.getClassLoader());
            return (float)(Math.min((double)c.getMethod("maxEp",LivingEntity.class).invoke(null,a),10_000_000)*.001);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return Float.NaN;}
    }
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final String QUARANTINE="tensura_aci_veldora_breath_failed_finish";
    private static boolean loaded(ServerLevel w,AABB a){
        return w.getWorldBorder().isWithinBounds(a)&&w.hasChunksAt(BlockPos.containing(a.minX,a.minY,a.minZ),BlockPos.containing(a.maxX,a.maxY,a.maxZ));
    }
    static boolean stable(Mob a,Mob t,ManasSkillInstance i){
        var r=adapter(i);
        if(r==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()
            ||t.isPassenger()||t.isVehicle()||!t.isPickable()||t.isInvulnerable()||a.isUsingItem()||a.isShiftKeyDown()||a.isSleeping()
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||a.distanceToSqr(t)<4||a.distanceToSqr(t)>64||!a.hasLineOfSight(t)
            ||!loaded(w,a.getBoundingBox().inflate(r.length+2))||a.isInLiquid()||t.isInLiquid()
            ||r==VELDORA&&a.getPersistentData().getBoolean(QUARANTINE)||!r.config()
            ||i.getMastery()<0||i.isMastered(a)||i.isToggled()||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()
            ||!i.canInteractSkill(a)||((Skill)i.getSkill()).getMagiculeCost(a,i,0)!=r.mp||((Skill)i.getSkill()).getAuraCost(a,i,0)!=0)return false;
        var book=SkillAPI.getSkillsFrom(a);float damage=r.damage(a);
        return book!=null&&book.getSkill(r.id).orElse(null)==i&&Float.isFinite(damage)&&damage>0;
    }
    static boolean funded(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(r==null)return false;var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=r.mp+Math.max(1,max*.1)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    static boolean ready(Mob a,Mob t,ManasSkillInstance i){
        var n=i.getTag();
        return (n==null||n.getInt("BreathEntity")==0)&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&stable(a,t,i)&&funded(a,i);
    }
    static void spent(Mob a){NEXT.put(a,a.level().getGameTime()+80);}
    static boolean accepts(BreathEntity b,Mob a,ManasSkillInstance i,boolean inserted){
        var r=adapter(i);if(r==null)return false;
        return (r==JESTER?b.getClass().getName().equals("com.simplygray.tensuraaddon.entity.ChaosSpadesProjectile")
                        :b.getClass()==ThunderBreathProjectile.class)
            &&b.getOwner()==a&&b.getMode()==0&&b.getDamage()==r.damage(a)&&b.getApCost()==0&&b.getMpCost()==r.mp
            &&b.getLength()==(inserted?r.length:10f);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 65;}
    public double range(Mob a,ManasSkillInstance i){return 8;}
    public int castTicks(Mob a,ManasSkillInstance i){return TICKS;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob m&&adapter(i)==this&&stable(a,m,i)&&funded(a,i);}
        private static final class Finish {
        final Mob a;final SkillStorage book;final ManasSkillInstance i;final int key,id;boolean entered;
        Finish(Mob a,SkillStorage book,ManasSkillInstance i,int k,int id){this.a=a;this.book=book;this.i=i;key=k;this.id=id;}
    }
    private static final ThreadLocal<Finish> FINISH=new ThreadLocal<>();
    private static boolean finishInput(Finish f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        var tag=f.i.getTag();int id=tag==null?0:tag.getInt("BreathEntity");
        return (id==0||f.id!=0&&id==f.id)&&f.book==SkillAPI.getSkillsFrom(f.a)&&f.book.getSkill(VELDORA.id).orElse(null)==f.i
            &&slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0)&&!f.i.shouldRemove()&&!f.i.onCoolDown(0);
    }
    public static boolean allowNativeEnd(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=FINISH.get();
        if(f==null||f.a!=a)return true; // only the owned ACI storage invocation is scoped here
        if(f.entered||f.i!=i||f.key!=key||mode!=0||!finishInput(f))return false;
        f.entered=true;return true;
    }
    static void finish(Mob a,SkillStorage book,ManasSkillInstance i,TickingSkill held,int key,int bodyId){
        if(shape(i)!=VELDORA||held.getSkill()!=i.getSkill()||held.getKeyNumber()!=key||held.getMode()!=0
            ||!book.getHeldSkills().contains(held)||book.getSkill(VELDORA.id).orElse(null)!=i||i.onCoolDown(0)
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||!a.isAlive())return;
        var f=new Finish(a,book,i,key,bodyId);
        if(FINISH.get()!=null||!finishInput(f))return;
        // Veldora's exact mode-zero callback only clears its own stored id and sets native cooldown.
        FINISH.set(f);try{book.handleSkillRelease(i,key,0,true);}finally{FINISH.remove();}
        if(!f.entered||!i.onCoolDown(0))quarantine(a);
    }
    static void quarantine(Mob a){a.getPersistentData().putBoolean(QUARANTINE,true);}
}
