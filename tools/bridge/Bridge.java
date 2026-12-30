package hostsdelight.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Lets tools/client_test.py play the game. It is only ever part of the copy of the project that the script makes.
 * Takes one JSON object per line from a socket, and answers each with one.
 * Where Minecraft versions differ, the script picks one of the lines between the marks.
 */
public final class Bridge {
    public static void start() {
        String port = System.getenv("HOSTSDELIGHT_BRIDGE");
        if (port != null) {
            Thread thread = new Thread(() -> listen(Integer.parseInt(port)), "test bridge");
            thread.setDaemon(true);
            thread.start();
        }
    }

    private static void listen(int port) {
        try (ServerSocket server = new ServerSocket(port, 1, InetAddress.getLoopbackAddress())) {
            while (true) {
                try (Socket socket = server.accept();
                     BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                     PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {
                    for (String line; (line = in.readLine()) != null; ) {
                        JsonObject answer = new JsonObject();
                        try {
                            answer(JsonParser.parseString(line).getAsJsonObject(), answer);
                        } catch (Throwable problem) {
                            answer.addProperty("error", String.valueOf(problem.getCause() == null ? problem : problem.getCause()));
                        }
                        out.println(answer);
                    }
                }
            }
        } catch (Exception problem) {
            throw new RuntimeException(problem);
        }
    }

    private static void answer(JsonObject request, JsonObject answer) throws Exception {
        Minecraft game = Minecraft.getInstance();
        if (game == null) {
            answer.addProperty("error", "starting");
            return;
        }
        String what = request.get("do").getAsString();
        if (what.equals("command")) {
            IntegratedServer server = game.getSingleplayerServer();
            server.submit(() -> command(server, request.get("command").getAsString(), answer)).get(60, TimeUnit.SECONDS);
            return;
        }
        CompletableFuture<Void> done = new CompletableFuture<>();
        game.execute(() -> {
            try {
                onClient(game, what, request, answer);
                done.complete(null);
            } catch (Throwable problem) {
                done.completeExceptionally(problem);
            }
        });
        // Opening a world keeps the game busy, and the script waits for the result in its own way.
        done.get(what.equals("open") || what.equals("leave") || what.equals("press") ? 180 : 60, TimeUnit.SECONDS);
    }

    private static void command(IntegratedServer server, String command, JsonObject answer) {
        JsonArray said = new JsonArray();
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        CommandSource listener = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                said.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSource(listener).withEntity(player).withPosition(player.position()), command);
        answer.add("said", said);
    }

    private static void onClient(Minecraft game, String what, JsonObject request, JsonObject answer) {
        Screen screen = screen(game);
        switch (what) {
            case "state" -> {
                answer.addProperty("screen", screen == null ? "" : screen.getClass().getName());
                answer.addProperty("title", screen == null ? "" : screen.getTitle().getString());
                answer.addProperty("playing", game.player != null && game.level != null && game.getSingleplayerServer() != null);
                answer.addProperty("connected", game.player != null && game.level != null);
                answer.addProperty("fps", game.getFps());
                if (screen != null) {
                    answer.addProperty("width", screen.width);
                    answer.addProperty("height", screen.height);
                    answer.addProperty("scale", game.getWindow().getGuiScale());
                    JsonArray widgets = new JsonArray();
                    for (AbstractWidget widget : widgets(screen)) {
                        JsonObject seen = new JsonObject();
                        seen.addProperty("text", widget.getMessage().getString());
                        seen.addProperty("x", widget.getX() + widget.getWidth() / 2);
                        seen.addProperty("y", widget.getY() + widget.getHeight() / 2);
                        seen.addProperty("active", widget.isActive());
                        widgets.add(seen);
                    }
                    answer.add("widgets", widgets);
                }
            }
            case "look" -> game.player.lookAt(EntityAnchorArgument.Anchor.EYES,
                    new Vec3(request.get("x").getAsDouble(), request.get("y").getAsDouble(), request.get("z").getAsDouble()));
            case "key" -> {
                InputConstants.Key key = InputConstants.getKey(request.get("key").getAsString());
                boolean down = request.get("down").getAsBoolean();
                KeyMapping.set(key, down);
                if (down) {
                    KeyMapping.click(key);
                }
            }
            case "press" -> {
                AbstractWidget found = widgets(screen).stream().filter(widget -> widget.isActive()
                        && widget.getMessage().getString().matches(request.get("text").getAsString())).findFirst().orElseThrow();
                press((AbstractButton) found);
            }
            case "close" -> game.player.closeContainer();
            case "create" -> {
                //[before 26.1] CreateWorldScreen.openFresh(game, new TitleScreen());
                //[from 26.1] CreateWorldScreen.openFresh(game, () -> setScreen(game, new TitleScreen()));
            }
            case "settings" -> {
                WorldCreationUiState settings = ((CreateWorldScreen) screen).getUiState();
                settings.setName(request.get("name").getAsString());
                settings.setSeed("1");
                settings.setGenerateStructures(false);
                //[before 1.21.1] settings.setAllowCheats(true);
                //[from 1.21.1] settings.setAllowCommands(true);
                settings.setWorldType(settings.getNormalPresetList().stream().filter(type -> type.describePreset().getString().equals("Superflat")).findFirst().orElseThrow());
            }
            case "open" -> {
                //[before 1.21.1] game.createWorldOpenFlows().loadLevel(new TitleScreen(), request.get("name").getAsString());
                //[from 1.21.1] game.createWorldOpenFlows().openWorld(request.get("name").getAsString(), () -> setScreen(game, new TitleScreen()));
            }
            case "leave" -> {
                //[before 26.1] game.level.disconnect();
                //[before 1.21.1] game.clearLevel();
                //[from 1.21.1 before 26.1] game.disconnect();
                //[from 26.1] game.disconnectFromWorld(Component.literal("Leaving"));
                setScreen(game, new TitleScreen());
            }
            case "stop" -> game.stop();
            default -> throw new IllegalArgumentException(what);
        }
    }

    private static Screen screen(Minecraft game) {
        //[before 26.2] return game.screen;
        //[from 26.2] return game.gui.screen();
    }

    private static void setScreen(Minecraft game, Screen screen) {
        //[before 26.2] game.setScreen(screen);
        //[from 26.2] game.gui.setScreen(screen);
    }

    private static void press(AbstractButton button) {
        //[before 26.1] button.onPress();
        //[from 26.1] button.onPress(null);
    }

    private static List<AbstractWidget> widgets(ContainerEventHandler parent) {
        List<AbstractWidget> found = new ArrayList<>();
        for (GuiEventListener child : parent.children()) {
            if (child instanceof AbstractWidget widget) {
                found.add(widget);
            }
            if (child instanceof ContainerEventHandler container) {
                found.addAll(widgets(container));
            }
        }
        return found;
    }

    private Bridge() {
    }
}
