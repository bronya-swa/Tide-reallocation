package com.bronya.tidereallocation.client;

import com.bronya.tidereallocation.config.WeatherConfig;
import com.bronya.tidereallocation.weather.ClientWeatherService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.math.BigDecimal;

/**
 * In-game settings screen for Tide-reallocation, opened from the Mods list config button.
 *
 * <p>The screen edits the same JSON file used by {@link WeatherConfig} and then calls
 * {@link ClientWeatherService#applyConfig(WeatherConfig)} so changes take effect without
 * restarting Minecraft. Saving auto-locate ON or manual coordinates can start third-party
 * requests; the note shown above the fields explains exactly which data leaves the client.</p>
 */
public final class TideReallocationConfigScreen extends Screen {
    private static final int CONTROL_HEIGHT = 20;
    private static final int LABEL_GAP = 11;
    private static final int TEXT_COLOR = 0xFFFFFF;
    private static final int LABEL_COLOR = 0xA0A0A0;
    private static final int ERROR_COLOR = 0xFF5555;

    private final Screen parent;
    private boolean autoLocate;
    private Component errorMessage = Component.empty();

    private Button autoLocateButton;
    private EditBox latitudeBox;
    private EditBox longitudeBox;
    private EditBox refreshBox;

    private int left;
    private int panelWidth;
    private int titleY;
    private int noteY;
    private int toggleY;
    private int latitudeY;
    private int longitudeY;
    private int refreshY;
    private int errorY;
    private int buttonY;

    /**
     * @param parent the Mods list screen to return to when this screen closes
     */
    public TideReallocationConfigScreen(Screen parent) {
        super(Component.translatable("screen.tide_reallocation.config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();

        // Keep the layout usable at the smallest normal Minecraft GUI size (about 320x240).
        this.panelWidth = Math.min(300, Math.max(180, this.width - 24));
        this.left = (this.width - this.panelWidth) / 2;
        int top = Math.max(12, (this.height - 226) / 2);
        this.titleY = top;
        this.noteY = top + 16;
        this.toggleY = top + 54;
        this.latitudeY = top + 90;
        this.longitudeY = top + 122;
        this.refreshY = top + 154;
        this.errorY = top + 181;
        this.buttonY = top + 195;
        this.errorMessage = Component.empty();

        WeatherConfig current = WeatherConfig.loadOrCreate();
        this.autoLocate = current.autoLocate;

        this.addRenderableWidget(new MultiLineTextWidget(
                this.left, this.noteY,
                Component.translatable("screen.tide_reallocation.config.note"), this.font
        ).setMaxWidth(this.panelWidth).setColor(LABEL_COLOR));

        this.autoLocateButton = this.addRenderableWidget(Button.builder(
                this.autoLocateLabel(),
                button -> {
                    this.autoLocate = !this.autoLocate;
                    button.setMessage(this.autoLocateLabel());
                    this.updateManualFieldsEnabled();
                    this.errorMessage = Component.empty();
                }
        ).bounds(this.left, this.toggleY, this.panelWidth, CONTROL_HEIGHT).build());

        this.latitudeBox = this.addTextFields("latitude", this.latitudeY,
                current.latitude == null ? "" : formatCoordinate(current.latitude));
        this.longitudeBox = this.addTextFields("longitude", this.longitudeY,
                current.longitude == null ? "" : formatCoordinate(current.longitude));
        this.refreshBox = this.addTextFields("refresh", this.refreshY,
                Integer.toString(current.refreshMinutes));
        this.refreshBox.setMaxLength(5);

        int buttonWidth = (this.panelWidth - 8) / 2;
        this.addRenderableWidget(Button.builder(
                Component.translatable("screen.tide_reallocation.config.save"),
                button -> this.saveAndApply()
        ).bounds(this.left, this.buttonY, buttonWidth, CONTROL_HEIGHT).build());
        this.addRenderableWidget(Button.builder(
                Component.translatable("screen.tide_reallocation.config.cancel"),
                button -> this.onClose()
        ).bounds(this.left + buttonWidth + 8, this.buttonY, buttonWidth, CONTROL_HEIGHT).build());

        this.updateManualFieldsEnabled();
    }

    private EditBox addTextFields(String field, int y, String value) {
        EditBox box = new EditBox(
                this.font, this.left, y, this.panelWidth, CONTROL_HEIGHT,
                Component.translatable("screen.tide_reallocation.config." + field)
        );
        box.setMaxLength(field.equals("refresh") ? 5 : 24);
        box.setValue(value);
        box.setHint(Component.translatable("screen.tide_reallocation.config." + field));
        return this.addRenderableWidget(box);
    }

    private Component autoLocateLabel() {
        return Component.translatable(this.autoLocate
                ? "screen.tide_reallocation.config.auto_locate_on"
                : "screen.tide_reallocation.config.auto_locate_off");
    }

    /** Manual coordinates are only read by the service while auto-locate is disabled. */
    private void updateManualFieldsEnabled() {
        boolean enabled = !this.autoLocate;
        this.latitudeBox.setEditable(enabled);
        this.longitudeBox.setEditable(enabled);
    }

    private static String formatCoordinate(double value) {
        // Defensive guard for callers that bypass WeatherConfig normalization: BigDecimal.valueOf
        // throws NumberFormatException for NaN/Infinity while this runs inside Screen.init().
        if (!Double.isFinite(value)) return "";
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private void saveAndApply() {
        int refreshMinutes;
        try {
            refreshMinutes = Integer.parseInt(this.refreshBox.getValue().trim());
        } catch (NumberFormatException exception) {
            this.showError("screen.tide_reallocation.config.error.refresh");
            return;
        }
        if (refreshMinutes < 1 || refreshMinutes > 1440) {
            this.showError("screen.tide_reallocation.config.error.refresh");
            return;
        }

        Double newLatitude = null;
        Double newLongitude = null;
        if (!this.autoLocate) {
            String latText = this.latitudeBox.getValue().trim();
            String lonText = this.longitudeBox.getValue().trim();
            if (latText.isEmpty() != lonText.isEmpty()) {
                this.showError("screen.tide_reallocation.config.error.coordinates_required");
                return;
            }
            if (!latText.isEmpty()) {
                try {
                    newLatitude = Double.valueOf(latText);
                    newLongitude = Double.valueOf(lonText);
                } catch (NumberFormatException exception) {
                    this.showError("screen.tide_reallocation.config.error.coordinates_number");
                    return;
                }
                if (!Double.isFinite(newLatitude) || !Double.isFinite(newLongitude)
                        || newLatitude < -90.0 || newLatitude > 90.0
                        || newLongitude < -180.0 || newLongitude > 180.0) {
                    this.showError("screen.tide_reallocation.config.error.coordinates_range");
                    return;
                }
            }
        }

        WeatherConfig next = new WeatherConfig();
        next.autoLocate = this.autoLocate;
        next.latitude = newLatitude;
        next.longitude = newLongitude;
        next.refreshMinutes = refreshMinutes;

        if (!WeatherConfig.save(next)) {
            this.showError("screen.tide_reallocation.config.error.save");
            return;
        }
        ClientWeatherService.applyConfig(next);
        this.minecraft.setScreen(this.parent);
    }

    private void showError(String translationKey) {
        this.errorMessage = Component.translatable(translationKey);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, this.titleY, TEXT_COLOR);
        guiGraphics.drawString(this.font, Component.translatable("screen.tide_reallocation.config.latitude"),
                this.left, this.latitudeY - LABEL_GAP, LABEL_COLOR);
        guiGraphics.drawString(this.font, Component.translatable("screen.tide_reallocation.config.longitude"),
                this.left, this.longitudeY - LABEL_GAP, LABEL_COLOR);
        guiGraphics.drawString(this.font, Component.translatable("screen.tide_reallocation.config.refresh"),
                this.left, this.refreshY - LABEL_GAP, LABEL_COLOR);
        if (!this.errorMessage.getString().isEmpty()) {
            guiGraphics.drawCenteredString(this.font, this.errorMessage, this.width / 2, this.errorY, ERROR_COLOR);
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }
}