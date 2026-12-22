package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.common.CorrosionSkill;
import io.github.manasmods.tensura.entity.monster.OrcLordEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import java.util.function.BooleanSupplier;

/** Don't borrow Corrosion on the specific native attack that already owns the Starved debuff. */
public final class OrcStockCorrosion {
    private static final ResourceLocation LORD=ResourceLocation.parse("tensura:orc_lord");
    private static final ResourceLocation STARVED=ResourceLocation.parse("tensura:starved");
    private static final ThreadLocal<Contact> STOCK=new ThreadLocal<>();
    private record Contact(Mob actor,LivingEntity target){}
    private OrcStockCorrosion(){}

    public static boolean strike(OrcLordEntity actor,Entity victim,BooleanSupplier nativeStrike){
        if(!Settings.enabled||!Settings.touchSkills||(!Settings.corrosion&&!Settings.corrosionWither)
            ||!(victim instanceof LivingEntity target)||!(actor.level() instanceof ServerLevel l)
            ||!l.getServer().isSameThread()||!VerifiedLanes.pinnedCore()||!OfflinePackProjectileProfile.matches()
            ||!exact(actor))return nativeStrike.getAsBoolean();
        var before=STOCK.get();
        STOCK.set(new Contact(actor,target));
        try{return nativeStrike.getAsBoolean();}
        finally{if(before==null)STOCK.remove();else STOCK.set(before);}
    }

    private static boolean exact(OrcLordEntity actor){
        var key=BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType());
        return actor.getClass()==OrcLordEntity.class&&LORD.equals(key);
    }
    static boolean owns(Mob a,LivingEntity target,ManasSkillInstance i){
        var f=STOCK.get();
        if(f==null||f.actor!=a||f.target!=target||!TouchContact.CORROSION_ID.equals(i.getSkillId())
            ||i.getSkill().getClass()!=CorrosionSkill.class)return false;
        // This mirrors the stock Orc Lord method's live Starved check. Do not veto other native/manual inputs.
        var skills=SkillAPI.getSkillsFrom(a);if(skills==null||skills.getSkill(TouchContact.CORROSION_ID).orElse(null)!=i)return false;
        var starved=skills.getSkill(STARVED).orElse(null);
        return starved!=null&&starved.canInteractSkill(a);
    }
}
