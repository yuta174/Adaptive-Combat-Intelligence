package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.SlamArt;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.List;
import java.util.Set;
import java.util.Map;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;


/** Native immediate SlamArt filtered to its already-present original living foe. */
public enum SlayerSlams implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private record Lane(double radius,float damage,double push,float seconds){}
    private static final Map<String,Lane> LANES=Map.of(
        "gravity_dragon_fist",new Lane(5,105,-.6,3),
        "gravity_god_press",new Lane(6,105,-.8,3),
        "arcane_dragon_fist",new Lane(5.5,120,1,4),
        "blood_devil_reap",new Lane(5.5,100,.8,3),
        "nuclear_god_fission",new Lane(5,110,1.1,4));
    private static final double COST=1300;
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final int key;
        SlayerArts.Striker striker;
        boolean dispatch,entered,paying,paid,selected,ranDamage,hit;
        Frame(Mob a,Mob t,ManasSkillInstance i,int key){
            this.a=a;this.t=t;this.i=i;this.key=key;
        }
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public static Set<String> ids(){return LANES.keySet();}
    static boolean nativeFission(ManasSkillInstance i){
        return i!=null&&i.getSkillId()!=null&&"trnightmare".equals(i.getSkillId().getNamespace())
            &&"nuclear_god_fission".equals(i.getSkillId().getPath())
            &&i.getSkill() instanceof ArcaneSlayerSpellMagic m&&m.spell()==com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSpell.NUCLEAR_GOD_FISSION
            &&ScopedSlayerHazards.configured(m.spell());
    }
    static SlayerSlams adapter(ManasSkillInstance i){
        var id=i.getSkillId();
        return id!=null&&id.getNamespace().equals("trnightmare")&&LANES.containsKey(id.getPath())
            &&Settings.enabled&&Settings.verifiedDefaults&&(id.getPath().equals("nuclear_god_fission")?nativeFission(i):Settings.scopedSlayerSlams)&&Settings.nightmaresMagic
            &&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair()
            &&i.getModes()==1&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean exactConfig(Mob a,ManasSkillInstance i){
        try{
            var spell=(ArcaneSlayerSpellMagic)i.getSkill();
            var f=LANES.get(i.getSkillId().getPath());
            if(!i.getSkillId().equals(spell.spell().location())
                ||!(SlayerForms.art(spell.spell()) instanceof SlamArt c)||c.getClass()!=SlamArt.class)return false;
            return c.magiculeCost==COST&&c.radius==f.radius&&c.cooldown==5
                &&c.damage==f.damage&&c.knockback==f.push&&c.effectSeconds==f.seconds
                &&spell.getMagiculeCost(a,i,0)==COST&&spell.getDefaultCastTime()==0
                &&(nativeFission(i)?spell.getCastingTime(i,a)==1:spell.getCastingTime(i,a)>=0&&spell.getCastingTime(i,a)<=1)
                &&SchoolSlayerArts.canStart(a,spell.spell())&&SchoolSlayerArts.cooldown(spell.spell())==5;
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean base(Mob a,LivingEntity t,ManasSkillInstance i){
        if(adapter(i)!=INPUT||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)
            ||!l.getServer().isSameThread()||t==null||t.getClass()!=Zombie.class||t.level()!=l
            ||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t||a.getTarget()!=t||((Mob)t).getTarget()!=a
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()||!DragonDashes.floorPose(a)||!DragonDashes.floorPose(t)
            ||Math.abs(a.getY()-t.getY())>.5||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)<4||l.getNearestPlayer(a,32)!=null||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)||!NativeOwnership.confirmedUnowned(a)
            ||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||i.onCoolDown(0)||!i.canInteractSkill(a)||!exactConfig(a,i))return false;
        var f=LANES.get(i.getSkillId().getPath());
        if(a.distanceToSqr(t)>f.radius*f.radius||!DragonSlayerKit.inside(t,a.position().add(0,.5*a.getBbHeight(),0),f.radius))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        var state=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return state!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(state.getMagicule())
            &&state.getMagicule()>=COST+.1*max&&i.canActivateSkill(a,0);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var t=a.getTarget();
        if(nativeFission(i))return fissionAuthority(a,t,i)&&ScopedGoldDevilCharge.ready(a,i);
        return base(a,t,i)&&budget(a,i);
    }
    static boolean fissionAuthority(Mob a,LivingEntity t,ManasSkillInstance i){
        return nativeFission(i)&&base(a,t,i)&&budget(a,i)&&ScopedSlayerHazards.pre(a,t,
            com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSpell.NUCLEAR_GOD_FISSION);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){return adapter(i)==INPUT?LANES.get(i.getSkillId().getPath()).radius:0;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((ArcaneSlayerSpellMagic)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return base(a,t,i)&&budget(a,i);}


    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var f=new Frame(a,foe,i,key);ACTIVE.set(f);
        try{if(nativeFission(i))return ScopedGoldDevilCharge.release(a,t,i,key,stock)&&f.paid&&f.ranDamage;stock.run();return f.paid&&f.ranDamage;}
        catch(Declined stopped){return false;}
        finally{ACTIVE.remove();}
    }
    private static boolean armed(Frame f){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return base(f.a,f.t,f.i)&&slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean matching(Frame f,SlayerArts.Striker striker){
        return f.a==striker.caster()&&f.i==striker.instance()&&f.i.getSkill()==striker.magic()&&striker.mode()==0
            &&f.i.getSkillId().equals(striker.spell().location())&&Float.isFinite(striker.scale())&&striker.scale()>.25f&&striker.scale()<=4;
    }
    public static boolean scoped(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a||f.i!=i||f.key!=key||mode!=0||f.dispatch||f.entered||!armed(f))throw new Declined();
        f.dispatch=true;try{stock.run();}finally{f.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var f=ACTIVE.get();if(f==null||f.a!=a){stock.run();return;}
        if(!f.dispatch||f.entered||f.i!=i||mode!=0)return;
        f.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.entered||!f.dispatch||f.i!=i||mode!=0||f.paying||f.paid||!armed(f)||!budget(f.a,f.i))return true;
        f.paying=true;
        try{
            if(!nativeFission(i)){boolean failed=stock.getAsBoolean();f.paid=!failed;return failed;}
            if(!ScopedGoldDevilCharge.released(a))return true;
            var ep=TensuraStorages.getExistenceFrom(a);
            if(ep==null||!Double.isFinite(ep.getMagicule())||!Double.isFinite(ep.getAura()))return true;
            double mp=ep.getMagicule(),ap=ep.getAura();
            f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-COST)<=1e-5&&ep.getAura()==ap;
            return !f.paid;
        }finally{f.paying=false;}
    }
    public static boolean cast(SlayerArts.Striker striker,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=striker.caster())return stock.getAsBoolean();
        if(!f.paid||!f.dispatch||!f.entered||f.striker!=null||!matching(f,striker)||!armed(f))return false;
        f.striker=striker;
        try{
            if(nativeFission(f.i))return ScopedSlayerHazards.inlineFission(striker,f.a,f.t,()->stock.getAsBoolean()&&f.ranDamage)||f.ranDamage;
            return stock.getAsBoolean()&&f.ranDamage;
        }
        catch(Declined stopped){return f.ranDamage;} // preserve native cooldown when its first damage already committed
        finally{f.striker=null;}
    }
    public static List<LivingEntity> recipients(SlayerArts.Striker k,List<LivingEntity> realNative){
        var f=ACTIVE.get();if(f==null||f.a!=k.caster())return realNative;
        if(f.striker!=k||f.selected||!armed(f)||realNative.stream().noneMatch(e->e==f.t))throw new Declined();
        f.selected=true;return List.of(f.t);
    }
    public static boolean strike(SlayerArts.Striker k,LivingEntity t,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=k.caster())return stock.getAsBoolean();
        if(f.striker!=k||f.t!=t||!f.selected||f.ranDamage||!armed(f))throw new Declined();
        f.ranDamage=true;f.hit=stock.getAsBoolean();
        // Re-check after native damage events; when they changed the path/target,
        // do not let the provider add its secondary effect in the next instruction.
        return f.hit&&armed(f);
    }
    public static boolean push(SlayerArts.Striker k,LivingEntity t){
        var f=ACTIVE.get();
        return f==null||f.a!=k.caster()||f.striker==k&&f.t==t&&f.hit&&armed(f);
    }
}
