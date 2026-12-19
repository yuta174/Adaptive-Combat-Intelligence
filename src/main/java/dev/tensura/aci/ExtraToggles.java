package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.network.api.util.Changeable;
import net.minecraft.world.entity.Mob;
import net.minecraft.resources.ResourceLocation;
import java.util.*;
/** Uses the same event, native callbacks and dirty tracking as ManasCore's toggle packet. */
final class ExtraToggles {
    private static final String PREFIX="io.github.manasmods.tensura.ability.skill.extra.";
    private static final String OWNED="tensura_aci_toggle_v1";
    private static final List<String> IDS=List.of("strengthen_body","thought_acceleration");
    static boolean supported(ManasSkillInstance i){String name=i.getSkill().getClass().getName();return name.equals(PREFIX+"StrengthenBodySkill")||name.equals(PREFIX+"ThoughtAccelerationSkill");}
    static boolean reconcile(Mob mob,SkillStorage storage,boolean active,boolean allowStart){
        for(String path:IDS){var id=ResourceLocation.fromNamespaceAndPath("tensura",path);var i=storage.getSkill(id).orElse(null);String key=OWNED+"_"+path;
            var data=mob.getPersistentData();boolean ours=data.getInt(key)==1;
            if(i==null||!supported(i)){if(ours)data.putInt(key,0);continue;}
            if(ours&&!i.isToggled()){data.putInt(key,0);ours=false;}
            if(ours&&!active){if(change(mob,storage,i,false)){data.putInt(key,0);return true;}continue;}
            if(active&&allowStart&&!i.isToggled()&&!ours&&!i.onCoolDown(0)&&i.canActivateSkill(mob,0)){
                // Mark before callback so a partial native activation can be cleaned up later.
                data.putInt(key,1);if(change(mob,storage,i,true))return true;data.putInt(key,0);
            }
        }return false;
    }
    static boolean owns(Mob mob){var data=mob.getPersistentData();for(String path:IDS)if(data.getInt(OWNED+"_"+path)==1)return true;return false;}
    private static boolean change(Mob mob,SkillStorage storage,ManasSkillInstance i,boolean desired){
        return change(mob,storage,i,desired,()->true);
    }
    static boolean change(Mob mob,SkillStorage storage,ManasSkillInstance i,boolean desired,java.util.function.BooleanSupplier commit){
        if(i.isToggled()==desired||!i.canBeToggled(mob)||!i.canInteractSkill(mob))return false;
        var request=Changeable.of(i);if(SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(request,mob).isFalse()||request.get()!=i)return false;
        if(i.isToggled()==desired||!i.canBeToggled(mob)||!i.canInteractSkill(mob))return false;
        if(!commit.getAsBoolean())return false;
        i.setToggled(desired);if(desired)i.onToggleOn(mob);else i.onToggleOff(mob);storage.checkAndMarkDirty(i);
        if(Settings.debug)System.getLogger("TensuraACI").log(System.Logger.Level.INFO,"ACI native toggle: "+i.getSkillId()+" active="+desired);return true;
    }
}
