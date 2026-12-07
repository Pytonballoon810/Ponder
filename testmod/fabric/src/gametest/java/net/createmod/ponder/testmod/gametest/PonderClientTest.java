package net.createmod.ponder.testmod.gametest;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import net.createmod.catnip.api.client.gui.ConfirmationScreen;
import net.createmod.catnip.api.client.gui.ScreenOpener;
import net.createmod.catnip.api.lang.LangBuilder;
import net.createmod.catnip.impl.client.gui.config.ConfigScreen;
import net.createmod.catnip.impl.client.gui.config.RootConfigScreen;
import net.createmod.catnip.impl.client.gui.config.entry.list.ConfigEntryList;
import net.createmod.ponder.impl.client.PonderClientConfig;
import net.createmod.ponder.impl.client.gui.PonderIndexScreen;
import net.createmod.ponder.impl.client.gui.PonderTagIndexScreen;
import net.createmod.ponder.impl.client.gui.PonderUI;
import net.createmod.ponder.impl.client.tooltip.PonderTooltipHandler;
import net.createmod.ponder.testmod.client.DemoScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/// Test client only (never in the published jars). Walks the Ponder and Catnip screens on Minecraft 26.3,
/// checks the features restored from 1.21.1, and takes a screenshot of each screen for a visual check.
/// Screenshots: testmod/fabric/build/run/clientGameTest/screenshots.
public final class PonderClientTest implements FabricClientGameTest {
	private static final int DEBUG_SCENES = 8;

	@Override
	public void runTest(ClientGameTestContext context) {
		checkSearchScoring();
		checkForGoggles(context);

		try (TestSingleplayerContext ignored = context.worldBuilder().create()) {
			context.waitTicks(20);
			// shows the scenes' default texts instead of raw lang keys (the testmod ships no lang file)
			context.runOnClient(_ -> PonderClientConfig.INSTANCE.editingMode.set(true));

			checkPonderScenes(context);
			checkIndexScreens(context);
			checkHoveredStackCallback(context);
			checkConfigSearch(context);
			checkRootConfigScreen(context);
			checkConfirmationBackdrop(context);
			checkTransition(context);

			context.setScreen(RenderCheckScreen::new);
			context.waitTicks(5);
			context.takeScreenshot("ponder_render_check");
			context.setScreen(() -> null);
		}
	}

	/// The fuzzy search score from 1.21.1 #84: substring matches, one typo per three characters, nothing unrelated.
	private static void checkSearchScoring() {
		float exact = score("speed", "rotationspeed");
		float typo = score("rotatonspeed", "rotationspeed");
		float unrelated = score("stress", "rotationspeed");
		check(exact < 0.01f, "exact substring should score ~0, was " + exact);
		check(typo <= 0.8f, "one typo should still match, was " + typo);
		check(unrelated > 0.8f, "unrelated name should not match, was " + unrelated);
	}

	private static float score(String query, String target) {
		try {
			Method method = ConfigEntryList.class.getDeclaredMethod("relevanceScore", String.class, String.class);
			method.setAccessible(true);
			return (float) method.invoke(null, query, target);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/// LangBuilder.forGoggles was restored for Create: it indents by 4 spaces (more with a wider font).
	private static void checkForGoggles(ClientGameTestContext context) {
		context.runOnClient(client -> {
			List<MutableComponent> tooltip = new java.util.ArrayList<>();
			new LangBuilder("ponder").text("Stress").forGoggles(tooltip);
			new LangBuilder("ponder").text("Speed").forGoggles(tooltip, 1);
			String first = tooltip.get(0).getString();
			String second = tooltip.get(1).getString();
			check(first.endsWith("Stress") && first.startsWith("    "), "forGoggles should indent: '" + first + "'");
			check(second.indexOf('S') > first.indexOf('S'), "extra indent should indent further: '" + second + "'");
		});
	}

	/// All eight debug scenes (blocks, fluids, particles, parrots, sections ...), one screenshot each.
	private static void checkPonderScenes(ClientGameTestContext context) {
		context.setScreen(() -> PonderUI.of(new ItemStack(Items.SPYGLASS)));
		context.waitForScreen(PonderUI.class);

		for (int scene = 1; scene <= DEBUG_SCENES; scene++) {
			context.waitTicks(scene == 5 ? 75 : 45); // scene 5 starts emitting particles after 50 ticks
			context.takeScreenshot("ponder_scene_" + scene);
			if (scene < DEBUG_SCENES) {
				context.runOnClient(client -> current(client).mouseScrolled(0, 0, 0, 1));
			}
		}
	}

	private static void checkIndexScreens(ClientGameTestContext context) {
		context.setScreen(PonderIndexScreen::new);
		context.waitTicks(15);
		context.takeScreenshot("ponder_index");

		context.setScreen(PonderTagIndexScreen::new);
		context.waitTicks(15);
		context.takeScreenshot("ponder_tag_index");
	}

	/// PonderTooltipHandler's hovered-stack callbacks were restored for Create.
	private static void checkHoveredStackCallback(ClientGameTestContext context) {
		context.runOnClient(client -> {
			List<ItemStack> seen = new java.util.ArrayList<>();
			java.util.function.Consumer<ItemStack> callback = seen::add;
			PonderTooltipHandler.registerHoveredPonderStackCallback(callback);
			try {
				new ItemStack(Items.SPYGLASS).getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(client.level), client.player,
					net.minecraft.world.item.TooltipFlag.NORMAL);
				new ItemStack(Items.STONE).getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(client.level), client.player,
					net.minecraft.world.item.TooltipFlag.NORMAL);
			} finally {
				PonderTooltipHandler.removeHoveredPonderStackCallback(callback);
			}
			check(seen.size() == 1 && seen.getFirst().is(Items.SPYGLASS),
				"callback should fire once, for the ponderable spyglass only; saw " + seen);
		});
	}

	/// The config search finds values in sub-categories, ranks them, tolerates typos and shows "no results" in red.
	private static void checkConfigSearch(ClientGameTestContext context) {
		context.setScreen(() -> ConfigScreen.find(GameTestConfig.ID).orElseThrow());
		context.waitForScreen(ConfigScreen.class);
		context.waitTicks(10);
		context.takeScreenshot("config_root");

		search(context, "stres limt");
		context.runOnClient(client -> {
			List<String> names = entryNames(current(client));
			check(names.equals(List.of("stressLimit")), "typo search should find machines.stress.stressLimit only, found " + names);
		});
		context.takeScreenshot("config_search_deep");

		search(context, "speed");
		context.runOnClient(client -> {
			List<String> names = entryNames(current(client));
			check(names.contains("rotationSpeed"), "search should find machines.rotationSpeed, found " + names);
		});

		search(context, "qqqqzz");
		context.runOnClient(client -> {
			check(entryNames(current(client)).isEmpty(), "nonsense search should find nothing");
		});
		context.takeScreenshot("config_search_none");

		search(context, "");
		context.runOnClient(client -> {
			List<String> names = entryNames(current(client));
			check(names.size() == 2 && names.containsAll(List.of("topLevelToggle", "machines")), "empty search should list the top level, found " + names);
		});
	}

	/// The mod's config overview (buttons drawn as stencilled gradients).
	private static void checkRootConfigScreen(ClientGameTestContext context) {
		context.setScreen(() -> RootConfigScreen.forMod(GameTestConfig.ID.modId(), null).orElseThrow());
		context.waitTicks(10);
		context.takeScreenshot("config_mod_root");
	}

	private static void search(ClientGameTestContext context, String query) {
		context.runOnClient(client -> field(current(client), "search", EditBox.class).setValue(query));
		context.waitTicks(3);
	}

	private static List<String> entryNames(Screen screen) {
		ConfigEntryList list = field(screen, "list", ConfigEntryList.class);
		return list.children().stream().map(ConfigEntryList.Entry::name).toList();
	}

	/// 1.21.1 drew the screen that opened a confirmation dialog behind it; 26.1 dropped that.
	private static void checkConfirmationBackdrop(ClientGameTestContext context) {
		context.setScreen(PonderIndexScreen::new);
		context.waitTicks(10);
		context.runOnClient(client -> new ConfirmationScreen()
			.centered()
			.withText(Component.literal("Confirmation dialog over the Ponder index"))
			.withAction(_ -> {})
			.open(current(client)));
		context.waitTicks(15);
		context.takeScreenshot("confirmation_backdrop");
	}

	/// Screen transitions: a few ticks into a transition between two navigatable screens.
	private static void checkTransition(ClientGameTestContext context) {
		context.setScreen(DemoScreen::new);
		context.waitTicks(10);
		context.runOnClient(client -> ScreenOpener.transitionTo(new DemoScreen()));
		context.waitTicks(2);
		context.takeScreenshot("transition_mid");
		context.waitTicks(15);
		context.takeScreenshot("transition_end");
	}

	private static Screen current(Minecraft client) {
		Screen screen = client.gui.screen();
		check(screen != null, "expected a screen to be open");
		return screen;
	}

	private static <T> T field(Object owner, String name, Class<T> type) {
		try {
			Field field = owner.getClass().getDeclaredField(name);
			field.setAccessible(true);
			return type.cast(field.get(owner));
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
