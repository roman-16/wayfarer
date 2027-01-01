package io.github.roman16.wayfarer.mixin.dev;

import java.util.Collection;
import java.util.regex.Pattern;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.TestFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GameTestServer.class)
abstract class GameTestServerMixin {
    @ModifyVariable(method = "create", at = @At("HEAD"), argsOnly = true)
    private static Collection<TestFunction> wayfarer$only(Collection<TestFunction> tests) {
        Pattern wanted = Pattern.compile(System.getenv().getOrDefault("WAYFARER_TESTS", ""), Pattern.CASE_INSENSITIVE);
        return tests.stream().filter(test -> wanted.matcher(test.batchName() + " " + test.testName()).find()).toList();
    }
}
