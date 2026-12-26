package com.cleanroommc.kirino.ecs;

import java.util.Set;

final class ArrayRange {

    final int start;
    final int end;
    final Set<Integer> deprecatedIndexes;

    ArrayRange(int start, int end, Set<Integer> deprecatedIndexes) {
        this.start = start;
        this.end = end;
        this.deprecatedIndexes = deprecatedIndexes;
    }
}
