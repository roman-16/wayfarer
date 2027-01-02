package io.github.roman16.wayfarer.end;

import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Pretend;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.dragon.FlownDragon;
import io.github.roman16.wayfarer.dragon.NearDragon;
import io.github.roman16.wayfarer.dragon.Scorch;
import io.github.roman16.wayfarer.end.LastDragon.Stance;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Beams;
import io.github.roman16.wayfarer.trip.Stage;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class EndTests {
    private static final String ASK = "end.wayfarer.ask.";
    private static final String RECAP = "recap.wayfarer.";
    private static final String STRIKES = "fight.wayfarer.ask.";
    private static final int EVENING = 14000;
    private static final int LONG = 9000;
    private static final int SHORT = 2400;
    private static final int UNDER = 30;

    private EndTests() {}

    private static final class Night {
        private final BlockPos fire;
        private final GameTestHelper helper;
        private final Stage stage;

        Night(GameTestHelper helper, int left) {
            this.helper = helper;
            this.stage = new Stage(helper, EVENING);
            Curtains.finishes(stage.level.getServer(), left);
            fire = stage.middle.above();
            stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
            stage.each(() -> stage.players.forEach(player -> player.setHealth(player.getMaxHealth())));
        }

        ServerPlayer player(String name, double x, double z) {
            ServerPlayer player = stage.player(name, stage.at(x, z), 0);
            player.setOnGround(true);
            return player;
        }

        void says(ServerPlayer player, String... keys) {
            says(player, List.of(keys));
        }

        private void says(ServerPlayer player, List<String> keys) {
            if (!keys.isEmpty()) {
                stage.when(() -> offered(player).contains(keys.getFirst()), () -> stage.after(2, () -> {
                    Talks.answer(player, offered(player).indexOf(keys.getFirst()));
                    stage.after(2, () -> says(player, keys.subList(1, keys.size())));
                }));
            }
        }

        void recalls(ServerPlayer player) {
            stage.each(() -> offered(player).stream().filter(key -> key.startsWith("memory.wayfarer.ask.") && key.endsWith(".one")).findFirst().ifPresent(key -> Talks.answer(player, offered(player).indexOf(key))));
        }

        List<NearDragon> guests() {
            return stage.near(NearDragon.class);
        }

        LastDragon fights(ServerPlayer player) {
            LastFight.begins(stage.level, fire);
            return LastFight.dragon();
        }
    }

    private static boolean told(ServerPlayer player) {
        return Pretend.told(player).stream().anyMatch(Epilogue.Told.class::isInstance);
    }

    private static List<String> pages(ServerPlayer player) {
        return Pretend.told(player).stream().filter(Epilogue.Told.class::isInstance).map(Epilogue.Told.class::cast).reduce((first, last) -> last).map(told -> told.pages().stream().map(Stage::key).toList()).orElse(List.of());
    }

    @GameTest(template = "empty", batch = "end_evening", timeoutTicks = LONG)
    public static void theDragonComesToTheFireAndWhoSaysNotYetCanCallItAgain(GameTestHelper helper) {
        Night night = new Night(helper, 0);
        ServerPlayer player = night.player("Ansel", 2, 0);
        night.recalls(player);
        night.says(player, ASK + "piece", ASK + "why", ASK + "ready", ASK + "later");
        night.stage.when(() -> !night.guests().isEmpty(), () -> helper.assertTrue(heard(player).contains("end.wayfarer.rises") && ninth(player), "no beam stands over the player"));
        night.stage.when(() -> night.stage.ending.fate() == Ending.Fate.WALKED, () -> {
            helper.assertTrue(heard(player).stream().filter(line -> line.startsWith("memory.wayfarer.") && line.endsWith(".one")).count() == 3, "it asks about " + heard(player));
            helper.assertTrue(heard(player).contains("end.wayfarer.why.more") && ninth(player), "its answer is missing, or the beam is gone");
            night.stage.trip.quiet(night.fire, 0, 0);
            night.says(player, "dragon.wayfarer.ask.decide");
            night.stage.each(() -> {
                int enough = offered(player).indexOf("dragon.wayfarer.ask.silence");
                if (enough >= 0) {
                    Talks.answer(player, enough);
                }
            });
            night.stage.when(() -> heard(player).contains("end.wayfarer.called"), helper::succeed);
        });
    }

    private static boolean ninth(ServerPlayer player) {
        return Pretend.told(player).stream().filter(Beams.Shown.class::isInstance).map(Beams.Shown.class::cast).reduce((first, last) -> last).filter(shown -> shown.beams().size() == 1 && shown.beams().getFirst().id().equals(Beams.NINTH + player.getUUID())).isPresent();
    }

    @GameTest(template = "empty", batch = "end_agrees", timeoutTicks = LONG)
    public static void itWaitsForEverybodyAndNothingHappensUntilAllPickTheSame(GameTestHelper helper) {
        Night night = new Night(helper, 0);
        ServerPlayer player = night.player("Ansel", 2, 0);
        ServerPlayer friend = night.player("Berta", 60, 0);
        night.stage.ending.asks();
        night.says(player, ASK + "ready");
        night.stage.after(160, () -> {
            helper.assertFalse(night.stage.ending.risen(), "it comes although somebody is missing");
            friend.setPos(night.stage.at(-2, 0));
        });
        night.stage.when(() -> offered(player).contains(ASK + "later") && offered(friend).contains(ASK + "later"), () -> night.stage.after(2, () -> {
            Talks.answer(player, offered(player).indexOf(ASK + "eyes"));
            Talks.answer(friend, offered(friend).indexOf(ASK + "later"));
            night.stage.after(20, () -> {
                helper.assertTrue(night.stage.ending.fate() == Ending.Fate.OPEN && offered(player).size() == 4, "it is decided although they disagree");
                helper.assertTrue(offered(player).stream().anyMatch(answer -> answer.contains(friend.getScoreboardName())), "nobody sees who picked what: " + offered(player));
                Talks.answer(player, 3);
                night.stage.when(() -> night.stage.ending.fate() == Ending.Fate.WALKED, helper::succeed);
            });
        }));
    }

    @GameTest(template = "empty", batch = "end_cold", timeoutTicks = LONG)
    public static void whoTreatedItBadlyCannotBecomeItsEyes(GameTestHelper helper) {
        Night night = new Night(helper, 0);
        ServerPlayer player = night.player("Ansel", 2, 0);
        night.stage.ending.asks();
        night.stage.truth.feels(-4);
        night.says(player, ASK + "ready");
        night.stage.when(() -> offered(player).contains(ASK + "sword"), () -> {
            helper.assertTrue(heard(player).contains("end.wayfarer.never") && !offered(player).contains(ASK + "eyes"), "it forgets how it was treated");
            helper.succeed();
        });
    }

    private static void roof(Stage stage, BlockPos middle, int wide) {
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-wide, 5, -wide), middle.offset(wide, 6, wide))) {
            stage.level.setBlock(at, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1), Block.UPDATE_CLIENTS);
        }
    }

    private static void hits(ServerPlayer player, LivingEntity other, float damage) {
        other.invulnerableTime = 0;
        other.hurt(player.damageSources().playerAttack(player), damage);
    }

    @GameTest(template = "empty", batch = "end_fight", timeoutTicks = LONG)
    public static void itBurnsWhoItSeesSearchesForWhoItDoesNotAndStaysDownTheThirdTime(GameTestHelper helper) {
        Night night = new Night(helper, 0);
        ServerPlayer player = night.player("Ansel", 2, 0);
        player.getInventory().add(new ItemStack(Items.NETHERITE_SWORD));
        night.fights(player);
        night.stage.when(() -> LastFight.dragon() != null, () -> {
            BlockPos wood = LastFight.wood();
            night.stage.load(wood);
            LastDragon dragon = LastFight.dragon();
            player.setPos(Vec3.atBottomCenterOf(wood));
            night.stage.when(() -> !night.stage.level.getEntitiesOfClass(Scorch.class, player.getBoundingBox().inflate(24)).isEmpty(), () -> {
                helper.assertTrue(heard(player).contains("fight.wayfarer.there"), "it says nothing");
                hits(player, dragon, 50);
                helper.assertTrue(dragon.getHealth() == dragon.getMaxHealth(), "it is hurt in the air");
                roof(night.stage, wood, UNDER);
            });
            int[] landings = {0};
            Stance[] before = {Stance.FLIES};
            night.stage.each(() -> {
                Stance now = dragon.stance();
                if (now == Stance.LANDS && before[0] != now) {
                    landings[0]++;
                }
                before[0] = now;
                if (now == Stance.PROWLS || now == Stance.BITES || now == Stance.BREATHES) {
                    hits(player, dragon, 12);
                }
                if (now == Stance.RISES) {
                    roof(night.stage, wood, UNDER);
                }
            });
            night.stage.when(() -> dragon.stance() == Stance.LIES, () -> {
                helper.assertTrue(landings[0] == 3, "it lands " + landings[0] + " times");
                night.says(player, STRIKES + "beautiful");
                night.stage.when(() -> offered(player).contains(STRIKES + "strike"), () -> night.stage.after(2, () -> hits(player, dragon, 1)));
                night.stage.when(() -> night.stage.ending.fate() == Ending.Fate.KILLED, () -> night.stage.when(() -> told(player), () -> {
                    helper.assertTrue(pages(player).contains("page.wayfarer.killed") && pages(player).getLast().equals("page.wayfarer.fire"), "the pages are " + pages(player));
                    helper.assertTrue(player.blockPosition().closerThan(night.fire, 6) && !ninth(player), "nobody wakes by the fire, or the beam still stands");
                    night.stage.after(100, () -> {
                        helper.assertFalse(heard(player).contains("end.wayfarer.after"), "the silence comes while they still read");
                        Epilogue.reads(player);
                        night.stage.when(() -> heard(player).contains("end.wayfarer.after"), helper::succeed);
                    });
                }));
            });
        });
    }

    @GameTest(template = "empty", batch = "end_ready", timeoutTicks = LONG)
    public static void whoDrewTheirSwordMayTakeTheirTimeAndIsAskedAgainAtAnotherFire(GameTestHelper helper) {
        Night night = new Night(helper, 0);
        ServerPlayer player = night.player("Ansel", 2, 0);
        night.stage.ending.rise();
        night.stage.ending.asks();
        LastFight.begins(night.stage.level, night.fire);
        night.stage.after(300, () -> {
            helper.assertTrue(LastFight.leads() && night.guests().isEmpty(), "it comes back although they only got ready");
            BlockPos other = night.stage.middle.offset(0, 1, 40);
            night.stage.level.setBlockAndUpdate(other, Blocks.CAMPFIRE.defaultBlockState());
            player.setPos(night.stage.at(2, 40));
            night.stage.when(() -> heard(player).contains("end.wayfarer.called"), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "end_hears", timeoutTicks = LONG)
    public static void itGoesAfterNoiseMissesWhoSneaksAndIsBlindOnOneSide(GameTestHelper helper) {
        Night night = new Night(helper, 0);
        ServerPlayer player = night.player("Ansel", 2, 0);
        night.fights(player);
        night.stage.when(() -> LastFight.dragon() != null, () -> {
            BlockPos wood = LastFight.wood();
            night.stage.load(wood);
            roof(night.stage, wood, UNDER);
            LastDragon dragon = LastFight.dragon();
            player.setPos(Vec3.atBottomCenterOf(wood));
            night.stage.when(() -> dragon.stance() == Stance.PROWLS, () -> {
                Vec3 blind = dragon.position().add(Vec3.directionFromRotation(0, dragon.getYRot() + 90).scale(5));
                player.setPos(blind);
                Noises.make(player, 12);
                night.stage.after(15, () -> {
                    helper.assertTrue(dragon.stance() == Stance.PROWLS, "it notices who stands on its blind side: " + dragon.stance());
                    Vec3 far = dragon.position().add(Vec3.directionFromRotation(0, dragon.getYRot() + 180).scale(20));
                    player.setPos(far);
                    double before = dragon.position().distanceTo(far);
                    helper.assertTrue(LastFight.rings(player), "the small bell calls nobody here");
                    night.stage.after(90, () -> {
                        helper.assertTrue(dragon.position().distanceTo(far) < before - 2, "the bell does not lure it");
                        helper.assertTrue(night.stage.burned.given(player.getUUID()) || !night.stage.burned.rung(player.getUUID(), night.stage.level.getDayTime()), "the lure costs the day's call");
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "end_spared", timeoutTicks = LONG)
    public static void whoPutsTheSwordAwayFindsItAtTheirFireAgain(GameTestHelper helper) {
        Night night = new Night(helper, 0);
        ServerPlayer player = night.player("Ansel", 2, 0);
        night.stage.ending.rise();
        night.fights(player);
        night.stage.when(() -> LastFight.dragon() != null, () -> {
            night.stage.load(LastFight.wood());
            player.setPos(Vec3.atBottomCenterOf(LastFight.wood()));
            LastFight.down(night.stage.level);
            night.says(player, STRIKES + "not_yet", STRIKES + "spare", ASK + "eyes", ASK + "eyes.morning");
            night.stage.when(() -> heard(player).contains("end.wayfarer.spared"), () -> helper.assertTrue(player.blockPosition().closerThan(night.fire, 6) && !night.guests().isEmpty(), "they are not back at the fire"));
            night.stage.when(() -> night.stage.ending.fate() == Ending.Fate.EYES, () -> night.stage.when(() -> told(player), helper::succeed));
        });
    }

    @GameTest(template = "empty", batch = "end_given", timeoutTicks = LONG)
    public static void whoGivesTheEyeBackSeesThroughItAndANewWayfarerFindsTheirThings(GameTestHelper helper) {
        Night night = new Night(helper, 2);
        ServerPlayer player = night.player("Ansel", 2, 0);
        player.getInventory().add(new ItemStack(Things.LONGSWORD.get()));
        player.getInventory().add(new ItemStack(Things.SNOW_SHARD_IN_HAND.get()));
        player.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        night.stage.ending.asks();
        night.says(player, ASK + "ready", ASK + "give", ASK + "give.yes");
        night.stage.when(() -> heard(player).contains("end.wayfarer.ninth"), () -> {
            helper.assertTrue(count(player, Things.SNOW_SHARD_IN_HAND.get()) == 0 && night.stage.near(ItemEntity.class).size() == 6, "the shards do not lie by the fire");
            player.setPos(GivenBack.ninth());
        });
        night.stage.when(() -> player.getVehicle() instanceof FlownDragon, () -> {
            helper.assertTrue(((FlownDragon) player.getVehicle()).seat() == FlownDragon.Seat.CLEAR, "it still sees everything blurred");
            helper.assertTrue(night.stage.near(ItemEntity.class).isEmpty(), "the shards still lie by the fire");
        });
        night.stage.when(() -> told(player), () -> {
            helper.assertTrue(night.stage.ending.fate() == Ending.Fate.SEES && heard(player).contains("sight.wayfarer.left") && pages(player).contains("page.wayfarer.sees.left"), "what was left behind is forgotten");
            helper.assertTrue(player.getInventory().isEmpty() && night.stage.level.getDayTime() % Level.TICKS_PER_DAY < 2000, "the new Wayfarer wakes with the old one's things, or at night");
            BlockPos grave = night.stage.ending.grave().orElseThrow();
            helper.assertTrue(grave.closerThan(night.fire, 8) && BlockPos.betweenClosedStream(grave.offset(-6, -1, -6), grave.offset(6, 2, 6)).filter(at -> night.stage.level.getBlockState(at).is(Things.SMALL_STONE.get())).count() > 6, "there is no grave with its stones");
            player.hurt(player.damageSources().generic(), 5);
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "whoever reads is hurt");
            Epilogue.reads(player);
            helper.assertTrue(heard(player).contains("end.wayfarer.grave"), "nothing says where their things are");
            CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, grave.above(), new BlockHitResult(Vec3.atCenterOf(grave.above()), Direction.UP, grave.above(), false));
            helper.assertTrue(count(player, Things.LONGSWORD.get()) == 1 && count(player, Items.DIAMOND) == 3, "the things are lost");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "end_eyes", timeoutTicks = LONG)
    public static void whoIsItsEyesCallsItToAFireAndFliesWithFriends(GameTestHelper helper) {
        Night night = new Night(helper, 0);
        ServerPlayer player = night.player("Ansel", 2, 0);
        ServerPlayer friend = night.player("Berta", -2, 0);
        night.stage.ending.decide(Ending.Fate.EYES, List.of());
        Epilogue.reads(player);
        Epilogue.reads(friend);
        night.says(player, "visit.wayfarer.ask.come");
        night.stage.when(() -> offered(player).contains("visit.wayfarer.ask.fly"), () -> {
            player.setPos(night.stage.at(24, 0));
            friend.setPos(night.stage.at(24, 2));
            night.stage.when(() -> offered(player).isEmpty(), () -> {
                player.setPos(night.stage.at(2, 0));
                friend.setPos(night.stage.at(-2, 0));
                CommonHooks.onInteractEntity(player, Visits.guest().orElseThrow(), InteractionHand.MAIN_HAND);
                night.says(player, "visit.wayfarer.ask.fly");
            });
        });
        night.stage.when(() -> Visits.guest().filter(guest -> guest.act() == NearDragon.Act.RESTS).isPresent(), () -> helper.assertTrue(Visits.guest().orElseThrow().rest() == NearDragon.Rest.CURLS, "it keeps its distance"));
        night.stage.when(() -> Visits.ridden().isPresent(), () -> night.stage.after(20, () -> {
            FlownDragon dragon = Visits.ridden().orElseThrow();
            helper.assertTrue(dragon.getPassengers().size() == 2, "somebody is left behind");
            dragon.setPos(dragon.position().add(30, 40, 0));
            night.stage.after(5, () -> {
                player.setShiftKeyDown(true);
                player.stopRiding();
                helper.assertTrue(player.getVehicle() == dragon, "they get off high in the air");
                dragon.setPos(dragon.position().subtract(0, 36, 0));
                night.stage.after(5, () -> {
                    player.stopRiding();
                    night.stage.after(10, () -> {
                        helper.assertTrue(!player.isPassenger() && player.getHealth() == player.getMaxHealth() && player.getY() < night.fire.getY() + 3, "it lets them fall");
                        helper.assertTrue(dragon.getControllingPassenger() == friend, "nobody steers any more");
                        friend.setShiftKeyDown(true);
                        friend.stopRiding();
                        night.stage.after(5, () -> {
                            helper.assertTrue(!friend.isPassenger() && Visits.ridden().isEmpty(), "it stays although nobody rides it");
                            helper.succeed();
                        });
                    });
                });
            });
        }));
    }

    private static List<String> missed(ServerPlayer player) {
        return Pretend.told(player).stream().filter(Recaps.Missed.class::isInstance).map(Recaps.Missed.class::cast).flatMap(missed -> missed.pages().stream()).map(Stage::key).toList();
    }

    @GameTest(template = "empty", batch = "recaps", timeoutTicks = SHORT)
    public static void whoComesBackReadsWhatTheyMissedOnceAndOnlyThat(GameTestHelper helper) {
        Stage stage = new Stage(helper, EVENING);
        stage.forest.take();
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        stage.when(() -> !missed(player).isEmpty(), () -> {
            helper.assertTrue(missed(player).getFirst().equals(RECAP + "so_far") && missed(player).contains(RECAP + "forest.taken"), "somebody new reads " + missed(player));
            player.connection.disconnect(Component.literal("gone"));
            stage.players.remove(player);
            stage.truth.know();
            ServerPlayer back = stage.player("Ansel", stage.at(0, 0), 0);
            Zombie near = helper.spawn(EntityType.ZOMBIE, BlockPos.ZERO);
            near.setNoAi(true);
            near.setPos(stage.at(6, 0));
            stage.desert.take();
            stage.after(160, () -> {
                helper.assertTrue(missed(back).isEmpty(), "they read while somebody stands behind them");
                near.discard();
                stage.when(() -> !missed(back).isEmpty(), () -> {
                    helper.assertTrue(missed(back).getFirst().equals(RECAP + "gone") && missed(back).contains(RECAP + "truth") && !missed(back).contains(RECAP + "forest.taken") && !missed(back).contains(RECAP + "desert.taken"), "who comes back reads " + missed(back));
                    Pretend.told(back).clear();
                    stage.recaps.tells(back, Recaps.facts(stage.level.getServer()), System.currentTimeMillis());
                    helper.assertTrue(missed(back).isEmpty(), "they read it twice");
                    stage.recaps.tells(back, Recaps.facts(stage.level.getServer()), System.currentTimeMillis() + TimeUnit.DAYS.toMillis(8));
                    helper.assertTrue(missed(back).getFirst().equals(RECAP + "week") && missed(back).contains(RECAP + "forest.taken"), "after a week they read " + missed(back));
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "end_crowns", timeoutTicks = SHORT)
    public static void noTreeHoldsTheDragonSomebodyFlies(GameTestHelper helper) {
        Night night = new Night(helper, 0);
        ServerPlayer player = night.player("Ansel", 2, 0);
        FlownDragon dragon = flown(night, 0);
        FlownDragon further = flown(night, 2);
        night.stage.level.addFreshEntity(dragon);
        player.startRiding(dragon, true);
        BlockPos.betweenClosedStream(further.getBoundingBox().move(4, 0, 0)).forEach(at -> night.stage.level.setBlockAndUpdate(at, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true)));
        IntStream.range(0, 16).mapToObj(ServerboundAcceptTeleportationPacket::new).forEach(player.connection::handleAcceptTeleportPacket);
        player.connection.tick();
        player.connection.handleMoveVehicle(new ServerboundMoveVehiclePacket(further));
        helper.assertTrue(dragon.position().closerThan(further.position(), 0.01), "it hangs at " + dragon.position().subtract(further.position()));
        helper.succeed();
    }

    private static FlownDragon flown(Night night, int further) {
        FlownDragon dragon = new FlownDragon(Things.FLOWN_DRAGON.get(), night.stage.level);
        dragon.seat(FlownDragon.Seat.BACK);
        dragon.setPos(night.stage.at(further, 0).add(0, 24, 0));
        return dragon;
    }

    @GameTest(template = "empty", batch = "end_missing", timeoutTicks = SHORT)
    public static void afterItsDeathPiecesGoMissingAndNeverWhatPlayersBuilt(GameTestHelper helper) {
        Night night = new Night(helper, 0);
        ServerPlayer player = night.player("Ansel", 2, 0);
        night.stage.ending.decide(Ending.Fate.KILLED, List.of());
        Losses.begins(night.stage.level, night.fire);
        night.stage.when(() -> night.stage.ending.holes().size() == 1, () -> {
            BlockPos hole = night.stage.ending.holes().getFirst();
            helper.assertTrue(night.stage.level.getBlockState(hole).isAir() && night.stage.level.getBlockState(hole.below(10)).isAir(), "nothing is missing");
            helper.assertTrue(hole.distManhattan(night.fire) > 40, "it takes the fire");
            int radius = Balance.get().meadow().radius();
            helper.assertFalse(Wild.made(night.stage.level, night.fire, radius, 2, 2).isEmpty(), "a campfire counts as wild");
            night.stage.after(200, () -> {
                helper.assertTrue(night.stage.ending.holes().size() == 1, "they come faster than every few days");
                helper.assertTrue(heard(player).stream().noneMatch(line -> line.startsWith("dragon.") || line.startsWith("voice.")), "the dead dragon speaks");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "end_late", timeoutTicks = SHORT)
    public static void whoWasNotThereReadsWhatBecameOfEverybodyWhenTheyJoin(GameTestHelper helper) {
        Night night = new Night(helper, 0);
        night.stage.ending.decide(Ending.Fate.EYES, List.of("page.wayfarer.eyes", "page.wayfarer.fire"));
        ServerPlayer player = night.player("Ansel", 2, 0);
        night.stage.when(() -> told(player), () -> {
            helper.assertTrue(pages(player).size() == 2, "the pages are " + pages(player));
            Epilogue.reads(player);
            player.connection.disconnect(Component.literal("gone"));
            night.stage.players.remove(player);
            ServerPlayer again = night.player("Ansel", 2, 0);
            night.stage.after(80, () -> {
                helper.assertFalse(told(again), "they have to read it again");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "end_reflection", timeoutTicks = LONG)
    public static void theReflectionLearnsEveryBlowAndOnlyItsOwnPlayerCanBeatIt(GameTestHelper helper) {
        Night night = new Night(helper, 0);
        night.stage.level.setBlockAndUpdate(night.fire, Blocks.AIR.defaultBlockState());
        ServerPlayer player = night.player("Ansel", 0, -8);
        player.setYRot(0);
        ServerPlayer friend = night.player("Berta", 40, -8);
        Curtains.pond(player);
        player.setXRot(20);
        night.stage.when(() -> !night.stage.near(Reflection.class).isEmpty(), () -> {
            Reflection reflection = night.stage.near(Reflection.class).getFirst();
            helper.assertTrue(reflection.owner().filter(player.getUUID()::equals).isPresent() && !ninth(player), "a beam stands over the player already");
            night.stage.when(() -> reflection.stance() == Reflection.Stance.FIGHTS, () -> {
                hits(friend, reflection, 5);
                helper.assertTrue(reflection.ways() == 0, "somebody else can hurt it");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
                hits(player, reflection, 5);
                night.stage.after(12, () -> {
                    hits(player, reflection, 5);
                    helper.assertTrue(reflection.ways() == 1, "the same blow works twice");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
                    night.stage.after(12, () -> {
                        hits(player, reflection, 5);
                        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                        night.stage.after(12, () -> {
                            hits(player, reflection, 1);
                            night.stage.after(12, () -> {
                                Snowball ball = new Snowball(night.stage.level, player);
                                reflection.hurt(player.damageSources().thrown(ball, player), 0);
                                helper.assertTrue(reflection.ways() == 4, "a snowball counts for nothing: " + reflection.ways());
                                player.setSprinting(true);
                                night.stage.after(12, () -> {
                                    player.setSprinting(true);
                                    hits(player, reflection, 1);
                                    helper.assertTrue(reflection.stance() == Reflection.Stance.BEATEN, "five ways are not enough: " + reflection.ways());
                                    night.stage.when(reflection::isRemoved, () -> night.stage.after(5, () -> {
                                        helper.assertTrue(night.stage.ending.faced(player.getUUID()), "it comes back");
                                        helper.assertTrue(count(player, Things.STILL_SHIELD.get()) + night.stage.near(ItemEntity.class).stream().filter(item -> item.getItem().is(Things.STILL_SHIELD.get())).count() == 1, "there is no shield");
                                        helper.succeed();
                                    }));
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "end_shield", timeoutTicks = SHORT)
    public static void theStillShieldThrowsArrowsAndBlowsBack(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        player.setOnGround(true);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Things.STILL_SHIELD.get()));
        Zombie zombie = Works.spawn(stage.level, EntityType.ZOMBIE, stage.at(0, 8), 180, each -> each.setNoAi(true));
        player.startUsingItem(InteractionHand.OFF_HAND);
        stage.after(80, () -> {
            Arrow arrow = new Arrow(stage.level, zombie, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            arrow.setPos(stage.at(0, 5).add(0, 1.3, 0));
            arrow.shoot(0, 0, -1, 1.5f, 0);
            stage.level.addFreshEntity(arrow);
            stage.when(() -> zombie.getHealth() < zombie.getMaxHealth(), () -> {
                helper.assertTrue(player.getHealth() == player.getMaxHealth(), "the arrow hits the player as well");
                float before = zombie.getHealth();
                zombie.invulnerableTime = 0;
                zombie.setPos(stage.at(0, 1.5));
                player.hurt(player.damageSources().mobAttack(zombie), 4);
                helper.assertTrue(zombie.getHealth() < before && player.getHealth() == player.getMaxHealth(), "the blow is not thrown back");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "end_wild", timeoutTicks = SHORT)
    public static void onlyWhatGrewByItselfBurns(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        BlockPos tree = stage.middle.offset(0, 6, 0);
        BlockPos hedge = stage.middle.offset(3, 6, 0);
        BlockPos hut = stage.middle.offset(16, 1, 0);
        stage.level.setBlock(tree, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1), Block.UPDATE_CLIENTS);
        stage.level.setBlock(hedge, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), Block.UPDATE_CLIENTS);
        stage.level.setBlock(hut, Blocks.OAK_DOOR.defaultBlockState(), Block.UPDATE_CLIENTS);
        stage.level.setBlock(hut.above(4), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1), Block.UPDATE_CLIENTS);
        List<BlockPos> burns = Wild.burns(stage.level, stage.middle, 18, 1, 12);
        helper.assertTrue(burns.contains(tree) && !burns.contains(hedge) && !burns.contains(hut.above(4)), "it burns " + burns);
        helper.succeed();
    }
}
