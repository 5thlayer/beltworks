// SPDX-FileCopyrightText: 2026 5thlayer
// SPDX-License-Identifier: MIT

package io.github._5thlayer.beltworks.gametest;

import io.github._5thlayer.groundworks.FastReplace;
import io.github._5thlayer.groundworks.PlacementPlan;
import io.github._5thlayer.groundworks.Placements;
import io.github._5thlayer.groundworks.Raise;
import io.github._5thlayer.groundworks.Refusal;
import io.github._5thlayer.groundworks.Stretches;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import io.github._5thlayer.beltworks.BlockContent;
import io.github._5thlayer.beltworks.ItemContent;
import io.github._5thlayer.beltworks.blocks.BeltTileBlock;
import io.github._5thlayer.beltworks.blocks.BeltTileBlockEntity;
import io.github._5thlayer.beltworks.blocks.BeltWedgeBlock;
import io.github._5thlayer.beltworks.items.BeltRefusal;
import io.github._5thlayer.beltworks.model.BeltTier;
import io.github._5thlayer.beltworks.model.TransportLine;

/**
 * A stretch of belt tiles, run by Groundworks and built leg by leg by the Mod (ADR 0011, Groundworks
 * ADR 0004). Each test presses the Stretch's key for a start, perhaps presses Raise or Lower and adds
 * anchors, asks the library for the plan of the next click, clicks, and holds the world and the
 * inventory to the plan. A stretch goes up or down only where Raise and Lower say, never following
 * the ground, and a line crossing it is gone round or refused, never cut.
 */
final class StretchTests {

    private static final BlockPos START = new BlockPos(2, 1, 3);
    private static final int TILES = 32;

    private StretchTests() {
    }

    static void register(BeltGameTests.Registrar tests) {
        tests.test("a_stretch_straight_ahead_places_what_it_names", 20, StretchTests::straight);
        tests.test("a_stretch_off_the_look_turns_once", 20, StretchTests::lShape);
        tests.test("a_stretch_beside_its_start_runs_sideways_from_it", 20, StretchTests::sideways);
        tests.test("a_stretch_ending_on_its_start_places_one_tile_facing_the_look", 20, StretchTests::zeroLength);
        tests.test("a_stretch_turns_a_tile_of_its_tier_facing_back", 20, StretchTests::turns);
        tests.test("a_stretch_replaces_a_tile_of_another_tier_and_hands_it_back", 30, StretchTests::replaces);
        tests.test("a_start_aimed_at_a_tile_of_another_tier_lies_in_it_and_replaces_it", 30, StretchTests::startsInATile);
        tests.test("a_start_aimed_at_a_tile_of_its_tier_lies_in_it_and_keeps_it", 20, StretchTests::startsInATileOfItsTier);
        tests.test("a_stretch_goes_through_the_tiles_group_and_never_the_splitters", 20, StretchTests::groups);
        tests.test("a_flat_stretch_goes_round_a_bump_in_the_ground_and_never_climbs_it", 20, StretchTests::bump);
        tests.test("raise_after_the_start_climbs_right_after_it_and_ends_in_mid_air", 20, StretchTests::raised);
        tests.test("lower_after_the_start_descends_right_after_it", 20, StretchTests::lowered);
        tests.test("a_wedge_in_fluid_waterlogs_under_a_stretchs_climb", 20, StretchTests::raisedOverWater);
        tests.test("a_crossing_by_raise_an_anchor_and_lower_leaves_the_crossed_line_carrying",
                LOAD_TICKS + DELIVERY_TICKS + 20, StretchTests::crossesALoadedLine);
        tests.test("a_line_across_a_level_stretch_is_gone_round", 20, StretchTests::roundALine);
        tests.test("a_line_across_the_whole_band_refuses_the_stretch", 20, StretchTests::acrossTheBand);
        tests.test("a_rise_too_big_for_its_leg_changes_nothing", 20, helper -> refused(helper, player -> press(player, 2),
                START.east(2), BeltRefusal.RISE_DOES_NOT_FIT, "message.beltworks.rise_does_not_fit"));
        tests.test("a_fall_may_end_on_the_stretchs_end", 20, StretchTests::fallEndsOnTheEnd);
        tests.test("an_anchor_where_the_stretch_turns_is_planned_as_the_corner_it_lays", 20, StretchTests::cornerAtAnAnchor);
        tests.test("a_stretch_started_on_a_lines_last_tile_takes_it_up", 20, StretchTests::takesUpALinesEnd);
        tests.test("a_stretch_started_in_the_middle_of_a_line_is_refused_there", 20, StretchTests::startsInALine);
        tests.test("a_slope_whose_wedge_has_no_room_changes_nothing", 20, StretchTests::wedgeOnALoader);
        tests.test("a_stretch_aimed_at_a_line_feeds_its_side", 20, StretchTests::joins);
        tests.test("a_stretch_on_from_an_anchor_on_a_line_is_refused_there", 20, StretchTests::onFromALine);
    }

    private static void straight(GameTestHelper helper) {
        var player = started(helper, Direction.EAST);
        if (accepted(helper, player, START.east(4), 5) == null) return;
        for (int i = 0; i <= 4; i++) {
            if (facing(helper, START.east(i)) != Direction.EAST) {
                helper.fail("tile " + i + " of a stretch east faces " + facing(helper, START.east(i)), START.east(i));
            }
        }
        helper.succeed();
    }

    // Looking east, an end two ahead and two south turns right where the first leg meets it.
    private static void lShape(GameTestHelper helper) {
        var player = started(helper, Direction.EAST);
        var corner = START.east(2);
        if (accepted(helper, player, corner.south(2), 5) == null) return;
        if (facing(helper, START.east()) != Direction.EAST || facing(helper, corner) != Direction.SOUTH
                || facing(helper, corner.south(2)) != Direction.SOUTH) {
            helper.fail("an L stretch faces east then south, not " + facing(helper, START.east()) + " then "
                    + facing(helper, corner) + " then " + facing(helper, corner.south(2)), corner);
        }
        if (helper.getBlockState(corner).getValue(BeltTileBlock.CORNER) == BeltTileBlock.Shape.STRAIGHT) {
            helper.fail("the stretch's corner tile is straight", corner);
        }
        helper.succeed();
    }

    private static void sideways(GameTestHelper helper) {
        var player = started(helper, Direction.EAST);
        if (accepted(helper, player, START.north(2), 3) == null) return;
        if (facing(helper, START) != Direction.NORTH) {
            helper.fail("a stretch beside its start faces its start " + facing(helper, START) + ", not north", START);
        }
        helper.succeed();
    }

    private static void zeroLength(GameTestHelper helper) {
        var player = started(helper, Direction.SOUTH);
        if (accepted(helper, player, START, 1) == null) return;
        if (facing(helper, START) != Direction.SOUTH) {
            helper.fail("a stretch ending on its start faces " + facing(helper, START) + ", not the stored south", START);
        }
        helper.succeed();
    }

    // Laying the turned tile charges one and hands it back, so it costs nothing.
    private static void turns(GameTestHelper helper) {
        var turned = START.east(2);
        helper.setBlock(turned, tile(BeltTier.BELT, Direction.WEST));
        helper.getBlockEntity(turned, BeltTileBlockEntity.class)
                .carry(List.of(new TransportLine.Share<>(0.5, new ItemStack(Items.IRON_INGOT))));
        var player = started(helper, Direction.EAST);
        var plan = accepted(helper, player, START.east(4), 4);
        if (plan == null) return;
        if (!plan.replaces().equals(List.of(helper.absolutePos(turned)))) {
            helper.fail("the plan names " + plan.replaces() + " as turned, not the one tile facing back", turned);
        }
        if (facing(helper, turned) != Direction.EAST) {
            helper.fail("the turned tile faces " + facing(helper, turned), turned);
        }
        keepsItsItem(helper, START, 5, turned);
    }

    private static void replaces(GameTestHelper helper) {
        var replaced = START.east(2);
        helper.setBlock(replaced, tile(BeltTier.IMPROVED, Direction.EAST));
        helper.getBlockEntity(replaced, BeltTileBlockEntity.class)
                .carry(List.of(new TransportLine.Share<>(0.5, new ItemStack(Items.IRON_INGOT))));
        var player = started(helper, Direction.EAST);
        var improved = ItemContent.tileFor(BeltTier.IMPROVED);
        var plan = accepted(helper, player, START.east(4), 5);
        if (plan == null) return;
        if (!plan.replaces().equals(List.of(helper.absolutePos(replaced)))) {
            helper.fail("the plan names " + plan.replaces() + " as replaced, not the tier-2 tile", replaced);
        }
        if (!helper.getBlockState(replaced).is(tile(BeltTier.BELT, Direction.EAST).getBlock())) {
            helper.fail("the replaced tile is " + helper.getBlockState(replaced), replaced);
        }
        if (count(player, improved) != 1) {
            helper.fail("the player was handed back " + count(player, improved) + " tier-2 tiles, not 1", replaced);
        }
        keepsItsItem(helper, START, 5, replaced);
    }

    /**
     * A tier-2 tile at the start, aimed at itself rather than the floor under it: the start lies in
     * it, as in a block of the held tile's own Replace group (5thlayer/groundworks#49), so the
     * stretch replaces it, hands it back and keeps its item.
     */
    private static void startsInATile(GameTestHelper helper) {
        helper.setBlock(START, tile(BeltTier.IMPROVED, Direction.EAST));
        helper.getBlockEntity(START, BeltTileBlockEntity.class)
                .carry(List.of(new TransportLine.Share<>(0.5, new ItemStack(Items.IRON_INGOT))));
        // Clicked on top of the tile itself, not on the floor under the start.
        var player = started(helper, Direction.EAST, START.above());
        var stored = Stretches.storedOn(player.level(), player.getMainHandItem());
        if (stored == null || !stored.start().equals(helper.absolutePos(START))) {
            helper.fail("the start aimed at the tile was stored at " + (stored == null ? "nothing" : stored.start()), START);
            return;
        }
        var plan = accepted(helper, player, START.east(2), 3);
        if (plan == null) return;
        if (!plan.replaces().equals(List.of(helper.absolutePos(START)))) {
            helper.fail("the plan names " + plan.replaces() + " as replaced, not the tier-2 tile", START);
        }
        var improved = ItemContent.tileFor(BeltTier.IMPROVED);
        if (count(player, improved) != 1) {
            helper.fail("the player was handed back " + count(player, improved) + " tier-2 tiles, not 1", START);
        }
        keepsItsItem(helper, START, 3, START);
    }

    /** A tier-1 tile at the start, aimed at itself: the start lies in it, and the stretch keeps it as it stands, charging for the two after it. */
    private static void startsInATileOfItsTier(GameTestHelper helper) {
        helper.setBlock(START, tile(BeltTier.BELT, Direction.EAST));
        var kept = helper.getBlockState(START);
        var player = started(helper, Direction.EAST, START.above());
        var stored = Stretches.storedOn(player.level(), player.getMainHandItem());
        if (stored == null || !stored.start().equals(helper.absolutePos(START))) {
            helper.fail("the start aimed at the tile was stored at " + (stored == null ? "nothing" : stored.start()), START);
            return;
        }
        var plan = accepted(helper, player, START.east(2), 2);
        if (plan == null) return;
        if (!plan.replaces().isEmpty() || plan.blocks().stream().anyMatch(placed -> placed.pos().equals(helper.absolutePos(START)))) {
            helper.fail("the plan was " + plan + ", not keeping the tile of its tier", START);
        }
        if (!helper.getBlockState(START).equals(kept)) {
            helper.fail("the tile of the stretch's tier became " + helper.getBlockState(START), START);
        }
        helper.succeed();
    }

    /** A tile's tier swap is one block, so a stretch goes through the tiles' group; a splitter's spans both halves. */
    private static void groups(GameTestHelper helper) {
        var tiles = FastReplace.groupOf(BlockContent.IMPROVED_BELT_TILE.get());
        if (tiles == null || tiles.spansBlocks()
                || !FastReplace.stretchesThrough(BlockContent.BELT_TILE.get(), BlockContent.IMPROVED_BELT_TILE.get())) {
            helper.fail("the tiles' group was " + tiles + ", not one a stretch goes through", START);
        }
        var splitters = FastReplace.groupOf(BlockContent.SPLITTER_BLOCK.get());
        if (splitters == null || !splitters.spansBlocks()) {
            helper.fail("the splitters' group was " + splitters + ", not one whose replace spans blocks", START);
        }
        helper.succeed();
    }

    /** One tick on, the stretch's tiles hold the one item the turned or replaced tile carried, and none is on the ground. */
    private static void keepsItsItem(GameTestHelper helper, BlockPos first, int tiles, BlockPos at) {
        helper.runAfterDelay(2, () -> {
            int held = 0;
            for (int i = 0; i < tiles; i++) {
                for (ItemStack stack : helper.getBlockEntity(first.east(i), BeltTileBlockEntity.class).heldHere()) {
                    held += stack.getCount();
                }
            }
            int dropped = helper.getEntities(EntityType.ITEM).size();
            if (held != 1 || dropped != 0) {
                helper.fail("the stretch holds " + held + " items and " + dropped + " lie on the ground, not 1 and 0", at);
            }
            helper.succeed();
        });
    }

    // A block of stone on the ground, on the line: the stretch stays at its start's height and goes round it.
    private static void bump(GameTestHelper helper) {
        var bump = START.east(3);
        helper.setBlock(bump, Blocks.STONE);
        var player = started(helper, Direction.EAST);
        var plan = accepted(helper, player, START.east(5), 8);
        if (plan == null) return;
        level(helper, plan);
        if (!helper.getBlockState(bump).is(Blocks.STONE) || !helper.getBlockState(bump.above()).isAir()) {
            helper.fail("the stretch left " + helper.getBlockState(bump) + " under " + helper.getBlockState(bump.above()), bump);
        }
        helper.succeed();
    }

    // A foot, a top one up and level tiles on over the flat ground, the top on a wedge.
    private static void raised(GameTestHelper helper) {
        var player = started(helper, Direction.EAST);
        press(player, 1);
        if (accepted(helper, player, START.east(5), 6) == null) return;
        pitched(helper, START, BeltTileBlock.PitchState.LEVEL);
        pitched(helper, START.east(1), BeltTileBlock.PitchState.FOOT_UP);
        pitched(helper, START.east(2).above(), BeltTileBlock.PitchState.TOP_UP);
        for (int i = 3; i <= 5; i++) {
            pitched(helper, START.east(i).above(), BeltTileBlock.PitchState.LEVEL);
            if (!helper.getBlockState(START.east(i)).isAir()) {
                helper.fail("a raised line stands on " + helper.getBlockState(START.east(i)) + ", not in mid-air", START.east(i));
            }
        }
        wedged(helper, START.east(2));
        helper.succeed();
    }

    // Raised as above, with water where the top's wedge goes.
    private static void raisedOverWater(GameTestHelper helper) {
        BlockPos wedge = START.east(2);
        helper.setBlock(wedge, Blocks.WATER);
        var player = started(helper, Direction.EAST);
        press(player, 1);
        if (accepted(helper, player, START.east(5), 6) == null) return;
        pitched(helper, wedge.above(), BeltTileBlock.PitchState.TOP_UP);
        wedged(helper, wedge);
        if (!helper.getBlockState(wedge).getValue(BlockStateProperties.WATERLOGGED)) {
            helper.fail("a stretch's wedge placed into water is " + helper.getBlockState(wedge) + ", not waterlogged", wedge);
        }
        helper.succeed();
    }

    // From a start two up on a pillar: a top at the start's height, a middle and a foot two down.
    private static void lowered(GameTestHelper helper) {
        helper.setBlock(START, Blocks.STONE);
        helper.setBlock(START.above(), Blocks.STONE);
        var start = START.above(2);
        var player = started(helper, Direction.EAST, start);
        press(player, -2);
        if (accepted(helper, player, START.east(5), 6) == null) return;
        pitched(helper, start.east(1), BeltTileBlock.PitchState.TOP_DOWN);
        pitched(helper, start.east(2).below(), BeltTileBlock.PitchState.MIDDLE_DOWN);
        pitched(helper, START.east(3), BeltTileBlock.PitchState.FOOT_DOWN);
        pitched(helper, START.east(5), BeltTileBlock.PitchState.LEVEL);
        wedged(helper, start.east(1).below(), START.east(2));
        helper.succeed();
    }

    // From a start one up on a block, Lower, aimed at the column where the foot lands: a top and a foot.
    private static void fallEndsOnTheEnd(GameTestHelper helper) {
        helper.setBlock(START, Blocks.STONE);
        var player = started(helper, Direction.EAST, START.above());
        press(player, -1);
        if (accepted(helper, player, START.east(2), 3) == null) return;
        pitched(helper, START.east(1).above(), BeltTileBlock.PitchState.TOP_DOWN);
        pitched(helper, START.east(2), BeltTileBlock.PitchState.FOOT_DOWN);
        wedged(helper, START.east(1));
        helper.succeed();
    }

    // Looking east, an anchor three ahead, then an end two south of it: the second leg turns at the anchor.
    private static void cornerAtAnAnchor(GameTestHelper helper) {
        var player = started(helper, Direction.EAST);
        var anchor = START.east(3);
        pressStretch(helper, player, anchor);
        var plan = accepted(helper, player, anchor.south(2), 6);
        if (plan == null) return;
        var planned = helper.getBlockState(anchor);
        if (planned.getValue(BeltTileBlock.CORNER) == BeltTileBlock.Shape.STRAIGHT) {
            helper.fail("the anchor where the stretch turns was planned " + planned + ", not a corner", anchor);
            return;
        }
        helper.runAfterDelay(2, () -> {
            if (!helper.getBlockState(anchor).equals(planned)) {
                helper.fail("the anchor was planned " + planned + " and became " + helper.getBlockState(anchor), anchor);
            }
            helper.succeed();
        });
    }

    // A line running south whose last tile is the start: it turns east into the stretch, and the line flows on.
    private static void takesUpALinesEnd(GameTestHelper helper) {
        lineSouthAcross(helper, START.north(), 1);
        Map<BlockPos, BlockState> upstream = lineOf(helper, START.north(2), 0);
        upstream.putAll(lineOf(helper, START.north(), 0));
        var player = started(helper, Direction.EAST);
        var plan = accepted(helper, player, START.east(3), 3);
        if (plan == null) return;
        if (!plan.replaces().equals(List.of(helper.absolutePos(START)))) {
            helper.fail("the plan names " + plan.replaces() + " as replaced, not the line's last tile", START);
        }
        if (facing(helper, START) != Direction.EAST || helper.getBlockState(START).getValue(BeltTileBlock.CORNER) == BeltTileBlock.Shape.STRAIGHT) {
            helper.fail("the line's last tile became " + helper.getBlockState(START) + ", not a corner east", START);
        }
        untouched(helper, upstream);
        helper.succeed();
    }

    private static void startsInALine(GameTestHelper helper) {
        lineSouthAcross(helper, START, 1);
        Map<BlockPos, BlockState> line = lineOf(helper, START, 1);
        var player = started(helper, Direction.EAST);
        var plan = planOf(helper, player, START.east(3));
        var expected = new Refusal.At(BeltRefusal.CROSSES_A_LINE, helper.absolutePos(START));
        if (plan == null || !expected.equals(plan.refusal())) {
            helper.fail("a stretch started in a line was planned as " + (plan == null ? "nothing" : plan.refusal()) + ", not " + expected, START);
            return;
        }
        refusedClick(helper, player, START.east(3), "message.beltworks.stretch_crosses_a_line");
        untouched(helper, line);
        helper.succeed();
    }

    // A line running south at x = 8 between its own loaders, crossed at z = 3 by a stretch east from
    // x = 5: a foot and a top, a tile over the line and the anchor past it, then a top and a foot down.
    private static final int CROSSED_X = 8;
    private static final BlockPos CROSSED_SOURCE = new BlockPos(CROSSED_X, 1, 0);
    private static final BlockPos CROSSED_TARGET = new BlockPos(CROSSED_X, 1, 6);
    private static final BlockPos CROSSED_TILE = new BlockPos(CROSSED_X, 1, 3);
    private static final BlockPos CROSSING_SOURCE = new BlockPos(3, 1, 3);
    private static final BlockPos CROSSING_FIRST = CROSSING_SOURCE.east(2);
    private static final BlockPos CROSSING_ANCHOR = CROSSING_FIRST.east(4);
    private static final int[] CROSSING_RISE = {0, 0, 1, 1, 1, 1, 0, 0};
    private static final List<BeltTileBlock.PitchState> CROSSING_PITCHES = List.of(
            BeltTileBlock.PitchState.LEVEL, BeltTileBlock.PitchState.FOOT_UP, BeltTileBlock.PitchState.TOP_UP,
            BeltTileBlock.PitchState.LEVEL, BeltTileBlock.PitchState.LEVEL, BeltTileBlock.PitchState.TOP_DOWN,
            BeltTileBlock.PitchState.FOOT_DOWN, BeltTileBlock.PitchState.LEVEL);
    private static final BlockPos CROSSING_TARGET = CROSSING_FIRST.east(CROSSING_RISE.length + 1);
    private static final int ITEMS = 64;
    private static final int LOAD_TICKS = 60;
    private static final int DELIVERY_TICKS = 400;

    private static void crossesALoadedLine(GameTestHelper helper) {
        helper.setBlock(CROSSED_TARGET, Blocks.CHEST);
        helper.setBlock(CROSSED_TARGET.north(), BeltTileTests.loader(BeltTier.BELT, Direction.NORTH));
        for (int z = 4; z >= 2; z--) helper.setBlock(new BlockPos(CROSSED_X, 1, z), tile(BeltTier.BELT, Direction.SOUTH));
        helper.setBlock(CROSSED_SOURCE.south(), BeltTileTests.loader(BeltTier.BELT, Direction.SOUTH));
        helper.setBlock(CROSSED_SOURCE, Blocks.CHEST);
        helper.setBlock(CROSSING_SOURCE, Blocks.CHEST);
        helper.setBlock(CROSSING_SOURCE.east(), BeltTileTests.loader(BeltTier.BELT, Direction.EAST));
        helper.setBlock(CROSSING_TARGET.west(), BeltTileTests.loader(BeltTier.BELT, Direction.WEST));
        helper.setBlock(CROSSING_TARGET, Blocks.CHEST);
        BeltTileTests.chest(helper, CROSSED_SOURCE).setItem(0, new ItemStack(Items.IRON_INGOT, ITEMS));

        helper.startSequence().thenIdle(LOAD_TICKS).thenExecute(() -> {
            Map<BlockPos, BlockState> crossed = new HashMap<>();
            for (int z = 2; z <= 4; z++) crossed.put(new BlockPos(CROSSED_X, 1, z), helper.getBlockState(new BlockPos(CROSSED_X, 1, z)));
            var line = helper.getBlockEntity(CROSSED_TILE, BeltTileBlockEntity.class).line();
            int carried = line == null ? 0 : line.size();
            if (carried == 0) helper.fail("the crossed line carries nothing before the stretch is laid", CROSSED_TILE);

            var player = started(helper, Direction.EAST, CROSSING_FIRST);
            press(player, 1);
            pressStretch(helper, player, CROSSING_ANCHOR);
            if (Stretches.storedOn(helper.getLevel(), player.getMainHandItem()).anchors().size() != 1) {
                helper.fail("the press past the line stored no anchor", CROSSING_ANCHOR);
            }
            press(player, -1);
            if (accepted(helper, player, CROSSING_FIRST.east(CROSSING_RISE.length - 1), CROSSING_RISE.length) == null) return;
            crossed.forEach((pos, state) -> {
                if (!helper.getBlockState(pos).equals(state)) {
                    helper.fail("the crossed line's tile became " + helper.getBlockState(pos), pos);
                }
            });
            var after = helper.getBlockEntity(CROSSED_TILE, BeltTileBlockEntity.class).line();
            if (after == null || after.size() != carried) {
                helper.fail("the crossed line carried " + carried + " items and holds " + (after == null ? 0 : after.size()), CROSSED_TILE);
            }
            for (int i = 0; i < CROSSING_RISE.length; i++) {
                pitched(helper, CROSSING_FIRST.east(i).above(CROSSING_RISE[i]), CROSSING_PITCHES.get(i));
            }
            wedged(helper, CROSSING_FIRST.east(2), CROSSING_FIRST.east(5));
            BeltTileTests.chest(helper, CROSSING_SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, ITEMS));
        }).thenIdle(DELIVERY_TICKS).thenExecute(() -> {
            int over = count(helper, CROSSING_TARGET, Items.COBBLESTONE);
            int under = count(helper, CROSSED_TARGET, Items.IRON_INGOT);
            int mixed = count(helper, CROSSING_TARGET, Items.IRON_INGOT) + count(helper, CROSSED_TARGET, Items.COBBLESTONE);
            int onGround = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2.0)).size();
            if (over != ITEMS || under != ITEMS || mixed != 0 || onGround != 0) {
                helper.fail("a stretch's crossing delivered " + over + " of " + ITEMS + " over and " + under + " of " + ITEMS
                        + " under, " + mixed + " into the other line's chest and " + onGround + " on the ground", CROSSED_TILE);
            }
        }).thenSucceed();
    }

    // Three tiles of a line running south across the stretch's path: the stretch goes round them, level.
    private static void roundALine(GameTestHelper helper) {
        var across = START.east(3);
        lineSouthAcross(helper, across, 1);
        Map<BlockPos, BlockState> line = lineOf(helper, across, 1);
        var player = started(helper, Direction.EAST);
        var plan = planOf(helper, player, START.east(6));
        if (plan == null || plan.isRefused()) {
            helper.fail("a stretch past a short line was planned as " + (plan == null ? "nothing" : plan.refusal()), across);
            return;
        }
        click(helper, player, START.east(6));
        untouched(helper, line);
        level(helper, plan);
        for (var pos : List.of(START, START.east(6))) {
            if (!(helper.getBlockState(pos).getBlock() instanceof BeltTileBlock)) {
                helper.fail("a stretch gone round a line laid no tile at its anchor", pos);
            }
        }
        helper.succeed();
    }

    // A line across the platform's whole width, as far to either side as a detour may stray.
    private static void acrossTheBand(GameTestHelper helper) {
        var across = START.east(3);
        lineSouthAcross(helper, across, 3);
        Map<BlockPos, BlockState> line = lineOf(helper, across, 3);
        var player = started(helper, Direction.EAST);
        var plan = planOf(helper, player, START.east(6));
        var expected = new Refusal.At(BeltRefusal.CROSSES_A_LINE, helper.absolutePos(across));
        if (plan == null || !expected.equals(plan.refusal())) {
            helper.fail("a stretch across a wide line was planned as " + (plan == null ? "nothing" : plan.refusal())
                    + ", not " + expected, across);
            return;
        }
        refusedClick(helper, player, START.east(6), "message.beltworks.stretch_crosses_a_line");
        untouched(helper, line);
        helper.succeed();
    }

    // A loader where the wedge under the climb's top would go.
    private static void wedgeOnALoader(GameTestHelper helper) {
        var underTop = START.east(2);
        helper.setBlock(underTop, BlockContent.loaderFor(BeltTier.BELT).defaultBlockState());
        var player = started(helper, Direction.EAST);
        press(player, 1);
        var plan = planOf(helper, player, START.east(5));
        var expected = new Refusal.At(BeltRefusal.WEDGE_BLOCKED, helper.absolutePos(underTop));
        if (plan == null || !expected.equals(plan.refusal())) {
            helper.fail("a climb over a loader was planned as " + (plan == null ? "nothing" : plan.refusal()) + ", not " + expected, underTop);
            return;
        }
        refusedClick(helper, player, START.east(5), "message.beltworks.wedge_blocked");
        helper.succeed();
    }

    private static void joins(GameTestHelper helper) {
        var aimed = START.east(3);
        lineSouthAcross(helper, aimed, 1);
        Map<BlockPos, BlockState> line = lineOf(helper, aimed, 1);
        var player = started(helper, Direction.EAST);
        if (accepted(helper, player, aimed, 3) == null) return;
        untouched(helper, line);
        for (int i = 0; i < 3; i++) {
            if (facing(helper, START.east(i)) != Direction.EAST) {
                helper.fail("tile " + i + " of a stretch aimed at a line faces " + facing(helper, START.east(i)), START.east(i));
            }
            pitched(helper, START.east(i), BeltTileBlock.PitchState.LEVEL);
        }
        helper.succeed();
    }

    // The first leg ends on the line and joins it; the second would start by cutting it.
    private static void onFromALine(GameTestHelper helper) {
        var anchor = START.east(3);
        lineSouthAcross(helper, anchor, 1);
        Map<BlockPos, BlockState> line = lineOf(helper, anchor, 1);
        var player = started(helper, Direction.EAST);
        pressStretch(helper, player, anchor);
        var end = anchor.east(3);
        var plan = planOf(helper, player, end);
        var expected = new Refusal.At(BeltRefusal.CROSSES_A_LINE, helper.absolutePos(anchor));
        if (plan == null || !expected.equals(plan.refusal())) {
            helper.fail("a stretch on from a line was planned as " + (plan == null ? "nothing" : plan.refusal()) + ", not " + expected, anchor);
            return;
        }
        refusedClick(helper, player, end, "message.beltworks.stretch_crosses_a_line");
        untouched(helper, line);
        helper.succeed();
    }

    /** A line of tiles running south through {@code centre}, {@code reach} tiles either side of it. */
    private static void lineSouthAcross(GameTestHelper helper, BlockPos centre, int reach) {
        for (int dz = -reach; dz <= reach; dz++) helper.setBlock(centre.south(dz), tile(BeltTier.BELT, Direction.SOUTH));
    }

    private static Map<BlockPos, BlockState> lineOf(GameTestHelper helper, BlockPos centre, int reach) {
        Map<BlockPos, BlockState> line = new HashMap<>();
        for (int dz = -reach; dz <= reach; dz++) line.put(centre.south(dz), helper.getBlockState(centre.south(dz)));
        return line;
    }

    private static void untouched(GameTestHelper helper, Map<BlockPos, BlockState> line) {
        line.forEach((pos, state) -> {
            if (!helper.getBlockState(pos).equals(state)) helper.fail("the line's tile became " + helper.getBlockState(pos), pos);
        });
    }

    /** Every tile the plan names stands at the start's height. */
    private static void level(GameTestHelper helper, PlacementPlan plan) {
        for (var placed : plan.blocks()) {
            if (placed.pos().getY() != helper.absolutePos(START).getY()) {
                helper.fail("a flat stretch planned a tile off its start's height", helper.relativePos(placed.pos()));
            }
        }
    }

    private static int count(GameTestHelper helper, BlockPos chest, Item item) {
        var container = BeltTileTests.chest(helper, chest);
        int total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).is(item)) total += container.getItem(slot).getCount();
        }
        return total;
    }

    private static void wedged(GameTestHelper helper, BlockPos... wedges) {
        for (BlockPos pos : wedges) {
            if (!(helper.getBlockState(pos).getBlock() instanceof BeltWedgeBlock)) {
                helper.fail("no wedge under the slope over the air, but " + helper.getBlockState(pos), pos);
            }
        }
    }

    private static void pitched(GameTestHelper helper, BlockPos pos, BeltTileBlock.PitchState pitch) {
        BlockState state = helper.getBlockState(pos);
        if (!(state.getBlock() instanceof BeltTileBlock) || state.getValue(BeltTileBlock.PITCH) != pitch) {
            helper.fail("the stretch left " + state + " here, not a " + pitch + " tile", pos);
        }
    }

    /** Raise, or Lower for a negative count, pressed that many times, as the key's payload presses it. */
    static void press(ListeningPlayer player, int presses) {
        for (int i = 0; i < Math.abs(presses); i++) Raise.press(player, presses < 0);
    }

    private static ListeningPlayer started(GameTestHelper helper, Direction look) {
        return started(helper, look, START);
    }

    /** A survival player on the stretch's line holding tier-1 tiles, who has pressed the Stretch's key for a start at {@code start} looking {@code look}. */
    static ListeningPlayer started(GameTestHelper helper, Direction look, BlockPos start) {
        var player = new ListeningPlayer(helper, new BlockPos(0, 1, start.getZ()));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemContent.tileFor(BeltTier.BELT), TILES));
        player.setYRot(look.toYRot());
        pressStretch(helper, player, start);
        return player;
    }

    /**
     * Asks the plan of a click ending at {@code end}, clicks, and holds the world to it: every tile
     * named placed in its state, and {@code charged} tier-1 tiles spent.
     */
    private static @Nullable PlacementPlan accepted(GameTestHelper helper, ListeningPlayer player, BlockPos end, int charged) {
        var plan = planOf(helper, player, end);
        if (plan == null || plan.isRefused()) {
            helper.fail("the stretch to " + end + " was planned as " + (plan == null ? "nothing" : plan.refusal()), end);
            return null;
        }
        var tile = ItemContent.tileFor(BeltTier.BELT);
        int before = count(player, tile);
        click(helper, player, end);
        for (PlacementPlan.Placed placed : plan.blocks()) {
            BlockState now = helper.getLevel().getBlockState(placed.pos());
            if (!now.equals(placed.state())) {
                helper.fail("the plan named " + placed.state() + " and the click left " + now, helper.relativePos(placed.pos()));
                return null;
            }
        }
        if (before - count(player, tile) != charged) {
            helper.fail("the stretch spent " + (before - count(player, tile)) + " tiles, not " + charged, end);
            return null;
        }
        return plan;
    }

    private static void refused(GameTestHelper helper, Consumer<ListeningPlayer> setUp, BlockPos end, Refusal refusal, String key) {
        var player = started(helper, Direction.EAST);
        setUp.accept(player);
        var plan = planOf(helper, player, end);
        if (plan == null || !refusal.equals(plan.refusal())) {
            helper.fail("the stretch was planned as " + (plan == null ? "nothing" : plan.refusal()) + ", not " + refusal, end);
            return;
        }
        refusedClick(helper, player, end, key);
        helper.succeed();
    }

    /** Clicks the end of a refused stretch and holds it to changing no block, no slot and nothing stored, and to saying {@code key}. */
    private static void refusedClick(GameTestHelper helper, ListeningPlayer player, BlockPos end, String key) {
        Map<BlockPos, BlockState> before = world(helper);
        Map<Item, Integer> carried = inventory(player);
        var stored = player.getMainHandItem().getComponents();
        player.heard.clear();
        click(helper, player, end);

        Map<BlockPos, BlockState> after = world(helper);
        List<BlockPos> changed = before.keySet().stream().filter(pos -> before.get(pos) != after.get(pos)).toList();
        if (!changed.isEmpty()) {
            helper.fail("a refused stretch changed " + changed.size() + " blocks, first at " + changed.getFirst(), end);
        }
        if (!carried.equals(inventory(player)) || !Objects.equals(stored, player.getMainHandItem().getComponents())) {
            helper.fail("a refused stretch changed the player's inventory or the stretch stored", end);
        }
        if (!player.heard.equals(List.of(key))) {
            helper.fail("the player was told " + player.heard + ", not " + key, end);
        }
    }

    static @Nullable PlacementPlan planOf(GameTestHelper helper, ListeningPlayer player, BlockPos end) {
        return Placements.planFor(helper.getLevel(), player, InteractionHand.MAIN_HAND, player.getMainHandItem(),
                hit(helper, end.below()));
    }

    /** A click on the top of the block under {@code at}, as the player's own goes through the game. */
    static void click(GameTestHelper helper, ListeningPlayer player, BlockPos at) {
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit(helper, at.below()));
    }

    /** A press of the Stretch's key aimed as {@link #click} is: it stores the start, or an anchor once one is stored. */
    private static void pressStretch(GameTestHelper helper, ListeningPlayer player, BlockPos at) {
        Stretches.press(player, hit(helper, at.below()));
    }

    private static BlockHitResult hit(GameTestHelper helper, BlockPos ground) {
        BlockPos absolute = helper.absolutePos(ground);
        return new BlockHitResult(Vec3.atCenterOf(absolute).relative(Direction.UP, 0.5), Direction.UP, absolute, false);
    }

    private static Direction facing(GameTestHelper helper, BlockPos pos) {
        BlockState state = helper.getBlockState(pos);
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : null;
    }

    private static BlockState tile(BeltTier tier, Direction facing) {
        return ((BlockItem) ItemContent.tileFor(tier)).getBlock().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    private static int count(ListeningPlayer player, Item item) {
        return inventory(player).getOrDefault(item, 0);
    }

    private static Map<BlockPos, BlockState> world(GameTestHelper helper) {
        return BlockPos.betweenClosedStream(helper.getBounds())
                .map(BlockPos::immutable)
                .collect(Collectors.toMap(Function.identity(), pos -> helper.getLevel().getBlockState(pos)));
    }

    private static Map<Item, Integer> inventory(ListeningPlayer player) {
        Map<Item, Integer> counts = new HashMap<>();
        for (ItemStack stack : player.getInventory()) {
            if (!stack.isEmpty()) counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        return counts;
    }
}
