package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.RushArt;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;


/** Original Arcane Slayer Rush release, with the already-qualified dry physical corridor. */
public enum SlayerRushes implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private static final Set<String> IDS=Set.of("holy_devil_charge","crystal_devil_shardstep","sand_devil_glide",
        "gravity_god_freefall","gravity_dragon_dive","wood_dragon_vine_lash","space_devil_blink",
        "sky_god_rush","ice_devil_rush","arcane_dragon_dive");
    private static final Set<String> QUIET=Set.of("blood_devil_lunge","fire_god_rush","lightning_god_rush");
    private static final double COST=1500;
    private static ArcaneSpell hazardSpell(ManasSkillInstance i){
        if(!Settings.scopedHazardRushes||i==null||i.getSkillId()==null||!"trnightmare".equals(i.getSkillId().getNamespace()))return null;
        return switch(i.getSkillId().getPath()){
            case "nuclear_god_critical_charge" -> ArcaneSpell.NUCLEAR_GOD_CRITICAL_CHARGE;
            case "star_devil_rush" -> ArcaneSpell.STAR_DEVIL_RUSH;
            default -> null;
        };
    }
    static boolean hazard(ManasSkillInstance i){return hazardSpell(i)!=null;}
    static long hazardBit(ManasSkillInstance i){
        var spell=hazardSpell(i);return spell==null?Long.MIN_VALUE:SlayerForms.chargeBit(spell);
    }
    static boolean hazardAuthority(Mob a,LivingEntity t,ManasSkillInstance i){
        return hazard(i)&&base(a,t,i)&&budget(a,i)&&ScopedSlayerHazards.pre(a,t,hazardSpell(i));
    }
    static double hazardFee(ManasSkillInstance i){return hazard(i)?COST:Double.NaN;}

    private static boolean gold(ManasSkillInstance i){return i!=null&&i.getSkillId()!=null&&i.getSkillId().getPath().equals(ScopedGoldDevil.RUSH);}
    private static boolean quiet(ManasSkillInstance i){return i!=null&&i.getSkillId()!=null&&QUIET.contains(i.getSkillId().getPath());}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel l;final DragonDashes.Plan p;final int key;
        SlayerArts.Striker striker;
        boolean dispatch,entered,paying,paid,reached,ranDamage,hit;
        Frame(Mob a,Mob t,ManasSkillInstance i,DragonDashes.Plan p,int key){
            this.a=a;this.t=t;this.i=i;this.p=p;this.key=key;l=(ServerLevel)a.level();
        }
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public static Set<String> ids(){return IDS;}
    static SlayerRushes adapter(ManasSkillInstance i){
        var id=i.getSkillId();
        return id!=null&&id.getNamespace().equals("trnightmare")&&(IDS.contains(id.getPath())&&Settings.scopedSlayerRushes||QUIET.contains(id.getPath())&&Settings.scopedQuietWardStrikes||gold(i)&&Settings.scopedGoldDevil||hazard(i))
            &&Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic
            &&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair()
            &&i.getModes()==1&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean exactConfig(Mob a,ManasSkillInstance i){
        try{
            var spell=(ArcaneSlayerSpellMagic)i.getSkill();
            if(!i.getSkillId().equals(spell.spell().location())
                ||!(SlayerForms.art(spell.spell()) instanceof RushArt c)||c.getClass()!=RushArt.class)return false;
            if(quiet(i)&&(SlayerHazards.school(spell.spell().element())||!SlayerQuietWards.clear(spell.spell().element())
                ||spell.spell()==ArcaneSpell.BLOOD_DEVIL_LUNGE&&SlayerArts.cfg().SchoolTuning.bloodLifesteal!=.1))return false;
            if(gold(i)&&!ScopedGoldDevil.config())return false;
            if(hazard(i)&&(spell.spell()!=hazardSpell(i)||spell.getCastingTime(i,a)!=1||spell.getAuraCost(a,i,0)!=0D
                ||!VerifiedLanes.pinnedCore()||!ScopedSlayerHazards.configured(spell.spell())
                ||!SlayerHazards.school(spell.spell().element())))return false;
            return c.magiculeCost==COST&&c.distance==12&&c.radius==1.5&&c.cooldown==6
                &&c.damage==110&&c.knockback==.5&&c.effectSeconds==2
                &&spell.getMagiculeCost(a,i,0)==COST&&spell.getDefaultCastTime()==0
                &&spell.getCastingTime(i,a)>=0&&spell.getCastingTime(i,a)<=1
                &&SchoolSlayerArts.canStart(a,spell.spell())&&SchoolSlayerArts.cooldown(spell.spell())==6;
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean base(Mob a,LivingEntity t,ManasSkillInstance i){
        if(adapter(i)!=INPUT||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)
            ||!l.getServer().isSameThread()||quiet(i)&&(StockCastOwnership.blocksAci(a)||l.getNearestPlayer(a,40)!=null)||t==null||t.getClass()!=Zombie.class||t.level()!=l
            ||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t||a.getTarget()!=t||((Mob)t).getTarget()!=a
            ||hazard(i)&&(!hazardGraceAuthority(a,(Mob)t,i)||i.isSubInstance()||!t.onGround()||!a.hasLineOfSight(t))
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()||!DragonDashes.floorPose(a)||!DragonDashes.floorPose(t)
            ||Math.abs(a.getY()-t.getY())>.001||a.getY()!=Math.rint(a.getY())
            ||a.distanceToSqr(t)<25||a.distanceToSqr(t)>100||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)||!NativeOwnership.confirmedUnowned(a)
            ||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||i.onCoolDown(0)||!i.canInteractSkill(a)||!exactConfig(a,i))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        var state=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return state!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(state.getMagicule())
            &&state.getMagicule()>=COST+.1*max&&i.canActivateSkill(a,0);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!Settings.scopedSlayerRushes&&!Settings.scopedQuietWardStrikes&&!Settings.scopedGoldDevil&&!Settings.scopedHazardRushes)return false;
        var t=a.getTarget();
        if(hazard(i))return hazardAuthority(a,t,i)&&ScopedGoldDevilCharge.ready(a,i);
        return base(a,t,i)&&budget(a,i)&&(!gold(i)||ScopedGoldDevilCharge.ready(a,i)&&ScopedGoldDevil.clean(a,t,i));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){return 10;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((ArcaneSlayerSpellMagic)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}


    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i) {
        if(t!=a.getTarget()||!candidate(a,i)||!(t instanceof Mob foe))return false;
        var p=DragonDashes.plan(a,foe);if(p==null)return false;
        DragonDashes.aimAlong(a,p);return true;
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||t!=a.getTarget()||!candidate(a,i)||!(t instanceof Mob foe))return false;
        var p=DragonDashes.plan(a,foe);if(p==null)return false;
        var f=new Frame(a,foe,i,p,key);ACTIVE.set(f);
        try{
            DragonDashes.aimAlong(a,p);
            if(gold(i)||hazard(i))return ScopedGoldDevilCharge.release(a,t,i,key,stock)&&f.paid&&(f.hit||f.reached);
            stock.run();return f.paid&&(f.hit||f.reached);
        }
        catch(Declined stopped){return false;}
        finally{ACTIVE.remove();}
    }
    private static boolean armed(Frame f,boolean nativePlan){
        var slots=TensuraStorages.getAbilityFrom(f.a);
        return base(f.a,f.t,f.i)&&slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0)
            &&DragonDashes.same(f.a.getLookAngle().normalize(),f.p.facing())&&DragonDashes.clear(f.l,f.a,f.t,f.p,nativePlan);
    }
    private static boolean matching(Frame f,SlayerArts.Striker striker){
        return f.a==striker.caster()&&f.i==striker.instance()&&f.i.getSkill()==striker.magic()&&striker.mode()==0
            &&f.i.getSkillId().equals(striker.spell().location())&&Float.isFinite(striker.scale())&&striker.scale()>.25f&&striker.scale()<=4;
    }
    public static boolean scoped(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=a||f.i!=i||f.key!=key||mode!=0||f.dispatch||f.entered||!armed(f,true))throw new Declined();
        f.dispatch=true;try{stock.run();}finally{f.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var f=ACTIVE.get();if(f==null||f.a!=a){stock.run();return;}
        if(!f.dispatch||f.entered||f.i!=i||mode!=0)return;
        f.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.entered||!f.dispatch||f.i!=i||mode!=0||f.paying||f.paid||!armed(f,true)||!budget(f.a,f.i))return true;
        f.paying=true;
        try{
            if(!gold(i)&&!hazard(i)){boolean failed=stock.getAsBoolean();f.paid=!failed;return failed;}
            if(!ScopedGoldDevilCharge.released(a)||(hazard(i)?!hazardAuthority(f.a,f.t,i):!ScopedGoldDevil.clean(a,f.t,i)))return true;
            var ep=TensuraStorages.getExistenceFrom(a);if(ep==null||!Double.isFinite(ep.getAura())||!Double.isFinite(ep.getMagicule()))return true;
            double mp=ep.getMagicule(),ap=ep.getAura();
            f.paid=!stock.getAsBoolean()&&ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-ep.getMagicule()-COST)<1.e-5&&ap==ep.getAura();
            return !f.paid;
        }finally{f.paying=false;}
    }
    public static boolean cast(SlayerArts.Striker striker,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=striker.caster())return stock.getAsBoolean();
        if(!f.paid||!f.dispatch||!f.entered||f.striker!=null||!matching(f,striker)||!armed(f,true))return false;
        f.striker=striker;
        try{
            if(hazard(f.i))return ScopedSlayerHazards.cast(striker,f.a,f.t,1,
                ()->stock.getAsBoolean()&&(f.hit||f.reached))||f.hit||f.reached;
            return stock.getAsBoolean()&&(f.hit||f.reached);
        }
        catch(Declined stopped){return f.hit||f.reached;} // preserve native cooldown when its first damage already committed
        finally{f.striker=null;}
    }
    public static Vec3 endpoint(SlayerArts.Striker k,Vec3 end){
        var f=ACTIVE.get();if(f==null||f.a!=k.caster())return end;
        if(f.striker!=k||!DragonDashes.same(end,f.p.end())||!armed(f,false))throw new Declined();
        return end;
    }
    public static List<LivingEntity> recipients(SlayerArts.Striker k,List<LivingEntity> realNative){
        var f=ACTIVE.get();if(f==null||f.a!=k.caster())return realNative;
        if(f.striker!=k||!armed(f,false)||gold(f.i)&&!ScopedGoldDevil.clean(f.a,f.t,f.i)
            ||hazard(f.i)&&!ScopedSlayerHazards.owns(k,f.a,f.t)||realNative.stream().noneMatch(e->e==f.t))throw new Declined();
        return List.of(f.t);
    }
    public static void goldStrike(SlayerArts.Striker k,LivingEntity t,float damage,float seconds,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=k.caster()||!gold(f.i)){stock.run();return;}
        if(f.striker!=k||t!=f.t||!f.paid||!armed(f,false))return;
        ScopedGoldDevil.contact(k,t,damage,seconds,()->f.striker==k&&armed(f,false),stock);
    }
    public static void goldGrace(SlayerArts.Striker k,LivingEntity a,int ticks,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.a!=k.caster()||!gold(f.i)&&!hazard(f.i)){stock.run();return;}
        if(f.striker==k&&a==f.a&&f.paid&&f.reached&&DragonDashes.same(a.position(),f.p.end())){
            if(hazard(f.i))ScopedGoldDevil.foreignIsolatedRushGrace(f.a,f.t,f.i,ticks,stock);
            else ScopedGoldDevil.rushGrace(f.a,f.t,f.i,ticks,stock);
        }
    }
    public static boolean strike(SlayerArts.Striker k,LivingEntity t,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.a!=k.caster())return stock.getAsBoolean();
        if(f.striker!=k||f.t!=t||f.ranDamage||!armed(f,false))throw new Declined();
        f.ranDamage=true;f.hit=stock.getAsBoolean();
        // Re-check after native damage events; when they changed the path/target,
        // do not let the provider add its secondary effect in the next instruction.
        return f.hit&&armed(f,false);
    }
    public static boolean quietWardHit(SlayerArts.Striker k,LivingEntity t){
        var f=ACTIVE.get();
        return f==null||f.striker!=k||!quiet(f.i)||t==f.t&&armed(f,false)&&SlayerQuietWards.clear(k.element());
    }
    public static boolean push(SlayerArts.Striker k,LivingEntity t){
        var f=ACTIVE.get();
        return f==null||f.a!=k.caster()||f.striker==k&&f.t==t&&f.hit&&armed(f,false)
            &&(!hazard(f.i)||ScopedSlayerHazards.owns(k,f.a,f.t));
    }
    public static boolean hazardFallWrite(LivingEntity a){
        var f=ACTIVE.get();
        return f==null||f.a!=a||!hazard(f.i)||
            f.reached&&f.paid&&DragonDashes.same(a.position(),f.p.end())&&hazardGraceAuthority(f.a,f.t,f.i);
    }
    static boolean hazardGraceAuthority(Mob a,Mob t,ManasSkillInstance i){
        if(!hazard(i)||adapter(i)!=INPUT||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||t.isNoAi()||t.isInvulnerable()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)>24*24
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||i.isTemporarySkill()||i.isSubInstance()
            ||i.shouldRemove()||i.isToggled()||!exactConfig(a,i)||SlayerArts.toggled(a,ArcaneSpell.NUCLEAR_GOD_CRITICAL_MASS))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    public static void move(LivingEntity a,double x,double y,double z,Runnable stock){
        var f=ACTIVE.get();if(f==null||f.a!=a){stock.run();return;}
        var end=new Vec3(x,y,z);
        if(f.striker==null||!f.ranDamage||!DragonDashes.same(end,f.p.end())||!armed(f,false)
            ||hazard(f.i)&&!ScopedSlayerHazards.owns(f.striker,f.a,f.t)
            ||!f.l.noCollision(a,a.getBoundingBox().move(end.subtract(a.position()))))throw new Declined();
        stock.run();f.reached=DragonDashes.same(a.position(),end);
        if(!f.reached)throw new Declined();
    }
}
