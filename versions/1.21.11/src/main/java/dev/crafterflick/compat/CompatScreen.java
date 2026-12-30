package dev.crafterflick.compat;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public abstract class CompatScreen extends Screen {
    protected CompatScreen(Text title) {
        super(title);
    }

    protected abstract boolean clicked(double x, double y, int button);

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        return clicked(click.x(), click.y(), click.button()) || super.mouseClicked(click, doubled);
    }
}
