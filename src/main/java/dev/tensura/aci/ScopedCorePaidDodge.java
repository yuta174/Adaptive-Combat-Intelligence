package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Selected NPC dodge attributes from existing native paid toggles, no misc skill effects. */
public final class ScopedCorePaidDodge {
    public static final String EYE="io.github.manasmods.tensura.ability.skill.extra.AllSeeingEyeSkill",
        SNIPER="io.github.manasmods.tensura.ability.skill.unique.SniperSkill",
        MATH="io.github.manasmods.tensura.ability.skill.unique.MathematicianSkill";
    public interface Woven {}
    public interface SavedGuard {}
    private static boolean savingWoven(){return SavedGuard.class.isAssignableFrom(ManasSkillInstance.class);}
    private enum Route {
        EYE("all_seeing_eye",ScopedCorePaidDodge.EYE,1,10D,5F),
        SNIPER("sniper",ScopedCorePaidDodge.SNIPER,2,100D,.25F),
        MATH("mathematician",ScopedCorePaidDodge.MATH,1,0D,0F);
        final ResourceLocation id;final String type;final int modes;final double base;final float factor;
        Route(String p,String type,int modes,double base,float factor){
            this.id=ResourceLocation.fromNamespaceAndPath("tensura",p);this.type=type;this.modes=modes;this.base=base;this.factor=factor;
        }
        double bill(){return base*factor;}
        boolean paidPoll(){return this!=MATH;}
    }
    private static final Map<Mob,Lease> LIVE=new IdentityHashMap<>();
    private static final Map<ManasSkillInstance,Lease> SKILLS=Collections.synchronizedMap(new IdentityHashMap<>());
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Lease> CHANGE=new ThreadLocal<>(), TICK=new ThreadLocal<>();
    private static final class Lease {
        final Route r;final Mob a,t;final ManasSkillInstance i;final SkillStorage book;final ServerLevel w;
        final long born;final int due;final AttributeInstance melee,ranged;
        AttributeModifier close,shoot;
        volatile boolean rejected;
        boolean closing,established,billed,attempt,expectedSet;
        Lease(Route r,Mob a,Mob t,ManasSkillInstance i,SkillStorage b){
            this.r=r;this.a=a;this.t=t;this.i=i;book=b;w=(ServerLevel)a.level();born=w.getGameTime();
            int now=w.getServer().getTickCount();due=now+100-Math.floorMod(now,100);
            melee=a.getAttribute(TensuraAttributes.AUTO_MELEE_DODGE_CHANCE);
            ranged=a.getAttribute(TensuraAttributes.AUTO_PROJECTILE_DODGE_CHANCE);
        }
        boolean slot(){return SkillAPI.getSkillsFrom(a)==book&&book.getSkill(r.id).orElse(null)==i;}
        boolean owned(){
            return close!=null&&shoot!=null&&melee.getModifier(r.id)==close&&ranged.getModifier(r.id)==shoot
                &&melee.getBaseValue()==0D&&ranged.getBaseValue()==0D
                &&melee.getModifiers().size()==1&&ranged.getModifiers().size()==1;
        }
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&(Settings.scopedCorePaidDodge||Settings.scopedCoreMathDodge)
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&savingWoven();
    }
    private static boolean tune(Route r,Mob a,ManasSkillInstance i){
        if((r.paidPoll()?!Settings.scopedCorePaidDodge:!Settings.scopedCoreMathDodge)||!(i.getSkill() instanceof Skill s)||!(s instanceof Woven)||!r.id.equals(i.getSkillId())
            ||!r.type.equals(s.getClass().getName())||i.getModes()!=r.modes
            ||s.getMagiculeCost(a,i,0)!=r.base||s.getAuraCost(a,i,0)!=0D)return false;
        if(r==Route.EYE){
            var c=ConfigRegistry.getConfig(ExtraSkillConfig.class).AllSeeingEye;
            return c!=null&&c.meleeDodge==10D&&c.projectileDodge==10D&&c.dodgeInvulnerability==1&&i.isMastered(a);
        }
        if(r==Route.MATH){
            var c=ConfigRegistry.getConfig(UniqueSkillConfig.class).Mathematician;
            return c!=null&&c.meleeDodge==10D&&c.projectileDodge==10D&&i.isMastered(a)
                &&i.getMaxMastery()>0&&i.getMastery()==i.getMaxMastery();
        }
        var c=ConfigRegistry.getConfig(UniqueSkillConfig.class).Sniper;
        return c!=null&&c.meleeDodge==10D&&c.projectileDodge==10D&&c.magiculeCostWeapon==100&&!i.isMastered(a);
    }
    private static boolean pair(Mob a,Mob t){
        if(!enabled()||a.getClass()!=GoblinEntity.class||t==null||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||t.isInvulnerable()
            ||a.getTarget()!=t||t.getTarget()!=a||a.isAlliedTo(t)||t.isAlliedTo(a)||a.isInLiquid()||t.isInLiquid()
            ||!a.hasLineOfSight(t)||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||TensuraStorages.getPlayerDataFrom(a)!=null
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!Combat.ordinaryMovementMob(a))return false;
        return t.getClass()==Zombie.class&&a.distanceToSqr(t)<=16D
            ||t.getClass()==Skeleton.class&&a.distanceToSqr(t)<=144D&&t.getMainHandItem().is(Items.BOW);
    }
    private static boolean stored(Lease f){
        return !f.rejected&&f.slot()&&pair(f.a,f.t)&&tune(f.r,f.a,f.i)&&!f.i.shouldRemove()&&!f.i.isSubInstance()
            &&!f.i.isTemporarySkill()&&Double.isFinite(f.i.getMastery())&&f.i.getMastery()>=0D
            &&f.i.canInteractSkill(f.a)&&f.i.canBeToggled(f.a);
    }
    private static boolean valid(Lease f){
        long age=f.w.getGameTime()-f.born;
        return !f.closing&&age>=0&&age<64&&f.established&&f.i.isToggled()&&f.owned()&&stored(f)&&LIVE.get(f.a)==f;
    }
    private static boolean vacant(Lease f){
        return stored(f)&&f.book.getLearnedSkills().size()<=128&&f.book.getHeldSkills().isEmpty()
            &&f.book.getLearnedSkills().stream().noneMatch(ManasSkillInstance::isToggled)
            &&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0)&&(!f.r.paidPoll()||budget(f)!=null)
            &&f.melee!=null&&f.ranged!=null&&f.melee.getBaseValue()==0D&&f.ranged.getBaseValue()==0D
            &&f.melee.getModifiers().isEmpty()&&f.ranged.getModifiers().isEmpty();
    }
    private static io.github.manasmods.tensura.storage.ep.IExistence budget(Lease f){
        if(!f.a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return null;
        var e=TensuraStorages.getExistenceFrom(f.a);double max=f.a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return e!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=f.r.bill()+Math.max(1D,max*.1D)?e:null;
    }
    static boolean start(Mob a,LivingEntity t,SkillStorage b){
        if(!Settings.scopedCorePaidDodge&&!Settings.scopedCoreMathDodge||!(t instanceof Mob foe)||!pair(a,foe)||a.getHealth()>=a.getMaxHealth()*.9F
            ||LIVE.containsKey(a)||LIVE.size()>=32||CHANGE.get()!=null||TICK.get()!=null
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        int offset=Math.floorMod(((ServerLevel)a.level()).getServer().getTickCount(),100);
        for(var r:Route.values()){
            if(r.paidPoll()&&(offset<72||offset>94))continue;
            var i=b.getSkill(r.id).orElse(null);if(i==null)continue;
            var f=new Lease(r,a,foe,i,b);if(!vacant(f))continue;
            NEXT.put(a,f.born+160);CHANGE.set(f);
            try{
                boolean invoked=ExtraToggles.change(a,b,i,true,()->{
                    if(!vacant(f))return false;
                    f.expectedSet=true;LIVE.put(a,f);SKILLS.put(i,f);return true;
                });
                f.established=invoked&&!f.expectedSet&&f.owned()&&stored(f)&&!f.rejected;
                if(!f.r.paidPoll()&&f.established)f.billed=true; // this native stance has no fee path
                return f.established;
            }catch(RuntimeException|LinkageError rejected){return false;}
            finally{CHANGE.remove();if(!f.established&&LIVE.get(a)==f)retire(f);}
        }
        return false;
    }
    public static boolean suppress(ManasSkillInstance i,LivingEntity a){
        var f=CHANGE.get();
        return f!=null&&f.a==a&&f.i==i&&LIVE.get(a)==f;
    }
    public static void add(AttributeInstance stat,AttributeModifier mod,ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=CHANGE.get();
        if(!suppress(i,a)){stock.run();return;}
        if(f.closing||f.expectedSet||mod==null||!f.r.id.equals(mod.id())||mod.amount()!=10D
            ||mod.operation()!=AttributeModifier.Operation.ADD_VALUE||stat!=f.melee&&stat!=f.ranged
            ||stat.getModifier(mod.id())!=null||stat.getBaseValue()!=0D||!stat.getModifiers().isEmpty()||!stored(f))return;
        // Same provider-made modifier and vanilla attribute semantics; storage is
        // transient because this is an isolated one-poll NPC lease.
        stat.addOrUpdateTransientModifier(mod);
        if(stat.getModifier(mod.id())==mod){if(stat==f.melee)f.close=mod;else f.shoot=mod;}
    }
    public static boolean remove(AttributeInstance stat,ResourceLocation id,ManasSkillInstance i,LivingEntity a,BooleanSupplier stock){
        if(!suppress(i,a))return stock.getAsBoolean();
        var f=CHANGE.get();var actual=stat.getModifier(id);
        return f.closing&&f.r.id.equals(id)&&actual!=null
            &&(stat==f.melee&&f.close==actual||stat==f.ranged&&f.shoot==actual)&&stock.getAsBoolean();
    }
    public static void set(ManasSkillInstance i,boolean value){
        var f=SKILLS.get(i);
        if(f==null)return;
        if(!f.w.getServer().isSameThread()){f.rejected=true;return;}
        if(CHANGE.get()==f&&f.expectedSet&&value!=f.closing){f.expectedSet=false;return;}
        if(TICK.get()==f&&!value){f.closing=true;return;}
        f.rejected=true;detach(f);removeOwn(f); // foreign setter retains its own native bit and session
    }
    public static boolean serialized(ManasSkillInstance i,String k,boolean stock){
        return stock&&(!"Toggled".equals(k)||!SKILLS.containsKey(i));
    }
    public static void beforeDeserialize(ManasSkillInstance i){
        var f=SKILLS.get(i);if(f!=null){f.rejected=true;if(f.w.getServer().isSameThread()){detach(f);removeOwn(f);}}
    }
    public static boolean extraStudyTick(ManasSkillInstance i,LivingEntity a){
        var f=SKILLS.get(i);
        return f==null||f.a!=a||f.r!=Route.MATH; // approved defense-only borrowed stance, never skill study
    }
    public static void nativePoll(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=SKILLS.get(i);if(f==null||a!=f.a){stock.run();return;}
        if(TICK.get()!=null||CHANGE.get()!=null||!valid(f)||f.w.getServer().getTickCount()!=f.due||f.billed)return;
        TICK.set(f);CHANGE.set(f);
        try{stock.run();}
        finally{
            CHANGE.remove();TICK.remove();
            if(!f.billed||!f.i.isToggled()||!valid(f))retire(f);
        }
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,float factor,BooleanSupplier stock){
        var f=TICK.get();if(f==null||f.a!=a||f.i!=i)return stock.getAsBoolean();
        if(!valid(f)||f.attempt||f.billed||mode!=0||factor!=f.r.factor||f.w.getServer().getTickCount()!=f.due)return true;
        var e=budget(f);if(e==null)return true;
        f.attempt=true;double mp=e.getMagicule(),ap=e.getAura();
        f.billed=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==e
            &&Math.abs(mp-e.getMagicule()-f.r.bill())<1.e-5&&ap==e.getAura();
        return !f.billed||!valid(f);
    }
    public static double read(LivingEntity who,Holder<Attribute> attr,DamageSource source,Projectile p,DoubleSupplier stock){
        if(!(who instanceof Mob a))return stock.getAsDouble();
        var f=LIVE.get(a);if(f==null)return stock.getAsDouble();
        boolean ranged=attr==TensuraAttributes.AUTO_PROJECTILE_DODGE_CHANCE;
        if(!ranged&&attr!=TensuraAttributes.AUTO_MELEE_DODGE_CHANCE)return stock.getAsDouble();
        if(CHANGE.get()==f){
            var stat=ranged?f.ranged:f.melee;var own=ranged?f.shoot:f.close;
            // A native callback can observe the attribute only after its one
            // authenticated payment; foreign attrs and stock remain untouched.
            return own!=null&&stat.getModifier(f.r.id)==own&&stat.getModifiers().size()==1&&stat.getBaseValue()==0D
                ?0D:stock.getAsDouble();
        }
        if(!valid(f)){retire(f);return stock.getAsDouble();}
        boolean original=ranged?p!=null&&p.getClass()==Arrow.class&&p.getOwner()==f.t
            :source!=null&&source.is(DamageTypes.MOB_ATTACK)&&source.getEntity()==f.t&&source.getDirectEntity()==f.t;
        return f.billed&&original?stock.getAsDouble():0D;
    }
    private static void detach(Lease f){LIVE.remove(f.a,f);SKILLS.remove(f.i,f);}
    private static void removeOwn(Lease f){
        if(f.close!=null&&f.melee.getModifier(f.r.id)==f.close)f.melee.removeModifier(f.r.id);
        if(f.shoot!=null&&f.ranged.getModifier(f.r.id)==f.shoot)f.ranged.removeModifier(f.r.id);
    }
    private static void retire(Lease f){
        if(CHANGE.get()==f||TICK.get()==f){f.rejected=true;return;}
        if(LIVE.get(f.a)!=f)return;
        CHANGE.set(f);f.closing=true;
        try{
            if(f.slot()&&f.i.isToggled()){
                f.expectedSet=true;f.i.setToggled(false);f.i.onToggleOff(f.a);f.book.checkAndMarkDirty(f.i);
            }
        }finally{try{removeOwn(f);}finally{detach(f);CHANGE.remove();}}
    }
    static void post(ServerTickEvent.Post e){
        for(var f:new ArrayList<>(LIVE.values()))if(f.w.getServer()==e.getServer()
            &&(!valid(f)||!f.billed&&f.w.getServer().getTickCount()>f.due))retire(f);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:new ArrayList<>(LIVE.values()))if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)retire(f);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:new ArrayList<>(LIVE.values()))if(e.getEntity()==f.a||e.getEntity()==f.t)retire(f);
    }
    static void stopped(ServerStoppedEvent e){for(var f:new ArrayList<>(LIVE.values()))if(f.w.getServer()==e.getServer())retire(f);}
    private ScopedCorePaidDodge(){}
}
