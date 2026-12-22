package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.common.GravityFieldSkill;
import io.github.manasmods.tensura.entity.magic.field.GravityField;
import io.github.manasmods.tensura.entity.monster.WarGnomeEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Exact .250 War Gnome approach. Reuses the native self press, not either stock/persistent field mode. */
final class GravityStep {
    static final StandardCast.Profile INPUT=new StandardCast.Profile(AciApi.Role.BUFF,0,68,false,false,
        (a,i)->1,(a,i,r)->null,(a,t,i)->a==t&&candidate(a,i),t->null,true);
    static boolean shape(ManasSkillInstance i) {
        return Settings.warGnomeGravityStep&&!Settings.legacyNativeAdapters&&i!=null&&GravitySelf.exact(i);
    }
    static boolean candidate(Mob a,ManasSkillInstance i) {
        return shape(i)&&a.getClass()==WarGnomeEntity.class&&approach(a,Combat.currentHostile(a),i,true);
    }
    static boolean approach(Mob a,LivingEntity enemy,ManasSkillInstance i,boolean before) {
        if(!shape(i)||!Settings.enabled||!Settings.verifiedDefaults||a.getClass()!=WarGnomeEntity.class
                ||!(enemy instanceof Mob foe)||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
                ||!a.onGround()||a.isSleeping()||a.isBaby()||a.isUsingItem()||a.isPassenger()||a.isVehicle()
                ||a.isInWaterOrBubble()||a.isShiftKeyDown()||a.isOnFire()
                ||!Combat.ordinaryMovementMob(a)||!Combat.eligibleBaseDelayedAttack(a,foe)
                ||!VerifiedLanes.fieldOpponent(a,foe)||!BuiltInRegistries.ENTITY_TYPE.getKey(foe.getType()).getNamespace().equals("minecraft")
                ||!foe.onGround()||Math.abs(a.getY()-foe.getY())>.25||a.distanceToSqr(foe)<13*13||a.distanceToSqr(foe)>18*18
                ||a.getAttributeValue(Attributes.MOVEMENT_SPEED)<=.01||((WarGnomeEntity)a).getMagicID()!=0
                ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(foe)
                ||SerpentLance.summoned(a)||SerpentLance.summoned(foe)||i.shouldRemove()||i.isTemporarySkill()||i.isToggled()
                ||!i.canInteractSkill(a)
                ||l.getEntity(a.getUUID())!=a||l.getEntity(foe.getUUID())!=foe
                ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(foe)<256)
                ||!OfflinePackProjectileProfile.matches())return false;
        var skills=SkillAPI.getSkillsFrom(a);
        if(skills==null||skills.getSkill(GravitySelf.ID).orElse(null)!=i)return false;
        if(before){
            var x=TensuraStorages.getExistenceFrom(a);var s=(GravityFieldSkill)i.getSkill();
            double cost=s.getMagiculeCost(a,i,0);
            if(x==null||!GravitySelf.clear(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0)
                    ||!Double.isFinite(cost)||cost<1||cost>10_000||!Double.isFinite(x.getMagicule())
                    ||x.getMagicule()<cost||s.getAuraCost(a,i,0)!=0)return false;
        }
        Vec3 start=a.position(),end=foe.position();
        // The stock 10-block Gravity Field and sphere can be active independently of this mode.
        // Never add sprint/fall behavior to a gnome already inside a Gravity Field.
        if(!l.getEntitiesOfClass(GravityField.class,new AABB(start,end).inflate(2),e->!e.isRemoved()).isEmpty())return false;
        // Do not boost an approach across a ledge, liquid or dangerous floor.
        int samples=(int)Math.ceil(a.distanceTo(foe)*2);
        for(int n=0;n<=samples;n++){
            var at=BlockPos.containing(start.lerp(end,n/(double)samples));
            if(!l.hasChunkAt(at)||!safe(l,at))return false;
        }
        return true;
    }
    private static boolean safe(ServerLevel l,BlockPos at) {
        var floor=at.below();var ground=l.getBlockState(floor);
        return ground.isFaceSturdy(l,floor, Direction.UP)&&!ground.is(Blocks.MAGMA_BLOCK)
            &&l.getFluidState(floor).isEmpty()
            &&l.getBlockState(at).isAir()&&l.getBlockState(at.above()).isAir()
            &&l.getBlockState(at.above(2)).isAir();
    }
    private GravityStep(){}
}
