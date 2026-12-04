package net.minecraft.world.entity; import java.util.UUID; public interface OwnableEntity {UUID getOwnerUUID(); default LivingEntity getOwner(){return null;}}
