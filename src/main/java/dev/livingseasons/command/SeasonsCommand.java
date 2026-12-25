package dev.livingseasons.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.livingseasons.body.Body;
import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.SeasonServer;
import dev.livingseasons.season.SeasonState;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.season.Stage;
import dev.livingseasons.settings.Category;
import dev.livingseasons.settings.Preset;
import dev.livingseasons.settings.Setting;
import dev.livingseasons.settings.Settings;
import dev.livingseasons.settings.WorldSettings;
import dev.livingseasons.world.Avalanches;
import dev.livingseasons.world.CatchUp;
import dev.livingseasons.world.Meltwater;
import dev.livingseasons.world.Turns;
import dev.livingseasons.world.Work;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;

/** /seasons: anyone may read, operators may change. */
public final class SeasonsCommand {
	private static final DynamicCommandExceptionType UNKNOWN_SETTING = error("living_seasons.command.unknown_setting");
	private static final DynamicCommandExceptionType BAD_VALUE = error("living_seasons.command.bad_value");
	private static final DynamicCommandExceptionType UNKNOWN_STAGE = error("living_seasons.command.unknown_stage");
	private static final DynamicCommandExceptionType UNKNOWN_PRESET = error("living_seasons.command.unknown_preset");

	private static final SuggestionProvider<CommandSourceStack> STAGES = suggest(() -> Arrays.stream(Stage.ALL).map(Stage::key));
	private static final SuggestionProvider<CommandSourceStack> SETTINGS = suggest(SeasonsCommand::gameplayIds);
	private static final SuggestionProvider<CommandSourceStack> RESETS = suggest(() -> Stream.concat(Stream.of("all"),
			Stream.concat(Arrays.stream(Category.ALL).map(Category::key), gameplayIds())));
	private static final SuggestionProvider<CommandSourceStack> PRESETS = suggest(() -> Arrays.stream(Preset.values()).map(Preset::key));
	private static final SuggestionProvider<CommandSourceStack> VALUES = SuggestionProviders.serverOnly((server, context, builder) -> {
		Setting setting = Settings.byId(StringArgument.getString(context, "setting"));
		if (setting == null) {
			return builder.buildFuture();
		}
		Stream<String> options = switch (setting.type) {
			case SWITCH -> Stream.of("true", "false");
			case CHOICE -> setting.options.stream();
			default -> Stream.of(setting.format(setting.defaultValue), setting.format(setting.min), setting.format(setting.max)).distinct();
		};
		return SuggestionContext.suggest(options, builder);
	});

	private SeasonsCommand() {
	}

	private static DynamicCommandExceptionType error(String key) {
		return new DynamicCommandExceptionType(value -> Component.translatable(key, value));
	}

	private static SuggestionProvider<CommandSourceStack> suggest(java.util.function.Supplier<Stream<String>> values) {
		return SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(values.get(), builder));
	}

	private static Stream<String> gameplayIds() {
		return Settings.all().stream().filter(s -> !s.isClient()).map(s -> s.id);
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		var operator = Commands.<CommandSourceStack>hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS);
		dispatcher.register(Commands.literal("seasons")
				.executes(SeasonsCommand::show)
				.then(Commands.literal("get").executes(SeasonsCommand::show))
				.then(Commands.literal("set").requires(operator)
						.then(Commands.argument("stage", StringArgument.word()).suggests(STAGES)
								.executes(c -> setStage(c, -1))
								.then(Commands.argument("day", IntegerArgument.integer(1))
										.executes(c -> setStage(c, IntegerArgument.getInteger(c, "day"))))))
				.then(Commands.literal("wind").requires(operator)
						.then(Commands.argument("degrees", DoubleArgument.doubleArg(0, 360))
								.then(Commands.argument("strength", DoubleArgument.doubleArg(0, 2)).executes(SeasonsCommand::setWind))))
				.then(Commands.literal("blizzard").requires(operator).executes(SeasonsCommand::blizzard))
				.then(Commands.literal("temperature").requires(operator)
						.then(Commands.argument("celsius", DoubleArgument.doubleArg(25, 45)).executes(SeasonsCommand::setTemperature)))
				.then(Commands.literal("debug").requires(operator).executes(SeasonsCommand::debug)
						.then(Commands.literal("reset").executes(c -> {
							Work.resetStatistics();
							return 1;
						})))
				.then(Commands.literal("config")
						.then(Commands.literal("get")
								.then(Commands.argument("setting", StringArgument.word()).suggests(SETTINGS).executes(SeasonsCommand::getSetting)))
						.then(Commands.literal("set").requires(operator)
								.then(Commands.argument("setting", StringArgument.word()).suggests(SETTINGS)
										.then(Commands.argument("value", StringArgument.word()).suggests(VALUES).executes(SeasonsCommand::setSetting))))
						.then(Commands.literal("reset").requires(operator)
								.then(Commands.argument("target", StringArgument.word()).suggests(RESETS).executes(SeasonsCommand::reset)))
						.then(Commands.literal("preset").requires(operator)
								.then(Commands.argument("name", StringArgument.word()).suggests(PRESETS).executes(SeasonsCommand::preset)))));
	}

	private static int show(CommandContext<CommandSourceStack> context) {
		SeasonView view = SeasonView.SERVER;
		context.getSource().sendSuccess(() -> Component.translatable("living_seasons.command.now", stageName(view.currentStage()), view.day,
				view.daysPerSeason, String.format(Locale.ROOT, "%.1f", view.toNextStage / (double) Calendar.TICKS_PER_DAY),
				(int) Math.round(Math.toDegrees(view.windAngle) % 360 + 360) % 360, String.format(Locale.ROOT, "%.2f", view.windSpeed)), false);
		return view.stage + 1;
	}

	public static Component stageName(Stage stage) {
		return Component.translatable("living_seasons.stage." + stage.key());
	}

	private static int setStage(CommandContext<CommandSourceStack> context, int day) throws CommandSyntaxException {
		String name = StringArgument.getString(context, "stage").toLowerCase(Locale.ROOT);
		Stage stage = Arrays.stream(Stage.ALL).filter(s -> s.key().equals(name)).findFirst().orElseThrow(() -> UNKNOWN_STAGE.create(name));
		var server = context.getSource().getServer();
		SeasonState state = SeasonState.get(server);
		int daysPerStage = state.calendar.daysPerSeason() / Calendar.STAGES;
		int dayInStage = day < 0 ? 1 : Math.min(day, daysPerStage);
		state.calendar.set(stage.season(), stage.part() * daysPerStage + dayInStage,
				Math.floorMod(server.overworld().getOverworldClockTime(), (long) Calendar.TICKS_PER_DAY));
		state.setDirty();
		SeasonServer.dateChanged();
		context.getSource().sendSuccess(() -> Component.translatable("living_seasons.command.set", stageName(stage), dayInStage), true);
		return stage.ordinal() + 1;
	}

	private static int setWind(CommandContext<CommandSourceStack> context) {
		SeasonState state = SeasonState.get(context.getSource().getServer());
		state.windAngle = state.windTargetAngle = Math.toRadians(DoubleArgument.getDouble(context, "degrees"));
		state.windStrength = state.windTargetStrength = DoubleArgument.getDouble(context, "strength");
		state.windTimer = (int) (Settings.WIND_CHANGE.get() * 1200);
		SeasonServer.requestSync();
		context.getSource().sendSuccess(() -> Component.translatable("living_seasons.command.wind"), true);
		return 1;
	}

	private static int blizzard(CommandContext<CommandSourceStack> context) {
		var server = context.getSource().getServer();
		SeasonState state = SeasonState.get(server);
		SeasonServer.startRain(state, server.overworld(), 6000, false, true);
		context.getSource().sendSuccess(() -> Component.translatable(state.blizzard ? "living_seasons.command.blizzard"
				: "living_seasons.command.too_warm"), true);
		return state.blizzard ? 1 : 0;
	}

	private static int setTemperature(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		double value = DoubleArgument.getDouble(context, "celsius");
		Body.set(context.getSource().getPlayerOrException(), value);
		context.getSource().sendSuccess(() -> Component.translatable("living_seasons.command.temperature", String.format(Locale.ROOT, "%.1f", value)), true);
		return 1;
	}

	/** Time per system, for finding out what costs how much. */
	private static int debug(CommandContext<CommandSourceStack> context) {
		context.getSource().sendSuccess(() -> Component.translatable("living_seasons.command.debug.total", millis(Work.averageMillis()), millis(Work.worstMillis())), false);
		for (Work.System system : Work.System.values()) {
			context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "  %-12s %s ms, max %s ms", system.name().toLowerCase(Locale.ROOT),
					millis(Work.averageMillis(system)), millis(Work.worstMillis(system)))), false);
		}
		context.getSource().sendSuccess(() -> Component.translatable("living_seasons.command.debug.queues", Avalanches.waiting(), Meltwater.waiting(), CatchUp.waiting() + Turns.waiting()), false);
		return 1;
	}

	private static String millis(double value) {
		return String.format(Locale.ROOT, "%.3f", value);
	}

	private static Setting setting(CommandContext<CommandSourceStack> context, String argument) throws CommandSyntaxException {
		String id = StringArgument.getString(context, argument);
		Setting setting = Settings.byId(id);
		if (setting == null || setting.isClient()) {
			throw UNKNOWN_SETTING.create(id);
		}
		return setting;
	}

	private static int getSetting(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		Setting setting = setting(context, "setting");
		context.getSource().sendSuccess(() -> Component.translatable("living_seasons.command.config.get", setting.id,
				setting.format(setting.get()), setting.format(setting.defaultValue)), false);
		return (int) setting.get();
	}

	private static int setSetting(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		Setting setting = setting(context, "setting");
		String text = StringArgument.getString(context, "value");
		double value = setting.parse(text);
		if (Double.isNaN(value) || value < setting.min || value > setting.max) {
			throw BAD_VALUE.create(text + " (" + setting.format(setting.min) + " - " + setting.format(setting.max) + ")");
		}
		WorldSettings.set(context.getSource().getServer(), setting, value);
		context.getSource().sendSuccess(() -> Component.translatable("living_seasons.command.config.set", setting.id, setting.format(setting.get())), true);
		return 1;
	}

	private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		String target = StringArgument.getString(context, "target");
		Category category = Category.byKey(target);
		List<Setting> settings;
		if (target.equals("all")) {
			settings = Settings.all();
		} else if (category != null) {
			settings = Settings.in(category);
		} else {
			settings = List.of(setting(context, "target"));
		}
		WorldSettings.reset(context.getSource().getServer(), settings);
		context.getSource().sendSuccess(() -> Component.translatable("living_seasons.command.config.reset", target), true);
		return settings.size();
	}

	private static int preset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		String name = StringArgument.getString(context, "name");
		Preset preset = Preset.byKey(name);
		if (preset == null) {
			throw UNKNOWN_PRESET.create(name);
		}
		WorldSettings.edit(context.getSource().getServer(), preset::apply);
		context.getSource().sendSuccess(() -> Component.translatable("living_seasons.command.config.preset", Component.translatable(preset.nameKey())), true);
		return 1;
	}
}