package com.bytecompanion.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;

public class ByteEntity extends Animal {
    private int giftCooldown = 0;
    private int hungerTicks = 0;

    public ByteEntity(EntityType<? extends Animal> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.ARMOR, 6.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.35D));
        this.goalSelector.addGoal(2, new FollowOwnerLikePlayerGoal(this, 1.15D, 3.0F, 12.0F));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1D, true));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.9D));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (giftCooldown > 0) giftCooldown--;
        hungerTicks++;
        if (hungerTicks >= 24000) {
            hungerTicks = 0;
            if (getHealth() < getMaxHealth()) heal(1.0F);
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!level().isClientSide && player instanceof ServerPlayer serverPlayer) {
            if (held.is(Items.BREAD) || held.is(Items.COOKED_BEEF) || held.is(Items.GOLDEN_CARROT)) {
                if (!player.getAbilities().instabuild) held.shrink(1);
                heal(4.0F);
                serverPlayer.sendSystemMessage(Component.literal("BYTE: Спасибо! Я это запомню. Теперь у меня больше сил!"));
                return InteractionResult.CONSUME;
            }
            if (held.is(Items.DIAMOND) && giftCooldown == 0) {
                if (!player.getAbilities().instabuild) held.shrink(1);
                giftCooldown = 24000;
                serverPlayer.sendSystemMessage(Component.literal("BYTE: Сделка! Я сохраню этот алмаз для нашего общего проекта."));
                return InteractionResult.CONSUME;
            }
            serverPlayer.sendSystemMessage(Component.literal("BYTE: Привет! Дай мне еду, кровать и инструменты — и я помогу тебе в приключениях."));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.BREAD) || stack.is(Items.COOKED_BEEF) || stack.is(Items.GOLDEN_CARROT);
    }

    @Override
    public ByteEntity getBreedOffspring(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.AgeableMob other) {
        return null;
    }

    private static class FollowOwnerLikePlayerGoal extends Goal {
        private final ByteEntity mob;
        private final double speed;
        private final float startDistance;
        private final float stopDistance;
        private Player target;

        FollowOwnerLikePlayerGoal(ByteEntity mob, double speed, float startDistance, float stopDistance) {
            this.mob = mob; this.speed = speed; this.startDistance = startDistance; this.stopDistance = stopDistance;
        }

        @Override public boolean canUse() {
            Player p = mob.level().getNearestPlayer(mob, stopDistance);
            if (p == null || p.isSpectator()) return false;
            target = p;
            return mob.distanceToSqr(p) > startDistance * startDistance;
        }

        @Override public boolean canContinueToUse() {
            return target != null && target.isAlive() && mob.distanceToSqr(target) > 2.25D;
        }

        @Override public void tick() {
            if (target != null) mob.getNavigation().moveTo(target, speed);
        }
    }
}
