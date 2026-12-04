package net.minecraft.world.entity;
import java.util.UUID; public class TamableAnimal extends Mob implements OwnableEntity { public UUID getOwnerUUID(){return null;} public LivingEntity getOwner(){return null;} public boolean isOrderedToSit(){return false;} }
