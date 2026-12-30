package dev.crafterflick.compat;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public abstract class CompatScreen extends Screen {
    protected CompatScreen(Text title) {
        super(title);
    }

    protected abstract boolean clicked(double x, double y, int button);

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return clicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }
}
