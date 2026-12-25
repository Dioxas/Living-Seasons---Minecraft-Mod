package dev.livingseasons.client.screen;

import java.util.ArrayList;
import java.util.List;

import dev.livingseasons.LivingSeasons;
import dev.livingseasons.client.hud.Thermometer;
import dev.livingseasons.season.Almanac;
import dev.livingseasons.season.Calendar;
import dev.livingseasons.season.Season;
import dev.livingseasons.season.SeasonView;
import dev.livingseasons.season.Stage;
import dev.livingseasons.settings.Settings;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** A paper calendar: today's stage, the time to the next one and what the season means right now. */
public final class CalendarScreen extends Screen {
	private static final Identifier PAPER = LivingSeasons.id("textures/gui/calendar.png");
	private static final int WIDTH = 248;
	private static final int TALLEST = 224;
	/** Size of the paper texture and of the frame around it. */
	private static final int PAPER_SIZE = 64;
	private static final int EDGE = 6;
	private static final int PICTURE_WIDTH = 236;
	private static final int PICTURE_HEIGHT = 40;
	private static final int MARGIN = 12;
	private static final int LINE = 10;

	private static final int INK = 0xFF4A3524;
	private static final int FAINT = 0xFF8A7355;
	private static final int GOOD = 0xFF3E7A2E;
	private static final int BAD = 0xFFA3302A;
	private static final int RULE = 0xFFD9CDB0;
	private static final int[] SEASONS = {0xFF7DBB4A, 0xFFE3B93C, 0xFFD0702A, 0xFF7FB4DB};

	/** The same colours, dark enough to read on paper. */
	private static final int[] SEASON_INK = {0xFF3E7A2E, 0xFF9A6E00, 0xFFA8501A, 0xFF2F6C9A};

	private record Row(FormattedCharSequence text, int colour, int indent) {
	}

	private final List<Row> rows = new ArrayList<>();
	private double scroll;
	private int refresh;

	public CalendarScreen() {
		super(Component.translatable("living_seasons.calendar.title"));
	}

	private int panelHeight() {
		return Math.min(TALLEST, height - 12);
	}

	private int textHeight() {
		return panelHeight() - PICTURE_HEIGHT - 58;
	}

	@Override
	protected void init() {
		write();
	}

	@Override
	public void tick() {
		if (++refresh % 20 == 0) {
			write();
		}
	}

	private void write() {
		rows.clear();
		add(Component.translatable("living_seasons.calendar.here", placeName()).withStyle(style -> style.withBold(true)), INK, 0);
		Almanac almanac = almanac();
		if (almanac == null) {
			add(Component.translatable("living_seasons.calendar.no_seasons"), INK, 0);
			return;
		}
		add(Component.translatable("living_seasons.calendar." + almanac.climate), INK, 0);
		add(seasons(almanac), INK, 0);
		add(Component.translatable("living_seasons.calendar.air", Thermometer.format(almanac.day), Thermometer.format(almanac.night)), FAINT, 0);
		section("now", almanac.now, INK);
		section("good", almanac.good, GOOD);
		section("bad", almanac.bad, BAD);
		scroll = Math.clamp(scroll, 0, longest());
	}

	/** The almanac for the place where the player stands, or null in dimensions without seasons. */
	private @Nullable Almanac almanac() {
		if (minecraft.level == null || minecraft.player == null || minecraft.level.dimension() != Level.OVERWORLD) {
			return null;
		}
		SeasonView view = SeasonView.CLIENT;
		BlockPos here = minecraft.player.blockPosition();
		int seaLevel = minecraft.level.getSeaLevel();
		// Deep underground the weather that matters is the one at the surface.
		return new Almanac(view.year, view.daylight, minecraft.level.getBiome(here.atY(Math.max(here.getY(), seaLevel))), Math.max(here.getY(), seaLevel), seaLevel);
	}

	private Component placeName() {
		if (minecraft.level == null || minecraft.player == null) {
			return Component.empty();
		}
		BlockPos here = minecraft.player.blockPosition();
		if (minecraft.level.dimension() == Level.OVERWORLD) {
			here = here.atY(Math.max(here.getY(), minecraft.level.getSeaLevel()));
		}
		return minecraft.level.getBiome(here).unwrapKey().<Component>map(key -> Component.translatable(key.identifier().toLanguageKey("biome")))
				.orElseGet(() -> Component.literal("?"));
	}

	/** The four seasons in one line. Those that change nothing here are crossed out. */
	private static Component seasons(Almanac almanac) {
		MutableComponent line = Component.translatable("living_seasons.calendar.seasons_here");
		for (Season season : Season.ALL) {
			boolean works = almanac.works[season.ordinal()];
			int colour = works ? SEASON_INK[season.ordinal()] : FAINT;
			line.append(" ").append(Component.translatable("living_seasons.season." + season.key())
					.withStyle(style -> style.withColor(colour & 0xFFFFFF).withStrikethrough(!works)));
		}
		return line;
	}

	private void section(String title, List<Almanac.Line> lines, int colour) {
		if (lines.isEmpty() && !title.equals("now")) {
			return;
		}
		rows.add(new Row(FormattedCharSequence.EMPTY, 0, 0));
		add(Component.translatable("living_seasons.calendar." + title).withStyle(style -> style.withBold(true)), colour, 0);
		for (Almanac.Line line : lines) {
			add(Component.translatable("living_seasons.calendar." + line.key(), line.values()), INK, 8);
		}
		if (lines.isEmpty()) {
			add(Component.translatable("living_seasons.calendar.nothing"), INK, 8);
		}
	}

	private void add(Component text, int colour, int indent) {
		for (FormattedCharSequence line : font.split(text, WIDTH - 2 * MARGIN - indent - 4)) {
			rows.add(new Row(line, colour, indent));
			indent = indent == 0 ? 0 : indent;
		}
	}

	private int longest() {
		return Math.max(0, rows.size() * LINE - textHeight());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		SeasonView view = SeasonView.CLIENT;
		Stage stage = view.currentStage();
		Season season = stage.season();
		int left = (width - WIDTH) / 2;
		int top = (height - panelHeight()) / 2;
		paper(graphics, left, top, WIDTH, panelHeight());
		Identifier picture = LivingSeasons.id("textures/gui/calendar_" + season.key() + ".png");
		graphics.blit(GuiPipeline.TEXTURED, picture, left + EDGE, top + EDGE, 0, 0, PICTURE_WIDTH, PICTURE_HEIGHT, PICTURE_WIDTH, PICTURE_HEIGHT);
		int y = top + EDGE + PICTURE_HEIGHT + 5;
		Component name = Component.translatable("living_seasons.stage." + stage.key()).withStyle(style -> style.withBold(true));
		graphics.text(font, name, left + MARGIN, y, INK, false);
		int year = (int) (view.total / Math.max(1, 4L * view.daysPerSeason * Calendar.TICKS_PER_DAY)) + 1;
		Component day = Component.translatable("living_seasons.calendar.day", view.day, view.daysPerSeason, year);
		graphics.text(font, day, left + WIDTH - MARGIN - font.width(day), y, FAINT, false);
		y += 12;
		year(graphics, left + MARGIN, y, WIDTH - 2 * MARGIN, view.year);
		y += 11;
		if (Settings.FREEZE_SEASON.on()) {
			graphics.text(font, Component.translatable("living_seasons.calendar.paused"), left + MARGIN, y, FAINT, false);
		} else {
			Stage next = Stage.ALL[(stage.ordinal() + 1) % 12];
			Component soon = Component.translatable("living_seasons.calendar.next_stage", Component.translatable("living_seasons.stage." + next.key()),
					time(view.toNextStage));
			graphics.text(font, soon, left + MARGIN, y, INK, false);
			Component later = Component.translatable("living_seasons.calendar.next_stage",
					Component.translatable("living_seasons.season." + season.next().key()), time(view.toNextSeason));
			if (next.season() == season && font.width(soon) + font.width(later) + 2 * MARGIN + 8 < WIDTH) {
				graphics.text(font, later, left + WIDTH - MARGIN - font.width(later), y, FAINT, false);
			} else if (next.season() == season) {
				y += LINE;
				graphics.text(font, later, left + MARGIN, y, FAINT, false);
			}
		}
		int textTop = top + panelHeight() - EDGE - textHeight() + 6;
		graphics.fill(left + MARGIN, textTop - 2, left + WIDTH - MARGIN, textTop - 1, RULE);
		int textBottom = top + panelHeight() - EDGE - 2;
		graphics.enableScissor(left, textTop, left + WIDTH, textBottom);
		int at = textTop + 2 - (int) scroll;
		for (Row row : rows) {
			graphics.text(font, row.text, left + MARGIN + row.indent, at, row.colour, false);
			at += LINE;
		}
		graphics.disableScissor();
		if (longest() > 0) {
			int track = textBottom - textTop;
			int size = Math.max(12, track * textHeight() / (rows.size() * LINE));
			int offset = (int) ((track - size) * scroll / longest());
			graphics.fill(left + WIDTH - EDGE - 4, textTop, left + WIDTH - EDGE - 2, textBottom, RULE);
			graphics.fill(left + WIDTH - EDGE - 4, textTop + offset, left + WIDTH - EDGE - 2, textTop + offset + size, FAINT);
		}
	}

	/** The paper keeps its frame at any size; only the middle is repeated. */
	private static void paper(GuiGraphicsExtractor graphics, int left, int top, int width, int height) {
		int middle = PAPER_SIZE - 2 * EDGE;
		for (int y = 0; y < height;) {
			boolean last = y >= height - EDGE;
			int v = y == 0 ? 0 : last ? PAPER_SIZE - EDGE : EDGE;
			int h = y == 0 || last ? EDGE : Math.min(middle, height - EDGE - y);
			for (int x = 0; x < width;) {
				boolean end = x >= width - EDGE;
				int u = x == 0 ? 0 : end ? PAPER_SIZE - EDGE : EDGE;
				int w = x == 0 || end ? EDGE : Math.min(middle, width - EDGE - x);
				graphics.blit(GuiPipeline.TEXTURED, PAPER, left + x, top + y, u, v, w, h, PAPER_SIZE, PAPER_SIZE);
				x += w;
			}
			y += h;
		}
	}

	/** The whole year as a bar of twelve stages with a mark at today. */
	private static void year(GuiGraphicsExtractor graphics, int x, int y, int width, double year) {
		for (int i = 0; i < 12; i++) {
			int from = x + i * width / 12;
			int to = x + (i + 1) * width / 12;
			graphics.fill(from, y, to - 1, y + 5, SEASONS[i / 3]);
		}
		int now = x + (int) (year * width);
		graphics.fill(now - 1, y - 2, now + 1, y + 7, INK);
	}

	private static Component time(long ticks) {
		long hours = ticks / (Calendar.TICKS_PER_DAY / 24);
		if (hours >= 24) {
			return Component.translatable("living_seasons.calendar.time.days", hours / 24, hours % 24);
		}
		return Component.translatable("living_seasons.calendar.time.hours", hours, ticks % 1000 * 60 / 1000);
	}

	private boolean scrollBy(double amount) {
		double before = scroll;
		scroll = Math.clamp(scroll + amount, 0, longest());
		return scroll != before;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return scrollBy(-scrollY * 2 * LINE);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isUp() || event.isDown()) {
			return scrollBy(event.isUp() ? -2 * LINE : 2 * LINE);
		}
		return super.keyPressed(event);
	}

	@Override
	public Component getNarrationMessage() {
		SeasonView view = SeasonView.CLIENT;
		Almanac almanac = almanac();
		List<Component> all = new ArrayList<>();
		all.add(title);
		all.add(Component.translatable("living_seasons.stage." + view.currentStage().key()));
		all.add(Component.translatable("living_seasons.calendar.here", placeName()));
		if (almanac == null) {
			all.add(Component.translatable("living_seasons.calendar.no_seasons"));
			return CommonComponents.joinForNarration(all.toArray(Component[]::new));
		}
		all.add(Component.translatable("living_seasons.calendar." + almanac.climate));
		for (Season season : Season.ALL) {
			if (!almanac.works[season.ordinal()]) {
				all.add(Component.translatable("living_seasons.calendar.no_effect", Component.translatable("living_seasons.season." + season.key())));
			}
		}
		for (List<Almanac.Line> lines : List.of(almanac.now, almanac.good, almanac.bad)) {
			for (Almanac.Line line : lines) {
				all.add(Component.translatable("living_seasons.calendar." + line.key(), line.values()));
			}
		}
		return CommonComponents.joinForNarration(all.toArray(Component[]::new));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean isInGameUi() {
		return true;
	}
}