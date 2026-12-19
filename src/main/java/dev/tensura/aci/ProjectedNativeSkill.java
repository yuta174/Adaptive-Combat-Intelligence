package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import net.minecraft.nbt.CompoundTag;

/** Native Tensura bodies store a serialized instance copy, never the actor's learned Java object.
 * A seal is captured only after checking the exact spawning transaction; it does not grant authority.
 */
final class ProjectedNativeSkill {
    private ProjectedNativeSkill(){}
    static boolean definition(ManasSkillInstance decoded,ManasSkillInstance learned){
        return decoded!=null&&learned!=null&&learned.getSkillId()!=null
            &&learned.getSkillId().equals(decoded.getSkillId())&&decoded.getSkill()==learned.getSkill();
    }
    static CompoundTag seal(TensuraProjectile nativeBody,ManasSkillInstance learned){
        try{
            var decoded=nativeBody.getSkill();
            return definition(decoded,learned)?decoded.toNBT().copy():null;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    static boolean matches(TensuraProjectile nativeBody,ManasSkillInstance learned,CompoundTag seal){
        if(seal==null)return false;
        try{return matches(nativeBody.getSkill(),learned,seal);}
        catch(RuntimeException|LinkageError unavailable){return false;}
    }
    static boolean matches(ManasSkillInstance decoded,ManasSkillInstance learned,CompoundTag seal){
        if(seal==null)return false;
        try{return definition(decoded,learned)&&seal.equals(decoded.toNBT());}
        catch(RuntimeException|LinkageError unavailable){return false;}
    }
}
