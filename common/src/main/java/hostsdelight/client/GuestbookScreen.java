package hostsdelight.client;

import hostsdelight.guest.GuestType;
import hostsdelight.guest.Guestbook;
import hostsdelight.guest.KnownGuest;
import hostsdelight.network.OpenGuestbookPayload;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** The guestbook: first everyone who comes back, then a page for each kind of guest. */
public class GuestbookScreen extends Screen {
    private static final int BOOK_SIZE = 192;
    private static final int TOP = 2;
    private static final int TEXT_LEFT = 36;
    private static final int TEXT_TOP = 30;
    private static final int TEXT_WIDTH = 114;
    private static final int LINE = 9;
    private static final int SLOT = 19;
    private static final int SLOTS_PER_ROW = 6;
    private static final int GUESTS_PER_PAGE = 6;
    private static final int GUEST_HEIGHT = 19;

    private static final int INK = 0xFF000000;
    private static final int FADED_INK = 0xFF7A6A55;
    private static final int RED_INK = 0xFF9C2413;

    private final Guestbook book;
    private final int visitsNeeded;
    private final List<PageContent> pages = new ArrayList<>();
    private int page;
    private PageButton forward;
    private PageButton back;
    private ItemStack hovered = ItemStack.EMPTY;

    private interface PageContent {
        void draw(GuiGraphics graphics, int x, int y, int mouseX, int mouseY);
    }

    public static void open(OpenGuestbookPayload payload) {
        Minecraft.getInstance().setScreen(new GuestbookScreen(payload.book(), payload.visitsToBecomeRegular()));
    }

    public GuestbookScreen(Guestbook book, int visitsNeeded) {
        super(Component.translatable("item.hostsdelight.guestbook"));
        this.book = book;
        this.visitsNeeded = visitsNeeded;

        List<KnownGuest> guests = book.guests().stream()
                .sorted(Comparator.comparing(KnownGuest::isRegular).thenComparingInt(KnownGuest::visits).reversed()).toList();
        for (int from = 0; from == 0 || from < guests.size(); from += GUESTS_PER_PAGE) {
            List<KnownGuest> some = guests.subList(from, Math.min(from + GUESTS_PER_PAGE, guests.size()));
            pages.add((graphics, x, y, mouseX, mouseY) -> drawGuests(graphics, some, x, y, mouseX, mouseY));
        }
        List<String> kinds = new ArrayList<>(Arrays.stream(GuestType.values()).map(GuestType::id).toList());
        kinds.add(Guestbook.WARDEN);
        kinds.forEach(kind -> pages.add((graphics, x, y, mouseX, mouseY) -> drawKind(graphics, kind, x, y, mouseX, mouseY)));
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(width / 2 - 100, TOP + BOOK_SIZE + 2, 200, 20).build());
        int left = (width - BOOK_SIZE) / 2;
        forward = addRenderableWidget(new PageButton(left + 116, 159, true, button -> turnTo(page + 1), true));
        back = addRenderableWidget(new PageButton(left + 43, 159, false, button -> turnTo(page - 1), true));
        turnTo(page);
    }

    public void turnTo(int target) {
        page = Mth.clamp(target, 0, pages.size() - 1);
        forward.visible = page < pages.size() - 1;
        back.visible = page > 0;
    }

    public int pageCount() {
        return pages.size();
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN) {
            turnTo(key == GLFW.GLFW_KEY_PAGE_DOWN ? page + 1 : page - 1);
            return true;
        }
        if (minecraft.options.keyInventory.matches(key, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scroll) {
        turnTo(scroll < 0 ? page + 1 : page - 1);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        super.renderBackground(graphics);
        graphics.blit(BookViewScreen.BOOK_LOCATION, (width - BOOK_SIZE) / 2, TOP, 0, 0, BOOK_SIZE, BOOK_SIZE);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        int left = (width - BOOK_SIZE) / 2;
        Component number = Component.translatable("book.pageIndicator", page + 1, pages.size());
        graphics.drawString(font, number, left + BOOK_SIZE - 44 - font.width(number), TOP + 14, FADED_INK, false);

        hovered = ItemStack.EMPTY;
        pages.get(page).draw(graphics, left + TEXT_LEFT, TOP + TEXT_TOP - 4, mouseX, mouseY);
        if (!hovered.isEmpty()) {
            graphics.renderTooltip(font, hovered, mouseX, mouseY);
        }
    }

    // ---- Everyone who comes back ----

    private void drawGuests(GuiGraphics graphics, List<KnownGuest> guests, int x, int y, int mouseX, int mouseY) {
        y = drawTitle(graphics, Component.translatable("hostsdelight.guestbook.guests"), x, y);
        if (guests.isEmpty()) {
            drawText(graphics, Component.translatable("hostsdelight.guestbook.no_guests", visitsNeeded), x, y, FADED_INK, 12);
            return;
        }
        for (KnownGuest guest : guests) {
            int textLeft = x;
            if (guest.isRegular()) {
                drawNapkin(graphics, guest.regular().get().napkin(), x, y);
                textLeft += 13;
            }
            Component detail = guest.isRegular()
                    ? Component.translatable("hostsdelight.guestbook.regular", guest.type().getDescription(), guest.visits())
                    : Component.translatable("hostsdelight.guestbook.visits_so_far", guest.visits(), visitsNeeded);
            int room = x + TEXT_WIDTH - SLOT - textLeft;
            drawLine(graphics, guest.displayName(), textLeft, y, room, guest.isRegular() ? INK : FADED_INK);
            drawLine(graphics, detail, textLeft, y + LINE, room, FADED_INK);
            ItemStack favourite = guest.favouriteDish().map(GuestbookScreen::dish).orElse(ItemStack.EMPTY);
            drawDish(graphics, favourite, x + TEXT_WIDTH - SLOT + 2, y, mouseX, mouseY);
            y += GUEST_HEIGHT;
        }
    }

    private static void drawNapkin(GuiGraphics graphics, DyeColor napkin, int x, int y) {
        float[] rgb = napkin.getTextureDiffuseColors();
        int color = FastColor.ARGB32.color(255, Math.round(rgb[0] * 255), Math.round(rgb[1] * 255), Math.round(rgb[2] * 255));
        graphics.fill(x, y + 2, x + 10, y + 16, FastColor.ARGB32.multiply(color, 0xFF909090));
        graphics.fill(x + 1, y + 3, x + 9, y + 15, color);
        graphics.fill(x + 5, y + 3, x + 6, y + 15, FastColor.ARGB32.multiply(color, 0xFFC0C0C0));
    }

    // ---- One kind of guest ----

    private void drawKind(GuiGraphics graphics, String kind, int x, int y, int mouseX, int mouseY) {
        Guestbook.Page notes = book.page(kind);
        y = drawTitle(graphics, Component.translatable("hostsdelight.guestbook.kind." + kind), x, y);
        if (notes.visits() == 0 && notes.enjoyed().isEmpty() && notes.insults().isEmpty()) {
            y = drawText(graphics, Component.translatable("hostsdelight.guestbook.never_came"), x, y, INK, 3);
            drawText(graphics, Component.translatable("hostsdelight.guestbook.rumour." + kind), x, y + 4, FADED_INK, 9);
            return;
        }
        y = drawText(graphics, Component.translatable("hostsdelight.guestbook.visits", notes.visits()), x, y, FADED_INK, 1) + 3;
        if (!notes.enjoyed().isEmpty()) {
            y = drawDishes(graphics, "hostsdelight.guestbook.enjoyed", INK, notes.enjoyed(), notes.insults().isEmpty() ? 2 : 1, x, y, mouseX, mouseY);
        }
        if (!notes.insults().isEmpty()) {
            y = drawDishes(graphics, "hostsdelight.guestbook.insults", RED_INK, notes.insults(), 1, x, y, mouseX, mouseY);
        }
        if (notes.visits() > 0) {
            drawText(graphics, Component.translatable("hostsdelight.guestbook.gift." + kind), x, y, FADED_INK, (TOP + 156 - y) / LINE);
        }
    }

    private int drawDishes(GuiGraphics graphics, String heading, int color, List<ResourceLocation> ids, int rows, int x, int y, int mouseX, int mouseY) {
        graphics.drawString(font, Component.translatable(heading), x, y, color, false);
        y += LINE + 1;
        List<ItemStack> dishes = ids.stream().map(GuestbookScreen::dish).filter(stack -> !stack.isEmpty()).toList();
        int shown = Math.min(dishes.size(), rows * SLOTS_PER_ROW);
        for (int i = 0; i < shown; i++) {
            int slotX = x + i % SLOTS_PER_ROW * SLOT;
            int slotY = y + i / SLOTS_PER_ROW * SLOT;
            if (i == shown - 1 && dishes.size() > shown) {
                graphics.drawString(font, "+" + (dishes.size() - shown + 1), slotX + 2, slotY + 5, FADED_INK, false);
            } else {
                drawDish(graphics, dishes.get(i), slotX, slotY, mouseX, mouseY);
            }
        }
        return y + (shown + SLOTS_PER_ROW - 1) / SLOTS_PER_ROW * SLOT + 2;
    }

    // ---- Bits and pieces ----

    private static ItemStack dish(ResourceLocation id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(id));
    }

    private void drawDish(GuiGraphics graphics, ItemStack dish, int x, int y, int mouseX, int mouseY) {
        if (dish.isEmpty()) {
            return;
        }
        graphics.renderFakeItem(dish, x, y);
        if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
            hovered = dish;
        }
    }

    private int drawTitle(GuiGraphics graphics, Component title, int x, int y) {
        Component bold = title.copy().withStyle(ChatFormatting.BOLD);
        graphics.drawString(font, bold, x + (TEXT_WIDTH - font.width(bold)) / 2, y, INK, false);
        return y + LINE + 4;
    }

    private int drawText(GuiGraphics graphics, Component text, int x, int y, int color, int maxLines) {
        for (FormattedCharSequence line : font.split(text, TEXT_WIDTH).stream().limit(Math.max(0, maxLines)).toList()) {
            graphics.drawString(font, line, x, y, color, false);
            y += LINE;
        }
        return y;
    }

    private void drawLine(GuiGraphics graphics, Component text, int x, int y, int room, int color) {
        String all = text.getString();
        String shown = font.width(all) <= room ? all : font.plainSubstrByWidth(all, room - font.width("...")) + "...";
        graphics.drawString(font, shown, x, y, color, false);
    }
}
