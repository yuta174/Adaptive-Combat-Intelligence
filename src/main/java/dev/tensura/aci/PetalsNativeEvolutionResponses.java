package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import dev.architectury.event.EventResult;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.bus.api.EventPriority;

/** Bridge Petals' original NPC-compatible evolution callbacks which its player-side handler does not dispatch to mobs. */
final class PetalsNativeEvolutionResponses {
    private static final ResourceLocation AKASH=ResourceLocation.parse("petals:akash_evolution"),IRON=ResourceLocation.parse("petals:iron_golem_evolution");
    private static final String PREFIX="org.petalsdereincarnation.petals.ability.skill.intrinsic.";
    private record Hooks(Class<?> akash,Class<?> iron,Method strike,Method defend,Method equip,Method strip,ResourceLocation key){}
    private static final class Provider {
        static final Hooks HOOKS=load();
        static Hooks load(){
            try{
                if(!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()||
                    !NightmareDiscovery.hasDigest("petalsdereincarnation_tensura_addon","8b6568c9c9dda5a4f43d424cc79139d419da3073633bc9bc405d23b0fa1e110a"))return null;
                var cl=PetalsNativeEvolutionResponses.class.getClassLoader();var a=Class.forName(PREFIX+"AkashEvolutionSkill",false,cl);
                var i=Class.forName(PREFIX+"IronGolemEvolutionSkill",false,cl);var key=i.getDeclaredField("IRON_GOLEM_KNOCKBACK_RL");
                if(!key.trySetAccessible()||!(key.get(null) instanceof ResourceLocation k))return null;
                return new Hooks(a,i,a.getMethod("onDamageEntity",ManasSkillInstance.class,LivingEntity.class,LivingIncomingDamageEvent.class),
                    a.getMethod("onTakenDamage",ManasSkillInstance.class,LivingDamageEvent.Pre.class),
                    i.getMethod("applyKnockbackResistance",LivingEntity.class),i.getMethod("removeKnockbackResistance",LivingEntity.class),k);
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError absent){return null;}
        }
    }
    private static final Map<Mob,AttributeModifier> OWNED=new WeakHashMap<>();
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.petalsNativeEvolutionResponses&&!Settings.legacyNativeAdapters&&Provider.HOOKS!=null;}
    private static boolean pair(Mob a,Mob t){
        return a!=t&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!a.isInvulnerable()&&!t.isInvulnerable()
            &&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)&&a.hasLineOfSight(t)&&a.distanceToSqr(t)<=144
            &&!Combat.operatorDisabled(a)&&Combat.ordinaryMovementMob(a)&&Combat.eligibleBaseDelayedAttack(a,t)&&!Combat.insideNativeInput()
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!StockCastOwnership.blocksAci(a)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null);
    }
    private static ManasSkillInstance learned(Mob a,ResourceLocation id,Class<?> type){
        var b=SkillAPI.getSkillsFrom(a);if(b==null||b.getOwner()!=a)return null;var i=b.getSkill(id).orElse(null);
        return i!=null&&i.getOwningStorage()==b&&id.equals(i.getSkillId())&&i.getSkill().getClass()==type&&!i.shouldRemove()&&!i.isTemporarySkill()&&
            !i.isSubInstance()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0&&i.canInteractSkill(a)?i:null;
    }
    private static boolean melee(DamageSource src,Mob a,Mob t){return src.getEntity()==a&&src.getDirectEntity()==a&&src.is(DamageTypes.MOB_ATTACK)&&a.isWithinMeleeAttackRange(t);}
    private static boolean invoke(Method m,Object target,Object... args){
        try{m.invoke(target,args);return true;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static void outgoing(LivingIncomingDamageEvent e){
        if(!enabled()||e.isCanceled()||!Float.isFinite(e.getAmount())||e.getAmount()<=0||!(e.getSource().getEntity() instanceof Mob a)
            ||!(e.getEntity() instanceof Mob t)||!melee(e.getSource(),a,t)||!pair(a,t))return;
        var h=Provider.HOOKS;var i=learned(a,AKASH,h.akash());if(i!=null)invoke(h.strike(),i.getSkill(),i,a,e);
    }
    private static void incoming(LivingDamageEvent.Pre e){
        if(!enabled()||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0||!(e.getSource().getEntity() instanceof Mob a)
            ||!(e.getEntity() instanceof Mob t)||!melee(e.getSource(),a,t)||!pair(t,a))return;
        var h=Provider.HOOKS;var i=learned(t,AKASH,h.akash());if(i!=null)invoke(h.defend(),i.getSkill(),i,e);
    }
    private static void release(Mob a){
        var own=OWNED.remove(a);if(own==null)return;var h=Provider.HOOKS;var attr=a.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if(h!=null&&attr!=null&&attr.getModifier(h.key())==own)invoke(h.strip(),null,a);
    }
    private static void tick(EntityTickEvent.Pre e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        if(!OWNED.containsKey(a)&&(!Settings.petalsNativeEvolutionResponses||a.tickCount%40!=0))return;
        if(!enabled()||!(a.getTarget() instanceof Mob t)||!pair(a,t)){release(a);return;}
        var h=Provider.HOOKS;var i=learned(a,IRON,h.iron());var attr=a.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if(i==null||attr==null){release(a);return;}
        var existing=attr.getModifier(h.key());var ours=OWNED.get(a);
        if(ours!=null){if(existing!=ours)OWNED.remove(a);return;}
        // Never replace a foreign bonus or count an already capped NPC. Transient modifier cannot leak across save/load.
        if(a.tickCount%40!=0||existing!=null||attr.getValue()>=1D)return;
        if(invoke(h.equip(),null,a)){var applied=attr.getModifier(h.key());if(applied!=null)OWNED.put(a,applied);}
    }
    private static void leave(EntityLeaveLevelEvent e){if(e.getEntity() instanceof Mob a&&a.level() instanceof ServerLevel)release(a);}
    private static void target(LivingChangeTargetEvent e){
        if(!e.isCanceled()&&e.getEntity() instanceof Mob a&&a.level() instanceof ServerLevel&&e.getNewAboutToBeSetTarget()!=a.getTarget())release(a);
    }
    static void register(){
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL,PetalsNativeEvolutionResponses::outgoing);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL,PetalsNativeEvolutionResponses::incoming);
        NeoForge.EVENT_BUS.addListener(PetalsNativeEvolutionResponses::tick);NeoForge.EVENT_BUS.addListener(PetalsNativeEvolutionResponses::leave);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,PetalsNativeEvolutionResponses::target);
        SkillEvents.REMOVE_SKILL.register((i,e,m)->{if(e instanceof Mob a&&a.level() instanceof ServerLevel&&IRON.equals(i.getSkillId()))release(a);return EventResult.pass();});
    }
    private PetalsNativeEvolutionResponses(){}
}
