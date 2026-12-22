package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import java.util.function.BooleanSupplier;

/** One synchronous, unshifted press. Keep both the original learned instance
 * and the provider's original ray, including its native miss roll. */
public enum ScopedHuntPress implements AciApi.Adapter {
    SNATCH("snatch","unique.SnatchSkill",2), TREBES("trebes","ultimate.TrebesSkill",5);
    private static final int FOX=1;
    public static final String PKG="com.github.hvnbael.trnightmare.ability.skill.";
    public interface Woven {}
    final ResourceLocation id;
    final String provider;
    final int modes;
    ScopedHuntPress(String key,String type,int modes){
        this.id=ResourceLocation.parse("trnightmare:"+key);this.provider=PKG+type;this.modes=modes;
    }
    static ScopedHuntPress adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.scopedHuntPress||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||
            !Settings.nightmaresMagic||i==null||!(i.getSkill() instanceof Woven))return null;
        var r=SNATCH.id.equals(i.getSkillId())?SNATCH:TREBES.id.equals(i.getSkillId())?TREBES:null;
        return r!=null&&r.modes==i.getModes()&&r.provider.equals(i.getSkill().getClass().getName())
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches()?r:null;
    }
    private record Quote(double range,int cooldown){}
    // Keep optional types out of common selection and base-only class signatures.
    private static final class Native {
        static Quote quote(ScopedHuntPress r,Mob a,Mob t,ManasSkillInstance i){
            var tag=i.getTag();
            if(tag!=null&&tag.contains("snatch_fox_kind")&&(!tag.contains("snatch_fox_kind",3)||tag.getInt("snatch_fox_kind")!=0))return null;
            if(!(i.getSkill() instanceof com.github.hvnbael.trnightmare.ability.skill.unique.snatch.HuntSkill hunt)
                ||!com.github.hvnbael.trnightmare.ability.skill.unique.snatch.SnatchHunts.isValidEnemy(a,t))return null;
            var p=hunt.huntProfile(i,a);
            if(p==null||p.foxMode()!=FOX)return null;
            var c=p.cfg();
            if(c==null||c.foxFailCooldown!=3||c.heartBaseChance!=1||c.stomachBaseChance!=25||
                c.lungsBaseChance!=20||c.liverBaseChance!=30||c.eyesBaseChance!=15||c.organEpScaleMin!=.25||
                c.organEpScaleMax!=2||c.organChipDamage!=8||c.heartFallbackDamage!=1000||
                c.stomachlessDurationTicks!=600||c.suffocationDurationTicks!=600||c.suffocationDamage!=2||
                c.suffocationDamageIntervalTicks!=20||c.liverDurationTicks!=400||c.eyesDurationTicks!=200)return null;
            boolean ult=r==TREBES,mastered=i.isMastered(a);
            if(ult){
                var u=com.github.hvnbael.trnightmare.ability.skill.ultimate.TrebesSkill.cfg();
                if(u==null||!u.enableUltimateEvolution||u.hoardPerOrgan!=10||u.hoardMax!=200||
                    u.hoardAttackCap!=10||u.hoardHealthCap!=20||u.hoardSpeedCap!=.2||
                    u.hoardDecayDelaySeconds!=60||u.hoardDecayPerSecond!=.5)return null;
                if(tag!=null&&tag.contains("trebes_hoard")&&(!tag.contains("trebes_hoard",6)||
                    !(tag.getDouble("trebes_hoard")>=0&&tag.getDouble("trebes_hoard")<=200)))return null;
            }
            if(p.foxRange()!=(ult?40D:mastered?20D:10D)||p.foxCooldown()!=(ult?8:mastered?10:20)||
                p.epAdvantage()!=(ult?1.5D:1D)||p.organChanceMultiplier()!=(ult?1.1D*1.25D:mastered?1.1D:1D))return null;
            return new Quote(p.foxRange(),p.foxCooldown());
        }
        static LivingEntity ray(Mob a,Quote q){
            return com.github.hvnbael.trnightmare.compat.tensura.LegacySkillHelper.getTargetingEntity(a,q.range,false);
        }
    }
    private Quote ready(Mob a,LivingEntity enemy,ManasSkillInstance i){
        if(adapter(i)!=this||!(enemy instanceof Mob t)||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)||
            !w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||
            !ScopedNightmareSlotReactions.ordinary(a,t)||(a.getClass()!=GoblinEntity.class&&!VerifiedLanes.fieldInput(a,t,i))||
            Combat.operatorDisabled(a)||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)||
            StockCastOwnership.blocksAci(t)||SpellcraftPriority.blocks(a)||a.isBaby()||t.isBaby()||
            a.isShiftKeyDown()||a.isSleeping()||a.isUsingItem()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||
            a.hasInfiniteMaterials()||!a.onGround()||a.isInvulnerable()||t.isInvulnerable()||!t.isPickable()||t.isBlocking()||
            t.hasCustomName()||t.getAbsorptionAmount()!=0||!(t.getHealth()>0&&t.getHealth()<=8)||t.getMaxHealth()!=20||
            !a.hasLineOfSight(t)||a.distanceToSqr(t)>81||a.distanceToSqr(t)<4||
            w.players().stream().anyMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096)||
            !w.getEntitiesOfClass(LivingEntity.class,a.getBoundingBox().minmax(t.getBoundingBox()).inflate(2),
                e->e!=a&&e!=t&&e.isAlive()).isEmpty()||
            i.isTemporarySkill()||i.isSubInstance()||i.getParentSkill()!=null||i.isToggled()||i.shouldRemove()||
            !Double.isFinite(i.getMastery())||i.getMastery()<0||i.onCoolDown(FOX)||!i.canInteractSkill(a)||
            !(i.getSkill() instanceof Skill s)||!s.canLearnSkill(i,a)||!i.canActivateSkill(a,FOX)||
            s.getMagiculeCost(a,i,FOX)!=0||s.getAuraCost(a,i,FOX)!=0)return null;
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null||b!=i.getOwningStorage()||b.getOwner()!=a||b.getSkill(id).orElse(null)!=i||
            !b.getHeldSkills().isEmpty()||this==SNATCH&&b.getSkill(TREBES.id).isPresent())return null;
        return Native.quote(this,a,t,i);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);return r!=null&&r.ready(a,a.getTarget(),i)!=null;
    }
    public int mode(){return FOX;}
    public boolean pressed(){return true;}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 78;}
    public double range(Mob a,ManasSkillInstance i){return 9;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return ready(a,t,i)!=null;}
    boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var q=ready(a,t,i);if(q==null)return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return Native.ray(a,q)==t;
    }
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    private static final class Frame {
        final ScopedHuntPress r;final Mob a;final LivingEntity t;final ManasSkillInstance i;
        final int slot;final Quote q;final long tick;final ServerLevel world;
        boolean selected,entered,rolled;
        Frame(ScopedHuntPress r,Mob a,LivingEntity t,ManasSkillInstance i,int slot,Quote q){
            this.r=r;this.a=a;this.t=t;this.i=i;this.slot=slot;this.q=q;
            world=(ServerLevel)a.level();tick=world.getGameTime();
        }
        boolean valid(){
            var bar=TensuraStorages.getAbilityFrom(a);
            return world==a.level()&&world.getGameTime()==tick&&bar!=null&&bar.isAbilityInActivePreset(slot,i.getSkill(),FOX)
                &&q.equals(r.ready(a,t,i));
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int slot,BooleanSupplier input){
        if(ACTIVE.get()!=null||!aim(a,t,i))return false;
        Quote q=ready(a,t,i);if(q==null)return false;
        var f=new Frame(this,a,t,i,slot,q);
        ACTIVE.set(f);
        try{
            // An eligible native random failure also consumes cooldown. Never re-roll it.
            return input.getAsBoolean()&&f.rolled&&i.getCoolDown(FOX)==q.cooldown&&
                SkillAPI.getSkillsFrom(a).getHeldSkills().isEmpty();
        }catch(Decline refused){return false;}
        finally{ACTIVE.remove();}
    }
    public static boolean noHold(LivingEntity a,ManasSkill k,int mode){
        var f=ACTIVE.get();return f!=null&&f.a==a&&f.i.getSkill()==k&&mode==FOX;
    }
    public static Object selection(LivingEntity a,ManasSkillInstance i,Object result){
        var f=ACTIVE.get();if(f==null||f.a!=a)return result;
        if(f.selected||f.i!=i||result!=i||!f.valid())throw new Decline();
        f.selected=true;return result;
    }
    public static void enter(Object provider,ManasSkillInstance i,LivingEntity a,int key,int mode){
        var f=ACTIVE.get();if(f==null||f.a!=a)return;
        if(f.entered||!f.selected||f.i!=i||provider!=i.getSkill()||mode!=FOX||key!=f.slot||
            !f.valid()||Native.ray(f.a,f.q)!=f.t)throw new Decline();
        f.entered=true;
    }
    public static LivingEntity nativePick(LivingEntity a,double range,boolean opt,LivingEntity result){
        var f=ACTIVE.get();if(f==null||f.a!=a)return result;
        if(!f.entered||f.rolled||range!=f.q.range||opt||result!=f.t||!f.valid())throw new Decline();
        f.rolled=true;return result;
    }
}
