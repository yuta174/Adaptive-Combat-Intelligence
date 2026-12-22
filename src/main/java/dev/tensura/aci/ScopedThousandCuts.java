package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.battlewill.NightmareBattlewillArtsConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/** A native held Thousand Cuts opening: three measured native slashes and, if still authorized, actual native release. */
public enum ScopedThousandCuts implements AciApi.Adapter {
    INPUT;
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.battlewill.ThousandCutsSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:thousand_cuts");
    private static final int LAST=6;
    private static final double SLASH=600D,FINISH=4000D;
    private static final String ACTIVE="ThousandActive",DONE="ThousandDone",COUNT="ThousandCount",LAST_HELD="ThousandLastHeld";
    private static final String OWN="TensuraAciThousandCutsNativeV1";
    public interface Hook{}
    private static final class Profile{static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final WeakHashMap<Mob,Trail> TRAILS=new WeakHashMap<>();
    private static final ThreadLocal<Trail> PRESS=new ThreadLocal<>();
    private static final ThreadLocal<Pulse> INPUTS=new ThreadLocal<>();
    private static final class Trail {
        final Mob actor,foe;final ManasSkillInstance i;final ServerLevel world;final long born;final int key;
        int last=-1,paid;boolean entered,revoked;
        Trail(Mob a,Mob t,ManasSkillInstance i,int key){
            actor=a;foe=t;this.i=i;this.key=key;world=(ServerLevel)a.level();born=world.getGameTime();
        }
        boolean exactTag(){return i.getOrCreateTag().getBoolean(OWN);}
        boolean slot(){
            var slots=TensuraStorages.getAbilityFrom(actor);
            return slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),0);
        }
        boolean active(){
            return !revoked&&exactTag()&&actor.level()==world&&world.getGameTime()>=born&&world.getGameTime()-born<=LAST+3
                &&slot()&&live(actor,foe,i,true);
        }
    }
    private static final class Pulse {
        final Trail t; final int tick;
        final boolean release,allowFinisher;
        boolean entered,billing,attempted,billed,scanned,selected,wrote,hit;
        final float nominal;
        Pulse(Trail t,int tick,boolean release,boolean allowFinisher){
            this.t=t;this.tick=tick;this.release=release;this.allowFinisher=allowFinisher;
            nominal=(float)(12D+t.actor.getAttributeValue(Attributes.ATTACK_DAMAGE)*.3D);
        }
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.thousandCuts
            &&!Settings.legacyNativeAdapters&&Profile.EXACT&&StockCastOwnership.pinnedPair()
            &&i!=null&&i.getModes()==1&&ID.equals(i.getSkillId())&&i.getSkill() instanceof Hook&&IMPL.equals(i.getSkill().getClass().getName());
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var root=ConfigRegistry.getConfig(NightmareBattlewillArtsConfig.class);if(root==null)return false;
        var c=root.ThousandCuts;
        return c!=null&&c.learningAuraCost==10000&&c.auraCostPerSlash==SLASH&&c.finisherAuraCost==FINISH
            &&c.slashInterval==3&&c.maxSlashes==20&&c.arcRange==3&&c.arcHalfAngle==60&&c.slashDamage==12
            &&c.slashAttackMultiplier==.3&&c.finisherDamage==70&&c.finisherAttackMultiplier==1&&c.finisherRange==12
            &&c.finisherWidth==4&&c.finisherSpeed==1.5&&c.minSlashesForFinisher==3&&c.cooldownSeconds==12
            &&i.getSkill() instanceof TensuraSkill s&&s.getMagiculeCost(a,i,0)==0D&&s.getAuraCost(a,i,0)==SLASH;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i,boolean arc){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()||a.isNoAi()||t.isNoAi()||a.isBaby()||t.isBaby()
            ||t.isInvulnerable()||!t.isPickable()||t.isAlliedTo(a)||a.isAlliedTo(t)||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)>(arc?9D:144D)||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||DragonForceModes.carrying(a)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!DragonDashes.floorPose(a)||!DragonDashes.floorPose(t)
            ||!a.getMainHandItem().is(Items.IRON_SWORD)||!a.getOffhandItem().isEmpty()||a.isUsingItem()||a.isSleeping()
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||!config(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);var attack=a.getAttributeValue(Attributes.ATTACK_DAMAGE);
        return book!=null&&book.getSkill(ID).orElse(null)==i&&Double.isFinite(attack)&&attack>0&&attack<=96;
    }
    static boolean bodyLive(Mob a,Mob t,ManasSkillInstance i){return live(a,t,i,false);}
    private static boolean funded(Mob a,double due){
        var ep=TensuraStorages.getExistenceFrom(a);double cap=EnergyHelper.getMaxAura(a);
        return ep!=null&&Double.isFinite(ep.getAura())&&Double.isFinite(ep.getMagicule())&&Double.isFinite(cap)
            &&cap>0&&ep.getAura()>=due+Math.max(1D,.10*cap);
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean arc(Mob a,Mob t){
        var box=a.getBoundingBox().inflate(3D);
        var delta=t.position().add(0,t.getBbHeight()*.5,0).subtract(a.position().add(0,a.getBbHeight()*.5,0));
        double reach=3D+t.getBbWidth()*.5, horizontal=delta.horizontalDistanceSqr();
        return loaded((ServerLevel)a.level(),box)&&box.intersects(t.getBoundingBox())&&delta.lengthSqr()<=reach*reach&&horizontal>.25
            &&delta.multiply(1,0,1).normalize().dot(a.getLookAngle().multiply(1,0,1).normalize())>=Math.cos(Math.toRadians(60D));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&live(a,t,i,true)&&!TRAILS.containsKey(a)
            &&!i.getOrCreateTag().getBoolean(ACTIVE)&&!i.getOrCreateTag().getBoolean(OWN)
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&funded(a,SLASH*3+FINISH);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i)||!(t instanceof Mob foe))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return arc(a,foe);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return LAST+1;}
    public double priority(){return 74;}
    public double range(Mob a,ManasSkillInstance i){return 3D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        if(PRESS.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var tr=new Trail(a,foe,i,key);if(!tr.slot())return false;
        boolean began=false;PRESS.set(tr);
        try{
            boolean dispatched=original.getAsBoolean();
            var tag=i.getOrCreateTag();
            if(!dispatched||!tr.entered||tr.revoked||!tag.getBoolean(ACTIVE)||tag.getBoolean(DONE)
                ||tag.getInt(COUNT)!=0||tag.getLong(LAST_HELD)!=tr.born||!live(a,foe,i,true))return false;
            tag.putBoolean(OWN,true);i.markDirty();TRAILS.put(a,tr);began=true;return true;
        }finally{if(!began&&tr.entered){var tag=i.getOrCreateTag();if(tag.getBoolean(ACTIVE)&&tag.getLong(LAST_HELD)==tr.born){
            tag.putBoolean(OWN,true);cleanup(tr,0);
        }}PRESS.remove();}
    }
    public static boolean beforePress(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var tr=PRESS.get();
        if(tr!=null&&tr.actor==a)return !tr.entered&&tr.i==i&&tr.key==key&&mode==0&&tr.slot()
            &&Combat.authorizesDirectPress(tr.actor,tr.foe,tr.i,0)&&live(tr.actor,tr.foe,tr.i,true)&&(tr.entered=true);
        if(a instanceof Mob mob&&i.getOrCreateTag().getBoolean(OWN)){
            var own=TRAILS.get(mob);
            if(own!=null&&own.i==i){own.revoked=true;TRAILS.remove(mob);}
            i.getOrCreateTag().remove(OWN);i.markDirty(); // Genuine native claimant takes over its own activation.
        }
        return true;
    }
    static boolean hold(Mob a,LivingEntity foe,ManasSkillInstance i,int key,int held,BooleanSupplier realHeld,Runnable release){
        var t=TRAILS.get(a);
        if(t==null||t.i!=i||t.foe!=foe||t.key!=key||held<0||held>LAST||t.last+1!=held||!t.active()
            ||INPUTS.get()!=null||!i.getOrCreateTag().getBoolean(ACTIVE)||i.onCoolDown(0)||!i.canActivateSkill(a,0))return false;
        a.lookAt(Anchor.EYES,t.foe.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        if(!arc(a,t.foe)||!funded(a,SLASH*(3-t.paid)+FINISH))return false;
        t.last=held;var p=new Pulse(t,held,false,false);INPUTS.set(p);
        boolean result;
        try{result=realHeld.getAsBoolean();}
        finally{INPUTS.remove();}
        if(!result||!p.entered||t.revoked||!t.active()||held%3==0&&(!p.billed||!p.selected||!p.hit))return false;
        if(held<LAST)return true;
        if(t.paid==3&&i.getOrCreateTag().getInt(COUNT)==3){
            var out=new Pulse(t,held,true,true);INPUTS.set(out);
            try{ScopedNightmareCleaveBody.finisher(a,t.foe,i,key,release);}
            finally{INPUTS.remove();}
        }
        return false;
    }
    public static boolean beforeHeld(LivingEntity a,ManasSkillInstance i,int held,int mode){
        var p=INPUTS.get();
        if(p==null||p.t.actor!=a)return !i.getOrCreateTag().getBoolean(OWN);
        return !p.release&&!p.entered&&p.t.i==i&&mode==0&&held==p.tick&&p.t.active()&&(p.entered=true);
    }
    public static boolean beforeRelease(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var p=INPUTS.get();
        if(p==null||p.t.actor!=a)return !i.getOrCreateTag().getBoolean(OWN);
        return p.release&&p.t.i==i&&p.t.key==key&&mode==0&&p.t.exactTag();
    }
    static boolean finisherReady(Mob a,ManasSkillInstance i,int key,boolean requirePaid){
        var p=INPUTS.get();
        return p!=null&&p.release&&p.allowFinisher&&(!requirePaid||p.billed)&&a==p.t.actor&&i==p.t.i&&key==p.t.key
            &&p.t.active()&&p.t.paid==3&&i.getOrCreateTag().getInt(COUNT)==3;
    }
    public static boolean fee(LivingEntity a,double mp,double aura,boolean release,BooleanSupplier nativeFee){
        var p=INPUTS.get();if(p==null||p.t.actor!=a)return nativeFee.getAsBoolean();
        var t=p.t;
        if(p.billing||p.attempted||p.release!=release||!t.active()||mp!=0||aura!=(release?FINISH:SLASH)||!funded(t.actor,aura)
            ||(release?!p.allowFinisher||t.paid!=3||!ScopedNightmareCleaveBody.finisherCanCommit(t.actor,t.i,t.key)
                :!p.entered||p.tick%3!=0||t.paid!=p.tick/3||!arc(t.actor,t.foe)))return true;
        var ep=TensuraStorages.getExistenceFrom(a);var before=ep.getAura();var beforeMp=ep.getMagicule();
        p.attempted=true;p.billing=true;
        try{
            if(nativeFee.getAsBoolean())return true;
            p.billed=TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(before-ep.getAura()-aura)<1e-5&&beforeMp==ep.getMagicule();
            if(!release&&p.billed)t.paid++;
            return !p.billed||!t.active();
        }finally{p.billing=false;}
    }
    public static List<LivingEntity> select(LivingEntity a,AABB bounds,Supplier<List<LivingEntity>> original){
        var p=INPUTS.get();if(p==null||p.t.actor!=a)return original.get();
        var t=p.t;
        if(p.release||!p.billed||p.scanned||!t.active()||!bounds.equals(t.actor.getBoundingBox().inflate(3D))||!arc(t.actor,t.foe))return List.of();
        p.scanned=true;
        for(var e:original.get())if(e==t.foe&&t.active()){p.selected=true;return List.of(t.foe);}
        return List.of();
    }
    public static void frames(LivingEntity a,LivingEntity t,int n,Runnable original){
        var p=INPUTS.get();if(p==null||p.t.actor!=a){original.run();return;}
        if(n==0&&t==p.t.foe&&p.selected&&!p.wrote&&!p.hit&&p.t.active()){p.wrote=true;original.run();}
    }
    public static boolean hit(LivingEntity a,LivingEntity t,DamageSource src,float amount,BooleanSupplier original){
        var p=INPUTS.get();if(p==null||p.t.actor!=a)return original.getAsBoolean();
        if(t!=p.t.foe||!p.selected||!p.wrote||p.hit||!p.t.active()||amount!=p.nominal||src==null||src.getEntity()!=a
            ||!src.is(TensuraDamageTypes.AURA_SLASH)||!(src instanceof TensuraDamageSource ability)
            ||ability.tensura$getAbilityInstance()!=p.t.i||ability.tensura$getAbilityMode()!=0)return false;
        p.hit=true;return original.getAsBoolean();
    }
    private static void cleanup(Trail t,int held){
        if(!t.exactTag())return;
        if(INPUTS.get()!=null)return;
        var p=new Pulse(t,held,true,false);INPUTS.set(p);
        try{if(t.i.getOrCreateTag().getBoolean(ACTIVE))t.i.onRelease(t.actor,Math.max(0,held),t.key,0);}
        finally{
            INPUTS.remove();t.i.getOrCreateTag().remove(OWN);t.i.markDirty();
        }
    }
    static void finish(Mob a,ManasSkillInstance i,int held){
        var t=TRAILS.get(a);if(t==null||t.i!=i)return;
        TRAILS.remove(a);t.revoked=true;
        var book=SkillAPI.getSkillsFrom(a);
        if(a.level()==t.world&&a.isAlive()&&book!=null&&book.getSkill(ID).orElse(null)==i)cleanup(t,held);
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var a=e.getEntity();var next=e.getNewAboutToBeSetTarget();var p=PRESS.get();
        if(p!=null&&(a==p.actor&&next!=p.foe||a==p.foe&&next!=p.actor))p.revoked=true;
        for(var t:TRAILS.values())if(t.world==w&&(a==t.actor&&next!=t.foe||a==t.foe&&next!=t.actor))t.revoked=true;
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var a=e.getEntity();
        for(var t:TRAILS.values())if(t.world==w&&(a==t.actor||a==t.foe))t.revoked=true;
        if(a instanceof Mob m){var t=TRAILS.remove(m);if(t!=null&&m.isAlive())cleanup(t,t.last);}
    }
    static void pre(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre e){
        if(!(e.getEntity() instanceof GoblinEntity a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var t=TRAILS.get(a);
        if(t==null||INPUTS.get()!=null)return;
        if(t.revoked||t.world!=w||w.getGameTime()-t.born>LAST+3||!live(a,t.foe,t.i,true))
            finish(a,t.i,t.last);
    }
    static void join(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
        if(e.getEntity().getClass()!=GoblinEntity.class||!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread()||!Profile.EXACT)return;
        var a=(Mob)e.getEntity();var book=SkillAPI.getSkillsFrom(a);var i=book==null?null:book.getSkill(ID).orElse(null);
        if(i==null||!(i.getSkill() instanceof Hook)||!IMPL.equals(i.getSkill().getClass().getName())||!i.getOrCreateTag().getBoolean(OWN))return;
        cleanup(new Trail(a,a,i,0),0); // Proved old ACI token; restore only through native no-finisher cleanup.
    }
}
