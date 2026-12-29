package hostsdelight.compat.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/** An open book in the middle of the screen. Since Minecraft 26.4, screens have to ask where the mouse is. */
public abstract class BookScreen extends Screen {
    protected static final int BOOK_SIZE = 192;
    protected static final int TOP = 2;

    protected BookScreen(Component title) {
        super(title);
    }

    protected static void show(AbstractWidget widget, boolean visible) {
        widget.visible = visible;
    }

    protected abstract void drawPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY);

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        extractTransparentBackground(graphics);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BookViewScreen.BOOK_LOCATION, (width - BOOK_SIZE) / 2, TOP, 0.0F, 0.0F, BOOK_SIZE, BOOK_SIZE, 256, 256);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        drawPage(graphics, mouseX, mouseY);
    }
}
