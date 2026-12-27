package io.github.roman16.wayfarer.mixin.dev;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
    @Accessor("xpos")
    void wayfarer$setX(double x);

    @Accessor("ypos")
    void wayfarer$setY(double y);
}
