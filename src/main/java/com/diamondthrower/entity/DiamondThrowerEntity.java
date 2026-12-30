package com.diamondthrower.entity;

import com.diamondthrower.ModConstants;
import com.diamondthrower.entity.ai.DefendTargetGoal;
import com.diamondthrower.entity.ai.FetchPandaGoal;
import com.diamondthrower.entity.ai.PausableMoveControl;
import com.diamondthrower.entity.ai.SwordDefenseGoal;
import com.diamondthrower.entity.ai.ThrowDiamondsGoal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import javax.annotation.Nullable;

/** Моб, который бросает алмазы. PathfinderMob – базовый класс мобов, умеющих искать путь. */
public class DiamondThrowerEntity extends PathfinderMob {
	private final PausableMoveControl pausableMoveControl;
	/** Сколько тиков осталось жить. 0 – без ограничения (моб из яйца). */
	private int despawnDelay;

	public DiamondThrowerEntity(EntityType<? extends DiamondThrowerEntity> type, Level level) {
		super(type, level);
		this.pausableMoveControl = new PausableMoveControl(this);
		this.moveControl = this.pausableMoveControl;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				// В 1.20.1 это и предел длины пути: со стандартными 16 обход стены обрывается на полпути.
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.ATTACK_DAMAGE, ModConstants.ATTACK_DAMAGE);
	}

	public PausableMoveControl getPausableMoveControl() {
		return this.pausableMoveControl;
	}

	/** Меньше число – выше приоритет. Цели с разными флагами (MOVE, LOOK, JUMP) работают одновременно. */
	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new SwordDefenseGoal(this));
		this.goalSelector.addGoal(2, new ThrowDiamondsGoal(this));
		this.goalSelector.addGoal(3, new FetchPandaGoal(this));
		this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
		// targetSelector решает, кто враг, а goalSelector – что с ним делать.
		this.targetSelector.addGoal(1, new DefendTargetGoal(this));
	}

	@Override
	protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
		return 1.62F;
	}

	/** Моб не исчезает из-за расстояния до игрока. */
	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return false;
	}

	/** Вызывается один раз при любом появлении: само, команда, яйцо. При загрузке мира не вызывается. */
	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
			@Nullable SpawnGroupData groupData, @Nullable CompoundTag tag) {
		SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, groupData, tag);
		this.giveSwordIfUnarmed();
		PandaEscort.spawnFor(level.getLevel(), this);
		return result;
	}

	private void giveSwordIfUnarmed() {
		if (this.getMainHandItem().isEmpty()) {
			this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
		}
	}

	public void setDespawnDelay(int despawnDelay) {
		this.despawnDelay = despawnDelay;
	}

	public int getDespawnDelay() {
		return this.despawnDelay;
	}

	/** Как у торговца: по истечении срока моб уходит. */
	@Override
	public void aiStep() {
		// Анимация взмаха мечом. В игре это делают только монстры (Monster).
		this.updateSwingTime();
		super.aiStep();

		if (!this.level().isClientSide() && this.despawnDelay > 0 && --this.despawnDelay == 0) {
			PandaEscort.discardOf(this);
			this.discard();
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag output) {
		super.addAdditionalSaveData(output);
		output.putInt("DespawnDelay", this.despawnDelay);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag input) {
		super.readAdditionalSaveData(input);
		this.despawnDelay = input.getInt("DespawnDelay");
		// Мобы из мира, сохранённого до появления меча, и команда /summon с данными.
		this.giveSwordIfUnarmed();
	}
}
