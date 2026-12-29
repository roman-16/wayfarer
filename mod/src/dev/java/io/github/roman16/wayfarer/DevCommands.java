package io.github.roman16.wayfarer;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.github.roman16.wayfarer.trip.Jump;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class DevCommands {
    public static final String MARK = "driver mark ";
    private static final int OWNER = 2;

    private DevCommands() {}

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(Wayfarer.MODID)
                .then(Commands.literal("mark").then(Commands.argument("number", IntegerArgumentType.integer()).executes(context -> {
                    context.getSource().sendSystemMessage(Component.literal(MARK + IntegerArgumentType.getInteger(context, "number")));
                    return 1;
                })))
                .then(Commands.literal("pretend").requires(source -> source.hasPermission(OWNER))
                        .then(Commands.literal("join").then(Commands.argument("name", StringArgumentType.word())
                                .executes(context -> Pretend.join(context.getSource(), StringArgumentType.getString(context, "name")))))
                        .then(Commands.literal("leave").then(Commands.argument("name", StringArgumentType.word())
                                .executes(context -> Pretend.leave(context.getSource(), StringArgumentType.getString(context, "name"))))))
                .then(Commands.literal("registries").requires(source -> source.hasPermission(OWNER))
                        .then(Commands.argument("folder", StringArgumentType.greedyString())
                                .executes(context -> Reports.write(context.getSource(), StringArgumentType.getString(context, "folder")))))
                .then(Jump.command())
                .then(Commands.literal("worldgen").requires(source -> source.hasPermission(OWNER)).executes(WorldgenCheck::run)));
    }
}
