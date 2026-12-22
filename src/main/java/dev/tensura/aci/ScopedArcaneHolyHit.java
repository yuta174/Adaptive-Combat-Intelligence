package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Ravager;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

/** One exact provider-native child on an authenticated original unarmed melee. */
public final class ScopedArcaneHolyHit {
    public static final String IMPL="org.adiris.trarcane.ability.skill.unique.HolySkill";
    public static final String BALIN="com.github.hvnbael.trnightmare.ability.skill.ultimate.BalinSkill";
    public interface Woven {}
    private static final ResourceLocation ID=ResourceLocation.parse("trarcane:holy");
    private static final ResourceLocation BALIN_ID=ResourceLocation.parse("trnightmare:balin");
    private static final int NORMAL_IFRAMES=20;
    private static final float NATIVE_HOLY=50F,BASE_CAP=24F;
    private static final ThreadLocal<Contact> ROOT=new ThreadLocal<>();
    private static final ThreadLocal<Run> ACTIVE=new ThreadLocal<>();
    private static final class Pin {
        static final boolean EXACT=pinned("trarcane","95244f59c6b0e6848527d9f2123ba3dd454488a5e659c5c9f6a7dada14b7b6d6");
        static final boolean NIGHTMARE=pinned("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");
        private static boolean pinned(String mod,String sha){
            try{return OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair()&&VerifiedLanes.pinnedCore()
                &&NightmareDiscovery.hasDigest(mod,sha);}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError x){return false;}
        }
    }
    private static final class Contact {
        final GoblinEntity a;final Ravager t;final DamageSource root;final ServerLevel level;final boolean balin;final ScopedMelt melt;
        final ManasSkillInstance originalMelt;
        DamageContainer outer;boolean spent;
        Contact(GoblinEntity a,Ravager t,DamageSource root,boolean balin,ScopedMelt.Offer offer){
            this.a=a;this.t=t;this.root=root;this.balin=balin;level=(ServerLevel)a.level();
            melt=offer==null?null:offer.route();
            originalMelt=offer==null?null:offer.learned();
        }
        int mode(){return balin||melt!=null?1:0;}
        boolean enabled(){return melt==null?ScopedArcaneHolyHit.enabled(balin):meltEnabled();}
        boolean matches(ManasSkillInstance i){
            if(melt==null)return learned(a,i,balin);
            if(i!=originalMelt||!meltEnabled()||!melt.learned(a,t,i))return false;
            var bag=SkillAPI.getSkillsFrom(a);
            return bag!=null&&bag.getSkill(ID).isEmpty()&&bag.getSkill(BALIN_ID).isEmpty();
        }
    }
    private static final class Run {
        final Contact c;final ManasSkillInstance i;final NativeSlot slot;final AbilitySlot carrier;final int mode;final float childRaw;
        DamageSource child;boolean reset,attempted,permitted,applied,meltChecked;
        Run(Contact c,ManasSkillInstance i,NativeSlot slot,AbilitySlot carrier,float childRaw){this.c=c;this.i=i;this.slot=slot;this.carrier=carrier;this.childRaw=childRaw;mode=c.mode();}
        boolean live(){
            var b=TensuraStorages.getAbilityFrom(c.a);
            if(b==null||b.getActivePreset()!=slot.preset())return false;
            var slots=b.getAbilitySlots(slot.preset());
            return slot.index()>=0&&slot.index()<slots.size()&&slots.get(slot.index())==carrier
                &&b.isAbilityInActivePreset(slot.index(),i.getSkill(),mode)
                &&ROOT.get()==c&&c.outer!=null&&c.outer.getSource()==c.root&&ordinary(c.a,c.t)&&c.matches(i);
        }
    }
    private static boolean enabled(boolean balin){return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
        &&(balin?Settings.scopedBalinProminence&&Pin.NIGHTMARE:Settings.scopedArcaneHolyHit&&Pin.EXACT);}
    private static boolean meltEnabled(){
        return Settings.scopedMeltContact&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&Pin.NIGHTMARE&&Pin.EXACT;
    }
    private static boolean ordinary(GoblinEntity a,Ravager t){
        return ScopedNightmareSlotReactions.ordinary(a,t)&&a.level() instanceof ServerLevel w
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&t.getCurrentRaid()==null
            &&a.onGround()&&t.onGround()&&!a.isBaby()&&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()
            &&!a.isSleeping()&&!a.isUsingItem()&&!a.isInLiquid()&&!t.isInLiquid()
            &&a.getMainHandItem().isEmpty()&&a.getOffhandItem().isEmpty()
            &&a.getActiveEffects().isEmpty()&&t.getActiveEffects().isEmpty() // exclude a foreign Ark Coat scorch before damage PRE
            &&a.distanceToSqr(t)<=16D&&a.hasLineOfSight(t)&&!t.isInvulnerable()
            &&w.getNearestPlayer(a,64)==null&&w.getNearestPlayer(t,64)==null;
    }
    private static boolean learned(Mob a,ManasSkillInstance i,boolean balin){
        var id=balin?BALIN_ID:ID;
        if(!enabled(balin)||i==null||!id.equals(i.getSkillId())||i.getModes()!=(balin?6:1)||!(i.getSkill() instanceof Woven)
            ||!(balin?BALIN:IMPL).equals(i.getSkill().getClass().getName())||!(i.getSkill() instanceof TensuraSkill k)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a))return false;
        var b=SkillAPI.getSkillsFrom(a);var ex=TensuraStorages.getExistenceFrom(a);
        return b!=null&&i.getOwningStorage()==b&&b.getSkill(id).orElse(null)==i&&b.getHeldSkills().isEmpty()
            &&ex!=null&&(balin?balinFactor(a,i)>0D:!ex.isTrueHero()&&k.getMagiculeCost(a,i,0)==0D&&k.getAuraCost(a,i,0)==0D);
    }
    private static double balinFactor(LivingEntity a,ManasSkillInstance i){
        var root=ConfigRegistry.getConfig(NightmareUltSkillConfig.class);var cfg=root==null?null:root.Balin;
        return cfg!=null&&cfg.prominenceBonus==.2D&&cfg.prominenceBonusMastered==.4D?(i.isMastered(a)?.4D:.2D):0D;
    }
    public static boolean melee(Mob a,Entity target,DamageSource d,float amount,BooleanSupplier original){
        if((!Settings.scopedArcaneHolyHit&&!Settings.scopedBalinProminence&&!Settings.scopedMeltContact)||ROOT.get()!=null||a.getClass()!=GoblinEntity.class
            ||target.getClass()!=Ravager.class||!(a instanceof GoblinEntity g)||!(target instanceof Ravager t)
            ||!Float.isFinite(amount)||amount<=0F||amount>BASE_CAP||!ordinary(g,t)
            ||t.invulnerableTime!=0||t.getMaxHealth()!=100F||t.getHealth()<=amount
            ||t.getAbsorptionAmount()!=0F||d==null||d.getEntity()!=a||d.getDirectEntity()!=a||!d.is(DamageTypes.MOB_ATTACK)
            ||!TensuraDamageHelper.isPhysicalAttack(d)||TensuraDamageHelper.isHoly(d))return original.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(a);
        if(b==null)return original.getAsBoolean();
        boolean holy=learned(a,b.getSkill(ID).orElse(null),false)&&t.getHealth()>NATIVE_HOLY+amount;
        boolean balin=!holy&&learned(a,b.getSkill(BALIN_ID).orElse(null),true)&&t.getHealth()>amount*1.4F;
        // Existing routes retain priority. Never offer Melt on top of a different holy response.
        var melt=!holy&&!balin&&meltEnabled()&&b.getSkill(ID).isEmpty()&&b.getSkill(BALIN_ID).isEmpty()
            ?ScopedMelt.choose(g,t,d,amount):null;
        if(!holy&&!balin&&melt==null)return original.getAsBoolean();
        ROOT.set(new Contact(g,t,d,balin,melt));
        try{return original.getAsBoolean();}finally{ROOT.remove();}
    }
    public static float damagePre(LivingEntity target,DamageContainer data,Supplier<Float> original){
        var r=ACTIVE.get();
        if(r!=null&&r.c.t==target&&r.child!=null&&r.child==data.getSource()){
            if(!r.live()||!target.isAlive()||target.getAbsorptionAmount()!=0F){data.setNewDamage(0F);return 0F;}
            float n=original.get();
            r.permitted=r.live()&&Float.isFinite(n)&&n>0F&&n<=r.childRaw
                &&target.isAlive()&&target.getAbsorptionAmount()==0F&&target.getHealth()>n;
            if(!r.permitted){data.setNewDamage(0F);return 0F;}
            return n;
        }
        var c=ROOT.get();
        if(c==null||c.t!=target||c.root!=data.getSource()||c.outer!=null)return original.get();
        c.outer=data;
        try{return original.get();}finally{c.outer=null;}
    }
    public static boolean childHealth(LivingEntity t,DamageSource damage,float desired){
        var r=ACTIVE.get();
        if(r==null||r.c.t!=t||r.child==null||r.child!=damage)return true;
        float loss=t.getHealth()-desired;
        if(!r.permitted||r.applied||!r.live()||!t.isAlive()||!Float.isFinite(desired)||desired<=0F
            ||!Float.isFinite(loss)||loss<=0F||loss>r.childRaw)return false;
        r.applied=true;return true;
    }
    public static boolean childEvent(LivingEntity a,LivingEntity t,DamageSource d){
        var r=ACTIVE.get();return r!=null&&a==r.c.a&&t==r.c.t&&r.child!=null&&r.child==d;
    }
    public static boolean reaction(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Float amount,BooleanSupplier stock){
        var nested=ACTIVE.get();
        if(nested!=null)return nested.i==i&&nested.c.a==a||stock.getAsBoolean();
        var c=ROOT.get();
        if(c==null||c.spent||c.a!=a||c.t!=t||c.root!=d||c.outer==null||!c.enabled()||ScopedNightmareSlotReactions.occupied()
            ||amount==null||!Float.isFinite(amount)||amount<=0F||amount>BASE_CAP
            ||c.outer.getPostAttackInvulnerabilityTicks()!=NORMAL_IFRAMES||t.invulnerableTime!=NORMAL_IFRAMES
            ||!ordinary(c.a,c.t)||!c.matches(i))return stock.getAsBoolean();
        int mode=c.mode();
        float child=c.melt!=null?c.melt.raw:c.balin?(float)(amount.doubleValue()*balinFactor(a,i)):NATIVE_HOLY;
        if(!Float.isFinite(child)||child<=0F||t.getHealth()<=child+amount||i.onCoolDown(mode)||!i.canActivateSkill(a,mode))
            return stock.getAsBoolean();
        var b=TensuraStorages.getAbilityFrom(a);
        if(b==null||b.getAbilitySlots(b.getActivePreset()).stream().anyMatch(s->s!=null&&!s.isEmpty()&&s.getSkill()==i.getSkill()))
            return stock.getAsBoolean();
        var slot=NativeSlot.choose(c.a,i,mode,true);if(slot==null||!slot.temporary())return stock.getAsBoolean();
        boolean[] invoked={false},answer={true};
        slot.perform(c.a,i,mode,()->{
            var slots=b.getAbilitySlots(slot.preset());if(slot.index()<0||slot.index()>=slots.size())return false;
            var r=new Run(c,i,slot,slots.get(slot.index()),child);
            if(!r.live())return false;
            c.spent=true;invoked[0]=true;ACTIVE.set(r);
            try{answer[0]=stock.getAsBoolean();return true;}
            finally{
                ACTIVE.remove();
                // A declined Melt can already have acquired its native cooldown. Cleanup
                // depends on the enclosing hit, not on eligibility for another cast.
                if(r.reset&&c.t.invulnerableTime==0&&c.t.level()==c.level&&c.t.isAlive()&&
                    (c.melt==null?!r.attempted&&r.live():!r.applied&&ROOT.get()==c&&c.outer!=null&&
                        c.outer.getSource()==c.root&&c.outer.getPostAttackInvulnerabilityTicks()==NORMAL_IFRAMES))
                    c.t.invulnerableTime=NORMAL_IFRAMES;
            }
        });
        return invoked[0]?answer[0]:stock.getAsBoolean();
    }
    // Only the original native damage callback can observe our borrowed slot. A nested hit
    // may still run the provider's ordinary unslotted logic, but cannot produce a second Melt.
    public static boolean meltSlot(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource source,BooleanSupplier stock){
        var r=ACTIVE.get();
        if(r==null||r.c.melt==null||r.i!=i||r.c.a!=a)return stock.getAsBoolean();
        if(r.meltChecked||t!=r.c.t||source!=r.c.root||!r.live())return false;
        r.meltChecked=true;
        return stock.getAsBoolean();
    }
    public static boolean reset(LivingEntity t,int value,ManasSkillInstance i,LivingEntity a,DamageSource source){
        var r=ACTIVE.get();
        if(r==null||r.i!=i||r.c.a!=a)return true;
        if((r.c.melt!=null&&!r.meltChecked)||r.reset||r.attempted||r.c.t!=t||r.c.root!=source||value!=0||!r.live()||!t.isAlive()
            ||r.c.outer.getPostAttackInvulnerabilityTicks()!=NORMAL_IFRAMES||t.invulnerableTime!=NORMAL_IFRAMES)return false;
        r.reset=true;return true;
    }
    public static boolean holy(LivingEntity t,DamageSource d,float amount,ManasSkillInstance i,LivingEntity a,DamageSource parent,BooleanSupplier stock){
        var r=ACTIVE.get();
        if(r==null||r.i!=i||r.c.a!=a)return stock.getAsBoolean();
        if(!r.reset||r.attempted||r.c.t!=t||r.c.root!=parent||!r.live()||!t.isAlive()||t.invulnerableTime!=0
            ||r.c.balin||t.getHealth()<=r.childRaw||amount!=r.childRaw||d==null||d.getEntity()!=a||d.getDirectEntity()!=a
            ||!d.is(r.c.melt==ScopedMelt.SURYA?TensuraDamageTypes.DISINTEGRATION:TensuraDamageTypes.HOLY_DAMAGE)||!(d instanceof TensuraDamageSource source)
            ||source.tensura$getAbilityInstance()!=i||source.tensura$getAbilityMode()!=1)return false;
        r.attempted=true;r.child=d;
        try{return stock.getAsBoolean();}finally{r.child=null;}
    }
    public static boolean prominence(LivingEntity t,DamageSource d,float amount,ManasSkillInstance i,LivingEntity a,
                                     DamageSource parent,BooleanSupplier stock){
        var r=ACTIVE.get();
        if(r==null||r.i!=i||r.c.a!=a)return stock.getAsBoolean();
        if(!r.c.balin||!r.reset||r.attempted||r.c.t!=t||r.c.root!=parent||!r.live()||!t.isAlive()
            ||t.invulnerableTime!=0||t.getHealth()<=r.childRaw||amount!=r.childRaw||d==null||d.getEntity()!=a||d.getDirectEntity()!=a
            ||!d.is(TensuraDamageTypes.DARKNESS_ELEMENTAL)||!(d instanceof TensuraDamageSource source)
            ||source.tensura$getAbilityInstance()!=i||source.tensura$getAbilityMode()!=1)return false;
        r.attempted=true;r.child=d;
        try{return stock.getAsBoolean();}finally{r.child=null;}
    }
    private ScopedArcaneHolyHit(){}
}
