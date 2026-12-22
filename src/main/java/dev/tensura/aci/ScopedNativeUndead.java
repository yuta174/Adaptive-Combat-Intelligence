package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.entity.human.undead.ZombieHumanoidEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.GreaterDaemonEntity;
import io.github.manasmods.tensura.entity.variant.ZombieVariant;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.AddValue;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Exact ordinary Zombie mode of the two stock necromancy summons, not a general creature factory. */
final class ScopedNativeUndead {
    static final String BASE="io.github.manasmods.tensura.ability.magic.spiritual.necromancy.";
    static final String LESSER=BASE+"CreateLesserUndeadMagic",GREATER=BASE+"CreateGreaterUndeadMagic";
    static final ResourceLocation LESSER_ID=ResourceLocation.parse("tensura:create_lesser_undead");
    private ScopedNativeUndead(){}

    static boolean configured(boolean greater){
        var c=ConfigRegistry.getConfig(SpiritualMagicConfig.class);
        if(c==null)return false;
        if(greater){
            var p=c.CreateGreaterUndead;
            return p!=null&&p.castTime==120&&p.magiculeCost==8000D&&p.undeadDuration==300
                &&p.undeadNumber==1&&p.undeadNumberSneak==3&&p.undeadNumberSneakMastered==6
                &&p.undeadHP==100&&p.undeadAttack==5&&p.undeadEpBoost==5000&&p.undeadSharpness==1
                &&p.cooldown==10&&p.cooldownMastered==5;
        }
        var p=c.CreateLesserUndead;
        return p!=null&&p.castTime==80&&p.magiculeCost==800D&&p.undeadDuration==300&&p.undeadNumber==1
            &&p.undeadNumberMastered==3&&p.undeadHP==20&&p.undeadAttack==5&&p.cooldown==10&&p.cooldownMastered==5;
    }

    static boolean caster(Mob a,boolean greater){
        if(a.getClass()!=GoblinEntity.class&&a.getClass()!=GreaterDaemonEntity.class)return false;
        if(!greater)return true;
        var book=SkillAPI.getSkillsFrom(a);
        ManasSkillInstance prerequisite=book==null?null:book.getSkill(LESSER_ID).orElse(null);
        return prerequisite!=null&&LESSER.equals(prerequisite.getSkill().getClass().getName())
            &&!prerequisite.isTemporarySkill()&&!prerequisite.isSubInstance()&&!prerequisite.shouldRemove()
            &&prerequisite.isMastered(a);
    }

    static boolean cleanTag(ManasSkillInstance i){
        var tag=i.getTag();
        return tag==null||tag.getAllKeys().stream().noneMatch(k->k.equals("SummonUUID")||k.startsWith("SummonUUID_")
            ||k.equals("circleX")||k.equals("circleY")||k.equals("circleZ"));
    }

    static boolean sword(ItemStack stack){
        if(stack.isEmpty()||!stack.is(Items.IRON_SWORD)||stack.getCount()!=1)return false;
        var enchants=stack.get(DataComponents.ENCHANTMENTS);
        if(enchants==null||enchants.entrySet().size()!=1)return false;
        var entry=enchants.entrySet().iterator().next();
        var enchantment=entry.getKey().value();
        var effects=enchantment.getEffects(EnchantmentEffectComponents.DAMAGE);
        if(!entry.getKey().is(Enchantments.SHARPNESS)||entry.getIntValue()!=1||enchantment.effects().keySet().size()!=1
            ||!enchantment.definition().slots().equals(java.util.List.of(EquipmentSlotGroup.MAINHAND))||effects.size()!=1
            ||stack.has(DataComponents.CUSTOM_DATA)||stack.has(DataComponents.UNBREAKABLE))return false;
        var damage=effects.get(0);
        return damage.requirements().isEmpty()&&damage.effect() instanceof AddValue add
            &&add.value() instanceof LevelBasedValue.Linear v&&v.base()==1F&&v.perLevelAboveFirst()==.5F;
    }

    static boolean body(Mob m,boolean greater,ItemStack sword,boolean broken){
        if(m.getClass()!=ZombieHumanoidEntity.class)return false;
        var undead=(ZombieHumanoidEntity)m;
        if(undead.isBaby()||undead.getVariant()!=ZombieVariant.DEFAULT||undead.shouldBurnInSunlight()
            ||Float.compare(undead.getBbWidth(),.6F)!=0||Float.compare(undead.getBbHeight(),1.8F)!=0
            ||undead.isOnFire()||undead.isInLiquid())return false;
        for(var slot:EquipmentSlot.values())if(slot!=EquipmentSlot.MAINHAND&&!m.getItemBySlot(slot).isEmpty())return false;
        var main=m.getMainHandItem();
        return greater ? (broken?main.isEmpty():main==sword&&sword(sword)) : main.isEmpty();
    }

    static boolean stats(Mob m,boolean greater){
        var hp=m.getAttribute(Attributes.MAX_HEALTH);var at=m.getAttribute(Attributes.ATTACK_DAMAGE);
        return hp!=null&&at!=null&&hp.getBaseValue()==(greater?100D:20D)&&at.getBaseValue()==5D
            &&m.getHealth()==(greater?100F:20F);
    }

    static boolean post(Mob m,boolean greater,Runnable stock){
        if(!greater){stock.run();return stats(m,false);}
        var ex=TensuraStorages.getExistenceFrom(m);
        var attr=m.getAttribute(TensuraAttributes.MAX_MAGICULE);
        if(ex==null||attr==null)return false;
        double base=attr.getBaseValue(),mp=ex.getMagicule(),ap=ex.getAura();
        if(!Double.isFinite(base)||!Double.isFinite(mp)||!Double.isFinite(ap)||base<0D||mp<0D)return false;
        stock.run();
        double limit=m.getAttributeValue(TensuraAttributes.LIMITED_SPIRITUAL_MAX_MAGICULE);
        double cap=limit>0D?Math.min(attr.getValue(),limit):attr.getValue();
        return TensuraStorages.getExistenceFrom(m)==ex&&m.getAttribute(TensuraAttributes.MAX_MAGICULE)==attr
            &&attr.getBaseValue()==base+5000D&&Double.isFinite(cap)&&Double.isFinite(limit)
            &&ex.getMagicule()==Math.min(mp+5000D,cap)&&ex.getAura()==ap&&stats(m,true);
    }

    /** Shaded native contact space: not a rewritten sunlight test, and never loads chunks. */
    static boolean safe(ServerLevel w,AABB box,double eye){
        int x0=(int)Math.floor(box.minX+1.e-6D),x1=(int)Math.floor(box.maxX-1.e-6D);
        int z0=(int)Math.floor(box.minZ+1.e-6D),z1=(int)Math.floor(box.maxZ-1.e-6D);
        int y0=(int)Math.floor(box.minY+1.e-6D),y1=(int)Math.floor(box.maxY-1.e-6D);
        if(x1-x0>4||z1-z0>4||y1-y0>5||w.containsAnyLiquid(box))return false;
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
            if(w.canSeeSky(BlockPos.containing(x,eye,z)))return false;
            for(int y=y0;y<=y1;y++)if(!w.getBlockState(new BlockPos(x,y,z)).isAir())return false;
        }
        return true;
    }

    static boolean bodyPath(ServerLevel w,Mob p,Vec3 motion){
        AABB swept=p.getBoundingBox().expandTowards(motion);
        return safe(w,swept,Math.max(p.getEyeY(),p.getEyeY()+motion.y));
    }
}
