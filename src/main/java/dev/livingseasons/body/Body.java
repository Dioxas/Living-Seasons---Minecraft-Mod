package dev.livingseasons.body;

import com.mojang.serialization.Codec;
import dev.livingseasons.LivingSeasons;
import dev.livingseasons.item.FreezingBagItem;
import dev.livingseasons.registry.ModItems;
import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.Climate;
import dev.livingseasons.season.DayLength;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.settings.Settings;
import dev.livingseasons.world.HeatSources;
import dev.livingseasons.world.Room;
import dev.livingseasons.world.Rooms;
import dev.livingseasons.world.Work;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Body temperature of players: reads the surroundings once per second and applies the effects of cold and heat. */
public final class Body {
	private static final int INTERVAL = 20;
	/** The client is told when the shown value moves by this much. */
	private static final double VISIBLE = 0.02;
	/** The sun counts as fully up at this height, as a share of its highest point. */
	private static final double FULL_SUN = 0.35;
	private static final int SOLID_SNOW_LAYERS = 7;

	/** The exact value, saved with the player. Not copied on death, so a respawn starts at normal. */
	public static final AttachmentType<Double> TEMPERATURE = AttachmentRegistry.createPersistent(LivingSeasons.id("body_temperature"), Codec.DOUBLE);
	/** The rounded value the player's own client sees. */
	public static final AttachmentType<Float> SHOWN = AttachmentRegistry.create(LivingSeasons.id("shown_temperature"),
			builder -> builder.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));

	public static final ResourceKey<DamageType> FREEZING = ResourceKey.create(Registries.DAMAGE_TYPE, LivingSeasons.id("freezing"));
	public static final ResourceKey<DamageType> HEAT_STROKE = ResourceKey.create(Registries.DAMAGE_TYPE, LivingSeasons.id("heat_stroke"));

	private record Slowdown(Settings.Effect effect, boolean cold, Holder<Attribute> attribute, Identifier id) {
		static Slowdown of(String name, Settings.Effect effect, boolean cold, Holder<Attribute> attribute) {
			return new Slowdown(effect, cold, attribute, LivingSeasons.id("body/" + name));
		}
	}

	private static final List<Slowdown> SLOWDOWNS = List.of(
			Slowdown.of("cold_mining", Settings.COLD_MINING, true, Attributes.BLOCK_BREAK_SPEED),
			Slowdown.of("cold_walking", Settings.COLD_WALKING, true, Attributes.MOVEMENT_SPEED),
			Slowdown.of("cold_attack_speed", Settings.COLD_ATTACK_SPEED, true, Attributes.ATTACK_SPEED),
			Slowdown.of("cold_attack_damage", Settings.COLD_ATTACK_DAMAGE, true, Attributes.ATTACK_DAMAGE),
			Slowdown.of("cold_immobile", Settings.COLD_IMMOBILE, true, Attributes.MOVEMENT_SPEED),
			Slowdown.of("cold_immobile_jump", Settings.COLD_IMMOBILE, true, Attributes.JUMP_STRENGTH),
			Slowdown.of("heat_mining", Settings.HEAT_MINING, false, Attributes.BLOCK_BREAK_SPEED),
			Slowdown.of("heat_walking", Settings.HEAT_WALKING, false, Attributes.MOVEMENT_SPEED),
			Slowdown.of("heat_immobile", Settings.HEAT_IMMOBILE, false, Attributes.MOVEMENT_SPEED),
			Slowdown.of("heat_immobile_jump", Settings.HEAT_IMMOBILE, false, Attributes.JUMP_STRENGTH));

	private static final BodyModel.Surroundings AROUND = new BodyModel.Surroundings();

	private Body() {
	}

	/** Loads the class, which registers the attachments. */
	public static void register() {
	}

	public static double get(Player player) {
		return player.getAttachedOrElse(TEMPERATURE, Settings.BODY_NORMAL.get());
	}

	public static void set(ServerPlayer player, double value) {
		player.setAttached(TEMPERATURE, value);
		Float shown = player.getAttached(SHOWN);
		if (shown == null || Math.abs(shown - value) >= VISIBLE) {
			player.setAttached(SHOWN, (float) value);
		}
	}

	/** Something cold to drink. Never cools below normal. */
	public static void cool(ServerPlayer player, double degrees) {
		double now = get(player);
		double normal = Settings.BODY_NORMAL.get();
		if (now > normal) {
			set(player, Math.max(normal, now - degrees));
		}
	}

	public static boolean affects(ServerPlayer player) {
		return Settings.BODY.on() && player.isAlive() && !player.isCreative() && !player.isSpectator();
	}

	public static void tick(MinecraftServer server) {
		long start = System.nanoTime();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			boolean affected = affects(player);
			if ((player.tickCount + player.getId()) % INTERVAL == 0) {
				if (affected) {
					look(player, AROUND);
					set(player, BodyModel.step(get(player), AROUND, 1));
				} else if (player.hasAttached(TEMPERATURE) && get(player) != Settings.BODY_NORMAL.get()) {
					set(player, Settings.BODY_NORMAL.get());
				}
				applySlowdowns(player, affected ? get(player) : Settings.BODY_NORMAL.get());
			}
			if (affected) {
				hurt(player, get(player));
			}
		}
		Work.book(Work.System.BODY, start);
	}

	private static void applySlowdowns(ServerPlayer player, double temperature) {
		for (Slowdown slowdown : SLOWDOWNS) {
			AttributeInstance attribute = player.getAttribute(slowdown.attribute);
			if (attribute == null) {
				continue;
			}
			double amount = BodyModel.severity(slowdown.effect, temperature, slowdown.cold) * slowdown.effect.strength().get() / 100;
			if (amount <= 0) {
				attribute.removeModifier(slowdown.id);
			} else {
				attribute.addOrUpdateTransientModifier(new AttributeModifier(slowdown.id, -Math.min(1, amount), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
		}
	}

	/** Hunger, periodic damage and the rapid damage of a collapse. */
	private static void hurt(ServerPlayer player, double temperature) {
		int age = player.tickCount;
		if (age % INTERVAL == 0) {
			double hunger = BodyModel.severity(Settings.COLD_HUNGER, temperature, true) * Settings.COLD_HUNGER.strength().get()
					+ BodyModel.severity(Settings.HEAT_HUNGER, temperature, false) * Settings.HEAT_HUNGER.strength().get();
			if (hunger > 0) {
				player.causeFoodExhaustion((float) hunger);
			}
		}
		if (!strike(player, temperature, Settings.COLD_DEATH, true, Settings.DEATH_INTERVAL.get())
				&& !strike(player, temperature, Settings.HEAT_DEATH, false, Settings.DEATH_INTERVAL.get())
				&& !strike(player, temperature, Settings.COLD_DAMAGE, true, Settings.DAMAGE_INTERVAL.get())) {
			strike(player, temperature, Settings.HEAT_DAMAGE, false, Settings.DAMAGE_INTERVAL.get());
		}
	}

	private static boolean strike(ServerPlayer player, double temperature, Settings.Effect effect, boolean cold, double seconds) {
		if (!effect.active(temperature, cold)) {
			return false;
		}
		if (player.tickCount % Math.max(1, (int) Math.round(seconds * 20)) == 0 && effect.strength().get() > 0) {
			ServerLevel level = player.level();
			Holder<DamageType> type = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(cold ? FREEZING : HEAT_STROKE);
			player.hurtServer(level, new DamageSource(type), (float) effect.strength().get());
		}
		return true;
	}

	/** 0 at night, 1 when the sun is well up. */
	public static double sunlight(Level level) {
		double time = Math.floorMod(level.getOverworldClockTime(), (long) Calendar.TICKS_PER_DAY);
		double height = Math.sin(DayLength.remap(time, SeasonView.of(level).daylight) / Calendar.TICKS_PER_DAY * Math.PI * 2);
		return Math.clamp(height / FULL_SUN, 0.0, 1.0);
	}

	/** Fills in everything about the player's surroundings that matters. */
	public static void look(ServerPlayer player, BodyModel.Surroundings s) {
		ServerLevel level = player.level();
		BlockPos eyes = BlockPos.containing(player.getEyePosition());
		SeasonView view = SeasonView.SERVER;
		boolean seesSky = level.canSeeSky(eyes);
		s.neutral = level.dimension() != Level.OVERWORLD || isDeep(level, eyes);
		if (s.neutral) {
			return;
		}
		Holder<Biome> biome = level.getBiome(eyes);
		double sunlight = sunlight(level);
		boolean wet = level.isRainingAt(eyes);
		s.airByDay = Climate.airTemperature(view.year, biome, eyes.getY(), level.getSeaLevel());
		s.air = s.airByDay - Settings.NIGHT_DROP.get() * (1 - sunlight) - (wet ? Settings.BODY_RAIN.get() : 0);
		s.night = sunlight < 0.2;
		s.sun = seesSky && sunlight >= 0.5 && !level.isRaining();
		s.water = player.isInWater();
		s.blizzard = view.blizzard && level.isRaining() && Climate.isSnowing(view.year, biome, eyes, level.getSeaLevel());
		s.freezing = player.hasEffect(MobEffects.FREEZING);
		Climate climate = Climate.behaviour(biome);
		s.mildSeason = view.stages() < 10 && (climate == Climate.TEMPERATE || climate == Climate.OCEAN || climate == Climate.TROPICAL);
		s.buried = Settings.AVALANCHES.on() && Settings.AVALANCHE_BURY.on() && isBuried(level, eyes);
		s.hat = Settings.STRAW_HAT.on() && player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.STRAW_HAT);
		s.armourPieces = 0;
		if (Settings.HEAT_ARMOUR.on()) {
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				if (slot.isArmor() && !player.getItemBySlot(slot).isEmpty()) {
					s.armourPieces++;
				}
			}
		}

		Room room = Rooms.at(level, eyes);
		s.room = room.enclosed;
		s.roomHeated = room.isHeated();
		s.cooled = room.isCooled(eyes) || hasColdBag(player, view.total);
		int around = HeatSources.around(level, eyes, Settings.HEAT_RADIUS.whole());
		int small = (around & 0xFFFF) + (holdsTorch(player) ? 1 : 0);
		s.sources = Math.min(small, Settings.HEAT_SMALL_LIMIT.whole()) + (around >>> 16);
	}

	private static boolean isDeep(ServerLevel level, BlockPos eyes) {
		return Settings.UNDERGROUND.on() && level.getBrightness(LightLayer.SKY, eyes) == 0
				&& eyes.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, eyes.getX(), eyes.getZ()) - Settings.UNDERGROUND_DEPTH.whole();
	}

	private static boolean isBuried(ServerLevel level, BlockPos eyes) {
		BlockState state = level.getBlockState(eyes);
		return state.is(Blocks.SNOW) && state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) >= SOLID_SNOW_LAYERS;
	}

	public static boolean holdsTorch(LivingEntity player) {
		return Settings.HEAT_HELD_TORCH.on()
				&& (player.getMainHandItem().is(ModItems.HELD_HEAT_SOURCES) || player.getOffhandItem().is(ModItems.HELD_HEAT_SOURCES));
	}

	public static boolean hasColdBag(Player player, long total) {
		if (!Settings.FREEZING_BAG.on()) {
			return false;
		}
		if (isColdBag(player.getMainHandItem(), total) || isColdBag(player.getOffhandItem(), total)) {
			return true;
		}
		if (Settings.BAG_HELD.on()) {
			return false;
		}
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			if (isColdBag(player.getInventory().getItem(slot), total)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isColdBag(ItemStack stack, long total) {
		return stack.getItem() instanceof FreezingBagItem && FreezingBagItem.isFrozen(stack, total);
	}
}
