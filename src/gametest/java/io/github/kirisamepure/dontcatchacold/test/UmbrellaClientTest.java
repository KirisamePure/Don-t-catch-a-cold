package io.github.kirisamepure.dontcatchacold.test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.stream.Collectors;

import io.github.kirisamepure.dontcatchacold.client.config.ClientConfig;
import io.github.kirisamepure.dontcatchacold.client.config.ConfigScreen;
import io.github.kirisamepure.dontcatchacold.client.rain.EyeWater;
import io.github.kirisamepure.dontcatchacold.client.rain.LensRain;
import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaAnimations;
import io.github.kirisamepure.dontcatchacold.item.UmbrellaItem;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.lwjgl.glfw.GLFW;
import ru.fewizz.crawl.client.CrawlClient;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec2;

/** Runs in a real client: ./gradlew runClientGameTest. The screenshots end up in build/run/clientGameTest/screenshots. */
@SuppressWarnings("UnstableApiUsage")
public class UmbrellaClientTest implements FabricClientGameTest {
	private static final String CRAWLING = "CRAWLING";

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getClientWorld().waitForChunksRender();
			server.runCommand("gamemode survival @a");
			server.runCommand("time set noon");
			server.runCommand("item replace entity @a hotbar.1 with dontcatchacold:red_umbrella");
			server.runCommand("item replace entity @a hotbar.2 with dontcatchacold:light_blue_umbrella");
			context.waitTicks(5);

			testCreativeTab(context, world);
			testRain(context, server);
			testEyeWater(context, server);
			testCreativeOption(context, server);
			takeColorScreenshot(context, server);
			testCrawling(context, server);
			testSpecialUmbrellas(context, server);
		}
	}

	private static void testCreativeTab(ClientGameTestContext context, TestSingleplayerContext world) {
		context.runOnClient(client -> {
			CreativeModeTabs.tryRebuildTabContents(client.level.enabledFeatures(), true, client.level.registryAccess());
			CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.TOOLS_AND_UTILITIES);
			long umbrellas = tab.getDisplayItems().stream().filter(stack -> stack.getItem() instanceof UmbrellaItem).count();
			check(umbrellas == DyeColor.values().length + 2, "Expected all umbrellas in the tools tab, found " + umbrellas);
		});
		int recipes = world.getServer().computeOnServer(server -> (int) server.getRecipeManager().getRecipes().stream()
			.filter(recipe -> recipe.id().location().getNamespace().equals("dontcatchacold")).count());
		check(recipes == DyeColor.values().length * 2 + 3, "Unexpected number of recipes, found " + recipes);
	}

	private static void testRain(ClientGameTestContext context, TestServerContext server) {
		context.takeScreenshot("01_clear");
		check(intensity(context) == 0.0F, "No rain, but drops on the lens");

		server.runCommand("weather rain");
		context.waitTicks(150);
		float rain = intensity(context);
		check(rain > 0.5F, "Too few drops in the rain: " + rain);
		context.takeScreenshot("02_rain");

		select(context, 1);

		for (int i = 0; i < 7; i++) {
			context.waitTicks(2);
			context.takeScreenshot("03_opening_" + i);
		}

		context.waitTicks(80);
		float umbrella = intensity(context);
		check(umbrella > 0.0F && umbrella < rain * 0.25F, "Wrong amount of drops below the umbrella: " + umbrella);
		context.takeScreenshot("04_umbrella");
		context.runOnClient(client -> {
			for (float partialTick = 0.0F; partialTick <= 1.0F; partialTick += 0.1F) {
				float openness = UmbrellaAnimations.getOpenness(client.player, InteractionHand.MAIN_HAND, partialTick);
				check(openness == 1.0F, "The open umbrella moves between ticks: " + openness);
			}
		});

		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(5);
		context.takeScreenshot("05_third_person_back");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(5);
		context.takeScreenshot("06_third_person_front");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));

		server.runCommand("weather thunder");
		select(context, 0);
		context.waitTicks(150);
		check(intensity(context) > rain, "A thunderstorm should have more drops than rain");
		context.takeScreenshot("07_thunder");

		server.runCommand("execute at @p run fill ~-2 ~3 ~-2 ~2 ~3 ~2 glass");
		context.waitTicks(60);
		check(intensity(context) == 0.0F, "Drops on the lens below a roof");
		server.runCommand("execute at @p run fill ~-2 ~3 ~-2 ~2 ~3 ~2 air");
	}

	private static void testEyeWater(ClientGameTestContext context, TestServerContext server) {
		// Shortens the time between the blinks to at most 267 ticks
		server.runCommand("weather thunder");
		select(context, 0);
		Vec2 before = context.computeOnClient(client -> client.player.getRotationVector());
		context.waitFor(client -> EyeWater.getBlur() > 0.0F, 600);
		check(context.computeOnClient(client -> EyeWater.getBlur()) == 1.0F, "The view should be blurry at once");
		float first = turned(context, before);
		context.waitTicks(2);
		float second = turned(context, before);
		context.waitTicks(3);
		float last = turned(context, before);
		check(first < second && second <= last && last > 4.0F && last < 10.5F, "Wrong flinch: " + first + ", " + second + ", " + last);
		context.waitTick();
		check(turned(context, before) == last, "The view still turns after the flinch");
		context.takeScreenshot("14_eye_water");
		context.waitFor(client -> EyeWater.getLids() > 0.5F, 100);
		context.takeScreenshot("14_eyes_closing");
		context.waitFor(client -> EyeWater.getLids() == 1.0F, 10);
		context.waitTick();
		context.takeScreenshot("14_eyes_closed");
		context.waitFor(client -> EyeWater.getLids() < 0.5F, 10);
		context.takeScreenshot("14_eyes_opening");
		context.waitFor(client -> EyeWater.getLids() == 0.0F && EyeWater.getBlur() == 0.0F, 10);

		// Opening the umbrella ends the blur, and it does not come back
		context.waitFor(client -> EyeWater.getBlur() > 0.5F, 600);
		select(context, 1);
		context.waitTicks(15);

		for (int i = 0; i < 300; i++) {
			context.waitTick();
			check(context.computeOnClient(client -> EyeWater.getBlur() + EyeWater.getLids()) == 0.0F, "Water in the eyes below an umbrella");
		}

		select(context, 0);
	}

	private static float turned(ClientGameTestContext context, Vec2 before) {
		return context.computeOnClient(client -> Mth.sqrt(client.player.getRotationVector().distanceToSqr(before)));
	}

	private static void testCreativeOption(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode creative @a");
		context.waitTicks(60);
		check(intensity(context) == 0.0F, "Drops on the lens in creative mode");

		context.runOnClient(client -> client.getConnection().sendCommand("dontcatchacold"));
		context.waitForScreen(ConfigScreen.class);
		context.takeScreenshot("13_config");
		// The only option, below the title in the center
		int[] window = context.computeOnClient(client -> new int[] {client.getWindow().getScreenWidth() / 2, client.getWindow().getGuiScale() * 46});
		context.getInput().setCursorPos(window[0], window[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTick();
		check(!ClientConfig.get().disableLensRainInCreative, "The option did not change");
		context.setScreen(() -> null);
		context.waitTicks(60);
		check(intensity(context) > 0.5F, "No drops in creative mode although they are enabled");

		context.runOnClient(client -> ClientConfig.get().disableLensRainInCreative = true);
		server.runCommand("gamemode survival @a");
		context.waitTicks(10);
	}

	private static void takeColorScreenshot(ClientGameTestContext context, TestServerContext server) {
		for (DyeColor color : DyeColor.values()) {
			server.runCommand("item replace entity @a container." + (9 + color.getId()) + " with dontcatchacold:" + color.getName() + "_umbrella");
		}

		server.runCommand("item replace entity @a hotbar.3 with dontcatchacold:transparent_umbrella");
		server.runCommand("item replace entity @a hotbar.4 with dontcatchacold:rainbow_umbrella");
		context.waitTicks(5);
		context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		context.waitTicks(2);
		context.takeScreenshot("10_colors");
		context.setScreen(() -> null);
	}

	private static void testCrawling(ClientGameTestContext context, TestServerContext server) {
		context.runOnClient(client -> {
			CrawlClient.key.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_Z));
			KeyMapping.resetMapping();
		});

		// Without an umbrella Crawl works as usual
		context.getInput().holdKey(GLFW.GLFW_KEY_Z);
		context.waitTicks(10);
		checkPoses(context, server, true, "Crawl should work without an umbrella");

		// Stands up when switching to the umbrella
		select(context, 1);
		context.waitTicks(10);
		checkPoses(context, server, false, "Should stand up with an umbrella");
		String message = context.computeOnClient(client -> getOverlayMessage(client.gui));
		check(!message.isEmpty() && !message.startsWith("message."), "Missing message: " + message);
		context.takeScreenshot("08_no_crawling");

		// The key is still held
		select(context, 0);
		context.waitTicks(10);
		checkPoses(context, server, true, "Should crawl again without the umbrella");
		context.getInput().releaseKey(GLFW.GLFW_KEY_Z);
		context.waitTicks(10);

		// Umbrella in the other hand
		server.runCommand("item replace entity @a weapon.offhand with dontcatchacold:yellow_umbrella");
		context.waitTicks(20);
		context.takeScreenshot("09_off_hand");
		context.getInput().holdKey(GLFW.GLFW_KEY_Z);
		context.waitTicks(10);
		checkPoses(context, server, false, "Should not crawl with an umbrella in the off hand");
		context.getInput().releaseKey(GLFW.GLFW_KEY_Z);
		server.runCommand("item replace entity @a weapon.offhand with air");
		context.waitTicks(5);

		// A refused press of the toggled key is not remembered
		context.runOnClient(client -> CrawlClient.crawlToggled.set(true));
		select(context, 1);
		context.waitTicks(5);
		context.getInput().pressKey(GLFW.GLFW_KEY_Z);
		context.waitTicks(5);
		checkPoses(context, server, false, "Should not crawl with an umbrella when toggling");
		select(context, 0);
		context.waitTicks(10);
		checkPoses(context, server, false, "Should not lie down after putting the umbrella away");
	}

	private static void testSpecialUmbrellas(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("weather rain");
		server.runCommand("recipe take @a *");

		for (int slot = 1; slot <= 4; slot++) {
			String name = List.of("red", "light_blue", "transparent", "rainbow").get(slot - 1);
			select(context, slot);
			context.waitTicks(slot == 4 ? 20 : 60);
			context.takeScreenshot("11_first_person_" + name);

			if (slot == 4) {
				Component name1 = getSelectedName(context);
				context.waitTicks(10);
				Component name2 = getSelectedName(context);
				check(name1.getString().equals(name2.getString()) && !name1.equals(name2), "The rainbow does not move");
				context.takeScreenshot("11_first_person_rainbow_later");
				// The changing colors must not restart the timer of the name above the hotbar
				context.waitTicks(40);
				context.takeScreenshot("11_first_person_rainbow_faded");
			}

			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			context.waitTicks(3);
			context.takeScreenshot("12_third_person_" + name);
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		}
	}

	private static Component getSelectedName(ClientGameTestContext context) {
		return context.computeOnClient(client -> client.player.getMainHandItem().getHoverName());
	}

	private static void select(ClientGameTestContext context, int slot) {
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(slot));
	}

	private static String getOverlayMessage(Gui gui) {
		try {
			Field field = Gui.class.getDeclaredField("overlayMessageString");
			field.setAccessible(true);
			return field.get(gui) instanceof Component message ? message.getString() : "";
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static float intensity(ClientGameTestContext context) {
		return context.computeOnClient(client -> LensRain.getIntensity());
	}

	private static void checkPoses(ClientGameTestContext context, TestServerContext server, boolean crawling, String message) {
		Pose clientPose = context.computeOnClient(client -> client.player.getPose());
		String serverPoses = server.computeOnServer(s -> s.getPlayerList().getPlayers().stream()
			.map(player -> player.getPose().name()).collect(Collectors.joining()));
		check(clientPose.name().equals(CRAWLING) == crawling && serverPoses.equals(CRAWLING) == crawling,
			message + " (client: " + clientPose + ", server: " + serverPoses + ")");
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
