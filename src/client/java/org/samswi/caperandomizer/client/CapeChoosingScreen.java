package org.samswi.caperandomizer.client;

import com.google.gson.JsonElement;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CapeChoosingScreen extends Screen {

    private ScrollableLayout scrollableLayoutWidget;
    GridLayout grid;
    GridLayout.RowHelper gridAdder;
    Screen lastScreen;
    boolean noCapes;
    public final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);

    public CapeChoosingScreen(Screen lastScreen) {
        super(Component.nullToEmpty(null));
        this.lastScreen = lastScreen;

        layout.addTitleHeader(Component.nullToEmpty("Select favorite capes"), minecraft.font);
        this.layout.addToFooter(Button.builder(CommonComponents.GUI_DONE, (button) -> {
            this.onClose();
        }).width(200).build());
        grid = new GridLayout();
        grid.defaultCellSetting()
                        .padding(4);
        gridAdder = grid.createRowHelper(3);
        if (CapeRandomizerClient.favoriteCapes != null) {
            for (Map.Entry<String, JsonElement> entry : CapeRandomizerClient.favoriteCapes.getAsJsonObject("capes").entrySet()) {
                Cape cape = null;
                CapeWidget capeWidget;
                for (Cape i : CapeRandomizerClient.ownedCapesList) {
                    if (i.id.matches(entry.getKey())) cape = i;
                }
                if (cape != null) {
                    capeWidget = new CapeWidget(0, 0, 80, 136, CapeRandomizerClient.favoriteCapes.getAsJsonObject("capes").get(cape.id).getAsBoolean(), cape);
                    if (cape.id.equals(CapeRandomizerClient.defaultCape.id)) {
                        capeWidget.defaultButton.active = false;
                        capeWidget.defaultButton.setMessage(Component.nullToEmpty("Default"));
                        capeWidget.isDefault = true;
                    }
                    gridAdder.addChild(capeWidget);
                }
            }

            scrollableLayoutWidget = new ScrollableLayout(minecraft, grid, layout.getContentHeight());

            layout.addToContents(scrollableLayoutWidget);
        }
        else {
            noCapes = true;
            if (CapeRandomizerClient.errorMessage == null){
                layout.addToContents(new StringWidget(Component.nullToEmpty("No capes found"), minecraft.font));
            } else {
                layout.addToContents(new FittingMultiLineTextWidget(0, 0, 300, 100, Component.literal(CapeRandomizerClient.errorMessage), minecraft.font));
            }
        }
    }

    public void undefaultEverything(){
        grid.visitWidgets((element) -> {
            if (element instanceof CapeWidget) {
                ((CapeWidget) element).defaultButton.active = true;
                ((CapeWidget) element).isDefault = false;
                ((CapeWidget) element).defaultButton.setMessage(Component.nullToEmpty("Set default"));
            }
        });
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.lastScreen);
        try {
            CapeRandomizerClient.saveJsonToFile(CapeRandomizerClient.favoriteCapes, CapeRandomizerClient.favoriteCapesFile);
        } catch (Exception ignore) {}
        CapeRandomizerClient.refreshFavoriteCapes();
        new Thread(CapeRandomizerClient::equipRandomCape).start();
    }

    @Override
    protected void init() {
        super.init();

        layout.setPosition(0, 0);

        // questionable fix because minecraft calculates maxHeight to -66 for some reason (26.1-pre-2)
        if (scrollableLayoutWidget != null) scrollableLayoutWidget.setMaxHeight(9999);

        layout.arrangeElements();
        if (!noCapes) {
            scrollableLayoutWidget.setMaxHeight(layout.getContentHeight());
            scrollableLayoutWidget.arrangeElements();
            scrollableLayoutWidget.setPosition(scrollableLayoutWidget.getX(), layout.getHeaderHeight());
            grid.arrangeElements();
        }
        layout.visitWidgets(this::addRenderableWidget);

    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        graphics.blit(GuiPipeline.TEXTURED, Screen.FOOTER_SEPARATOR, 0, this.height - this.layout.getFooterHeight(), 0.0F, 0.0F, this.width, 2, 32, 2);
        graphics.blit(GuiPipeline.TEXTURED, Screen.HEADER_SEPARATOR, 0, this.layout.getHeaderHeight() - 2, 0.0F, 0.0F, this.width, 2, 32, 2);
        this.extractMenuBackground(graphics, 0, this.layout.getHeaderHeight(), this.width, layout.getContentHeight());
        super.extractRenderState(graphics);
    }

    public class CapeWidget extends AbstractButton implements ContainerEventHandler {

        boolean toggled;
        boolean isDefault;
        public Button defaultButton;
        public Cape associatedCape;
        List<GuiEventListener> children = new ArrayList<GuiEventListener>(1);

        public CapeWidget(int i, int j, int k, int l, boolean toggled, Cape cape) {
            super(i, j, k, l, Component.empty());
            this.toggled = toggled;
            this.associatedCape = cape;

            Minecraft.getInstance().getTextureManager().registerProvider(
                    Identifier.parse("capes:" + associatedCape.id),
                    new CapeTextureProvider(Path.of(CapeRandomizerClient.capeTexturesFolder + "/" + associatedCape.id + ".png")));
            defaultButton = Button.builder(Component.nullToEmpty("Set default"), (button) -> {
                 undefaultEverything();
                CapeRandomizerClient.favoriteCapes.addProperty("default", associatedCape.id);
                this.isDefault = true;
                button.active = false;
                CapeRandomizerClient.defaultCape = associatedCape;
                button.setMessage(Component.nullToEmpty("Default"));
            }).size(70, 20).build();
             children.add(defaultButton);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            graphics.fill(getX() + 1, getY() + 1, getX() + getWidth() - 1, getY() + getHeight() - 1, toggled ? 0x4400FF00 : 0x44FF0000);
            if (defaultButton.isHovered()) isHovered = false;
            graphics.outline(getX() , getY(), getWidth(), getHeight(), isHighlighted() ? 0xFFFFFFFF : 0xFF000000);
            defaultButton.setPosition(getX() + 5, getY() + 111);
            defaultButton.extractRenderState(graphics);
            graphics.blit(GuiPipeline.TEXTURED, Identifier.parse("capes:" + associatedCape.id), getX() + 10, getY() + 10, (float)1, (float)1, 60, 96, 10, 16, 64, 32, toggled ? 0xFFFFFFFF : 0x44FFFFFF);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            toggled = !toggled;
            CapeRandomizerClient.favoriteCapes.getAsJsonObject("capes").addProperty(associatedCape.id, toggled);
        }

        @Override
        public void onClick(MouseButtonEvent click, boolean doubled) {
            if (click.x() >= (double)defaultButton.getX()
                    && click.y() >= (double)defaultButton.getY()
                    && click.x() < (double)defaultButton.getRight()
                    && click.y() < (double)defaultButton.getBottom()
            ){
                defaultButton.mouseClicked(click, false);
                return;
            }
            onPress(click);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput builder) {

        }

        @Override
        public List<? extends GuiEventListener> children() {
            return children;
        }

        @Override
        public boolean isDragging() {
            return false;
        }

        @Override
        public void setDragging(boolean dragging) {

        }

        @Override
        public @Nullable GuiEventListener getFocused() {
            return null;
        }

        @Override
        public void setFocused(@Nullable GuiEventListener focused) {

        }
    }

    static class CapeTextureProvider implements TextureProvider<TextureContents, TextureResources> {
        private final Path path;

        CapeTextureProvider(Path path) {
            this.path = path;
        }

        @Override
        public TextureContents prepareState(ResourceManager resourceManager, Identifier id) throws IOException {
            try (var in = Files.newInputStream(path)) {
                return new TextureContents(NativeImage.read(in), null);
            }
        }

        @Override
        public TextureContents missingState() {
            return TextureContents.createMissing();
        }

        @Override
        public net.minecraft.client.renderer.texture.TextureResources createTexture(TextureContents contents, Identifier id) {
            return net.minecraft.client.renderer.texture.TextureResources.from2dImage(id::toString, contents.image());
        }

        @Override
        public void dumpContents(Identifier id, Path outPath, net.minecraft.client.renderer.texture.TextureResources handle) {
            handle.dumpContents(id, outPath);
        }

        @Override
        public void releaseTexture(net.minecraft.client.renderer.texture.TextureResources handle) {
            handle.close();
        }
    }

}
