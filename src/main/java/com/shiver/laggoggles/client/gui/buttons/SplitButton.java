package com.shiver.laggoggles.client.gui.buttons;

import com.shiver.laggoggles.client.gui.GuiProfile;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.resources.I18n;

import java.util.List;

public abstract class SplitButton extends GuiButton {
    private boolean split;

    protected final GuiButton clientButton;
    protected final GuiButton serverButton;

    protected SplitButton(int id, int x, int y, int width, int height, String text) {
        super(id, x, y, width, height, text);
        clientButton = new GuiButton(
                id + 2,
                x + width / 2 + 5,
                y,
                width / 2 - 5,
                height,
                I18n.format("laggoggles.profile.fps"));
        serverButton = new GuiButton(
                id + 1,
                x,
                y,
                width / 2 - 5,
                height,
                I18n.format("laggoggles.profile.world"));
    }

    public boolean handles(GuiButton button) {
        return button == this || button == clientButton || button == serverButton;
    }

    public boolean covers(int mouseX, int mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public void expand(List<GuiButton> buttons) {
        if (split) {
            return;
        }
        split = true;
        buttons.remove(this);
        buttons.add(clientButton);
        buttons.add(serverButton);
    }

    public void click(GuiButton button, GuiProfile parent, List<GuiButton> buttons) {
        collapse(buttons);
        if (button == serverButton) {
            onWorldClick(parent);
        } else {
            onFPSClick(parent);
        }
    }

    public void collapse(List<GuiButton> buttons) {
        if (!split) {
            return;
        }
        split = false;
        buttons.remove(clientButton);
        buttons.remove(serverButton);
        buttons.add(this);
    }

    public abstract void updateButtons(int seconds);

    public abstract void onWorldClick(GuiProfile parent);

    public abstract void onFPSClick(GuiProfile parent);
}
