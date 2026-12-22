package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.dualdragon.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareDualDragonMagicConfig;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;

/** First release only. The provider owns the entire form lifetime and cooldown.
 * A second release would be a separate, unscreened area attack. */
enum HybridForms implements AciApi.Adapter {
    ASH("wood","fire"), IRONWOOD("wood","iron"), SOLAR_FLARE("white","fire"), BLOOM("wood","white");
    final ResourceLocation id,base,partner,attack;
    HybridForms(String primary,String secondary){
        id=key(name().toLowerCase(java.util.Locale.ROOT)+"_dragon_mode");
        base=key(primary+"_dragon_slayer"); partner=key(secondary+"_dragon_slayer");
        attack=key(primary.equals("wood")?"wood_dragon_roar":"white_dragon_flash");
    }
    private static ResourceLocation key(String path){return ResourceLocation.fromNamespaceAndPath("trnightmare",path);}
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    static HybridForms adapter(ManasSkillInstance i){
        if(!Settings.hybridForms || !Settings.enabled || !Settings.verifiedDefaults || !Settings.nightmaresMagic
              || Settings.legacyNativeAdapters || i==null || i.getSkillId()==null)return null;
        var route=switch(i.getSkillId().getPath()){
            case "bloom_dragon_mode" -> Settings.hybridBloom?BLOOM:null;
            case "ash_dragon_mode" -> ASH;
            case "ironwood_dragon_mode" -> IRONWOOD;
            case "solar_flare_dragon_mode" -> SOLAR_FLARE;
            default -> null;
        };
        return route!=null && route.id.equals(i.getSkillId()) && Profile.MATCH && StockCastOwnership.pinnedPair()
            && i.getSkill().getClass().getName().equals(SlayerArms.ROOT+"ability.magic.dualdragon.HybridModeMagic") ? route:null;
    }
    private static boolean permanent(ManasSkillInstance i){
        return i!=null&&!i.isTemporarySkill()&&!i.shouldRemove()&&i.getMastery()>=0;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var form=adapter(i);
        if(form==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||!VerifiedLanes.extendedActor(a,i)||!NativeOwnership.confirmedUnowned(a)||!DragonDashes.floorPose(a)
            ||DragonForceModes.carrying(a)||SlayerModes.pending(a)||l.getNearestPlayer(a,32)!=null
            ||!permanent(i)||i.isMastered(a)||i.getModes()!=1||i.onCoolDown(0)||!i.canInteractSkill(a)||!i.canActivateSkill(a,0))return false;
        var t=a.getTarget();
        if(t==null||t.getClass()!=Zombie.class||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||t.isBaby()
            ||!DragonDashes.floorPose(t)||!NativeOwnership.confirmedUnowned(t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||a.distanceToSqr(t)<25||a.distanceToSqr(t)>100||t.isInvulnerable()||!t.isPickable())return false;
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||book.getSkill(form.id).orElse(null)!=i||!permanent(book.getSkill(form.base).orElse(null))
            ||!permanent(book.getSkill(form.partner).orElse(null)))return false;
        if(form==BLOOM){
            if(!needsSupport(a,l))return false;
            // Both schools count for Bloom. Only propose it with an available, scoped follow-up.
            if(usable(form,a,i,book.getSkill(SOLAR_FLARE.attack).orElse(null),true))return true;
        }
        return usable(form,a,i,book.getSkill(form.attack).orElse(null),form==SOLAR_FLARE);
    }
    private static boolean wounded(LivingEntity m){
        return m.isAlive() && m.getHealth()>0 && m.getHealth()<=.75f*m.getMaxHealth();
    }
    private static boolean needsSupport(Mob a,ServerLevel l){
        if(wounded(a))return true;
        // Match the provider's actual ally predicate. Only unowned adult teammates can trigger support.
        try{
            return a.getTeam()!=null && !l.getEntitiesOfClass(GoblinEntity.class,a.getBoundingBox().inflate(5),
                g->g!=a && g.getClass()==GoblinEntity.class && !g.isBaby() && wounded(g) && g.getTeam()==a.getTeam()
                && a.distanceToSqr(g)<=25 && a.hasLineOfSight(g) && NativeOwnership.confirmedUnowned(g)
                && g.getTarget()!=a && Native.ally(a,g)).isEmpty();
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean usable(HybridForms form,Mob a,ManasSkillInstance i,ManasSkillInstance next,boolean dash){
        if(!permanent(next)||next.onCoolDown(0)||!next.canActivateSkill(a,0)||!next.canInteractSkill(a)
            ||!(dash?DragonDashes.candidate(a,next):SlayerVolley.candidate(a,next)))return false;
        try{return Native.ready(form,a,i,next);}catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static final class Native {
        static boolean ally(Mob a,Mob g){
            return com.github.hvnbael.trnightmare.ability.magic.fire.explosion.ExplosionBlasts.ally(a,g);
        }
        static boolean ready(HybridForms form,Mob a,ManasSkillInstance i,ManasSkillInstance next){
            var magic=(HybridModeMagic)i.getSkill();
            var h=magic.hybrid();
            if(!h.name().equals(form.name())||HybridDragon.active(a)!=null||DualDragon.mode(a)!=null
                ||HybridDragon.onCooldown(a,h)||!HybridDragon.knowsPartner(a,h))return false;
            var cfg=NightmareDualDragonMagicConfig.get().Hybrids;
            if(form==BLOOM && (cfg.auraRadius!=5 || cfg.bloomHitHealShare!=.06 || cfg.bloomAuraHealShare!=.01))return false;
            if(cfg.durationSeconds!=30||cfg.cooldown!=120||cfg.damageMultiplier!=1.15f||cfg.effectSeconds!=3
                ||cfg.ironwoodReduction!=.3||cfg.ironwoodSlow!=.1||cfg.solarImmuneShare!=.3
                ||magic.getMagiculeCost(a,i,0)!=40000||magic.getAuraCost(a,i,0)!=0||magic.getCastingTime(i,a)!=1)return false;
            var spell=(io.github.manasmods.tensura.ability.magic.Magic)next.getSkill();
            double cost=spell.getMagiculeCost(a,next,0),max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
            var state=TensuraStorages.getExistenceFrom(a);
            return state!=null&&state.getAura()>=spell.getAuraCost(a,next,0)&&Double.isFinite(max)&&max>0&&cost>0
                &&RecoveryBudget.affordable(40000+cost+.1*max,state.getMagicule());
        }
    }
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return 0;}
    public boolean selfOnly(){return true;}
    public double priority(){return 98;}
    public int castTicks(Mob a,ManasSkillInstance i){return 1;}
    public double range(Mob a,ManasSkillInstance i){return 1;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return null;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&adapter(i)==this&&candidate(a,i);}
}
