package net.interplay.simplestoragemanager.logic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ShiftDragPlannerTest {
    private static ShiftDragPlanner.Destination destination(int section, int slot, int itemType, int count,
                                                           int maxCount) {
        return new ShiftDragPlanner.Destination(section, slot, itemType, count,
                Set.of(), Map.of(), Map.of(1, maxCount));
    }

    @Test
    void partialStacksAreFilledBeforeEmptySlots() {
        ShiftDragPlanner.Source source = new ShiftDragPlanner.Source(8, 1, 30, false, 0);
        ShiftDragPlanner.Plan plan = ShiftDragPlanner.plan(List.of(source), List.of(
                destination(0, 0, 1, 10, 20),
                destination(0, 1, -1, 0, 64)));

        assertEquals(0, plan.sources().get(0).remaining());
        assertEquals(20, plan.destinations().get(0).count());
        assertEquals(20, plan.destinations().get(1).count());
        assertEquals(1, plan.destinations().get(1).itemType());
        assertEquals(2, plan.transfers().size());
        assertEquals(10, plan.transfers().get(0).count());
        assertEquals(20, plan.transfers().get(1).count());
    }

    @Test
    void emptySlotsOnlySourcesSkipPartialDestinations() {
        ShiftDragPlanner.Source source = new ShiftDragPlanner.Source(9, 1, 5, true, 0);
        ShiftDragPlanner.Plan plan = ShiftDragPlanner.plan(List.of(source), List.of(
                destination(0, 0, 1, 10, 64),
                destination(0, 1, -1, 0, 64)));

        assertEquals(0, plan.sources().get(0).remaining());
        assertEquals(10, plan.destinations().get(0).count());
        assertEquals(5, plan.destinations().get(1).count());
        assertEquals(1, plan.transfers().size());
        assertEquals(1, plan.transfers().get(0).slot());
    }

    @Test
    void rememberedOriginIsUsedBeforeOtherDestinations() {
        ShiftDragPlanner.Destination origin = new ShiftDragPlanner.Destination(0, 0, 1, 10,
                Set.of(1), Map.of(1, 0), Map.of(1, 64));
        ShiftDragPlanner.Destination other = destination(1, 0, -1, 0, 64);
        ShiftDragPlanner.Source source = new ShiftDragPlanner.Source(8, 1, 20, false, 5);

        ShiftDragPlanner.Plan plan = ShiftDragPlanner.plan(List.of(source), List.of(other, origin));

        assertEquals(0, plan.sources().get(0).remaining());
        assertEquals(30, plan.destinations().get(1).count()); // origin fully used first
        assertEquals(0, plan.destinations().get(0).count());  // other untouched
        assertTrue(plan.transfers().stream().anyMatch(ShiftDragPlanner.Transfer::origin));
    }

    @Test
    void unmatchedItemsStayInSourceWhenNoDestinationAcceptsThem() {
        ShiftDragPlanner.Source source = new ShiftDragPlanner.Source(8, 2, 10, false, 0);
        ShiftDragPlanner.Plan plan = ShiftDragPlanner.plan(List.of(source),
                List.of(destination(0, 0, 1, 10, 20)));

        assertEquals(10, plan.sources().get(0).remaining());
        assertTrue(plan.transfers().isEmpty());
        assertEquals(10, plan.destinations().get(0).count());
    }

    @Test
    void multipleSourcesShareVirtualDestinationState() {
        ShiftDragPlanner.Source first = new ShiftDragPlanner.Source(8, 1, 40, false, 0);
        ShiftDragPlanner.Source second = new ShiftDragPlanner.Source(9, 1, 40, false, 0);
        ShiftDragPlanner.Plan plan = ShiftDragPlanner.plan(List.of(first, second),
                List.of(destination(0, 0, -1, 0, 64)));

        assertEquals(0, plan.sources().get(0).remaining());
        assertEquals(16, plan.sources().get(1).remaining());
        assertEquals(64, plan.destinations().get(0).count());
        assertEquals(2, plan.transfers().size());
    }

    @Test
    void negativeCountsAreNormalised() {
        ShiftDragPlanner.Source source = new ShiftDragPlanner.Source(8, 1, -5, false, -3);
        assertEquals(0, source.count());
        assertEquals(0, source.originBudget());
        assertTrue(ShiftDragPlanner.plan(List.of(source), List.of()).transfers().isEmpty());
    }
}
