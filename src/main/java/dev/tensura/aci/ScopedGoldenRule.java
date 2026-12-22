package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** The provider already owns the tick. Lend one empty slot only for its own equipped check. */
public final class ScopedGoldenRule {
    private ScopedGoldenRule(){}
    private enum Form {
        BABYLON("babylon","unique.BabylonSkill",3),
        TREASURE("gilgamesh_lord_of_treasures","ultimate.TreasureGilgameshSkill",6),
        URUK("gilgamesh_king_of_uruk","ultimate.UrukKingGilgameshSkill",8),
        MYTH("gilgamesh_god_of_myth","ultimate.MythGodGilgameshSkill",9);
        final ResourceLocation id;
        final String type;
        final int modes;
        Form(String path,String suffix,int count){
            id=ResourceLocation.fromNamespaceAndPath("trnightmare",path);
            type="com.github.hvnbael.trnightmare.ability.skill."+suffix;
            modes=count;
        }
    }
    private static final java.util.Map<Mob,Long> OFFERED=new java.util.WeakHashMap<>();
    private static final ThreadLocal<ManasSkillInstance> CHECK=new ThreadLocal<>();
    private static boolean eligible(Mob a,Zombie t,ServerLevel w,ManasSkillInstance i,Skill skill){
        if((a.getClass()!=GoblinEntity.class&&!VerifiedLanes.goldenRuleField(a,i))
            ||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()||!OfflinePackProjectileProfile.matches()
            ||a.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.isBaby()||t.isBaby()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isInvulnerable()||t.isInvulnerable()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)>144
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!a.hasLineOfSight(t)
            ||a.hasEffect(MobEffects.LUCK)||!ScopedNightmareSlotReactions.ordinary(a,t)
            ||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,t)||SpellcraftPriority.blocks(a)
            ||i.getSkill()!=skill||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a))return false;
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||!book.getHeldSkills().isEmpty()||book.getLearnedSkills().size()>128
            ||book.getLearnedSkills().stream().anyMatch(x->x.isToggled()))return false;
        Form match=null;
        for(var form:Form.values()){
            var learned=book.getSkill(form.id).orElse(null);
            if(learned==null)continue;
            if(match!=null||learned!=i||!form.id.equals(i.getSkillId())||!form.type.equals(skill.getClass().getName())
                ||form.modes!=i.getModes())return false;
            match=form;
        }
        if(match==null)return false;
        for(int m=0;m<match.modes;m++)if(i.onCoolDown(m))return false;
        var bar=TensuraStorages.getAbilityFrom(a);
        return bar!=null&&!bar.isAbilityInActivePreset(skill);
    }
    public static boolean equipped(LivingEntity actor,ManasSkillInstance i,Skill skill,BooleanSupplier stock){
        if(!Settings.scopedGoldenRule||i==null||skill==null||!(actor instanceof Mob a)
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!(a.getTarget() instanceof Zombie t)||t.getClass()!=Zombie.class)return stock.getAsBoolean();
        var nested=CHECK.get();
        if(nested!=null)return nested!=i&&stock.getAsBoolean();
        CHECK.set(i);
        try{
            if(OFFERED.getOrDefault(a,Long.MIN_VALUE)==w.getGameTime()||!eligible(a,t,w,i,skill))return stock.getAsBoolean();
            var slot=NativeSlot.choose(a,i,0,true);
            if(slot==null||!slot.temporary())return stock.getAsBoolean();
            // The provider's query is pure. The slot is gone before any effect event can fire.
            boolean[] queried={false};
            boolean accepted=slot.perform(a,i,0,()->{
                queried[0]=true;
                return stock.getAsBoolean();
            });
            if(!queried[0])return stock.getAsBoolean();
            if(!accepted||!eligible(a,t,w,i,skill))return false;
            OFFERED.put(a,w.getGameTime());
            return true;
        }finally{CHECK.remove();}
    }
}
