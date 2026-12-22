package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** An opt-in equipment decision inside an actual native NPC melee callback. No replay, emulated damage or manual charges. */
public final class MysticismBorrowedContact {
    public enum Branch {
        LETHAL("lethal_poison","intrinsic.LethalPoisonSkill"),
        SCHRODINGER("schrodinger","unique.SchrodingerSkill"),
        BULLET("bullet_punch","intrinsic.BulletPunchSkill");
        final ResourceLocation id;
        final String type;
        Branch(String name,String suffix){id=ResourceLocation.fromNamespaceAndPath("mysticism",name);
            type="io.github.Memoires.mysticism.ability.skill."+suffix;}
    }
    private record Contact(Branch lane,Mob a,Mob t,ManasSkillInstance i,ServerLevel world,DamageSource d,long time) {}
    private static final ThreadLocal<Contact> ACTIVE=new ThreadLocal<>();
    private static final class Pin {
        static final boolean OK=exact();
        static boolean exact(){try{return VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException e){return false;}}
    }
    private static boolean pair(Contact f){
        var a=f.a;var t=f.t;var w=f.world;
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.mysticismBorrowedContact||Settings.legacyNativeAdapters
            ||!w.getServer().isSameThread()||a.level()!=w||t.level()!=w||!a.isAlive()||!t.isAlive()||t.isInvulnerable()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||!a.canAttack(t)||!a.isWithinMeleeAttackRange(t)
            ||!a.hasLineOfSight(t)||Combat.operatorDisabled(a)||Combat.insideNativeInput()||!Combat.ordinaryMovementMob(a)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||StockCastOwnership.blocksAci(a)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getOwner()==a&&book.getSkill(f.lane.id).orElse(null)==f.i
            &&!f.i.shouldRemove()&&!f.i.isTemporarySkill()&&!f.i.isSubInstance()&&!f.i.isToggled()&&f.i.canInteractSkill(a);
    }
    private static boolean sensible(Contact f){
        if(f.lane==Branch.BULLET){
            // The pinned lambda schedules amount-1 strikes. An empty or unbounded fanout is not a useful NPC opportunity.
            try{
                var config=f.i.getSkill().getClass().getDeclaredField("CONFIG");
                if(!config.trySetAccessible())return false;
                var c=config.get(null);if(c==null)return false;
                int repeats=c.getClass().getField("amount").getInt(c);return repeats>=2&&repeats<=12;
            }catch(ReflectiveOperationException|RuntimeException ex){return false;}
        }
        return !f.t.getType().is(EntityTypeTags.IGNORES_POISON_AND_REGEN)
            &&!f.t.hasEffect(MobEffects.POISON)&&!f.t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.FATAL_POISON));
    }
    public static boolean contact(Branch lane,Object provider,ManasSkillInstance i,LivingEntity owner,LivingEntity target,
                                  DamageSource source,Float amount,BooleanSupplier original){
        if(!Settings.mysticismBorrowedContact||!(owner instanceof Mob a)||!(target instanceof Mob t)||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||ACTIVE.get()!=null||i==null||i.getSkill()!=provider||!lane.id.equals(i.getSkillId())||
            !lane.type.equals(provider.getClass().getName())||i.getModes()!=1||!(provider instanceof TensuraSkill skill)||!Pin.OK
            ||!(source instanceof TensuraDamageSource detail)||detail.tensura$getAbilityInstance()!=null||!source.is(DamageTypes.MOB_ATTACK)
            ||source.getEntity()!=a||source.getDirectEntity()!=a||!TensuraDamageHelper.isPhysicalAttack(source)
            ||amount==null||!Float.isFinite(amount)||amount<=0)return original.getAsBoolean();
        var f=new Contact(lane,a,t,i,w,source,w.getGameTime());
        if(!pair(f)||!sensible(f)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!skill.canBeSlotted(i,a,0))return original.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(a);var slots=TensuraStorages.getAbilityFrom(a);
        if(b==null||!b.getHeldSkills().isEmpty()||slots==null||slots.isAbilityInActivePreset(skill))return original.getAsBoolean();
        var slot=NativeSlot.choose(a,i,0,true);
        if(slot==null||!slot.temporary())return original.getAsBoolean();
        boolean[] entered={false};
        boolean result=slot.perform(a,i,0,()->{
            if(!pair(f)||!slots.isAbilityInActivePreset(slot.index(),skill,0))return false;
            entered[0]=true;ACTIVE.set(f);
            try{return original.getAsBoolean();}finally{ACTIVE.remove();}
        });
        // A declined loan must never suppress the native callback. A native false must never replay it.
        return entered[0]?result:original.getAsBoolean();
    }
    public static Runnable guardRepeats(Runnable nativeHit){
        var f=ACTIVE.get();if(f==null||f.lane!=Branch.BULLET)return nativeHit;
        return ()->{
            long dt=f.world.getGameTime()-f.time;
            if(dt>=0&&dt<=2&&f.d.getDirectEntity()==f.a&&f.d.getEntity()==f.a&&pair(f))nativeHit.run();
        };
    }
    private MysticismBorrowedContact(){}
}
